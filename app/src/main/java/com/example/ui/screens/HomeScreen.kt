package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditScore
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DateUtils
import com.example.core.MoneyFormatter
import com.example.core.RolePermissions
import com.example.ui.FidoUiState
import com.example.ui.components.EmptyWorkspaceCard
import com.example.ui.components.KpiCard
import com.example.ui.components.MonthlyContributionsBarChart
import com.example.ui.components.PortfolioAllocationRingCard
import com.example.ui.components.RoleChip
import com.example.ui.components.SectionHeader
import com.example.ui.components.SyncBanner
import com.example.ui.components.SyncStatusBadge
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GoldSecondary
import com.example.ui.theme.GreenContainer
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.MoneyLargeStyle
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyMedium
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.RedContainer
import com.example.ui.theme.RedError
import java.math.BigDecimal

@Composable
fun HomeScreen(
    state: FidoUiState,
    onTogglePersonalMode: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onNavigateToGroups: () -> Unit,
    onNavigateToTransactions: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    val roles = state.effectiveRoles
    val canViewGroupFinances = RolePermissions.canViewGroupReports(roles) || state.activeGroup != null

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Moni, ${state.currentUser?.fullName?.substringBefore(" ") ?: "Member"}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = state.activeGroup?.let { "${it.name} • ${it.groupCode}" }
                            ?: "No active savings group selected",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onNavigateToNotifications,
                    modifier = Modifier.testTag("home_notifications_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (state.unreadNotificationsCount > 0) {
                                Badge(containerColor = RedError) {
                                    Text("${state.unreadNotificationsCount}", color = Color.White)
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = "Notifications",
                            tint = NavyPrimary
                        )
                    }
                }
            }
        }

        // Sync Banner
        item {
            SyncBanner(
                pendingCount = state.pendingSyncCount,
                isOfflineSimulated = state.session.isOfflineSimulated,
                isSyncing = state.isSyncing,
                onSyncClick = onSyncNow
            )
        }

        if (state.activeGroup == null) {
            item {
                EmptyWorkspaceCard(
                    title = "Join or Create a Savings Group",
                    message = "Start a new Malawi VSLA or cooperative group, or join an existing group with an invitation code.",
                    primaryButtonLabel = "Go to Groups",
                    onPrimaryClick = onNavigateToGroups
                )
            }
            return@LazyColumn
        }

        // Role Badges & Group vs Personal Toggle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    roles.take(2).forEach { RoleChip(role = it) }
                }

                if (canViewGroupFinances) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !state.isPersonalDashboardMode,
                            onClick = { onTogglePersonalMode(false) },
                            label = { Text("Group") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NavyPrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                        FilterChip(
                            selected = state.isPersonalDashboardMode,
                            onClick = { onTogglePersonalMode(true) },
                            label = { Text("Personal") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GoldSecondary,
                                selectedLabelColor = NavyDark
                            )
                        )
                    }
                }
            }
        }

        // Hero Financial Card
        item {
            val isPersonal = state.isPersonalDashboardMode
            val heroAmount = if (isPersonal) state.dashboard.myTotalSavings else state.dashboard.totalGroupSavings
            val heroLabel = if (isPersonal) "My Personal Savings Balance" else "Total Group Savings Pool"
            val heroSub = if (isPersonal) {
                "Member ID: ${state.currentMembership?.memberNumber ?: state.currentUser?.memberCode ?: "-"}"
            } else {
                "${state.dashboard.activeMemberCount} active members • ${state.activeGroup.contributionFrequency.label} cycle"
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(listOf(NavyDark, NavyPrimary, NavyMedium))
                    )
                    .padding(20.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = heroLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Surface(
                            color = GoldSecondary.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "MWK",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldBright,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = MoneyFormatter.formatMwk(heroAmount),
                        style = MoneyLargeStyle,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = heroSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = GoldBright.copy(alpha = 0.9f)
                    )
                }
            }
        }

        // 2x2 KPI Grid
        item {
            val isPersonal = state.isPersonalDashboardMode
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiCard(
                        title = if (isPersonal) "My Outstanding Loan" else "Outstanding Loans",
                        value = MoneyFormatter.formatCompactMwk(
                            if (isPersonal) state.dashboard.myOutstandingLoans else state.dashboard.totalOutstandingLoans
                        ),
                        subtitle = "${state.loans.count { it.status.name != "PAID" }} active loans",
                        icon = Icons.Rounded.AccountBalance,
                        accentColor = AmberWarning,
                        accentContainer = AmberContainer,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = if (isPersonal) "My Repayments" else "Total Repayments",
                        value = MoneyFormatter.formatCompactMwk(
                            if (isPersonal) state.dashboard.myTotalRepayments else state.dashboard.totalRepayments
                        ),
                        subtitle = "Recovered principal & interest",
                        icon = Icons.Rounded.CreditScore,
                        accentColor = GreenSuccess,
                        accentContainer = GreenContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiCard(
                        title = "This Month Inflow",
                        value = MoneyFormatter.formatCompactMwk(state.dashboard.totalMonthlyContributions),
                        subtitle = "Rule: ${MoneyFormatter.formatCompactMwk(state.activeGroup.defaultContributionAmount)}",
                        icon = Icons.Rounded.Payments,
                        accentColor = NavyPrimary,
                        accentContainer = NavyContainer,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Group Members",
                        value = "${state.dashboard.activeMemberCount}",
                        subtitle = "${state.dashboard.pendingLoanAppsCount} pending loan requests",
                        icon = Icons.Rounded.Groups,
                        accentColor = GoldDark,
                        accentContainer = GoldContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Actions (Role-aware)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "Quick Actions")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (RolePermissions.canRecordContributions(roles)) {
                        QuickActionButton(
                            label = "Deposit",
                            icon = Icons.Rounded.AddCard,
                            containerColor = GreenContainer,
                            iconColor = GreenSuccess,
                            onClick = onNavigateToTransactions,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    QuickActionButton(
                        label = "Ask Loan",
                        icon = Icons.Rounded.RequestQuote,
                        containerColor = GoldContainer,
                        iconColor = GoldDark,
                        onClick = onNavigateToTransactions,
                        modifier = Modifier.weight(1f)
                    )
                    if (RolePermissions.canApproveLoans(roles) && state.dashboard.pendingLoanAppsCount > 0) {
                        QuickActionButton(
                            label = "Approve (${state.dashboard.pendingLoanAppsCount})",
                            icon = Icons.Rounded.CheckCircle,
                            containerColor = NavyContainer,
                            iconColor = NavyPrimary,
                            onClick = onNavigateToTransactions,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    QuickActionButton(
                        label = "PDF Report",
                        icon = Icons.Rounded.Description,
                        containerColor = NavyContainer,
                        iconColor = NavyPrimary,
                        onClick = onNavigateToReports,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Charts
        item {
            MonthlyContributionsBarChart(points = state.dashboard.monthlySeries)
        }
        item {
            PortfolioAllocationRingCard(
                savings = state.dashboard.totalGroupSavings,
                outstandingLoans = state.dashboard.totalOutstandingLoans,
                repayments = state.dashboard.totalRepayments
            )
        }

        // Recent Transactions
        item {
            SectionHeader(
                title = "Recent Activity",
                actionLabel = "See All",
                onActionClick = onNavigateToTransactions
            )
        }

        val recentEntries = buildList {
            state.contributions.take(5).forEach { c ->
                add(
                    RecentActivityUi(
                        id = c.id,
                        title = c.memberName,
                        subtitle = "${c.contributionTypeName} • ${DateUtils.formatShortDate(c.transactionDate)}",
                        amount = c.amount,
                        isNegative = c.amount < BigDecimal.ZERO,
                        syncStatus = c.syncStatus
                    )
                )
            }
        }

        if (recentEntries.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = "No transactions recorded yet for this group.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(recentEntries, key = { it.id }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (item.isNegative) RedContainer else GreenContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (item.isNegative) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                contentDescription = null,
                                tint = if (item.isNegative) RedError else GreenSuccess,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = MoneyFormatter.formatMwk(item.amount, includeDecimals = false),
                                style = MoneyMediumStyle,
                                color = if (item.isNegative) RedError else GreenSuccess
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            SyncStatusBadge(status = item.syncStatus)
                        }
                    }
                }
            }
        }
    }
}

private data class RecentActivityUi(
    val id: String,
    val title: String,
    val subtitle: String,
    val amount: BigDecimal,
    val isNegative: Boolean,
    val syncStatus: com.example.core.SyncStatus
)

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    iconColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(containerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = iconColor, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
