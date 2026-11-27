package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ContributionFrequency
import com.example.core.DateUtils
import com.example.core.GroupRole
import com.example.core.MalawiPhoneUtils
import com.example.core.MeetingStatus
import com.example.core.MembershipStatus
import com.example.core.MoneyFormatter
import com.example.core.RolePermissions
import com.example.data.local.GroupMemberEntity
import com.example.data.local.MeetingEntity
import com.example.ui.FidoUiState
import com.example.ui.MainViewModel
import com.example.ui.components.AvatarBadge
import com.example.ui.components.EmptyWorkspaceCard
import com.example.ui.components.RoleChip
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GreenContainer
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.RedContainer
import com.example.ui.theme.RedError

@Composable
fun GroupsScreen(
    state: FidoUiState,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Members & Rules, 1 = Meetings & Records
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showJoinGroupDialog by remember { mutableStateOf(false) }
    var showRulesDialog by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<GroupMemberEntity?>(null) }
    var showScheduleMeetingDialog by remember { mutableStateOf(false) }
    var recordingMeeting by remember { mutableStateOf<MeetingEntity?>(null) }

    val roles = state.effectiveRoles

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Savings Groups", style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showJoinGroupDialog = true },
                        modifier = Modifier.testTag("join_group_button")
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Join")
                    }
                    Button(
                        onClick = { showCreateGroupDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        modifier = Modifier.testTag("create_group_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New")
                    }
                }
            }
        }

        // Group Selector Strip
        if (state.userGroups.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.userGroups, key = { it.id }) { group ->
                        val selected = group.id == state.activeGroup?.id
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.selectActiveGroup(group.id) },
                            label = { Text(group.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NavyPrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
        }

        val activeGroup = state.activeGroup
        if (activeGroup == null) {
            item {
                EmptyWorkspaceCard(
                    title = "No Savings Group Yet",
                    message = "Create your community savings group to generate an invitation code, register members, and track contributions.",
                    primaryButtonLabel = "Create Savings Group",
                    onPrimaryClick = { showCreateGroupDialog = true }
                )
            }
        } else {
            // Active Group Summary Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = NavyPrimary)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeGroup.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.LocationOn,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.75f),
                                        modifier = Modifier.padding(end = 4.dp)
                                    )
                                    Text(
                                        text = activeGroup.location,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            if (RolePermissions.canManageGroup(roles)) {
                                IconButton(
                                    onClick = { showRulesDialog = true },
                                    modifier = Modifier.testTag("edit_group_rules_btn")
                                ) {
                                    Icon(
                                        Icons.Rounded.Settings,
                                        contentDescription = "Group Settings",
                                        tint = Color.White
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatusPill(
                                text = "Code: ${activeGroup.groupCode}",
                                containerColor = GoldContainer,
                                contentColor = GoldDark
                            )
                            StatusPill(
                                text = "${activeGroup.contributionFrequency.label}: ${
                                    MoneyFormatter.formatCompactMwk(activeGroup.defaultContributionAmount)
                                }",
                                containerColor = Color.White.copy(alpha = 0.16f),
                                contentColor = Color.White
                            )
                            StatusPill(
                                text = "${activeGroup.defaultInterestRate.stripTrailingZeros().toPlainString()}% Int.",
                                containerColor = Color.White.copy(alpha = 0.16f),
                                contentColor = Color.White
                            )
                        }
                    }
                }
            }

            // Tab Switcher: Members vs Meetings
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("Members (${state.members.size})") }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("Meetings (${state.meetings.size})") }
                }
            }

            if (selectedTab == 0) {
                item {
                    SectionHeader(
                        title = "Group Members",
                        actionLabel = if (RolePermissions.canManageMembers(roles)) "+ Register Member" else null,
                        onActionClick = { showAddMemberDialog = true }
                    )
                }

                items(state.members, key = { it.id }) { member ->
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
                            AvatarBadge(name = member.fullName)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.fullName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${MalawiPhoneUtils.formatDisplay(member.phoneNumber)} • ${member.memberNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    member.roles.forEach { RoleChip(role = it) }
                                    if (member.status != MembershipStatus.ACTIVE) {
                                        StatusPill(member.status.label, RedContainer, RedError)
                                    }
                                }
                            }
                            if (RolePermissions.canManageMembers(roles)) {
                                IconButton(
                                    onClick = { editingMember = member },
                                    modifier = Modifier.testTag("edit_member_${member.id}")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Manage member roles", tint = NavyPrimary)
                                }
                            }
                        }
                    }
                }
            } else {
                // Meetings & Records Tab
                item {
                    SectionHeader(
                        title = "Meetings & Minutes",
                        actionLabel = if (RolePermissions.canManageMeetings(roles)) "+ Schedule" else null,
                        onActionClick = { showScheduleMeetingDialog = true }
                    )
                }

                if (state.meetings.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Text(
                                text = "No meetings scheduled yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(state.meetings, key = { it.id }) { meeting ->
                        val minutes by viewModel.observeMinutes(meeting.id).collectAsStateWithLifecycle(initialValue = null)
                        val attendance by viewModel.observeAttendance(meeting.id).collectAsStateWithLifecycle(initialValue = emptyList())

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.Event, contentDescription = null, tint = NavyPrimary)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(meeting.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                    StatusPill(
                                        text = meeting.status.label,
                                        containerColor = if (meeting.status == MeetingStatus.COMPLETED) GreenContainer else NavyContainer,
                                        contentColor = if (meeting.status == MeetingStatus.COMPLETED) GreenSuccess else NavyPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${DateUtils.formatShortDate(meeting.meetingDate)} • ${meeting.venue}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Agenda: ${meeting.agenda}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                                if (minutes != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Attendance: ${attendance.count { it.isPresent }}/${attendance.size} • Decisions: ${minutes!!.decisions}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GreenSuccess
                                    )
                                    Text(
                                        text = "Approved Financials: ${minutes!!.approvedFinancialActivities}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (RolePermissions.canManageMeetings(roles)) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedButton(
                                        onClick = { recordingMeeting = meeting },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (minutes == null) "Record Attendance & Minutes" else "Update Minutes")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    if (showCreateGroupDialog) {
        CreateGroupDialog(
            onDismiss = { showCreateGroupDialog = false },
            onCreate = { name, loc, desc, freq, amount, rate, mult ->
                viewModel.createGroup(name, loc, desc, freq, amount, rate, mult) {
                    showCreateGroupDialog = false
                }
            }
        )
    }

    if (showJoinGroupDialog) {
        JoinGroupDialog(
            onDismiss = { showJoinGroupDialog = false },
            onJoin = { code ->
                viewModel.joinGroupByCode(code) { showJoinGroupDialog = false }
            }
        )
    }

    if (showRulesDialog && state.activeGroup != null) {
        EditGroupRulesDialog(
            group = state.activeGroup,
            onDismiss = { showRulesDialog = false },
            onSave = { freq, amount, rate, mult ->
                viewModel.updateGroupRules(freq, amount, rate, mult) { showRulesDialog = false }
            }
        )
    }

    if (showAddMemberDialog) {
        RegisterMemberDialog(
            onDismiss = { showAddMemberDialog = false },
            onAdd = { name, phone, selectedRoles ->
                viewModel.registerMember(name, phone, selectedRoles) { showAddMemberDialog = false }
            }
        )
    }

    editingMember?.let { member ->
        ManageMemberDialog(
            member = member,
            onDismiss = { editingMember = null },
            onSave = { updatedRoles, status ->
                viewModel.updateMemberRolesAndStatus(member.id, updatedRoles, status) {
                    editingMember = null
                }
            }
        )
    }

    if (showScheduleMeetingDialog) {
        ScheduleMeetingDialog(
            onDismiss = { showScheduleMeetingDialog = false },
            onSchedule = { title, days, venue, agenda ->
                viewModel.scheduleMeeting(title, days, venue, agenda) { showScheduleMeetingDialog = false }
            }
        )
    }

    recordingMeeting?.let { mtg ->
        RecordMinutesDialog(
            meeting = mtg,
            members = state.members,
            onDismiss = { recordingMeeting = null },
            onSave = { presentIds, summary, decisions, financial ->
                viewModel.saveMeetingRecords(mtg, presentIds, summary, decisions, financial) {
                    recordingMeeting = null
                }
            }
        )
    }
}

@Composable
private fun CreateGroupDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String, ContributionFrequency, String, String, Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("Lilongwe, Malawi") }
    var description by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf(ContributionFrequency.MONTHLY) }
    var amount by remember { mutableStateOf("20000") }
    var rate by remember { mutableStateOf("10") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Savings Group") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Group Name") }, singleLine = true)
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location / District") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") })
                Text("Contribution Frequency", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ContributionFrequency.entries.forEach { f ->
                        FilterChip(
                            selected = frequency == f,
                            onClick = { frequency = f },
                            label = { Text(f.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Default Amount (MWK)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = rate,
                    onValueChange = { rate = it },
                    label = { Text("Loan Interest Rate (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, location, description, frequency, amount, rate, 3) },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) { Text("Create Group") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun JoinGroupDialog(onDismiss: () -> Unit, onJoin: (String) -> Unit) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join Savings Group") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Enter the group invitation code (e.g. FIDO-LLW-2026):", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase() },
                    label = { Text("Invitation Code") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onJoin(code) },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) { Text("Join Group") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditGroupRulesDialog(
    group: com.example.data.local.GroupEntity,
    onDismiss: () -> Unit,
    onSave: (ContributionFrequency, String, String, Int) -> Unit
) {
    var freq by remember { mutableStateOf(group.contributionFrequency) }
    var amount by remember { mutableStateOf(group.defaultContributionAmount.stripTrailingZeros().toPlainString()) }
    var rate by remember { mutableStateOf(group.defaultInterestRate.stripTrailingZeros().toPlainString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Group Rules & Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ContributionFrequency.entries.forEach { f ->
                        FilterChip(selected = freq == f, onClick = { freq = f }, label = { Text(f.label) })
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Contribution Amount (MWK)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = rate,
                    onValueChange = { rate = it },
                    label = { Text("Loan Interest Rate (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(freq, amount, rate, group.loanMaxMultiplier) },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) { Text("Save Rules") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RegisterMemberDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, List<GroupRole>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var selectedRoles by remember { mutableStateOf(setOf(GroupRole.MEMBER)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register New Member") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true)
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Malawi Phone (099/088)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
                Text("Assign Roles", style = MaterialTheme.typography.labelMedium)
                GroupRole.entries.forEach { role ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedRoles = if (role in selectedRoles) {
                                    (selectedRoles - role).ifEmpty { setOf(GroupRole.MEMBER) }
                                } else {
                                    selectedRoles + role
                                }
                            }
                    ) {
                        Checkbox(checked = role in selectedRoles, onCheckedChange = null)
                        Text(role.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, phone, selectedRoles.toList()) },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Member")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ManageMemberDialog(
    member: GroupMemberEntity,
    onDismiss: () -> Unit,
    onSave: (List<GroupRole>, MembershipStatus) -> Unit
) {
    var roles by remember { mutableStateOf(member.roles.toSet()) }
    var status by remember { mutableStateOf(member.status) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage ${member.fullName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Roles (multiple allowed)", style = MaterialTheme.typography.labelMedium)
                GroupRole.entries.forEach { role ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                roles = if (role in roles) (roles - role).ifEmpty { setOf(GroupRole.MEMBER) } else roles + role
                            }
                    ) {
                        Checkbox(checked = role in roles, onCheckedChange = null)
                        Text(role.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text("Membership Status", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MembershipStatus.entries.forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(roles.toList(), status) },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) { Text("Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ScheduleMeetingDialog(
    onDismiss: () -> Unit,
    onSchedule: (String, Int, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var daysFromNow by remember { mutableStateOf("7") }
    var venue by remember { mutableStateOf("") }
    var agenda by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Group Meeting") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Meeting Title") })
                OutlinedTextField(
                    value = daysFromNow,
                    onValueChange = { daysFromNow = it.filter { c -> c.isDigit() } },
                    label = { Text("Days from today") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(value = venue, onValueChange = { venue = it }, label = { Text("Venue") })
                OutlinedTextField(value = agenda, onValueChange = { agenda = it }, label = { Text("Agenda") })
            }
        },
        confirmButton = {
            Button(
                onClick = { onSchedule(title, daysFromNow.toIntOrNull() ?: 7, venue, agenda) },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) { Text("Schedule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RecordMinutesDialog(
    meeting: MeetingEntity,
    members: List<GroupMemberEntity>,
    onDismiss: () -> Unit,
    onSave: (Set<String>, String, String, String) -> Unit
) {
    var presentIds by remember { mutableStateOf(members.map { it.id }.toSet()) }
    var summary by remember { mutableStateOf("") }
    var decisions by remember { mutableStateOf("") }
    var approvedFinancials by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Attendance & Minutes") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(meeting.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("Attendance Checklist", style = MaterialTheme.typography.labelMedium)
                members.forEach { m ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                presentIds = if (m.id in presentIds) presentIds - m.id else presentIds + m.id
                            }
                    ) {
                        Checkbox(checked = m.id in presentIds, onCheckedChange = null)
                        Text(m.fullName, style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Meeting Summary") })
                OutlinedTextField(value = decisions, onValueChange = { decisions = it }, label = { Text("Key Decisions") })
                OutlinedTextField(
                    value = approvedFinancials,
                    onValueChange = { approvedFinancials = it },
                    label = { Text("Approved Financial Activities") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(presentIds, summary, decisions, approvedFinancials) },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) { Text("Save Records") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
