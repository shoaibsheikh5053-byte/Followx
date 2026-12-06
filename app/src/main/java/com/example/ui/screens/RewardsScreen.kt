package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EconomyCalculator
import com.example.data.model.RedemptionStatus
import com.example.data.model.RewardItem
import com.example.data.model.RewardRedemption
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.ui.components.CoinBalancePill
import com.example.ui.components.DiamondBalancePill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CoinAmber
import com.example.ui.theme.CoinGold
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.SapphireBlue
import com.example.ui.theme.WarningOrange
import java.text.SimpleDateFormat
import java.util.Locale

private fun formatRewardCost(costCoins: Long, costDiamonds: Long): String = when {
    costCoins > 0 && costDiamonds > 0 -> "$costCoins C + $costDiamonds D"
    costDiamonds > 0 -> "$costDiamonds Diamonds"
    else -> "$costCoins Coins"
}

@Composable
fun RewardsScreen(
    profileState: UiState<UserProfile>,
    walletState: UiState<Wallet?>,
    rewardsState: UiState<List<RewardItem>>,
    redemptionsState: UiState<List<RewardRedemption>>,
    isBusy: Boolean,
    onRedeemReward: (UserProfile, Wallet?, RewardItem) -> Unit,
    onRetry: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var confirmReward by remember { mutableStateOf<RewardItem?>(null) }
    val profile = (profileState as? UiState.Success)?.data
    val wallet = (walletState as? UiState.Success)?.data
    val coinBal = wallet?.coinBalance ?: (profile?.coinBalance ?: 0L)
    val diamondBal = wallet?.diamondBalance ?: (profile?.diamondBalance ?: 0L)
    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.US) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(185.dp)
                        .clip(MaterialTheme.shapes.large)
                        .border(1.dp, RoyalPurple.copy(alpha = 0.45f), MaterialTheme.shapes.large)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_rewards_banner),
                        contentDescription = "FollowX Rewards Showcase",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        ObsidianBg.copy(alpha = 0.35f),
                                        ObsidianBg.copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.fillMaxSize().padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusBadge(text = "IN-APP PERKS", color = CyanGlow)
                            if (profile != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    DiamondBalancePill(diamonds = diamondBal)
                                    CoinBalancePill(coins = coinBal)
                                }
                            }
                        }
                        Column {
                            Text(
                                text = "Creator Rewards Store",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "Redeem verified Coins & Diamonds for creator toolkits, audits, and analytics perks.",
                                style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.8f))
                            )
                        }
                    }
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("rewards_tab_catalogue")
                    ) {
                        Text("Catalogue")
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("rewards_tab_history")
                    ) {
                        Text("Redemptions")
                    }
                }
            }

            if (selectedTab == 0) {
                when (rewardsState) {
                    is UiState.Loading -> item { LoadingStateBox("Loading rewards catalogue...") }
                    is UiState.Error -> item { ErrorStateCard(rewardsState.message, onRetry = onRetry) }
                    is UiState.Success -> {
                        if (rewardsState.data.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = "Rewards Catalogue Empty",
                                    message = "Admins can configure and publish rewards from the Admin Dashboard.",
                                    icon = Icons.Rounded.CardGiftcard
                                )
                            }
                        } else {
                            items(rewardsState.data, key = { it.id }) { reward ->
                                val canAfford = EconomyCalculator.canAffordReward(coinBal, diamondBal, reward)
                                val inStock = reward.stockCount > 0L
                                val costLabel = formatRewardCost(reward.costCoins, reward.costDiamonds)

                                GlassCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusBadge(text = reward.parsedCategory.label, color = SapphireBlue)
                                        Text(
                                            text = costLabel,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                color = if (reward.costDiamonds > 0 && reward.costCoins == 0L) CyanGlow else CoinAmber,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = reward.title,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = reward.description,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Remaining availability: ${reward.stockCount}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = CyanGlow)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    PrimaryGradientButton(
                                        text = when {
                                            !inStock -> "Out of Stock"
                                            !canAfford -> "Insufficient Coins/Diamonds"
                                            else -> "Redeem ($costLabel)"
                                        },
                                        onClick = { confirmReward = reward },
                                        enabled = canAfford && inStock && !isBusy && profile != null && !profile.suspended,
                                        icon = Icons.Rounded.Redeem,
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "redeem_${reward.id}"
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                when (redemptionsState) {
                    is UiState.Loading -> item { LoadingStateBox("Loading redemption history...") }
                    is UiState.Error -> item { ErrorStateCard(redemptionsState.message, onRetry = onRetry) }
                    is UiState.Success -> {
                        if (redemptionsState.data.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = "No Redemptions Yet",
                                    message = "Redeem any reward from the Catalogue to track its fulfillment status here.",
                                    icon = Icons.Rounded.History
                                )
                            }
                        } else {
                            items(redemptionsState.data, key = { it.id }) { item ->
                                val statusColor = when (item.parsedStatus) {
                                    RedemptionStatus.PENDING -> WarningOrange
                                    RedemptionStatus.APPROVED -> SapphireBlue
                                    RedemptionStatus.FULFILLED -> EmeraldSuccess
                                    RedemptionStatus.REJECTED -> RoseError
                                }
                                GlassCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.rewardTitle,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusBadge(text = item.parsedStatus.label.uppercase(), color = statusColor)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "${formatRewardCost(item.costCoins, item.costDiamonds)} • ${item.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Pending"}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = CoinGold)
                                    )
                                    if (!item.adminNote.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Note: ${item.adminNote}",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    val pendingReward = confirmReward
    if (pendingReward != null && profile != null) {
        val costText = formatRewardCost(pendingReward.costCoins, pendingReward.costDiamonds)
        AlertDialog(
            onDismissRequest = { confirmReward = null },
            shape = RoundedCornerShape(22.dp),
            title = { Text("Confirm Redemption") },
            text = {
                Text(
                    text = "Redeem \"${pendingReward.title}\" for $costText? Your order will be tracked under Redemptions.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRedeemReward(profile, wallet, pendingReward)
                        confirmReward = null
                        selectedTab = 1
                    },
                    modifier = Modifier.testTag("confirm_redeem_button")
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReward = null }) { Text("Cancel") }
            }
        )
    }
}
