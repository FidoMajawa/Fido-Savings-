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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.DateUtils
import com.example.core.LoanApplicationStatus
import com.example.core.LoanStatus
import com.example.core.MembershipStatus
import com.example.core.MoneyFormatter
import com.example.core.RolePermissions
import com.example.data.local.ContributionEntity
import com.example.data.local.ContributionTypeEntity
import com.example.data.local.GroupMemberEntity
import com.example.data.local.LoanApplicationEntity
import com.example.data.local.LoanEntity
import com.example.ui.FidoUiState
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyWorkspaceCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SyncStatusBadge
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GreenContainer
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.RedContainer
import com.example.ui.theme.RedError
import java.math.BigDecimal

@Composable
fun TransactionsScreen(
    state: FidoUiState,
    viewModel: MainViewModel,
    onNavigateToGroups: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Contributions, 1 = Loans, 2 = Audit Log
    var selectedTypeFilter by remember { mutableStateOf<String?>(null) }

    var showRecordContribution by remember { mutableStateOf(false) }
    var reversingContribution by remember { mutableStateOf<ContributionEntity?>(null) }
    var showApplyLoan by remember { mutableStateOf(false) }
    var reviewingLoanApp by remember { mutableStateOf<Pair<LoanApplicationEntity, Boolean>?>(null) }
    var repayingLoan by remember { mutableStateOf<LoanEntity?>(null) }

    val roles = state.effectiveRoles

    if (state.activeGroup == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyWorkspaceCard(
                title = "No Group Selected",
                message = "Create or join a savings group first to record contributions, loans, and repayments.",
                primaryButtonLabel = "Go to Groups",
                onPrimaryClick = onNavigateToGroups
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ledger & Loans", style = MaterialTheme.typography.headlineSmall)
                if (selectedTab == 0 && RolePermissions.canRecordContributions(roles)) {
                    Button(
                        onClick = { showRecordContribution = true },
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        modifier = Modifier.testTag("record_contribution_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Record")
                    }
                } else if (selectedTab == 1) {
                    Button(
                        onClick = { showApplyLoan = true },
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        modifier = Modifier.testTag("apply_loan_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ask Loan")
                    }
                }
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 3)
                ) { Text("Savings") }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 3)
                ) { Text("Loans") }
                SegmentedButton(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    shape = SegmentedButtonDefaults.itemShape(2, 3)
                ) { Text("Audit Log") }
            }
        }

        when (selectedTab) {
            0 -> {
                // Contribution Type Filter Chips
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedTypeFilter == null,
                                onClick = { selectedTypeFilter = null },
                                label = { Text("All Types") }
                            )
                        }
                        items(state.contributionTypes, key = { it.id }) { type ->
                            FilterChip(
                                selected = selectedTypeFilter == type.id,
                                onClick = { selectedTypeFilter = type.id },
                                label = { Text(type.name) }
                            )
                        }
                    }
                }

                val filtered = if (selectedTypeFilter == null) {
                    state.contributions
                } else {
                    state.contributions.filter { it.contributionTypeId == selectedTypeFilter }
                }

                val totalFiltered = filtered.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.amount) }
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = NavyContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Filtered Total", style = MaterialTheme.typography.labelLarge, color = NavyPrimary)
                            Text(
                                text = MoneyFormatter.formatMwk(totalFiltered),
                                style = MoneyMediumStyle,
                                color = NavyPrimary
                            )
                        }
                    }
                }

                items(filtered, key = { it.id }) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.memberName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${item.contributionTypeName} • ${DateUtils.formatShortDate(item.transactionDate)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = item.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = MoneyFormatter.formatMwk(item.amount),
                                        style = MoneyMediumStyle,
                                        color = if (item.isReversal || item.amount < BigDecimal.ZERO) RedError else GreenSuccess
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    SyncStatusBadge(status = item.syncStatus)
                                }
                            }
                            if (!item.isReversal && RolePermissions.canReverseTransaction(roles)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Recorded by ${item.recordedByName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    TextButton(onClick = { reversingContribution = item }) {
                                        Icon(Icons.Rounded.Undo, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Issue Reversal")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // Pending Loan Applications
                val pendingApps = state.loanApplications.filter { it.status == LoanApplicationStatus.PENDING }
                if (pendingApps.isNotEmpty()) {
                    item {
                        SectionHeader(title = "Pending Loan Requests (${pendingApps.size})")
                    }
                    items(pendingApps, key = { it.id }) { app ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = GoldContainer)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(app.memberName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = MoneyFormatter.formatMwk(app.requestedAmount),
                                        style = MoneyMediumStyle,
                                        color = GoldDark
                                    )
                                }
                                Text(
                                    text = "${app.durationMonths} months at ${app.proposedInterestRate.stripTrailingZeros().toPlainString()}% • ${app.purpose}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                if (RolePermissions.canApproveLoans(roles)) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { reviewingLoanApp = app to false },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = null, tint = RedError)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Reject", color = RedError)
                                        }
                                        Button(
                                            onClick = { reviewingLoanApp = app to true },
                                            colors = ButtonDefaults.buttonColors(containerColor = GreenSuccess),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.Check, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Approve")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Active & Historical Loans
                item {
                    SectionHeader(title = "Loan Portfolio (${state.loans.size})")
                }
                if (state.loans.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Text(
                                text = "No disbursed loans yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(state.loans, key = { it.id }) { loan ->
                        val progress = if (loan.totalPayable > BigDecimal.ZERO) {
                            (loan.amountRepaid.toFloat() / loan.totalPayable.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val installment = MoneyFormatter.calculateMonthlyInstallment(loan.totalPayable, loan.durationMonths)

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(loan.memberName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    StatusPill(
                                        text = loan.status.label,
                                        containerColor = when (loan.status) {
                                            LoanStatus.PAID -> GreenContainer
                                            LoanStatus.OVERDUE -> RedContainer
                                            LoanStatus.ACTIVE -> AmberContainer
                                        },
                                        contentColor = when (loan.status) {
                                            LoanStatus.PAID -> GreenSuccess
                                            LoanStatus.OVERDUE -> RedError
                                            LoanStatus.ACTIVE -> AmberWarning
                                        }
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Principal: ${MoneyFormatter.formatMwk(loan.principalAmount, false)} (${loan.interestRate.stripTrailingZeros().toPlainString()}% int.)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Installment: ${MoneyFormatter.formatMwk(installment)} / mo • Due ${DateUtils.formatShortDate(loan.dueDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = GreenSuccess
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Paid: ${MoneyFormatter.formatCompactMwk(loan.amountRepaid)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GreenSuccess
                                    )
                                    Text(
                                        text = "Balance: ${MoneyFormatter.formatMwk(loan.outstandingBalance)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NavyPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (loan.status != LoanStatus.PAID && RolePermissions.canRecordRepayments(roles)) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = { repayingLoan = loan },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                                    ) {
                                        Icon(Icons.Rounded.Payments, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Record Repayment")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                item { SectionHeader(title = "Financial Audit Trail") }
                items(state.auditLogs, key = { it.id }) { log ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = NavyPrimary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(log.action, style = MaterialTheme.typography.labelLarge, color = NavyPrimary)
                                    Text(
                                        DateUtils.formatDateTime(log.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(log.details, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "By ${log.actorName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    if (showRecordContribution) {
        RecordContributionDialog(
            members = state.members.filter { it.status == MembershipStatus.ACTIVE },
            types = state.contributionTypes,
            defaultAmount = state.activeGroup.defaultContributionAmount.stripTrailingZeros().toPlainString(),
            onDismiss = { showRecordContribution = false },
            onSave = { memberId, typeId, amount, desc ->
                viewModel.recordContribution(memberId, typeId, amount, desc) {
                    showRecordContribution = false
                }
            }
        )
    }

    reversingContribution?.let { orig ->
        ReversalDialog(
            contribution = orig,
            onDismiss = { reversingContribution = null },
            onConfirm = { reason ->
                viewModel.reverseContribution(orig.id, reason) { reversingContribution = null }
            }
        )
    }

    if (showApplyLoan) {
        ApplyLoanDialog(
            defaultRate = state.activeGroup.defaultInterestRate.stripTrailingZeros().toPlainString(),
            onDismiss = { showApplyLoan = false },
            onSubmit = { amount, purpose, months ->
                viewModel.submitLoanApplication(amount, purpose, months) { showApplyLoan = false }
            }
        )
    }

    reviewingLoanApp?.let { (app, approve) ->
        ReviewLoanDialog(
            app = app,
            isApprove = approve,
            onDismiss = { reviewingLoanApp = null },
            onConfirm = { rate, note ->
                viewModel.reviewLoanApplication(app.id, approve, rate, note) {
                    reviewingLoanApp = null
                }
            }
        )
    }

    repayingLoan?.let { loan ->
        RecordRepaymentDialog(
            loan = loan,
            onDismiss = { repayingLoan = null },
            onSave = { amount, notes ->
                viewModel.recordRepayment(loan.id, amount, notes) { repayingLoan = null }
            }
        )
    }
}

@Composable
private fun RecordContributionDialog(
    members: List<GroupMemberEntity>,
    types: List<ContributionTypeEntity>,
    defaultAmount: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var selectedMemberId by remember { mutableStateOf(members.firstOrNull()?.id ?: "") }
    var selectedTypeId by remember { mutableStateOf(types.firstOrNull()?.id ?: "") }
    var amount by remember { mutableStateOf(defaultAmount) }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Contribution") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Member", style = MaterialTheme.typography.labelMedium)
                members.forEach { m ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (m.id == selectedMemberId) NavyContainer else Color.Transparent)
                            .clickable { selectedMemberId = m.id }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${m.fullName} (${m.memberNumber})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (m.id == selectedMemberId) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
                Text("Contribution Category", style = MaterialTheme.typography.labelMedium)
                types.forEach { t ->
                    FilterChip(
                        selected = t.id == selectedTypeId,
                        onClick = { selectedTypeId = t.id },
                        label = { Text(t.name) }
                    )
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (MWK)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description / Notes") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedMemberId, selectedTypeId, amount, description) },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) { Text("Save Deposit") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ReversalDialog(
    contribution: ContributionEntity,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Authorize Reversal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Original entry of ${MoneyFormatter.formatMwk(contribution.amount)} for ${contribution.memberName} will be preserved for audit compliance. A negative adjustment will be posted.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reversal Reason") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason) },
                colors = ButtonDefaults.buttonColors(containerColor = RedError)
            ) { Text("Post Reversal") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ApplyLoanDialog(
    defaultRate: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String, Int) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var purpose by remember { mutableStateOf("") }
    var months by remember { mutableStateOf("3") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Request Group Loan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Standard group interest rate: $defaultRate%", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Loan Amount (MWK)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = months,
                    onValueChange = { months = it.filter { c -> c.isDigit() } },
                    label = { Text("Repayment Duration (Months)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = purpose,
                    onValueChange = { purpose = it },
                    label = { Text("Purpose (e.g. Small business, farming)") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(amount, purpose, months.toIntOrNull() ?: 3) },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) { Text("Submit Request") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ReviewLoanDialog(
    app: LoanApplicationEntity,
    isApprove: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var rate by remember { mutableStateOf(app.proposedInterestRate.stripTrailingZeros().toPlainString()) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isApprove) "Approve Loan" else "Reject Loan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${app.memberName} requested ${MoneyFormatter.formatMwk(app.requestedAmount)} for ${app.durationMonths} months.",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (isApprove) {
                    OutlinedTextField(
                        value = rate,
                        onValueChange = { rate = it },
                        label = { Text("Interest Rate (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Chairperson Note") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(rate, note) },
                colors = ButtonDefaults.buttonColors(containerColor = if (isApprove) GreenSuccess else RedError)
            ) { Text(if (isApprove) "Confirm Approval" else "Confirm Rejection") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RecordRepaymentDialog(
    loan: LoanEntity,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Loan Repayment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Borrower: ${loan.memberName}\nOutstanding Balance: ${MoneyFormatter.formatMwk(loan.outstandingBalance)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Repayment Amount (MWK)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Receipt / Notes") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(amount, notes) },
                colors = ButtonDefaults.buttonColors(containerColor = GreenSuccess)
            ) { Text("Save Payment") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
