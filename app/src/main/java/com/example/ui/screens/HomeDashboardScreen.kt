package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CoinTransaction
import com.example.data.model.CurrencyType
import com.example.data.model.EconomyCalculator
import com.example.data.model.EconomyConfig
import com.example.data.model.InstagramInsightsSnapshot
import com.example.data.model.TaskItem
import com.example.data.model.TransactionStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.remote.MetaIntegrationClient
import com.example.ui.components.CoinBalancePill
import com.example.ui.components.DiamondBalancePill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.FollowXAvatar
import com.example.ui.components.GlassCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CoinAmber
import com.example.ui.theme.CoinGold
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.SapphireBlue
import com.example.ui.theme.WarningOrange
import com.example.ui.viewmodel.InAppNotificationItem
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    profileState: UiState<UserProfile>,
    walletState: UiState<Wallet?>,
    economyConfig: EconomyConfig,
    tasksState: UiState<List<TaskItem>>,
    transactionsState: UiState<List<CoinTransaction>>,
    notifications: List<InAppNotificationItem>,
    insights: InstagramInsightsSnapshot?,
    isBusy: Boolean,
    onClaimDailyCheckIn: (UserProfile, Wallet?, EconomyConfig) -> Unit,
    onClaimRewardedAd: (UserProfile, Wallet?, EconomyConfig) -> Unit,
    onApplyReferralCode: (UserProfile, Wallet?, EconomyConfig, String) -> Unit,
    onRetry: () -> Unit,
    onNavigateToTasks: () -> Unit,
    onNavigateToRewards: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToWallet: () -> Unit,
    onNavigateToReferrals: () -> Unit
) {
    val context = LocalContext.current
    var showRulesDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showReferralDialog by remember { mutableStateOf(false) }
    var showRewardedAdModal by remember { mutableStateOf(false) }
    var referralInput by remember { mutableStateOf("") }

    when (profileState) {
        is UiState.Loading -> LoadingStateBox("Loading FollowX dashboard...")
        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(profileState.message, onRetry = onRetry) }
        is UiState.Success -> {
            val profile = profileState.data
            val wallet = (walletState as? UiState.Success)?.data
            val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
            val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()

            val coinBalance = wallet?.coinBalance ?: profile.coinBalance
            val diamondBalance = wallet?.diamondBalance ?: profile.diamondBalance
            val totalEarned = wallet?.totalCoinsEarned ?: profile.totalPointsEarned

            val lastCheckInMs = profile.lastCheckInAt?.toDate()?.time
            val checkInReady = lastCheckInMs == null ||
                (System.currentTimeMillis() - lastCheckInMs >= 20L * 3600L * 1000L)
            val (nextCoins, nextDiamonds) = EconomyCalculator.calculateCheckInRewards(profile.streakDays, economyConfig)

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Top Profile & Dual-Balance Bar
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onNavigateToProfile() }
                                    .padding(4.dp)
                            ) {
                                FollowXAvatar(
                                    displayName = profile.displayName,
                                    avatarUrl = profile.avatarUrl,
                                    avatarPreset = profile.avatarPreset,
                                    size = 44.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = profile.displayName,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${profile.username}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = { showNotificationsDialog = true },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("notifications_button")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (notifications.isNotEmpty()) {
                                                Badge { Text(notifications.size.coerceAtMost(9).toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Notifications,
                                            contentDescription = "Notifications",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { showRulesDialog = true },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("coin_rules_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = "Economy rules",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DiamondBalancePill(
                                    diamonds = diamondBalance,
                                    onClick = onNavigateToWallet
                                )
                                CoinBalancePill(
                                    coins = coinBalance,
                                    onClick = onNavigateToWallet
                                )
                            }
                        }
                    }

                    if (profile.suspended) {
                        item {
                            ErrorStateCard("Your account is currently suspended. Contact an administrator to review your status.")
                        }
                    }

                    // 2. Hero Dual-Currency Wallet & Daily Streak Card
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.large)
                                .border(1.dp, ElectricViolet.copy(alpha = 0.4f), MaterialTheme.shapes.large)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_hero_banner),
                                contentDescription = null,
                                modifier = Modifier.matchParentSize(),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                ObsidianBg.copy(alpha = 0.88f),
                                                RoyalPurple.copy(alpha = 0.35f),
                                                SapphireBlue.copy(alpha = 0.25f)
                                            )
                                        )
                                    )
                            )
                            Column(modifier = Modifier.padding(20.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge(text = "DAY ${profile.streakDays} STREAK", color = CoinAmber)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Diamond,
                                            contentDescription = null,
                                            tint = CyanGlow,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "$diamondBalance Diamonds • $totalEarned Total",
                                            style = MaterialTheme.typography.labelSmall.copy(color = CyanGlow)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "$coinBalance Coins",
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = if (checkInReady) {
                                        "Daily Check-In ready! Claim +$nextCoins coins & +$nextDiamonds diamond(s)."
                                    } else {
                                        "Daily Check-In claimed. Streak protected for today!"
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.82f))
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                PrimaryGradientButton(
                                    text = if (checkInReady) "Claim Daily Reward (+$nextCoins C, +$nextDiamonds D)" else "Checked In Today",
                                    onClick = { onClaimDailyCheckIn(profile, wallet, economyConfig) },
                                    enabled = checkInReady && !isBusy && !profile.suspended,
                                    icon = Icons.Rounded.LocalFireDepartment,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "daily_checkin_button"
                                )
                            }
                        }
                    }

                    // 3. Wallet & Referral Hub Shortcuts
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GlassCard(
                                modifier = Modifier.weight(1f).clickable { onNavigateToWallet() }.testTag("open_wallet_card"),
                                borderColor = CyanGlow.copy(alpha = 0.4f)
                            ) {
                                Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = "Wallet", tint = CyanGlow)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Wallet & Promos", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    "Ledger, limits & bonus codes",
                                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                            }
                            GlassCard(
                                modifier = Modifier.weight(1f).clickable { onNavigateToReferrals() }.testTag("open_referrals_card"),
                                borderColor = ElectricViolet.copy(alpha = 0.4f)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "Referrals", tint = ElectricViolet)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Referral Hub", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    "Invite & earn +${economyConfig.referralCoinReward}C / +${economyConfig.referralDiamondReward}D",
                                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                            }
                        }
                    }

                    // 4. Supported Earning Actions (Rewarded Ad & Quick Invite)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GlassCard(modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircle,
                                    contentDescription = "Rewarded Ad",
                                    tint = SapphireBlue,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Rewarded Ad", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "+${economyConfig.rewardedAdCoins} coins • ${profile.adRewardsToday}/${economyConfig.rewardedAdDailyLimit} today",
                                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { showRewardedAdModal = true },
                                    enabled = !isBusy && !profile.suspended && profile.adRewardsToday < economyConfig.rewardedAdDailyLimit,
                                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("watch_ad_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Watch (+${economyConfig.rewardedAdCoins})", maxLines = 1)
                                }
                            }

                            GlassCard(modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Referral Rewards",
                                    tint = ElectricViolet,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Invite Code", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = profile.referralCode,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = CoinAmber
                                    )
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { showReferralDialog = true },
                                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("referral_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Quick Apply", maxLines = 1)
                                }
                            }
                        }
                    }

                    // 5. Official Meta / Instagram Creator Insights Card
                    item {
                        GlassCard(
                            borderColor = if (insights?.isDemoData == false) EmeraldSuccess.copy(alpha = 0.5f) else SapphireBlue.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoGraph,
                                        contentDescription = "Instagram Creator Insights",
                                        tint = CyanGlow,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Instagram Insights", style = MaterialTheme.typography.titleMedium)
                                }
                                StatusBadge(
                                    text = if (insights?.isDemoData == false) "OFFICIAL META API" else "DEMO PREVIEW",
                                    color = if (insights?.isDemoData == false) EmeraldSuccess else WarningOrange
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            if (insights != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    InsightMetricColumn("Handle", insights.handle)
                                    InsightMetricColumn("Reach (7d)", insights.reach7d)
                                    InsightMetricColumn("Engagement", insights.engagementRate)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (insights.isDemoData) {
                                        "Sample demo creator metrics shown. Connect official Meta Graph API in Profile (never requires Instagram passwords)."
                                    } else {
                                        "Live metrics synced from Meta Graph API v21.0 (${insights.mediaCount} posts)."
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                            } else {
                                Text(
                                    text = "Link your creator account via Official Meta OAuth in Profile to view verified insights.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = {
                                    val oauthUri = MetaIntegrationClient.buildOfficialOAuthUri(profile.userId.take(12))
                                    if (oauthUri != null) {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, oauthUri))
                                    } else {
                                        onNavigateToProfile()
                                    }
                                },
                                modifier = Modifier.testTag("manage_instagram_button")
                            ) {
                                Text(
                                    text = if (MetaIntegrationClient.isMetaAppConfigured()) {
                                        "Authorize via Official Meta OAuth"
                                    } else {
                                        "Configure Meta Connection in Profile →"
                                    }
                                )
                            }
                        }
                    }

                    // 6. Available Tasks Preview
                    item {
                        SectionHeader(
                            title = "Available Tasks",
                            subtitle = "Verified organic growth challenges",
                            trailingText = "See all",
                            onTrailingClick = onNavigateToTasks
                        )
                    }

                    if (tasks.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Active Tasks Yet",
                                message = "Admins can publish starter challenges from the Admin Panel, or check back shortly.",
                                icon = Icons.Rounded.AddTask
                            )
                        }
                    } else {
                        items(tasks.take(3), key = { it.id }) { task ->
                            GlassCard(modifier = Modifier.clickable { onNavigateToTasks() }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        StatusBadge(text = task.parsedCategory.label, color = ElectricViolet)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(task.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${task.estimatedMinutes} min • ${if (task.repeatableDaily) "Daily Reset" else "One-Time"}",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        StatusBadge(text = "+${task.rewardCoins} coins", color = CoinGold)
                                        if (task.rewardDiamonds > 0L) {
                                            StatusBadge(text = "+${task.rewardDiamonds} diamonds", color = CyanGlow)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 7. Recent Transactions
                    item {
                        SectionHeader(
                            title = "Recent Transactions",
                            subtitle = "Immutable coin & diamond ledger",
                            trailingText = "Full Wallet",
                            onTrailingClick = onNavigateToWallet
                        )
                    }

                    if (transactions.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Transactions Yet",
                                message = "Claim your Daily Check-In or complete a task to start your ledger!"
                            )
                        }
                    } else {
                        items(transactions.take(6), key = { it.id }) { tx ->
                            TransactionRowCard(tx)
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }

            if (showRulesDialog) {
                CoinRulesDialog(config = economyConfig, onDismiss = { showRulesDialog = false })
            }

            if (showNotificationsDialog) {
                NotificationsDialog(
                    notifications = notifications,
                    onDismiss = { showNotificationsDialog = false }
                )
            }

            if (showReferralDialog) {
                ReferralDialog(
                    profile = profile,
                    config = economyConfig,
                    referralInput = referralInput,
                    onInputChange = { referralInput = it },
                    onCopyCode = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("FollowX Referral Code", profile.referralCode))
                    },
                    onApplyCode = {
                        onApplyReferralCode(profile, wallet, economyConfig, referralInput)
                        showReferralDialog = false
                        referralInput = ""
                    },
                    onDismiss = { showReferralDialog = false }
                )
            }

            if (showRewardedAdModal) {
                RewardedAdDialog(
                    rewardCoins = economyConfig.rewardedAdCoins,
                    onCompleteAd = {
                        showRewardedAdModal = false
                        onClaimRewardedAd(profile, wallet, economyConfig)
                    },
                    onDismiss = { showRewardedAdModal = false }
                )
            }
        }
    }
}

@Composable
private fun InsightMetricColumn(label: String, value: String) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

@Composable
fun TransactionRowCard(
    tx: CoinTransaction,
    showMetadata: Boolean = false
) {
    val isPositive = tx.amount >= 0
    val isDiamond = tx.parsedCurrency == CurrencyType.DIAMOND
    val unitSuffix = if (isDiamond) "D" else "C"
    val accent = when {
        !isPositive -> RoseError
        isDiamond -> CyanGlow
        else -> EmeraldSuccess
    }
    val statusColor = when (tx.parsedStatus) {
        TransactionStatus.COMPLETED, TransactionStatus.APPROVED -> EmeraldSuccess
        TransactionStatus.PENDING -> WarningOrange
        TransactionStatus.REJECTED -> RoseError
    }
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }
    val dateLabel = tx.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Just now"

    GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPositive) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = tx.title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${tx.parsedType.label} • $dateLabel",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    if (showMetadata) {
                        Text(
                            text = "ID: ${tx.id.take(14)} • Ref: ${tx.referenceId ?: "system"}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isPositive) "+${tx.amount} $unitSuffix" else "${tx.amount} $unitSuffix",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                )
                StatusBadge(text = tx.parsedStatus.label.uppercase(), color = statusColor)
            }
        }
    }
}

@Composable
private fun NotificationsDialog(
    notifications: List<InAppNotificationItem>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Notifications & Updates") },
        text = {
            if (notifications.isEmpty()) {
                Text("All caught up! Task approvals, referral payouts, and promo updates appear here.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    notifications.take(6).forEach { note ->
                        GlassCard(contentPadding = PaddingValues(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(note.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                StatusBadge(note.tag, ElectricViolet)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = note.body,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun CoinRulesDialog(config: EconomyConfig, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("FollowX Economy & Policy Rules") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("• Daily Check-In: Every 20h (${config.dailyCheckInBaseCoins}–${config.dailyCheckInMaxCoins} coins + daily diamonds; +${config.streakMilestoneDiamonds} diamonds on 7-day milestones).", style = MaterialTheme.typography.bodySmall)
                Text("• Verified Tasks: Complete content planning, bio optimization, and education challenges. Manual-review tasks credit upon admin approval.", style = MaterialTheme.typography.bodySmall)
                Text("• Daily Guardrails: Up to ${config.dailyCoinEarningLimit} coins & ${config.dailyDiamondEarningLimit} diamonds/day.", style = MaterialTheme.typography.bodySmall)
                Text("• Rewarded Ads: Up to ${config.rewardedAdDailyLimit}/day with 5-minute cooldown (+${config.rewardedAdCoins} coins each).", style = MaterialTheme.typography.bodySmall)
                Text("• Referrals: +${config.referralCoinReward} coins & +${config.referralDiamondReward} diamonds; duplicate & self-referrals blocked.", style = MaterialTheme.typography.bodySmall)
                Text("• Zero Automation: Coins & diamonds redeem strictly for legitimate creator toolkits.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Got it") }
        }
    )
}

@Composable
private fun ReferralDialog(
    profile: UserProfile,
    config: EconomyConfig,
    referralInput: String,
    onInputChange: (String) -> Unit,
    onCopyCode: () -> Unit,
    onApplyCode: () -> Unit,
    onDismiss: () -> Unit
) {
    var copied by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Referral Program") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Share your code to invite fellow creators. Anti-abuse rules block duplicate and self-referrals.",
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Your Code", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = profile.referralCode,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    color = CoinAmber
                                )
                            )
                        }
                        IconButton(onClick = {
                            onCopyCode()
                            copied = true
                        }) {
                            Icon(
                                imageVector = if (copied) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                                contentDescription = "Copy referral code",
                                tint = if (copied) EmeraldSuccess else ElectricViolet
                            )
                        }
                    }
                }
                if (profile.referredByCode.isNullOrBlank()) {
                    OutlinedTextField(
                        value = referralInput,
                        onValueChange = onInputChange,
                        label = { Text("Friend's Code (+${config.referralCoinReward}C, +${config.referralDiamondReward}D)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("referral_code_input")
                    )
                } else {
                    Text(
                        text = "Applied Referral: ${profile.referredByCode}",
                        style = MaterialTheme.typography.bodyMedium.copy(color = EmeraldSuccess)
                    )
                }
            }
        },
        confirmButton = {
            if (profile.referredByCode.isNullOrBlank()) {
                TextButton(
                    onClick = onApplyCode,
                    enabled = referralInput.trim().length >= 6
                ) { Text("Apply Code") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun RewardedAdDialog(
    rewardCoins: Long,
    onCompleteAd: () -> Unit,
    onDismiss: () -> Unit
) {
    var secondsLeft by remember { mutableIntStateOf(5) }
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft--
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sponsored Creator Spotlight") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Watch this supported rewarded placement to earn +$rewardCoins verified FollowX coins. Connect AdMob Mediation ID in production for live ad fills.",
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )
                LinearProgressIndicator(
                    progress = { (5 - secondsLeft) / 5f },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)),
                    color = ElectricViolet
                )
                Text(
                    text = if (secondsLeft > 0) "Reward unlocks in ${secondsLeft}s..." else "Reward unlocked! Tap Claim.",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = if (secondsLeft > 0) MaterialTheme.colorScheme.onSurfaceVariant else EmeraldSuccess
                    )
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onCompleteAd,
                enabled = secondsLeft == 0
            ) { Text("Claim +$rewardCoins Coins") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
