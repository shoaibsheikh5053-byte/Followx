package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CoinTransaction
import com.example.data.model.CurrencyType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.remote.MetaIntegrationClient
import com.example.ui.components.CoinBalancePill
import com.example.ui.components.DiamondBalancePill
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.FollowXAvatar
import com.example.ui.components.GlassCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CoinGold
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.SapphireBlue
import com.example.ui.theme.WarningOrange

@Composable
fun ProfileScreen(
    profileState: UiState<UserProfile>,
    walletState: UiState<Wallet?>,
    transactionsState: UiState<List<CoinTransaction>>,
    isAdmin: Boolean,
    demoPreviewEnabled: Boolean,
    darkModeEnabled: Boolean,
    isBusy: Boolean,
    onSaveProfile: (
        profile: UserProfile,
        displayName: String,
        username: String,
        bio: String,
        avatarPreset: String,
        avatarUrl: String?,
        instagramHandle: String?,
        instagramConnected: Boolean,
        notificationsEnabled: Boolean,
        dailyReminderEnabled: Boolean,
        rewardAlertsEnabled: Boolean
    ) -> Unit,
    onToggleDemoPreview: (Boolean) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onConnectMetaToken: (String) -> Unit,
    onNavigateToWallet: () -> Unit,
    onNavigateToReferrals: () -> Unit,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current

    when (profileState) {
        is UiState.Loading -> LoadingStateBox("Loading profile...")
        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(profileState.message, onRetry = onRetry) }
        is UiState.Success -> {
            val profile = profileState.data
            val wallet = (walletState as? UiState.Success)?.data
            val coinBal = wallet?.coinBalance ?: profile.coinBalance
            val diamondBal = wallet?.diamondBalance ?: profile.diamondBalance
            val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()

            var displayName by remember(profile.userId) { mutableStateOf(profile.displayName) }
            var username by remember(profile.userId) { mutableStateOf(profile.username) }
            var bio by remember(profile.userId) { mutableStateOf(profile.bio ?: "") }
            var avatarPreset by remember(profile.userId) { mutableStateOf(profile.avatarPreset) }
            var avatarUrl by remember(profile.userId) { mutableStateOf(profile.avatarUrl) }
            var instagramHandle by remember(profile.userId) { mutableStateOf(profile.instagramHandle ?: "") }
            var notificationsEnabled by remember(profile.userId) { mutableStateOf(profile.notificationsEnabled) }
            var dailyReminderEnabled by remember(profile.userId) { mutableStateOf(profile.dailyReminderEnabled) }
            var rewardAlertsEnabled by remember(profile.userId) { mutableStateOf(profile.rewardAlertsEnabled) }
            var metaTokenInput by remember { mutableStateOf("") }

            LaunchedEffect(profile.updatedAt) {
                displayName = profile.displayName
                username = profile.username
                bio = profile.bio ?: ""
                avatarPreset = profile.avatarPreset
                avatarUrl = profile.avatarUrl
            }

            val photoPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia()
            ) { uri ->
                if (uri != null) {
                    avatarUrl = uri.toString()
                }
            }

            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Profile Header Card
                    item {
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    FollowXAvatar(
                                        displayName = displayName,
                                        avatarUrl = avatarUrl,
                                        avatarPreset = avatarPreset,
                                        size = 64.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        Text(
                                            text = "@$username",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (profile.emailVerified) {
                                                StatusBadge(text = "VERIFIED", color = EmeraldSuccess)
                                            }
                                            if (isAdmin) {
                                                StatusBadge(text = "ADMIN", color = ElectricViolet)
                                            }
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    CoinBalancePill(coins = coinBal, onClick = onNavigateToWallet)
                                    DiamondBalancePill(diamonds = diamondBal, onClick = onNavigateToWallet)
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("pick_photo_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Photo")
                                }
                                listOf(
                                    "violet_nebula" to listOf(ElectricViolet, RoyalPurple),
                                    "sapphire_pulse" to listOf(SapphireBlue, CyanGlow),
                                    "cyber_gold" to listOf(CoinGold, ElectricViolet),
                                    "emerald_flare" to listOf(EmeraldSuccess, SapphireBlue)
                                ).forEach { (key, colors) ->
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(colors))
                                            .border(
                                                width = if (avatarPreset == key) 2.5.dp else 1.dp,
                                                color = if (avatarPreset == key) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                avatarPreset = key
                                                avatarUrl = null
                                            }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onNavigateToWallet,
                                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Wallet")
                                }
                                OutlinedButton(
                                    onClick = onNavigateToReferrals,
                                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Referrals")
                                }
                            }
                        }
                    }

                    // 2. Account Settings Form
                    item {
                        GlassCard {
                            SectionHeader(
                                title = "Account Settings",
                                subtitle = "Signed in as ${profile.email}"
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                label = { Text("Display Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("profile_display_name_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text("Username") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("profile_username_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = bio,
                                onValueChange = { bio = it },
                                label = { Text("Creator Bio") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth().testTag("profile_bio_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = instagramHandle,
                                onValueChange = { instagramHandle = it },
                                label = { Text("Instagram Handle (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("profile_ig_handle_input")
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            PrimaryGradientButton(
                                text = "Save Profile & Preferences",
                                onClick = {
                                    onSaveProfile(
                                        profile, displayName, username, bio,
                                        avatarPreset, avatarUrl, instagramHandle.takeIf { it.isNotBlank() },
                                        profile.instagramConnected, notificationsEnabled,
                                        dailyReminderEnabled, rewardAlertsEnabled
                                    )
                                },
                                enabled = !isBusy && !profile.suspended,
                                icon = Icons.Rounded.Save,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "save_profile_button"
                            )
                        }
                    }

                    // 3. Appearance & Official Meta API Integration
                    item {
                        GlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = ElectricViolet)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Appearance & Theme", style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingSwitchRow(
                                label = "Dark Obsidian Theme",
                                subtitle = "Switch between premium Dark Obsidian and Pearl Light theme",
                                checked = darkModeEnabled,
                                onCheckedChange = onToggleDarkMode,
                                testTag = "dark_theme_switch"
                            )
                        }
                    }

                    item {
                        GlassCard(borderColor = SapphireBlue.copy(alpha = 0.45f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Link, contentDescription = null, tint = CyanGlow)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Official Meta Integration", style = MaterialTheme.typography.titleMedium)
                                }
                                StatusBadge(
                                    text = if (MetaIntegrationClient.isMetaAppConfigured()) "OAUTH READY" else "CONFIG NEEDED",
                                    color = if (MetaIntegrationClient.isMetaAppConfigured()) EmeraldSuccess else WarningOrange
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.meta_compliance_notice),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            if (MetaIntegrationClient.isMetaAppConfigured()) {
                                OutlinedButton(
                                    onClick = {
                                        val uri = MetaIntegrationClient.buildOfficialOAuthUri(profile.userId.take(12))
                                        if (uri != null) {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Authorize Instagram via Meta OAuth")
                                }
                            } else {
                                Text(
                                    text = "Set META_APP_ID in AI Studio Secrets for one-tap OAuth, or paste an authorized Meta Graph API access token below:",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = metaTokenInput,
                                    onValueChange = { metaTokenInput = it },
                                    label = { Text("Authorized Meta Graph Access Token") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { onConnectMetaToken(metaTokenInput) },
                                    enabled = metaTokenInput.isNotBlank() && !isBusy,
                                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                                ) {
                                    Text("Sync Official Meta Insights")
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingSwitchRow(
                                label = "Show Demo Insights Preview",
                                subtitle = "Clearly labelled sample creator metrics when Meta OAuth is unconnected",
                                checked = demoPreviewEnabled,
                                onCheckedChange = onToggleDemoPreview
                            )
                        }
                    }

                    // 4. Notification Preferences
                    item {
                        GlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Notifications, contentDescription = null, tint = ElectricViolet)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Notification Settings", style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            SettingSwitchRow(
                                label = "Push Notifications",
                                subtitle = "Master toggle for FollowX alerts",
                                checked = notificationsEnabled,
                                onCheckedChange = { notificationsEnabled = it }
                            )
                            SettingSwitchRow(
                                label = "Daily Streak Reminders",
                                subtitle = "Remind before 24h check-in window expires",
                                checked = dailyReminderEnabled,
                                onCheckedChange = { dailyReminderEnabled = it }
                            )
                            SettingSwitchRow(
                                label = "Reward Fulfillment Alerts",
                                subtitle = "Updates when admins fulfill redemptions",
                                checked = rewardAlertsEnabled,
                                onCheckedChange = { rewardAlertsEnabled = it }
                            )
                        }
                    }

                    // 5. Activity History Summary
                    item {
                        SectionHeader(
                            title = "Recent Activity History",
                            subtitle = "${transactions.size} verified ledger entries",
                            trailingText = "Full Wallet",
                            onTrailingClick = onNavigateToWallet
                        )
                    }
                    if (transactions.isNotEmpty()) {
                        item {
                            GlassCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    transactions.take(4).forEach { tx ->
                                        val suffix = if (tx.parsedCurrency == CurrencyType.DIAMOND) "D" else "C"
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = tx.title,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = MaterialTheme.colorScheme.onSurface
                                                ),
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = if (tx.amount >= 0) "+${tx.amount} $suffix" else "${tx.amount} $suffix",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = if (tx.amount >= 0) EmeraldSuccess else RoseError,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 6. Sign Out
                    item {
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("sign_out_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseError)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign Out")
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface))
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}
