using System.Security.Claims;
using FidoSavings.Api.Data;
using FidoSavings.Api.Entities;
using FidoSavings.Api.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FidoSavings.Api.Controllers;

public record RegisterDto(string FullName, string PhoneNumber, string? Email, string Password);
public record LoginDto(string PhoneNumber, string Password);
public record CreateGroupDto(string Name, string Description, string Location, string ContributionFrequency, decimal DefaultContributionAmount, decimal DefaultInterestRate, int LoanMaxMultiplier);
public record JoinGroupDto(string GroupCode);

[ApiController]
[Route("api/auth")]
public class AuthController : ControllerBase
{
    private readonly FidoSavingsDbContext _db;
    private readonly PasswordHasherService _hasher;
    private readonly JwtTokenService _jwt;

    public AuthController(FidoSavingsDbContext db, PasswordHasherService hasher, JwtTokenService jwt)
    {
        _db = db;
        _hasher = hasher;
        _jwt = jwt;
    }

    [HttpPost("register")]
    public async Task<IActionResult> Register([FromBody] RegisterDto dto)
    {
        if (string.IsNullOrWhiteSpace(dto.FullName) || dto.Password.Length < 6)
            return BadRequest(new { error = "Valid full name and 6+ char password required." });

        if (await _db.Users.AnyAsync(u => u.PhoneNumber == dto.PhoneNumber))
            return Conflict(new { error = "Phone number already registered." });

        var (hash, salt) = _hasher.HashPassword(dto.Password);
        var user = new User
        {
            FullName = dto.FullName.Trim(),
            PhoneNumber = dto.PhoneNumber.Trim(),
            Email = dto.Email?.Trim(),
            MemberCode = $"MEM-{Random.Shared.Next(10000, 99999)}",
            PasswordHash = hash,
            PasswordSalt = salt,
            IsVerified = false
        };
        _db.Users.Add(user);
        await _db.SaveChangesAsync();

        var token = _jwt.GenerateToken(user);
        return Ok(new { token, userId = user.Id, user.FullName, user.PhoneNumber, user.MemberCode, user.IsVerified });
    }

    [HttpPost("login")]
    public async Task<IActionResult> Login([FromBody] LoginDto dto)
    {
        var user = await _db.Users.FirstOrDefaultAsync(u => u.PhoneNumber == dto.PhoneNumber.Trim());
        if (user is null || !_hasher.Verify(dto.Password, user.PasswordHash, user.PasswordSalt))
            return Unauthorized(new { error = "Invalid phone number or password." });

        var token = _jwt.GenerateToken(user);
        return Ok(new { token, userId = user.Id, user.FullName, user.PhoneNumber, user.MemberCode, user.IsVerified });
    }
}

[ApiController]
[Authorize]
[Route("api/groups")]
public class GroupsController : ControllerBase
{
    private readonly FidoSavingsDbContext _db;
    public GroupsController(FidoSavingsDbContext db) => _db = db;

    private Guid CurrentUserId() => Guid.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier) ?? User.FindFirstValue("sub")!);

    [HttpGet]
    public async Task<IActionResult> GetMyGroups()
    {
        var uid = CurrentUserId();
        var groups = await _db.SavingsGroups
            .Where(g => _db.GroupMembers.Any(m => m.GroupId == g.Id && m.UserId == uid && m.Status == "ACTIVE"))
            .ToListAsync();
        return Ok(groups);
    }

    [HttpPost]
    public async Task<IActionResult> CreateGroup([FromBody] CreateGroupDto dto)
    {
        var uid = CurrentUserId();
        var user = await _db.Users.FindAsync(uid);
        if (user is null) return Unauthorized();

        var group = new SavingsGroup
        {
            Name = dto.Name.Trim(),
            GroupCode = $"FIDO-{dto.Name.Trim().ToUpperInvariant().PadRight(3, 'G')[..3]}-{Random.Shared.Next(1000, 9999)}",
            Description = dto.Description,
            Location = dto.Location,
            ContributionFrequency = dto.ContributionFrequency,
            DefaultContributionAmount = dto.DefaultContributionAmount,
            DefaultInterestRate = dto.DefaultInterestRate,
            LoanMaxMultiplier = dto.LoanMaxMultiplier,
            CreatedByUserId = uid
        };
        _db.SavingsGroups.Add(group);
        _db.GroupMembers.Add(new GroupMember
        {
            GroupId = group.Id,
            UserId = uid,
            MemberNumber = user.MemberCode,
            Roles = new[] { "ADMIN", "TREASURER", "CHAIRPERSON" }
        });
        await _db.SaveChangesAsync();
        return CreatedAtAction(nameof(GetMyGroups), group);
    }

    [HttpPost("join")]
    public async Task<IActionResult> JoinGroup([FromBody] JoinGroupDto dto)
    {
        var uid = CurrentUserId();
        var user = await _db.Users.FindAsync(uid);
        var group = await _db.SavingsGroups.FirstOrDefaultAsync(g => g.GroupCode == dto.GroupCode.Trim().ToUpperInvariant());
        if (user is null || group is null) return NotFound(new { error = "Group not found." });

        var existing = await _db.GroupMembers.FirstOrDefaultAsync(m => m.GroupId == group.Id && m.UserId == uid);
        if (existing is null)
        {
            _db.GroupMembers.Add(new GroupMember
            {
                GroupId = group.Id,
                UserId = uid,
                MemberNumber = user.MemberCode,
                Roles = new[] { "MEMBER" }
            });
            await _db.SaveChangesAsync();
        }
        return Ok(group);
    }
}
