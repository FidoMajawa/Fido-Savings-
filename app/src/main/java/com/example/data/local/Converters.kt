package com.example.data.local

import androidx.room.TypeConverter
import com.example.core.ContributionFrequency
import com.example.core.GroupRole
import com.example.core.LoanApplicationStatus
import com.example.core.LoanStatus
import com.example.core.MeetingStatus
import com.example.core.MembershipStatus
import com.example.core.NotificationType
import com.example.core.SyncStatus
import java.math.BigDecimal

class Converters {

    @TypeConverter
    fun fromBigDecimal(value: BigDecimal?): String? = value?.toPlainString()

    @TypeConverter
    fun toBigDecimal(value: String?): BigDecimal? = value?.let { BigDecimal(it) }

    @TypeConverter
    fun fromRolesList(roles: List<GroupRole>?): String {
        return roles?.joinToString(",") { it.name } ?: GroupRole.MEMBER.name
    }

    @TypeConverter
    fun toRolesList(data: String?): List<GroupRole> {
        if (data.isNullOrBlank()) return listOf(GroupRole.MEMBER)
        return data.split(",").mapNotNull { token ->
            runCatching { GroupRole.valueOf(token.trim()) }.getOrNull()
        }.ifEmpty { listOf(GroupRole.MEMBER) }
    }

    @TypeConverter
    fun fromMembershipStatus(status: MembershipStatus): String = status.name

    @TypeConverter
    fun toMembershipStatus(value: String): MembershipStatus =
        runCatching { MembershipStatus.valueOf(value) }.getOrDefault(MembershipStatus.ACTIVE)

    @TypeConverter
    fun fromContributionFrequency(freq: ContributionFrequency): String = freq.name

    @TypeConverter
    fun toContributionFrequency(value: String): ContributionFrequency =
        runCatching { ContributionFrequency.valueOf(value) }.getOrDefault(ContributionFrequency.MONTHLY)

    @TypeConverter
    fun fromSyncStatus(status: SyncStatus): String = status.name

    @TypeConverter
    fun toSyncStatus(value: String): SyncStatus =
        runCatching { SyncStatus.valueOf(value) }.getOrDefault(SyncStatus.PENDING_CREATE)

    @TypeConverter
    fun fromLoanAppStatus(status: LoanApplicationStatus): String = status.name

    @TypeConverter
    fun toLoanAppStatus(value: String): LoanApplicationStatus =
        runCatching { LoanApplicationStatus.valueOf(value) }.getOrDefault(LoanApplicationStatus.PENDING)

    @TypeConverter
    fun fromLoanStatus(status: LoanStatus): String = status.name

    @TypeConverter
    fun toLoanStatus(value: String): LoanStatus =
        runCatching { LoanStatus.valueOf(value) }.getOrDefault(LoanStatus.ACTIVE)

    @TypeConverter
    fun fromMeetingStatus(status: MeetingStatus): String = status.name

    @TypeConverter
    fun toMeetingStatus(value: String): MeetingStatus =
        runCatching { MeetingStatus.valueOf(value) }.getOrDefault(MeetingStatus.SCHEDULED)

    @TypeConverter
    fun fromNotificationType(type: NotificationType): String = type.name

    @TypeConverter
    fun toNotificationType(value: String): NotificationType =
        runCatching { NotificationType.valueOf(value) }.getOrDefault(NotificationType.ANNOUNCEMENT)
}
