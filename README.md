# FollowX — Android Creator Rewards & Economy Platform (v2)

FollowX is a Jetpack Compose + Firebase Android application built around **legitimate creator challenges, a dual Coin + Diamond virtual economy, transparent immutable ledgers, permitted in-app creator perks, zero-trust Firestore rules, Cloud Functions backend logic, and official Meta Graph API integration**.

FollowX **never** collects Instagram passwords, **never** creates fake followers or bot accounts, and **never** automates likes, follows, or comments.

---

## 1. Architecture & Modules

- **Android App (`/app`)** — Kotlin, Jetpack Compose, Material 3 (Dark Obsidian + Pearl Light theme toggle), MVVM (`StateFlow` + `ViewModel`), Coil, Retrofit + Moshi, DataStore Preferences, Jetpack Credential Manager.
  - `com.example.auth` — `GoogleAuthManager` (Google Sign-In via Jetpack Credential Manager + Firebase Auth).
  - `com.example.data.model` — Firestore `@Keep` models (`UserProfile`, `Wallet`, `EconomyConfig`, `TaskItem`, `TaskSubmission`, `TaskCompletion`, `ReferralRecord`, `Promotion`, `RewardItem`, `CoinTransaction`, `RewardRedemption`, `SuspiciousActivity`, `AuditLog`, `InstagramInsightsSnapshot`) + pure-JVM `EconomyCalculator`.
  - `com.example.data.remote` — `MetaGraphApiService` (Meta Graph API v21.0 read-only profile & media insights) and `FirestoreErrorHandler`.
  - `com.example.data.repository` — `FollowXRepository` (atomic dual-currency `WriteBatch` operations across `users`, `wallets`, and `transactions`) and `AdminRepository` (RBAC moderation, submission approvals, promotions, economy configuration, and immutable `auditLogs`).
  - `com.example.ui.screens` — `AuthScreen`, `HomeDashboardScreen`, `TasksScreen`, `WalletScreen`, `ReferralScreen`, `RewardsScreen`, `ProfileScreen`, `AdminDashboardScreen`, `AdminDialogs`.
- **Database & Security (`/firestore.rules`, `/firebase-blueprint.json`)** — Zero-trust Firestore schema & CEL rules targeting named database `ai-studio-android-followx-f833303f-07c0-443d-8219-01fef03d2e2a`.
- **Cloud Functions (`/functions/src/index.ts`)** — TypeScript Firebase Functions v2 (`claimDailyCheckIn`, `submitTaskVerification`, `reviewTaskSubmission`, `claimRewardedAdBonus`, `applyReferralCode`, `claimPromotionCode`, `redeemReward`, `adminAdjustWallet`, `scanSuspiciousActivity`, `exchangeMetaOAuthCode`).

---

## 2. Database Structure (Cloud Firestore)

Named Database ID: `ai-studio-android-followx-f833303f-07c0-443d-8219-01fef03d2e2a`

| Collection / Subcollection | Purpose | Key Security Constraint |
| --- | --- | --- |
| `users/{userId}` | Profile, coin/diamond balances, streak, referral code, prefs, moderation flags | Owner creates at 0 balance only; economy updates require valid `lastTxId` `getAfter()` or Admin role. |
| `wallets/{userId}` | Isolated Coins & Diamonds wallet, earned/spent lifetime totals, daily counters | Created at 0 balance; synchronized atomically with `users/{userId}` & `transactions/{txId}`. |
| `economy_config/global` | Admin-configurable rewards, daily coin/diamond caps, min/max tx bounds, referral rates | Signed-in read; Admin-only write. |
| `tasks/{taskId}` | Creator challenges with Coin + Diamond rewards, instructions, expiry, limits, manual review flag | Signed-in read; Admin-only write. |
| `taskSubmissions/{submissionId}` | 5-stage task verification queue (`PENDING`, `APPROVED`, `REJECTED` + `rejectionReason` & resubmission) | Owner can create/resubmit `PENDING`; only Admin can approve/reject. |
| `users/{userId}/task_completions/{key}` | Legacy/instant completion idempotency stamp | Immutable (`update`/`delete` denied). |
| `referrals/{referredUserId}` | Referral records (`PENDING`, `COMPLETED`, `FLAGGED`, `fraudFlag`) | Self-referral blocked; owner creates 1 record matching `referral_codes`; referrer claims once. |
| `referral_codes/{code}` | O(1) lookup index mapping code → `ownerUserId` | Signed-in read; owner create; Admin manage. |
| `promotions/{promoId}` + `claims/{userId}` | Promo codes (`CREATOR50`, etc.) awarding Coins + Diamonds | Usage capped at `maxUses`; 1 claim per user (`claims/{userId}` immutable). |
| `rewards/{rewardId}` | Permitted in-app benefits supporting Coin, Diamond, or Hybrid (`BOTH`) pricing | Signed-in read; Admin-only write. |
| `transactions/{txId}` | Immutable Coin & Diamond ledger with `status` (`COMPLETED`, `APPROVED`, `PENDING`, `REJECTED`) | Append-only (`update`/`delete` denied); bound via `lastTxId`. |
| `redemptions/{redemptionId}` | Reward orders (`PENDING` → `APPROVED` → `FULFILLED` / `REJECTED`) | Created at `PENDING` matching reward cost; Admin updates status. |
| `suspicious_activities/{alertId}` | Anti-fraud alerts (`OPEN`, `REVIEWED`, `DISMISSED`) | Admin-only read/write. |
| `adminUsers/{userId}` & `admins/{userId}` | RBAC Admin directory (plus verified bootstrap admin `shoaibsheikh5053@gmail.com`) | Admin-only write. |
| `auditLogs/{logId}` | Immutable log of administrative actions | Admin-only append-only (`update`/`delete` denied). |

---

## 3. Existing Data Migration Notes (v1 → v2)

Existing v1 `users/{userId}` documents are preserved intact:
- On first launch after upgrading, `FollowXRepository.ensureUserProfile()` automatically **backfills** `wallets/{userId}` from the user's existing `coinBalance`, `totalPointsEarned`, and `adRewardsToday` and registers `referral_codes/{referralCode}` without overwriting or deleting existing user balances or history.
- Tapping **Publish Starter Catalog & Config** in **Admin → Analytics** seeds `economy_config/global`, starter Diamond-enabled tasks/rewards, and promo code `CREATOR50`.

---

## 4. Official Meta / Instagram API & Cloud Functions Setup

FollowX uses official Meta Graph API v21.0 (`MetaGraphApiService`) in read-only insights mode. Unconnected accounts show a clearly labelled **DEMO PREVIEW**.

1. **Meta OAuth (Optional)**: Add `META_APP_ID` in AI Studio **Secrets** (never commit secrets), and configure `META_APP_ID` / `META_APP_SECRET` in Firebase Functions secrets.
2. **Deploy Rules & Functions**:
   ```bash
   firebase use gen-lang-client-0728575049
   firebase deploy --only firestore:rules
   cd functions && npm install && npm run build && cd ..
   firebase deploy --only functions   # Requires Firebase Blaze plan
   ```
   *(Until Cloud Functions are deployed on Blaze, the Android app executes atomic Firestore `WriteBatch` operations strictly validated server-side by deployed `firestore.rules`.)*

---

## 5. APK Build & Testing Instructions

- **Debug APK**:
  ```bash
  gradle :app:assembleDebug
  ```
  Output: `app/build/outputs/apk/debug/app-debug.apk`
- **Release APK / AAB** *(requires `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`)*:
  ```bash
  gradle :app:assembleRelease
  gradle :app:bundleRelease
  ```
- **Firestore Security Rules Tests**:
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```
- **Android Unit & Robolectric Tests**:
  ```bash
  gradle :app:testDebugUnitTest
  ```
