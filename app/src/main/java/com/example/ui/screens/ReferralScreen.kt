package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.EconomyCalculator
import com.example.data.model.EconomyConfig
import com.example.data.model.ReferralRecord
import com.example.data.model.ReferralStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LoadingStateBox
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

@Composable
fun ReferralScreen(
    profileState: UiState<UserProfile>,
    walletState: UiState<Wallet?>,
    economyConfig: EconomyConfig,
    referralsState: UiState<List<ReferralRecord>>,
    isBusy: Boolean,
    onApplyReferralCode: (UserProfile, Wallet?, EconomyConfig, String) -> Unit,
    onClaimReferrerPayout: (UserProfile, Wallet?, ReferralRecord) -> Unit,
    onRetry: () -> Unit,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    var friendCode by remember { mutableStateOf("") }
    var copiedLabel by remember { mutableStateOf<String?>(null) }

    when (profileState) {
        is UiState.Loading -> LoadingStateBox("Loading Referral Hub...")
        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(profileState.message, onRetry = onRetry) }
        is UiState.Success -> {
            val profile = profileState.data
            val wallet = (walletState as? UiState.Success)?.data
            val referrals = (referralsState as? UiState.Success)?.data.orEmpty()
            val referralLink = EconomyCalculator.buildReferralLink(profile.referralCode)

            val pendingCount = referrals.count { it.parsedStatus == ReferralStatus.PENDING && !it.fraudFlag }
            val completedCount = referrals.count { it.parsedStatus == ReferralStatus.COMPLETED }
            val flaggedCount = referrals.count { it.fraudFlag || it.parsedStatus == ReferralStatus.FLAGGED }

            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("referral_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = "Creator Referral Program",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "+${economyConfig.referralCoinReward} Coins & +${economyConfig.referralDiamondReward} Diamonds per verified invite",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }

                    // Stats Grid
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ReferralStatCard("Invited", referrals.size.toString(), ElectricViolet, Modifier.weight(1f))
                            ReferralStatCard("Pending", pendingCount.toString(), WarningOrange, Modifier.weight(1f))
                            ReferralStatCard("Completed", completedCount.toString(), EmeraldSuccess, Modifier.weight(1f))
                            ReferralStatCard("Flagged", flaggedCount.toString(), RoseError, Modifier.weight(1f))
                        }
                    }

                    // Code & Share Link Card
                    item {
                        GlassCard(borderColor = ElectricViolet.copy(alpha = 0.45f)) {
                            Text(
                                text = "Your Unique Invite Code & Link",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = profile.referralCode,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    color = CoinAmber,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = referralLink,
                                style = MaterialTheme.typography.bodySmall.copy(color = CyanGlow)
                            )
                            if (copiedLabel != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Copied $copiedLabel to clipboard",
                                    style = MaterialTheme.typography.labelSmall.copy(color = EmeraldSuccess)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cb.setPrimaryClip(ClipData.newPlainText("FollowX Code", profile.referralCode))
                                        copiedLabel = "code"
                                    },
                                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy Code")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cb.setPrimaryClip(ClipData.newPlainText("FollowX Invite Link", referralLink))
                                        copiedLabel = "link"
                                    },
                                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy Link")
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            PrimaryGradientButton(
                                text = "Share Referral Link",
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join FollowX with my invite code ${profile.referralCode} to earn +${economyConfig.referralCoinReward} Coins & +${economyConfig.referralDiamondReward} Diamonds! $referralLink"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share FollowX Invite"))
                                },
                                icon = Icons.Rounded.Share,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "share_referral_button"
                            )
                        }
                    }

                    // Claim Friend's Code
                    item {
                        GlassCard {
                            Text(
                                text = "Enter a Friend's Referral Code",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            if (!profile.referredByCode.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldSuccess)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Applied referral code: ${profile.referredByCode}",
                                        style = MaterialTheme.typography.bodyMedium.copy(color = EmeraldSuccess)
                                    )
                                }
                            } else {
                                Text(
                                    text = "Anti-fraud rules enforce one code per account and block self-referrals.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = friendCode,
                                    onValueChange = { friendCode = it.uppercase() },
                                    label = { Text("Friend's Code") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("friend_referral_input")
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                PrimaryGradientButton(
                                    text = "Apply Code (+${economyConfig.referralCoinReward}C, +${economyConfig.referralDiamondReward}D)",
                                    onClick = {
                                        onApplyReferralCode(profile, wallet, economyConfig, friendCode)
                                        friendCode = ""
                                    },
                                    enabled = friendCode.trim().length >= 6 && !isBusy && !profile.suspended,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "apply_friend_referral_button"
                                )
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Invited Creators",
                            subtitle = "${referrals.size} referral records"
                        )
                    }

                    when (referralsState) {
                        is UiState.Loading -> item { LoadingStateBox("Loading referral history...") }
                        is UiState.Error -> item { ErrorStateCard(referralsState.message, onRetry = onRetry) }
                        is UiState.Success -> {
                            if (referrals.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        title = "No Referrals Yet",
                                        message = "Share your invite link with fellow creators. Once they join, claim your Coin & Diamond payout here!",
                                        icon = Icons.Rounded.GroupAdd
                                    )
                                }
                            } else {
                                items(referrals, key = { it.id }) { ref ->
                                    val statusColor = when {
                                        ref.fraudFlag || ref.parsedStatus == ReferralStatus.FLAGGED -> RoseError
                                        ref.parsedStatus == ReferralStatus.COMPLETED -> EmeraldSuccess
                                        else -> WarningOrange
                                    }
                                    GlassCard {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = ref.referredEmail.ifBlank { ref.referredUserId.take(12) },
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                                )
                                                Text(
                                                    text = "+${ref.rewardCoins} Coins • +${ref.rewardDiamonds} Diamonds",
                                                    style = MaterialTheme.typography.bodySmall.copy(color = CyanGlow)
                                                )
                                            }
                                            StatusBadge(
                                                text = if (ref.fraudFlag) "FLAGGED" else ref.parsedStatus.label.uppercase(),
                                                color = statusColor
                                            )
                                        }
                                        if (!ref.fraudFlag && ref.parsedStatus == ReferralStatus.PENDING) {
                                            Spacer(modifier = Modifier.height(10.dp))
                                            PrimaryGradientButton(
                                                text = "Claim +${ref.rewardCoins}C & +${ref.rewardDiamonds}D Payout",
                                                onClick = { onClaimReferrerPayout(profile, wallet, ref) },
                                                enabled = !isBusy && !profile.suspended,
                                                modifier = Modifier.fillMaxWidth(),
                                                testTag = "claim_ref_${ref.id}"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ReferralStatCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier, borderColor = accent.copy(alpha = 0.4f)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = JetBrainsMonoFamily,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        )
    }
}
