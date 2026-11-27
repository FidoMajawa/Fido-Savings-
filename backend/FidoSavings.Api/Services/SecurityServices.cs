using System.IdentityModel.Tokens.Jwt;
using System.Security.Claims;
using System.Security.Cryptography;
using System.Text;
using FidoSavings.Api.Data;
using FidoSavings.Api.Entities;
using Microsoft.EntityFrameworkCore;
using Microsoft.IdentityModel.Tokens;

namespace FidoSavings.Api.Services;

public class PasswordHasherService
{
    private const int Iterations = 100_000;

    public (string Hash, string Salt) HashPassword(string password)
    {
        var saltBytes = RandomNumberGenerator.GetBytes(16);
        var hashBytes = Rfc2898DeriveBytes.Pbkdf2(password, saltBytes, Iterations, HashAlgorithmName.SHA256, 32);
        return (Convert.ToHexString(hashBytes), Convert.ToHexString(saltBytes));
    }

    public bool Verify(string password, string storedHashHex, string storedSaltHex)
    {
        var saltBytes = Convert.FromHexString(storedSaltHex);
        var expectedBytes = Convert.FromHexString(storedHashHex);
        var actualBytes = Rfc2898DeriveBytes.Pbkdf2(password, saltBytes, Iterations, HashAlgorithmName.SHA256, 32);
        return CryptographicOperations.FixedTimeEquals(actualBytes, expectedBytes);
    }
}

public class JwtTokenService
{
    private readonly IConfiguration _config;

    public JwtTokenService(IConfiguration config) => _config = config;

    public string GenerateToken(User user)
    {
        var keyStr = Environment.GetEnvironmentVariable("JWT_SIGNING_KEY")
            ?? _config["Jwt:Key"]
            ?? throw new InvalidOperationException("JWT_SIGNING_KEY is not configured.");

        var key = new SymmetricSecurityKey(Encoding.UTF8.GetBytes(keyStr));
        var creds = new SigningCredentials(key, SecurityAlgorithms.HmacSha256);

        var claims = new[]
        {
            new Claim(JwtRegisteredClaimNames.Sub, user.Id.ToString()),
            new Claim("phone", user.PhoneNumber),
            new Claim("name", user.FullName)
        };

        var token = new JwtSecurityToken(
            issuer: _config["Jwt:Issuer"] ?? "FidoSavings.Api",
            audience: _config["Jwt:Audience"] ?? "FidoSavings.Mobile",
            claims: claims,
            expires: DateTime.UtcNow.AddHours(24),
            signingCredentials: creds
        );

        return new JwtSecurityTokenHandler().WriteToken(token);
    }
}

public class GroupAuthorizationService
{
    private readonly FidoSavingsDbContext _db;
    public GroupAuthorizationService(FidoSavingsDbContext db) => _db = db;

    public async Task<GroupMember?> RequireRoleAsync(Guid groupId, Guid userId, params string[] allowedRoles)
    {
        var member = await _db.GroupMembers
            .FirstOrDefaultAsync(m => m.GroupId == groupId && m.UserId == userId && m.Status == "ACTIVE");

        if (member is null) return null;
        if (allowedRoles.Length == 0) return member;
        return member.Roles.Any(r => allowedRoles.Contains(r, StringComparer.OrdinalIgnoreCase)) ? member : null;
    }
}
