package com.example.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface FidoSavingsApiService {

    @POST("api/auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<AuthResponse>

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<AuthResponse>

    @POST("api/auth/verify-otp")
    suspend fun verifyOtp(@Body request: VerifyOtpRequest): Response<AuthResponse>

    @POST("api/auth/reset-password")
    suspend fun resetPassword(@Body request: ResetPasswordRequest): Response<Unit>

    @GET("api/groups")
    suspend fun getMyGroups(): Response<List<GroupDto>>

    @POST("api/groups")
    suspend fun createGroup(@Body request: CreateGroupRequest): Response<GroupDto>

    @POST("api/groups/join")
    suspend fun joinGroup(@Body request: JoinGroupRequest): Response<GroupDto>

    @POST("api/contributions")
    suspend fun recordContribution(@Body request: RecordContributionRequest): Response<Unit>

    @POST("api/loans/applications")
    suspend fun submitLoanApplication(@Body request: LoanApplicationRequest): Response<Unit>

    @POST("api/loans/applications/{applicationId}/review")
    suspend fun reviewLoanApplication(
        @Path("applicationId") applicationId: String,
        @Body request: ReviewLoanRequest
    ): Response<Unit>

    @POST("api/loans/repayments")
    suspend fun recordRepayment(@Body request: RecordRepaymentRequest): Response<Unit>

    @POST("api/sync/push")
    suspend fun pushSync(@Body request: SyncPushRequest): Response<SyncPushResponse>
}
