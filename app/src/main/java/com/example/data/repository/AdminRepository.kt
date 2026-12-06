package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertStatus
import com.example.data.model.AuditLog
import com.example.data.model.CoinTransaction
import com.example.data.model.CurrencyType
import com.example.data.model.EconomyCalculator
import com.example.data.model.EconomyConfig
import com.example.data.model.Promotion
import com.example.data.model.RedemptionStatus
import com.example.data.model.ReferralRecord
import com.example.data.model.ReferralStatus
import com.example.data.model.RewardCategory
import com.example.data.model.RewardItem
import com.example.data.model.RewardRedemption
import com.example.data.model.SubmissionStatus
import com.example.data.model.SuspiciousActivity
import com.example.data.model.TaskCategory
import com.example.data.model.TaskItem
import com.example.data.model.TaskSubmission
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.Locale
import java.util.UUID

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    private suspend fun logAdminAction(
        action: String,
        targetType: String,
        targetId: String,
        details: String
    ) {
        val adminUid = auth.currentUser?.uid ?: return
        val adminEmail = auth.currentUser?.email ?: "admin@followx.app"
        val logId = newId("log")
        runCatching {
            db.collection("auditLogs").document(logId).set(
                mapOf(
                    "adminId" to adminUid,
                    "adminEmail" to adminEmail,
                    "action" to action,
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "details" to details.take(400),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    fun observeAllUsers(): Flow<List<UserProfile>> =
        db.collection("users").snapshots().map { snap ->
            snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.totalPointsEarned }
        }

    fun observeAllTransactions(): Flow<List<CoinTransaction>> =
        db.collection("transactions").snapshots().map { snap ->
            snap.toObjects(CoinTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    fun observeAllRedemptions(): Flow<List<RewardRedemption>> =
        db.collection("redemptions").snapshots().map { snap ->
            snap.toObjects(RewardRedemption::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    fun observeAllTaskSubmissions(): Flow<List<TaskSubmission>> =
        db.collection("taskSubmissions").snapshots().map { snap ->
            snap.toObjects(TaskSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.updatedAt?.seconds ?: 0L }
        }

    fun observeAllReferrals(): Flow<List<ReferralRecord>> =
        db.collection("referrals").snapshots().map { snap ->
            snap.toObjects(ReferralRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    fun observeAllPromotions(): Flow<List<Promotion>> =
        db.collection("promotions").snapshots().map { snap ->
            snap.toObjects(Promotion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    fun observeSuspiciousActivities(): Flow<List<SuspiciousActivity>> =
        db.collection("suspicious_activities").snapshots().map { snap ->
            snap.toObjects(SuspiciousActivity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    fun observeAuditLogs(): Flow<List<AuditLog>> =
        db.collection("auditLogs").snapshots().map { snap ->
            snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    suspend fun saveEconomyConfig(config: EconomyConfig): Result<Unit> {
        return try {
            val adminEmail = auth.currentUser?.email ?: "admin"
            db.collection("economy_config").document("global").set(
                mapOf(
                    "dailyCheckInBaseCoins" to config.dailyCheckInBaseCoins.coerceIn(5L, 500L),
                    "dailyCheckInMaxCoins" to config.dailyCheckInMaxCoins.coerceIn(10L, 1000L),
                    "streakMilestoneDiamonds" to config.streakMilestoneDiamonds.coerceIn(1L, 50L),
                    "rewardedAdCoins" to config.rewardedAdCoins.coerceIn(5L, 100L),
                    "rewardedAdDailyLimit" to config.rewardedAdDailyLimit.coerceIn(1L, 20L),
                    "dailyCoinEarningLimit" to config.dailyCoinEarningLimit.coerceIn(50L, 50000L),
                    "dailyDiamondEarningLimit" to config.dailyDiamondEarningLimit.coerceIn(5L, 1000L),
                    "minTransactionCoins" to config.minTransactionCoins.coerceIn(1L, 500L),
                    "maxTransactionCoins" to config.maxTransactionCoins.coerceIn(50L, 100000L),
                    "referralCoinReward" to config.referralCoinReward.coerceIn(5L, 500L),
                    "referralDiamondReward" to config.referralDiamondReward.coerceIn(0L, 50L),
                    "updatedBy" to adminEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAdminAction(
                "UPDATE_ECONOMY_CONFIG",
                "ECONOMY_CONFIG",
                "global",
                "DailyCoinLimit=${config.dailyCoinEarningLimit}, RefCoins=${config.referralCoinReward}, RefDiamonds=${config.referralDiamondReward}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "economy_config/global")
            Result.failure(e)
        }
    }

    suspend fun upsertTask(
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
    ): Result<Unit> {
        val docId = existingId?.takeIf { it.isNotBlank() } ?: newId("task")
        val path = "tasks/$docId"
        return try {
            require(title.trim().length in 3..100) { "Title must be 3-100 chars" }
            require(description.trim().length in 5..500) { "Description must be 5-500 chars" }
            require(rewardCoins in 0L..1000L) { "Coins must be 0-1000" }
            require(rewardDiamonds in 0L..500L) { "Diamonds must be 0-500" }
            require(estimatedMinutes in 1L..180L) { "Estimated minutes must be 1-180" }
            require(verificationPrompt.trim().length in 3..200) { "Prompt must be 3-200 chars" }

            val docRef = db.collection("tasks").document(docId)
            val snap = docRef.get().await()
            val payload = mutableMapOf<String, Any>(
                "title" to title.trim(),
                "description" to description.trim(),
                "category" to category.name,
                "rewardCoins" to rewardCoins,
                "rewardDiamonds" to rewardDiamonds,
                "estimatedMinutes" to estimatedMinutes,
                "verificationPrompt" to verificationPrompt.trim(),
                "repeatableDaily" to repeatableDaily,
                "requiresManualReview" to requiresManualReview,
                "maxCompletionsPerUser" to maxCompletionsPerUser.coerceIn(1L, 1000L),
                "active" to active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (instructions.isNotBlank()) payload["instructions"] = instructions.trim().take(1000)
            if (expiryDays != null && expiryDays > 0L) {
                payload["expiresAt"] = Timestamp(Date(System.currentTimeMillis() + expiryDays * 24L * 3600L * 1000L))
            }

            if (snap.exists()) {
                docRef.update(payload).await()
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            }
            logAdminAction(
                if (snap.exists()) "UPDATE_TASK" else "CREATE_TASK",
                "TASK",
                docId,
                "${title.trim()} (+$rewardCoins coins, +$rewardDiamonds diamonds, manual=$requiresManualReview)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> = try {
        db.collection("tasks").document(taskId).delete().await()
        logAdminAction("DELETE_TASK", "TASK", taskId, "Deleted task")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "tasks/$taskId")
        Result.failure(e)
    }

    suspend fun reviewTaskSubmission(
        submission: TaskSubmission,
        approve: Boolean,
        rejectionReason: String
    ): Result<Unit> {
        return try {
            val adminUid = auth.currentUser?.uid ?: "admin"
            val subRef = db.collection("taskSubmissions").document(submission.id)
            if (!approve) {
                val reason = rejectionReason.trim().ifBlank { "Please provide clearer verification details." }.take(250)
                subRef.update(
                    mapOf(
                        "status" to SubmissionStatus.REJECTED.name,
                        "rejectionReason" to reason,
                        "reviewedBy" to adminUid,
                        "reviewedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                logAdminAction("REJECT_SUBMISSION", "TASK_SUBMISSION", submission.id, reason)
                return Result.success(Unit)
            }

            val userRef = db.collection("users").document(submission.userId)
            val walletRef = db.collection("wallets").document(submission.userId)
            val userSnap = userRef.get().await()
            val walletSnap = walletRef.get().await()
            val curCoins = userSnap.getLong("coinBalance") ?: 0L
            val curDiamonds = userSnap.getLong("diamondBalance") ?: 0L
            val curTotalCoins = userSnap.getLong("totalPointsEarned") ?: 0L
            val curTotalDiamonds = userSnap.getLong("totalDiamondsEarned") ?: 0L
            val txId = newId("tx_sub")
            val today = EconomyCalculator.todayKey()

            val batch = db.batch()
            batch.set(
                db.collection("transactions").document(txId),
                mapOf(
                    "userId" to submission.userId,
                    "currencyType" to CurrencyType.COIN.name,
                    "type" to TransactionType.TASK_REWARD.name,
                    "amount" to submission.rewardCoins,
                    "status" to TransactionStatus.APPROVED.name,
                    "title" to "Approved: ${submission.taskTitle.take(100)}",
                    "referenceId" to submission.taskId,
                    "completionKey" to submission.id,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            if (submission.rewardDiamonds > 0L) {
                batch.set(
                    db.collection("transactions").document(newId("tx_dsub")),
                    mapOf(
                        "userId" to submission.userId,
                        "currencyType" to CurrencyType.DIAMOND.name,
                        "type" to TransactionType.DIAMOND_BONUS.name,
                        "amount" to submission.rewardDiamonds,
                        "status" to TransactionStatus.APPROVED.name,
                        "title" to "Approved Diamonds: ${submission.taskTitle.take(80)}",
                        "referenceId" to submission.taskId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                subRef,
                mapOf(
                    "status" to SubmissionStatus.APPROVED.name,
                    "txId" to txId,
                    "reviewedBy" to adminUid,
                    "reviewedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "coinBalance" to (curCoins + submission.rewardCoins),
                    "diamondBalance" to (curDiamonds + submission.rewardDiamonds),
                    "totalPointsEarned" to (curTotalCoins + submission.rewardCoins),
                    "totalDiamondsEarned" to (curTotalDiamonds + submission.rewardDiamonds),
                    "lastTxId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (walletSnap.exists()) {
                val wCoins = walletSnap.getLong("coinBalance") ?: curCoins
                val wDiamonds = walletSnap.getLong("diamondBalance") ?: curDiamonds
                batch.update(
                    walletRef,
                    mapOf(
                        "coinBalance" to (wCoins + submission.rewardCoins),
                        "diamondBalance" to (wDiamonds + submission.rewardDiamonds),
                        "totalCoinsEarned" to ((walletSnap.getLong("totalCoinsEarned") ?: curTotalCoins) + submission.rewardCoins),
                        "totalDiamondsEarned" to ((walletSnap.getLong("totalDiamondsEarned") ?: curTotalDiamonds) + submission.rewardDiamonds),
                        "lastEarnedDayKey" to today,
                        "lastTxId" to txId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            logAdminAction(
                "APPROVE_SUBMISSION",
                "TASK_SUBMISSION",
                submission.id,
                "Approved for ${submission.userId} (+${submission.rewardCoins} coins, +${submission.rewardDiamonds} diamonds)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "taskSubmissions/${submission.id}")
            Result.failure(e)
        }
    }

    suspend fun upsertReward(
        existingId: String?,
        title: String,
        description: String,
        category: RewardCategory,
        currencyType: CurrencyType,
        costCoins: Long,
        costDiamonds: Long,
        stockCount: Long,
        active: Boolean
    ): Result<Unit> {
        val docId = existingId?.takeIf { it.isNotBlank() } ?: newId("reward")
        val path = "rewards/$docId"
        return try {
            require(title.trim().length in 3..100) { "Title must be 3-100 chars" }
            require(description.trim().length in 5..500) { "Description must be 5-500 chars" }
            require(costCoins in 0L..100000L && costDiamonds in 0L..100000L) { "Costs must be valid" }
            require(costCoins > 0L || costDiamonds > 0L) { "Reward must cost coins or diamonds" }

            val docRef = db.collection("rewards").document(docId)
            val snap = docRef.get().await()
            val payload = mutableMapOf<String, Any>(
                "title" to title.trim(),
                "description" to description.trim(),
                "category" to category.name,
                "currencyType" to currencyType.name,
                "costCoins" to costCoins,
                "costDiamonds" to costDiamonds,
                "stockCount" to stockCount.coerceIn(0L, 100000L),
                "active" to active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                docRef.update(payload).await()
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            }
            logAdminAction(
                if (snap.exists()) "UPDATE_REWARD" else "CREATE_REWARD",
                "REWARD",
                docId,
                "${title.trim()} (${costCoins}C / ${costDiamonds}D)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReward(rewardId: String): Result<Unit> = try {
        db.collection("rewards").document(rewardId).delete().await()
        logAdminAction("DELETE_REWARD", "REWARD", rewardId, "Deleted reward")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "rewards/$rewardId")
        Result.failure(e)
    }

    suspend fun upsertPromotion(
        existingId: String?,
        code: String,
        title: String,
        description: String,
        rewardCoins: Long,
        rewardDiamonds: Long,
        maxUses: Long,
        active: Boolean
    ): Result<Unit> {
        val cleanCode = code.trim().uppercase(Locale.US)
        val docId = existingId?.takeIf { it.isNotBlank() } ?: newId("promo")
        return try {
            require(cleanCode.length in 4..24) { "Promo code must be 4-24 characters" }
            require(title.trim().length in 2..100) { "Title must be 2-100 characters" }
            require(rewardCoins > 0L || rewardDiamonds > 0L) { "Must award coins or diamonds" }

            val docRef = db.collection("promotions").document(docId)
            val snap = docRef.get().await()
            val payload = mutableMapOf<String, Any>(
                "code" to cleanCode,
                "title" to title.trim(),
                "description" to description.trim().ifBlank { "Official FollowX Creator Promo" },
                "rewardCoins" to rewardCoins.coerceIn(0L, 5000L),
                "rewardDiamonds" to rewardDiamonds.coerceIn(0L, 500L),
                "maxUses" to maxUses.coerceIn(1L, 1000000L),
                "usedCount" to (snap.getLong("usedCount") ?: 0L),
                "active" to active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                docRef.update(payload).await()
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            }
            logAdminAction(
                if (snap.exists()) "UPDATE_PROMO" else "CREATE_PROMO",
                "PROMOTION",
                docId,
                "$cleanCode (+${rewardCoins}C, +${rewardDiamonds}D, max=$maxUses)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "promotions/$docId")
            Result.failure(e)
        }
    }

    suspend fun deletePromotion(promoId: String): Result<Unit> = try {
        db.collection("promotions").document(promoId).delete().await()
        logAdminAction("DELETE_PROMO", "PROMOTION", promoId, "Deleted promo code")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "promotions/$promoId")
        Result.failure(e)
    }

    suspend fun adjustUserWalletAdmin(
        user: UserProfile,
        coinDelta: Long,
        diamondDelta: Long,
        reason: String
    ): Result<Unit> {
        return try {
            require(coinDelta != 0L || diamondDelta != 0L) { "Provide non-zero coin or diamond delta." }
            val nextCoins = (user.coinBalance + coinDelta).coerceAtLeast(0L)
            val nextDiamonds = (user.diamondBalance + diamondDelta).coerceAtLeast(0L)
            val newTotalCoins = if (coinDelta > 0L) user.totalPointsEarned + coinDelta else user.totalPointsEarned
            val newTotalDiamonds = if (diamondDelta > 0L) user.totalDiamondsEarned + diamondDelta else user.totalDiamondsEarned
            val cleanReason = reason.trim().ifBlank { "Admin Wallet Adjustment" }.take(140)
            val primaryTxId = newId("tx_adm")

            val walletRef = db.collection("wallets").document(user.userId)
            val walletSnap = walletRef.get().await()

            val batch = db.batch()
            if (coinDelta != 0L) {
                batch.set(
                    db.collection("transactions").document(primaryTxId),
                    mapOf(
                        "userId" to user.userId,
                        "currencyType" to CurrencyType.COIN.name,
                        "type" to TransactionType.ADMIN_ADJUSTMENT.name,
                        "amount" to coinDelta,
                        "status" to TransactionStatus.COMPLETED.name,
                        "title" to cleanReason,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (diamondDelta != 0L) {
                batch.set(
                    db.collection("transactions").document(if (coinDelta == 0L) primaryTxId else newId("tx_dadm")),
                    mapOf(
                        "userId" to user.userId,
                        "currencyType" to CurrencyType.DIAMOND.name,
                        "type" to TransactionType.ADMIN_ADJUSTMENT.name,
                        "amount" to diamondDelta,
                        "status" to TransactionStatus.COMPLETED.name,
                        "title" to cleanReason,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                db.collection("users").document(user.userId),
                mapOf(
                    "coinBalance" to nextCoins,
                    "diamondBalance" to nextDiamonds,
                    "totalPointsEarned" to newTotalCoins,
                    "totalDiamondsEarned" to newTotalDiamonds,
                    "lastTxId" to primaryTxId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (walletSnap.exists()) {
                batch.update(
                    walletRef,
                    mapOf(
                        "coinBalance" to nextCoins,
                        "diamondBalance" to nextDiamonds,
                        "totalCoinsEarned" to newTotalCoins,
                        "totalDiamondsEarned" to newTotalDiamonds,
                        "lastTxId" to primaryTxId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            logAdminAction(
                "ADJUST_WALLET",
                "USER",
                user.userId,
                "coinsDelta=$coinDelta, diamondsDelta=$diamondDelta ($cleanReason)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${user.userId}")
            Result.failure(e)
        }
    }

    suspend fun toggleUserSuspension(userId: String, suspended: Boolean): Result<Unit> = try {
        db.collection("users").document(userId).update(
            mapOf("suspended" to suspended, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        logAdminAction(
            if (suspended) "SUSPEND_USER" else "UNSUSPEND_USER",
            "USER",
            userId,
            "suspended=$suspended"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    suspend fun toggleUserFlag(userId: String, flagged: Boolean): Result<Unit> = try {
        db.collection("users").document(userId).update(
            mapOf("flaggedSuspicious" to flagged, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    suspend fun flagReferralFraud(referral: ReferralRecord, flag: Boolean): Result<Unit> = try {
        db.collection("referrals").document(referral.id).update(
            mapOf(
                "fraudFlag" to flag,
                "status" to if (flag) ReferralStatus.FLAGGED.name else ReferralStatus.PENDING.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAdminAction(
            if (flag) "FLAG_REFERRAL" else "CLEAR_REFERRAL_FLAG",
            "REFERRAL",
            referral.id,
            "referrer=${referral.referrerCode}, referred=${referral.referredEmail}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "referrals/${referral.id}")
        Result.failure(e)
    }

    suspend fun updateRedemptionStatus(redemptionId: String, status: RedemptionStatus, note: String): Result<Unit> = try {
        val updates = mutableMapOf<String, Any>(
            "status" to status.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (note.isNotBlank()) updates["adminNote"] = note.trim().take(300)
        db.collection("redemptions").document(redemptionId).update(updates).await()
        logAdminAction("UPDATE_REDEMPTION", "REDEMPTION", redemptionId, "status=${status.name}: $note")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "redemptions/$redemptionId")
        Result.failure(e)
    }

    suspend fun createSuspiciousAlert(
        userId: String,
        userEmail: String,
        reason: String,
        severity: AlertSeverity,
        details: String
    ): Result<Unit> {
        val alertId = newId("alert")
        return try {
            db.collection("suspicious_activities").document(alertId).set(
                mapOf(
                    "userId" to userId,
                    "userEmail" to userEmail,
                    "reason" to reason.take(160),
                    "severity" to severity.name,
                    "status" to AlertStatus.OPEN.name,
                    "details" to details.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "suspicious_activities/$alertId")
            Result.failure(e)
        }
    }

    suspend fun updateAlertStatus(alertId: String, status: AlertStatus): Result<Unit> = try {
        db.collection("suspicious_activities").document(alertId).update(
            mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        logAdminAction("UPDATE_FRAUD_ALERT", "ALERT", alertId, "status=${status.name}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "suspicious_activities/$alertId")
        Result.failure(e)
    }

    suspend fun seedStarterCatalog(): Result<Unit> {
        return try {
            val batch = db.batch()
            val tasks = listOf(
                Triple("task_daily_hook", "Craft 3 Reel Hook Ideas", TaskCategory.DAILY_CHALLENGE) to
                    Triple(25L to 1L, 5L to false, "Write 3 attention-grabbing opening hooks for your next post."),
                Triple("task_bio_audit", "Optimize Creator Bio & CTA", TaskCategory.PROFILE_OPTIMIZATION) to
                    Triple(40L to 2L, 8L to false, "Paste your updated bio value proposition and single CTA."),
                Triple("task_content_cal", "Plan 7-Day Content Pillars", TaskCategory.CONTENT_PLANNING) to
                    Triple(55L to 3L, 12L to true, "List your 3 core content pillars and posting days (Admin Reviewed)."),
                Triple("task_meta_policy", "Complete Organic Growth Lesson", TaskCategory.EDUCATION) to
                    Triple(30L to 1L, 4L to false, "Summarize 2 key takeaways on sustainable audience retention."),
                Triple("task_carousel_plan", "Outline Value Carousel Post", TaskCategory.CONTENT_PLANNING) to
                    Triple(35L to 2L, 10L to false, "Describe slides 1-5 for an educational carousel.")
            )
            tasks.forEachIndexed { idx, (meta, specs) ->
                val (id, title, cat) = meta
                val (rewards, flags, prompt) = specs
                val (coins, diamonds) = rewards
                val (mins, manualReview) = flags
                batch.set(
                    db.collection("tasks").document(id),
                    mapOf(
                        "title" to title,
                        "description" to "Legitimate creator workflow challenge designed to boost organic consistency and audience value.",
                        "instructions" to "1. Draft your plan carefully.\n2. Submit clear notes for verification.\n3. Earn verified coins & diamonds.",
                        "category" to cat.name,
                        "rewardCoins" to coins,
                        "rewardDiamonds" to diamonds,
                        "estimatedMinutes" to mins,
                        "verificationPrompt" to prompt,
                        "repeatableDaily" to (idx == 0),
                        "requiresManualReview" to manualReview,
                        "maxCompletionsPerUser" to if (idx == 0) 30L else 1L,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val rewards = listOf(
                Triple("reward_audit_kit", "Creator Profile Audit Checklist", RewardCategory.PROFILE_AUDIT) to Triple(CurrencyType.COIN, 50L, 0L),
                Triple("reward_templates_pack", "30-Day Reels & Carousel Template Pack", RewardCategory.CONTENT_TEMPLATES) to Triple(CurrencyType.COIN, 90L, 0L),
                Triple("reward_analytics_pro", "Insights Benchmark Guide Pro", RewardCategory.ANALYTICS_PRO) to Triple(CurrencyType.BOTH, 120L, 3L),
                Triple("reward_verified_badge", "FollowX Diamond Creator Badge", RewardCategory.CREATOR_BADGE) to Triple(CurrencyType.DIAMOND, 0L, 8L)
            )
            rewards.forEach { (meta, pricing) ->
                val (id, title, cat) = meta
                val (currency, costCoins, costDiamonds) = pricing
                batch.set(
                    db.collection("rewards").document(id),
                    mapOf(
                        "title" to title,
                        "description" to "Permitted in-app creator toolkit perk delivered digitally in your FollowX rewards center.",
                        "category" to cat.name,
                        "currencyType" to currency.name,
                        "costCoins" to costCoins,
                        "costDiamonds" to costDiamonds,
                        "stockCount" to 100L,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.set(
                db.collection("promotions").document("promo_welcome"),
                mapOf(
                    "code" to "CREATOR50",
                    "title" to "Creator Welcome Boost",
                    "description" to "Official launch bonus granting Coins + Diamonds.",
                    "rewardCoins" to 50L,
                    "rewardDiamonds" to 5L,
                    "maxUses" to 500L,
                    "usedCount" to 0L,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.set(
                db.collection("economy_config").document("global"),
                mapOf(
                    "dailyCheckInBaseCoins" to 15L,
                    "dailyCheckInMaxCoins" to 100L,
                    "streakMilestoneDiamonds" to 3L,
                    "rewardedAdCoins" to 15L,
                    "rewardedAdDailyLimit" to 10L,
                    "dailyCoinEarningLimit" to 1000L,
                    "dailyDiamondEarningLimit" to 50L,
                    "minTransactionCoins" to 5L,
                    "maxTransactionCoins" to 10000L,
                    "referralCoinReward" to 25L,
                    "referralDiamondReward" to 3L,
                    "updatedBy" to (auth.currentUser?.email ?: "admin"),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            logAdminAction("SEED_STARTER_CATALOG", "SYSTEM", "global", "Published tasks, diamond rewards, promo CREATOR50, and economy config")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "tasks")
            Result.failure(e)
        }
    }
}
