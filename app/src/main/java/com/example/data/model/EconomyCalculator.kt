package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AnalyticsPeriodReport(
    val periodLabel: String,
    val transactionCount: Int,
    val coinsCredited: Long,
    val coinsRedeemed: Long,
    val diamondsCredited: Long,
    val diamondsRedeemed: Long
)

object EconomyCalculator {

    fun todayKey(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy_MM_dd", Locale.US).format(Date(nowMs))

    fun calculateCheckInRewards(
        currentStreak: Long,
        config: EconomyConfig
    ): Pair<Long, Long> {
        val nextStreak = (currentStreak + 1L).coerceAtMost(3650L)
        val coins = (config.dailyCheckInBaseCoins + (nextStreak - 1L).coerceAtMost(6L) * 10L)
            .coerceIn(config.minTransactionCoins.coerceAtLeast(5L), config.dailyCheckInMaxCoins.coerceAtLeast(10L))
        val diamonds = if (nextStreak % 7L == 0L) config.streakMilestoneDiamonds.coerceAtLeast(1L) else 1L
        return coins to diamonds
    }

    fun effectiveDailyEarned(
        wallet: Wallet?,
        todayKey: String = todayKey()
    ): Pair<Long, Long> {
        if (wallet == null || wallet.lastEarnedDayKey != todayKey) return 0L to 0L
        return wallet.dailyCoinsEarned to wallet.dailyDiamondsEarned
    }

    fun canEarnWithinLimits(
        wallet: Wallet?,
        coinDelta: Long,
        diamondDelta: Long,
        config: EconomyConfig,
        todayKey: String = todayKey()
    ): Result<Unit> {
        if (coinDelta > 0 && coinDelta < config.minTransactionCoins) {
            return Result.failure(IllegalArgumentException("Transaction below minimum (${config.minTransactionCoins} coins)."))
        }
        if (coinDelta > config.maxTransactionCoins) {
            return Result.failure(IllegalArgumentException("Transaction exceeds maximum (${config.maxTransactionCoins} coins)."))
        }
        val (dailyCoins, dailyDiamonds) = effectiveDailyEarned(wallet, todayKey)
        if (coinDelta > 0 && dailyCoins + coinDelta > config.dailyCoinEarningLimit) {
            return Result.failure(
                IllegalStateException("Daily coin limit (${config.dailyCoinEarningLimit}) reached for today.")
            )
        }
        if (diamondDelta > 0 && dailyDiamonds + diamondDelta > config.dailyDiamondEarningLimit) {
            return Result.failure(
                IllegalStateException("Daily diamond limit (${config.dailyDiamondEarningLimit}) reached for today.")
            )
        }
        return Result.success(Unit)
    }

    fun canAffordReward(
        coinBalance: Long,
        diamondBalance: Long,
        reward: RewardItem
    ): Boolean {
        return coinBalance >= reward.costCoins && diamondBalance >= reward.costDiamonds
    }

    fun buildReferralLink(referralCode: String): String =
        "https://followx.app/invite?code=${referralCode.trim().uppercase(Locale.US)}"

    fun buildReport(
        label: String,
        transactions: List<CoinTransaction>,
        windowDays: Int,
        nowMs: Long = System.currentTimeMillis()
    ): AnalyticsPeriodReport {
        val cutoffMs = nowMs - windowDays.toLong() * 24L * 3600L * 1000L
        val filtered = transactions.filter { tx ->
            val tsMs = tx.createdAt?.toDate()?.time ?: nowMs
            tsMs >= cutoffMs
        }
        var coinsIn = 0L
        var coinsOut = 0L
        var diamondsIn = 0L
        var diamondsOut = 0L

        filtered.forEach { tx ->
            when (tx.parsedCurrency) {
                CurrencyType.DIAMOND -> {
                    if (tx.amount >= 0) diamondsIn += tx.amount else diamondsOut += -tx.amount
                }
                else -> {
                    if (tx.amount >= 0) coinsIn += tx.amount else coinsOut += -tx.amount
                }
            }
        }
        return AnalyticsPeriodReport(
            periodLabel = label,
            transactionCount = filtered.size,
            coinsCredited = coinsIn,
            coinsRedeemed = coinsOut,
            diamondsCredited = diamondsIn,
            diamondsRedeemed = diamondsOut
        )
    }
}
