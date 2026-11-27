package com.example.data.remote

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class RegisterRequest(
    val fullName: String,
    val phoneNumber: String,
    val email: String = "",
    val password: String
)

@JsonClass(generateAdapter = true)
data class LoginRequest(
    val phoneNumber: String,
    val password: String
)

@JsonClass(generateAdapter = true)
data class VerifyOtpRequest(
    val phoneNumber: String,
    val otpCode: String
)

@JsonClass(generateAdapter = true)
data class ResetPasswordRequest(
    val phoneNumber: String,
    val otpCode: String,
    val newPassword: String
)

@JsonClass(generateAdapter = true)
data class AuthResponse(
    val token: String,
    val userId: String,
    val fullName: String,
    val phoneNumber: String,
    val memberCode: String,
    val isVerified: Boolean
)

@JsonClass(generateAdapter = true)
data class CreateGroupRequest(
    val name: String,
    val description: String,
    val location: String,
    val contributionFrequency: String,
    val defaultContributionAmount: String,
    val defaultInterestRate: String,
    val loanMaxMultiplier: Int
)

@JsonClass(generateAdapter = true)
data class JoinGroupRequest(
    val groupCode: String
)

@JsonClass(generateAdapter = true)
data class GroupDto(
    val id: String,
    val name: String,
    val groupCode: String,
    val description: String,
    val location: String,
    val contributionFrequency: String,
    val defaultContributionAmount: String,
    val defaultInterestRate: String,
    val loanMaxMultiplier: Int,
    val currency: String
)

@JsonClass(generateAdapter = true)
data class RecordContributionRequest(
    val groupId: String,
    val memberId: String,
    val contributionTypeId: String,
    val amount: String,
    val transactionDateIso: String,
    val description: String,
    val clientTransactionId: String
)

@JsonClass(generateAdapter = true)
data class LoanApplicationRequest(
    val groupId: String,
    val memberId: String,
    val requestedAmount: String,
    val purpose: String,
    val durationMonths: Int,
    val clientTransactionId: String
)

@JsonClass(generateAdapter = true)
data class ReviewLoanRequest(
    val approved: Boolean,
    val interestRatePercent: String,
    val reviewNote: String
)

@JsonClass(generateAdapter = true)
data class RecordRepaymentRequest(
    val loanId: String,
    val amount: String,
    val paymentDateIso: String,
    val notes: String,
    val clientTransactionId: String
)

@JsonClass(generateAdapter = true)
data class SyncMutationDto(
    val id: String,
    val entityType: String,
    val entityId: String,
    val clientTransactionId: String,
    val operation: String,
    val payloadJson: String
)

@JsonClass(generateAdapter = true)
data class SyncPushRequest(
    val deviceId: String,
    val mutations: List<SyncMutationDto>
)

@JsonClass(generateAdapter = true)
data class SyncResultItemDto(
    val mutationId: String,
    val clientTransactionId: String,
    val status: String, // APPLIED, DUPLICATE_IGNORED, CONFLICT, REJECTED
    val message: String?
)

@JsonClass(generateAdapter = true)
data class SyncPushResponse(
    val syncedAtIso: String,
    val results: List<SyncResultItemDto>
)
