import { initializeApp } from "firebase-admin/app";
import { FieldValue, Timestamp, getFirestore } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";

const DATABASE_ID = "ai-studio-android-followx-f833303f-07c0-443d-8219-01fef03d2e2a";
const BOOTSTRAP_ADMIN_EMAIL = "shoaibsheikh5053@gmail.com";

const app = initializeApp();
const db = getFirestore(app, DATABASE_ID);

const META_APP_ID = defineSecret("META_APP_ID");
const META_APP_SECRET = defineSecret("META_APP_SECRET");

const DAILY_CHECKIN_COOLDOWN_MS = 20 * 60 * 60 * 1000;
const AD_REWARD_COOLDOWN_MS = 5 * 60 * 1000;

interface EconomyConfig {
  dailyCheckInBaseCoins: number;
  dailyCheckInMaxCoins: number;
  streakMilestoneDiamonds: number;
  rewardedAdCoins: number;
  rewardedAdDailyLimit: number;
  dailyCoinEarningLimit: number;
  dailyDiamondEarningLimit: number;
  minTransactionCoins: number;
  maxTransactionCoins: number;
  referralCoinReward: number;
  referralDiamondReward: number;
}

const DEFAULT_CONFIG: EconomyConfig = {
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
};

function todayKey(): string {
  return new Date().toISOString().slice(0, 10).replace(/-/g, "_");
}

function requireAuth(auth: { uid?: string; token?: Record<string, unknown> } | undefined): string {
  if (!auth?.uid) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  return auth.uid;
}

async function requireAdmin(
  auth: { uid?: string; token?: Record<string, unknown> } | undefined
): Promise<{ uid: string; email: string }> {
  const uid = requireAuth(auth);
  const token = auth?.token ?? {};
  const emailVerified = token.email_verified === true;
  const email = typeof token.email === "string" ? token.email : "";

  if (emailVerified && email === BOOTSTRAP_ADMIN_EMAIL) {
    return { uid, email };
  }

  const [adminUserDoc, legacyAdminDoc] = await Promise.all([
    db.collection("adminUsers").doc(uid).get(),
    db.collection("admins").doc(uid).get(),
  ]);
  if (!adminUserDoc.exists && !legacyAdminDoc.exists) {
    throw new HttpsError("permission-denied", "Admin privileges required.");
  }
  return { uid, email: email || "admin@followx.app" };
}

function assertValidId(value: unknown, field: string): string {
  if (typeof value !== "string" || !/^[a-zA-Z0-9_-]{1,128}$/.test(value)) {
    throw new HttpsError("invalid-argument", `Invalid ${field}.`);
  }
  return value;
}

function assertNonEmptyString(value: unknown, field: string, min = 1, max = 300): string {
  if (typeof value !== "string") {
    throw new HttpsError("invalid-argument", `${field} must be a string.`);
  }
  const trimmed = value.trim();
  if (trimmed.length < min || trimmed.length > max) {
    throw new HttpsError("invalid-argument", `${field} must be between ${min} and ${max} characters.`);
  }
  return trimmed;
}

async function getEconomyConfig(): Promise<EconomyConfig> {
  const snap = await db.collection("economy_config").doc("global").get();
  if (!snap.exists) return DEFAULT_CONFIG;
  const d = snap.data()!;
  return {
    dailyCheckInBaseCoins: Number(d.dailyCheckInBaseCoins ?? DEFAULT_CONFIG.dailyCheckInBaseCoins),
    dailyCheckInMaxCoins: Number(d.dailyCheckInMaxCoins ?? DEFAULT_CONFIG.dailyCheckInMaxCoins),
    streakMilestoneDiamonds: Number(d.streakMilestoneDiamonds ?? DEFAULT_CONFIG.streakMilestoneDiamonds),
    rewardedAdCoins: Number(d.rewardedAdCoins ?? DEFAULT_CONFIG.rewardedAdCoins),
    rewardedAdDailyLimit: Number(d.rewardedAdDailyLimit ?? DEFAULT_CONFIG.rewardedAdDailyLimit),
    dailyCoinEarningLimit: Number(d.dailyCoinEarningLimit ?? DEFAULT_CONFIG.dailyCoinEarningLimit),
    dailyDiamondEarningLimit: Number(d.dailyDiamondEarningLimit ?? DEFAULT_CONFIG.dailyDiamondEarningLimit),
    minTransactionCoins: Number(d.minTransactionCoins ?? DEFAULT_CONFIG.minTransactionCoins),
    maxTransactionCoins: Number(d.maxTransactionCoins ?? DEFAULT_CONFIG.maxTransactionCoins),
    referralCoinReward: Number(d.referralCoinReward ?? DEFAULT_CONFIG.referralCoinReward),
    referralDiamondReward: Number(d.referralDiamondReward ?? DEFAULT_CONFIG.referralDiamondReward),
  };
}

async function flagSuspicious(
  userId: string,
  userEmail: string,
  reason: string,
  severity: "LOW" | "MEDIUM" | "HIGH",
  details: string
) {
  const alertRef = db.collection("suspicious_activities").doc();
  await Promise.all([
    alertRef.set({
      userId,
      userEmail: userEmail || "unknown",
      reason,
      severity,
      status: "OPEN",
      details: details.slice(0, 500),
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    }),
    db.collection("users").doc(userId).set(
      { flaggedSuspicious: true, updatedAt: FieldValue.serverTimestamp() },
      { merge: true }
    ),
  ]);
}

async function writeAuditLog(
  adminId: string,
  adminEmail: string,
  action: string,
  targetType: string,
  targetId: string,
  details: string
) {
  await db.collection("auditLogs").doc().set({
    adminId,
    adminEmail,
    action,
    targetType,
    targetId,
    details: details.slice(0, 400),
    createdAt: FieldValue.serverTimestamp(),
  });
}

function getDailyEarned(wallet: Record<string, unknown> | undefined): { coins: number; diamonds: number; dayKey: string } {
  const today = todayKey();
  if (!wallet || wallet.lastEarnedDayKey !== today) {
    return { coins: 0, diamonds: 0, dayKey: today };
  }
  return {
    coins: Number(wallet.dailyCoinsEarned ?? 0),
    diamonds: Number(wallet.dailyDiamondsEarned ?? 0),
    dayKey: today,
  };
}

export const claimDailyCheckIn = onCall(async (request) => {
  const uid = requireAuth(request.auth);
  const config = await getEconomyConfig();
  const userRef = db.collection("users").doc(uid);
  const walletRef = db.collection("wallets").doc(uid);

  return db.runTransaction(async (tx) => {
    const [userSnap, walletSnap] = await Promise.all([tx.get(userRef), tx.get(walletRef)]);
    if (!userSnap.exists) throw new HttpsError("not-found", "User profile not found.");
    const user = userSnap.data()!;
    if (user.suspended === true) throw new HttpsError("permission-denied", "Account is suspended.");

    const nowMs = Date.now();
    const lastCheckIn = user.lastCheckInAt instanceof Timestamp ? user.lastCheckInAt.toMillis() : 0;
    if (lastCheckIn > 0 && nowMs - lastCheckIn < DAILY_CHECKIN_COOLDOWN_MS) {
      throw new HttpsError("failed-precondition", "Daily check-in already claimed for today.");
    }

    const daily = getDailyEarned(walletSnap.data());
    const prevStreak = Number(user.streakDays ?? 0);
    const within48h = lastCheckIn > 0 && nowMs - lastCheckIn <= 48 * 60 * 60 * 1000;
    const nextStreak = within48h ? Math.min(prevStreak + 1, 3650) : 1;
    const coinReward = Math.min(
      config.dailyCheckInBaseCoins + Math.min(nextStreak - 1, 6) * 10,
      config.dailyCheckInMaxCoins
    );
    const diamondReward = nextStreak % 7 === 0 ? config.streakMilestoneDiamonds : 1;

    if (daily.coins + coinReward > config.dailyCoinEarningLimit) {
      throw new HttpsError("resource-exhausted", "Daily coin earning limit reached.");
    }

    const txRef = db.collection("transactions").doc();
    tx.set(txRef, {
      userId: uid,
      currencyType: "COIN",
      type: "DAILY_CHECKIN",
      amount: coinReward,
      status: "COMPLETED",
      title: `Day ${nextStreak} Daily Check-In`,
      createdAt: FieldValue.serverTimestamp(),
    });

    if (diamondReward > 0) {
      const diamondTxRef = db.collection("transactions").doc();
      tx.set(diamondTxRef, {
        userId: uid,
        currencyType: "DIAMOND",
        type: "DIAMOND_BONUS",
        amount: diamondReward,
        status: "COMPLETED",
        title: nextStreak % 7 === 0 ? `Day ${nextStreak} Streak Milestone Bonus` : "Daily Check-In Diamond",
        createdAt: FieldValue.serverTimestamp(),
      });
    }

    tx.update(userRef, {
      coinBalance: FieldValue.increment(coinReward),
      diamondBalance: FieldValue.increment(diamondReward),
      totalPointsEarned: FieldValue.increment(coinReward),
      totalDiamondsEarned: FieldValue.increment(diamondReward),
      streakDays: nextStreak,
      lastCheckInAt: FieldValue.serverTimestamp(),
      lastTxId: txRef.id,
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.set(
      walletRef,
      {
        userId: uid,
        coinBalance: Number(walletSnap.data()?.coinBalance ?? user.coinBalance ?? 0) + coinReward,
        diamondBalance: Number(walletSnap.data()?.diamondBalance ?? user.diamondBalance ?? 0) + diamondReward,
        totalCoinsEarned: Number(walletSnap.data()?.totalCoinsEarned ?? user.totalPointsEarned ?? 0) + coinReward,
        totalDiamondsEarned: Number(walletSnap.data()?.totalDiamondsEarned ?? user.totalDiamondsEarned ?? 0) + diamondReward,
        totalCoinsSpent: Number(walletSnap.data()?.totalCoinsSpent ?? 0),
        totalDiamondsSpent: Number(walletSnap.data()?.totalDiamondsSpent ?? 0),
        dailyCoinsEarned: daily.coins + coinReward,
        dailyDiamondsEarned: daily.diamonds + diamondReward,
        lastEarnedDayKey: daily.dayKey,
        lastCheckInAt: FieldValue.serverTimestamp(),
        adRewardsToday: Number(walletSnap.data()?.adRewardsToday ?? user.adRewardsToday ?? 0),
        lastTxId: txRef.id,
        createdAt: walletSnap.data()?.createdAt ?? FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    return { coinReward, diamondReward, streakDays: nextStreak, txId: txRef.id };
  });
});

export const submitTaskVerification = onCall(async (request) => {
  const uid = requireAuth(request.auth);
  const taskId = assertValidId(request.data?.taskId, "taskId");
  const proofNote = assertNonEmptyString(request.data?.proofNote, "proofNote", 3, 500);
  const config = await getEconomyConfig();

  const userRef = db.collection("users").doc(uid);
  const walletRef = db.collection("wallets").doc(uid);
  const taskRef = db.collection("tasks").doc(taskId);
  const dateKey = todayKey();

  return db.runTransaction(async (tx) => {
    const [userSnap, walletSnap, taskSnap] = await Promise.all([tx.get(userRef), tx.get(walletRef), tx.get(taskRef)]);
    if (!userSnap.exists) throw new HttpsError("not-found", "User profile not found.");
    if (!taskSnap.exists) throw new HttpsError("not-found", "Task not found.");

    const user = userSnap.data()!;
    const task = taskSnap.data()!;
    if (user.suspended === true) throw new HttpsError("permission-denied", "Account is suspended.");
    if (task.active !== true) throw new HttpsError("failed-precondition", "Task is inactive.");
    if (task.expiresAt instanceof Timestamp && task.expiresAt.toMillis() < Date.now()) {
      throw new HttpsError("failed-precondition", "Task has expired.");
    }

    const rewardCoins = Number(task.rewardCoins ?? 0);
    const rewardDiamonds = Number(task.rewardDiamonds ?? 0);
    const submissionId = task.repeatableDaily === true ? `${uid}_${taskId}_${dateKey}` : `${uid}_${taskId}`;
    const subRef = db.collection("taskSubmissions").doc(submissionId);
    const subSnap = await tx.get(subRef);

    if (subSnap.exists) {
      const existingStatus = subSnap.data()!.status;
      if (existingStatus !== "REJECTED") {
        throw new HttpsError("already-exists", `Task submission already ${existingStatus}.`);
      }
      tx.update(subRef, {
        proofNote,
        status: "PENDING",
        attemptCount: FieldValue.increment(1),
        updatedAt: FieldValue.serverTimestamp(),
      });
      return { status: "PENDING", submissionId, rewardCoins: 0, rewardDiamonds: 0 };
    }

    if (task.requiresManualReview === true) {
      tx.set(subRef, {
        userId: uid,
        userEmail: user.email ?? "",
        username: user.username ?? "",
        taskId,
        taskTitle: String(task.title ?? "Task").slice(0, 120),
        dateKey,
        proofNote,
        rewardCoins,
        rewardDiamonds,
        status: "PENDING",
        attemptCount: 1,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
      return { status: "PENDING", submissionId, rewardCoins: 0, rewardDiamonds: 0 };
    }

    const daily = getDailyEarned(walletSnap.data());
    if (daily.coins + rewardCoins > config.dailyCoinEarningLimit) {
      throw new HttpsError("resource-exhausted", "Daily coin earning limit reached.");
    }

    const txRef = db.collection("transactions").doc();
    tx.set(txRef, {
      userId: uid,
      currencyType: "COIN",
      type: "TASK_REWARD",
      amount: rewardCoins,
      status: "COMPLETED",
      title: `Completed: ${String(task.title ?? "Creator Task").slice(0, 100)}`,
      referenceId: taskId,
      completionKey: submissionId,
      createdAt: FieldValue.serverTimestamp(),
    });

    if (rewardDiamonds > 0) {
      tx.set(db.collection("transactions").doc(), {
        userId: uid,
        currencyType: "DIAMOND",
        type: "DIAMOND_BONUS",
        amount: rewardDiamonds,
        status: "COMPLETED",
        title: `Task Diamond Bonus: ${String(task.title ?? "Task").slice(0, 80)}`,
        referenceId: taskId,
        createdAt: FieldValue.serverTimestamp(),
      });
    }

    tx.set(subRef, {
      userId: uid,
      userEmail: user.email ?? "",
      username: user.username ?? "",
      taskId,
      taskTitle: String(task.title ?? "Task").slice(0, 120),
      dateKey,
      proofNote,
      rewardCoins,
      rewardDiamonds,
      status: "APPROVED",
      attemptCount: 1,
      txId: txRef.id,
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.update(userRef, {
      coinBalance: FieldValue.increment(rewardCoins),
      diamondBalance: FieldValue.increment(rewardDiamonds),
      totalPointsEarned: FieldValue.increment(rewardCoins),
      totalDiamondsEarned: FieldValue.increment(rewardDiamonds),
      lastTxId: txRef.id,
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.set(
      walletRef,
      {
        userId: uid,
        coinBalance: Number(walletSnap.data()?.coinBalance ?? user.coinBalance ?? 0) + rewardCoins,
        diamondBalance: Number(walletSnap.data()?.diamondBalance ?? user.diamondBalance ?? 0) + rewardDiamonds,
        totalCoinsEarned: Number(walletSnap.data()?.totalCoinsEarned ?? user.totalPointsEarned ?? 0) + rewardCoins,
        totalDiamondsEarned: Number(walletSnap.data()?.totalDiamondsEarned ?? user.totalDiamondsEarned ?? 0) + rewardDiamonds,
        dailyCoinsEarned: daily.coins + rewardCoins,
        dailyDiamondsEarned: daily.diamonds + rewardDiamonds,
        lastEarnedDayKey: daily.dayKey,
        lastTxId: txRef.id,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    return { status: "APPROVED", submissionId, rewardCoins, rewardDiamonds, txId: txRef.id };
  });
});

export const reviewTaskSubmission = onCall(async (request) => {
  const admin = await requireAdmin(request.auth);
  const submissionId = assertValidId(request.data?.submissionId, "submissionId");
  const approve = Boolean(request.data?.approve);
  const rejectionReason = approve ? "" : assertNonEmptyString(request.data?.rejectionReason ?? "Needs clearer proof", "rejectionReason", 3, 250);

  const subRef = db.collection("taskSubmissions").doc(submissionId);
  const result = await db.runTransaction(async (tx) => {
    const subSnap = await tx.get(subRef);
    if (!subSnap.exists) throw new HttpsError("not-found", "Submission not found.");
    const sub = subSnap.data()!;
    if (sub.status !== "PENDING") throw new HttpsError("failed-precondition", "Submission already reviewed.");

    if (!approve) {
      tx.update(subRef, {
        status: "REJECTED",
        rejectionReason,
        reviewedBy: admin.uid,
        reviewedAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
      return { status: "REJECTED" };
    }

    const userRef = db.collection("users").doc(sub.userId);
    const walletRef = db.collection("wallets").doc(sub.userId);
    const [userSnap, walletSnap] = await Promise.all([tx.get(userRef), tx.get(walletRef)]);
    if (!userSnap.exists) throw new HttpsError("not-found", "User not found.");

    const coins = Number(sub.rewardCoins ?? 0);
    const diamonds = Number(sub.rewardDiamonds ?? 0);
    const txRef = db.collection("transactions").doc();

    tx.set(txRef, {
      userId: sub.userId,
      currencyType: "COIN",
      type: "TASK_REWARD",
      amount: coins,
      status: "APPROVED",
      title: `Approved: ${String(sub.taskTitle ?? "Task").slice(0, 100)}`,
      referenceId: sub.taskId,
      completionKey: submissionId,
      createdAt: FieldValue.serverTimestamp(),
    });

    if (diamonds > 0) {
      tx.set(db.collection("transactions").doc(), {
        userId: sub.userId,
        currencyType: "DIAMOND",
        type: "DIAMOND_BONUS",
        amount: diamonds,
        status: "APPROVED",
        title: `Approved Task Diamonds: ${String(sub.taskTitle ?? "Task").slice(0, 80)}`,
        referenceId: sub.taskId,
        createdAt: FieldValue.serverTimestamp(),
      });
    }

    tx.update(subRef, {
      status: "APPROVED",
      txId: txRef.id,
      reviewedBy: admin.uid,
      reviewedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.update(userRef, {
      coinBalance: FieldValue.increment(coins),
      diamondBalance: FieldValue.increment(diamonds),
      totalPointsEarned: FieldValue.increment(coins),
      totalDiamondsEarned: FieldValue.increment(diamonds),
      lastTxId: txRef.id,
      updatedAt: FieldValue.serverTimestamp(),
    });

    const daily = getDailyEarned(walletSnap.data());
    tx.set(
      walletRef,
      {
        userId: sub.userId,
        coinBalance: FieldValue.increment(coins),
        diamondBalance: FieldValue.increment(diamonds),
        totalCoinsEarned: FieldValue.increment(coins),
        totalDiamondsEarned: FieldValue.increment(diamonds),
        dailyCoinsEarned: daily.coins + coins,
        dailyDiamondsEarned: daily.diamonds + diamonds,
        lastEarnedDayKey: daily.dayKey,
        lastTxId: txRef.id,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    return { status: "APPROVED", coins, diamonds };
  });

  await writeAuditLog(
    admin.uid,
    admin.email,
    approve ? "APPROVE_TASK_SUBMISSION" : "REJECT_TASK_SUBMISSION",
    "TASK_SUBMISSION",
    submissionId,
    approve ? "Approved submission and credited wallet" : `Rejected: ${rejectionReason}`
  );

  return result;
});

export const claimRewardedAdBonus = onCall(async (request) => {
  const uid = requireAuth(request.auth);
  const config = await getEconomyConfig();
  const userRef = db.collection("users").doc(uid);
  const walletRef = db.collection("wallets").doc(uid);

  const result = await db.runTransaction(async (tx) => {
    const [userSnap, walletSnap] = await Promise.all([tx.get(userRef), tx.get(walletRef)]);
    if (!userSnap.exists) throw new HttpsError("not-found", "User profile not found.");
    const user = userSnap.data()!;
    if (user.suspended === true) throw new HttpsError("permission-denied", "Account is suspended.");

    const now = new Date();
    const lastAdAt = user.lastAdRewardAt instanceof Timestamp ? user.lastAdRewardAt.toDate() : null;
    if (lastAdAt && now.getTime() - lastAdAt.getTime() < AD_REWARD_COOLDOWN_MS) {
      return { cooldownViolation: true as const, email: String(user.email ?? "") };
    }

    const sameDay = lastAdAt !== null && lastAdAt.toISOString().slice(0, 10) === now.toISOString().slice(0, 10);
    const currentDailyCount = sameDay ? Number(user.adRewardsToday ?? 0) : 0;
    if (currentDailyCount >= config.rewardedAdDailyLimit) {
      throw new HttpsError("resource-exhausted", "Daily rewarded ad limit reached.");
    }

    const daily = getDailyEarned(walletSnap.data());
    if (daily.coins + config.rewardedAdCoins > config.dailyCoinEarningLimit) {
      throw new HttpsError("resource-exhausted", "Daily coin earning limit reached.");
    }

    const txRef = db.collection("transactions").doc();
    tx.set(txRef, {
      userId: uid,
      currencyType: "COIN",
      type: "AD_REWARD",
      amount: config.rewardedAdCoins,
      status: "COMPLETED",
      title: "Supported Rewarded Ad Bonus",
      createdAt: FieldValue.serverTimestamp(),
    });

    tx.update(userRef, {
      coinBalance: FieldValue.increment(config.rewardedAdCoins),
      totalPointsEarned: FieldValue.increment(config.rewardedAdCoins),
      adRewardsToday: currentDailyCount + 1,
      lastAdRewardAt: FieldValue.serverTimestamp(),
      lastTxId: txRef.id,
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.set(
      walletRef,
      {
        userId: uid,
        coinBalance: FieldValue.increment(config.rewardedAdCoins),
        totalCoinsEarned: FieldValue.increment(config.rewardedAdCoins),
        dailyCoinsEarned: daily.coins + config.rewardedAdCoins,
        lastEarnedDayKey: daily.dayKey,
        adRewardsToday: currentDailyCount + 1,
        lastAdRewardAt: FieldValue.serverTimestamp(),
        lastTxId: txRef.id,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    return {
      cooldownViolation: false as const,
      rewardCoins: config.rewardedAdCoins,
      adRewardsToday: currentDailyCount + 1,
      txId: txRef.id,
    };
  });

  if (result.cooldownViolation) {
    await flagSuspicious(
      uid,
      result.email,
      "Rapid Rewarded Ad Request",
      "MEDIUM",
      "User invoked claimRewardedAdBonus before 5-minute cooldown elapsed."
    );
    throw new HttpsError("failed-precondition", "Please wait 5 minutes between rewarded ads.");
  }

  return result;
});

export const applyReferralCode = onCall(async (request) => {
  const uid = requireAuth(request.auth);
  const code = assertNonEmptyString(request.data?.referralCode, "referralCode", 6, 16).toUpperCase();
  const config = await getEconomyConfig();

  const codeSnap = await db.collection("referral_codes").doc(code).get();
  if (!codeSnap.exists || codeSnap.data()?.active !== true) {
    throw new HttpsError("not-found", "Referral code does not exist.");
  }
  const referrerId = String(codeSnap.data()!.ownerUserId);
  if (referrerId === uid) {
    throw new HttpsError("invalid-argument", "Self-referrals are prohibited.");
  }

  const userRef = db.collection("users").doc(uid);
  const userWalletRef = db.collection("wallets").doc(uid);
  const referrerRef = db.collection("users").doc(referrerId);
  const referrerWalletRef = db.collection("wallets").doc(referrerId);
  const referralRef = db.collection("referrals").doc(uid);

  return db.runTransaction(async (tx) => {
    const [userSnap, refSnap, existingReferral] = await Promise.all([
      tx.get(userRef),
      tx.get(referrerRef),
      tx.get(referralRef),
    ]);
    if (!userSnap.exists || !refSnap.exists) throw new HttpsError("not-found", "User account not found.");
    if (existingReferral.exists || userSnap.data()!.referredByCode) {
      throw new HttpsError("already-exists", "A referral code has already been applied.");
    }
    const user = userSnap.data()!;
    const referrer = refSnap.data()!;
    if (user.suspended === true || referrer.suspended === true) {
      throw new HttpsError("permission-denied", "Account eligibility check failed.");
    }

    const userTxRef = db.collection("transactions").doc();
    const referrerTxRef = db.collection("transactions").doc();

    tx.set(referralRef, {
      referrerId,
      referrerCode: code,
      referredUserId: uid,
      referredEmail: String(user.email ?? ""),
      rewardCoins: config.referralCoinReward,
      rewardDiamonds: config.referralDiamondReward,
      status: "COMPLETED",
      fraudFlag: false,
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.set(userTxRef, {
      userId: uid,
      currencyType: "COIN",
      type: "REFERRAL_BONUS",
      amount: config.referralCoinReward,
      status: "COMPLETED",
      title: `Referral Welcome Bonus (${code})`,
      referenceId: referrerId,
      createdAt: FieldValue.serverTimestamp(),
    });

    tx.set(referrerTxRef, {
      userId: referrerId,
      currencyType: "COIN",
      type: "REFERRAL_BONUS",
      amount: config.referralCoinReward,
      status: "COMPLETED",
      title: `Invited Creator Bonus (@${user.username ?? uid})`,
      referenceId: uid,
      createdAt: FieldValue.serverTimestamp(),
    });

    if (config.referralDiamondReward > 0) {
      tx.set(db.collection("transactions").doc(), {
        userId: uid,
        currencyType: "DIAMOND",
        type: "DIAMOND_BONUS",
        amount: config.referralDiamondReward,
        status: "COMPLETED",
        title: `Referral Welcome Diamonds (${code})`,
        referenceId: referrerId,
        createdAt: FieldValue.serverTimestamp(),
      });
      tx.set(db.collection("transactions").doc(), {
        userId: referrerId,
        currencyType: "DIAMOND",
        type: "DIAMOND_BONUS",
        amount: config.referralDiamondReward,
        status: "COMPLETED",
        title: `Invited Creator Diamonds (@${user.username ?? uid})`,
        referenceId: uid,
        createdAt: FieldValue.serverTimestamp(),
      });
    }

    tx.update(userRef, {
      referredByCode: code,
      coinBalance: FieldValue.increment(config.referralCoinReward),
      diamondBalance: FieldValue.increment(config.referralDiamondReward),
      totalPointsEarned: FieldValue.increment(config.referralCoinReward),
      totalDiamondsEarned: FieldValue.increment(config.referralDiamondReward),
      lastTxId: userTxRef.id,
      updatedAt: FieldValue.serverTimestamp(),
    });
    tx.set(
      userWalletRef,
      {
        userId: uid,
        coinBalance: FieldValue.increment(config.referralCoinReward),
        diamondBalance: FieldValue.increment(config.referralDiamondReward),
        totalCoinsEarned: FieldValue.increment(config.referralCoinReward),
        totalDiamondsEarned: FieldValue.increment(config.referralDiamondReward),
        lastTxId: userTxRef.id,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    tx.update(referrerRef, {
      referralCount: FieldValue.increment(1),
      coinBalance: FieldValue.increment(config.referralCoinReward),
      diamondBalance: FieldValue.increment(config.referralDiamondReward),
      totalPointsEarned: FieldValue.increment(config.referralCoinReward),
      totalDiamondsEarned: FieldValue.increment(config.referralDiamondReward),
      lastTxId: referrerTxRef.id,
      updatedAt: FieldValue.serverTimestamp(),
    });
    tx.set(
      referrerWalletRef,
      {
        userId: referrerId,
        coinBalance: FieldValue.increment(config.referralCoinReward),
        diamondBalance: FieldValue.increment(config.referralDiamondReward),
        totalCoinsEarned: FieldValue.increment(config.referralCoinReward),
        totalDiamondsEarned: FieldValue.increment(config.referralDiamondReward),
        lastTxId: referrerTxRef.id,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    return { rewardCoins: config.referralCoinReward, rewardDiamonds: config.referralDiamondReward };
  });
});

export const claimPromotionCode = onCall(async (request) => {
  const uid = requireAuth(request.auth);
  const code = assertNonEmptyString(request.data?.code, "code", 4, 24).toUpperCase();

  const promoSnap = await db.collection("promotions").where("code", "==", code).limit(1).get();
  if (promoSnap.empty) throw new HttpsError("not-found", "Promo code not found.");
  const promoDoc = promoSnap.docs[0];

  const userRef = db.collection("users").doc(uid);
  const walletRef = db.collection("wallets").doc(uid);
  const claimRef = promoDoc.ref.collection("claims").doc(uid);

  return db.runTransaction(async (tx) => {
    const [freshPromo, userSnap, claimSnap] = await Promise.all([
      tx.get(promoDoc.ref),
      tx.get(userRef),
      tx.get(claimRef),
    ]);
    if (!userSnap.exists) throw new HttpsError("not-found", "User profile not found.");
    if (claimSnap.exists) throw new HttpsError("already-exists", "Promo code already claimed.");

    const promo = freshPromo.data()!;
    if (promo.active !== true) throw new HttpsError("failed-precondition", "Promo code is inactive.");
    if (promo.expiresAt instanceof Timestamp && promo.expiresAt.toMillis() < Date.now()) {
      throw new HttpsError("failed-precondition", "Promo code has expired.");
    }
    if (Number(promo.usedCount ?? 0) >= Number(promo.maxUses ?? 0)) {
      throw new HttpsError("resource-exhausted", "Promo code redemption limit reached.");
    }

    const coins = Number(promo.rewardCoins ?? 0);
    const diamonds = Number(promo.rewardDiamonds ?? 0);
    const txRef = db.collection("transactions").doc();

    tx.set(txRef, {
      userId: uid,
      currencyType: coins > 0 ? "COIN" : "DIAMOND",
      type: "PROMO_BONUS",
      amount: coins > 0 ? coins : diamonds,
      status: "COMPLETED",
      title: `Promo Code: ${code}`,
      referenceId: promoDoc.id,
      createdAt: FieldValue.serverTimestamp(),
    });

    if (coins > 0 && diamonds > 0) {
      tx.set(db.collection("transactions").doc(), {
        userId: uid,
        currencyType: "DIAMOND",
        type: "DIAMOND_BONUS",
        amount: diamonds,
        status: "COMPLETED",
        title: `Promo Diamonds: ${code}`,
        referenceId: promoDoc.id,
        createdAt: FieldValue.serverTimestamp(),
      });
    }

    tx.set(claimRef, {
      userId: uid,
      promoId: promoDoc.id,
      code,
      txId: txRef.id,
      claimedAt: FieldValue.serverTimestamp(),
    });

    tx.update(promoDoc.ref, {
      usedCount: FieldValue.increment(1),
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.update(userRef, {
      coinBalance: FieldValue.increment(coins),
      diamondBalance: FieldValue.increment(diamonds),
      totalPointsEarned: FieldValue.increment(coins),
      totalDiamondsEarned: FieldValue.increment(diamonds),
      lastTxId: txRef.id,
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.set(
      walletRef,
      {
        userId: uid,
        coinBalance: FieldValue.increment(coins),
        diamondBalance: FieldValue.increment(diamonds),
        totalCoinsEarned: FieldValue.increment(coins),
        totalDiamondsEarned: FieldValue.increment(diamonds),
        lastTxId: txRef.id,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    return { rewardCoins: coins, rewardDiamonds: diamonds };
  });
});

export const redeemReward = onCall(async (request) => {
  const uid = requireAuth(request.auth);
  const rewardId = assertValidId(request.data?.rewardId, "rewardId");

  const userRef = db.collection("users").doc(uid);
  const walletRef = db.collection("wallets").doc(uid);
  const rewardRef = db.collection("rewards").doc(rewardId);

  return db.runTransaction(async (tx) => {
    const [userSnap, walletSnap, rewardSnap] = await Promise.all([
      tx.get(userRef),
      tx.get(walletRef),
      tx.get(rewardRef),
    ]);
    if (!userSnap.exists) throw new HttpsError("not-found", "User profile not found.");
    if (!rewardSnap.exists) throw new HttpsError("not-found", "Reward not found.");

    const user = userSnap.data()!;
    const reward = rewardSnap.data()!;
    if (user.suspended === true) throw new HttpsError("permission-denied", "Account is suspended.");
    if (reward.active !== true) throw new HttpsError("failed-precondition", "Reward is currently unavailable.");

    const stock = Number(reward.stockCount ?? 0);
    const costCoins = Number(reward.costCoins ?? 0);
    const costDiamonds = Number(reward.costDiamonds ?? 0);
    const coinBalance = Number(walletSnap.data()?.coinBalance ?? user.coinBalance ?? 0);
    const diamondBalance = Number(walletSnap.data()?.diamondBalance ?? user.diamondBalance ?? 0);

    if (stock <= 0) throw new HttpsError("resource-exhausted", "Reward is out of stock.");
    if (coinBalance < costCoins) throw new HttpsError("failed-precondition", "Insufficient coin balance.");
    if (diamondBalance < costDiamonds) throw new HttpsError("failed-precondition", "Insufficient diamond balance.");

    const txRef = db.collection("transactions").doc();
    const redemptionRef = db.collection("redemptions").doc();

    tx.set(txRef, {
      userId: uid,
      currencyType: costCoins > 0 ? "COIN" : "DIAMOND",
      type: "REWARD_REDEMPTION",
      amount: costCoins > 0 ? -costCoins : -costDiamonds,
      status: "COMPLETED",
      title: `Redeemed: ${String(reward.title ?? "Reward").slice(0, 100)}`,
      referenceId: rewardId,
      completionKey: redemptionRef.id,
      createdAt: FieldValue.serverTimestamp(),
    });

    if (costCoins > 0 && costDiamonds > 0) {
      tx.set(db.collection("transactions").doc(), {
        userId: uid,
        currencyType: "DIAMOND",
        type: "REWARD_REDEMPTION",
        amount: -costDiamonds,
        status: "COMPLETED",
        title: `Redeemed Diamonds: ${String(reward.title ?? "Reward").slice(0, 80)}`,
        referenceId: rewardId,
        completionKey: redemptionRef.id,
        createdAt: FieldValue.serverTimestamp(),
      });
    }

    tx.set(redemptionRef, {
      userId: uid,
      rewardId,
      rewardTitle: String(reward.title ?? "Reward").slice(0, 120),
      txId: txRef.id,
      costCoins,
      costDiamonds,
      status: "PENDING",
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.update(rewardRef, {
      stockCount: FieldValue.increment(-1),
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.update(userRef, {
      coinBalance: FieldValue.increment(-costCoins),
      diamondBalance: FieldValue.increment(-costDiamonds),
      lastTxId: txRef.id,
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.set(
      walletRef,
      {
        userId: uid,
        coinBalance: FieldValue.increment(-costCoins),
        diamondBalance: FieldValue.increment(-costDiamonds),
        totalCoinsSpent: FieldValue.increment(costCoins),
        totalDiamondsSpent: FieldValue.increment(costDiamonds),
        lastTxId: txRef.id,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    return { redemptionId: redemptionRef.id, txId: txRef.id, costCoins, costDiamonds };
  });
});

export const adminAdjustWallet = onCall(async (request) => {
  const admin = await requireAdmin(request.auth);
  const targetUserId = assertValidId(request.data?.userId, "userId");
  const coinDelta = Number(request.data?.coinDelta ?? 0);
  const diamondDelta = Number(request.data?.diamondDelta ?? 0);
  const reason = assertNonEmptyString(request.data?.reason ?? "Admin Wallet Adjustment", "reason", 2, 140);

  if (!Number.isInteger(coinDelta) || !Number.isInteger(diamondDelta) || (coinDelta === 0 && diamondDelta === 0)) {
    throw new HttpsError("invalid-argument", "Provide non-zero integer coinDelta or diamondDelta.");
  }

  const userRef = db.collection("users").doc(targetUserId);
  const walletRef = db.collection("wallets").doc(targetUserId);

  const outcome = await db.runTransaction(async (tx) => {
    const [userSnap, walletSnap] = await Promise.all([tx.get(userRef), tx.get(walletRef)]);
    if (!userSnap.exists) throw new HttpsError("not-found", "Target user not found.");

    const curCoins = Number(walletSnap.data()?.coinBalance ?? userSnap.data()!.coinBalance ?? 0);
    const curDiamonds = Number(walletSnap.data()?.diamondBalance ?? userSnap.data()!.diamondBalance ?? 0);
    const nextCoins = Math.max(0, curCoins + coinDelta);
    const nextDiamonds = Math.max(0, curDiamonds + diamondDelta);

    const txRef = db.collection("transactions").doc();
    if (coinDelta !== 0) {
      tx.set(txRef, {
        userId: targetUserId,
        currencyType: "COIN",
        type: "ADMIN_ADJUSTMENT",
        amount: nextCoins - curCoins,
        status: "COMPLETED",
        title: reason,
        createdAt: FieldValue.serverTimestamp(),
      });
    }
    if (diamondDelta !== 0) {
      tx.set(coinDelta === 0 ? txRef : db.collection("transactions").doc(), {
        userId: targetUserId,
        currencyType: "DIAMOND",
        type: "ADMIN_ADJUSTMENT",
        amount: nextDiamonds - curDiamonds,
        status: "COMPLETED",
        title: reason,
        createdAt: FieldValue.serverTimestamp(),
      });
    }

    tx.update(userRef, {
      coinBalance: nextCoins,
      diamondBalance: nextDiamonds,
      totalPointsEarned: FieldValue.increment(Math.max(0, nextCoins - curCoins)),
      totalDiamondsEarned: FieldValue.increment(Math.max(0, nextDiamonds - curDiamonds)),
      lastTxId: txRef.id,
      updatedAt: FieldValue.serverTimestamp(),
    });
    tx.set(
      walletRef,
      {
        userId: targetUserId,
        coinBalance: nextCoins,
        diamondBalance: nextDiamonds,
        totalCoinsEarned: FieldValue.increment(Math.max(0, nextCoins - curCoins)),
        totalDiamondsEarned: FieldValue.increment(Math.max(0, nextDiamonds - curDiamonds)),
        lastTxId: txRef.id,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    return { nextCoins, nextDiamonds, txId: txRef.id };
  });

  await writeAuditLog(
    admin.uid,
    admin.email,
    "ADJUST_WALLET",
    "USER",
    targetUserId,
    `coinsDelta=${coinDelta}, diamondsDelta=${diamondDelta}: ${reason}`
  );

  return outcome;
});

export const scanSuspiciousActivity = onCall(async (request) => {
  const admin = await requireAdmin(request.auth);
  const usersSnap = await db.collection("users").limit(250).get();
  let alertsCreated = 0;

  for (const doc of usersSnap.docs) {
    const user = doc.data();
    const adCount = Number(user.adRewardsToday ?? 0);
    const balance = Number(user.coinBalance ?? 0);
    const earned = Number(user.totalPointsEarned ?? 0);

    if (adCount >= 10 || balance > earned + 50) {
      await flagSuspicious(
        doc.id,
        String(user.email ?? ""),
        balance > earned + 50 ? "Balance exceeds lifetime earned points" : "Maximum daily ad reward velocity",
        balance > earned + 50 ? "HIGH" : "MEDIUM",
        `coinBalance=${balance}, totalPointsEarned=${earned}, adRewardsToday=${adCount}`
      );
      alertsCreated++;
    }
  }

  await writeAuditLog(
    admin.uid,
    admin.email,
    "RUN_FRAUD_SCAN",
    "SYSTEM",
    "global",
    `Scanned ${usersSnap.size} accounts, created ${alertsCreated} alert(s).`
  );

  return { scannedUsers: usersSnap.size, alertsCreated };
});

export const exchangeMetaOAuthCode = onCall(
  { secrets: [META_APP_ID, META_APP_SECRET] },
  async (request) => {
    const uid = requireAuth(request.auth);
    const code = assertNonEmptyString(request.data?.code, "code", 6, 512);
    const redirectUri = assertNonEmptyString(request.data?.redirectUri, "redirectUri", 8, 256);

    const appId = META_APP_ID.value();
    const appSecret = META_APP_SECRET.value();
    if (!appId || !appSecret) {
      throw new HttpsError(
        "failed-precondition",
        "META_APP_ID and META_APP_SECRET secrets are not configured on Cloud Functions."
      );
    }

    const params = new URLSearchParams({
      client_id: appId,
      client_secret: appSecret,
      grant_type: "authorization_code",
      redirect_uri: redirectUri,
      code,
    });

    const response = await fetch("https://api.instagram.com/oauth/access_token", {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: params.toString(),
    });

    const payload = (await response.json()) as Record<string, unknown>;
    if (!response.ok || typeof payload.access_token !== "string") {
      throw new HttpsError("internal", "Failed to exchange Meta OAuth authorization code.");
    }

    await db.collection("users").doc(uid).collection("meta_connections").doc("instagram").set({
      connectedAt: FieldValue.serverTimestamp(),
      userId: payload.user_id ?? null,
    });

    return {
      accessToken: payload.access_token,
      instagramUserId: payload.user_id ?? null,
    };
  }
);
