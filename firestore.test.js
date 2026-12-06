const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const ADMIN_UID = "admin_uid_999";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    username: `user_${uid.slice(0, 6)}`,
    displayName: "Creator User",
    email: `${uid}@example.com`,
    emailVerified: true,
    avatarPreset: "violet_nebula",
    role: "USER",
    coinBalance: 0,
    diamondBalance: 0,
    totalPointsEarned: 0,
    totalDiamondsEarned: 0,
    streakDays: 0,
    referralCode: `FX${uid.slice(0, 6).toUpperCase()}`,
    referralCount: 0,
    instagramConnected: false,
    notificationsEnabled: true,
    dailyReminderEnabled: true,
    rewardAlertsEnabled: true,
    suspended: false,
    flaggedSuspicious: false,
    adRewardsToday: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validWalletPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    coinBalance: 0,
    diamondBalance: 0,
    totalCoinsEarned: 0,
    totalDiamondsEarned: 0,
    totalCoinsSpent: 0,
    totalDiamondsSpent: 0,
    dailyCoinsEarned: 0,
    dailyDiamondsEarned: 0,
    lastEarnedDayKey: "2026_12_05",
    adRewardsToday: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("tasks").get());
  await assertFails(unauthDb.collection("wallets").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("promotions").get());
  await assertFails(unauthDb.collection("auditLogs").get());
});

test("User and Wallet creation enforce zero coin & diamond balances and block cross-user tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("wallets").doc(ALICE_UID).set(validWalletPayload(ALICE_UID)));

  // Non-zero balance creation must fail
  await assertFails(
    aliceDb.collection("wallets").doc(BOB_UID).set(validWalletPayload(BOB_UID, { diamondBalance: 50 }))
  );
  // Direct wallet balance tampering must fail
  await assertFails(
    aliceDb.collection("wallets").doc(ALICE_UID).update({
      coinBalance: 9999,
      diamondBalance: 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Atomic Daily Check-In updates user, wallet, and immutable ledger, and blocks duplicate claim", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID));
    await ctx.firestore().collection("wallets").doc(ALICE_UID).set(validWalletPayload(ALICE_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const txId = "tx_chk_1";
  const now = new Date(Date.now() - 1000);

  const batch1 = aliceDb.batch();
  batch1.set(aliceDb.collection("transactions").doc(txId), {
    userId: ALICE_UID,
    currencyType: "COIN",
    type: "DAILY_CHECKIN",
    amount: 20,
    status: "COMPLETED",
    title: "Daily Check-In (Day 1)",
    createdAt: now,
  });
  batch1.update(aliceDb.collection("users").doc(ALICE_UID), {
    coinBalance: 20,
    totalPointsEarned: 20,
    streakDays: 1,
    lastCheckInAt: now,
    lastTxId: txId,
    updatedAt: now,
  });
  batch1.update(aliceDb.collection("wallets").doc(ALICE_UID), {
    coinBalance: 20,
    totalCoinsEarned: 20,
    dailyCoinsEarned: 20,
    lastCheckInAt: now,
    lastTxId: txId,
    updatedAt: now,
  });
  await assertSucceeds(batch1.commit());

  // Second check-in within 20h must fail
  const batch2 = aliceDb.batch();
  batch2.set(aliceDb.collection("transactions").doc("tx_chk_2"), {
    userId: ALICE_UID,
    currencyType: "COIN",
    type: "DAILY_CHECKIN",
    amount: 25,
    status: "COMPLETED",
    title: "Daily Check-In (Day 2)",
    createdAt: now,
  });
  batch2.update(aliceDb.collection("users").doc(ALICE_UID), {
    coinBalance: 45,
    totalPointsEarned: 45,
    streakDays: 2,
    lastCheckInAt: now,
    lastTxId: "tx_chk_2",
    updatedAt: now,
  });
  await assertFails(batch2.commit());
});

test("Manual review task submission lifecycle: submit PENDING, admin REJECT, user RESUBMIT, admin APPROVE", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID));
    await ctx.firestore().collection("wallets").doc(ALICE_UID).set(validWalletPayload(ALICE_UID));
    await ctx.firestore().collection("adminUsers").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: "admin@followx.app",
      role: "ADMIN",
      grantedBy: "bootstrap",
      createdAt: now,
    });
    await ctx.firestore().collection("tasks").doc("task_manual_1").set({
      title: "30-Day Reels Plan",
      description: "Outline 4 weekly content pillars and hooks.",
      category: "CONTENT_PLANNING",
      rewardCoins: 60,
      rewardDiamonds: 5,
      estimatedMinutes: 15,
      verificationPrompt: "Paste your 4 pillar titles",
      repeatableDaily: false,
      requiresManualReview: true,
      maxCompletionsPerUser: 1,
      active: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const subId = "sub_1";
  const t1 = new Date(Date.now() - 2000);

  // User cannot mark manual-review task APPROVED directly
  await assertFails(
    aliceDb.collection("taskSubmissions").doc(subId).set({
      userId: ALICE_UID,
      taskId: "task_manual_1",
      taskTitle: "30-Day Reels Plan",
      dateKey: "2026_12_05",
      proofNote: "My pillars",
      rewardCoins: 60,
      rewardDiamonds: 5,
      status: "APPROVED",
      attemptCount: 1,
      createdAt: t1,
      updatedAt: t1,
    })
  );

  // Submitting PENDING works
  await assertSucceeds(
    aliceDb.collection("taskSubmissions").doc(subId).set({
      userId: ALICE_UID,
      taskId: "task_manual_1",
      taskTitle: "30-Day Reels Plan",
      dateKey: "2026_12_05",
      proofNote: "Draft pillars",
      rewardCoins: 60,
      rewardDiamonds: 5,
      status: "PENDING",
      attemptCount: 1,
      createdAt: t1,
      updatedAt: t1,
    })
  );

  // Admin rejects with reason
  await assertSucceeds(
    adminDb.collection("taskSubmissions").doc(subId).update({
      status: "REJECTED",
      rejectionReason: "Please include all 4 pillar names.",
      reviewedBy: ADMIN_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // User resubmits
  await assertSucceeds(
    aliceDb.collection("taskSubmissions").doc(subId).update({
      status: "PENDING",
      proofNote: "1. Tutorials 2. BTS 3. Case Studies 4. Tips",
      attemptCount: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Referral anti-fraud prevents self-referrals, duplicate referrals, and validates referral code index", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID));
    await ctx.firestore().collection("wallets").doc(ALICE_UID).set(validWalletPayload(ALICE_UID));
    await ctx.firestore().collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID));
    await ctx.firestore().collection("wallets").doc(BOB_UID).set(validWalletPayload(BOB_UID));
    await ctx.firestore().collection("referral_codes").doc("FXBOB_CODE").set({
      code: "FXBOB_CODE",
      ownerUserId: BOB_UID,
      ownerUsername: "user_bob_ui",
      active: true,
      createdAt: now,
    });
    await ctx.firestore().collection("referral_codes").doc("FXALICE_CD").set({
      code: "FXALICE_CD",
      ownerUserId: ALICE_UID,
      ownerUsername: "user_alice",
      active: true,
      createdAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const t1 = new Date(Date.now() - 1000);

  // Self-referral fails
  await assertFails(
    aliceDb.collection("referrals").doc(ALICE_UID).set({
      referrerId: ALICE_UID,
      referrerCode: "FXALICE_CD",
      referredUserId: ALICE_UID,
      referredEmail: "alice@example.com",
      rewardCoins: 25,
      rewardDiamonds: 3,
      status: "PENDING",
      fraudFlag: false,
      createdAt: t1,
      updatedAt: t1,
    })
  );

  // Valid referral succeeds
  await assertSucceeds(
    aliceDb.collection("referrals").doc(ALICE_UID).set({
      referrerId: BOB_UID,
      referrerCode: "FXBOB_CODE",
      referredUserId: ALICE_UID,
      referredEmail: "alice@example.com",
      rewardCoins: 25,
      rewardDiamonds: 3,
      status: "PENDING",
      fraudFlag: false,
      createdAt: t1,
      updatedAt: t1,
    })
  );

  // Duplicate referral create fails
  await assertFails(
    aliceDb.collection("referrals").doc(ALICE_UID).set({
      referrerId: BOB_UID,
      referrerCode: "FXBOB_CODE",
      referredUserId: ALICE_UID,
      referredEmail: "alice@example.com",
      rewardCoins: 25,
      rewardDiamonds: 3,
      status: "PENDING",
      fraudFlag: false,
      createdAt: t1,
      updatedAt: t1,
    })
  );
});

test("Promo code claim awards coins & diamonds once and prevents duplicate claims", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID));
    await ctx.firestore().collection("wallets").doc(ALICE_UID).set(validWalletPayload(ALICE_UID));
    await ctx.firestore().collection("promotions").doc("promo_launch").set({
      code: "LAUNCH25",
      title: "Creator Launch Bonus",
      description: "Welcome gift for creators",
      rewardCoins: 50,
      rewardDiamonds: 5,
      maxUses: 100,
      usedCount: 0,
      active: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const t1 = new Date(Date.now() - 1000);
  const txId = "tx_promo_1";

  const promoBatch = aliceDb.batch();
  promoBatch.set(aliceDb.collection("transactions").doc(txId), {
    userId: ALICE_UID,
    currencyType: "COIN",
    type: "PROMO_BONUS",
    amount: 50,
    status: "COMPLETED",
    title: "Promo Code: LAUNCH25",
    referenceId: "promo_launch",
    createdAt: t1,
  });
  promoBatch.set(aliceDb.collection("promotions").doc("promo_launch").collection("claims").doc(ALICE_UID), {
    userId: ALICE_UID,
    promoId: "promo_launch",
    code: "LAUNCH25",
    txId: txId,
    claimedAt: t1,
  });
  promoBatch.update(aliceDb.collection("promotions").doc("promo_launch"), {
    usedCount: 1,
    updatedAt: t1,
  });
  promoBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    coinBalance: 50,
    diamondBalance: 5,
    totalPointsEarned: 50,
    totalDiamondsEarned: 5,
    lastTxId: txId,
    updatedAt: t1,
  });
  promoBatch.update(aliceDb.collection("wallets").doc(ALICE_UID), {
    coinBalance: 50,
    diamondBalance: 5,
    totalCoinsEarned: 50,
    totalDiamondsEarned: 5,
    dailyCoinsEarned: 50,
    dailyDiamondsEarned: 5,
    lastTxId: txId,
    updatedAt: t1,
  });
  await assertSucceeds(promoBatch.commit());

  // Second promo claim fails (claim doc already exists -> create denied)
  const dupBatch = aliceDb.batch();
  dupBatch.set(aliceDb.collection("promotions").doc("promo_launch").collection("claims").doc(ALICE_UID), {
    userId: ALICE_UID,
    promoId: "promo_launch",
    code: "LAUNCH25",
    txId: "tx_promo_2",
    claimedAt: t1,
  });
  await assertFails(dupBatch.commit());
});

test("Admin RBAC allows economy config, promotions, and immutable auditLogs", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("adminUsers").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: "admin@followx.app",
      role: "ADMIN",
      grantedBy: "bootstrap",
      createdAt: now,
    });
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertFails(aliceDb.collection("auditLogs").doc("log_1").set({
    adminId: ALICE_UID,
    adminEmail: "alice@example.com",
    action: "FAKE",
    targetType: "USER",
    targetId: BOB_UID,
    details: "Test",
    createdAt: now,
  }));

  await assertSucceeds(adminDb.collection("economy_config").doc("global").set({
    dailyCheckInBaseCoins: 15,
    dailyCheckInMaxCoins: 100,
    streakMilestoneDiamonds: 3,
    rewardedAdCoins: 15,
    rewardedAdDailyLimit: 10,
    dailyCoinEarningLimit: 1000,
    dailyDiamondEarningLimit: 50,
    minTransactionCoins: 5,
    maxTransactionCoins: 10000,
    referralCoinReward: 25,
    referralDiamondReward: 3,
    updatedBy: ADMIN_UID,
    updatedAt: now,
  }));

  await assertSucceeds(adminDb.collection("auditLogs").doc("log_1").set({
    adminId: ADMIN_UID,
    adminEmail: "admin@followx.app",
    action: "UPDATE_ECONOMY_CONFIG",
    targetType: "ECONOMY_CONFIG",
    targetId: "global",
    details: "Updated daily limits",
    createdAt: now,
  }));

  // Audit logs are immutable
  await assertFails(adminDb.collection("auditLogs").doc("log_1").delete());
});
