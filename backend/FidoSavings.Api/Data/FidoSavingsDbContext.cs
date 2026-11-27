using FidoSavings.Api.Entities;
using Microsoft.EntityFrameworkCore;

namespace FidoSavings.Api.Data;

public class FidoSavingsDbContext : DbContext
{
    public FidoSavingsDbContext(DbContextOptions<FidoSavingsDbContext> options) : base(options) { }

    public DbSet<User> Users => Set<User>();
    public DbSet<SavingsGroup> SavingsGroups => Set<SavingsGroup>();
    public DbSet<GroupMember> GroupMembers => Set<GroupMember>();
    public DbSet<ContributionType> ContributionTypes => Set<ContributionType>();
    public DbSet<Contribution> Contributions => Set<Contribution>();
    public DbSet<LoanApplication> LoanApplications => Set<LoanApplication>();
    public DbSet<Loan> Loans => Set<Loan>();
    public DbSet<LoanRepayment> LoanRepayments => Set<LoanRepayment>();
    public DbSet<Meeting> Meetings => Set<Meeting>();
    public DbSet<AuditLog> AuditLogs => Set<AuditLog>();

    protected override void OnModelCreating(ModelBuilder modelBuilder)
    {
        modelBuilder.Entity<User>().HasIndex(u => u.PhoneNumber).IsUnique();
        modelBuilder.Entity<SavingsGroup>().HasIndex(g => g.GroupCode).IsUnique();
        modelBuilder.Entity<GroupMember>().HasIndex(m => new { m.GroupId, m.UserId }).IsUnique();
        modelBuilder.Entity<Contribution>().HasIndex(c => c.ClientTransactionId).IsUnique();
        modelBuilder.Entity<LoanApplication>().HasIndex(a => a.ClientTransactionId).IsUnique();
        modelBuilder.Entity<LoanRepayment>().HasIndex(r => r.ClientTransactionId).IsUnique();
    }
}
