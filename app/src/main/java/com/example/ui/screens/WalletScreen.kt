package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CoinTransaction
import com.example.data.model.CurrencyType
import com.example.data.model.EconomyCalculator
import com.example.data.model.EconomyConfig
import com.example.data.model.Promotion
import com.example.data.model.ReferralRecord
import com.example.data.model.ReferralStatus
import com.example.data.model.SubmissionStatus
import com.example.data.model.TaskSubmission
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
import com.example.ui.theme.CoinGold
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SapphireBlue

@Composable
fun WalletScreen(
    profileState: UiState<UserProfile>,
    walletState: UiState<Wallet?>,
    economyConfig: EconomyConfig,
    transactionsState: UiState<List<CoinTransaction>>,
    submissionsState: UiState<List<TaskSubmission>>,
    referralsState: UiState<List<ReferralRecord>>,
    promotionsState: UiState<List<Promotion>>,
    isBusy: Boolean,
    onClaimPromoCode: (UserProfile, Wallet?, String) -> Unit,
    onRetry: () -> Unit,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    var promoInput by remember { mutableStateOf("") }
    var currencyFilter by remember { mutableStateOf<CurrencyType?>(null) }

    when (profileState) {
        is UiState.Loading -> LoadingStateBox("Loading FollowX Wallet...")
        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(profileState.message, onRetry = onRetry) }
        is UiState.Success -> {
            val profile = profileState.data
            val wallet = (walletState as? UiState.Success)?.data
            val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()
            val submissions = (submissionsState as? UiState.Success)?.data.orEmpty()
            val referrals = (referralsState as? UiState.Success)?.data.orEmpty()
            val promotions = (promotionsState as? UiState.Success)?.data.orEmpty()

            val coinBalance = wallet?.coinBalance ?: profile.coinBalance
            val diamondBalance = wallet?.diamondBalance ?: profile.diamondBalance
            val totalCoinsEarned = wallet?.totalCoinsEarned ?: profile.totalPointsEarned
            val totalDiamondsEarned = wallet?.totalDiamondsEarned ?: profile.totalDiamondsEarned
            val totalCoinsSpent = wallet?.totalCoinsSpent ?: 0L
            val totalDiamondsSpent = wallet?.totalDiamondsSpent ?: 0L

            val pendingCoins = submissions.filter { it.parsedStatus == SubmissionStatus.PENDING }.sumOf { it.rewardCoins } +
                referrals.filter { !it.fraudFlag && it.parsedStatus == ReferralStatus.PENDING }.sumOf { it.rewardCoins }
            val pendingDiamonds = submissions.filter { it.parsedStatus == SubmissionStatus.PENDING }.sumOf { it.rewardDiamonds } +
                referrals.filter { !it.fraudFlag && it.parsedStatus == ReferralStatus.PENDING }.sumOf { it.rewardDiamonds }

            val (dailyCoins, dailyDiamonds) = EconomyCalculator.effectiveDailyEarned(wallet)
            val filteredTxs = transactions.filter { tx ->
                when (currencyFilter) {
                    CurrencyType.COIN -> tx.parsedCurrency == CurrencyType.COIN
                    CurrencyType.DIAMOND -> tx.parsedCurrency == CurrencyType.DIAMOND
                    else -> true
                }
            }

            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("wallet_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = "Dual-Currency Wallet",
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "Isolated Coins & Diamonds • Permanent Transaction Ledger",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }

                    // Dual Wallet Summary
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GlassCard(
                                modifier = Modifier.weight(1f),
                                borderColor = CoinGold.copy(alpha = 0.55f)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = CoinAmber, modifier = Modifier.size(22.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Coins", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "$coinBalance",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = CoinAmber,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "Pending: $pendingCoins • Earned: $totalCoinsEarned • Spent: $totalCoinsSpent",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }

                            GlassCard(
                                modifier = Modifier.weight(1f),
                                borderColor = CyanGlow.copy(alpha = 0.55f)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Diamond, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(21.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Diamonds", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "$diamondBalance",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = CyanGlow,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "Pending: $pendingDiamonds • Earned: $totalDiamondsEarned • Spent: $totalDiamondsSpent",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }

                    // Daily Limits & Economy Policy
                    item {
                        GlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = ElectricViolet)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Daily Earning Limits & Guardrails",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Coins Today: $dailyCoins / ${economyConfig.dailyCoinEarningLimit}",
                                style = MaterialTheme.typography.bodySmall.copy(color = CoinAmber)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = {
                                    (dailyCoins.toFloat() / economyConfig.dailyCoinEarningLimit.coerceAtLeast(1L)).coerceIn(0f, 1f)
                                },
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)),
                                color = CoinGold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Diamonds Today: $dailyDiamonds / ${economyConfig.dailyDiamondEarningLimit}",
                                style = MaterialTheme.typography.bodySmall.copy(color = CyanGlow)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = {
                                    (dailyDiamonds.toFloat() / economyConfig.dailyDiamondEarningLimit.coerceAtLeast(1L)).coerceIn(0f, 1f)
                                },
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)),
                                color = CyanGlow
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Transaction bounds: ${economyConfig.minTransactionCoins} - ${economyConfig.maxTransactionCoins} coins per claim.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }

                    // Promotional Code Engine
                    item {
                        GlassCard(borderColor = SapphireBlue.copy(alpha = 0.45f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.LocalOffer, contentDescription = null, tint = SapphireBlue)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Promotional Bonus Codes",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            if (promotions.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(promotions, key = { it.id }) { promo ->
                                        AssistChip(
                                            onClick = { promoInput = promo.code },
                                            label = {
                                                Text("${promo.code} (+${promo.rewardCoins}C +${promo.rewardDiamonds}D)")
                                            }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            OutlinedTextField(
                                value = promoInput,
                                onValueChange = { promoInput = it.uppercase() },
                                label = { Text("Enter Promo Code (e.g. CREATOR50)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("promo_code_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            PrimaryGradientButton(
                                text = "Redeem Promo Code",
                                onClick = {
                                    onClaimPromoCode(profile, wallet, promoInput)
                                    promoInput = ""
                                },
                                enabled = promoInput.trim().length >= 4 && !isBusy && !profile.suspended,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "redeem_promo_button"
                            )
                        }
                    }

                    // Transaction Ledger Filters
                    item {
                        SectionHeader(
                            title = "Transaction Ledger",
                            subtitle = "${filteredTxs.size} verified records"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = currencyFilter == null,
                                    onClick = { currencyFilter = null },
                                    label = { Text("All") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = currencyFilter == CurrencyType.COIN,
                                    onClick = { currencyFilter = CurrencyType.COIN },
                                    label = { Text("Coins Only") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = currencyFilter == CurrencyType.DIAMOND,
                                    onClick = { currencyFilter = CurrencyType.DIAMOND },
                                    label = { Text("Diamonds Only") }
                                )
                            }
                        }
                    }

                    when (transactionsState) {
                        is UiState.Loading -> item { LoadingStateBox("Loading wallet ledger...") }
                        is UiState.Error -> item { ErrorStateCard(transactionsState.message, onRetry = onRetry) }
                        is UiState.Success -> {
                            if (filteredTxs.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        title = "No Matching Transactions",
                                        message = "Claim your Daily Check-In, submit a task, or apply a promo code to record wallet activity.",
                                        icon = Icons.Rounded.ReceiptLong
                                    )
                                }
                            } else {
                                items(filteredTxs, key = { it.id }) { tx ->
                                    TransactionRowCard(tx = tx, showMetadata = true)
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
