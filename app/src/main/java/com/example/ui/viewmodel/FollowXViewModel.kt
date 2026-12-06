package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CoinTransaction
import com.example.data.model.EconomyCalculator
import com.example.data.model.EconomyConfig
import com.example.data.model.InstagramInsightsSnapshot
import com.example.data.model.Promotion
import com.example.data.model.ReferralRecord
import com.example.data.model.RewardItem
import com.example.data.model.RewardRedemption
import com.example.data.model.SubmissionStatus
import com.example.data.model.TaskCompletion
import com.example.data.model.TaskItem
import com.example.data.model.TaskSubmission
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.Wallet
import com.example.data.preferences.UserPreferencesStore
import com.example.data.remote.MetaIntegrationClient
import com.example.data.repository.FollowXRepository
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class InAppNotificationItem(
    val id: String,
    val title: String,
    val body: String,
    val tag: String
)

class FollowXViewModel(
    private val repository: FollowXRepository,
    private val prefs: UserPreferencesStore,
    private val currentUserId: String,
    private val firebaseUser: FirebaseUser?
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _liveInsights = MutableStateFlow<InstagramInsightsSnapshot?>(null)

    private val _startedTaskIds = MutableStateFlow<Set<String>>(emptySet())
    val startedTaskIds: StateFlow<Set<String>> = _startedTaskIds.asStateFlow()

    val demoPreviewEnabled: StateFlow<Boolean> = prefs.demoInstagramPreview
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val darkModeEnabled: StateFlow<Boolean> = prefs.darkModeEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val userProfileState: StateFlow<UiState<UserProfile>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile>> { profile ->
            if (profile != null) UiState.Success(profile) else UiState.Loading
        }
        .catchFirestoreErrors("profile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val walletState: StateFlow<UiState<Wallet?>> = repository.observeWallet(currentUserId)
        .map<Wallet?, UiState<Wallet?>> { UiState.Success(it) }
        .catchFirestoreErrors("wallet")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val economyConfigState: StateFlow<EconomyConfig> = repository.observeEconomyConfig()
        .catch { emit(EconomyConfig()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), EconomyConfig())

    val tasksState: StateFlow<UiState<List<TaskItem>>> = repository.observeTasks()
        .map<List<TaskItem>, UiState<List<TaskItem>>> { list ->
            UiState.Success(list.filter { it.active })
        }
        .catchFirestoreErrors("tasks")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val completionsState: StateFlow<UiState<List<TaskCompletion>>> = repository.observeTaskCompletions(currentUserId)
        .map<List<TaskCompletion>, UiState<List<TaskCompletion>>> { UiState.Success(it) }
        .catchFirestoreErrors("completions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val submissionsState: StateFlow<UiState<List<TaskSubmission>>> = repository.observeUserTaskSubmissions(currentUserId)
        .map<List<TaskSubmission>, UiState<List<TaskSubmission>>> { UiState.Success(it) }
        .catchFirestoreErrors("submissions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val rewardsState: StateFlow<UiState<List<RewardItem>>> = repository.observeRewards()
        .map<List<RewardItem>, UiState<List<RewardItem>>> { list ->
            UiState.Success(list.filter { it.active })
        }
        .catchFirestoreErrors("rewards")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val promotionsState: StateFlow<UiState<List<Promotion>>> = repository.observeActivePromotions()
        .map<List<Promotion>, UiState<List<Promotion>>> { UiState.Success(it) }
        .catchFirestoreErrors("promotions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val referralsState: StateFlow<UiState<List<ReferralRecord>>> = repository.observeReferralsByReferrer(currentUserId)
        .map<List<ReferralRecord>, UiState<List<ReferralRecord>>> { UiState.Success(it) }
        .catchFirestoreErrors("referrals")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val transactionsState: StateFlow<UiState<List<CoinTransaction>>> = repository.observeUserTransactions(currentUserId)
        .map<List<CoinTransaction>, UiState<List<CoinTransaction>>> { UiState.Success(it) }
        .catchFirestoreErrors("transactions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val redemptionsState: StateFlow<UiState<List<RewardRedemption>>> = repository.observeUserRedemptions(currentUserId)
        .map<List<RewardRedemption>, UiState<List<RewardRedemption>>> { UiState.Success(it) }
        .catchFirestoreErrors("redemptions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val notificationsList: StateFlow<List<InAppNotificationItem>> = combine(
        submissionsState,
        redemptionsState,
        referralsState,
        promotionsState
    ) { subState, redState, refState, promoState ->
        buildList {
            val subs = (subState as? UiState.Success)?.data.orEmpty()
            subs.take(4).forEach { sub ->
                when (sub.parsedStatus) {
                    SubmissionStatus.PENDING -> add(
                        InAppNotificationItem(
                            "sub_${sub.id}",
                            "Task Under Review",
                            "\"${sub.taskTitle}\" is queued for verification.",
                            "REVIEW"
                        )
                    )
                    SubmissionStatus.REJECTED -> add(
                        InAppNotificationItem(
                            "sub_${sub.id}",
                            "Task Needs Resubmission",
                            sub.rejectionReason ?: "Check instructions and resubmit \"${sub.taskTitle}\".",
                            "ACTION"
                        )
                    )
                    SubmissionStatus.APPROVED -> add(
                        InAppNotificationItem(
                            "sub_${sub.id}",
                            "Task Reward Credited",
                            "+${sub.rewardCoins} coins from \"${sub.taskTitle}\".",
                            "REWARD"
                        )
                    )
                }
            }
            val refs = (refState as? UiState.Success)?.data.orEmpty()
            refs.filter { !it.fraudFlag && it.status == "PENDING" }.forEach { ref ->
                add(
                    InAppNotificationItem(
                        "ref_${ref.id}",
                        "Referral Payout Ready",
                        "${ref.referredEmail.substringBefore("@")} joined! Claim +${ref.rewardCoins}C & +${ref.rewardDiamonds}D.",
                        "CLAIM"
                    )
                )
            }
            val reds = (redState as? UiState.Success)?.data.orEmpty()
            reds.take(3).forEach { order ->
                add(
                    InAppNotificationItem(
                        "red_${order.id}",
                        "Reward ${order.parsedStatus.label}",
                        "${order.rewardTitle}${order.adminNote?.let { " — $it" } ?: ""}",
                        order.parsedStatus.name
                    )
                )
            }
            val promos = (promoState as? UiState.Success)?.data.orEmpty()
            promos.take(2).forEach { promo ->
                add(
                    InAppNotificationItem(
                        "prm_${promo.id}",
                        "Active Promo: ${promo.code}",
                        "${promo.title} (+${promo.rewardCoins}C, +${promo.rewardDiamonds}D)",
                        "PROMO"
                    )
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val instagramInsights: StateFlow<InstagramInsightsSnapshot?> = combine(
        userProfileState,
        demoPreviewEnabled,
        _liveInsights
    ) { profileState, demoEnabled, live ->
        if (live != null) return@combine live
        val handle = (profileState as? UiState.Success)?.data?.instagramHandle
        if (demoEnabled) MetaIntegrationClient.sampleDemoSnapshot(handle) else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    init {
        retrySyncProfile()
    }

    fun retrySyncProfile() {
        viewModelScope.launch {
            firebaseUser?.let { user ->
                repository.ensureUserProfile(user)
                    .onFailure { err ->
                        _actionMessage.value = err.localizedMessage ?: "Profile initialization failed"
                    }
                _isAdmin.value = repository.checkIsAdmin(user)
            }
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun markTaskStarted(taskId: String) {
        _startedTaskIds.value = _startedTaskIds.value + taskId
        _actionMessage.value = "Task started! Complete the instructions and submit verification when ready."
    }

    fun isTaskCompleted(
        task: TaskItem,
        completions: List<TaskCompletion>,
        submissions: List<TaskSubmission>
    ): Boolean {
        val today = EconomyCalculator.todayKey()
        val subCount = submissions.count { sub ->
            sub.taskId == task.id &&
                sub.parsedStatus != SubmissionStatus.REJECTED &&
                (!task.repeatableDaily || sub.dateKey == today)
        }
        val legacyDone = if (task.repeatableDaily) {
            completions.any { it.taskId == task.id && it.dateKey == today }
        } else {
            completions.any { it.taskId == task.id }
        }
        return subCount >= task.maxCompletionsPerUser || (legacyDone && task.maxCompletionsPerUser <= 1L && subCount == 0)
    }

    fun claimDailyCheckIn(profile: UserProfile, wallet: Wallet?, config: EconomyConfig) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.claimDailyCheckIn(profile, wallet, config)
                .onSuccess { (coins, diamonds) ->
                    _actionMessage.value = "+$coins Coins & +$diamonds Diamond(s) claimed!"
                }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "Check-in unavailable" }
            _isBusy.value = false
        }
    }

    fun submitTaskVerification(
        profile: UserProfile,
        wallet: Wallet?,
        config: EconomyConfig,
        task: TaskItem,
        proofNote: String,
        submissions: List<TaskSubmission>
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitTaskVerification(profile, wallet, config, task, proofNote, submissions)
                .onSuccess { msg ->
                    _startedTaskIds.value = _startedTaskIds.value - task.id
                    _actionMessage.value = msg
                }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "Task verification failed" }
            _isBusy.value = false
        }
    }

    fun claimRewardedAd(profile: UserProfile, wallet: Wallet?, config: EconomyConfig) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.claimRewardedAd(profile, wallet, config)
                .onSuccess { earned -> _actionMessage.value = "Rewarded bonus unlocked: +$earned coins!" }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "Ad reward unavailable" }
            _isBusy.value = false
        }
    }

    fun redeemReward(profile: UserProfile, wallet: Wallet?, reward: RewardItem) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.redeemReward(profile, wallet, reward)
                .onSuccess { _actionMessage.value = "Redeemed ${reward.title}! Status: Pending." }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "Redemption failed" }
            _isBusy.value = false
        }
    }

    fun applyReferralCode(profile: UserProfile, wallet: Wallet?, config: EconomyConfig, code: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.applyReferralCode(profile, wallet, config, code)
                .onSuccess { (coins, diamonds) ->
                    _actionMessage.value = "Referral applied! +$coins coins & +$diamonds diamonds added."
                }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "Could not apply referral code" }
            _isBusy.value = false
        }
    }

    fun claimReferrerPayout(profile: UserProfile, wallet: Wallet?, referral: ReferralRecord) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.claimReferrerPayout(profile, wallet, referral)
                .onSuccess { (coins, diamonds) ->
                    _actionMessage.value = "Claimed +$coins coins & +$diamonds diamonds from invite!"
                }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "Referral payout unavailable" }
            _isBusy.value = false
        }
    }

    fun claimPromoCode(profile: UserProfile, wallet: Wallet?, code: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.claimPromoCode(profile, wallet, code)
                .onSuccess { (coins, diamonds) ->
                    _actionMessage.value = "Promo unlocked! +$coins coins & +$diamonds diamonds added."
                }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "Promo code could not be claimed" }
            _isBusy.value = false
        }
    }

    fun updateProfile(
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
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProfileSettings(
                userId = profile.userId,
                displayName = displayName,
                username = username,
                bio = bio,
                avatarPreset = avatarPreset,
                avatarUrl = avatarUrl,
                instagramHandle = instagramHandle,
                instagramConnected = instagramConnected,
                notificationsEnabled = notificationsEnabled,
                dailyReminderEnabled = dailyReminderEnabled,
                rewardAlertsEnabled = rewardAlertsEnabled
            )
                .onSuccess { _actionMessage.value = "Profile & settings saved." }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "Failed to save settings" }
            _isBusy.value = false
        }
    }

    fun setDemoInstagramPreview(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setDemoInstagramPreview(enabled)
        }
    }

    fun setDarkModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setDarkModeEnabled(enabled)
        }
    }

    fun connectWithMetaAccessToken(accessToken: String) {
        if (accessToken.isBlank()) {
            _actionMessage.value = "Paste an authorized Meta Graph API access token or connect via Meta OAuth."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            MetaIntegrationClient.fetchLiveCreatorInsights(accessToken.trim())
                .onSuccess { snapshot ->
                    _liveInsights.value = snapshot
                    _actionMessage.value = "Connected official Meta Graph API (${snapshot.handle})."
                }
                .onFailure { err ->
                    _actionMessage.value = "Meta API error: ${err.localizedMessage ?: "Check token & permissions"}"
                }
            _isBusy.value = false
        }
    }

    private fun <T> Flow<UiState<T>>.catchFirestoreErrors(label: String): Flow<UiState<T>> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing $label", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
        }

    private companion object {
        const val TAG = "FollowXVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
