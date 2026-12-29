const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_member_1";
const HOST_UID = "ananya_host_1";
const ADMIN_EMAIL = "amitbhushan004@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function pastDate(msAgo = 1000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated users cannot access private collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("hosts").get());
  await assertFails(unauthDb.collection("transactions").get());
  await assertFails(unauthDb.collection("calls").get());
});

test("User account: owner create/update works; cross-user PII read fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Arjun Sharma",
      email: "arjun@example.com",
      role: "MEMBER",
      gender: "MALE",
      dobIso: "1998-05-14",
      ageVerified: true,
      coinBalance: 200,
      earningsBalance: 0,
      pendingEarnings: 0,
      lifetimeEarnings: 0,
      audioMinutes: 0,
      videoMinutes: 0,
      giftsReceivedCount: 0,
      hostOnline: false,
      kycStatus: "NONE",
      accountBlocked: false,
      audioRatePerMin: 15,
      videoRatePerMin: 40,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user PII read blocked
  await assertFails(hostDb.collection("users").doc(ALICE_UID).get());

  // Unfiltered user list blocked for non-admin
  await assertFails(aliceDb.collection("users").get());

  // Owner cannot self-verify KYC or unblock account
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      kycStatus: "VERIFIED",
      updatedAt: pastDate(500),
    })
  );

  // Owner profile update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Music lover & late night talks",
      updatedAt: pastDate(500),
    })
  );
});

test("Public host directory: verified hosts readable; non-admin cannot self-verify", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_1", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = pastDate(5000);

  // Host cannot self-create as already verifiedHost: true
  await assertFails(
    hostDb.collection("hosts").doc(HOST_UID).set({
      userId: HOST_UID,
      displayName: "Ananya",
      verifiedHost: true,
      kycStatus: "VERIFIED",
      hostOnline: true,
      audioRatePerMin: 20,
      videoRatePerMin: 50,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid PENDING host application succeeds
  await assertSucceeds(
    hostDb.collection("hosts").doc(HOST_UID).set({
      userId: HOST_UID,
      displayName: "Ananya",
      tagline: "Warm conversations & travel",
      bio: "Friendly creator speaking English & Hindi.",
      city: "Mumbai",
      avatarKey: "ananya",
      languages: ["English", "Hindi"],
      interests: ["Music", "Travel"],
      introVideoLabel: "intro_ananya.mp4",
      hostOnline: false,
      verifiedHost: false,
      kycStatus: "PENDING",
      rating: 4.9,
      reviewCount: 120,
      audioRatePerMin: 20,
      videoRatePerMin: 50,
      responseMins: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin approves host
  await assertSucceeds(
    adminDb.collection("hosts").doc(HOST_UID).update({
      verifiedHost: true,
      kycStatus: "VERIFIED",
      updatedAt: pastDate(500),
    })
  );

  // Member query matching allow list rule succeeds
  await assertSucceeds(
    aliceDb.collection("hosts").where("verifiedHost", "==", true).get()
  );

  // Unfiltered query without verifiedHost filter fails for member
  await assertFails(aliceDb.collection("hosts").get());
});

test("Chats & messages: denormalized memberUids isolates conversations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const intruderDb = testEnv.authenticatedContext("mallory_999").firestore();
  const now = pastDate(5000);
  const chatId = "chat_alice_ananya";

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      memberUids: [ALICE_UID, HOST_UID],
      peerOneId: ALICE_UID,
      peerOneName: "Arjun",
      peerTwoId: HOST_UID,
      peerTwoName: "Ananya",
      peerTwoAvatarKey: "ananya",
      lastMessage: "Hey Ananya!",
      lastSenderId: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").set({
      memberUids: [ALICE_UID, HOST_UID],
      senderId: ALICE_UID,
      type: "TEXT",
      text: "Hey Ananya! Free for a quick chat?",
      readByPeer: false,
      createdAt: now,
    })
  );

  // Member & host queries succeed
  await assertSucceeds(
    aliceDb.collection("chats").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    hostDb.collection("chats").doc(chatId).collection("messages")
      .where("memberUids", "array-contains", HOST_UID).get()
  );

  // Intruder blocked
  await assertFails(intruderDb.collection("chats").doc(chatId).get());
  await assertFails(
    intruderDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").get()
  );
});

test("Calls: terminal state locking prevents post-end tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      memberUids: [ALICE_UID, HOST_UID],
      callerId: ALICE_UID,
      hostId: HOST_UID,
      callerName: "Arjun",
      hostName: "Ananya",
      hostAvatarKey: "ananya",
      callType: "VIDEO",
      status: "RINGING",
      ratePerMin: 50,
      durationSeconds: 0,
      grossCoins: 0,
      deductionCoins: 0,
      eligibleNetCoins: 0,
      hostShareCoins: 0,
      platformShareCoins: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Host accepts and ends call
  await assertSucceeds(
    hostDb.collection("calls").doc("call_1").update({
      status: "ACTIVE",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ENDED",
      durationSeconds: 120,
      grossCoins: 100,
      deductionCoins: 0,
      eligibleNetCoins: 100,
      hostShareCoins: 50,
      platformShareCoins: 50,
      endedReason: "Caller hung up",
      updatedAt: pastDate(1000),
    })
  );

  // Non-admin cannot reopen an ENDED call
  await assertFails(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ACTIVE",
      updatedAt: pastDate(500),
    })
  );
});

test("Transactions are immutable; withdrawals require admin for approval", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_1", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("transactions").doc("tx_1").set({
      memberUids: [ALICE_UID, HOST_UID],
      userId: ALICE_UID,
      counterpartyId: HOST_UID,
      counterpartyName: "Ananya",
      txType: "GIFT",
      title: "Sent Rose Bouquet",
      grossCoins: 1000,
      deductionCoins: 0,
      eligibleNetCoins: 1000,
      hostShareCoins: 500,
      platformShareCoins: 500,
      status: "COMPLETED",
      createdAt: now,
    })
  );

  // Owner cannot mutate or delete ledger entry
  await assertFails(aliceDb.collection("transactions").doc("tx_1").update({ grossCoins: 10 }));
  await assertFails(aliceDb.collection("transactions").doc("tx_1").delete());

  // Withdrawal creation must start at PENDING
  await assertFails(
    hostDb.collection("withdrawals").doc("wd_bad").set({
      hostId: HOST_UID,
      hostName: "Ananya",
      amountCoins: 1000,
      amountInr: 800,
      payoutMethod: "UPI",
      upiId: "ananya@upi",
      status: "COMPLETED",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    hostDb.collection("withdrawals").doc("wd_1").set({
      hostId: HOST_UID,
      hostName: "Ananya",
      amountCoins: 1000,
      amountInr: 800,
      payoutMethod: "UPI",
      upiId: "ananya@upi",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Host cannot self-approve withdrawal
  await assertFails(
    hostDb.collection("withdrawals").doc("wd_1").update({
      status: "COMPLETED",
      updatedAt: pastDate(500),
    })
  );

  // Admin can approve withdrawal
  await assertSucceeds(
    adminDb.collection("withdrawals").doc("wd_1").update({
      status: "COMPLETED",
      referenceNumber: "UTR20261224001",
      updatedAt: pastDate(500),
    })
  );
});

test("Admin email spoofing rejected when email_verified is false", async () => {
  const spoofedDb = testEnv.authenticatedContext("spoof_1", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofedDb.collection("platform_config").doc("default").set({
      audioRatePerMin: 20,
      videoRatePerMin: 50,
      hostSharePct: 50,
      deductionPct: 0,
      minWithdrawalCoins: 500,
      coinToInrRate: 0.8,
      updatedAt: pastDate(1000),
    })
  );
});

test("Future timestamp rejected by rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const future = new Date(Date.now() + 60000);
  await assertFails(
    aliceDb.collection("reports").doc("rep_future").set({
      reporterId: ALICE_UID,
      targetId: HOST_UID,
      targetName: "Ananya",
      category: "SPAM",
      reason: "Test future clock",
      status: "OPEN",
      createdAt: future,
      updatedAt: future,
    })
  );
});

test("Audit rules: blocks balance inflation, age downgrade, invalid DOB, and spoofed self-actions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_1", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = pastDate(5000);

  // Excessive initial coins blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Arjun Sharma",
      role: "MEMBER",
      ageVerified: true,
      coinBalance: 999999,
      earningsBalance: 0,
      pendingEarnings: 0,
      lifetimeEarnings: 0,
      kycStatus: "NONE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-zero initial earningsBalance blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Arjun Sharma",
      role: "MEMBER",
      ageVerified: true,
      coinBalance: 200,
      earningsBalance: 5000,
      pendingEarnings: 0,
      lifetimeEarnings: 0,
      kycStatus: "NONE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Malformed dobIso blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Arjun Sharma",
      role: "MEMBER",
      dobIso: "not-a-date",
      ageVerified: true,
      coinBalance: 200,
      earningsBalance: 0,
      pendingEarnings: 0,
      lifetimeEarnings: 0,
      kycStatus: "NONE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid starter account creation succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Arjun Sharma",
      role: "MEMBER",
      dobIso: "1998-05-14",
      ageVerified: true,
      coinBalance: 200,
      earningsBalance: 0,
      pendingEarnings: 0,
      lifetimeEarnings: 0,
      kycStatus: "NONE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Client cannot inflate coinBalance beyond single sandbox pack cap (+10000)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coinBalance: 50000,
      updatedAt: pastDate(500),
    })
  );

  // Valid sandbox recharge pack (+5700) succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coinBalance: 5900,
      updatedAt: pastDate(500),
    })
  );

  // Client cannot inflate earningsBalance or lifetimeEarnings
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      earningsBalance: 1000,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      lifetimeEarnings: 1000,
      updatedAt: pastDate(500),
    })
  );

  // Cannot downgrade ageVerified true -> false
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      ageVerified: false,
      updatedAt: pastDate(500),
    })
  );

  // Valid host withdrawal escrow shift: earningsBalance -> pendingEarnings
  await assertSucceeds(
    hostDb.collection("users").doc(HOST_UID).set({
      userId: HOST_UID,
      displayName: "Ananya",
      role: "HOST",
      dobIso: "1996-02-10",
      ageVerified: true,
      coinBalance: 0,
      earningsBalance: 0,
      pendingEarnings: 0,
      lifetimeEarnings: 0,
      kycStatus: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(HOST_UID).update({
      earningsBalance: 2000,
      lifetimeEarnings: 2000,
      updatedAt: pastDate(1000),
    })
  );
  // Inflating pendingEarnings without matching earningsBalance debit fails
  await assertFails(
    hostDb.collection("users").doc(HOST_UID).update({
      earningsBalance: 2000,
      pendingEarnings: 1000,
      updatedAt: pastDate(500),
    })
  );
  // Exact matched debit from earningsBalance to pendingEarnings succeeds
  await assertSucceeds(
    hostDb.collection("users").doc(HOST_UID).update({
      earningsBalance: 1000,
      pendingEarnings: 1000,
      updatedAt: pastDate(500),
    })
  );

  // Self-chat and spoofed peerOneId blocked
  await assertFails(
    aliceDb.collection("chats").doc("chat_self").set({
      memberUids: [ALICE_UID, ALICE_UID],
      peerOneId: ALICE_UID,
      peerOneName: "Arjun",
      peerTwoId: ALICE_UID,
      peerTwoName: "Arjun",
      lastMessage: "hi",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("chats").doc("chat_spoof").set({
      memberUids: [ALICE_UID, HOST_UID],
      peerOneId: HOST_UID,
      peerOneName: "Ananya",
      peerTwoId: ALICE_UID,
      peerTwoName: "Arjun",
      lastMessage: "hi",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Pre-settled call or self-call blocked
  await assertFails(
    aliceDb.collection("calls").doc("call_presettled").set({
      memberUids: [ALICE_UID, HOST_UID],
      callerId: ALICE_UID,
      hostId: HOST_UID,
      callerName: "Arjun",
      hostName: "Ananya",
      callType: "VIDEO",
      status: "RINGING",
      ratePerMin: 50,
      durationSeconds: 0,
      grossCoins: 100,
      deductionCoins: 0,
      eligibleNetCoins: 100,
      hostShareCoins: 50,
      platformShareCoins: 50,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unbalanced transaction ledger math blocked
  await assertFails(
    aliceDb.collection("transactions").doc("tx_unbalanced").set({
      memberUids: [ALICE_UID, HOST_UID],
      userId: ALICE_UID,
      counterpartyId: HOST_UID,
      txType: "GIFT",
      title: "Tampered Gift",
      grossCoins: 100,
      deductionCoins: 0,
      eligibleNetCoins: 100,
      hostShareCoins: 99,
      platformShareCoins: 50,
      status: "COMPLETED",
      createdAt: now,
    })
  );

  // Excessive withdrawal amountInr blocked
  await assertFails(
    hostDb.collection("withdrawals").doc("wd_inr_high").set({
      hostId: HOST_UID,
      hostName: "Ananya",
      amountCoins: 1000,
      amountInr: 99999,
      payoutMethod: "UPI",
      upiId: "ananya@upi",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
});
