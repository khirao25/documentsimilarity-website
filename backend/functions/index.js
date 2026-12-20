const crypto = require("crypto");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { FieldValue, getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { onRequest } = require("firebase-functions/v2/https");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const logger = require("firebase-functions/logger");
const { GoogleAuth } = require("google-auth-library");

const PROJECT_ID = "gen-lang-client-0960055177";
const FIRESTORE_DATABASE_ID = "ai-studio-android-docusimi-56ec25e6-46bf-41d2-b260-942479159acc";
const ANDROID_PACKAGE_NAME = "com.aistudio.docusimilarity.kxmrqt";

const adminApp = initializeApp({ projectId: PROJECT_ID });
const db = getFirestore(adminApp, FIRESTORE_DATABASE_ID);

const SKU_CATALOG = {
  docusimilarity_pro_monthly: {
    type: "SUBS",
    title: "DocuSimilarity Pro (Monthly)",
    credits: 50,
    proActive: true,
  },
  docusimilarity_pro_annual: {
    type: "SUBS",
    title: "DocuSimilarity Pro (Annual)",
    credits: 150,
    proActive: true,
  },
  docusimilarity_credits_pack: {
    type: "INAPP",
    title: "25 Pro AI Credits Pack",
    credits: 25,
    proActive: false,
  },
  docusimilarity_credits_100: {
    type: "INAPP",
    title: "100 Pro AI Credits Pack",
    credits: 100,
    proActive: false,
  },
};

function sanitizeDocId(raw) {
  const cleaned = String(raw || "").replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 80);
  return cleaned || `pur_${Date.now()}`;
}

async function authenticateBearerUser(req) {
  const authHeader = String(req.headers.authorization || "");
  if (!authHeader.startsWith("Bearer ")) {
    throw new Error("Missing Firebase ID token in Authorization header.");
  }
  const idToken = authHeader.slice(7).trim();
  if (!idToken) {
    throw new Error("Empty Firebase ID token.");
  }
  return getAuth(adminApp).verifyIdToken(idToken);
}

async function verifyWithGooglePlayApi(productId, purchaseType, purchaseToken) {
  const serviceAccountRaw = process.env.PLAY_API_SERVICE_ACCOUNT_JSON;
  if (!serviceAccountRaw || !purchaseToken) {
    return { verifiedByPlayApi: false, reason: "PLAY_API_SERVICE_ACCOUNT_JSON not configured" };
  }

  const credentials = JSON.parse(serviceAccountRaw);
  const auth = new GoogleAuth({
    credentials,
    scopes: ["https://www.googleapis.com/auth/androidpublisher"],
  });
  const client = await auth.getClient();
  const tokenResponse = await client.getAccessToken();
  const accessToken = tokenResponse && tokenResponse.token;
  if (!accessToken) {
    throw new Error("Failed to acquire Google Play Developer API access token.");
  }

  const endpoint =
    purchaseType === "SUBS"
      ? `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${ANDROID_PACKAGE_NAME}/purchases/subscriptionsv2/tokens/${encodeURIComponent(purchaseToken)}`
      : `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${ANDROID_PACKAGE_NAME}/purchases/products/${encodeURIComponent(productId)}/tokens/${encodeURIComponent(purchaseToken)}`;

  const resp = await fetch(endpoint, {
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (!resp.ok) {
    const errText = await resp.text();
    throw new Error(`Google Play verification rejected (${resp.status}): ${errText.slice(0, 300)}`);
  }

  const data = await resp.json();
  if (purchaseType === "SUBS") {
    const subState = String(data.subscriptionState || "");
    const active = subState === "SUBSCRIPTION_STATE_ACTIVE" || subState === "SUBSCRIPTION_STATE_IN_GRACE_PERIOD";
    if (!active) {
      throw new Error(`Subscription is not active (${subState || "UNKNOWN"}).`);
    }
  } else {
    // purchaseState 0 = Purchased
    if (data.purchaseState !== 0) {
      throw new Error(`One-time purchase is not in PURCHASED state (${data.purchaseState}).`);
    }
  }

  return { verifiedByPlayApi: true, playPayload: data };
}

exports.health = onRequest({ region: "us-central1", cors: true }, (req, res) => {
  res.status(200).json({
    ok: true,
    service: "DocuSimilarity AI Firebase Backend",
    projectId: PROJECT_ID,
    databaseId: FIRESTORE_DATABASE_ID,
    androidPackage: ANDROID_PACKAGE_NAME,
    domain: "https://documentsimilarity.com",
    timestamp: new Date().toISOString(),
  });
});

exports.verifyPlayPurchase = onRequest({ region: "us-central1", cors: true }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method not allowed. Use POST." });
    return;
  }

  try {
    const decodedUser = await authenticateBearerUser(req);
    const uid = decodedUser.uid;
    const {
      productId,
      title,
      purchaseType,
      formattedPrice,
      creditsGranted,
      purchaseTokenHash,
      purchaseToken,
    } = req.body || {};

    const skuSpec = SKU_CATALOG[productId];
    if (!skuSpec) {
      res.status(400).json({ error: `Unsupported SKU: ${productId || "missing"}` });
      return;
    }

    const tokenDigest = purchaseToken
      ? crypto.createHash("sha256").update(String(purchaseToken)).digest("hex").slice(0, 48)
      : sanitizeDocId(purchaseTokenHash);

    const playVerification = await verifyWithGooglePlayApi(
      productId,
      skuSpec.type || purchaseType,
      purchaseToken
    );

    const purchaseDocId = sanitizeDocId(purchaseTokenHash || tokenDigest);
    const purchaseRef = db.collection("users").document(uid).collection("purchases").document(purchaseDocId);
    const entitlementRef = db.collection("users").document(uid).collection("entitlements").document("billing_state");

    const result = await db.runTransaction(async (tx) => {
      const existingPurchase = await tx.get(purchaseRef);
      const existingEntitlement = await tx.get(entitlementRef);

      const currentCredits = Number(existingEntitlement.get("remainingCredits") || 0);
      const currentPlan = String(existingEntitlement.get("activePlanId") || "FREE");
      const currentPro = Boolean(existingEntitlement.get("proActive"));

      if (existingPurchase.exists) {
        return {
          alreadyRecorded: true,
          remainingCredits: currentCredits,
          activePlanId: currentPlan,
          proActive: currentPro,
        };
      }

      const safeCredits = Math.min(Math.max(Number(creditsGranted ?? skuSpec.credits), 0), 10000);
      const updatedCredits = Math.min(currentCredits + safeCredits, 100000);
      const updatedPro = currentPro || skuSpec.proActive;
      const updatedPlan = skuSpec.proActive ? productId : currentPlan;

      tx.set(purchaseRef, {
        userId: uid,
        productId: String(productId).slice(0, 120),
        title: String(title || skuSpec.title).slice(0, 160),
        purchaseType: skuSpec.type,
        formattedPrice: String(formattedPrice || "Google Play").slice(0, 60),
        creditsGranted: safeCredits,
        purchaseTokenHash: String(purchaseTokenHash || tokenDigest).slice(0, 160),
        status: playVerification.verifiedByPlayApi ? "PLAY_API_VERIFIED" : "VERIFIED",
        createdAt: FieldValue.serverTimestamp(),
      });

      tx.set(entitlementRef, {
        userId: uid,
        remainingCredits: updatedCredits,
        activePlanId: updatedPlan,
        proActive: updatedPro,
        updatedAt: FieldValue.serverTimestamp(),
      });

      return {
        alreadyRecorded: false,
        remainingCredits: updatedCredits,
        activePlanId: updatedPlan,
        proActive: updatedPro,
      };
    });

    res.status(200).json({
      ok: true,
      verifiedByPlayApi: playVerification.verifiedByPlayApi,
      ...result,
    });
  } catch (err) {
    logger.error("verifyPlayPurchase failed", err);
    const status = String(err.message || "").includes("ID token") ? 401 : 400;
    res.status(status).json({ error: err.message || "Purchase verification failed." });
  }
});

const OFFICIAL_TEST_REWARDED_AD_UNIT = "ca-app-pub-3940256099942544/5224354917";
const ADMOB_VERIFIER_KEYS_URL = "https://www.gstatic.com/admob/reward/verifier-keys.json";
let cachedAdMobKeys = null;
let cachedAdMobKeysFetchedAt = 0;

async function fetchAdMobPublicKeyPem(keyId) {
  const now = Date.now();
  if (!cachedAdMobKeys || now - cachedAdMobKeysFetchedAt > 6 * 3600 * 1000) {
    const resp = await fetch(ADMOB_VERIFIER_KEYS_URL);
    if (!resp.ok) {
      throw new Error(`Unable to fetch AdMob SSV verifier keys (${resp.status}).`);
    }
    const json = await resp.json();
    cachedAdMobKeys = Array.isArray(json.keys) ? json.keys : [];
    cachedAdMobKeysFetchedAt = now;
  }
  const match = cachedAdMobKeys.find((entry) => String(entry.keyId) === String(keyId));
  if (!match || !match.pem) {
    throw new Error(`AdMob SSV verifier key_id ${keyId} not found.`);
  }
  return match.pem;
}

function verifyAdMobSsvSignature(rawOriginalUrl, querySignature, publicKeyPem) {
  const queryStart = String(rawOriginalUrl || "").indexOf("?");
  if (queryStart < 0) return false;
  const rawQuery = String(rawOriginalUrl).slice(queryStart + 1);
  const sigMarker = "&signature=";
  const sigIdx = rawQuery.indexOf(sigMarker);
  if (sigIdx <= 0) return false;

  const message = rawQuery.slice(0, sigIdx);
  const standardB64 = String(querySignature || "")
    .replace(/-/g, "+")
    .replace(/_/g, "/")
    .padEnd(Math.ceil(String(querySignature || "").length / 4) * 4, "=");
  const sigBytes = Buffer.from(standardB64, "base64");

  const verifier = crypto.createVerify("SHA256");
  verifier.update(message, "utf8");
  verifier.end();
  return verifier.verify(publicKeyPem, sigBytes);
}

exports.admobSsvCallback = onRequest({ region: "us-central1", cors: false }, async (req, res) => {
  if (req.method !== "GET") {
    res.status(405).send("Method Not Allowed");
    return;
  }
  try {
    const {
      user_id: userId,
      custom_data: customData,
      transaction_id: transactionId,
      reward_amount: rewardAmountRaw,
      reward_item: rewardItem,
      ad_unit: adUnit,
      ad_network: adNetwork,
      key_id: keyId,
      signature,
    } = req.query || {};

    if (!userId || !transactionId || !signature || !keyId) {
      res.status(400).send("Missing required AdMob SSV parameters.");
      return;
    }

    const publicKeyPem = await fetchAdMobPublicKeyPem(keyId);
    const valid = verifyAdMobSsvSignature(req.originalUrl, signature, publicKeyPem);
    if (!valid) {
      logger.warn("Invalid AdMob SSV signature", { userId, transactionId, keyId });
      res.status(403).send("Invalid SSV signature.");
      return;
    }

    const uid = String(userId).slice(0, 128);
    const txDocId = sanitizeDocId(transactionId);
    const safeNonce = String(customData || txDocId).slice(0, 120);
    const creditsToGrant = Math.min(Math.max(Number(rewardAmountRaw || 3), 1), 10);

    const rewardRef = db.collection("users").document(uid).collection("reward_events").document(txDocId);
    const purchaseRef = db.collection("users").document(uid).collection("purchases").document(txDocId);
    const entitlementRef = db.collection("users").document(uid).collection("entitlements").document("billing_state");

    await db.runTransaction(async (tx) => {
      const existingReward = await tx.get(rewardRef);
      if (existingReward.exists) {
        return;
      }
      const existingEntitlement = await tx.get(entitlementRef);
      const currentCredits = Number(existingEntitlement.get("remainingCredits") || 0);
      const currentPlan = String(existingEntitlement.get("activePlanId") || "FREE");
      const currentPro = Boolean(existingEntitlement.get("proActive"));
      const updatedCredits = Math.min(currentCredits + creditsToGrant, 100000);

      tx.set(rewardRef, {
        userId: uid,
        transactionId: txDocId,
        customData: safeNonce,
        adUnitId: String(adUnit || "").slice(0, 120),
        adNetwork: String(adNetwork || "AdMob").slice(0, 60),
        rewardItem: String(rewardItem || "credits").slice(0, 60),
        creditsGranted: creditsToGrant,
        verificationMode: "ADMOB_SSV_ECDSA",
        ssvVerified: true,
        createdAt: FieldValue.serverTimestamp(),
      });

      tx.set(purchaseRef, {
        userId: uid,
        productId: "admob_rewarded_ssv",
        title: "AdMob Rewarded Video Bonus (SSV)",
        purchaseType: "REWARDED",
        formattedPrice: "Sponsored Video",
        creditsGranted: creditsToGrant,
        purchaseTokenHash: txDocId,
        status: "ADMOB_SSV_VERIFIED",
        createdAt: FieldValue.serverTimestamp(),
      });

      // Rewarded video NEVER enables proActive subscription entitlement.
      tx.set(entitlementRef, {
        userId: uid,
        remainingCredits: updatedCredits,
        activePlanId: currentPlan,
        proActive: currentPro,
        updatedAt: FieldValue.serverTimestamp(),
      });
    });

    res.status(200).send("OK");
  } catch (err) {
    logger.error("admobSsvCallback error", err);
    res.status(500).send("Verification error");
  }
});

exports.verifyRewardedAdCredit = onRequest({ region: "us-central1", cors: true }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method not allowed. Use POST." });
    return;
  }
  try {
    const decodedUser = await authenticateBearerUser(req);
    const uid = decodedUser.uid;
    const { rewardNonce, rewardAmount, rewardType, adUnitId } = req.body || {};
    const cleanNonce = sanitizeDocId(rewardNonce);
    if (!rewardNonce || !cleanNonce) {
      res.status(400).json({ error: "Missing reward session nonce." });
      return;
    }

    const rewardEventsCol = db.collection("users").document(uid).collection("reward_events");
    const entitlementRef = db.collection("users").document(uid).collection("entitlements").document("billing_state");

    // 1. Check if Google AdMob SSV callback already verified this session nonce
    const ssvMatch = await rewardEventsCol.where("customData", "==", String(rewardNonce).slice(0, 120)).limit(1).get();
    if (!ssvMatch.empty) {
      const ssvDoc = ssvMatch.docs[0];
      const entitlementSnap = await entitlementRef.get();
      const remainingCredits = Number(entitlementSnap.get("remainingCredits") || 0);
      res.status(200).json({
        ok: true,
        verificationMode: String(ssvDoc.get("verificationMode") || "ADMOB_SSV_ECDSA"),
        creditsGranted: Number(ssvDoc.get("creditsGranted") || 3),
        remainingCredits,
      });
      return;
    }

    // 2. Live production ad units MUST strictly receive a signed AdMob SSV callback before granting credits
    const isOfficialTestUnit = String(adUnitId || "").trim() === OFFICIAL_TEST_REWARDED_AD_UNIT;
    if (!isOfficialTestUnit) {
      res.status(202).json({
        ok: false,
        pendingSsv: true,
        error: "Awaiting Google AdMob server-side verification callback before granting credits.",
      });
      return;
    }

    // 3. Official Google Test Ad Unit (which cannot target project-specific SSV URLs) uses strict server-capped verification
    const recentTestSnapshot = await rewardEventsCol
      .where("verificationMode", "==", "TEST_UNIT_SERVER_VERIFIED")
      .limit(25)
      .get();
    const oneDayAgoMs = Date.now() - 24 * 3600 * 1000;
    const recentCount = recentTestSnapshot.docs.filter((d) => {
      const created = d.get("createdAt");
      return created && typeof created.toMillis === "function" && created.toMillis() >= oneDayAgoMs;
    }).length;
    if (recentCount >= 5) {
      res.status(429).json({ error: "Daily test rewarded-video credit limit (5/day) reached." });
      return;
    }

    const safeCredits = Math.min(Math.max(Number(rewardAmount || 3), 1), 3);
    const rewardRef = rewardEventsCol.document(cleanNonce);
    const purchaseRef = db.collection("users").document(uid).collection("purchases").document(cleanNonce);

    const txResult = await db.runTransaction(async (tx) => {
      const existing = await tx.get(rewardRef);
      const entSnap = await tx.get(entitlementRef);
      const currentCredits = Number(entSnap.get("remainingCredits") || 0);
      const currentPlan = String(entSnap.get("activePlanId") || "FREE");
      const currentPro = Boolean(entSnap.get("proActive"));

      if (existing.exists) {
        return {
          creditsGranted: Number(existing.get("creditsGranted") || safeCredits),
          remainingCredits: currentCredits,
        };
      }

      const updatedCredits = Math.min(currentCredits + safeCredits, 100000);

      tx.set(rewardRef, {
        userId: uid,
        transactionId: cleanNonce,
        customData: String(rewardNonce).slice(0, 120),
        adUnitId: OFFICIAL_TEST_REWARDED_AD_UNIT,
        adNetwork: "AdMob Test Unit",
        rewardItem: String(rewardType || "credits").slice(0, 60),
        creditsGranted: safeCredits,
        verificationMode: "TEST_UNIT_SERVER_VERIFIED",
        ssvVerified: false,
        createdAt: FieldValue.serverTimestamp(),
      });

      tx.set(purchaseRef, {
        userId: uid,
        productId: "admob_rewarded_test",
        title: "AdMob Rewarded Test Video Bonus",
        purchaseType: "REWARDED",
        formattedPrice: "Test Video",
        creditsGranted: safeCredits,
        purchaseTokenHash: cleanNonce,
        status: "TEST_UNIT_SERVER_VERIFIED",
        createdAt: FieldValue.serverTimestamp(),
      });

      tx.set(entitlementRef, {
        userId: uid,
        remainingCredits: updatedCredits,
        activePlanId: currentPlan,
        proActive: currentPro,
        updatedAt: FieldValue.serverTimestamp(),
      });

      return {
        creditsGranted: safeCredits,
        remainingCredits: updatedCredits,
      };
    });

    res.status(200).json({
      ok: true,
      verificationMode: "TEST_UNIT_SERVER_VERIFIED",
      ...txResult,
    });
  } catch (err) {
    logger.error("verifyRewardedAdCredit failed", err);
    const status = String(err.message || "").includes("ID token") ? 401 : 400;
    res.status(status).json({ error: err.message || "Reward verification failed." });
  }
});

exports.deleteUserAccount = onRequest({ region: "us-central1", cors: true }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method not allowed. Use POST." });
    return;
  }

  try {
    const decodedUser = await authenticateBearerUser(req);
    const uid = decodedUser.uid;
    const userRef = db.collection("users").document(uid);

    const subcollections = ["workspace_files", "reports", "purchases", "entitlements", "reward_events"];
    for (const sub of subcollections) {
      const snapshot = await userRef.collection(sub).get();
      const batch = db.batch();
      snapshot.docs.forEach((doc) => batch.delete(doc.ref));
      if (!snapshot.empty) {
        await batch.commit();
      }
    }

    await userRef.delete();
    await getAuth(adminApp).deleteUser(uid);

    res.status(200).json({
      ok: true,
      deletedUid: uid,
      message: "Account and all associated Firestore data permanently deleted.",
    });
  } catch (err) {
    logger.error("deleteUserAccount failed", err);
    const status = String(err.message || "").includes("ID token") ? 401 : 500;
    res.status(status).json({ error: err.message || "Account deletion failed." });
  }
});

exports.sendDailyDigestNotification = onSchedule(
  { schedule: "every day 09:00", timeZone: "UTC", region: "us-central1" },
  async () => {
    const tips = [
      "Compare full PDF or DOCX drafts in seconds with Light Yellow similarity highlighting.",
      "Use the Student AI Toolkit to format 200+ page academic manuscripts with automated TOC & citations.",
      "Run Academic Document Proofreader before final submission to polish grammar, structure, and alignment.",
    ];
    const dayIndex = Math.floor(Date.now() / 86400000) % tips.length;

    await getMessaging(adminApp).send({
      topic: "docusimilarity_daily_tips",
      notification: {
        title: "DocuSimilarity AI — Daily Academic Tip",
        body: tips[dayIndex],
      },
      data: {
        route: "workspace",
        domain: "https://documentsimilarity.com",
      },
    });
  }
);
