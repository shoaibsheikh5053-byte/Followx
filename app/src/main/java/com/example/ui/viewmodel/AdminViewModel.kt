package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertStatus
import com.example.data.model.AuditLog
import com.example.data.model.CoinTransaction
import com.example.data.model.CurrencyType
import com.example.data.model.EconomyConfig
import com.example.data.model.Promotion
import com.example.data.model.RedemptionStatus
import com.example.data.model.ReferralRecord
import com.example.data.model.RewardCategory
import com.example.data.model.RewardItem
import com.example.data.model.RewardRedemption
import com.example.data.model.SuspiciousActivity
import com.example.data.model.TaskCategory
import com.example.data.model.TaskItem
import com.example.data.model.TaskSubmission
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.AdminRepository
import com.example.data.repository.FollowXRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val adminRepository: AdminRepository,
    private val followXRepository: FollowXRepository
) : ViewModel() {

    private val _adminMessage = MutableStateFlow<String?>(null)
    val adminMessage: StateFlow<String?> = _adminMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val usersState: StateFlow<UiState<List<UserProfile>>> = adminRepository.observeAllUsers()
        .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
        .catchErrors("users")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allTasksState: StateFlow<UiState<List<TaskItem>>> = followXRepository.observeTasks()
        .map<List<TaskItem>, UiState<List<TaskItem>>> { UiState.Success(it) }
        .catchErrors("tasks")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allSubmissionsState: StateFlow<UiState<List<TaskSubmission>>> = adminRepository.observeAllTaskSubmissions()
        .map<List<TaskSubmission>, UiState<List<TaskSubmission>>> { UiState.Success(it) }
        .catchErrors("submissions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allRewardsState: StateFlow<UiState<List<RewardItem>>> = followXRepository.observeRewards()
        .map<List<RewardItem>, UiState<List<RewardItem>>> { UiState.Success(it) }
        .catchErrors("rewards")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allPromotionsState: StateFlow<UiState<List<Promotion>>> = adminRepository.observeAllPromotions()
        .map<List<Promotion>, UiState<List<Promotion>>> { UiState.Success(it) }
        .catchErrors("promotions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allReferralsState: StateFlow<UiState<List<ReferralRecord>>> = adminRepository.observeAllReferrals()
        .map<List<ReferralRecord>, UiState<List<ReferralRecord>>> { UiState.Success(it) }
        .catchErrors("referrals")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allTransactionsState: StateFlow<UiState<List<CoinTransaction>>> = adminRepository.observeAllTransactions()
        .map<List<CoinTransaction>, UiState<List<CoinTransaction>>> { UiState.Success(it) }
        .catchErrors("transactions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allRedemptionsState: StateFlow<UiState<List<RewardRedemption>>> = adminRepository.observeAllRedemptions()
        .map<List<RewardRedemption>, UiState<List<RewardRedemption>>> { UiState.Success(it) }
        .catchErrors("redemptions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val alertsState: StateFlow<UiState<List<SuspiciousActivity>>> = adminRepository.observeSuspiciousActivities()
        .map<List<SuspiciousActivity>, UiState<List<SuspiciousActivity>>> { UiState.Success(it) }
        .catchErrors("alerts")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> = adminRepository.observeAuditLogs()
        .map<List<AuditLog>, UiState<List<AuditLog>>> { UiState.Success(it) }
        .catchErrors("auditLogs")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val economyConfigState: StateFlow<EconomyConfig> = followXRepository.observeEconomyConfig()
        .catch { emit(EconomyConfig()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), EconomyConfig())

    fun clearMessage() {
        _adminMessage.value = null
    }

    fun seedStarterCatalog() = launchAction("Starter tasks, rewards, promo & economy config published!") {
        adminRepository.seedStarterCatalog()
    }

    fun saveEconomyConfig(config: EconomyConfig) = launchAction("Economy & reward limits updated.") {
        adminRepository.saveEconomyConfig(config)
    }

    fun saveTask(
        existingId: String?,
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
    ) = launchAction("Task saved.") {
        adminRepository.upsertTask(
            existingId = existingId,
            title = title,
            description = description,
            instructions = instructions,
            category = category,
            rewardCoins = rewardCoins,
            rewardDiamonds = rewardDiamonds,
            estimatedMinutes = estimatedMinutes,
            verificationPrompt = verificationPrompt,
            repeatableDaily = repeatableDaily,
            requiresManualReview = requiresManualReview,
            maxCompletionsPerUser = maxCompletionsPerUser,
            expiryDays = expiryDays,
            active = active
        )
    }

    fun deleteTask(taskId: String) = launchAction("Task deleted.") {
        adminRepository.deleteTask(taskId)
    }

    fun reviewSubmission(submission: TaskSubmission, approve: Boolean, reason: String) =
        launchAction(if (approve) "Submission approved & wallet credited!" else "Submission rejected for resubmission.") {
            adminRepository.reviewTaskSubmission(submission, approve, reason)
        }

    fun saveReward(
        existingId: String?,
        title: String,
        description: String,
        category: RewardCategory,
        currencyType: CurrencyType,
        costCoins: Long,
        costDiamonds: Long,
        stockCount: Long,
        active: Boolean
    ) = launchAction("Reward saved.") {
        adminRepository.upsertReward(
            existingId = existingId,
            title = title,
            description = description,
            category = category,
            currencyType = currencyType,
            costCoins = costCoins,
            costDiamonds = costDiamonds,
            stockCount = stockCount,
            active = active
        )
    }

    fun deleteReward(rewardId: String) = launchAction("Reward deleted.") {
        adminRepository.deleteReward(rewardId)
    }

    fun savePromotion(
        existingId: String?,
        code: String,
        title: String,
        description: String,
        rewardCoins: Long,
        rewardDiamonds: Long,
        maxUses: Long,
        active: Boolean
    ) = launchAction("Promo code ${code.uppercase()} saved.") {
        adminRepository.upsertPromotion(
            existingId = existingId,
            code = code,
            title = title,
            description = description,
            rewardCoins = rewardCoins,
            rewardDiamonds = rewardDiamonds,
            maxUses = maxUses,
            active = active
        )
    }

    fun deletePromotion(promoId: String) = launchAction("Promo deleted.") {
        adminRepository.deletePromotion(promoId)
    }

    fun adjustUserWallet(user: UserProfile, coinDelta: Long, diamondDelta: Long, reason: String) =
        launchAction("Updated wallet for @${user.username}.") {
            adminRepository.adjustUserWalletAdmin(user, coinDelta, diamondDelta, reason)
        }

    fun toggleSuspension(user: UserProfile) =
        launchAction(if (user.suspended) "User unsuspended." else "User suspended.") {
            adminRepository.toggleUserSuspension(user.userId, !user.suspended)
        }

    fun toggleSuspiciousFlag(user: UserProfile) =
        launchAction(if (user.flaggedSuspicious) "Flag cleared." else "User flagged for review.") {
            adminRepository.toggleUserFlag(user.userId, !user.flaggedSuspicious)
        }

    fun flagReferralFraud(referral: ReferralRecord) =
        launchAction(if (referral.fraudFlag) "Referral flag cleared." else "Referral flagged for fraud review.") {
            adminRepository.flagReferralFraud(referral, !referral.fraudFlag)
        }

    fun updateRedemptionStatus(redemptionId: String, status: RedemptionStatus, note: String) =
        launchAction("Redemption marked ${status.label}.") {
            adminRepository.updateRedemptionStatus(redemptionId, status, note)
        }

    fun runSuspiciousActivityScan(
        users: List<UserProfile>,
        transactions: List<CoinTransaction>,
        referrals: List<ReferralRecord>
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            var flagged = 0
            val txByUser = transactions.groupBy { it.userId }
            val refCountByUser = referrals.groupBy { it.referrerId }

            users.forEach { user ->
                val userTxs = txByUser[user.userId].orEmpty()
                val userRefs = refCountByUser[user.userId].orEmpty()
                val highVelocity = userTxs.size >= 15 && user.coinBalance > 500
                val referralSpike = userRefs.size >= 10 && user.streakDays == 0L
                val balanceDiscrepancy = user.coinBalance > user.totalPointsEarned + 100L
                if ((highVelocity || referralSpike || balanceDiscrepancy || user.adRewardsToday >= 10) && !user.flaggedSuspicious) {
                    adminRepository.toggleUserFlag(user.userId, true)
                    val reason = when {
                        balanceDiscrepancy -> "Coin balance exceeds lifetime earned"
                        referralSpike -> "Suspicious referral velocity spike"
                        highVelocity -> "High transaction velocity"
                        else -> "Maximum daily ad reward cap hit"
                    }
                    adminRepository.createSuspiciousAlert(
                        userId = user.userId,
                        userEmail = user.email,
                        reason = reason,
                        severity = if (balanceDiscrepancy || referralSpike) AlertSeverity.HIGH else AlertSeverity.MEDIUM,
                        details = "Txs=${userTxs.size}, Referrals=${userRefs.size}, AdsToday=${user.adRewardsToday}"
                    )
                    flagged++
                }
            }
            _adminMessage.value = if (flagged > 0) {
                "Anti-fraud scan flagged $flagged account(s) for review."
            } else {
                "Anti-fraud scan complete: no new anomalies detected."
            }
            _isBusy.value = false
        }
    }

    fun updateAlertStatus(alertId: String, status: AlertStatus) =
        launchAction("Alert marked ${status.label}.") {
            adminRepository.updateAlertStatus(alertId, status)
        }

    private fun launchAction(successMsg: String, block: suspend () -> Result<Unit>) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            block()
                .onSuccess { _adminMessage.value = successMsg }
                .onFailure { err -> _adminMessage.value = err.localizedMessage ?: "Admin action failed" }
            _isBusy.value = false
        }
    }

    private fun <T> Flow<UiState<T>>.catchErrors(label: String): Flow<UiState<T>> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w("AdminVM", "Error observing $label", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
        }
}
