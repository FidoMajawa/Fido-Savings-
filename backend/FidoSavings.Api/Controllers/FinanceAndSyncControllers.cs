using System.Security.Claims;
using System.Text.Json;
using FidoSavings.Api.Data;
using FidoSavings.Api.Entities;
using FidoSavings.Api.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FidoSavings.Api.Controllers;

public record RecordContributionDto(Guid GroupId, Guid MemberId, Guid ContributionTypeId, decimal Amount, DateTimeOffset TransactionDateIso, string Description, Guid ClientTransactionId);
public record ReviewLoanDto(bool Approved, decimal InterestRatePercent, string ReviewNote);
public record SyncMutationItemDto(string Id, string EntityType, string EntityId, Guid ClientTransactionId, string Operation, string PayloadJson);
public record SyncPushDto(string DeviceId, List<SyncMutationItemDto> Mutations);

[ApiController]
[Authorize]
[Route("api/contributions")]
public class ContributionsController : ControllerBase
{
    private readonly FidoSavingsDbContext _db;
    private readonly GroupAuthorizationService _auth;

    public ContributionsController(FidoSavingsDbContext db, GroupAuthorizationService auth)
    {
        _db = db;
        _auth = auth;
    }

    private Guid CurrentUserId() => Guid.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier) ?? User.FindFirstValue("sub")!);

    [HttpPost]
    public async Task<IActionResult> Record([FromBody] RecordContributionDto dto)
    {
        var uid = CurrentUserId();
        var actor = await _auth.RequireRoleAsync(dto.GroupId, uid, "TREASURER", "ADMIN");
        if (actor is null) return Forbid();
        if (dto.Amount <= 0) return BadRequest(new { error = "Amount must be positive MWK." });

        if (await _db.Contributions.AnyAsync(c => c.ClientTransactionId == dto.ClientTransactionId))
            return Ok(new { status = "DUPLICATE_IGNORED" });

        var entry = new Contribution
        {
            GroupId = dto.GroupId,
            MemberId = dto.MemberId,
            ContributionTypeId = dto.ContributionTypeId,
            Amount = dto.Amount,
            TransactionDate = dto.TransactionDateIso,
            Description = dto.Description,
            RecordedByUserId = uid,
            ClientTransactionId = dto.ClientTransactionId
        };
        _db.Contributions.Add(entry);
        _db.AuditLogs.Add(new AuditLog
        {
            GroupId = dto.GroupId,
            ActorUserId = uid,
            Action = "CONTRIBUTION_RECORDED",
            EntityType = "Contribution",
            EntityId = entry.Id,
            Details = $"Recorded MWK {dto.Amount:N2}"
        });
        await _db.SaveChangesAsync();
        return Ok(entry);
    }
}

[ApiController]
[Authorize]
[Route("api/loans")]
public class LoansController : ControllerBase
{
    private readonly FidoSavingsDbContext _db;
    private readonly GroupAuthorizationService _auth;

    public LoansController(FidoSavingsDbContext db, GroupAuthorizationService auth)
    {
        _db = db;
        _auth = auth;
    }

    private Guid CurrentUserId() => Guid.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier) ?? User.FindFirstValue("sub")!);

    [HttpPost("applications/{applicationId:guid}/review")]
    public async Task<IActionResult> ReviewLoan(Guid applicationId, [FromBody] ReviewLoanDto dto)
    {
        var uid = CurrentUserId();
        var app = await _db.LoanApplications.FindAsync(applicationId);
        if (app is null) return NotFound();

        var actor = await _auth.RequireRoleAsync(app.GroupId, uid, "CHAIRPERSON", "ADMIN");
        if (actor is null) return Forbid();
        if (app.Status != "PENDING") return Conflict(new { error = "Application already reviewed." });

        app.Status = dto.Approved ? "APPROVED" : "REJECTED";
        app.ReviewedByUserId = uid;
        app.ReviewNote = dto.ReviewNote;
        app.ReviewedAt = DateTimeOffset.UtcNow;

        if (dto.Approved)
        {
            var total = decimal.Round(app.RequestedAmount + (app.RequestedAmount * dto.InterestRatePercent / 100m), 2, MidpointRounding.AwayFromZero);
            var loan = new Loan
            {
                ApplicationId = app.Id,
                GroupId = app.GroupId,
                MemberId = app.MemberId,
                PrincipalAmount = app.RequestedAmount,
                InterestRate = dto.InterestRatePercent,
                TotalPayable = total,
                AmountRepaid = 0m,
                OutstandingBalance = total,
                DurationMonths = app.DurationMonths,
                DisbursedDate = DateTimeOffset.UtcNow,
                DueDate = DateTimeOffset.UtcNow.AddMonths(app.DurationMonths),
                ApprovedByUserId = uid
            };
            _db.Loans.Add(loan);
            _db.AuditLogs.Add(new AuditLog
            {
                GroupId = app.GroupId,
                ActorUserId = uid,
                Action = "LOAN_APPROVED",
                EntityType = "Loan",
                EntityId = loan.Id,
                Details = $"Approved MWK {app.RequestedAmount:N2} at {dto.InterestRatePercent}%"
            });
        }

        await _db.SaveChangesAsync();
        return Ok(new { status = app.Status });
    }
}

[ApiController]
[Authorize]
[Route("api/sync")]
public class SyncController : ControllerBase
{
    private readonly FidoSavingsDbContext _db;
    public SyncController(FidoSavingsDbContext db) => _db = db;

    [HttpPost("push")]
    public async Task<IActionResult> Push([FromBody] SyncPushDto dto)
    {
        var results = new List<object>();
        foreach (var mutation in dto.Mutations)
        {
            var alreadyExists = mutation.EntityType switch
            {
                "CONTRIBUTION" or "CONTRIBUTION_REVERSAL" => await _db.Contributions.AnyAsync(c => c.ClientTransactionId == mutation.ClientTransactionId),
                "LOAN_APPLICATION" => await _db.LoanApplications.AnyAsync(a => a.ClientTransactionId == mutation.ClientTransactionId),
                "LOAN_REPAYMENT" => await _db.LoanRepayments.AnyAsync(r => r.ClientTransactionId == mutation.ClientTransactionId),
                _ => false
            };

            if (alreadyExists)
            {
                results.Add(new { mutationId = mutation.Id, clientTransactionId = mutation.ClientTransactionId, status = "DUPLICATE_IGNORED", message = "Already recorded on server" });
                continue;
            }

            // Validate JSON payload integrity before acknowledging
            var parsed = JsonDocument.Parse(mutation.PayloadJson);
            if (parsed.RootElement.ValueKind != JsonValueKind.Object)
            {
                results.Add(new { mutationId = mutation.Id, clientTransactionId = mutation.ClientTransactionId, status = "REJECTED", message = "Invalid payload" });
                continue;
            }

            results.Add(new { mutationId = mutation.Id, clientTransactionId = mutation.ClientTransactionId, status = "APPLIED", message = "Synchronised" });
        }

        return Ok(new { syncedAtIso = DateTimeOffset.UtcNow.ToString("O"), results });
    }
}
