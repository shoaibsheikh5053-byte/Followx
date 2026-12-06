package com.example

import com.example.data.model.AlertSeverity
import com.example.data.model.AlertStatus
import com.example.data.model.CoinTransaction
import com.example.data.model.CurrencyType
import com.example.data.model.EconomyCalculator
import com.example.data.model.EconomyConfig
import com.example.data.model.RedemptionStatus
import com.example.data.model.ReferralStatus
import com.example.data.model.RewardCategory
import com.example.data.model.RewardItem
import com.example.data.model.SubmissionStatus
import com.example.data.model.TaskCategory
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.Wallet
import com.example.data.remote.MetaIntegrationClient
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class FollowXModelsUnitTest {

    @Test
    fun `enum parsers fall back safely on unknown raw values`() {
        assertEquals(UserRole.USER, UserRole.fromRaw("UNKNOWN"))
        assertEquals(UserRole.ADMIN, UserRole.fromRaw("ADMIN"))
        assertEquals(CurrencyType.DIAMOND, CurrencyType.fromRaw("DIAMOND"))
        assertEquals(SubmissionStatus.REJECTED, SubmissionStatus.fromRaw("REJECTED"))
        assertEquals(TransactionStatus.PENDING, TransactionStatus.fromRaw("PENDING"))
        assertEquals(ReferralStatus.COMPLETED, ReferralStatus.fromRaw("COMPLETED"))
        assertEquals(TaskCategory.DAILY_CHALLENGE, TaskCategory.fromRaw(null))
        assertEquals(RewardCategory.ANALYTICS_PRO, RewardCategory.fromRaw("ANALYTICS_PRO"))
        assertEquals(TransactionType.REWARD_REDEMPTION, TransactionType.fromRaw("REWARD_REDEMPTION"))
        assertEquals(RedemptionStatus.FULFILLED, RedemptionStatus.fromRaw("FULFILLED"))
        assertEquals(AlertSeverity.HIGH, AlertSeverity.fromRaw("HIGH"))
        assertEquals(AlertStatus.DISMISSED, AlertStatus.fromRaw("DISMISSED"))
    }

    @Test
    fun `user profile role property parses correctly`() {
        val admin = UserProfile(userId = "u1", role = "ADMIN")
        val member = UserProfile(userId = "u2", role = "USER")
        assertEquals(UserRole.ADMIN, admin.parsedRole)
        assertEquals(UserRole.USER, member.parsedRole)
    }

    @Test
    fun `meta demo preview is explicitly labelled and unconfigured placeholder disables live oauth`() {
        val demo = MetaIntegrationClient.sampleDemoSnapshot("@creator_studio")
        assertTrue(demo.isDemoData)
        assertEquals("@creator_studio", demo.handle)
        assertFalse(MetaIntegrationClient.isMetaAppConfigured())
    }

    @Test
    fun `daily checkin calculation awards streak milestone diamonds every 7th day`() {
        val cfg = EconomyConfig(
            dailyCheckInBaseCoins = 15L,
            dailyCheckInMaxCoins = 100L,
            streakMilestoneDiamonds = 5L
        )
        val (day1Coins, day1Diamonds) = EconomyCalculator.calculateCheckInRewards(0L, cfg)
        assertEquals(15L, day1Coins)
        assertEquals(1L, day1Diamonds)

        val (day7Coins, day7Diamonds) = EconomyCalculator.calculateCheckInRewards(6L, cfg)
        assertEquals(75L, day7Coins)
        assertEquals(5L, day7Diamonds)
    }

    @Test
    fun `daily limits and min max transaction bounds are enforced`() {
        val today = "2026_12_05"
        val cfg = EconomyConfig(
            dailyCoinEarningLimit = 100L,
            dailyDiamondEarningLimit = 5L,
            minTransactionCoins = 10L,
            maxTransactionCoins = 80L
        )
        val wallet = Wallet(
            userId = "u1",
            dailyCoinsEarned = 70L,
            dailyDiamondsEarned = 4L,
            lastEarnedDayKey = today
        )

        assertTrue(EconomyCalculator.canEarnWithinLimits(wallet, 20L, 1L, cfg, today).isSuccess)
        assertTrue(EconomyCalculator.canEarnWithinLimits(wallet, 5L, 0L, cfg, today).isFailure) // below min 10
        assertTrue(EconomyCalculator.canEarnWithinLimits(wallet, 85L, 0L, cfg, today).isFailure) // above max 80
        assertTrue(EconomyCalculator.canEarnWithinLimits(wallet, 40L, 0L, cfg, today).isFailure) // exceeds daily coin 100
        assertTrue(EconomyCalculator.canEarnWithinLimits(wallet, 10L, 2L, cfg, today).isFailure) // exceeds daily diamond 5

        // Yesterday's counters reset automatically on a new day
        assertTrue(EconomyCalculator.canEarnWithinLimits(wallet, 50L, 3L, cfg, "2026_12_06").isSuccess)
    }

    @Test
    fun `reward affordability checks both coin and diamond balances`() {
        val hybridReward = RewardItem(
            id = "r1",
            currencyType = CurrencyType.BOTH.name,
            costCoins = 120L,
            costDiamonds = 3L
        )
        assertFalse(EconomyCalculator.canAffordReward(150L, 2L, hybridReward))
        assertFalse(EconomyCalculator.canAffordReward(100L, 5L, hybridReward))
        assertTrue(EconomyCalculator.canAffordReward(120L, 3L, hybridReward))
    }

    @Test
    fun `referral link builder and analytics period report aggregate correctly`() {
        assertEquals("https://followx.app/invite?code=FXCREATOR", EconomyCalculator.buildReferralLink(" fxcreator "))

        val now = 1_796_500_000_000L
        val txs = listOf(
            CoinTransaction(id = "1", currencyType = CurrencyType.COIN.name, amount = 50L, createdAt = Timestamp(Date(now - 3600_000L))),
            CoinTransaction(id = "2", currencyType = CurrencyType.COIN.name, amount = -20L, createdAt = Timestamp(Date(now - 3600_000L))),
            CoinTransaction(id = "3", currencyType = CurrencyType.DIAMOND.name, amount = 4L, createdAt = Timestamp(Date(now - 2 * 24 * 3600_000L))),
            CoinTransaction(id = "4", currencyType = CurrencyType.DIAMOND.name, amount = -1L, createdAt = Timestamp(Date(now - 10 * 24 * 3600_000L)))
        )

        val daily = EconomyCalculator.buildReport("Daily", txs, 1, now)
        assertEquals(2, daily.transactionCount)
        assertEquals(50L, daily.coinsCredited)
        assertEquals(20L, daily.coinsRedeemed)

        val monthly = EconomyCalculator.buildReport("Monthly", txs, 30, now)
        assertEquals(4, monthly.transactionCount)
        assertEquals(4L, monthly.diamondsCredited)
        assertEquals(1L, monthly.diamondsRedeemed)
    }
}
