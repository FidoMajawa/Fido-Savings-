package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.core.LoanApplicationStatus
import com.example.core.LoanStatus
import com.example.core.MembershipStatus
import com.example.core.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface FidoSavingsDao {

    // Users
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    @Update
    suspend fun updateUser(user: UserEntity)

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    fun observeUser(userId: String): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: String): UserEntity?

    @Query("SELECT * FROM users WHERE phoneNumber = :phone LIMIT 1")
    suspend fun getUserByPhone(phone: String): UserEntity?

    // Groups
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: GroupEntity)

    @Update
    suspend fun updateGroup(group: GroupEntity)

    @Query("SELECT * FROM savings_groups ORDER BY createdAt DESC")
    fun observeAllGroups(): Flow<List<GroupEntity>>

    @Query(
        """
        SELECT g.* FROM savings_groups g
        INNER JOIN group_members m ON g.id = m.groupId
        WHERE m.userId = :userId AND m.status != 'REMOVED'
        ORDER BY g.createdAt DESC
        """
    )
    fun observeGroupsForUser(userId: String): Flow<List<GroupEntity>>

    @Query("SELECT * FROM savings_groups WHERE id = :groupId LIMIT 1")
    fun observeGroup(groupId: String): Flow<GroupEntity?>

    @Query("SELECT * FROM savings_groups WHERE id = :groupId LIMIT 1")
    suspend fun getGroupById(groupId: String): GroupEntity?

    @Query("SELECT * FROM savings_groups WHERE UPPER(groupCode) = UPPER(:groupCode) LIMIT 1")
    suspend fun getGroupByCode(groupCode: String): GroupEntity?

    // Group Members
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: GroupMemberEntity)

    @Update
    suspend fun updateMember(member: GroupMemberEntity)

    @Query("SELECT * FROM group_members WHERE groupId = :groupId AND status != 'REMOVED' ORDER BY fullName ASC")
    fun observeGroupMembers(groupId: String): Flow<List<GroupMemberEntity>>

    @Query("SELECT * FROM group_members WHERE groupId = :groupId AND userId = :userId LIMIT 1")
    suspend fun getMembership(groupId: String, userId: String): GroupMemberEntity?

    @Query("SELECT * FROM group_members WHERE groupId = :groupId AND userId = :userId LIMIT 1")
    fun observeMembership(groupId: String, userId: String): Flow<GroupMemberEntity?>

    @Query("SELECT * FROM group_members WHERE id = :memberId LIMIT 1")
    suspend fun getMemberById(memberId: String): GroupMemberEntity?

    @Query("SELECT * FROM group_members WHERE groupId = :groupId AND phoneNumber = :phone LIMIT 1")
    suspend fun getMemberByPhone(groupId: String, phone: String): GroupMemberEntity?

    @Query("UPDATE group_members SET status = :status WHERE id = :memberId")
    suspend fun updateMemberStatus(memberId: String, status: MembershipStatus)

    // Contribution Types
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContributionTypes(types: List<ContributionTypeEntity>)

    @Query("SELECT * FROM contribution_types WHERE groupId = :groupId ORDER BY name ASC")
    fun observeContributionTypes(groupId: String): Flow<List<ContributionTypeEntity>>

    @Query("SELECT * FROM contribution_types WHERE groupId = :groupId ORDER BY name ASC")
    suspend fun getContributionTypes(groupId: String): List<ContributionTypeEntity>

    // Contributions
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertContribution(contribution: ContributionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContributions(contributions: List<ContributionEntity>)

    @Query("SELECT * FROM contributions WHERE groupId = :groupId ORDER BY transactionDate DESC, createdAt DESC")
    fun observeGroupContributions(groupId: String): Flow<List<ContributionEntity>>

    @Query("SELECT * FROM contributions WHERE groupId = :groupId AND memberId = :memberId ORDER BY transactionDate DESC")
    fun observeMemberContributions(groupId: String, memberId: String): Flow<List<ContributionEntity>>

    @Query("SELECT * FROM contributions WHERE id = :id LIMIT 1")
    suspend fun getContributionById(id: String): ContributionEntity?

    @Query("SELECT COUNT(*) FROM contributions WHERE clientTransactionId = :clientTxId")
    suspend fun countContributionByClientTxId(clientTxId: String): Int

    @Query("SELECT COUNT(*) FROM contributions WHERE reversedContributionId = :originalId")
    suspend fun countReversalForContribution(originalId: String): Int

    @Query("UPDATE contributions SET syncStatus = :status WHERE id = :id")
    suspend fun updateContributionSyncStatus(id: String, status: SyncStatus)

    // Loan Applications
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoanApplication(application: LoanApplicationEntity)

    @Update
    suspend fun updateLoanApplication(application: LoanApplicationEntity)

    @Query("SELECT * FROM loan_applications WHERE groupId = :groupId ORDER BY createdAt DESC")
    fun observeLoanApplications(groupId: String): Flow<List<LoanApplicationEntity>>

    @Query("SELECT * FROM loan_applications WHERE id = :id LIMIT 1")
    suspend fun getLoanApplicationById(id: String): LoanApplicationEntity?

    @Query("UPDATE loan_applications SET status = :status, reviewedByUserId = :reviewerId, reviewedByName = :reviewerName, reviewNote = :note, reviewedAt = :reviewedAt, syncStatus = :syncStatus WHERE id = :id")
    suspend fun updateLoanApplicationDecision(
        id: String,
        status: LoanApplicationStatus,
        reviewerId: String,
        reviewerName: String,
        note: String,
        reviewedAt: Long,
        syncStatus: SyncStatus
    )

    // Loans
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoan(loan: LoanEntity)

    @Update
    suspend fun updateLoan(loan: LoanEntity)

    @Query("SELECT * FROM loans WHERE groupId = :groupId ORDER BY disbursedDate DESC")
    fun observeGroupLoans(groupId: String): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE id = :loanId LIMIT 1")
    suspend fun getLoanById(loanId: String): LoanEntity?

    @Query("UPDATE loans SET status = :status WHERE id = :loanId")
    suspend fun updateLoanStatus(loanId: String, status: LoanStatus)

    // Loan Repayments
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRepayment(repayment: LoanRepaymentEntity)

    @Query("SELECT * FROM loan_repayments WHERE groupId = :groupId ORDER BY paymentDate DESC, createdAt DESC")
    fun observeGroupRepayments(groupId: String): Flow<List<LoanRepaymentEntity>>

    @Query("SELECT * FROM loan_repayments WHERE loanId = :loanId ORDER BY paymentDate DESC")
    fun observeRepaymentsForLoan(loanId: String): Flow<List<LoanRepaymentEntity>>

    @Query("SELECT COUNT(*) FROM loan_repayments WHERE clientTransactionId = :clientTxId")
    suspend fun countRepaymentByClientTxId(clientTxId: String): Int

    @Query("UPDATE loan_repayments SET syncStatus = :status WHERE id = :id")
    suspend fun updateRepaymentSyncStatus(id: String, status: SyncStatus)

    // Meetings & Attendance & Minutes
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeeting(meeting: MeetingEntity)

    @Update
    suspend fun updateMeeting(meeting: MeetingEntity)

    @Query("SELECT * FROM meetings WHERE groupId = :groupId ORDER BY meetingDate DESC")
    fun observeMeetings(groupId: String): Flow<List<MeetingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendances(attendances: List<MeetingAttendanceEntity>)

    @Query("SELECT * FROM meeting_attendance WHERE meetingId = :meetingId ORDER BY memberName ASC")
    fun observeAttendanceForMeeting(meetingId: String): Flow<List<MeetingAttendanceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeetingMinute(minute: MeetingMinuteEntity)

    @Query("SELECT * FROM meeting_minutes WHERE meetingId = :meetingId ORDER BY recordedAt DESC LIMIT 1")
    fun observeMinutesForMeeting(meetingId: String): Flow<MeetingMinuteEntity?>

    // Notifications
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotifications(notifications: List<NotificationEntity>)

    @Query("SELECT * FROM notifications WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeNotifications(userId: String): Flow<List<NotificationEntity>>

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :notificationId")
    suspend fun markNotificationRead(notificationId: String)

    @Query("UPDATE notifications SET isRead = 1 WHERE userId = :userId")
    suspend fun markAllNotificationsRead(userId: String)

    // Audit Logs
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Query("SELECT * FROM audit_logs WHERE groupId = :groupId ORDER BY createdAt DESC")
    fun observeAuditLogs(groupId: String): Flow<List<AuditLogEntity>>

    // Sync Queue
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSyncQueueItem(item: SyncQueueEntity)

    @Update
    suspend fun updateSyncQueueItem(item: SyncQueueEntity)

    @Query("SELECT * FROM sync_queue ORDER BY createdAt ASC")
    fun observeSyncQueue(): Flow<List<SyncQueueEntity>>

    @Query("SELECT * FROM sync_queue WHERE status IN ('PENDING', 'FAILED') ORDER BY createdAt ASC")
    suspend fun getPendingSyncItems(): List<SyncQueueEntity>

    @Query("DELETE FROM sync_queue WHERE id = :id")
    suspend fun deleteSyncQueueItem(id: String)

    @Query("UPDATE sync_queue SET status = :status, lastError = :error, retryCount = retryCount + 1 WHERE id = :id")
    suspend fun markSyncItemError(id: String, status: String, error: String)
}
