package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.EconomyCalculator
import com.example.data.model.EconomyConfig
import com.example.data.model.SubmissionStatus
import com.example.data.model.TaskCategory
import com.example.data.model.TaskCompletion
import com.example.data.model.TaskItem
import com.example.data.model.TaskSubmission
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CoinGold
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.SapphireBlue
import com.example.ui.theme.WarningOrange
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun TasksScreen(
    profileState: UiState<UserProfile>,
    walletState: UiState<Wallet?>,
    economyConfig: EconomyConfig,
    tasksState: UiState<List<TaskItem>>,
    completionsState: UiState<List<TaskCompletion>>,
    submissionsState: UiState<List<TaskSubmission>>,
    startedTaskIds: Set<String>,
    isBusy: Boolean,
    isTaskCompleted: (TaskItem, List<TaskCompletion>, List<TaskSubmission>) -> Boolean,
    onStartTask: (String) -> Unit,
    onSubmitTask: (UserProfile, Wallet?, EconomyConfig, TaskItem, String, List<TaskSubmission>) -> Unit,
    onRetry: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf<TaskCategory?>(null) }
    var verifyingTask by remember { mutableStateOf<TaskItem?>(null) }
    var proofText by remember { mutableStateOf("") }

    val profile = (profileState as? UiState.Success)?.data
    val wallet = (walletState as? UiState.Success)?.data
    val completions = (completionsState as? UiState.Success)?.data.orEmpty()
    val submissions = (submissionsState as? UiState.Success)?.data.orEmpty()
    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.US) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when (tasksState) {
            is UiState.Loading -> LoadingStateBox("Loading creator challenges...")
            is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(tasksState.message, onRetry = onRetry) }
            is UiState.Success -> {
                val filteredTasks = tasksState.data.filter {
                    selectedCategory == null || it.parsedCategory == selectedCategory
                }
                LazyColumn(
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Column {
                            Text(
                                text = "Creator Task Marketplace",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "Verified organic growth, content planning & education challenges.",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }

                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedCategory == null,
                                    onClick = { selectedCategory = null },
                                    label = { Text("All Tasks") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RoyalPurple.copy(alpha = 0.25f),
                                        selectedLabelColor = ElectricViolet
                                    )
                                )
                            }
                            items(TaskCategory.entries) { category ->
                                FilterChip(
                                    selected = selectedCategory == category,
                                    onClick = { selectedCategory = category },
                                    label = { Text(category.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RoyalPurple.copy(alpha = 0.25f),
                                        selectedLabelColor = ElectricViolet
                                    )
                                )
                            }
                        }
                    }

                    if (filteredTasks.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Tasks in This Category",
                                message = "Try another filter or publish starter tasks from the Admin Panel.",
                                icon = Icons.Rounded.AssignmentTurnedIn
                            )
                        }
                    } else {
                        items(filteredTasks, key = { it.id }) { task ->
                            val today = EconomyCalculator.todayKey()
                            val taskSubs = submissions.filter { it.taskId == task.id }
                            val latestSub = taskSubs.firstOrNull { !task.repeatableDaily || it.dateKey == today }
                            val pendingReview = latestSub?.parsedStatus == SubmissionStatus.PENDING
                            val rejectedSub = latestSub?.takeIf { it.parsedStatus == SubmissionStatus.REJECTED }
                            val completed = isTaskCompleted(task, completions, submissions)
                            val expired = task.isExpired
                            val usedCount = taskSubs.count { it.parsedStatus != SubmissionStatus.REJECTED }
                            val isStarted = startedTaskIds.contains(task.id)

                            val border = when {
                                rejectedSub != null -> RoseError.copy(alpha = 0.5f)
                                pendingReview -> WarningOrange.copy(alpha = 0.5f)
                                completed -> EmeraldSuccess.copy(alpha = 0.5f)
                                isStarted -> SapphireBlue.copy(alpha = 0.5f)
                                else -> MaterialTheme.colorScheme.outline
                            }

                            GlassCard(borderColor = border) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusBadge(text = task.parsedCategory.label, color = ElectricViolet)
                                        if (task.requiresManualReview) {
                                            StatusBadge(text = "ADMIN REVIEW", color = SapphireBlue)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusBadge(text = "+${task.rewardCoins} C", color = CoinGold)
                                        if (task.rewardDiamonds > 0L) {
                                            StatusBadge(text = "+${task.rewardDiamonds} D", color = CyanGlow)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = task.description,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                                if (!task.instructions.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = task.instructions,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = CyanGlow,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "${task.estimatedMinutes} min • Limit $usedCount/${task.maxCompletionsPerUser}",
                                            style = MaterialTheme.typography.bodySmall.copy(color = CyanGlow)
                                        )
                                    }
                                    task.expiresAt?.let { exp ->
                                        Text(
                                            text = if (expired) "Expired" else "Expires ${dateFmt.format(exp.toDate())}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = if (expired) RoseError else WarningOrange
                                            )
                                        )
                                    }
                                }

                                // Workflow stage indicator
                                Spacer(modifier = Modifier.height(8.dp))
                                val workflowLabel = when {
                                    expired -> "EXPIRED"
                                    rejectedSub != null -> "REJECTED • RESUBMISSION OPEN"
                                    pendingReview -> "SUBMITTED • UNDER REVIEW"
                                    completed -> "APPROVED & REWARDED"
                                    isStarted -> "IN PROGRESS • READY TO SUBMIT"
                                    else -> "AVAILABLE"
                                }
                                val workflowColor = when {
                                    expired || rejectedSub != null -> RoseError
                                    pendingReview -> WarningOrange
                                    completed -> EmeraldSuccess
                                    isStarted -> SapphireBlue
                                    else -> ElectricViolet
                                }
                                StatusBadge(text = workflowLabel, color = workflowColor)

                                if (rejectedSub != null) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Reviewer feedback: ${rejectedSub.rejectionReason ?: "Please add clearer details."}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = RoseError)
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                if (!isStarted && !completed && !pendingReview && rejectedSub == null && !expired) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onStartTask(task.id) },
                                            enabled = !isBusy && profile != null && !profile.suspended,
                                            modifier = Modifier.weight(1f).height(50.dp),
                                            shape = RoundedCornerShape(16.dp)
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Start")
                                        }
                                        PrimaryGradientButton(
                                            text = "Submit +${task.rewardCoins}C",
                                            onClick = {
                                                proofText = ""
                                                verifyingTask = task
                                            },
                                            enabled = !isBusy && profile != null && !profile.suspended,
                                            icon = Icons.Rounded.AssignmentTurnedIn,
                                            modifier = Modifier.weight(1.4f),
                                            testTag = "task_claim_${task.id}"
                                        )
                                    }
                                } else {
                                    PrimaryGradientButton(
                                        text = when {
                                            expired -> "Task Expired"
                                            rejectedSub != null -> "Resubmit Verification"
                                            pendingReview -> "Under Admin Review"
                                            completed -> "Verified & Rewarded"
                                            else -> "Submit Verification (+${task.rewardCoins}C)"
                                        },
                                        onClick = {
                                            proofText = rejectedSub?.proofNote ?: ""
                                            verifyingTask = task
                                        },
                                        enabled = !expired && !completed && !pendingReview && !isBusy && profile != null && !profile.suspended,
                                        icon = when {
                                            rejectedSub != null -> Icons.Rounded.Refresh
                                            pendingReview -> Icons.Rounded.HourglassTop
                                            completed -> Icons.Rounded.CheckCircle
                                            else -> Icons.Rounded.AssignmentTurnedIn
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "task_claim_${task.id}"
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }

    val activeTask = verifyingTask
    if (activeTask != null && profile != null) {
        AlertDialog(
            onDismissRequest = { verifyingTask = null },
            shape = RoundedCornerShape(22.dp),
            title = { Text("Verify Task Completion") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = activeTask.verificationPrompt,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    OutlinedTextField(
                        value = proofText,
                        onValueChange = { proofText = it },
                        label = { Text("Your verification summary (min 3 chars)") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("task_proof_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSubmitTask(profile, wallet, economyConfig, activeTask, proofText, submissions)
                        verifyingTask = null
                    },
                    enabled = proofText.trim().length >= 3 && !isBusy,
                    modifier = Modifier.testTag("submit_task_proof_button")
                ) {
                    Text(
                        if (activeTask.requiresManualReview) "Submit for Review"
                        else "Submit & Claim +${activeTask.rewardCoins}C"
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { verifyingTask = null }) { Text("Cancel") }
            }
        )
    }
}
