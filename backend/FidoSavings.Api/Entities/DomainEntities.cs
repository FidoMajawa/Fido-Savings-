using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;

namespace FidoSavings.Api.Entities;

public class User
{
    public Guid Id { get; set; } = Guid.NewGuid();
    [MaxLength(120)] public string FullName { get; set; } = string.Empty;
    [MaxLength(20)] public string PhoneNumber { get; set; } = string.Empty;
    [MaxLength(30)] public string MemberCode { get; set; } = string.Empty;
    [MaxLength(160)] public string? Email { get; set; }
    public string PasswordHash { get; set; } = string.Empty;
    public string PasswordSalt { get; set; } = string.Empty;
    public bool IsVerified { get; set; }
    public string? FcmDeviceToken { get; set; }
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
}

public class SavingsGroup
{
    public Guid Id { get; set; } = Guid.NewGuid();
    [MaxLength(140)] public string Name { get; set; } = string.Empty;
    [MaxLength(32)] public string GroupCode { get; set; } = string.Empty;
    public string? Description { get; set; }
    [MaxLength(120)] public string Location { get; set; } = "Lilongwe, Malawi";
    [MaxLength(20)] public string ContributionFrequency { get; set; } = "MONTHLY";
    [Column(TypeName = "numeric(18,2)")] public decimal DefaultContributionAmount { get; set; }
    [Column(TypeName = "numeric(5,2)")] public decimal DefaultInterestRate { get; set; }
    public int LoanMaxMultiplier { get; set; } = 3;
    [MaxLength(3)] public string Currency { get; set; } = "MWK";
    public Guid CreatedByUserId { get; set; }
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
}

public class GroupMember
{
    public Guid Id { get; set; } = Guid.NewGuid();
    public Guid GroupId { get; set; }
    public Guid UserId { get; set; }
    [MaxLength(30)] public string MemberNumber { get; set; } = string.Empty;
    public string[] Roles { get; set; } = new[] { "MEMBER" };
    [MaxLength(20)] public string Status { get; set; } = "ACTIVE";
    public DateTimeOffset JoinedAt { get; set; } = DateTimeOffset.UtcNow;
}

public class ContributionType
{
    public Guid Id { get; set; } = Guid.NewGuid();
    public Guid GroupId { get; set; }
    [MaxLength(80)] public string Name { get; set; } = string.Empty;
    public string? Description { get; set; }
    public bool IsMandatory { get; set; } = true;
}

public class Contribution
{
    public Guid Id { get; set; } = Guid.NewGuid();
    public Guid GroupId { get; set; }
    public Guid MemberId { get; set; }
    public Guid ContributionTypeId { get; set; }
    [Column(TypeName = "numeric(18,2)")] public decimal Amount { get; set; }
    public DateTimeOffset TransactionDate { get; set; }
    [MaxLength(250)] public string? Description { get; set; }
    public Guid RecordedByUserId { get; set; }
    public Guid ClientTransactionId { get; set; }
    public bool IsReversal { get; set; }
    public Guid? ReversedContributionId { get; set; }
    public int Version { get; set; } = 1;
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
}

public class LoanApplication
{
    public Guid Id { get; set; } = Guid.NewGuid();
    public Guid GroupId { get; set; }
    public Guid MemberId { get; set; }
    [Column(TypeName = "numeric(18,2)")] public decimal RequestedAmount { get; set; }
    [MaxLength(250)] public string Purpose { get; set; } = string.Empty;
    public int DurationMonths { get; set; }
    [Column(TypeName = "numeric(5,2)")] public decimal ProposedInterestRate { get; set; }
    [MaxLength(20)] public string Status { get; set; } = "PENDING";
    public Guid? ReviewedByUserId { get; set; }
    [MaxLength(250)] public string? ReviewNote { get; set; }
    public DateTimeOffset? ReviewedAt { get; set; }
    public Guid ClientTransactionId { get; set; }
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
}

public class Loan
{
    public Guid Id { get; set; } = Guid.NewGuid();
    public Guid ApplicationId { get; set; }
    public Guid GroupId { get; set; }
    public Guid MemberId { get; set; }
    [Column(TypeName = "numeric(18,2)")] public decimal PrincipalAmount { get; set; }
    [Column(TypeName = "numeric(5,2)")] public decimal InterestRate { get; set; }
    [Column(TypeName = "numeric(18,2)")] public decimal TotalPayable { get; set; }
    [Column(TypeName = "numeric(18,2)")] public decimal AmountRepaid { get; set; }
    [Column(TypeName = "numeric(18,2)")] public decimal OutstandingBalance { get; set; }
    public int DurationMonths { get; set; }
    public DateTimeOffset DisbursedDate { get; set; }
    public DateTimeOffset DueDate { get; set; }
    [MaxLength(20)] public string Status { get; set; } = "ACTIVE";
    public Guid ApprovedByUserId { get; set; }
    public int Version { get; set; } = 1;
}

public class LoanRepayment
{
    public Guid Id { get; set; } = Guid.NewGuid();
    public Guid LoanId { get; set; }
    public Guid GroupId { get; set; }
    public Guid MemberId { get; set; }
    [Column(TypeName = "numeric(18,2)")] public decimal Amount { get; set; }
    public DateTimeOffset PaymentDate { get; set; }
    [MaxLength(250)] public string? Notes { get; set; }
    public Guid RecordedByUserId { get; set; }
    public Guid ClientTransactionId { get; set; }
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
}

public class Meeting
{
    public Guid Id { get; set; } = Guid.NewGuid();
    public Guid GroupId { get; set; }
    [MaxLength(160)] public string Title { get; set; } = string.Empty;
    public DateTimeOffset MeetingDate { get; set; }
    [MaxLength(160)] public string Venue { get; set; } = string.Empty;
    public string? Agenda { get; set; }
    [MaxLength(20)] public string Status { get; set; } = "SCHEDULED";
    public Guid CreatedByUserId { get; set; }
}

public class AuditLog
{
    public Guid Id { get; set; } = Guid.NewGuid();
    public Guid GroupId { get; set; }
    public Guid ActorUserId { get; set; }
    [MaxLength(60)] public string Action { get; set; } = string.Empty;
    [MaxLength(60)] public string EntityType { get; set; } = string.Empty;
    public Guid EntityId { get; set; }
    public string Details { get; set; } = string.Empty;
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
}
