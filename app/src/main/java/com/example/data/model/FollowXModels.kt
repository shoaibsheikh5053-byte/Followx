package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class UserRole {
    USER, ADMIN;

    companion object {
        fun fromRaw(raw: String?): UserRole = entries.firstOrNull { it.name == raw } ?: USER
    }
}

enum class CurrencyType(val label: String) {
    COIN("Coins"),
    DIAMOND("Diamonds"),
    BOTH("Coins + Diamonds");

    companion object {
        fun fromRaw(raw: String?): CurrencyType = entries.firstOrNull { it.name == raw } ?: COIN
    }
}

enum class TaskCategory(val label: String) {
    DAILY_CHALLENGE("Daily Challenge"),
    CONTENT_PLANNING("Content Planning"),
    PROFILE_OPTIMIZATION("Profile Optimization"),
    EDUCATION("Creator Education");

    companion object {
        fun fromRaw(raw: String?): TaskCategory = entries.firstOrNull { it.name == raw } ?: DAILY_CHALLENGE
    }
}

enum class SubmissionStatus(val label: String) {
    PENDING("Pending Review"),
    APPROVED("Approved"),
    REJECTED("Needs Resubmission");

    companion object {
        fun fromRaw(raw: String?): SubmissionStatus = entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class RewardCategory(val label: String) {
    PROFILE_AUDIT("Profile Audit"),
    ANALYTICS_PRO("Analytics Pro"),
    CONTENT_TEMPLATES("Content Templates"),
    CREATOR_BADGE("Creator Badge");

    companion object {
        fun fromRaw(raw: String?): RewardCategory = entries.firstOrNull { it.name == raw } ?: CONTENT_TEMPLATES
    }
}

enum class TransactionType(val label: String) {
    DAILY_CHECKIN("Daily Check-In"),
    TASK_REWARD("Task Verified"),
    AD_REWARD("Rewarded Ad"),
    REFERRAL_BONUS("Referral Bonus"),
    PROMO_BONUS("Promo Bonus"),
    DIAMOND_BONUS("Diamond Bonus"),
    REWARD_REDEMPTION("Reward Redeemed"),
    ADMIN_ADJUSTMENT("Admin Adjustment");

    companion object {
        fun fromRaw(raw: String?): TransactionType = entries.firstOrNull { it.name == raw } ?: TASK_REWARD
    }
}

enum class TransactionStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String?): TransactionStatus = entries.firstOrNull { it.name == raw } ?: COMPLETED
    }
}

enum class ReferralStatus(val label: String) {
    PENDING("Pending Payout"),
    COMPLETED("Completed"),
    FLAGGED("Under Review");

    companion object {
        fun fromRaw(raw: String?): ReferralStatus = entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class RedemptionStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    FULFILLED("Fulfilled"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): RedemptionStatus = entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class AlertSeverity(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High");

    companion object {
        fun fromRaw(raw: String?): AlertSeverity = entries.firstOrNull { it.name == raw } ?: LOW
    }
}

enum class AlertStatus(val label: String) {
    OPEN("Open"),
    REVIEWED("Reviewed"),
    DISMISSED("Dismissed");

    companion object {
        fun fromRaw(raw: String?): AlertStatus = entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val email: String = "",
    val emailVerified: Boolean = false,
    val bio: String? = null,
    val avatarUrl: String? = null,
    val avatarPreset: String = "violet_nebula",
    val role: String = UserRole.USER.name,
    val coinBalance: Long = 0L,
    val diamondBalance: Long = 0L,
    val totalPointsEarned: Long = 0L,
    val totalDiamondsEarned: Long = 0L,
    val streakDays: Long = 0L,
    val referralCode: String = "",
    val referredByCode: String? = null,
    val referralCount: Long = 0L,
    val instagramHandle: String? = null,
    val instagramConnected: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val dailyReminderEnabled: Boolean = true,
    val rewardAlertsEnabled: Boolean = true,
    val suspended: Boolean = false,
    val flaggedSuspicious: Boolean = false,
    val adRewardsToday: Long = 0L,
    val lastCheckInAt: Timestamp? = null,
    val lastAdRewardAt: Timestamp? = null,
    val lastTxId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Wallet(
    @DocumentId val id: String = "",
    val userId: String = "",
    val coinBalance: Long = 0L,
    val diamondBalance: Long = 0L,
    val totalCoinsEarned: Long = 0L,
    val totalDiamondsEarned: Long = 0L,
    val totalCoinsSpent: Long = 0L,
    val totalDiamondsSpent: Long = 0L,
    val dailyCoinsEarned: Long = 0L,
    val dailyDiamondsEarned: Long = 0L,
    val lastEarnedDayKey: String = "",
    val lastCheckInAt: Timestamp? = null,
    val lastAdRewardAt: Timestamp? = null,
    val adRewardsToday: Long = 0L,
    val lastTxId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EconomyConfig(
    @DocumentId val id: String = "global",
    val dailyCheckInBaseCoins: Long = 15L,
    val dailyCheckInMaxCoins: Long = 100L,
    val streakMilestoneDiamonds: Long = 3L,
    val rewardedAdCoins: Long = 15L,
    val rewardedAdDailyLimit: Long = 10L,
    val dailyCoinEarningLimit: Long = 1000L,
    val dailyDiamondEarningLimit: Long = 50L,
    val minTransactionCoins: Long = 5L,
    val maxTransactionCoins: Long = 10000L,
    val referralCoinReward: Long = 25L,
    val referralDiamondReward: Long = 3L,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val instructions: String? = null,
    val category: String = TaskCategory.DAILY_CHALLENGE.name,
    val rewardCoins: Long = 20L,
    val rewardDiamonds: Long = 0L,
    val estimatedMinutes: Long = 5L,
    val verificationPrompt: String = "",
    val repeatableDaily: Boolean = false,
    val requiresManualReview: Boolean = false,
    val maxCompletionsPerUser: Long = 1L,
    val expiresAt: Timestamp? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: TaskCategory get() = TaskCategory.fromRaw(category)
    val isExpired: Boolean
        get() = expiresAt != null && expiresAt.toDate().time < System.currentTimeMillis()
}

@Keep
@IgnoreExtraProperties
data class TaskCompletion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val taskId: String = "",
    val txId: String = "",
    val dateKey: String = "",
    val proofNote: String = "",
    val rewardCoins: Long = 0L,
    @ServerTimestamp val completedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TaskSubmission(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val username: String = "",
    val taskId: String = "",
    val taskTitle: String = "",
    val dateKey: String = "",
    val proofNote: String = "",
    val rewardCoins: Long = 0L,
    val rewardDiamonds: Long = 0L,
    val status: String = SubmissionStatus.PENDING.name,
    val attemptCount: Long = 1L,
    val rejectionReason: String? = null,
    val txId: String? = null,
    val reviewedBy: String? = null,
    @ServerTimestamp val reviewedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: SubmissionStatus get() = SubmissionStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ReferralRecord(
    @DocumentId val id: String = "",
    val referrerId: String = "",
    val referrerCode: String = "",
    val referredUserId: String = "",
    val referredEmail: String = "",
    val rewardCoins: Long = 25L,
    val rewardDiamonds: Long = 3L,
    val status: String = ReferralStatus.PENDING.name,
    val fraudFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: ReferralStatus get() = ReferralStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class Promotion(
    @DocumentId val id: String = "",
    val code: String = "",
    val title: String = "",
    val description: String = "",
    val rewardCoins: Long = 0L,
    val rewardDiamonds: Long = 0L,
    val maxUses: Long = 100L,
    val usedCount: Long = 0L,
    val expiresAt: Timestamp? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isExpired: Boolean
        get() = expiresAt != null && expiresAt.toDate().time < System.currentTimeMillis()
}

@Keep
@IgnoreExtraProperties
data class RewardItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = RewardCategory.CONTENT_TEMPLATES.name,
    val currencyType: String = CurrencyType.COIN.name,
    val costCoins: Long = 100L,
    val costDiamonds: Long = 0L,
    val stockCount: Long = 50L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: RewardCategory get() = RewardCategory.fromRaw(category)
    val parsedCurrency: CurrencyType get() = CurrencyType.fromRaw(currencyType)
}

@Keep
@IgnoreExtraProperties
data class CoinTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val currencyType: String = CurrencyType.COIN.name,
    val type: String = TransactionType.TASK_REWARD.name,
    val amount: Long = 0L,
    val status: String = TransactionStatus.COMPLETED.name,
    val title: String = "",
    val referenceId: String? = null,
    val completionKey: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedType: TransactionType get() = TransactionType.fromRaw(type)
    val parsedCurrency: CurrencyType get() = CurrencyType.fromRaw(currencyType)
    val parsedStatus: TransactionStatus get() = TransactionStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class RewardRedemption(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rewardId: String = "",
    val rewardTitle: String = "",
    val txId: String = "",
    val costCoins: Long = 0L,
    val costDiamonds: Long = 0L,
    val status: String = RedemptionStatus.PENDING.name,
    val adminNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: RedemptionStatus get() = RedemptionStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class SuspiciousActivity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val reason: String = "",
    val severity: String = AlertSeverity.MEDIUM.name,
    val status: String = AlertStatus.OPEN.name,
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedSeverity: AlertSeverity get() = AlertSeverity.fromRaw(severity)
    val parsedStatus: AlertStatus get() = AlertStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val adminId: String = "",
    val adminEmail: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class InstagramInsightsSnapshot(
    val handle: String,
    val accountType: String,
    val followersLabel: String,
    val reach7d: String,
    val engagementRate: String,
    val mediaCount: Int,
    val isDemoData: Boolean,
    val recentCaptions: List<String>
)
