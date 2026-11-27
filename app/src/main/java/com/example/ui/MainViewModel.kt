package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FidoSavingsApp
import com.example.core.ContributionFrequency
import com.example.core.DateUtils
import com.example.core.GroupRole
import com.example.core.LoanApplicationStatus
import com.example.core.LoanStatus
import com.example.core.MembershipStatus
import com.example.core.MoneyFormatter
import com.example.core.NotificationType
import com.example.core.RolePermissions
import com.example.data.local.AuditLogEntity
import com.example.data.local.ContributionEntity
import com.example.data.local.ContributionTypeEntity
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
import com.example.data.prefs.SessionState
import com.example.data.repository.FidoRepository
import com.example.data.repository.RepoResult
import com.example.services.GeneratedReportData
import com.example.services.ReportType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.math.BigDecimal

data class MonthlyChartPoint(
    val label: String,
    val amount: BigDecimal
)

data class DashboardSummary(
    val totalGroupSavings: BigDecimal = BigDecimal.ZERO,
    val totalMonthlyContributions: BigDecimal = BigDecimal.ZERO,
    val totalOutstandingLoans: BigDecimal = BigDecimal.ZERO,
    val totalRepayments: BigDecimal = BigDecimal.ZERO,
    val activeMemberCount: Int = 0,
    val pendingLoanAppsCount: Int = 0,
    val myTotalSavings: BigDecimal = BigDecimal.ZERO,
    val myOutstandingLoans: BigDecimal = BigDecimal.ZERO,
    val myTotalRepayments: BigDecimal = BigDecimal.ZERO,
    val monthlySeries: List<MonthlyChartPoint> = emptyList()
)

data class FidoUiState(
    val isLoading: Boolean = true,
    val session: SessionState = SessionState(),
    val currentUser: UserEntity? = null,
    val userGroups: List<GroupEntity> = emptyList(),
    val activeGroup: GroupEntity? = null,
    val currentMembership: GroupMemberEntity? = null,
    val members: List<GroupMemberEntity> = emptyList(),
    val contributionTypes: List<ContributionTypeEntity> = emptyList(),
    val contributions: List<ContributionEntity> = emptyList(),
    val loanApplications: List<LoanApplicationEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val repayments: List<LoanRepaymentEntity> = emptyList(),
    val meetings: List<MeetingEntity> = emptyList(),
    val notifications: List<NotificationEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val syncQueue: List<SyncQueueEntity> = emptyList(),
    val dashboard: DashboardSummary = DashboardSummary(),
    val isPersonalDashboardMode: Boolean = false,
    val isSyncing: Boolean = false,
    val simulatedRolesOverride: List<GroupRole>? = null
) {
    val effectiveRoles: List<GroupRole>
        get() = simulatedRolesOverride ?: currentMembership?.roles ?: listOf(GroupRole.MEMBER)

    val unreadNotificationsCount: Int
        get() = notifications.count { !it.isRead }

    val pendingSyncCount: Int
        get() = syncQueue.size
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FidoSavingsApp
    private val repo: FidoRepository = app.repository
    private val pdfGenerator = app.pdfGenerator

    private val _isPersonalMode = MutableStateFlow(false)
    private val _isSyncing = MutableStateFlow(false)
    private val _rolesOverride = MutableStateFlow<List<GroupRole>?>(null)

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    private val _pendingOtpPhone = MutableStateFlow<String?>(null)
    val pendingOtpPhone = _pendingOtpPhone.asStateFlow()

    private val _demoOtpBanner = MutableStateFlow<String?>(null)
    val demoOtpBanner = _demoOtpBanner.asStateFlow()

    private val _lastGeneratedPdf = MutableStateFlow<Pair<File, String>?>(null)
    val lastGeneratedPdf = _lastGeneratedPdf.asStateFlow()

    private val sessionFlow = repo.sessionFlow

    private val userFlow = sessionFlow.flatMapLatest { session ->
        if (session.userId != null) repo.observeUser(session.userId) else flowOf(null)
    }

    private val userGroupsFlow = sessionFlow.flatMapLatest { session ->
        if (session.userId != null) repo.observeGroupsForUser(session.userId) else flowOf(emptyList())
    }

    private val activeGroupIdFlow = combine(sessionFlow, userGroupsFlow) { session, groups ->
        val selected = session.activeGroupId
        if (selected != null && groups.any { it.id == selected }) selected else groups.firstOrNull()?.id
    }

    private val activeGroupFlow = activeGroupIdFlow.flatMapLatest { gid ->
        if (gid != null) repo.observeGroup(gid) else flowOf(null)
    }

    private val membershipFlow = combine(activeGroupIdFlow, sessionFlow) { gid, s -> gid to s.userId }
        .flatMapLatest { (gid, uid) ->
            if (gid != null && uid != null) repo.observeMembership(gid, uid) else flowOf(null)
        }

    private val membersFlow = activeGroupIdFlow.flatMapLatest { gid ->
        if (gid != null) repo.observeMembers(gid) else flowOf(emptyList())
    }

    private val typesFlow = activeGroupIdFlow.flatMapLatest { gid ->
        if (gid != null) repo.observeContributionTypes(gid) else flowOf(emptyList())
    }

    private val contributionsFlow = activeGroupIdFlow.flatMapLatest { gid ->
        if (gid != null) repo.observeContributions(gid) else flowOf(emptyList())
    }

    private val loanAppsFlow = activeGroupIdFlow.flatMapLatest { gid ->
        if (gid != null) repo.observeLoanApplications(gid) else flowOf(emptyList())
    }

    private val loansFlow = activeGroupIdFlow.flatMapLatest { gid ->
        if (gid != null) repo.observeLoans(gid) else flowOf(emptyList())
    }

    private val repaymentsFlow = activeGroupIdFlow.flatMapLatest { gid ->
        if (gid != null) repo.observeRepayments(gid) else flowOf(emptyList())
    }

    private val meetingsFlow = activeGroupIdFlow.flatMapLatest { gid ->
        if (gid != null) repo.observeMeetings(gid) else flowOf(emptyList())
    }

    private val notificationsFlow = sessionFlow.flatMapLatest { session ->
        if (session.userId != null) repo.observeNotifications(session.userId) else flowOf(emptyList())
    }

    private val auditLogsFlow = activeGroupIdFlow.flatMapLatest { gid ->
        if (gid != null) repo.observeAuditLogs(gid) else flowOf(emptyList())
    }

    val uiState: StateFlow<FidoUiState> = combine(
        combine(sessionFlow, userFlow, userGroupsFlow, activeGroupFlow, membershipFlow) { s, u, gs, g, m ->
            BaseSlice(s, u, gs, g, m)
        },
        combine(membersFlow, typesFlow, contributionsFlow, loanAppsFlow, loansFlow) { ms, ts, cs, las, ls ->
            FinanceSlice(ms, ts, cs, las, ls)
        },
        combine(repaymentsFlow, meetingsFlow, notificationsFlow, auditLogsFlow, repo.syncQueueFlow) { rs, mtgs, ns, auds, sq ->
            ActivitySlice(rs, mtgs, ns, auds, sq)
        },
        combine(_isPersonalMode, _isSyncing, _rolesOverride) { p, sync, r ->
            Triple(p, sync, r)
        }
    ) { base, fin, act, flags ->
        val summary = computeDashboard(
            membership = base.membership,
            members = fin.members,
            contributions = fin.contributions,
            loanApps = fin.loanApps,
            loans = fin.loans,
            repayments = act.repayments
        )
        FidoUiState(
            isLoading = false,
            session = base.session,
            currentUser = base.user,
            userGroups = base.groups,
            activeGroup = base.activeGroup,
            currentMembership = base.membership,
            members = fin.members,
            contributionTypes = fin.types,
            contributions = fin.contributions,
            loanApplications = fin.loanApps,
            loans = fin.loans,
            repayments = act.repayments,
            meetings = act.meetings,
            notifications = act.notifications,
            auditLogs = act.auditLogs,
            syncQueue = act.syncQueue,
            dashboard = summary,
            isPersonalDashboardMode = flags.first,
            isSyncing = flags.second,
            simulatedRolesOverride = flags.third
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FidoUiState(isLoading = true)
    )

    private data class BaseSlice(
        val session: SessionState,
        val user: UserEntity?,
        val groups: List<GroupEntity>,
        val activeGroup: GroupEntity?,
        val membership: GroupMemberEntity?
    )

    private data class FinanceSlice(
        val members: List<GroupMemberEntity>,
        val types: List<ContributionTypeEntity>,
        val contributions: List<ContributionEntity>,
        val loanApps: List<LoanApplicationEntity>,
        val loans: List<LoanEntity>
    )

    private data class ActivitySlice(
        val repayments: List<LoanRepaymentEntity>,
        val meetings: List<MeetingEntity>,
        val notifications: List<NotificationEntity>,
        val auditLogs: List<AuditLogEntity>,
        val syncQueue: List<SyncQueueEntity>
    )

    private fun computeDashboard(
        membership: GroupMemberEntity?,
        members: List<GroupMemberEntity>,
        contributions: List<ContributionEntity>,
        loanApps: List<LoanApplicationEntity>,
        loans: List<LoanEntity>,
        repayments: List<LoanRepaymentEntity>
    ): DashboardSummary {
        val monthStart = DateUtils.startOfCurrentMonth()
        val totalGroupSavings = contributions.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.amount) }
        val totalMonthly = contributions.filter { it.transactionDate >= monthStart }
            .fold(BigDecimal.ZERO) { acc, c -> acc.add(c.amount) }
        val totalOutstanding = loans.fold(BigDecimal.ZERO) { acc, l -> acc.add(l.outstandingBalance) }
        val totalRepaid = repayments.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.amount) }
        val activeMembers = members.count { it.status == MembershipStatus.ACTIVE }
        val pendingApps = loanApps.count { it.status == LoanApplicationStatus.PENDING }

        val myId = membership?.id
        val mySavings = if (myId != null) {
            contributions.filter { it.memberId == myId }.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.amount) }
        } else BigDecimal.ZERO
        val myLoans = if (myId != null) {
            loans.filter { it.memberId == myId }.fold(BigDecimal.ZERO) { acc, l -> acc.add(l.outstandingBalance) }
        } else BigDecimal.ZERO
        val myRepaid = if (myId != null) {
            repayments.filter { it.memberId == myId }.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.amount) }
        } else BigDecimal.ZERO

        val groupedByMonth = contributions
            .groupBy { DateUtils.formatMonthYear(it.transactionDate) }
            .entries
            .take(5)
            .map { (month, items) ->
                MonthlyChartPoint(
                    label = month.take(3),
                    amount = items.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.amount) }
                )
            }
            .reversed()

        return DashboardSummary(
            totalGroupSavings = totalGroupSavings,
            totalMonthlyContributions = totalMonthly,
            totalOutstandingLoans = totalOutstanding,
            totalRepayments = totalRepaid,
            activeMemberCount = activeMembers,
            pendingLoanAppsCount = pendingApps,
            myTotalSavings = mySavings,
            myOutstandingLoans = myLoans,
            myTotalRepayments = myRepaid,
            monthlySeries = groupedByMonth
        )
    }

    // ==================== AUTH ACTIONS ====================

    fun register(
        fullName: String,
        phone: String,
        email: String,
        password: String,
        onNavigateToOtp: (String) -> Unit
    ) {
        viewModelScope.launch {
            when (val res = repo.register(fullName, phone, email, password)) {
                is RepoResult.Success -> {
                    _pendingOtpPhone.value = phone
                    _demoOtpBanner.value = res.data
                    emitMessage(res.message)
                    onNavigateToOtp(phone)
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun verifyOtp(phone: String, otp: String, onVerified: () -> Unit) {
        viewModelScope.launch {
            when (val res = repo.verifyOtp(phone, otp)) {
                is RepoResult.Success -> {
                    _demoOtpBanner.value = null
                    emitMessage(res.message)
                    onVerified()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun resendOtp(phone: String) {
        viewModelScope.launch {
            when (val res = repo.resendOtp(phone)) {
                is RepoResult.Success -> {
                    _demoOtpBanner.value = res.data
                    emitMessage(res.message)
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun login(phone: String, password: String, onNeedsOtp: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = repo.login(phone, password)) {
                is RepoResult.Success -> {
                    _rolesOverride.value = null
                    emitMessage(res.message)
                }
                is RepoResult.Error -> {
                    if (res.message.startsWith("OTP_REQUIRED:")) {
                        val code = res.message.substringAfter("OTP_REQUIRED:")
                        _pendingOtpPhone.value = phone
                        _demoOtpBanner.value = code
                        onNeedsOtp(phone)
                    } else {
                        emitMessage(res.message)
                    }
                }
            }
        }
    }

    fun requestPasswordReset(phone: String, onCodeSent: () -> Unit) {
        viewModelScope.launch {
            when (val res = repo.requestPasswordReset(phone)) {
                is RepoResult.Success -> {
                    _demoOtpBanner.value = res.data
                    emitMessage(res.message)
                    onCodeSent()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun resetPassword(phone: String, otp: String, newPassword: String, onDone: () -> Unit) {
        viewModelScope.launch {
            when (val res = repo.resetPassword(phone, otp, newPassword)) {
                is RepoResult.Success -> {
                    _demoOtpBanner.value = null
                    emitMessage(res.message)
                    onDone()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun loadDemoWorkspace() {
        viewModelScope.launch {
            when (val res = repo.seedMalawiSampleWorkspace()) {
                is RepoResult.Success -> {
                    _rolesOverride.value = null
                    emitMessage(res.message)
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun updateProfile(fullName: String, email: String) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            when (val res = repo.updateProfile(uid, fullName, email)) {
                is RepoResult.Success -> emitMessage(res.message)
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            _rolesOverride.value = null
            repo.logout()
            emitMessage("Signed out securely.")
        }
    }

    // ==================== DASHBOARD & ROLE VIEW ====================

    fun setPersonalDashboardMode(personal: Boolean) {
        _isPersonalMode.value = personal
    }

    fun setSimulatedRolePreview(role: GroupRole?) {
        _rolesOverride.value = role?.let { listOf(it) }
    }

    // ==================== GROUPS & MEMBERS ====================

    fun selectActiveGroup(groupId: String) {
        viewModelScope.launch {
            repo.selectActiveGroup(groupId)
        }
    }

    fun createGroup(
        name: String,
        location: String,
        description: String,
        frequency: ContributionFrequency,
        defaultAmountStr: String,
        interestRateStr: String,
        multiplier: Int,
        onCreated: () -> Unit
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        val amount = MoneyFormatter.parseMwk(defaultAmountStr)
        val rate = interestRateStr.toBigDecimalOrNull()
        if (amount == null || rate == null) {
            emitMessage("Enter valid numeric contribution amount and interest rate.")
            return
        }
        viewModelScope.launch {
            when (val res = repo.createGroup(uid, name, location, description, frequency, amount, rate, multiplier)) {
                is RepoResult.Success -> {
                    emitMessage(res.message)
                    onCreated()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun joinGroupByCode(code: String, onJoined: () -> Unit) {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            when (val res = repo.joinGroupByCode(uid, code)) {
                is RepoResult.Success -> {
                    emitMessage(res.message)
                    onJoined()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun updateGroupRules(
        frequency: ContributionFrequency,
        defaultAmountStr: String,
        interestRateStr: String,
        multiplier: Int,
        onUpdated: () -> Unit
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        val gid = uiState.value.activeGroup?.id ?: return
        val amount = MoneyFormatter.parseMwk(defaultAmountStr)
        val rate = interestRateStr.toBigDecimalOrNull()
        if (amount == null || rate == null) {
            emitMessage("Enter valid numeric rule values.")
            return
        }
        viewModelScope.launch {
            when (val res = repo.updateGroupRules(uid, gid, frequency, amount, rate, multiplier)) {
                is RepoResult.Success -> {
                    emitMessage(res.message)
                    onUpdated()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun registerMember(
        fullName: String,
        phone: String,
        roles: List<GroupRole>,
        onAdded: () -> Unit
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        val gid = uiState.value.activeGroup?.id ?: return
        viewModelScope.launch {
            when (val res = repo.registerMember(uid, gid, fullName, phone, roles)) {
                is RepoResult.Success -> {
                    emitMessage(res.message)
                    onAdded()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun updateMemberRolesAndStatus(
        memberId: String,
        roles: List<GroupRole>,
        status: MembershipStatus,
        onDone: () -> Unit
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        val gid = uiState.value.activeGroup?.id ?: return
        viewModelScope.launch {
            when (val res = repo.updateMemberRolesAndStatus(uid, gid, memberId, roles, status)) {
                is RepoResult.Success -> {
                    emitMessage(res.message)
                    onDone()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    // ==================== CONTRIBUTIONS & LOANS ====================

    fun recordContribution(
        memberId: String,
        contributionTypeId: String,
        amountStr: String,
        description: String,
        onDone: () -> Unit
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        val gid = uiState.value.activeGroup?.id ?: return
        val amount = MoneyFormatter.parseMwk(amountStr)
        if (amount == null) {
            emitMessage("Enter a valid MWK amount.")
            return
        }
        viewModelScope.launch {
            when (val res = repo.recordContribution(
                uid, gid, memberId, contributionTypeId, amount, System.currentTimeMillis(), description
            )) {
                is RepoResult.Success -> {
                    emitMessage(res.message)
                    onDone()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun reverseContribution(contributionId: String, reason: String, onDone: () -> Unit) {
        val uid = uiState.value.currentUser?.id ?: return
        val gid = uiState.value.activeGroup?.id ?: return
        viewModelScope.launch {
            when (val res = repo.reverseContribution(uid, gid, contributionId, reason)) {
                is RepoResult.Success -> {
                    emitMessage(res.message)
                    onDone()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun submitLoanApplication(
        amountStr: String,
        purpose: String,
        durationMonths: Int,
        onDone: () -> Unit
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        val gid = uiState.value.activeGroup?.id ?: return
        val amount = MoneyFormatter.parseMwk(amountStr)
        if (amount == null) {
            emitMessage("Enter a valid MWK loan amount.")
            return
        }
        viewModelScope.launch {
            when (val res = repo.submitLoanApplication(uid, gid, amount, purpose, durationMonths)) {
                is RepoResult.Success -> {
                    emitMessage(res.message)
                    onDone()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun reviewLoanApplication(
        applicationId: String,
        approved: Boolean,
        interestRateStr: String,
        reviewNote: String,
        onDone: () -> Unit
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        val gid = uiState.value.activeGroup?.id ?: return
        val rate = interestRateStr.toBigDecimalOrNull()
        if (rate == null) {
            emitMessage("Enter a valid interest rate percentage.")
            return
        }
        viewModelScope.launch {
            when (val res = repo.reviewLoanApplication(uid, gid, applicationId, approved, rate, reviewNote)) {
                is RepoResult.Success -> {
                    emitMessage(res.message)
                    onDone()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun recordRepayment(loanId: String, amountStr: String, notes: String, onDone: () -> Unit) {
        val uid = uiState.value.currentUser?.id ?: return
        val gid = uiState.value.activeGroup?.id ?: return
        val amount = MoneyFormatter.parseMwk(amountStr)
        if (amount == null) {
            emitMessage("Enter a valid MWK repayment amount.")
            return
        }
        viewModelScope.launch {
            when (val res = repo.recordLoanRepayment(uid, gid, loanId, amount, System.currentTimeMillis(), notes)) {
                is RepoResult.Success -> {
                    emitMessage(res.message)
                    onDone()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    // ==================== MEETINGS ====================

    fun observeAttendance(meetingId: String): Flow<List<MeetingAttendanceEntity>> =
        repo.observeAttendance(meetingId)

    fun observeMinutes(meetingId: String): Flow<MeetingMinuteEntity?> =
        repo.observeMinutes(meetingId)

    fun scheduleMeeting(title: String, daysFromNow: Int, venue: String, agenda: String, onDone: () -> Unit) {
        val uid = uiState.value.currentUser?.id ?: return
        val gid = uiState.value.activeGroup?.id ?: return
        val date = DateUtils.daysFromNow(daysFromNow.coerceAtLeast(0))
        viewModelScope.launch {
            when (val res = repo.scheduleMeeting(uid, gid, title, date, venue, agenda)) {
                is RepoResult.Success -> {
                    emitMessage(res.message)
                    onDone()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun saveMeetingRecords(
        meeting: MeetingEntity,
        presentMemberIds: Set<String>,
        summary: String,
        decisions: String,
        approvedFinancialActivities: String,
        onDone: () -> Unit
    ) {
        val uid = uiState.value.currentUser?.id ?: return
        val gid = uiState.value.activeGroup?.id ?: return
        val allMembers = uiState.value.members
        viewModelScope.launch {
            when (val res = repo.saveMeetingRecords(
                uid, gid, meeting, presentMemberIds, allMembers, summary, decisions, approvedFinancialActivities
            )) {
                is RepoResult.Success -> {
                    emitMessage(res.message)
                    onDone()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    // ==================== REPORTS & PDF ====================

    fun previewReport(reportType: ReportType): GeneratedReportData? {
        val state = uiState.value
        val group = state.activeGroup ?: return null
        val member = state.currentMembership ?: return null
        return repo.buildReportData(
            reportType = reportType,
            group = group,
            currentMember = member,
            members = state.members,
            contributions = state.contributions,
            loans = state.loans,
            repayments = state.repayments
        )
    }

    fun generateAndSharePdf(reportType: ReportType, shareImmediately: Boolean = true) {
        val data = previewReport(reportType)
        if (data == null) {
            emitMessage("Select or join a savings group first.")
            return
        }
        viewModelScope.launch {
            val file = pdfGenerator.generatePdf(data)
            _lastGeneratedPdf.value = file to reportType.title
            emitMessage("Generated ${reportType.title} PDF.")
            if (shareImmediately) {
                pdfGenerator.sharePdf(file, reportType.title)
            } else {
                pdfGenerator.openPdf(file)
            }
        }
    }

    // ==================== NOTIFICATIONS & SYNC ====================

    fun sendAnnouncement(title: String, message: String, type: NotificationType, onDone: () -> Unit) {
        val uid = uiState.value.currentUser?.id ?: return
        val gid = uiState.value.activeGroup?.id
        viewModelScope.launch {
            when (val res = repo.sendAnnouncement(uid, gid, title, message, type)) {
                is RepoResult.Success -> {
                    emitMessage(res.message)
                    onDone()
                }
                is RepoResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repo.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        val uid = uiState.value.currentUser?.id ?: return
        viewModelScope.launch { repo.markAllNotificationsRead(uid) }
    }

    fun setOfflineSimulated(offline: Boolean) {
        viewModelScope.launch {
            repo.prefs.setOfflineSimulated(offline)
            emitMessage(if (offline) "Offline mode enabled — changes will queue locally." else "Online mode restored.")
        }
    }

    fun setBackendUrl(url: String) {
        viewModelScope.launch {
            repo.prefs.setBackendUrl(url)
            emitMessage("Updated backend API URL.")
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _isSyncing.value = true
            val summary = repo.syncPendingChanges()
            _isSyncing.value = false
            emitMessage(summary.message)
        }
    }

    fun resolveConflict(queueId: String, discardLocal: Boolean) {
        viewModelScope.launch {
            repo.resolveConflictItem(queueId, discardLocal)
            emitMessage(if (discardLocal) "Discarded local conflicting mutation." else "Re-queued local mutation for sync.")
        }
    }

    private fun emitMessage(msg: String) {
        viewModelScope.launch { _snackbarEvents.emit(msg) }
    }
}
