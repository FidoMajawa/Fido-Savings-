package com.example.core

enum class GroupRole(val label: String, val shortLabel: String) {
    ADMIN("Group Administrator", "Admin"),
    TREASURER("Treasurer", "Treasurer"),
    CHAIRPERSON("Chairperson", "Chairperson"),
    MEMBER("Ordinary Member", "Member")
}

enum class MembershipStatus(val label: String) {
    ACTIVE("Active"),
    SUSPENDED("Suspended"),
    REMOVED("Removed")
}

enum class ContributionFrequency(val label: String) {
    WEEKLY("Weekly"),
    BIWEEKLY("Bi-Weekly"),
    MONTHLY("Monthly")
}

enum class SyncStatus(val label: String) {
    SYNCED("Synced"),
    PENDING_CREATE("Pending Sync"),
    PENDING_UPDATE("Pending Update"),
    CONFLICT("Sync Conflict")
}

enum class LoanApplicationStatus(val label: String) {
    PENDING("Pending Review"),
    APPROVED("Approved"),
    REJECTED("Rejected")
}

enum class LoanStatus(val label: String) {
    ACTIVE("Active"),
    PAID("Fully Repaid"),
    OVERDUE("Overdue")
}

enum class MeetingStatus(val label: String) {
    SCHEDULED("Scheduled"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled")
}

enum class NotificationType(val label: String) {
    CONTRIBUTION_REMINDER("Contribution Reminder"),
    LOAN_APPROVAL("Loan Decision"),
    REPAYMENT_DUE("Repayment Due"),
    ANNOUNCEMENT("Announcement"),
    MEETING_REMINDER("Meeting Reminder"),
    FINANCIAL_UPDATE("Financial Update")
}

object RolePermissions {
    fun canManageGroup(roles: List<GroupRole>): Boolean =
        GroupRole.ADMIN in roles

    fun canManageMembers(roles: List<GroupRole>): Boolean =
        GroupRole.ADMIN in roles

    fun canRecordContributions(roles: List<GroupRole>): Boolean =
        GroupRole.TREASURER in roles || GroupRole.ADMIN in roles

    fun canRecordRepayments(roles: List<GroupRole>): Boolean =
        GroupRole.TREASURER in roles || GroupRole.ADMIN in roles

    fun canReverseTransaction(roles: List<GroupRole>): Boolean =
        GroupRole.TREASURER in roles || GroupRole.ADMIN in roles

    fun canApproveLoans(roles: List<GroupRole>): Boolean =
        GroupRole.CHAIRPERSON in roles || GroupRole.ADMIN in roles

    fun canManageMeetings(roles: List<GroupRole>): Boolean =
        GroupRole.CHAIRPERSON in roles || GroupRole.ADMIN in roles

    fun canViewGroupReports(roles: List<GroupRole>): Boolean =
        GroupRole.ADMIN in roles || GroupRole.TREASURER in roles || GroupRole.CHAIRPERSON in roles

    fun highestRoleLabel(roles: List<GroupRole>): String {
        return when {
            GroupRole.ADMIN in roles && GroupRole.TREASURER in roles -> "Admin & Treasurer"
            GroupRole.ADMIN in roles -> GroupRole.ADMIN.label
            GroupRole.CHAIRPERSON in roles -> GroupRole.CHAIRPERSON.label
            GroupRole.TREASURER in roles -> GroupRole.TREASURER.label
            else -> GroupRole.MEMBER.label
        }
    }
}
