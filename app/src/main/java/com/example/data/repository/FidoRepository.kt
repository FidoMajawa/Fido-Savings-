package com.example.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.core.ContributionFrequency
import com.example.core.DateUtils
import com.example.core.GroupRole
import com.example.core.LoanApplicationStatus
import com.example.core.LoanStatus
import com.example.core.MalawiPhoneUtils
import com.example.core.MeetingStatus
import com.example.core.MembershipStatus
import com.example.core.MoneyFormatter
import com.example.core.NotificationType
import com.example.core.PasswordSecurity
import com.example.core.RolePermissions
import com.example.core.SyncStatus
import com.example.data.local.AuditLogEntity
import com.example.data.local.ContributionEntity
import com.example.data.local.ContributionTypeEntity
import com.example.data.local.FidoSavingsDao
import com.example.data.local.GroupEntity
import com.example.data.local.GroupMemberEntity
import com.example.data.local.LoanApplicationEntity
import com.example.data.local.LoanEntity
import com.example.data.local.LoanRepaymentEntity
import com.example.data.local.MeetingAttendanceEntity
import com.example.data.local.MeetingEntity
import com.example.data.local.MeetingMinuteEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.SyncQueueEntity
import com.example.data.local.UserEntity
import com.example.data.prefs.SessionPreferences
import com.example.data.prefs.SessionState
import com.example.data.remote.CreateGroupRequest
import com.example.data.remote.LoginRequest
import com.example.data.remote.NetworkModule
import com.example.data.remote.RegisterRequest
import com.example.data.remote.SyncMutationDto
import com.example.data.remote.SyncPushRequest
import com.example.services.FidoNotificationHelper
import com.example.services.GeneratedReportData
import com.example.services.ReportRow
import com.example.services.ReportType
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.math.BigDecimal

sealed class RepoResult<out T> {
    data class Success<T>(val data: T, val message: String = "") : RepoResult<T>()
    data class Error(val message: String) : RepoResult<Nothing>()
}

data class SyncSummary(
    val syncedCount: Int,
    val duplicateSkippedCount: Int,
    val conflictCount: Int,
    val failedCount: Int,
    val message: String
)

class FidoRepository(
    private val context: Context,
    private val dao: FidoSavingsDao,
    val prefs: SessionPreferences,
    private val networkModule: NetworkModule,
    private val notificationHelper: FidoNotificationHelper
) {

    val sessionFlow: Flow<SessionState> = prefs.sessionFlow
    val syncQueueFlow: Flow<List<SyncQueueEntity>> = dao.observeSyncQueue()

    fun observeUser(userId: String): Flow<UserEntity?> = dao.observeUser(userId)
    fun observeGroupsForUser(userId: String): Flow<List<GroupEntity>> = dao.observeGroupsForUser(userId)
    fun observeGroup(groupId: String): Flow<GroupEntity?> = dao.observeGroup(groupId)
    fun observeMembers(groupId: String): Flow<List<GroupMemberEntity>> = dao.observeGroupMembers(groupId)
    fun observeMembership(groupId: String, userId: String): Flow<GroupMemberEntity?> =
        dao.observeMembership(groupId, userId)
    fun observeContributionTypes(groupId: String): Flow<List<ContributionTypeEntity>> =
        dao.observeContributionTypes(groupId)
    fun observeContributions(groupId: String): Flow<List<ContributionEntity>> =
        dao.observeGroupContributions(groupId)
    fun observeLoanApplications(groupId: String): Flow<List<LoanApplicationEntity>> =
        dao.observeLoanApplications(groupId)
    fun observeLoans(groupId: String): Flow<List<LoanEntity>> = dao.observeGroupLoans(groupId)
    fun observeRepayments(groupId: String): Flow<List<LoanRepaymentEntity>> =
        dao.observeGroupRepayments(groupId)
    fun observeMeetings(groupId: String): Flow<List<MeetingEntity>> = dao.observeMeetings(groupId)
    fun observeAttendance(meetingId: String): Flow<List<MeetingAttendanceEntity>> =
        dao.observeAttendanceForMeeting(meetingId)
    fun observeMinutes(meetingId: String): Flow<MeetingMinuteEntity?> =
        dao.observeMinutesForMeeting(meetingId)
    fun observeNotifications(userId: String): Flow<List<NotificationEntity>> =
        dao.observeNotifications(userId)
    fun observeAuditLogs(groupId: String): Flow<List<AuditLogEntity>> = dao.observeAuditLogs(groupId)

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    // ==================== AUTHENTICATION ====================

    suspend fun register(
        fullName: String,
        rawPhone: String,
        email: String,
        password: String
    ): RepoResult<String> {
        val cleanName = fullName.trim()
        if (cleanName.length < 3) return RepoResult.Error("Enter your full name (at least 3 characters).")
        if (!MalawiPhoneUtils.isValidMalawiPhone(rawPhone)) {
            return RepoResult.Error("Enter a valid Malawi mobile number (e.g. 0999123456 or +265888123456).")
        }
        if (password.length < 6) {
            return RepoResult.Error("Password must be at least 6 characters long.")
        }

        val normalizedPhone = MalawiPhoneUtils.normalize(rawPhone)
        val existing = dao.getUserByPhone(normalizedPhone)
        if (existing != null) {
            return RepoResult.Error("An account with ${MalawiPhoneUtils.formatDisplay(normalizedPhone)} already exists.")
        }

        val salt = PasswordSecurity.generateSalt()
        val hash = PasswordSecurity.hashPassword(password, salt)
        val userId = PasswordSecurity.newUuid()
        val memberCode = PasswordSecurity.generateMemberNumber()

        // Try remote registration if reachable, otherwise register locally + verify OTP
        val session = prefs.current()
        if (!session.isOfflineSimulated && isNetworkAvailable()) {
            runCatching {
                networkModule.createApiService(session.backendBaseUrl)
                    .register(RegisterRequest(cleanName, normalizedPhone, email.trim(), password))
            }
        }

        val user = UserEntity(
            id = userId,
            fullName = cleanName,
            phoneNumber = normalizedPhone,
            memberCode = memberCode,
            email = email.trim(),
            passwordHash = hash,
            passwordSalt = salt,
            isVerified = false
        )
        dao.insertUser(user)

        val otpCode = (100000..999999).random().toString()
        prefs.setPendingOtp(normalizedPhone, otpCode)
        notificationHelper.postLocalAlert(
            title = "Fido Savings OTP Code",
            message = "Your verification code is $otpCode for ${MalawiPhoneUtils.formatDisplay(normalizedPhone)}."
        )
        return RepoResult.Success(otpCode, "OTP sent to ${MalawiPhoneUtils.formatDisplay(normalizedPhone)}")
    }

    suspend fun verifyOtp(rawPhone: String, enteredCode: String): RepoResult<UserEntity> {
        val normalizedPhone = MalawiPhoneUtils.normalize(rawPhone)
        val session = prefs.current()
        val user = dao.getUserByPhone(normalizedPhone)
            ?: return RepoResult.Error("Account not found for $normalizedPhone.")

        if (enteredCode.trim().length != 6) {
            return RepoResult.Error("Enter the 6-digit verification code.")
        }
        if (session.pendingOtpCode != null && enteredCode.trim() != session.pendingOtpCode) {
            return RepoResult.Error("Incorrect OTP code. Please check the code and try again.")
        }

        val verifiedUser = user.copy(isVerified = true)
        dao.updateUser(verifiedUser)
        prefs.setPendingOtp(null, null)
        prefs.saveAuthSession(
            userId = verifiedUser.id,
            phone = verifiedUser.phoneNumber,
            token = "local-jwt-${PasswordSecurity.newUuid()}",
            activeGroupId = session.activeGroupId
        )
        return RepoResult.Success(verifiedUser, "Phone verified successfully.")
    }

    suspend fun resendOtp(rawPhone: String): RepoResult<String> {
        val normalizedPhone = MalawiPhoneUtils.normalize(rawPhone)
        val otpCode = (100000..999999).random().toString()
        prefs.setPendingOtp(normalizedPhone, otpCode)
        notificationHelper.postLocalAlert(
            title = "Fido Savings OTP Code",
            message = "Your new verification code is $otpCode."
        )
        return RepoResult.Success(otpCode, "New OTP sent.")
    }

    suspend fun login(rawPhone: String, password: String): RepoResult<UserEntity> {
        if (!MalawiPhoneUtils.isValidMalawiPhone(rawPhone)) {
            return RepoResult.Error("Enter a valid Malawi phone number (e.g. 0999123456).")
        }
        if (password.isBlank()) {
            return RepoResult.Error("Enter your password.")
        }

        val normalizedPhone = MalawiPhoneUtils.normalize(rawPhone)
        val session = prefs.current()

        // Try remote backend first when online
        if (!session.isOfflineSimulated && isNetworkAvailable()) {
            val remoteResp = runCatching {
                networkModule.createApiService(session.backendBaseUrl)
                    .login(LoginRequest(normalizedPhone, password))
            }.getOrNull()

            if (remoteResp != null && remoteResp.isSuccessful && remoteResp.body() != null) {
                val body = remoteResp.body()!!
                val salt = PasswordSecurity.generateSalt()
                val localUser = UserEntity(
                    id = body.userId,
                    fullName = body.fullName,
                    phoneNumber = body.phoneNumber,
                    memberCode = body.memberCode,
                    passwordHash = PasswordSecurity.hashPassword(password, salt),
                    passwordSalt = salt,
                    isVerified = body.isVerified
                )
                dao.insertUser(localUser)
                prefs.saveAuthSession(localUser.id, localUser.phoneNumber, body.token, session.activeGroupId)
                return RepoResult.Success(localUser, "Signed in via server.")
            }
        }

        val user = dao.getUserByPhone(normalizedPhone)
            ?: return RepoResult.Error("No account found for ${MalawiPhoneUtils.formatDisplay(normalizedPhone)}. Register or load the Demo Workspace.")

        if (!PasswordSecurity.verifyPassword(password, user.passwordSalt, user.passwordHash)) {
            return RepoResult.Error("Incorrect password. Please try again.")
        }

        if (!user.isVerified) {
            val otpCode = (100000..999999).random().toString()
            prefs.setPendingOtp(user.phoneNumber, otpCode)
            return RepoResult.Error("OTP_REQUIRED:$otpCode")
        }

        prefs.saveAuthSession(
            userId = user.id,
            phone = user.phoneNumber,
            token = "offline-jwt-${PasswordSecurity.newUuid()}",
            activeGroupId = session.activeGroupId
        )
        return RepoResult.Success(user, "Welcome back, ${user.fullName}!")
    }

    suspend fun requestPasswordReset(rawPhone: String): RepoResult<String> {
        if (!MalawiPhoneUtils.isValidMalawiPhone(rawPhone)) {
            return RepoResult.Error("Enter a valid Malawi phone number.")
        }
        val normalized = MalawiPhoneUtils.normalize(rawPhone)
        dao.getUserByPhone(normalized)
            ?: return RepoResult.Error("No account found with that phone number.")

        val otpCode = (100000..999999).random().toString()
        prefs.setPendingOtp(normalized, otpCode)
        notificationHelper.postLocalAlert("Password Reset Code", "Use OTP $otpCode to reset your Fido Savings password.")
        return RepoResult.Success(otpCode, "Reset code sent to ${MalawiPhoneUtils.formatDisplay(normalized)}")
    }

    suspend fun resetPassword(rawPhone: String, otp: String, newPassword: String): RepoResult<Unit> {
        if (newPassword.length < 6) {
            return RepoResult.Error("New password must be at least 6 characters.")
        }
        val normalized = MalawiPhoneUtils.normalize(rawPhone)
        val session = prefs.current()
        if (session.pendingOtpCode != null && otp.trim() != session.pendingOtpCode) {
            return RepoResult.Error("Invalid reset OTP code.")
        }
        val user = dao.getUserByPhone(normalized) ?: return RepoResult.Error("User not found.")
        val newSalt = PasswordSecurity.generateSalt()
        val newHash = PasswordSecurity.hashPassword(newPassword, newSalt)
        dao.updateUser(user.copy(passwordHash = newHash, passwordSalt = newSalt, isVerified = true))
        prefs.setPendingOtp(null, null)
        return RepoResult.Success(Unit, "Password updated. You can now sign in.")
    }

    suspend fun updateProfile(userId: String, fullName: String, email: String): RepoResult<Unit> {
        if (fullName.trim().length < 3) return RepoResult.Error("Name must be at least 3 characters.")
        val user = dao.getUserById(userId) ?: return RepoResult.Error("User not found.")
        dao.updateUser(user.copy(fullName = fullName.trim(), email = email.trim()))
        return RepoResult.Success(Unit, "Profile updated.")
    }

    suspend fun logout() {
        prefs.clearSession()
    }

    // ==================== GROUPS & MEMBERSHIP ====================

    suspend fun selectActiveGroup(groupId: String) {
        prefs.setActiveGroupId(groupId)
    }

    suspend fun createGroup(
        userId: String,
        name: String,
        location: String,
        description: String,
        frequency: ContributionFrequency,
        defaultContribution: BigDecimal,
        defaultInterestRate: BigDecimal,
        loanMaxMultiplier: Int
    ): RepoResult<GroupEntity> {
        if (name.trim().length < 3) return RepoResult.Error("Group name must be at least 3 characters.")
        if (defaultContribution <= BigDecimal.ZERO) return RepoResult.Error("Contribution amount must be greater than MWK 0.")
        if (defaultInterestRate < BigDecimal.ZERO || defaultInterestRate > BigDecimal("100")) {
            return RepoResult.Error("Interest rate must be between 0% and 100%.")
        }

        val user = dao.getUserById(userId) ?: return RepoResult.Error("Signed-in user not found.")
        val groupId = PasswordSecurity.newUuid()
        val groupCode = PasswordSecurity.generateGroupCode(name)
        val group = GroupEntity(
            id = groupId,
            name = name.trim(),
            groupCode = groupCode,
            description = description.trim().ifEmpty { "Community savings & VSLA group" },
            location = location.trim().ifEmpty { "Lilongwe, Malawi" },
            contributionFrequency = frequency,
            defaultContributionAmount = defaultContribution,
            defaultInterestRate = defaultInterestRate,
            loanMaxMultiplier = loanMaxMultiplier.coerceIn(1, 10),
            createdByUserId = user.id,
            syncStatus = SyncStatus.PENDING_CREATE
        )
        dao.insertGroup(group)

        // Founder receives leadership roles to configure group, then delegates as needed
        val founderMembership = GroupMemberEntity(
            id = PasswordSecurity.newUuid(),
            groupId = groupId,
            userId = user.id,
            fullName = user.fullName,
            phoneNumber = user.phoneNumber,
            memberNumber = user.memberCode,
            roles = listOf(GroupRole.ADMIN, GroupRole.TREASURER, GroupRole.CHAIRPERSON),
            status = MembershipStatus.ACTIVE,
            syncStatus = SyncStatus.PENDING_CREATE
        )
        dao.insertMember(founderMembership)

        seedDefaultContributionTypes(groupId)
        enqueueSync(
            entityType = "GROUP",
            entityId = groupId,
            clientTransactionId = PasswordSecurity.newUuid(),
            operation = "CREATE",
            payload = JSONObject().apply {
                put("id", groupId)
                put("name", group.name)
                put("groupCode", group.groupCode)
                put("location", group.location)
                put("frequency", group.contributionFrequency.name)
                put("defaultAmount", group.defaultContributionAmount.toPlainString())
                put("interestRate", group.defaultInterestRate.toPlainString())
            }
        )
        logAudit(groupId, user.id, user.fullName, "GROUP_CREATED", "Group", groupId, "Created group ${group.name} ($groupCode)")
        prefs.setActiveGroupId(groupId)
        return RepoResult.Success(group, "Group created! Share code $groupCode with members.")
    }

    suspend fun joinGroupByCode(userId: String, rawCode: String): RepoResult<GroupEntity> {
        val code = rawCode.trim().uppercase()
        if (code.length < 4) return RepoResult.Error("Enter a valid group invitation code.")

        val user = dao.getUserById(userId) ?: return RepoResult.Error("User not found.")
        val group = dao.getGroupByCode(code)
            ?: return RepoResult.Error("No group found locally with code '$code'. Sync with server or verify the code.")

        val existing = dao.getMembership(group.id, userId)
        if (existing != null && existing.status == MembershipStatus.ACTIVE) {
            prefs.setActiveGroupId(group.id)
            return RepoResult.Success(group, "Already an active member of ${group.name}.")
        }

        val member = GroupMemberEntity(
            id = existing?.id ?: PasswordSecurity.newUuid(),
            groupId = group.id,
            userId = user.id,
            fullName = user.fullName,
            phoneNumber = user.phoneNumber,
            memberNumber = user.memberCode,
            roles = listOf(GroupRole.MEMBER),
            status = MembershipStatus.ACTIVE,
            syncStatus = SyncStatus.PENDING_CREATE
        )
        dao.insertMember(member)
        logAudit(group.id, user.id, user.fullName, "MEMBER_JOINED", "GroupMember", member.id, "${user.fullName} joined via invite code $code")
        prefs.setActiveGroupId(group.id)
        return RepoResult.Success(group, "Joined ${group.name}!")
    }

    suspend fun updateGroupRules(
        actorUserId: String,
        groupId: String,
        frequency: ContributionFrequency,
        defaultAmount: BigDecimal,
        interestRate: BigDecimal,
        loanMultiplier: Int
    ): RepoResult<Unit> {
        val actor = dao.getMembership(groupId, actorUserId)
            ?: return RepoResult.Error("Membership not found.")
        if (!RolePermissions.canManageGroup(actor.roles)) {
            return RepoResult.Error("Only Group Administrators can change group rules.")
        }
        val group = dao.getGroupById(groupId) ?: return RepoResult.Error("Group not found.")
        val updated = group.copy(
            contributionFrequency = frequency,
            defaultContributionAmount = defaultAmount,
            defaultInterestRate = interestRate,
            loanMaxMultiplier = loanMultiplier.coerceIn(1, 10),
            syncStatus = SyncStatus.PENDING_UPDATE
        )
        dao.updateGroup(updated)
        logAudit(
            groupId, actorUserId, actor.fullName, "GROUP_RULES_UPDATED", "Group", groupId,
            "Rules: ${frequency.label}, ${MoneyFormatter.formatMwk(defaultAmount)}, ${interestRate}% loan interest"
        )
        return RepoResult.Success(Unit, "Group contribution & loan rules updated.")
    }

    suspend fun registerMember(
        actorUserId: String,
        groupId: String,
        fullName: String,
        rawPhone: String,
        roles: List<GroupRole>
    ): RepoResult<GroupMemberEntity> {
        val actor = dao.getMembership(groupId, actorUserId)
            ?: return RepoResult.Error("Membership not found.")
        if (!RolePermissions.canManageMembers(actor.roles)) {
            return RepoResult.Error("Only Group Administrators can register members.")
        }
        if (fullName.trim().length < 3) return RepoResult.Error("Enter member full name.")
        if (!MalawiPhoneUtils.isValidMalawiPhone(rawPhone)) {
            return RepoResult.Error("Enter a valid Malawi phone number (e.g. 0999... or 0888...).")
        }

        val normalizedPhone = MalawiPhoneUtils.normalize(rawPhone)
        val duplicate = dao.getMemberByPhone(groupId, normalizedPhone)
        if (duplicate != null && duplicate.status != MembershipStatus.REMOVED) {
            return RepoResult.Error("Member with phone ${MalawiPhoneUtils.formatDisplay(normalizedPhone)} is already in this group.")
        }

        // Link to existing user or create pending local user stub
        val linkedUser = dao.getUserByPhone(normalizedPhone) ?: UserEntity(
            id = PasswordSecurity.newUuid(),
            fullName = fullName.trim(),
            phoneNumber = normalizedPhone,
            memberCode = PasswordSecurity.generateMemberNumber(),
            passwordHash = PasswordSecurity.hashPassword("Fido1234!", PasswordSecurity.generateSalt().also {}),
            passwordSalt = PasswordSecurity.generateSalt(),
            isVerified = true
        ).also {
            val salt = PasswordSecurity.generateSalt()
            val fixed = it.copy(
                passwordSalt = salt,
                passwordHash = PasswordSecurity.hashPassword("Fido1234!", salt)
            )
            dao.insertUser(fixed)
        }

        val assignedRoles = roles.ifEmpty { listOf(GroupRole.MEMBER) }
        val member = GroupMemberEntity(
            id = PasswordSecurity.newUuid(),
            groupId = groupId,
            userId = linkedUser.id,
            fullName = fullName.trim(),
            phoneNumber = normalizedPhone,
            memberNumber = linkedUser.memberCode,
            roles = assignedRoles,
            status = MembershipStatus.ACTIVE,
            syncStatus = SyncStatus.PENDING_CREATE
        )
        dao.insertMember(member)
        logAudit(
            groupId, actorUserId, actor.fullName, "MEMBER_REGISTERED", "GroupMember", member.id,
            "Registered ${member.fullName} (${member.memberNumber}) as ${assignedRoles.joinToString { it.shortLabel }}"
        )
        return RepoResult.Success(member, "${member.fullName} added to group.")
    }

    suspend fun updateMemberRolesAndStatus(
        actorUserId: String,
        groupId: String,
        targetMemberId: String,
        newRoles: List<GroupRole>,
        newStatus: MembershipStatus
    ): RepoResult<Unit> {
        val actor = dao.getMembership(groupId, actorUserId)
            ?: return RepoResult.Error("Actor membership not found.")
        if (!RolePermissions.canManageMembers(actor.roles)) {
            return RepoResult.Error("Only Group Administrators can assign roles or manage membership.")
        }
        val target = dao.getMemberById(targetMemberId) ?: return RepoResult.Error("Member not found.")
        val safeRoles = newRoles.ifEmpty { listOf(GroupRole.MEMBER) }
        dao.updateMember(target.copy(roles = safeRoles, status = newStatus, syncStatus = SyncStatus.PENDING_UPDATE))
        logAudit(
            groupId, actorUserId, actor.fullName, "MEMBER_UPDATED", "GroupMember", target.id,
            "Updated ${target.fullName}: roles=[${safeRoles.joinToString { it.shortLabel }}], status=${newStatus.label}"
        )
        return RepoResult.Success(Unit, "Updated ${target.fullName}'s roles & status.")
    }

    // ==================== CONTRIBUTIONS & SAVINGS ====================

    suspend fun recordContribution(
        actorUserId: String,
        groupId: String,
        memberId: String,
        contributionTypeId: String,
        amount: BigDecimal,
        transactionDate: Long,
        description: String
    ): RepoResult<ContributionEntity> {
        val actor = dao.getMembership(groupId, actorUserId)
            ?: return RepoResult.Error("Membership not found.")
        if (!RolePermissions.canRecordContributions(actor.roles)) {
            return RepoResult.Error("Only the Treasurer or Group Administrator can record contributions.")
        }
        if (amount <= BigDecimal.ZERO) {
            return RepoResult.Error("Contribution amount must be greater than MWK 0.")
        }
        val member = dao.getMemberById(memberId) ?: return RepoResult.Error("Selected member not found.")
        if (member.status != MembershipStatus.ACTIVE) {
            return RepoResult.Error("Cannot record contribution for a ${member.status.label.lowercase()} member.")
        }
        val types = dao.getContributionTypes(groupId)
        val type = types.find { it.id == contributionTypeId }
            ?: return RepoResult.Error("Contribution category not found.")

        val clientTxId = PasswordSecurity.newUuid()
        if (dao.countContributionByClientTxId(clientTxId) > 0) {
            return RepoResult.Error("Duplicate transaction prevented.")
        }

        val entity = ContributionEntity(
            id = PasswordSecurity.newUuid(),
            groupId = groupId,
            memberId = member.id,
            memberName = member.fullName,
            contributionTypeId = type.id,
            contributionTypeName = type.name,
            amount = amount,
            transactionDate = transactionDate,
            description = description.trim().ifEmpty { "${type.name} deposit" },
            recordedByUserId = actorUserId,
            recordedByName = actor.fullName,
            clientTransactionId = clientTxId,
            syncStatus = SyncStatus.PENDING_CREATE
        )
        dao.insertContribution(entity)
        enqueueSync(
            entityType = "CONTRIBUTION",
            entityId = entity.id,
            clientTransactionId = clientTxId,
            operation = "CREATE",
            payload = JSONObject().apply {
                put("groupId", groupId)
                put("memberId", member.id)
                put("typeId", type.id)
                put("amount", amount.toPlainString())
                put("dateIso", DateUtils.formatIso(transactionDate))
                put("description", entity.description)
                put("clientTransactionId", clientTxId)
            }
        )
        logAudit(
            groupId, actorUserId, actor.fullName, "CONTRIBUTION_RECORDED", "Contribution", entity.id,
            "Recorded ${MoneyFormatter.formatMwk(amount)} (${type.name}) for ${member.fullName}"
        )
        addNotification(
            userId = member.userId,
            groupId = groupId,
            title = "Contribution Recorded",
            message = "${MoneyFormatter.formatMwk(amount)} for ${type.name} was added by ${actor.fullName}.",
            type = NotificationType.FINANCIAL_UPDATE
        )
        return RepoResult.Success(entity, "Recorded ${MoneyFormatter.formatMwk(amount)} for ${member.fullName}.")
    }

    suspend fun reverseContribution(
        actorUserId: String,
        groupId: String,
        originalContributionId: String,
        reason: String
    ): RepoResult<ContributionEntity> {
        val actor = dao.getMembership(groupId, actorUserId)
            ?: return RepoResult.Error("Membership not found.")
        if (!RolePermissions.canReverseTransaction(actor.roles)) {
            return RepoResult.Error("Only an authorized Treasurer or Administrator can issue reversal entries.")
        }
        val original = dao.getContributionById(originalContributionId)
            ?: return RepoResult.Error("Original contribution record not found.")
        if (original.isReversal) {
            return RepoResult.Error("A reversal entry cannot be reversed again.")
        }
        if (dao.countReversalForContribution(original.id) > 0) {
            return RepoResult.Error("This contribution has already been reversed.")
        }
        if (reason.trim().length < 4) {
            return RepoResult.Error("Provide a clear reason for the reversal adjustment.")
        }

        val clientTxId = PasswordSecurity.newUuid()
        val reversal = ContributionEntity(
            id = PasswordSecurity.newUuid(),
            groupId = groupId,
            memberId = original.memberId,
            memberName = original.memberName,
            contributionTypeId = original.contributionTypeId,
            contributionTypeName = "${original.contributionTypeName} (Reversal)",
            amount = original.amount.negate(),
            transactionDate = System.currentTimeMillis(),
            description = "Reversal: ${reason.trim()} (Ref ${original.id.take(6)})",
            recordedByUserId = actorUserId,
            recordedByName = actor.fullName,
            clientTransactionId = clientTxId,
            isReversal = true,
            reversedContributionId = original.id,
            syncStatus = SyncStatus.PENDING_CREATE
        )
        dao.insertContribution(reversal)
        enqueueSync(
            entityType = "CONTRIBUTION_REVERSAL",
            entityId = reversal.id,
            clientTransactionId = clientTxId,
            operation = "CREATE",
            payload = JSONObject().apply {
                put("groupId", groupId)
                put("originalContributionId", original.id)
                put("amount", reversal.amount.toPlainString())
                put("reason", reason.trim())
                put("clientTransactionId", clientTxId)
            }
        )
        logAudit(
            groupId, actorUserId, actor.fullName, "CONTRIBUTION_REVERSED", "Contribution", reversal.id,
            "Reversed ${MoneyFormatter.formatMwk(original.amount)} for ${original.memberName}: ${reason.trim()}"
        )
        return RepoResult.Success(reversal, "Reversal adjustment posted; original record preserved.")
    }

    // ==================== LOANS & REPAYMENTS ====================

    suspend fun submitLoanApplication(
        actorUserId: String,
        groupId: String,
        requestedAmount: BigDecimal,
        purpose: String,
        durationMonths: Int
    ): RepoResult<LoanApplicationEntity> {
        val member = dao.getMembership(groupId, actorUserId)
            ?: return RepoResult.Error("You must be an active group member to apply for a loan.")
        if (member.status != MembershipStatus.ACTIVE) {
            return RepoResult.Error("Suspended members cannot apply for loans.")
        }
        if (requestedAmount <= BigDecimal.ZERO) {
            return RepoResult.Error("Loan amount must be greater than MWK 0.")
        }
        if (purpose.trim().length < 4) {
            return RepoResult.Error("Describe the purpose of your loan.")
        }
        val group = dao.getGroupById(groupId) ?: return RepoResult.Error("Group not found.")

        val clientTxId = PasswordSecurity.newUuid()
        val app = LoanApplicationEntity(
            id = PasswordSecurity.newUuid(),
            groupId = groupId,
            memberId = member.id,
            memberName = member.fullName,
            requestedAmount = requestedAmount,
            purpose = purpose.trim(),
            durationMonths = durationMonths.coerceIn(1, 24),
            proposedInterestRate = group.defaultInterestRate,
            status = LoanApplicationStatus.PENDING,
            clientTransactionId = clientTxId,
            syncStatus = SyncStatus.PENDING_CREATE
        )
        dao.insertLoanApplication(app)
        enqueueSync(
            entityType = "LOAN_APPLICATION",
            entityId = app.id,
            clientTransactionId = clientTxId,
            operation = "CREATE",
            payload = JSONObject().apply {
                put("groupId", groupId)
                put("memberId", member.id)
                put("requestedAmount", requestedAmount.toPlainString())
                put("purpose", app.purpose)
                put("durationMonths", app.durationMonths)
                put("clientTransactionId", clientTxId)
            }
        )
        logAudit(
            groupId, actorUserId, member.fullName, "LOAN_APPLIED", "LoanApplication", app.id,
            "Requested ${MoneyFormatter.formatMwk(requestedAmount)} for ${app.durationMonths} months (${app.purpose})"
        )
        return RepoResult.Success(app, "Loan application submitted for Chairperson review.")
    }

    suspend fun reviewLoanApplication(
        actorUserId: String,
        groupId: String,
        applicationId: String,
        approved: Boolean,
        interestRatePercent: BigDecimal,
        reviewNote: String
    ): RepoResult<Unit> {
        val actor = dao.getMembership(groupId, actorUserId)
            ?: return RepoResult.Error("Membership not found.")
        if (!RolePermissions.canApproveLoans(actor.roles)) {
            return RepoResult.Error("Only the Chairperson or Administrator can approve or reject loans.")
        }
        val app = dao.getLoanApplicationById(applicationId)
            ?: return RepoResult.Error("Loan application not found.")
        if (app.status != LoanApplicationStatus.PENDING) {
            return RepoResult.Error("This application has already been ${app.status.label.lowercase()}.")
        }
        if (interestRatePercent < BigDecimal.ZERO || interestRatePercent > BigDecimal("100")) {
            return RepoResult.Error("Interest rate must be between 0% and 100%.")
        }

        val now = System.currentTimeMillis()
        val newStatus = if (approved) LoanApplicationStatus.APPROVED else LoanApplicationStatus.REJECTED
        dao.updateLoanApplicationDecision(
            id = app.id,
            status = newStatus,
            reviewerId = actorUserId,
            reviewerName = actor.fullName,
            note = reviewNote.trim().ifEmpty { if (approved) "Approved by leadership" else "Declined" },
            reviewedAt = now,
            syncStatus = SyncStatus.PENDING_UPDATE
        )

        if (approved) {
            val totalPayable = MoneyFormatter.calculateLoanTotal(app.requestedAmount, interestRatePercent)
            val loan = LoanEntity(
                id = PasswordSecurity.newUuid(),
                applicationId = app.id,
                groupId = groupId,
                memberId = app.memberId,
                memberName = app.memberName,
                principalAmount = app.requestedAmount,
                interestRate = interestRatePercent,
                totalPayable = totalPayable,
                amountRepaid = BigDecimal.ZERO,
                outstandingBalance = totalPayable,
                durationMonths = app.durationMonths,
                disbursedDate = now,
                dueDate = DateUtils.addMonths(now, app.durationMonths),
                status = LoanStatus.ACTIVE,
                approvedByUserId = actorUserId,
                syncStatus = SyncStatus.PENDING_CREATE
            )
            dao.insertLoan(loan)
            logAudit(
                groupId, actorUserId, actor.fullName, "LOAN_APPROVED", "Loan", loan.id,
                "Approved ${MoneyFormatter.formatMwk(app.requestedAmount)} at ${interestRatePercent}% for ${app.memberName}. Total payable: ${MoneyFormatter.formatMwk(totalPayable)}"
            )
        } else {
            logAudit(
                groupId, actorUserId, actor.fullName, "LOAN_REJECTED", "LoanApplication", app.id,
                "Rejected ${MoneyFormatter.formatMwk(app.requestedAmount)} for ${app.memberName}: ${reviewNote.trim()}"
            )
        }

        val applicantMember = dao.getMemberById(app.memberId)
        if (applicantMember != null) {
            val title = if (approved) "Loan Approved!" else "Loan Application Update"
            val msg = if (approved) {
                "Your loan of ${MoneyFormatter.formatMwk(app.requestedAmount)} at ${interestRatePercent}% interest was approved by ${actor.fullName}."
            } else {
                "Your loan request of ${MoneyFormatter.formatMwk(app.requestedAmount)} was not approved. Note: ${reviewNote.trim()}"
            }
            addNotification(applicantMember.userId, groupId, title, msg, NotificationType.LOAN_APPROVAL)
            notificationHelper.postLocalAlert(title, msg)
        }
        return RepoResult.Success(Unit, if (approved) "Loan approved & disbursed." else "Loan application rejected.")
    }

    suspend fun recordLoanRepayment(
        actorUserId: String,
        groupId: String,
        loanId: String,
        amount: BigDecimal,
        paymentDate: Long,
        notes: String
    ): RepoResult<LoanRepaymentEntity> {
        val actor = dao.getMembership(groupId, actorUserId)
            ?: return RepoResult.Error("Membership not found.")
        if (!RolePermissions.canRecordRepayments(actor.roles)) {
            return RepoResult.Error("Only the Treasurer or Administrator can record loan repayments.")
        }
        val loan = dao.getLoanById(loanId) ?: return RepoResult.Error("Loan record not found.")
        if (loan.status == LoanStatus.PAID) {
            return RepoResult.Error("This loan is already fully repaid.")
        }
        if (amount <= BigDecimal.ZERO) {
            return RepoResult.Error("Repayment amount must be greater than MWK 0.")
        }
        if (amount > loan.outstandingBalance) {
            return RepoResult.Error("Amount exceeds outstanding balance of ${MoneyFormatter.formatMwk(loan.outstandingBalance)}.")
        }

        val clientTxId = PasswordSecurity.newUuid()
        if (dao.countRepaymentByClientTxId(clientTxId) > 0) {
            return RepoResult.Error("Duplicate repayment prevented.")
        }

        val repayment = LoanRepaymentEntity(
            id = PasswordSecurity.newUuid(),
            loanId = loan.id,
            groupId = groupId,
            memberId = loan.memberId,
            memberName = loan.memberName,
            amount = amount,
            paymentDate = paymentDate,
            notes = notes.trim().ifEmpty { "Loan installment payment" },
            recordedByUserId = actorUserId,
            recordedByName = actor.fullName,
            clientTransactionId = clientTxId,
            syncStatus = SyncStatus.PENDING_CREATE
        )
        dao.insertRepayment(repayment)

        val newRepaid = loan.amountRepaid.add(amount)
        val newBalance = loan.totalPayable.subtract(newRepaid).coerceAtLeast(BigDecimal.ZERO)
        val newStatus = if (newBalance.compareTo(BigDecimal.ZERO) == 0) LoanStatus.PAID else loan.status
        dao.updateLoan(
            loan.copy(
                amountRepaid = newRepaid,
                outstandingBalance = newBalance,
                status = newStatus,
                syncStatus = SyncStatus.PENDING_UPDATE
            )
        )

        enqueueSync(
            entityType = "LOAN_REPAYMENT",
            entityId = repayment.id,
            clientTransactionId = clientTxId,
            operation = "CREATE",
            payload = JSONObject().apply {
                put("loanId", loan.id)
                put("groupId", groupId)
                put("amount", amount.toPlainString())
                put("paymentDateIso", DateUtils.formatIso(paymentDate))
                put("clientTransactionId", clientTxId)
            }
        )
        logAudit(
            groupId, actorUserId, actor.fullName, "REPAYMENT_RECORDED", "LoanRepayment", repayment.id,
            "Recorded ${MoneyFormatter.formatMwk(amount)} repayment for ${loan.memberName}. Remaining balance: ${MoneyFormatter.formatMwk(newBalance)}"
        )

        val borrower = dao.getMemberById(loan.memberId)
        if (borrower != null) {
            addNotification(
                userId = borrower.userId,
                groupId = groupId,
                title = "Loan Repayment Confirmed",
                message = "Payment of ${MoneyFormatter.formatMwk(amount)} received. Remaining balance: ${MoneyFormatter.formatMwk(newBalance)}.",
                type = NotificationType.FINANCIAL_UPDATE
            )
        }
        return RepoResult.Success(repayment, "Repayment recorded. Balance: ${MoneyFormatter.formatMwk(newBalance)}.")
    }

    // ==================== MEETINGS & MINUTES ====================

    suspend fun scheduleMeeting(
        actorUserId: String,
        groupId: String,
        title: String,
        meetingDate: Long,
        venue: String,
        agenda: String
    ): RepoResult<MeetingEntity> {
        val actor = dao.getMembership(groupId, actorUserId)
            ?: return RepoResult.Error("Membership not found.")
        if (!RolePermissions.canManageMeetings(actor.roles)) {
            return RepoResult.Error("Only the Chairperson or Administrator can schedule group meetings.")
        }
        if (title.trim().length < 3) return RepoResult.Error("Enter a meeting title.")

        val meeting = MeetingEntity(
            id = PasswordSecurity.newUuid(),
            groupId = groupId,
            title = title.trim(),
            meetingDate = meetingDate,
            venue = venue.trim().ifEmpty { "Community Hall" },
            agenda = agenda.trim().ifEmpty { "Monthly savings collection, loan review & updates" },
            status = MeetingStatus.SCHEDULED,
            createdByUserId = actorUserId,
            syncStatus = SyncStatus.PENDING_CREATE
        )
        dao.insertMeeting(meeting)
        logAudit(groupId, actorUserId, actor.fullName, "MEETING_SCHEDULED", "Meeting", meeting.id, "Scheduled '${meeting.title}' at ${meeting.venue}")
        addNotification(
            userId = actorUserId,
            groupId = groupId,
            title = "Meeting Scheduled: ${meeting.title}",
            message = "${DateUtils.formatShortDate(meetingDate)} at ${meeting.venue}. Agenda: ${meeting.agenda}",
            type = NotificationType.MEETING_REMINDER
        )
        notificationHelper.postLocalAlert("Meeting Scheduled", "${meeting.title} on ${DateUtils.formatShortDate(meetingDate)}")
        return RepoResult.Success(meeting, "Meeting scheduled.")
    }

    suspend fun saveMeetingRecords(
        actorUserId: String,
        groupId: String,
        meeting: MeetingEntity,
        presentMemberIds: Set<String>,
        allMembers: List<GroupMemberEntity>,
        summary: String,
        decisions: String,
        approvedFinancialActivities: String
    ): RepoResult<Unit> {
        val actor = dao.getMembership(groupId, actorUserId)
            ?: return RepoResult.Error("Membership not found.")
        if (!RolePermissions.canManageMeetings(actor.roles)) {
            return RepoResult.Error("Only the Chairperson or Administrator can record meeting minutes.")
        }
        val attendances = allMembers.map { m ->
            MeetingAttendanceEntity(
                id = "${meeting.id}_${m.id}",
                meetingId = meeting.id,
                memberId = m.id,
                memberName = m.fullName,
                isPresent = m.id in presentMemberIds
            )
        }
        dao.insertAttendances(attendances)

        val minute = MeetingMinuteEntity(
            id = PasswordSecurity.newUuid(),
            meetingId = meeting.id,
            summary = summary.trim().ifEmpty { "Group meeting held with ${presentMemberIds.size} of ${allMembers.size} members present." },
            decisions = decisions.trim().ifEmpty { "No formal resolutions recorded." },
            approvedFinancialActivities = approvedFinancialActivities.trim().ifEmpty { "Routine savings & loan collections verified." },
            recordedByUserId = actorUserId,
            recordedByName = actor.fullName,
            syncStatus = SyncStatus.PENDING_CREATE
        )
        dao.insertMeetingMinute(minute)
        dao.updateMeeting(meeting.copy(status = MeetingStatus.COMPLETED, syncStatus = SyncStatus.PENDING_UPDATE))
        logAudit(
            groupId, actorUserId, actor.fullName, "MEETING_MINUTES_SAVED", "Meeting", meeting.id,
            "Saved minutes & attendance (${presentMemberIds.size}/${allMembers.size}) for '${meeting.title}'"
        )
        return RepoResult.Success(Unit, "Attendance & meeting minutes saved.")
    }

    // ==================== NOTIFICATIONS ====================

    suspend fun sendAnnouncement(
        actorUserId: String,
        groupId: String?,
        title: String,
        message: String,
        type: NotificationType
    ): RepoResult<Unit> {
        if (title.isBlank() || message.isBlank()) return RepoResult.Error("Enter title and message.")
        addNotification(actorUserId, groupId, title.trim(), message.trim(), type)
        notificationHelper.postLocalAlert(title.trim(), message.trim())
        return RepoResult.Success(Unit, "Notification sent.")
    }

    suspend fun markNotificationRead(id: String) = dao.markNotificationRead(id)
    suspend fun markAllNotificationsRead(userId: String) = dao.markAllNotificationsRead(userId)

    // ==================== OFFLINE SYNC ENGINE ====================

    suspend fun syncPendingChanges(): SyncSummary {
        val session = prefs.current()
        val pending = dao.getPendingSyncItems()
        if (session.isOfflineSimulated || !isNetworkAvailable()) {
            return SyncSummary(
                syncedCount = 0,
                duplicateSkippedCount = 0,
                conflictCount = 0,
                failedCount = pending.size,
                message = "Offline mode active. ${pending.size} pending changes are safely queued in Room."
            )
        }

        if (pending.isEmpty()) {
            prefs.setLastSyncTimestamp(System.currentTimeMillis())
            return SyncSummary(0, 0, 0, 0, "All records are up to date.")
        }

        val api = networkModule.createApiService(session.backendBaseUrl)
        val req = SyncPushRequest(
            deviceId = "android-${session.userId ?: "device"}",
            mutations = pending.map {
                SyncMutationDto(
                    id = it.id,
                    entityType = it.entityType,
                    entityId = it.entityId,
                    clientTransactionId = it.clientTransactionId,
                    operation = it.operation,
                    payloadJson = it.payloadJson
                )
            }
        )

        return try {
            val response = api.pushSync(req)
            if (response.isSuccessful && response.body() != null) {
                var synced = 0
                var dupes = 0
                var conflicts = 0
                for (res in response.body()!!.results) {
                    val queueItem = pending.find { it.id == res.mutationId } ?: continue
                    when (res.status) {
                        "APPLIED" -> {
                            synced++
                            markEntitySynced(queueItem)
                            dao.deleteSyncQueueItem(queueItem.id)
                        }
                        "DUPLICATE_IGNORED" -> {
                            dupes++
                            markEntitySynced(queueItem)
                            dao.deleteSyncQueueItem(queueItem.id)
                        }
                        "CONFLICT" -> {
                            conflicts++
                            dao.markSyncItemError(queueItem.id, "CONFLICT", res.message ?: "Server version conflict")
                        }
                        else -> {
                            dao.markSyncItemError(queueItem.id, "FAILED", res.message ?: "Rejected by server")
                        }
                    }
                }
                prefs.setLastSyncTimestamp(System.currentTimeMillis())
                SyncSummary(
                    syncedCount = synced,
                    duplicateSkippedCount = dupes,
                    conflictCount = conflicts,
                    failedCount = 0,
                    message = "Synced $synced items ($dupes duplicates prevented, $conflicts conflicts)."
                )
            } else {
                pending.forEach {
                    dao.markSyncItemError(it.id, "FAILED", "HTTP ${response.code()}")
                }
                SyncSummary(0, 0, 0, pending.size, "Server returned HTTP ${response.code()}. Local changes preserved.")
            }
        } catch (ex: Exception) {
            pending.forEach {
                dao.markSyncItemError(it.id, "FAILED", ex.localizedMessage ?: "Backend unreachable")
            }
            SyncSummary(
                syncedCount = 0,
                duplicateSkippedCount = 0,
                conflictCount = 0,
                failedCount = pending.size,
                message = "Backend server unreachable (${session.backendBaseUrl}). ${pending.size} changes saved offline."
            )
        }
    }

    suspend fun resolveConflictItem(queueId: String, discardLocal: Boolean) {
        if (discardLocal) {
            dao.deleteSyncQueueItem(queueId)
        } else {
            val items = dao.getPendingSyncItems()
            items.find { it.id == queueId }?.let {
                dao.updateSyncQueueItem(it.copy(status = "PENDING", lastError = null))
            }
        }
    }

    private suspend fun markEntitySynced(item: SyncQueueEntity) {
        when (item.entityType) {
            "CONTRIBUTION", "CONTRIBUTION_REVERSAL" -> dao.updateContributionSyncStatus(item.entityId, SyncStatus.SYNCED)
            "LOAN_REPAYMENT" -> dao.updateRepaymentSyncStatus(item.entityId, SyncStatus.SYNCED)
        }
    }

    // ==================== REPORT DATA BUILDER ====================

    fun buildReportData(
        reportType: ReportType,
        group: GroupEntity,
        currentMember: GroupMemberEntity,
        members: List<GroupMemberEntity>,
        contributions: List<ContributionEntity>,
        loans: List<LoanEntity>,
        repayments: List<LoanRepaymentEntity>
    ): GeneratedReportData {
        val period = DateUtils.formatMonthYear(System.currentTimeMillis())
        return when (reportType) {
            ReportType.INDIVIDUAL_MEMBER_STATEMENT -> {
                val myContribs = contributions.filter { it.memberId == currentMember.id }
                val myLoans = loans.filter { it.memberId == currentMember.id }
                val totalSaved = myContribs.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.amount) }
                val outstandingLoan = myLoans.fold(BigDecimal.ZERO) { acc, l -> acc.add(l.outstandingBalance) }
                val rows = myContribs.map {
                    ReportRow(
                        DateUtils.formatShortDate(it.transactionDate),
                        it.contributionTypeName,
                        it.description,
                        MoneyFormatter.formatMwk(it.amount)
                    )
                }
                GeneratedReportData(
                    reportType = reportType,
                    groupName = group.name,
                    groupCode = group.groupCode,
                    generatedBy = "${currentMember.fullName} (${currentMember.memberNumber})",
                    periodLabel = period,
                    summaryMetrics = listOf(
                        "Total Personal Savings" to MoneyFormatter.formatMwk(totalSaved),
                        "Outstanding Loan Balance" to MoneyFormatter.formatMwk(outstandingLoan),
                        "Contribution Entries" to "${myContribs.size}",
                        "Active Loans" to "${myLoans.count { it.status != LoanStatus.PAID }}"
                    ),
                    columns = listOf("Date", "Category", "Description", "Amount (MWK)"),
                    rows = rows,
                    totalHighlightLabel = "NET PERSONAL SAVINGS",
                    totalHighlightValue = MoneyFormatter.formatMwk(totalSaved)
                )
            }

            ReportType.GROUP_CONTRIBUTION_REPORT -> {
                val totalGroup = contributions.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.amount) }
                val byMember = members.map { m ->
                    val sum = contributions.filter { it.memberId == m.id }
                        .fold(BigDecimal.ZERO) { acc, c -> acc.add(c.amount) }
                    val count = contributions.count { it.memberId == m.id }
                    ReportRow(m.memberNumber, m.fullName, "$count deposits", MoneyFormatter.formatMwk(sum))
                }
                GeneratedReportData(
                    reportType = reportType,
                    groupName = group.name,
                    groupCode = group.groupCode,
                    generatedBy = currentMember.fullName,
                    periodLabel = period,
                    summaryMetrics = listOf(
                        "Total Group Contributions" to MoneyFormatter.formatMwk(totalGroup),
                        "Contributing Members" to "${members.count { it.status == MembershipStatus.ACTIVE }}",
                        "Default Contribution" to MoneyFormatter.formatMwk(group.defaultContributionAmount),
                        "Frequency" to group.contributionFrequency.label
                    ),
                    columns = listOf("Member ID", "Full Name", "Entries", "Total Saved"),
                    rows = byMember,
                    totalHighlightLabel = "TOTAL GROUP CONTRIBUTIONS",
                    totalHighlightValue = MoneyFormatter.formatMwk(totalGroup)
                )
            }

            ReportType.LOAN_REPORT -> {
                val totalDisbursed = loans.fold(BigDecimal.ZERO) { acc, l -> acc.add(l.principalAmount) }
                val totalOutstanding = loans.fold(BigDecimal.ZERO) { acc, l -> acc.add(l.outstandingBalance) }
                val rows = loans.map { l ->
                    ReportRow(
                        l.memberName,
                        "${l.interestRate.stripTrailingZeros().toPlainString()}% • ${l.durationMonths}m",
                        l.status.label,
                        MoneyFormatter.formatMwk(l.outstandingBalance)
                    )
                }
                GeneratedReportData(
                    reportType = reportType,
                    groupName = group.name,
                    groupCode = group.groupCode,
                    generatedBy = currentMember.fullName,
                    periodLabel = period,
                    summaryMetrics = listOf(
                        "Total Principal Disbursed" to MoneyFormatter.formatMwk(totalDisbursed),
                        "Outstanding Loan Book" to MoneyFormatter.formatMwk(totalOutstanding),
                        "Active Loans" to "${loans.count { it.status == LoanStatus.ACTIVE }}",
                        "Overdue Loans" to "${loans.count { it.status == LoanStatus.OVERDUE }}"
                    ),
                    columns = listOf("Borrower", "Terms", "Status", "Balance Due"),
                    rows = rows,
                    totalHighlightLabel = "TOTAL OUTSTANDING LOANS",
                    totalHighlightValue = MoneyFormatter.formatMwk(totalOutstanding)
                )
            }

            ReportType.REPAYMENT_REPORT -> {
                val totalCollected = repayments.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.amount) }
                val rows = repayments.map { r ->
                    ReportRow(
                        DateUtils.formatShortDate(r.paymentDate),
                        r.memberName,
                        r.recordedByName,
                        MoneyFormatter.formatMwk(r.amount)
                    )
                }
                GeneratedReportData(
                    reportType = reportType,
                    groupName = group.name,
                    groupCode = group.groupCode,
                    generatedBy = currentMember.fullName,
                    periodLabel = period,
                    summaryMetrics = listOf(
                        "Total Repayments Collected" to MoneyFormatter.formatMwk(totalCollected),
                        "Repayment Transactions" to "${repayments.size}",
                        "Fully Paid Loans" to "${loans.count { it.status == LoanStatus.PAID }}",
                        "Active Borrowers" to "${loans.count { it.status != LoanStatus.PAID }}"
                    ),
                    columns = listOf("Date", "Member", "Received By", "Amount (MWK)"),
                    rows = rows,
                    totalHighlightLabel = "TOTAL REPAYMENTS COLLECTED",
                    totalHighlightValue = MoneyFormatter.formatMwk(totalCollected)
                )
            }

            ReportType.MONTHLY_FINANCIAL_SUMMARY -> {
                val startMonth = DateUtils.startOfCurrentMonth()
                val monthlyContribs = contributions.filter { it.transactionDate >= startMonth }
                    .fold(BigDecimal.ZERO) { acc, c -> acc.add(c.amount) }
                val monthlyRepayments = repayments.filter { it.paymentDate >= startMonth }
                    .fold(BigDecimal.ZERO) { acc, r -> acc.add(r.amount) }
                val totalSavings = contributions.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.amount) }
                val totalOutstanding = loans.fold(BigDecimal.ZERO) { acc, l -> acc.add(l.outstandingBalance) }
                val netCash = monthlyContribs.add(monthlyRepayments)

                val categoryRows = contributions
                    .groupBy { it.contributionTypeName }
                    .map { (typeName, list) ->
                        val sum = list.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.amount) }
                        ReportRow(typeName, "${list.size} transactions", period, MoneyFormatter.formatMwk(sum))
                    }
                GeneratedReportData(
                    reportType = reportType,
                    groupName = group.name,
                    groupCode = group.groupCode,
                    generatedBy = currentMember.fullName,
                    periodLabel = period,
                    summaryMetrics = listOf(
                        "Monthly Contributions" to MoneyFormatter.formatMwk(monthlyContribs),
                        "Monthly Repayments" to MoneyFormatter.formatMwk(monthlyRepayments),
                        "Cumulative Group Savings" to MoneyFormatter.formatMwk(totalSavings),
                        "Outstanding Loan Book" to MoneyFormatter.formatMwk(totalOutstanding)
                    ),
                    columns = listOf("Category", "Activity", "Period", "Amount (MWK)"),
                    rows = categoryRows,
                    totalHighlightLabel = "MONTHLY TOTAL INFLOW",
                    totalHighlightValue = MoneyFormatter.formatMwk(netCash)
                )
            }

            ReportType.GROUP_TRANSACTION_STATEMENT -> {
                val rows = (contributions.map { c ->
                    Triple(
                        c.transactionDate,
                        ReportRow(
                            DateUtils.formatShortDate(c.transactionDate),
                            c.memberName,
                            c.contributionTypeName,
                            MoneyFormatter.formatMwk(c.amount)
                        ),
                        c.amount
                    )
                } + repayments.map { r ->
                    Triple(
                        r.paymentDate,
                        ReportRow(
                            DateUtils.formatShortDate(r.paymentDate),
                            r.memberName,
                            "Loan Repayment",
                            MoneyFormatter.formatMwk(r.amount)
                        ),
                        r.amount
                    )
                }).sortedByDescending { it.first }

                val totalVolume = rows.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.third) }
                GeneratedReportData(
                    reportType = reportType,
                    groupName = group.name,
                    groupCode = group.groupCode,
                    generatedBy = currentMember.fullName,
                    periodLabel = period,
                    summaryMetrics = listOf(
                        "Total Ledger Entries" to "${rows.size}",
                        "Contributions Count" to "${contributions.size}",
                        "Repayments Count" to "${repayments.size}",
                        "Currency" to "Malawian Kwacha (MWK)"
                    ),
                    columns = listOf("Date", "Member", "Type", "Amount (MWK)"),
                    rows = rows.map { it.second },
                    totalHighlightLabel = "TOTAL RECORDED INFLOWS",
                    totalHighlightValue = MoneyFormatter.formatMwk(totalVolume)
                )
            }
        }
    }

    // ==================== EXPLICIT DEMO SANDBOX WORKSPACE ====================

    /**
     * Explicit user-triggered workspace seed for offline evaluation in the Android emulator.
     * Writes real normalized records into Room DB so production UI never uses hardcoded lists.
     */
    suspend fun seedMalawiSampleWorkspace(): RepoResult<UserEntity> {
        val demoPhone = "+265999240101"
        val existingUser = dao.getUserByPhone(demoPhone)
        if (existingUser != null) {
            val groups = dao.getGroupByCode("FIDO-LLW-2026")
            prefs.saveAuthSession(existingUser.id, existingUser.phoneNumber, "demo-jwt-token", groups?.id)
            return RepoResult.Success(existingUser, "Loaded Lilongwe VSLA workspace.")
        }

        val salt = PasswordSecurity.generateSalt()
        val adminUser = UserEntity(
            id = "usr-chibanja-admin",
            fullName = "Chisomo Banda",
            phoneNumber = demoPhone,
            memberCode = "MEM-10421",
            email = "chisomo.banda@fidosavings.mw",
            passwordHash = PasswordSecurity.hashPassword("Fido2026!", salt),
            passwordSalt = salt,
            isVerified = true
        )
        val member2Salt = PasswordSecurity.generateSalt()
        val member2User = UserEntity(
            id = "usr-limbani",
            fullName = "Limbani Phiri",
            phoneNumber = "+265888310442",
            memberCode = "MEM-10422",
            passwordHash = PasswordSecurity.hashPassword("Fido2026!", member2Salt),
            passwordSalt = member2Salt,
            isVerified = true
        )
        val member3Salt = PasswordSecurity.generateSalt()
        val member3User = UserEntity(
            id = "usr-takondwa",
            fullName = "Takondwa Mwale",
            phoneNumber = "+265995812904",
            memberCode = "MEM-10423",
            passwordHash = PasswordSecurity.hashPassword("Fido2026!", member3Salt),
            passwordSalt = member3Salt,
            isVerified = true
        )
        val member4Salt = PasswordSecurity.generateSalt()
        val member4User = UserEntity(
            id = "usr-kondwani",
            fullName = "Kondwani Nkhoma",
            phoneNumber = "+265884509311",
            memberCode = "MEM-10424",
            passwordHash = PasswordSecurity.hashPassword("Fido2026!", member4Salt),
            passwordSalt = member4Salt,
            isVerified = true
        )
        dao.insertUser(adminUser)
        dao.insertUser(member2User)
        dao.insertUser(member3User)
        dao.insertUser(member4User)

        val groupId = "grp-lilongwe-unity"
        val group = GroupEntity(
            id = groupId,
            name = "Area 25 Unity VSLA",
            groupCode = "FIDO-LLW-2026",
            description = "Community savings and micro-loan cooperative in Area 25, Lilongwe.",
            location = "Area 25, Lilongwe",
            contributionFrequency = ContributionFrequency.MONTHLY,
            defaultContributionAmount = BigDecimal("25000.00"),
            defaultInterestRate = BigDecimal("10.00"),
            loanMaxMultiplier = 3,
            createdByUserId = adminUser.id,
            syncStatus = SyncStatus.SYNCED
        )
        dao.insertGroup(group)

        val m1 = GroupMemberEntity(
            id = "mem-1",
            groupId = groupId,
            userId = adminUser.id,
            fullName = adminUser.fullName,
            phoneNumber = adminUser.phoneNumber,
            memberNumber = adminUser.memberCode,
            roles = listOf(GroupRole.ADMIN, GroupRole.TREASURER, GroupRole.CHAIRPERSON),
            status = MembershipStatus.ACTIVE,
            syncStatus = SyncStatus.SYNCED
        )
        val m2 = GroupMemberEntity(
            id = "mem-2",
            groupId = groupId,
            userId = member2User.id,
            fullName = member2User.fullName,
            phoneNumber = member2User.phoneNumber,
            memberNumber = member2User.memberCode,
            roles = listOf(GroupRole.TREASURER),
            status = MembershipStatus.ACTIVE,
            syncStatus = SyncStatus.SYNCED
        )
        val m3 = GroupMemberEntity(
            id = "mem-3",
            groupId = groupId,
            userId = member3User.id,
            fullName = member3User.fullName,
            phoneNumber = member3User.phoneNumber,
            memberNumber = member3User.memberCode,
            roles = listOf(GroupRole.CHAIRPERSON),
            status = MembershipStatus.ACTIVE,
            syncStatus = SyncStatus.SYNCED
        )
        val m4 = GroupMemberEntity(
            id = "mem-4",
            groupId = groupId,
            userId = member4User.id,
            fullName = member4User.fullName,
            phoneNumber = member4User.phoneNumber,
            memberNumber = member4User.memberCode,
            roles = listOf(GroupRole.MEMBER),
            status = MembershipStatus.ACTIVE,
            syncStatus = SyncStatus.SYNCED
        )
        listOf(m1, m2, m3, m4).forEach { dao.insertMember(it) }

        val typeRegular = ContributionTypeEntity("ct-reg-$groupId", groupId, "Regular Savings", "Monthly member share savings", true)
        val typeEmergency = ContributionTypeEntity("ct-emg-$groupId", groupId, "Emergency Fund", "Community social & emergency safety net", true)
        val typeSpecial = ContributionTypeEntity("ct-spc-$groupId", groupId, "Special Contributions", "Annual project or harvest fund", false)
        val typeOther = ContributionTypeEntity("ct-oth-$groupId", groupId, "Other Group Contributions", "Admin fees & welfare", false)
        dao.insertContributionTypes(listOf(typeRegular, typeEmergency, typeSpecial, typeOther))

        val contribs = listOf(
            ContributionEntity("c-1", groupId, m1.id, m1.fullName, typeRegular.id, typeRegular.name, BigDecimal("50000.00"), DateUtils.daysAgo(62), "September regular savings", adminUser.id, adminUser.fullName, "seed-ctx-1", syncStatus = SyncStatus.SYNCED),
            ContributionEntity("c-2", groupId, m2.id, m2.fullName, typeRegular.id, typeRegular.name, BigDecimal("50000.00"), DateUtils.daysAgo(60), "September regular savings", adminUser.id, adminUser.fullName, "seed-ctx-2", syncStatus = SyncStatus.SYNCED),
            ContributionEntity("c-3", groupId, m3.id, m3.fullName, typeRegular.id, typeRegular.name, BigDecimal("75000.00"), DateUtils.daysAgo(34), "October regular savings", adminUser.id, adminUser.fullName, "seed-ctx-3", syncStatus = SyncStatus.SYNCED),
            ContributionEntity("c-4", groupId, m4.id, m4.fullName, typeEmergency.id, typeEmergency.name, BigDecimal("15000.00"), DateUtils.daysAgo(31), "Emergency welfare fund", adminUser.id, adminUser.fullName, "seed-ctx-4", syncStatus = SyncStatus.SYNCED),
            ContributionEntity("c-5", groupId, m1.id, m1.fullName, typeRegular.id, typeRegular.name, BigDecimal("50000.00"), DateUtils.daysAgo(8), "November regular share", adminUser.id, adminUser.fullName, "seed-ctx-5", syncStatus = SyncStatus.SYNCED),
            ContributionEntity("c-6", groupId, m2.id, m2.fullName, typeSpecial.id, typeSpecial.name, BigDecimal("40000.00"), DateUtils.daysAgo(4), "Maize mill cooperative fund", adminUser.id, adminUser.fullName, "seed-ctx-6", syncStatus = SyncStatus.SYNCED),
            ContributionEntity("c-7", groupId, m4.id, m4.fullName, typeRegular.id, typeRegular.name, BigDecimal("25000.00"), DateUtils.daysAgo(2), "November contribution", adminUser.id, adminUser.fullName, "seed-ctx-7", syncStatus = SyncStatus.SYNCED)
        )
        dao.upsertContributions(contribs)

        val approvedApp = LoanApplicationEntity(
            id = "la-1",
            groupId = groupId,
            memberId = m2.id,
            memberName = m2.fullName,
            requestedAmount = BigDecimal("120000.00"),
            purpose = "Groundnut & soya trading stock",
            durationMonths = 3,
            proposedInterestRate = BigDecimal("10.00"),
            status = LoanApplicationStatus.APPROVED,
            reviewedByUserId = m3.userId,
            reviewedByName = m3.fullName,
            reviewNote = "Approved in October meeting",
            reviewedAt = DateUtils.daysAgo(28),
            clientTransactionId = "seed-la-1",
            syncStatus = SyncStatus.SYNCED
        )
        val pendingApp = LoanApplicationEntity(
            id = "la-2",
            groupId = groupId,
            memberId = m4.id,
            memberName = m4.fullName,
            requestedAmount = BigDecimal("80000.00"),
            purpose = "Farm fertilizer inputs",
            durationMonths = 4,
            proposedInterestRate = BigDecimal("10.00"),
            status = LoanApplicationStatus.PENDING,
            clientTransactionId = "seed-la-2",
            syncStatus = SyncStatus.SYNCED
        )
        dao.insertLoanApplication(approvedApp)
        dao.insertLoanApplication(pendingApp)

        val loan1 = LoanEntity(
            id = "ln-1",
            applicationId = approvedApp.id,
            groupId = groupId,
            memberId = m2.id,
            memberName = m2.fullName,
            principalAmount = BigDecimal("120000.00"),
            interestRate = BigDecimal("10.00"),
            totalPayable = BigDecimal("132000.00"),
            amountRepaid = BigDecimal("44000.00"),
            outstandingBalance = BigDecimal("88000.00"),
            durationMonths = 3,
            disbursedDate = DateUtils.daysAgo(28),
            dueDate = DateUtils.daysFromNow(62),
            status = LoanStatus.ACTIVE,
            approvedByUserId = m3.userId,
            syncStatus = SyncStatus.SYNCED
        )
        dao.insertLoan(loan1)

        val rep1 = LoanRepaymentEntity(
            id = "rep-1",
            loanId = loan1.id,
            groupId = groupId,
            memberId = m2.id,
            memberName = m2.fullName,
            amount = BigDecimal("44000.00"),
            paymentDate = DateUtils.daysAgo(5),
            notes = "Installment 1 of 3",
            recordedByUserId = adminUser.id,
            recordedByName = adminUser.fullName,
            clientTransactionId = "seed-rep-1",
            syncStatus = SyncStatus.SYNCED
        )
        dao.insertRepayment(rep1)

        val meeting1 = MeetingEntity(
            id = "mtg-1",
            groupId = groupId,
            title = "November Monthly Share & Loan Review",
            meetingDate = DateUtils.daysFromNow(5),
            venue = "Area 25 Sector 4 Community Hall",
            agenda = "Review Kondwani loan request, verify November shares, plan December share-out",
            status = MeetingStatus.SCHEDULED,
            createdByUserId = adminUser.id,
            syncStatus = SyncStatus.SYNCED
        )
        dao.insertMeeting(meeting1)

        dao.insertNotifications(
            listOf(
                NotificationEntity(
                    id = "ntf-1",
                    userId = adminUser.id,
                    groupId = groupId,
                    title = "Pending Loan Request",
                    message = "Kondwani Nkhoma requested MWK 80,000.00 for farm fertilizer inputs.",
                    type = NotificationType.LOAN_APPROVAL
                ),
                NotificationEntity(
                    id = "ntf-2",
                    userId = adminUser.id,
                    groupId = groupId,
                    title = "Upcoming Group Meeting",
                    message = "Area 25 Unity VSLA meets on ${DateUtils.formatShortDate(meeting1.meetingDate)}.",
                    type = NotificationType.MEETING_REMINDER
                )
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                id = "aud-1",
                groupId = groupId,
                actorUserId = m3.userId,
                actorName = m3.fullName,
                action = "LOAN_APPROVED",
                entityType = "Loan",
                entityId = loan1.id,
                details = "Approved MWK 120,000.00 at 10% for Limbani Phiri",
                createdAt = DateUtils.daysAgo(28),
                syncStatus = SyncStatus.SYNCED
            )
        )

        prefs.saveAuthSession(adminUser.id, adminUser.phoneNumber, "demo-jwt-token", groupId)
        return RepoResult.Success(adminUser, "Loaded Area 25 Unity VSLA sample workspace.")
    }

    // ==================== HELPERS ====================

    private suspend fun seedDefaultContributionTypes(groupId: String) {
        val types = listOf(
            ContributionTypeEntity("ct-reg-$groupId", groupId, "Regular Savings", "Scheduled member savings deposit", true),
            ContributionTypeEntity("ct-emg-$groupId", groupId, "Emergency Contributions", "Welfare & emergency safety fund", true),
            ContributionTypeEntity("ct-spc-$groupId", groupId, "Special Contributions", "Seasonal or project-specific savings", false),
            ContributionTypeEntity("ct-oth-$groupId", groupId, "Other Group Contributions", "Penalties, registration & admin fees", false)
        )
        dao.insertContributionTypes(types)
    }

    private suspend fun enqueueSync(
        entityType: String,
        entityId: String,
        clientTransactionId: String,
        operation: String,
        payload: JSONObject
    ) {
        dao.insertSyncQueueItem(
            SyncQueueEntity(
                id = PasswordSecurity.newUuid(),
                entityType = entityType,
                entityId = entityId,
                clientTransactionId = clientTransactionId,
                operation = operation,
                payloadJson = payload.toString(),
                status = "PENDING"
            )
        )
    }

    private suspend fun logAudit(
        groupId: String,
        actorUserId: String,
        actorName: String,
        action: String,
        entityType: String,
        entityId: String,
        details: String
    ) {
        dao.insertAuditLog(
            AuditLogEntity(
                id = PasswordSecurity.newUuid(),
                groupId = groupId,
                actorUserId = actorUserId,
                actorName = actorName,
                action = action,
                entityType = entityType,
                entityId = entityId,
                details = details
            )
        )
    }

    private suspend fun addNotification(
        userId: String,
        groupId: String?,
        title: String,
        message: String,
        type: NotificationType
    ) {
        dao.insertNotification(
            NotificationEntity(
                id = PasswordSecurity.newUuid(),
                userId = userId,
                groupId = groupId,
                title = title,
                message = message,
                type = type
            )
        )
    }
}
