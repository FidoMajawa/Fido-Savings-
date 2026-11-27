package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.ContributionFrequency
import com.example.core.GroupRole
import com.example.core.LoanApplicationStatus
import com.example.core.LoanStatus
import com.example.core.MeetingStatus
import com.example.core.MembershipStatus
import com.example.core.NotificationType
import com.example.core.SyncStatus
import java.math.BigDecimal

@Entity(
    tableName = "users",
    indices = [Index(value = ["phoneNumber"], unique = true)]
)
data class UserEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val phoneNumber: String,
    val memberCode: String,
    val email: String = "",
    val passwordHash: String,
    val passwordSalt: String,
    val isVerified: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "savings_groups",
    indices = [Index(value = ["groupCode"], unique = true)]
)
data class GroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val groupCode: String,
    val description: String,
    val location: String,
    val contributionFrequency: ContributionFrequency,
    val defaultContributionAmount: BigDecimal,
    val defaultInterestRate: BigDecimal,
    val loanMaxMultiplier: Int = 3,
    val currency: String = "MWK",
    val createdByUserId: String,
    val createdAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING_CREATE
)

@Entity(
    tableName = "group_members",
    indices = [
        Index(value = ["groupId"]),
        Index(value = ["userId"]),
        Index(value = ["groupId", "phoneNumber"], unique = true)
    ]
)
data class GroupMemberEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val userId: String,
    val fullName: String,
    val phoneNumber: String,
    val memberNumber: String,
    val roles: List<GroupRole>,
    val status: MembershipStatus = MembershipStatus.ACTIVE,
    val joinedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING_CREATE
)

@Entity(
    tableName = "contribution_types",
    indices = [Index(value = ["groupId"])]
)
data class ContributionTypeEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val name: String,
    val description: String,
    val isMandatory: Boolean = true
)

@Entity(
    tableName = "contributions",
    indices = [
        Index(value = ["groupId"]),
        Index(value = ["memberId"]),
        Index(value = ["clientTransactionId"], unique = true)
    ]
)
data class ContributionEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val memberId: String,
    val memberName: String,
    val contributionTypeId: String,
    val contributionTypeName: String,
    val amount: BigDecimal,
    val transactionDate: Long,
    val description: String,
    val recordedByUserId: String,
    val recordedByName: String,
    val clientTransactionId: String,
    val isReversal: Boolean = false,
    val reversedContributionId: String? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING_CREATE,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "loan_applications",
    indices = [
        Index(value = ["groupId"]),
        Index(value = ["memberId"]),
        Index(value = ["clientTransactionId"], unique = true)
    ]
)
data class LoanApplicationEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val memberId: String,
    val memberName: String,
    val requestedAmount: BigDecimal,
    val purpose: String,
    val durationMonths: Int,
    val proposedInterestRate: BigDecimal,
    val status: LoanApplicationStatus = LoanApplicationStatus.PENDING,
    val reviewedByUserId: String? = null,
    val reviewedByName: String? = null,
    val reviewNote: String? = null,
    val reviewedAt: Long? = null,
    val clientTransactionId: String,
    val syncStatus: SyncStatus = SyncStatus.PENDING_CREATE,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "loans",
    indices = [
        Index(value = ["groupId"]),
        Index(value = ["memberId"])
    ]
)
data class LoanEntity(
    @PrimaryKey val id: String,
    val applicationId: String,
    val groupId: String,
    val memberId: String,
    val memberName: String,
    val principalAmount: BigDecimal,
    val interestRate: BigDecimal,
    val totalPayable: BigDecimal,
    val amountRepaid: BigDecimal = BigDecimal.ZERO,
    val outstandingBalance: BigDecimal,
    val durationMonths: Int,
    val disbursedDate: Long,
    val dueDate: Long,
    val status: LoanStatus = LoanStatus.ACTIVE,
    val approvedByUserId: String,
    val syncStatus: SyncStatus = SyncStatus.PENDING_CREATE
)

@Entity(
    tableName = "loan_repayments",
    indices = [
        Index(value = ["loanId"]),
        Index(value = ["groupId"]),
        Index(value = ["clientTransactionId"], unique = true)
    ]
)
data class LoanRepaymentEntity(
    @PrimaryKey val id: String,
    val loanId: String,
    val groupId: String,
    val memberId: String,
    val memberName: String,
    val amount: BigDecimal,
    val paymentDate: Long,
    val notes: String,
    val recordedByUserId: String,
    val recordedByName: String,
    val clientTransactionId: String,
    val isReversal: Boolean = false,
    val reversedRepaymentId: String? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING_CREATE,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "meetings",
    indices = [Index(value = ["groupId"])]
)
data class MeetingEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val title: String,
    val meetingDate: Long,
    val venue: String,
    val agenda: String,
    val status: MeetingStatus = MeetingStatus.SCHEDULED,
    val createdByUserId: String,
    val syncStatus: SyncStatus = SyncStatus.PENDING_CREATE,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "meeting_attendance",
    indices = [Index(value = ["meetingId"]), Index(value = ["meetingId", "memberId"], unique = true)]
)
data class MeetingAttendanceEntity(
    @PrimaryKey val id: String,
    val meetingId: String,
    val memberId: String,
    val memberName: String,
    val isPresent: Boolean,
    val notes: String = ""
)

@Entity(
    tableName = "meeting_minutes",
    indices = [Index(value = ["meetingId"])]
)
data class MeetingMinuteEntity(
    @PrimaryKey val id: String,
    val meetingId: String,
    val summary: String,
    val decisions: String,
    val approvedFinancialActivities: String,
    val recordedByUserId: String,
    val recordedByName: String,
    val recordedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING_CREATE
)

@Entity(
    tableName = "notifications",
    indices = [Index(value = ["userId"]), Index(value = ["groupId"])]
)
data class NotificationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val groupId: String?,
    val title: String,
    val message: String,
    val type: NotificationType,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["groupId"])]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val actorUserId: String,
    val actorName: String,
    val action: String,
    val entityType: String,
    val entityId: String,
    val details: String,
    val createdAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING_CREATE
)

@Entity(
    tableName = "sync_queue",
    indices = [Index(value = ["clientTransactionId"], unique = true)]
)
data class SyncQueueEntity(
    @PrimaryKey val id: String,
    val entityType: String,
    val entityId: String,
    val clientTransactionId: String,
    val operation: String,
    val payloadJson: String,
    val status: String = "PENDING", // PENDING, CONFLICT, FAILED
    val retryCount: Int = 0,
    val lastError: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
