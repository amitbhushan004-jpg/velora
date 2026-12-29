/**
 * Velora Production Backend Cloud Functions Blueprint
 * Deploy via: firebase deploy --only functions
 * Configure secrets with Firebase Secret Manager (never hardcode keys!):
 *   firebase functions:secrets:set RAZORPAY_KEY_ID
 *   firebase functions:secrets:set RAZORPAY_KEY_SECRET
 *   firebase functions:secrets:set RAZORPAY_WEBHOOK_SECRET
 *   firebase functions:secrets:set AGORA_APP_CERTIFICATE
 */

const crypto = require("node:crypto");
const { onRequest, onCall, HttpsError } = require("firebase-functions/v2/https");
const admin = require("firebase-admin");

admin.initializeApp();
const DATABASE_ID = "ai-studio-android-velora-bfdd0147-141a-4ccd-ad7c-3a80b9737ca0";
const SAFE_ID_REGEX = /^[a-zA-Z0-9_-]{1,128}$/;
const HEX_SIG_REGEX = /^[a-fA-F0-9]{64}$/;
const ALLOWED_INTERACTION_TYPES = new Set(["AUDIO_CALL", "VIDEO_CALL", "GIFT", "MESSAGE"]);
const ALLOWED_PAYMENT_METHODS = new Set(["UPI", "Credit Card", "Debit Card", "Net Banking", "RAZORPAY"]);

function getDb() {
  const db = admin.firestore();
  db.settings({ databaseId: DATABASE_ID });
  return db;
}

function isSafeId(value) {
  return typeof value === "string" && SAFE_ID_REGEX.test(value);
}

async function requireAuthenticatedUid(req) {
  const authHeader = req.headers.authorization || "";
  if (typeof authHeader !== "string" || !authHeader.startsWith("Bearer ")) {
    return null;
  }
  const token = authHeader.slice("Bearer ".length).trim();
  if (!token) return null;
  try {
    const decoded = await admin.auth().verifyIdToken(token);
    return decoded && isSafeId(decoded.uid) ? decoded.uid : null;
  } catch {
    return null;
  }
}

function getRazorpayCredentials() {
  const keyId = process.env.RAZORPAY_KEY_ID;
  const keySecret = process.env.RAZORPAY_KEY_SECRET;
  if (!keyId || !keySecret || keyId.includes("PLACEHOLDER")) {
    return null;
  }
  return { keyId, keySecret };
}

/**
 * 1. Create Official Razorpay Order (Server-side only — never trusts client prices/coins).
 */
exports.createRazorpayOrder = onRequest(
  { secrets: ["RAZORPAY_KEY_ID", "RAZORPAY_KEY_SECRET"] },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ error: "Method not allowed" });
      return;
    }

    const uid = await requireAuthenticatedUid(req);
    if (!uid) {
      res.status(401).json({ error: "Authentication required" });
      return;
    }

    const creds = getRazorpayCredentials();
    if (!creds) {
      res.status(503).json({ error: "Payment gateway credentials not configured on backend" });
      return;
    }

    const packageId = req.body?.packageId;
    if (!isSafeId(packageId)) {
      res.status(400).json({ error: "Valid packageId required" });
      return;
    }

    const db = getDb();
    const pkgDoc = await db.collection("coin_packages").doc(packageId).get();
    if (!pkgDoc.exists) {
      res.status(404).json({ error: "Coin package not found" });
      return;
    }

    const pkg = pkgDoc.data();
    if (pkg.active === false) {
      res.status(400).json({ error: "Coin package is inactive" });
      return;
    }

    const amountPaise = Math.round(Number(pkg.priceInr) * 100);
    const totalCoins = Math.floor(Number(pkg.coins || 0)) + Math.floor(Number(pkg.bonusCoins || 0));
    if (!Number.isSafeInteger(amountPaise) || amountPaise < 100 || !Number.isSafeInteger(totalCoins) || totalCoins <= 0) {
      res.status(400).json({ error: "Invalid package configuration" });
      return;
    }

    const basicAuth = Buffer.from(`${creds.keyId}:${creds.keySecret}`, "utf8").toString("base64");
    const receipt = `vl_${uid.slice(0, 8)}_${Date.now()}`.slice(0, 40);
    const rzpResponse = await fetch("https://api.razorpay.com/v1/orders", {
      method: "POST",
      headers: {
        Authorization: `Basic ${basicAuth}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        amount: amountPaise,
        currency: "INR",
        receipt,
        notes: {
          userId: uid,
          packageId,
          totalCoins: String(totalCoins),
        },
      }),
    });

    if (!rzpResponse.ok) {
      const errText = await rzpResponse.text();
      console.error("Razorpay order creation failed:", rzpResponse.status, errText.slice(0, 300));
      res.status(502).json({ error: "Unable to create Razorpay order" });
      return;
    }

    const order = await rzpResponse.json();
    if (!order || !isSafeId(order.id)) {
      res.status(502).json({ error: "Invalid order response from Razorpay" });
      return;
    }

    await db.collection("razorpay_orders").doc(order.id).set({
      orderId: order.id,
      userId: uid,
      packageId,
      packageName: String(pkg.name || "Coin Pack").slice(0, 80),
      amountPaise,
      totalCoins,
      currency: "INR",
      status: "CREATED",
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    res.status(200).json({
      orderId: order.id,
      amountPaise,
      currency: "INR",
      keyId: creds.keyId,
      packageName: String(pkg.name || "Coin Pack").slice(0, 80),
      totalCoins,
    });
  }
);

/**
 * 2. Verify Razorpay Checkout Signature (HMAC-SHA256) & Atomically Credit Coins.
 */
exports.verifyRazorpayPayment = onRequest(
  { secrets: ["RAZORPAY_KEY_SECRET"] },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ error: "Method not allowed" });
      return;
    }

    const uid = await requireAuthenticatedUid(req);
    if (!uid) {
      res.status(401).json({ error: "Authentication required" });
      return;
    }

    const keySecret = process.env.RAZORPAY_KEY_SECRET;
    if (!keySecret) {
      res.status(503).json({ error: "Payment secret not configured" });
      return;
    }

    const { orderId, paymentId, signature, paymentMethod } = req.body || {};
    if (!isSafeId(orderId) || !isSafeId(paymentId) || typeof signature !== "string" || !HEX_SIG_REGEX.test(signature)) {
      res.status(400).json({ error: "Valid orderId, paymentId, and signature required" });
      return;
    }

    const expectedHex = crypto
      .createHmac("sha256", keySecret)
      .update(`${orderId}|${paymentId}`)
      .digest("hex");
    const expectedBuf = Buffer.from(expectedHex, "utf8");
    const actualBuf = Buffer.from(signature.toLowerCase(), "utf8");
    if (expectedBuf.length !== actualBuf.length || !crypto.timingSafeEqual(expectedBuf, actualBuf)) {
      res.status(403).json({ error: "Invalid Razorpay payment signature" });
      return;
    }

    const safeMethod = typeof paymentMethod === "string" && ALLOWED_PAYMENT_METHODS.has(paymentMethod)
      ? paymentMethod
      : "RAZORPAY";

    const db = getDb();
    const orderRef = db.collection("razorpay_orders").doc(orderId);
    const txRef = db.collection("transactions").doc(`rzp_${paymentId}`);
    const userRef = db.collection("users").doc(uid);

    try {
      const outcome = await db.runTransaction(async (tx) => {
        const [orderSnap, txSnap, userSnap] = await Promise.all([
          tx.get(orderRef),
          tx.get(txRef),
          tx.get(userRef),
        ]);

        if (!orderSnap.exists) {
          throw Object.assign(new Error("Order not found"), { statusCode: 404 });
        }
        const order = orderSnap.data();
        if (order.userId !== uid) {
          throw Object.assign(new Error("Order does not belong to signed-in user"), { statusCode: 403 });
        }
        if (txSnap.exists || order.status === "PAID") {
          return { status: "ALREADY_CREDITED", totalCoins: Number(order.totalCoins || 0) };
        }
        if (!userSnap.exists) {
          throw Object.assign(new Error("User account not found"), { statusCode: 404 });
        }

        const totalCoins = Math.floor(Number(order.totalCoins || 0));
        const amountPaise = Math.floor(Number(order.amountPaise || 0));
        if (!Number.isSafeInteger(totalCoins) || totalCoins <= 0 || amountPaise <= 0) {
          throw Object.assign(new Error("Invalid stored order totals"), { statusCode: 400 });
        }

        tx.update(orderRef, {
          status: "PAID",
          paymentId,
          verifiedAt: admin.firestore.FieldValue.serverTimestamp(),
        });
        tx.set(txRef, {
          memberUids: [uid],
          userId: uid,
          txType: "RECHARGE",
          title: `${String(order.packageName || "Coin Pack").slice(0, 80)} (+${totalCoins} coins)`,
          grossCoins: totalCoins,
          deductionCoins: 0,
          eligibleNetCoins: totalCoins,
          hostShareCoins: 0,
          platformShareCoins: 0,
          amountInr: amountPaise / 100,
          paymentMethod: safeMethod,
          paymentRef: paymentId,
          status: "COMPLETED",
          createdAt: admin.firestore.FieldValue.serverTimestamp(),
        });
        tx.update(userRef, {
          coinBalance: admin.firestore.FieldValue.increment(totalCoins),
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        });
        tx.set(db.collection("notifications").doc(), {
          userId: uid,
          title: "Recharge Verified",
          body: `+${totalCoins} coins credited via ${safeMethod} · Ref ${paymentId}`,
          category: "WALLET",
          read: false,
          createdAt: admin.firestore.FieldValue.serverTimestamp(),
        });

        return { status: "CREDITED", totalCoins };
      });

      res.status(200).json(outcome);
    } catch (err) {
      const status = Number.isInteger(err?.statusCode) ? err.statusCode : 500;
      res.status(status).json({ error: status < 500 ? err.message : "Payment verification failed" });
    }
  }
);

/**
 * 3. Razorpay Webhook Handler — Backup async credit ONLY after HMAC-SHA256 verification.
 */
exports.razorpayWebhook = onRequest(
  { secrets: ["RAZORPAY_WEBHOOK_SECRET"] },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).send("Method not allowed");
      return;
    }

    const secret = process.env.RAZORPAY_WEBHOOK_SECRET;
    const signature = req.headers["x-razorpay-signature"];
    const rawBody = req.rawBody;
    if (!secret || typeof signature !== "string" || (!Buffer.isBuffer(rawBody) && typeof rawBody !== "string")) {
      res.status(401).send("Missing webhook secret, signature, or raw body");
      return;
    }

    const digest = crypto.createHmac("sha256", secret).update(rawBody).digest("hex");
    const digestBuf = Buffer.from(digest, "utf8");
    const sigBuf = Buffer.from(signature, "utf8");
    if (digestBuf.length !== sigBuf.length || !crypto.timingSafeEqual(digestBuf, sigBuf)) {
      res.status(403).send("Invalid payment signature");
      return;
    }

    const event = req.body;
    if (!event || event.event !== "payment.captured") {
      res.status(200).send("Ignored event");
      return;
    }

    const payment = event?.payload?.payment?.entity;
    if (!payment || payment.status !== "captured") {
      res.status(400).send("Payment not captured");
      return;
    }

    const userId = payment.notes?.userId;
    const packageId = payment.notes?.packageId;
    const paymentRef = payment.id;
    const orderId = payment.order_id;
    if (!isSafeId(userId) || !isSafeId(packageId) || !isSafeId(paymentRef)) {
      res.status(400).send("Invalid or missing order metadata");
      return;
    }

    const db = getDb();
    const txRef = db.collection("transactions").doc(`rzp_${paymentRef}`);
    const pkgDoc = await db.collection("coin_packages").doc(packageId).get();
    if (!pkgDoc.exists) {
      res.status(404).send("Package not found");
      return;
    }

    const pkg = pkgDoc.data();
    if (pkg.active === false) {
      res.status(400).send("Package is inactive");
      return;
    }

    const paidPaise = Number(payment.amount);
    const expectedPaise = Math.round(Number(pkg.priceInr) * 100);
    if (!Number.isSafeInteger(paidPaise) || expectedPaise <= 0 || paidPaise !== expectedPaise) {
      res.status(400).send("Captured amount does not match package price");
      return;
    }

    const totalCoins = Math.floor(Number(pkg.coins || 0)) + Math.floor(Number(pkg.bonusCoins || 0));
    if (!Number.isSafeInteger(totalCoins) || totalCoins <= 0) {
      res.status(400).send("Invalid package coin quantity");
      return;
    }

    await db.runTransaction(async (tx) => {
      const existingTx = await tx.get(txRef);
      if (existingTx.exists) return; // Idempotency guard

      const userRef = db.collection("users").doc(userId);
      const userSnap = await tx.get(userRef);
      if (!userSnap.exists) {
        throw new Error("User account not found");
      }

      if (isSafeId(orderId)) {
        const orderRef = db.collection("razorpay_orders").doc(orderId);
        const orderSnap = await tx.get(orderRef);
        if (orderSnap.exists && orderSnap.data()?.userId === userId) {
          tx.update(orderRef, {
            status: "PAID",
            paymentId: paymentRef,
            verifiedAt: admin.firestore.FieldValue.serverTimestamp(),
          });
        }
      }

      tx.set(txRef, {
        memberUids: [userId],
        userId,
        txType: "RECHARGE",
        title: `${String(pkg.name || "Coin Pack").slice(0, 80)} (+${totalCoins} coins)`,
        grossCoins: totalCoins,
        deductionCoins: 0,
        eligibleNetCoins: totalCoins,
        hostShareCoins: 0,
        platformShareCoins: 0,
        amountInr: paidPaise / 100,
        paymentMethod: String(payment.method || "RAZORPAY").slice(0, 40),
        paymentRef,
        status: "COMPLETED",
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
      });
      tx.update(userRef, {
        coinBalance: admin.firestore.FieldValue.increment(totalCoins),
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    });

    res.status(200).send("OK");
  }
);

/**
 * 4. Atomic 50:50 Paid Interaction Settlement (Calls, Gifts & Paid Messages).
 */
exports.settlePaidInteraction = onCall(async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Sign in required");
  const { hostId, grossCoins, txType, title } = request.data || {};
  const userId = request.auth.uid;

  if (!isSafeId(hostId) || hostId === userId) {
    throw new HttpsError("invalid-argument", "Valid recipient host ID required");
  }

  const parsedCoins = Number(grossCoins);
  if (!Number.isSafeInteger(parsedCoins) || parsedCoins < 1 || parsedCoins > 100000) {
    throw new HttpsError("invalid-argument", "grossCoins must be an integer between 1 and 100000");
  }

  const safeType = typeof txType === "string" && ALLOWED_INTERACTION_TYPES.has(txType)
    ? txType
    : null;
  if (!safeType) {
    throw new HttpsError("invalid-argument", "Unsupported interaction type");
  }

  const safeTitle = typeof title === "string" && title.trim().length > 0
    ? title.trim().slice(0, 120)
    : "Paid Interaction";

  const db = getDb();
  const hostProfileSnap = await db.collection("hosts").doc(hostId).get();
  if (!hostProfileSnap.exists || hostProfileSnap.data()?.verifiedHost !== true) {
    throw new HttpsError("failed-precondition", "Recipient must be a verified host");
  }

  const cfgSnap = await db.collection("platform_config").doc("default").get();
  const cfg = cfgSnap.exists ? cfgSnap.data() : { deductionPct: 0, hostSharePct: 50 };
  const deductionPct = Math.min(40, Math.max(0, Number(cfg.deductionPct || 0)));
  const hostSharePct = Math.min(90, Math.max(10, Number(cfg.hostSharePct || 50)));
  const deductionCoins = Math.floor((parsedCoins * deductionPct) / 100);
  const eligibleNetCoins = Math.max(0, parsedCoins - deductionCoins);
  const hostShareCoins = Math.floor((eligibleNetCoins * hostSharePct) / 100);
  const platformShareCoins = Math.max(0, eligibleNetCoins - hostShareCoins);

  await db.runTransaction(async (tx) => {
    const userRef = db.collection("users").doc(userId);
    const hostRef = db.collection("users").doc(hostId);
    const [userSnap, hostSnap] = await Promise.all([tx.get(userRef), tx.get(hostRef)]);
    if (!userSnap.exists || !hostSnap.exists) {
      throw new HttpsError("not-found", "Participant account not found");
    }
    const balance = Number(userSnap.data()?.coinBalance || 0);
    if (balance < parsedCoins) throw new HttpsError("failed-precondition", "Insufficient coins");

    tx.update(userRef, {
      coinBalance: admin.firestore.FieldValue.increment(-parsedCoins),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    tx.update(hostRef, {
      earningsBalance: admin.firestore.FieldValue.increment(hostShareCoins),
      lifetimeEarnings: admin.firestore.FieldValue.increment(hostShareCoins),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    tx.set(db.collection("transactions").doc(), {
      memberUids: [userId, hostId],
      userId,
      counterpartyId: hostId,
      txType: safeType,
      title: safeTitle,
      grossCoins: parsedCoins,
      deductionCoins,
      eligibleNetCoins,
      hostShareCoins,
      platformShareCoins,
      status: "COMPLETED",
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  });

  return { grossCoins: parsedCoins, deductionCoins, eligibleNetCoins, hostShareCoins, platformShareCoins };
});
