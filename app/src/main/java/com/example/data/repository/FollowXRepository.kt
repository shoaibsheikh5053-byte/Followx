package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CoinTransaction
import com.example.data.model.CurrencyType
import com.example.data.model.EconomyCalculator
import com.example.data.model.EconomyConfig
import com.example.data.model.Promotion
import com.example.data.model.ReferralRecord
import com.example.data.model.ReferralStatus
import com.example.data.model.RewardItem
import com.example.data.model.RewardRedemption
import com.example.data.model.SubmissionStatus
import com.example.data.model.TaskCompletion
import com.example.data.model.TaskItem
import com.example.data.model.TaskSubmission
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.Wallet
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

class FollowXRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun newDocId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    private fun generateReferralCode(uid: String): String {
        val clean = uid.filter { it.isLetterOrDigit() }.uppercase(Locale.US).take(6).padEnd(6, 'X')
        return "FX$clean"
    }

    suspend fun checkIsAdmin(user: FirebaseUser): Boolean {
        if (user.isEmailVerified && user.email == BOOTSTRAP_ADMIN_EMAIL) return true
        return try {
            val adminUsersExists = db.collection("adminUsers").document(user.uid).get().await().exists()
            if (adminUsersExists) return true
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "adminUsers/${user.uid}")
            false
        }
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<UserProfile> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Authenticated UID mismatch." }
            val userRef = db.collection("users").document(uid)
            val walletRef = db.collection("wallets").document(uid)

            val existing = userRef.get().await()
            val walletSnap = walletRef.get().await()

            val referralCode = if (existing.exists()) {
                existing.getString("referralCode")?.takeIf { it.isNotBlank() } ?: generateReferralCode(uid)
            } else {
                generateReferralCode(uid)
            }

            // Ensure referral_codes index document exists for O(1) lookup by other creators
            val refIndexRef = db.collection("referral_codes").document(referralCode)
            if (!refIndexRef.get().await().exists()) {
                val handle = existing.getString("username") ?: (user.displayName ?: "creator")
                refIndexRef.set(
                    mapOf(
                        "code" to referralCode,
                        "ownerUserId" to uid,
                        "ownerUsername" to handle.take(30),
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (existing.exists()) {
                val parsed = existing.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return Result.failure(IllegalStateException("Unable to decode user profile."))

                // Backfill dedicated wallet if upgrading from v1 profile
                if (!walletSnap.exists()) {
                    walletRef.set(
                        mapOf(
                            "userId" to uid,
                            "coinBalance" to parsed.coinBalance,
                            "diamondBalance" to parsed.diamondBalance,
                            "totalCoinsEarned" to parsed.totalPointsEarned,
                            "totalDiamondsEarned" to parsed.totalDiamondsEarned,
                            "totalCoinsSpent" to 0L,
                            "totalDiamondsSpent" to 0L,
                            "dailyCoinsEarned" to 0L,
                            "dailyDiamondsEarned" to 0L,
                            "lastEarnedDayKey" to EconomyCalculator.todayKey(),
                            "adRewardsToday" to parsed.adRewardsToday,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                return Result.success(parsed)
            }

            val rawName = (user.displayName ?: user.email?.substringBefore("@") ?: "Creator")
                .trim().take(60).ifBlank { "Creator" }
            val baseHandle = rawName.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9_]"), "_")
                .trim('_')
                .ifBlank { "creator" }
            val username = (baseHandle + "_" + uid.take(4)).take(30).padEnd(3, 'x')

            val batch = db.batch()
            batch.set(
                userRef,
                mapOf(
                    "userId" to uid,
                    "username" to username,
                    "displayName" to rawName,
                    "email" to (user.email ?: "$uid@followx.app"),
                    "emailVerified" to user.isEmailVerified,
                    "avatarUrl" to user.photoUrl?.toString()?.take(500),
                    "avatarPreset" to "violet_nebula",
                    "role" to UserRole.USER.name,
                    "coinBalance" to 0L,
                    "diamondBalance" to 0L,
                    "totalPointsEarned" to 0L,
                    "totalDiamondsEarned" to 0L,
                    "streakDays" to 0L,
                    "referralCode" to referralCode,
                    "referralCount" to 0L,
                    "instagramConnected" to false,
                    "notificationsEnabled" to true,
                    "dailyReminderEnabled" to true,
                    "rewardAlertsEnabled" to true,
                    "suspended" to false,
                    "flaggedSuspicious" to false,
                    "adRewardsToday" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
            )
            batch.set(
                walletRef,
                mapOf(
                    "userId" to uid,
                    "coinBalance" to 0L,
                    "diamondBalance" to 0L,
                    "totalCoinsEarned" to 0L,
                    "totalDiamondsEarned" to 0L,
                    "totalCoinsSpent" to 0L,
                    "totalDiamondsSpent" to 0L,
                    "dailyCoinsEarned" to 0L,
                    "dailyDiamondsEarned" to 0L,
                    "lastEarnedDayKey" to EconomyCalculator.todayKey(),
                    "adRewardsToday" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            val created = userRef.get().await().toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: UserProfile(userId = uid, username = username, displayName = rawName, referralCode = referralCode)
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> wrapFirestoreError(error, OperationType.GET, path, userId) }
        )
    }

    fun observeWallet(userId: String): Flow<Wallet?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "wallets/$userId"
        emitAll(
            db.collection("wallets").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(Wallet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> wrapFirestoreError(error, OperationType.GET, path, userId) }
        )
    }

    fun observeEconomyConfig(): Flow<EconomyConfig> =
        db.collection("economy_config").document("global")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(EconomyConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: EconomyConfig()
                } else EconomyConfig()
            }

    fun observeTasks(): Flow<List<TaskItem>> =
        db.collection("tasks")
            .snapshots()
            .map { snap ->
                snap.toObjects(TaskItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.rewardCoins + it.rewardDiamonds * 10L }
            }

    fun observeTaskCompletions(userId: String): Flow<List<TaskCompletion>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/task_completions"
        emitAll(
            db.collection("users").document(userId).collection("task_completions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(TaskCompletion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> wrapFirestoreError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeUserTaskSubmissions(userId: String): Flow<List<TaskSubmission>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "taskSubmissions"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TaskSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error -> wrapFirestoreError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeRewards(): Flow<List<RewardItem>> =
        db.collection("rewards")
            .snapshots()
            .map { snap ->
                snap.toObjects(RewardItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.costCoins + it.costDiamonds * 10L }
            }

    fun observeActivePromotions(): Flow<List<Promotion>> =
        db.collection("promotions")
            .snapshots()
            .map { snap ->
                snap.toObjects(Promotion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.active && !it.isExpired && it.usedCount < it.maxUses }
            }

    fun observeUserTransactions(userId: String): Flow<List<CoinTransaction>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "transactions"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CoinTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> wrapFirestoreError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeUserRedemptions(userId: String): Flow<List<RewardRedemption>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "redemptions"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RewardRedemption::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> wrapFirestoreError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeReferralsByReferrer(userId: String): Flow<List<ReferralRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "referrals"
        emitAll(
            db.collection(path)
                .whereEqualTo("referrerId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ReferralRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> wrapFirestoreError(error, OperationType.LIST, path, userId) }
        )
    }

    suspend fun claimDailyCheckIn(
        profile: UserProfile,
        wallet: Wallet?,
        config: EconomyConfig
    ): Result<Pair<Long, Long>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            check(uid == profile.userId) { "Profile mismatch" }
            val lastCheckInMillis = profile.lastCheckInAt?.toDate()?.time
            if (lastCheckInMillis != null && System.currentTimeMillis() - lastCheckInMillis < 20L * 3600L * 1000L) {
                return Result.failure(IllegalStateException("Daily check-in already claimed. Come back after 20 hours."))
            }

            val nextStreak = (profile.streakDays + 1L).coerceAtMost(3650L)
            val (coinReward, diamondReward) = EconomyCalculator.calculateCheckInRewards(profile.streakDays, config)
            EconomyCalculator.canEarnWithinLimits(wallet, coinReward, diamondReward, config).getOrThrow()

            val today = EconomyCalculator.todayKey()
            val (curDailyCoins, curDailyDiamonds) = EconomyCalculator.effectiveDailyEarned(wallet, today)
            val curCoins = wallet?.coinBalance ?: profile.coinBalance
            val curDiamonds = wallet?.diamondBalance ?: profile.diamondBalance
            val txId = newDocId("tx_chk")
            val diamondTxId = newDocId("tx_dchk")

            val batch = db.batch()
            batch.set(
                db.collection("transactions").document(txId),
                mapOf(
                    "userId" to uid,
                    "currencyType" to CurrencyType.COIN.name,
                    "type" to TransactionType.DAILY_CHECKIN.name,
                    "amount" to coinReward,
                    "status" to TransactionStatus.COMPLETED.name,
                    "title" to "Daily Check-In (Day $nextStreak)",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            if (diamondReward > 0L) {
                batch.set(
                    db.collection("transactions").document(diamondTxId),
                    mapOf(
                        "userId" to uid,
                        "currencyType" to CurrencyType.DIAMOND.name,
                        "type" to TransactionType.DIAMOND_BONUS.name,
                        "amount" to diamondReward,
                        "status" to TransactionStatus.COMPLETED.name,
                        "title" to if (nextStreak % 7L == 0L) "Day $nextStreak Streak Diamond Milestone" else "Daily Check-In Diamond",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coinBalance" to (profile.coinBalance + coinReward),
                    "diamondBalance" to (profile.diamondBalance + diamondReward),
                    "totalPointsEarned" to (profile.totalPointsEarned + coinReward),
                    "totalDiamondsEarned" to (profile.totalDiamondsEarned + diamondReward),
                    "streakDays" to nextStreak,
                    "lastCheckInAt" to FieldValue.serverTimestamp(),
                    "lastTxId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("wallets").document(uid),
                mapOf(
                    "coinBalance" to (curCoins + coinReward),
                    "diamondBalance" to (curDiamonds + diamondReward),
                    "totalCoinsEarned" to ((wallet?.totalCoinsEarned ?: profile.totalPointsEarned) + coinReward),
                    "totalDiamondsEarned" to ((wallet?.totalDiamondsEarned ?: profile.totalDiamondsEarned) + diamondReward),
                    "dailyCoinsEarned" to (curDailyCoins + coinReward),
                    "dailyDiamondsEarned" to (curDailyDiamonds + diamondReward),
                    "lastEarnedDayKey" to today,
                    "lastCheckInAt" to FieldValue.serverTimestamp(),
                    "lastTxId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(coinReward to diamondReward)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun submitTaskVerification(
        profile: UserProfile,
        wallet: Wallet?,
        config: EconomyConfig,
        task: TaskItem,
        proofNote: String,
        existingSubmissions: List<TaskSubmission>
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            check(uid == profile.userId) { "Profile mismatch" }
            val cleanProof = proofNote.trim()
            require(cleanProof.length in 3..500) { "Verification proof must be 3 to 500 characters." }
            require(task.id.isNotBlank() && task.active && !task.isExpired) { "Task is expired or inactive." }

            val dateKey = EconomyCalculator.todayKey()
            val userTaskSubs = existingSubmissions.filter { it.taskId == task.id }
            val rejectedSub = userTaskSubs.firstOrNull { it.parsedStatus == SubmissionStatus.REJECTED }

            // Check completion limit when not resubmitting a rejected submission
            if (rejectedSub == null) {
                val approvedOrPendingCount = userTaskSubs.count {
                    it.parsedStatus != SubmissionStatus.REJECTED &&
                        (!task.repeatableDaily || it.dateKey == dateKey)
                }
                if (approvedOrPendingCount >= task.maxCompletionsPerUser) {
                    return Result.failure(
                        IllegalStateException("Completion limit (${task.maxCompletionsPerUser}) reached for this task.")
                    )
                }
            }

            if (rejectedSub != null) {
                db.collection("taskSubmissions").document(rejectedSub.id).update(
                    mapOf(
                        "proofNote" to cleanProof,
                        "status" to SubmissionStatus.PENDING.name,
                        "attemptCount" to (rejectedSub.attemptCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return Result.success("Resubmitted for admin verification!")
            }

            if (task.requiresManualReview) {
                val subId = newDocId("sub")
                db.collection("taskSubmissions").document(subId).set(
                    mapOf(
                        "userId" to uid,
                        "userEmail" to profile.email,
                        "username" to profile.username,
                        "taskId" to task.id,
                        "taskTitle" to task.title.take(120),
                        "dateKey" to dateKey,
                        "proofNote" to cleanProof,
                        "rewardCoins" to task.rewardCoins,
                        "rewardDiamonds" to task.rewardDiamonds,
                        "status" to SubmissionStatus.PENDING.name,
                        "attemptCount" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return Result.success("Submitted for admin verification! Coins & diamonds credit once approved.")
            }

            // Instant verified task
            EconomyCalculator.canEarnWithinLimits(wallet, task.rewardCoins, task.rewardDiamonds, config, dateKey).getOrThrow()
            val completionKey = if (task.repeatableDaily) "${task.id}_$dateKey" else "${task.id}_${userTaskSubs.size + 1}"
            val safeCompletionKey = if (task.maxCompletionsPerUser == 1L && !task.repeatableDaily) task.id else completionKey
            val txId = newDocId("tx_tsk")
            val subId = newDocId("sub")

            val (curDailyCoins, curDailyDiamonds) = EconomyCalculator.effectiveDailyEarned(wallet, dateKey)
            val curCoins = wallet?.coinBalance ?: profile.coinBalance
            val curDiamonds = wallet?.diamondBalance ?: profile.diamondBalance

            val batch = db.batch()
            batch.set(
                db.collection("transactions").document(txId),
                mapOf(
                    "userId" to uid,
                    "currencyType" to CurrencyType.COIN.name,
                    "type" to TransactionType.TASK_REWARD.name,
                    "amount" to task.rewardCoins,
                    "status" to TransactionStatus.COMPLETED.name,
                    "title" to "Task: ${task.title.take(100)}",
                    "referenceId" to task.id,
                    "completionKey" to safeCompletionKey,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            if (task.rewardDiamonds > 0L) {
                batch.set(
                    db.collection("transactions").document(newDocId("tx_dtsk")),
                    mapOf(
                        "userId" to uid,
                        "currencyType" to CurrencyType.DIAMOND.name,
                        "type" to TransactionType.DIAMOND_BONUS.name,
                        "amount" to task.rewardDiamonds,
                        "status" to TransactionStatus.COMPLETED.name,
                        "title" to "Task Diamonds: ${task.title.take(80)}",
                        "referenceId" to task.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                db.collection("users").document(uid).collection("task_completions").document(safeCompletionKey),
                mapOf(
                    "userId" to uid,
                    "taskId" to task.id,
                    "txId" to txId,
                    "dateKey" to dateKey,
                    "proofNote" to cleanProof,
                    "rewardCoins" to task.rewardCoins,
                    "completedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("taskSubmissions").document(subId),
                mapOf(
                    "userId" to uid,
                    "userEmail" to profile.email,
                    "username" to profile.username,
                    "taskId" to task.id,
                    "taskTitle" to task.title.take(120),
                    "dateKey" to dateKey,
                    "proofNote" to cleanProof,
                    "rewardCoins" to task.rewardCoins,
                    "rewardDiamonds" to task.rewardDiamonds,
                    "status" to SubmissionStatus.APPROVED.name,
                    "attemptCount" to 1L,
                    "txId" to txId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coinBalance" to (profile.coinBalance + task.rewardCoins),
                    "diamondBalance" to (profile.diamondBalance + task.rewardDiamonds),
                    "totalPointsEarned" to (profile.totalPointsEarned + task.rewardCoins),
                    "totalDiamondsEarned" to (profile.totalDiamondsEarned + task.rewardDiamonds),
                    "lastTxId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("wallets").document(uid),
                mapOf(
                    "coinBalance" to (curCoins + task.rewardCoins),
                    "diamondBalance" to (curDiamonds + task.rewardDiamonds),
                    "totalCoinsEarned" to ((wallet?.totalCoinsEarned ?: profile.totalPointsEarned) + task.rewardCoins),
                    "totalDiamondsEarned" to ((wallet?.totalDiamondsEarned ?: profile.totalDiamondsEarned) + task.rewardDiamonds),
                    "dailyCoinsEarned" to (curDailyCoins + task.rewardCoins),
                    "dailyDiamondsEarned" to (curDailyDiamonds + task.rewardDiamonds),
                    "lastEarnedDayKey" to dateKey,
                    "lastTxId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            val diamondMsg = if (task.rewardDiamonds > 0) " + ${task.rewardDiamonds} diamonds" else ""
            Result.success("Verified! +${task.rewardCoins} coins$diamondMsg added.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "taskSubmissions")
            Result.failure(e)
        }
    }

    suspend fun claimRewardedAd(
        profile: UserProfile,
        wallet: Wallet?,
        config: EconomyConfig
    ): Result<Long> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            check(uid == profile.userId) { "Profile mismatch" }
            val lastAdMillis = profile.lastAdRewardAt?.toDate()?.time
            if (lastAdMillis != null && System.currentTimeMillis() - lastAdMillis < 5L * 60L * 1000L) {
                return Result.failure(IllegalStateException("Rewarded ad cooldown active (5 minutes between claims)."))
            }
            if (profile.adRewardsToday >= config.rewardedAdDailyLimit) {
                return Result.failure(IllegalStateException("Daily rewarded ad limit (${config.rewardedAdDailyLimit}) reached."))
            }
            val rewardAmount = config.rewardedAdCoins.coerceIn(5L, 100L)
            EconomyCalculator.canEarnWithinLimits(wallet, rewardAmount, 0L, config).getOrThrow()

            val today = EconomyCalculator.todayKey()
            val (curDailyCoins, _) = EconomyCalculator.effectiveDailyEarned(wallet, today)
            val curCoins = wallet?.coinBalance ?: profile.coinBalance
            val nextCount = (profile.adRewardsToday + 1L).coerceAtMost(20L)
            val txId = newDocId("tx_ad")

            val batch = db.batch()
            batch.set(
                db.collection("transactions").document(txId),
                mapOf(
                    "userId" to uid,
                    "currencyType" to CurrencyType.COIN.name,
                    "type" to TransactionType.AD_REWARD.name,
                    "amount" to rewardAmount,
                    "status" to TransactionStatus.COMPLETED.name,
                    "title" to "Rewarded Ad Bonus",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coinBalance" to (profile.coinBalance + rewardAmount),
                    "totalPointsEarned" to (profile.totalPointsEarned + rewardAmount),
                    "lastAdRewardAt" to FieldValue.serverTimestamp(),
                    "adRewardsToday" to nextCount,
                    "lastTxId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("wallets").document(uid),
                mapOf(
                    "coinBalance" to (curCoins + rewardAmount),
                    "totalCoinsEarned" to ((wallet?.totalCoinsEarned ?: profile.totalPointsEarned) + rewardAmount),
                    "dailyCoinsEarned" to (curDailyCoins + rewardAmount),
                    "lastEarnedDayKey" to today,
                    "lastAdRewardAt" to FieldValue.serverTimestamp(),
                    "adRewardsToday" to nextCount,
                    "lastTxId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(rewardAmount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun redeemReward(
        profile: UserProfile,
        wallet: Wallet?,
        reward: RewardItem
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            check(uid == profile.userId) { "Profile mismatch" }
            require(reward.id.isNotBlank() && reward.active && reward.stockCount > 0L) { "Reward is unavailable." }
            val coinBal = wallet?.coinBalance ?: profile.coinBalance
            val diamondBal = wallet?.diamondBalance ?: profile.diamondBalance
            require(EconomyCalculator.canAffordReward(coinBal, diamondBal, reward)) {
                "Insufficient coin or diamond balance."
            }

            val txId = newDocId("tx_red")
            val redemptionId = newDocId("red")

            val batch = db.batch()
            val primaryCurrency = if (reward.costCoins > 0L) CurrencyType.COIN else CurrencyType.DIAMOND
            val primaryAmount = if (reward.costCoins > 0L) -reward.costCoins else -reward.costDiamonds
            batch.set(
                db.collection("transactions").document(txId),
                mapOf(
                    "userId" to uid,
                    "currencyType" to primaryCurrency.name,
                    "type" to TransactionType.REWARD_REDEMPTION.name,
                    "amount" to primaryAmount,
                    "status" to TransactionStatus.COMPLETED.name,
                    "title" to "Redeemed: ${reward.title.take(100)}",
                    "referenceId" to reward.id,
                    "completionKey" to redemptionId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            if (reward.costCoins > 0L && reward.costDiamonds > 0L) {
                batch.set(
                    db.collection("transactions").document(newDocId("tx_dred")),
                    mapOf(
                        "userId" to uid,
                        "currencyType" to CurrencyType.DIAMOND.name,
                        "type" to TransactionType.REWARD_REDEMPTION.name,
                        "amount" to -reward.costDiamonds,
                        "status" to TransactionStatus.COMPLETED.name,
                        "title" to "Redeemed Diamonds: ${reward.title.take(80)}",
                        "referenceId" to reward.id,
                        "completionKey" to redemptionId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                db.collection("redemptions").document(redemptionId),
                mapOf(
                    "userId" to uid,
                    "rewardId" to reward.id,
                    "rewardTitle" to reward.title.take(120),
                    "txId" to txId,
                    "costCoins" to reward.costCoins,
                    "costDiamonds" to reward.costDiamonds,
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coinBalance" to (profile.coinBalance - reward.costCoins),
                    "diamondBalance" to (profile.diamondBalance - reward.costDiamonds),
                    "lastTxId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("wallets").document(uid),
                mapOf(
                    "coinBalance" to (coinBal - reward.costCoins),
                    "diamondBalance" to (diamondBal - reward.costDiamonds),
                    "totalCoinsSpent" to ((wallet?.totalCoinsSpent ?: 0L) + reward.costCoins),
                    "totalDiamondsSpent" to ((wallet?.totalDiamondsSpent ?: 0L) + reward.costDiamonds),
                    "lastTxId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "redemptions")
            Result.failure(e)
        }
    }

    suspend fun applyReferralCode(
        profile: UserProfile,
        wallet: Wallet?,
        config: EconomyConfig,
        rawCode: String
    ): Result<Pair<Long, Long>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            check(uid == profile.userId) { "Profile mismatch" }
            val code = rawCode.trim().uppercase(Locale.US)
            require(code.length in 6..16 && code.all { it.isLetterOrDigit() }) {
                "Referral code must be 6-16 alphanumeric characters."
            }
            require(profile.referredByCode.isNullOrBlank()) { "A referral code has already been applied to your account." }
            require(code != profile.referralCode) { "Self-referral is blocked by anti-abuse protection." }

            val codeSnap = db.collection("referral_codes").document(code).get().await()
            if (!codeSnap.exists() || codeSnap.getBoolean("active") != true) {
                return Result.failure(IllegalArgumentException("Referral code '$code' does not exist."))
            }
            val referrerId = codeSnap.getString("ownerUserId")
                ?: return Result.failure(IllegalStateException("Invalid referral owner."))
            require(referrerId != uid) { "Self-referral is blocked by anti-abuse protection." }

            val existingRefDoc = db.collection("referrals").document(uid).get().await()
            if (existingRefDoc.exists()) {
                return Result.failure(IllegalStateException("Duplicate referral detected."))
            }

            val coinBonus = config.referralCoinReward.coerceIn(5L, 500L)
            val diamondBonus = config.referralDiamondReward.coerceIn(0L, 50L)
            val today = EconomyCalculator.todayKey()
            val (curDailyCoins, curDailyDiamonds) = EconomyCalculator.effectiveDailyEarned(wallet, today)
            val curCoins = wallet?.coinBalance ?: profile.coinBalance
            val curDiamonds = wallet?.diamondBalance ?: profile.diamondBalance
            val txId = newDocId("tx_ref")

            val batch = db.batch()
            batch.set(
                db.collection("referrals").document(uid),
                mapOf(
                    "referrerId" to referrerId,
                    "referrerCode" to code,
                    "referredUserId" to uid,
                    "referredEmail" to profile.email,
                    "rewardCoins" to coinBonus,
                    "rewardDiamonds" to diamondBonus,
                    "status" to ReferralStatus.PENDING.name,
                    "fraudFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("transactions").document(txId),
                mapOf(
                    "userId" to uid,
                    "currencyType" to CurrencyType.COIN.name,
                    "type" to TransactionType.REFERRAL_BONUS.name,
                    "amount" to coinBonus,
                    "status" to TransactionStatus.COMPLETED.name,
                    "title" to "Referral Welcome Bonus ($code)",
                    "referenceId" to referrerId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            if (diamondBonus > 0L) {
                batch.set(
                    db.collection("transactions").document(newDocId("tx_dref")),
                    mapOf(
                        "userId" to uid,
                        "currencyType" to CurrencyType.DIAMOND.name,
                        "type" to TransactionType.DIAMOND_BONUS.name,
                        "amount" to diamondBonus,
                        "status" to TransactionStatus.COMPLETED.name,
                        "title" to "Referral Welcome Diamonds ($code)",
                        "referenceId" to referrerId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coinBalance" to (profile.coinBalance + coinBonus),
                    "diamondBalance" to (profile.diamondBalance + diamondBonus),
                    "totalPointsEarned" to (profile.totalPointsEarned + coinBonus),
                    "totalDiamondsEarned" to (profile.totalDiamondsEarned + diamondBonus),
                    "referredByCode" to code,
                    "lastTxId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("wallets").document(uid),
                mapOf(
                    "coinBalance" to (curCoins + coinBonus),
                    "diamondBalance" to (curDiamonds + diamondBonus),
                    "totalCoinsEarned" to ((wallet?.totalCoinsEarned ?: profile.totalPointsEarned) + coinBonus),
                    "totalDiamondsEarned" to ((wallet?.totalDiamondsEarned ?: profile.totalDiamondsEarned) + diamondBonus),
                    "dailyCoinsEarned" to (curDailyCoins + coinBonus),
                    "dailyDiamondsEarned" to (curDailyDiamonds + diamondBonus),
                    "lastEarnedDayKey" to today,
                    "lastTxId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(coinBonus to diamondBonus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "referrals/$uid")
            Result.failure(e)
        }
    }

    suspend fun claimReferrerPayout(
        profile: UserProfile,
        wallet: Wallet?,
        referral: ReferralRecord
    ): Result<Pair<Long, Long>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            check(uid == profile.userId && uid == referral.referrerId) { "Unauthorized referral claim" }
            require(referral.parsedStatus == ReferralStatus.PENDING && !referral.fraudFlag) {
                "Referral payout unavailable."
            }
            val today = EconomyCalculator.todayKey()
            val (curDailyCoins, curDailyDiamonds) = EconomyCalculator.effectiveDailyEarned(wallet, today)
            val curCoins = wallet?.coinBalance ?: profile.coinBalance
            val curDiamonds = wallet?.diamondBalance ?: profile.diamondBalance
            val txId = newDocId("tx_refpay")

            val batch = db.batch()
            batch.set(
                db.collection("transactions").document(txId),
                mapOf(
                    "userId" to uid,
                    "currencyType" to CurrencyType.COIN.name,
                    "type" to TransactionType.REFERRAL_BONUS.name,
                    "amount" to referral.rewardCoins,
                    "status" to TransactionStatus.COMPLETED.name,
                    "title" to "Invited Creator Reward (${referral.referredEmail.substringBefore("@")})",
                    "referenceId" to referral.referredUserId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            if (referral.rewardDiamonds > 0L) {
                batch.set(
                    db.collection("transactions").document(newDocId("tx_drefpay")),
                    mapOf(
                        "userId" to uid,
                        "currencyType" to CurrencyType.DIAMOND.name,
                        "type" to TransactionType.DIAMOND_BONUS.name,
                        "amount" to referral.rewardDiamonds,
                        "status" to TransactionStatus.COMPLETED.name,
                        "title" to "Invited Creator Diamonds",
                        "referenceId" to referral.referredUserId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                db.collection("referrals").document(referral.id),
                mapOf(
                    "status" to ReferralStatus.COMPLETED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "referralCount" to (profile.referralCount + 1L),
                    "coinBalance" to (profile.coinBalance + referral.rewardCoins),
                    "diamondBalance" to (profile.diamondBalance + referral.rewardDiamonds),
                    "totalPointsEarned" to (profile.totalPointsEarned + referral.rewardCoins),
                    "totalDiamondsEarned" to (profile.totalDiamondsEarned + referral.rewardDiamonds),
                    "lastTxId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("wallets").document(uid),
                mapOf(
                    "coinBalance" to (curCoins + referral.rewardCoins),
                    "diamondBalance" to (curDiamonds + referral.rewardDiamonds),
                    "totalCoinsEarned" to ((wallet?.totalCoinsEarned ?: profile.totalPointsEarned) + referral.rewardCoins),
                    "totalDiamondsEarned" to ((wallet?.totalDiamondsEarned ?: profile.totalDiamondsEarned) + referral.rewardDiamonds),
                    "dailyCoinsEarned" to (curDailyCoins + referral.rewardCoins),
                    "dailyDiamondsEarned" to (curDailyDiamonds + referral.rewardDiamonds),
                    "lastEarnedDayKey" to today,
                    "lastTxId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(referral.rewardCoins to referral.rewardDiamonds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "referrals/${referral.id}")
            Result.failure(e)
        }
    }

    suspend fun claimPromoCode(
        profile: UserProfile,
        wallet: Wallet?,
        rawCode: String
    ): Result<Pair<Long, Long>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            check(uid == profile.userId) { "Profile mismatch" }
            val code = rawCode.trim().uppercase(Locale.US)
            require(code.length in 4..24) { "Enter a valid promo code (4-24 chars)." }

            val promoQuery = db.collection("promotions").whereEqualTo("code", code).limit(1).get().await()
            if (promoQuery.isEmpty) {
                return Result.failure(IllegalArgumentException("Promo code '$code' not found."))
            }
            val promoDoc = promoQuery.documents.first()
            val promo = promoDoc.toObject(Promotion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Invalid promo configuration."))
            require(promo.active && !promo.isExpired) { "This promo code has expired or is inactive." }
            require(promo.usedCount < promo.maxUses) { "Promo code usage limit has been reached." }

            val claimRef = db.collection("promotions").document(promo.id).collection("claims").document(uid)
            if (claimRef.get().await().exists()) {
                return Result.failure(IllegalStateException("You have already redeemed promo code $code."))
            }

            val txId = newDocId("tx_prm")
            val today = EconomyCalculator.todayKey()
            val (curDailyCoins, curDailyDiamonds) = EconomyCalculator.effectiveDailyEarned(wallet, today)
            val curCoins = wallet?.coinBalance ?: profile.coinBalance
            val curDiamonds = wallet?.diamondBalance ?: profile.diamondBalance

            val batch = db.batch()
            val primaryCurrency = if (promo.rewardCoins > 0L) CurrencyType.COIN else CurrencyType.DIAMOND
            val primaryAmt = if (promo.rewardCoins > 0L) promo.rewardCoins else promo.rewardDiamonds
            batch.set(
                db.collection("transactions").document(txId),
                mapOf(
                    "userId" to uid,
                    "currencyType" to primaryCurrency.name,
                    "type" to TransactionType.PROMO_BONUS.name,
                    "amount" to primaryAmt,
                    "status" to TransactionStatus.COMPLETED.name,
                    "title" to "Promo Code: $code",
                    "referenceId" to promo.id,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            if (promo.rewardCoins > 0L && promo.rewardDiamonds > 0L) {
                batch.set(
                    db.collection("transactions").document(newDocId("tx_dprm")),
                    mapOf(
                        "userId" to uid,
                        "currencyType" to CurrencyType.DIAMOND.name,
                        "type" to TransactionType.DIAMOND_BONUS.name,
                        "amount" to promo.rewardDiamonds,
                        "status" to TransactionStatus.COMPLETED.name,
                        "title" to "Promo Diamonds: $code",
                        "referenceId" to promo.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                claimRef,
                mapOf(
                    "userId" to uid,
                    "promoId" to promo.id,
                    "code" to code,
                    "txId" to txId,
                    "claimedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("promotions").document(promo.id),
                mapOf(
                    "usedCount" to (promo.usedCount + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coinBalance" to (profile.coinBalance + promo.rewardCoins),
                    "diamondBalance" to (profile.diamondBalance + promo.rewardDiamonds),
                    "totalPointsEarned" to (profile.totalPointsEarned + promo.rewardCoins),
                    "totalDiamondsEarned" to (profile.totalDiamondsEarned + promo.rewardDiamonds),
                    "lastTxId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("wallets").document(uid),
                mapOf(
                    "coinBalance" to (curCoins + promo.rewardCoins),
                    "diamondBalance" to (curDiamonds + promo.rewardDiamonds),
                    "totalCoinsEarned" to ((wallet?.totalCoinsEarned ?: profile.totalPointsEarned) + promo.rewardCoins),
                    "totalDiamondsEarned" to ((wallet?.totalDiamondsEarned ?: profile.totalDiamondsEarned) + promo.rewardDiamonds),
                    "dailyCoinsEarned" to (curDailyCoins + promo.rewardCoins),
                    "dailyDiamondsEarned" to (curDailyDiamonds + promo.rewardDiamonds),
                    "lastEarnedDayKey" to today,
                    "lastTxId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(promo.rewardCoins to promo.rewardDiamonds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "promotions")
            Result.failure(e)
        }
    }

    suspend fun updateProfileSettings(
        userId: String,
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
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cannot update another user's profile." }
            val cleanDisplay = displayName.trim()
            val cleanUsername = username.trim().lowercase(Locale.US)
            val cleanBio = bio.trim()
            require(cleanDisplay.length in 1..60) { "Display name must be 1-60 characters." }
            require(cleanUsername.length in 3..30) { "Username must be 3-30 characters." }
            require(cleanBio.length <= 200) { "Bio must be under 200 characters." }

            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanDisplay,
                "username" to cleanUsername,
                "bio" to cleanBio,
                "avatarPreset" to avatarPreset,
                "instagramConnected" to instagramConnected,
                "notificationsEnabled" to notificationsEnabled,
                "dailyReminderEnabled" to dailyReminderEnabled,
                "rewardAlertsEnabled" to rewardAlertsEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!avatarUrl.isNullOrBlank()) updates["avatarUrl"] = avatarUrl.take(500)
            if (!instagramHandle.isNullOrBlank()) updates["instagramHandle"] = instagramHandle.trim().take(40)

            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun wrapFirestoreError(
        error: Throwable,
        op: OperationType,
        path: String,
        userId: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "shoaibsheikh5053@gmail.com"
    }
}
