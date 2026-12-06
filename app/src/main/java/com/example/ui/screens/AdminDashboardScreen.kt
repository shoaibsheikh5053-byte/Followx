package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PublishedWithChanges
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AlertStatus
import com.example.data.model.AuditLog
import com.example.data.model.CoinTransaction
import com.example.data.model.EconomyCalculator
import com.example.data.model.EconomyConfig
import com.example.data.model.Promotion
import com.example.data.model.RedemptionStatus
import com.example.data.model.ReferralRecord
import com.example.data.model.ReferralStatus
import com.example.data.model.RewardItem
import com.example.data.model.RewardRedemption
import com.example.data.model.SubmissionStatus
import com.example.data.model.SuspiciousActivity
import com.example.data.model.TaskItem
import com.example.data.model.TaskSubmission
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CoinAmber
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RoseError
import com.example.ui.theme.SapphireBlue
import com.example.ui.theme.WarningOrange
import com.example.ui.viewmodel.AdminViewModel

@Composable
fun AdminDashboardScreen(
    usersState: UiState<List<UserProfile>>,
    tasksState: UiState<List<TaskItem>>,
    submissionsState: UiState<List<TaskSubmission>>,
    rewardsState: UiState<List<RewardItem>>,
    promotionsState: UiState<List<Promotion>>,
    referralsState: UiState<List<ReferralRecord>>,
    transactionsState: UiState<List<CoinTransaction>>,
    redemptionsState: UiState<List<RewardRedemption>>,
    alertsState: UiState<List<SuspiciousActivity>>,
    auditLogsState: UiState<List<AuditLog>>,
    economyConfig: EconomyConfig,
    isBusy: Boolean,
    adminViewModel: AdminViewModel
) {
    val context = LocalContext.current
    var selectedSection by remember { mutableIntStateOf(0) }
    var userQuery by remember { mutableStateOf("") }

    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var showRewardDialog by remember { mutableStateOf(false) }
    var editingReward by remember { mutableStateOf<RewardItem?>(null) }
    var showPromoDialog by remember { mutableStateOf(false) }
    var editingPromo by remember { mutableStateOf<Promotion?>(null) }
    var adjustUser by remember { mutableStateOf<UserProfile?>(null) }
    var rejectingSub by remember { mutableStateOf<TaskSubmission?>(null) }
    var pendingConfirm by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val submissions = (submissionsState as? UiState.Success)?.data.orEmpty()
    val rewards = (rewardsState as? UiState.Success)?.data.orEmpty()
    val promotions = (promotionsState as? UiState.Success)?.data.orEmpty()
    val referrals = (referralsState as? UiState.Success)?.data.orEmpty()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()
    val redemptions = (redemptionsState as? UiState.Success)?.data.orEmpty()
    val alerts = (alertsState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditLogsState as? UiState.Success)?.data.orEmpty()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Admin Control Center",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "RBAC governance, economy tuning, reviews & audit logs",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                    StatusBadge(text = "RBAC ACTIVE", color = EmeraldSuccess)
                }
            }

            item {
                val sections = listOf(
                    "Analytics",
                    "Users",
                    "Tasks",
                    "Submissions",
                    "Rewards & Promos",
                    "Economy & Referrals",
                    "Alerts & Audit"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(sections.indices.toList()) { idx ->
                        FilterChip(
                            selected = selectedSection == idx,
                            onClick = { selectedSection = idx },
                            label = { Text(sections[idx]) },
                            modifier = Modifier.testTag("admin_tab_$idx")
                        )
                    }
                }
            }

            when (selectedSection) {
                0 -> {
                    val dailyReport = EconomyCalculator.buildReport("Daily (24h)", transactions, 1)
                    val weeklyReport = EconomyCalculator.buildReport("Weekly (7d)", transactions, 7)
                    val monthlyReport = EconomyCalculator.buildReport("Monthly (30d)", transactions, 30)

                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AnalyticsMetricCard("Users", users.size.toString(), ElectricViolet, Modifier.weight(1f))
                            AnalyticsMetricCard("Circulating Coins", users.sumOf { it.coinBalance }.toString(), CoinAmber, Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AnalyticsMetricCard("Circulating Diamonds", users.sumOf { it.diamondBalance }.toString(), CyanGlow, Modifier.weight(1f))
                            AnalyticsMetricCard("Pending Reviews", submissions.count { it.parsedStatus == SubmissionStatus.PENDING }.toString(), WarningOrange, Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AnalyticsMetricCard("Active Tasks", tasks.count { it.active }.toString(), SapphireBlue, Modifier.weight(1f))
                            AnalyticsMetricCard("Open Alerts", alerts.count { it.parsedStatus == AlertStatus.OPEN }.toString(), RoseError, Modifier.weight(1f))
                        }
                    }
                    item { SectionHeader(title = "Period Reports (Daily / Weekly / Monthly)") }
                    items(listOf(dailyReport, weeklyReport, monthlyReport), key = { it.periodLabel }) { report ->
                        GlassCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(report.periodLabel, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                StatusBadge("${report.transactionCount} TXS", SapphireBlue)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Coins: +${report.coinsCredited} issued / -${report.coinsRedeemed} redeemed",
                                style = MaterialTheme.typography.bodySmall.copy(color = CoinAmber)
                            )
                            Text(
                                text = "Diamonds: +${report.diamondsCredited} issued / -${report.diamondsRedeemed} redeemed",
                                style = MaterialTheme.typography.bodySmall.copy(color = CyanGlow)
                            )
                        }
                    }
                    item {
                        GlassCard {
                            SectionHeader(
                                title = "Quick Operations",
                                subtitle = "Seed starter catalog, run fraud scan, or export ledger report"
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            PrimaryGradientButton(
                                text = "Publish Starter Catalog & Config",
                                onClick = { adminViewModel.seedStarterCatalog() },
                                enabled = !isBusy,
                                icon = Icons.Rounded.PublishedWithChanges,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "admin_seed_catalog_button"
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { adminViewModel.runSuspiciousActivityScan(users, transactions, referrals) },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f).testTag("admin_fraud_scan_button")
                                ) {
                                    Icon(Icons.Rounded.Security, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Fraud Scan")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val csv = buildString {
                                            appendLine("id,userId,currency,type,amount,status,title")
                                            transactions.take(100).forEach { tx ->
                                                appendLine("${tx.id},${tx.userId},${tx.currencyType},${tx.type},${tx.amount},${tx.status},\"${tx.title.replace("\"", "'")}\"")
                                            }
                                        }
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/csv"
                                            putExtra(Intent.EXTRA_SUBJECT, "FollowX Ledger Export")
                                            putExtra(Intent.EXTRA_TEXT, csv)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Export FollowX Report"))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Export CSV")
                                }
                            }
                        }
                    }
                    item { SectionHeader(title = "Recent Ledger (${transactions.size} total)") }
                    items(transactions.take(8), key = { it.id }) { tx ->
                        TransactionRowCard(tx = tx, showMetadata = true)
                    }
                }

                1 -> {
                    val filteredUsers = users.filter { u ->
                        val q = userQuery.trim().lowercase()
                        q.isBlank() || u.username.lowercase().contains(q) || u.email.lowercase().contains(q) || u.displayName.lowercase().contains(q)
                    }
                    item {
                        OutlinedTextField(
                            value = userQuery,
                            onValueChange = { userQuery = it },
                            label = { Text("Search users by username, name, or email") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("admin_user_search")
                        )
                    }
                    item { SectionHeader(title = "Manage Users (${filteredUsers.size})") }
                    items(filteredUsers, key = { it.userId }) { user ->
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${user.displayName} (@${user.username})", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${user.email} • ${user.coinBalance} C • ${user.diamondBalance} D • Ref:${user.referralCount}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (user.suspended) StatusBadge("SUSPENDED", RoseError)
                                    if (user.flaggedSuspicious) StatusBadge("FLAGGED", WarningOrange)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { adjustUser = user }, modifier = Modifier.weight(1f)) {
                                    Text("Adjust Wallet")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val actionLabel = if (user.suspended) "Reactivate" else "Suspend"
                                        pendingConfirm = Triple(
                                            "$actionLabel User?",
                                            "$actionLabel @${user.username} (${user.email})?"
                                        ) { adminViewModel.toggleSuspension(user) }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (user.suspended) "Reactivate" else "Suspend")
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        PrimaryGradientButton(
                            text = "Create New Task",
                            onClick = {
                                editingTask = null
                                showTaskDialog = true
                            },
                            icon = Icons.Rounded.Add,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "admin_add_task_button"
                        )
                    }
                    items(tasks, key = { it.id }) { task ->
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(task.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "+${task.rewardCoins}C +${task.rewardDiamonds}D • Limit:${task.maxCompletionsPerUser} • ${if (task.requiresManualReview) "Manual" else "Instant"} • ${if (task.active) "Active" else "Paused"}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    )
                                }
                                Row {
                                    TextButton(onClick = {
                                        editingTask = task
                                        showTaskDialog = true
                                    }) { Text("Edit") }
                                    IconButton(onClick = {
                                        pendingConfirm = Triple("Delete Task?", "Delete \"${task.title}\"?") {
                                            adminViewModel.deleteTask(task.id)
                                        }
                                    }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete task", tint = RoseError)
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item {
                        SectionHeader(
                            title = "Task Verification Queue (${submissions.size})",
                            subtitle = "${submissions.count { it.parsedStatus == SubmissionStatus.PENDING }} awaiting review"
                        )
                    }
                    if (submissions.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Task Submissions",
                                message = "Creator verification proofs appear here for approval or rejection."
                            )
                        }
                    } else {
                        items(submissions, key = { it.id }) { sub ->
                            val badgeColor = when (sub.parsedStatus) {
                                SubmissionStatus.PENDING -> WarningOrange
                                SubmissionStatus.APPROVED -> EmeraldSuccess
                                SubmissionStatus.REJECTED -> RoseError
                            }
                            GlassCard {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(sub.taskTitle, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    StatusBadge(sub.parsedStatus.label.uppercase(), badgeColor)
                                }
                                Text(
                                    text = "@${sub.username} (${sub.userEmail}) • Attempt #${sub.attemptCount} • +${sub.rewardCoins}C +${sub.rewardDiamonds}D",
                                    style = MaterialTheme.typography.bodySmall.copy(color = CyanGlow)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Proof: ${sub.proofNote}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (sub.parsedStatus == SubmissionStatus.PENDING) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { adminViewModel.reviewSubmission(sub, true, "") },
                                            enabled = !isBusy,
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Approve & Credit") }
                                        OutlinedButton(
                                            onClick = { rejectingSub = sub },
                                            enabled = !isBusy,
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Reject", color = RoseError) }
                                    }
                                }
                            }
                        }
                    }
                }

                4 -> {
                    item {
                        PrimaryGradientButton(
                            text = "Create New Reward",
                            onClick = {
                                editingReward = null
                                showRewardDialog = true
                            },
                            icon = Icons.Rounded.Add,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "admin_add_reward_button"
                        )
                    }
                    items(rewards, key = { it.id }) { reward ->
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(reward.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${reward.costCoins}C / ${reward.costDiamonds}D • Stock:${reward.stockCount} • ${if (reward.active) "Active" else "Paused"}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    )
                                }
                                Row {
                                    TextButton(onClick = {
                                        editingReward = reward
                                        showRewardDialog = true
                                    }) { Text("Edit") }
                                    IconButton(onClick = {
                                        pendingConfirm = Triple("Delete Reward?", "Remove \"${reward.title}\"?") {
                                            adminViewModel.deleteReward(reward.id)
                                        }
                                    }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete reward", tint = RoseError)
                                    }
                                }
                            }
                        }
                    }

                    item { SectionHeader(title = "Promotional Codes (${promotions.size})") }
                    item {
                        OutlinedButton(
                            onClick = {
                                editingPromo = null
                                showPromoDialog = true
                            },
                            modifier = Modifier.fillMaxWidth().testTag("admin_add_promo_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create Promo Code")
                        }
                    }
                    items(promotions, key = { it.id }) { promo ->
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${promo.code} — ${promo.title}", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "+${promo.rewardCoins}C +${promo.rewardDiamonds}D • Used ${promo.usedCount}/${promo.maxUses}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    )
                                }
                                Row {
                                    TextButton(onClick = {
                                        editingPromo = promo
                                        showPromoDialog = true
                                    }) { Text("Edit") }
                                    IconButton(onClick = {
                                        pendingConfirm = Triple("Delete Promo?", "Delete promo ${promo.code}?") {
                                            adminViewModel.deletePromotion(promo.id)
                                        }
                                    }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete promo", tint = RoseError)
                                    }
                                }
                            }
                        }
                    }
                }

                5 -> {
                    item {
                        EconomyConfigEditorCard(
                            config = economyConfig,
                            isBusy = isBusy,
                            onSaveConfig = { adminViewModel.saveEconomyConfig(it) }
                        )
                    }
                    item { SectionHeader(title = "Referral Monitoring (${referrals.size})") }
                    if (referrals.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Referrals Recorded",
                                message = "Creator invitations and fraud flags appear here automatically."
                            )
                        }
                    } else {
                        items(referrals, key = { it.id }) { ref ->
                            GlassCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${ref.referrerCode} -> ${ref.referredEmail}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text(
                                            text = "+${ref.rewardCoins}C +${ref.rewardDiamonds}D • Status: ${ref.parsedStatus.label}",
                                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        )
                                    }
                                    TextButton(onClick = { adminViewModel.flagReferralFraud(ref) }) {
                                        Text(
                                            text = if (ref.fraudFlag || ref.parsedStatus == ReferralStatus.FLAGGED) "Clear Flag" else "Flag Fraud",
                                            color = if (ref.fraudFlag) EmeraldSuccess else RoseError
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                6 -> {
                    item { SectionHeader(title = "Suspicious Activity Alerts (${alerts.size})") }
                    if (alerts.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Fraud Alerts",
                                message = "Run a scan from Analytics to audit account activity and velocity."
                            )
                        }
                    } else {
                        items(alerts, key = { it.id }) { alert ->
                            GlassCard(borderColor = WarningOrange.copy(alpha = 0.5f)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(alert.reason, style = MaterialTheme.typography.titleMedium)
                                    StatusBadge(alert.parsedStatus.label.uppercase(), WarningOrange)
                                }
                                Text("${alert.userEmail} • ${alert.details}", style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { adminViewModel.updateAlertStatus(alert.id, AlertStatus.REVIEWED) }) { Text("Mark Reviewed") }
                                    TextButton(onClick = { adminViewModel.updateAlertStatus(alert.id, AlertStatus.DISMISSED) }) { Text("Dismiss") }
                                }
                            }
                        }
                    }

                    item { SectionHeader(title = "Redemption Fulfillment Queue (${redemptions.size})") }
                    items(redemptions, key = { it.id }) { order ->
                        GlassCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(order.rewardTitle, style = MaterialTheme.typography.titleMedium)
                                StatusBadge(order.parsedStatus.label.uppercase(), CyanGlow)
                            }
                            Text("User: ${order.userId.take(10)}... • ${order.costCoins}C / ${order.costDiamonds}D", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { adminViewModel.updateRedemptionStatus(order.id, RedemptionStatus.APPROVED, "Verified & queued") }) { Text("Approve") }
                                TextButton(onClick = { adminViewModel.updateRedemptionStatus(order.id, RedemptionStatus.FULFILLED, "Delivered in-app") }) { Text("Fulfill") }
                                TextButton(onClick = { adminViewModel.updateRedemptionStatus(order.id, RedemptionStatus.REJECTED, "Policy review failed") }) { Text("Reject", color = RoseError) }
                            }
                        }
                    }

                    item { SectionHeader(title = "Administrative Audit Logs (${auditLogs.size})") }
                    items(auditLogs.take(20), key = { it.id }) { log ->
                        GlassCard(contentPadding = PaddingValues(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(log.action, style = MaterialTheme.typography.titleSmall.copy(color = ElectricViolet, fontWeight = FontWeight.Bold))
                                StatusBadge(log.targetType, SapphireBlue)
                            }
                            Text(log.details, style = MaterialTheme.typography.bodySmall)
                            Text("By ${log.adminEmail} • Target ${log.targetId}", style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showTaskDialog) {
        TaskEditorDialog(
            existing = editingTask,
            onSave = { title, desc, instructions, cat, coins, diamonds, mins, prompt, daily, manual, maxComp, expiry, active ->
                adminViewModel.saveTask(
                    editingTask?.id, title, desc, instructions, cat, coins, diamonds,
                    mins, prompt, daily, manual, maxComp, expiry, active
                )
                showTaskDialog = false
            },
            onDismiss = { showTaskDialog = false }
        )
    }

    if (showRewardDialog) {
        RewardEditorDialog(
            existing = editingReward,
            onSave = { title, desc, cat, currency, costCoins, costDiamonds, stock, active ->
                adminViewModel.saveReward(editingReward?.id, title, desc, cat, currency, costCoins, costDiamonds, stock, active)
                showRewardDialog = false
            },
            onDismiss = { showRewardDialog = false }
        )
    }

    if (showPromoDialog) {
        PromoEditorDialog(
            existing = editingPromo,
            onSave = { code, title, desc, coins, diamonds, maxUses, active ->
                adminViewModel.savePromotion(editingPromo?.id, code, title, desc, coins, diamonds, maxUses, active)
                showPromoDialog = false
            },
            onDismiss = { showPromoDialog = false }
        )
    }

    adjustUser?.let { target ->
        AdjustWalletDialog(
            user = target,
            onConfirm = { coinDelta, diamondDelta, reason ->
                adminViewModel.adjustUserWallet(target, coinDelta, diamondDelta, reason)
                adjustUser = null
            },
            onDismiss = { adjustUser = null }
        )
    }

    rejectingSub?.let { sub ->
        RejectSubmissionDialog(
            submission = sub,
            onConfirm = { reason ->
                adminViewModel.reviewSubmission(sub, false, reason)
                rejectingSub = null
            },
            onDismiss = { rejectingSub = null }
        )
    }

    pendingConfirm?.let { (title, msg, onConfirm) ->
        ConfirmSensitiveActionDialog(
            title = title,
            message = msg,
            confirmLabel = "Confirm",
            onConfirm = {
                onConfirm()
                pendingConfirm = null
            },
            onDismiss = { pendingConfirm = null }
        )
    }
}

@Composable
private fun AnalyticsMetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier, borderColor = accent.copy(alpha = 0.4f)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

@Composable
private fun EconomyConfigEditorCard(
    config: EconomyConfig,
    isBusy: Boolean,
    onSaveConfig: (EconomyConfig) -> Unit
) {
    var baseCoins by remember(config) { mutableStateOf(config.dailyCheckInBaseCoins.toString()) }
    var maxCoins by remember(config) { mutableStateOf(config.dailyCheckInMaxCoins.toString()) }
    var streakDiamonds by remember(config) { mutableStateOf(config.streakMilestoneDiamonds.toString()) }
    var adCoins by remember(config) { mutableStateOf(config.rewardedAdCoins.toString()) }
    var dailyCoinLimit by remember(config) { mutableStateOf(config.dailyCoinEarningLimit.toString()) }
    var dailyDiamondLimit by remember(config) { mutableStateOf(config.dailyDiamondEarningLimit.toString()) }
    var refCoins by remember(config) { mutableStateOf(config.referralCoinReward.toString()) }
    var refDiamonds by remember(config) { mutableStateOf(config.referralDiamondReward.toString()) }

    LaunchedEffect(config) {
        baseCoins = config.dailyCheckInBaseCoins.toString()
        maxCoins = config.dailyCheckInMaxCoins.toString()
        streakDiamonds = config.streakMilestoneDiamonds.toString()
        adCoins = config.rewardedAdCoins.toString()
        dailyCoinLimit = config.dailyCoinEarningLimit.toString()
        dailyDiamondLimit = config.dailyDiamondEarningLimit.toString()
        refCoins = config.referralCoinReward.toString()
        refDiamonds = config.referralDiamondReward.toString()
    }

    GlassCard {
        SectionHeader(
            title = "Economy & Reward Policy",
            subtitle = "Server-enforced reward amounts, daily caps & referral payouts"
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = baseCoins, onValueChange = { baseCoins = it }, label = { Text("Check-In Base") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = maxCoins, onValueChange = { maxCoins = it }, label = { Text("Check-In Max") }, modifier = Modifier.weight(1f), singleLine = true)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = streakDiamonds, onValueChange = { streakDiamonds = it }, label = { Text("7d Streak D") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = adCoins, onValueChange = { adCoins = it }, label = { Text("Ad Coins") }, modifier = Modifier.weight(1f), singleLine = true)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = dailyCoinLimit, onValueChange = { dailyCoinLimit = it }, label = { Text("Daily Coin Cap") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = dailyDiamondLimit, onValueChange = { dailyDiamondLimit = it }, label = { Text("Daily Diamond Cap") }, modifier = Modifier.weight(1f), singleLine = true)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = refCoins, onValueChange = { refCoins = it }, label = { Text("Referral Coins") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = refDiamonds, onValueChange = { refDiamonds = it }, label = { Text("Referral Diamonds") }, modifier = Modifier.weight(1f), singleLine = true)
        }
        Spacer(modifier = Modifier.height(12.dp))
        PrimaryGradientButton(
            text = "Save Economy Policy",
            onClick = {
                onSaveConfig(
                    config.copy(
                        dailyCheckInBaseCoins = baseCoins.toLongOrNull() ?: config.dailyCheckInBaseCoins,
                        dailyCheckInMaxCoins = maxCoins.toLongOrNull() ?: config.dailyCheckInMaxCoins,
                        streakMilestoneDiamonds = streakDiamonds.toLongOrNull() ?: config.streakMilestoneDiamonds,
                        rewardedAdCoins = adCoins.toLongOrNull() ?: config.rewardedAdCoins,
                        dailyCoinEarningLimit = dailyCoinLimit.toLongOrNull() ?: config.dailyCoinEarningLimit,
                        dailyDiamondEarningLimit = dailyDiamondLimit.toLongOrNull() ?: config.dailyDiamondEarningLimit,
                        referralCoinReward = refCoins.toLongOrNull() ?: config.referralCoinReward,
                        referralDiamondReward = refDiamonds.toLongOrNull() ?: config.referralDiamondReward
                    )
                )
            },
            enabled = !isBusy,
            icon = Icons.Rounded.Save,
            modifier = Modifier.fillMaxWidth(),
            testTag = "save_economy_config_button"
        )
    }
}
