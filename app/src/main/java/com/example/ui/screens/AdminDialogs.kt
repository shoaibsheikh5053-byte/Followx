package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.CurrencyType
import com.example.data.model.Promotion
import com.example.data.model.RewardCategory
import com.example.data.model.RewardItem
import com.example.data.model.TaskCategory
import com.example.data.model.TaskItem
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.ui.theme.RoseError

@Composable
fun TaskEditorDialog(
    existing: TaskItem?,
    onSave: (
        title: String,
        description: String,
        instructions: String,
        category: TaskCategory,
        rewardCoins: Long,
        rewardDiamonds: Long,
        estimatedMinutes: Long,
        verificationPrompt: String,
        repeatableDaily: Boolean,
        requiresManualReview: Boolean,
        maxCompletionsPerUser: Long,
        expiryDays: Long?,
        active: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var instructions by remember { mutableStateOf(existing?.instructions ?: "") }
    var coins by remember { mutableStateOf((existing?.rewardCoins ?: 30L).toString()) }
    var diamonds by remember { mutableStateOf((existing?.rewardDiamonds ?: 1L).toString()) }
    var mins by remember { mutableStateOf((existing?.estimatedMinutes ?: 5L).toString()) }
    var maxComp by remember { mutableStateOf((existing?.maxCompletionsPerUser ?: 1L).toString()) }
    var expiryDays by remember { mutableStateOf("30") }
    var prompt by remember { mutableStateOf(existing?.verificationPrompt ?: "Describe what you completed") }
    var category by remember { mutableStateOf(existing?.parsedCategory ?: TaskCategory.DAILY_CHALLENGE) }
    var daily by remember { mutableStateOf(existing?.repeatableDaily ?: false) }
    var manualReview by remember { mutableStateOf(existing?.requiresManualReview ?: false) }
    var active by remember { mutableStateOf(existing?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Create Task" else "Edit Task") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("Step Instructions") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = coins, onValueChange = { coins = it }, label = { Text("Coins") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = diamonds, onValueChange = { diamonds = it }, label = { Text("Diamonds") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = mins, onValueChange = { mins = it }, label = { Text("Minutes") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = maxComp, onValueChange = { maxComp = it }, label = { Text("Max/User") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(value = expiryDays, onValueChange = { expiryDays = it }, label = { Text("Expires In (Days, blank = none)") }, singleLine = true)
                OutlinedTextField(value = prompt, onValueChange = { prompt = it }, label = { Text("Verification Prompt") })
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TaskCategory.entries) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Repeatable Daily")
                    Switch(checked = daily, onCheckedChange = { daily = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Require Admin Review")
                    Switch(checked = manualReview, onCheckedChange = { manualReview = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Active")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    title,
                    desc,
                    instructions,
                    category,
                    coins.toLongOrNull()?.coerceIn(0L, 1000L) ?: 25L,
                    diamonds.toLongOrNull()?.coerceIn(0L, 500L) ?: 0L,
                    mins.toLongOrNull()?.coerceIn(1L, 180L) ?: 5L,
                    prompt,
                    daily,
                    manualReview,
                    maxComp.toLongOrNull()?.coerceIn(1L, 1000L) ?: 1L,
                    expiryDays.toLongOrNull()?.takeIf { it > 0L },
                    active
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun RewardEditorDialog(
    existing: RewardItem?,
    onSave: (String, String, RewardCategory, CurrencyType, Long, Long, Long, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var currencyType by remember { mutableStateOf(existing?.parsedCurrency ?: CurrencyType.COIN) }
    var costCoins by remember { mutableStateOf((existing?.costCoins ?: 100L).toString()) }
    var costDiamonds by remember { mutableStateOf((existing?.costDiamonds ?: 0L).toString()) }
    var stock by remember { mutableStateOf((existing?.stockCount ?: 50L).toString()) }
    var category by remember { mutableStateOf(existing?.parsedCategory ?: RewardCategory.CONTENT_TEMPLATES) }
    var active by remember { mutableStateOf(existing?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Create Reward" else "Edit Reward") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CurrencyType.entries) { cur ->
                        FilterChip(selected = currencyType == cur, onClick = { currencyType = cur }, label = { Text(cur.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = costCoins, onValueChange = { costCoins = it }, label = { Text("Coins") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = costDiamonds, onValueChange = { costDiamonds = it }, label = { Text("Diamonds") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(value = stock, onValueChange = { stock = it }, label = { Text("Stock") }, singleLine = true)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(RewardCategory.entries) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Active")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val c = if (currencyType == CurrencyType.DIAMOND) 0L else (costCoins.toLongOrNull()?.coerceIn(0L, 100000L) ?: 100L)
                val d = if (currencyType == CurrencyType.COIN) 0L else (costDiamonds.toLongOrNull()?.coerceIn(0L, 100000L) ?: 5L)
                onSave(
                    title, desc, category, currencyType, c, d,
                    stock.toLongOrNull()?.coerceIn(0L, 100000L) ?: 50L,
                    active
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun PromoEditorDialog(
    existing: Promotion?,
    onSave: (String, String, String, Long, Long, Long, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf(existing?.code ?: "") }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var coins by remember { mutableStateOf((existing?.rewardCoins ?: 50L).toString()) }
    var diamonds by remember { mutableStateOf((existing?.rewardDiamonds ?: 3L).toString()) }
    var maxUses by remember { mutableStateOf((existing?.maxUses ?: 500L).toString()) }
    var active by remember { mutableStateOf(existing?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Create Promo Code" else "Edit Promo Code") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = code, onValueChange = { code = it.uppercase() }, label = { Text("Promo Code") }, singleLine = true)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = coins, onValueChange = { coins = it }, label = { Text("Coins") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = diamonds, onValueChange = { diamonds = it }, label = { Text("Diamonds") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(value = maxUses, onValueChange = { maxUses = it }, label = { Text("Max Global Uses") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Active")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    code,
                    title,
                    desc,
                    coins.toLongOrNull()?.coerceIn(0L, 5000L) ?: 0L,
                    diamonds.toLongOrNull()?.coerceIn(0L, 500L) ?: 0L,
                    maxUses.toLongOrNull()?.coerceIn(1L, 1000000L) ?: 100L,
                    active
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AdjustWalletDialog(
    user: UserProfile,
    onConfirm: (coinDelta: Long, diamondDelta: Long, reason: String) -> Unit,
    onDismiss: () -> Unit
) {
    var coinDeltaStr by remember { mutableStateOf("25") }
    var diamondDeltaStr by remember { mutableStateOf("0") }
    var reason by remember { mutableStateOf("Admin Wallet Adjustment") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Wallet (@${user.username})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Current: ${user.coinBalance} Coins • ${user.diamondBalance} Diamonds",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = coinDeltaStr, onValueChange = { coinDeltaStr = it }, label = { Text("Coin Delta") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = diamondDeltaStr, onValueChange = { diamondDeltaStr = it }, label = { Text("Diamond Delta") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Audit Reason") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cDelta = coinDeltaStr.toLongOrNull() ?: 0L
                    val dDelta = diamondDeltaStr.toLongOrNull() ?: 0L
                    if (cDelta != 0L || dDelta != 0L) onConfirm(cDelta, dDelta, reason)
                }
            ) { Text("Apply Adjustment") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun RejectSubmissionDialog(
    submission: TaskSubmission,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember { mutableStateOf("Please include specific proof matching all task steps.") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reject Submission") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Task: ${submission.taskTitle} (@${submission.username})", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Rejection Reason (shown to creator)") },
                    minLines = 2
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason) }) { Text("Reject", color = RoseError) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ConfirmSensitiveActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel, color = RoseError) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
