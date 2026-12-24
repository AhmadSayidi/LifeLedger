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
const EVE_UID = "eve_uid_789";
const ALICE_CODE = "LL-AL1C3";
const BOB_CODE = "LL-B0B45";
const CHAT_ID = "alice_uid_123_bob_uid_456";
const WEEK_KEY = "2026-W52";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 1000) {
  return new Date(Date.now() - ms);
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
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("public_profiles").doc(ALICE_CODE).get());
  await assertFails(unauth.collection("chats").doc(CHAT_ID).get());
  await assertFails(unauth.collection("splitBills").doc("bill_1").get());
});

test("Private user profile & friends isolation works", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = nowMinus(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      friendCode: ALICE_CODE,
      level: 3,
      totalXp: 320,
      weeklyXp: 120,
      currentStreak: 5,
      weekKey: WEEK_KEY,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_CODE).set({
      userId: ALICE_UID,
      friendCode: ALICE_CODE,
      displayName: "Alice",
      email: "leak@example.com",
      level: 1,
      totalXp: 0,
      weeklyXp: 0,
      currentStreak: 0,
      weekKey: WEEK_KEY,
      updatedAt: nowMinus(),
    })
  );
});

test("Chat room & messages: participants allowed, outsider Eve denied, updates immutable", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const created = nowMinus(8000);

  await assertSucceeds(
    aliceDb.collection("chats").doc(CHAT_ID).set({
      participantUids: [ALICE_UID, BOB_UID],
      lastMessageText: "Halo Bob!",
      lastMessageType: "TEXT",
      lastSenderUid: ALICE_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Sending message before friendship is ACCEPTED must fail
  await assertFails(
    aliceDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_blocked").set({
      senderUid: ALICE_UID,
      senderName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Blocked!",
      createdAt: created,
    })
  );

  // Create & accept 2-way friend request
  await assertSucceeds(
    aliceDb.collection("friend_requests").doc(CHAT_ID).set({
      requestId: CHAT_ID,
      fromUid: ALICE_UID,
      fromName: "Alice",
      fromFriendCode: ALICE_CODE,
      toUid: BOB_UID,
      toName: "Bob",
      toFriendCode: BOB_CODE,
      participantUids: [ALICE_UID, BOB_UID],
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    bobDb.collection("friend_requests").doc(CHAT_ID).update({
      status: "ACCEPTED",
      updatedAt: nowMinus(5000),
    })
  );

  // Send text message
  await assertSucceeds(
    aliceDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_1").set({
      senderUid: ALICE_UID,
      senderName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Halo Bob!",
      createdAt: created,
    })
  );

  // Send mood card message
  await assertSucceeds(
    bobDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_2").set({
      senderUid: BOB_UID,
      senderName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "MOOD",
      text: "Lagi semangat kerja!",
      moodLevel: 5,
      moodLabel: "Senang",
      createdAt: nowMinus(3000),
    })
  );

  // Participant filtered list succeeds
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc(CHAT_ID)
      .collection("messages")
      .where("participantUids", "array-contains", ALICE_UID)
      .get()
  );

  // Outsider Eve blocked on chat get, unfiltered list, querying Alice's messages, msg get, and create
  await assertFails(eveDb.collection("chats").doc(CHAT_ID).get());
  await assertFails(eveDb.collection("chats").doc(CHAT_ID).collection("messages").get());
  await assertFails(eveDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_1").get());
  await assertFails(
    eveDb
      .collection("chats")
      .doc(CHAT_ID)
      .collection("messages")
      .where("participantUids", "array-contains", ALICE_UID)
      .get()
  );
  const eveEmptySnap = await assertSucceeds(
    eveDb
      .collection("chats")
      .doc(CHAT_ID)
      .collection("messages")
      .where("participantUids", "array-contains", EVE_UID)
      .get()
  );
  if (eveEmptySnap.size !== 0) {
    throw new Error(`Expected 0 messages leaked to Eve, got ${eveEmptySnap.size}`);
  }
  await assertFails(
    eveDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_3").set({
      senderUid: EVE_UID,
      senderName: "Eve",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Intrusion",
      createdAt: nowMinus(1000),
    })
  );

  // Messages are immutable
  await assertFails(
    aliceDb.collection("chats").doc(CHAT_ID).collection("messages").doc("msg_1").update({
      text: "Edited",
    })
  );
});

test("SplitBill: participant status flow works; outsider, self-confirm, and tampering blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const created = nowMinus(10000);

  await assertSucceeds(
    aliceDb.collection("splitBills").doc("bill_1").set({
      creatorUid: ALICE_UID,
      creatorName: "Alice",
      title: "Makan Malam Bareng",
      subtotalAmount: 100000,
      taxOrFeeAmount: 10000,
      totalAmount: 110000,
      splitMethod: "EVEN",
      participantUids: [ALICE_UID, BOB_UID],
      shares: {
        [ALICE_UID]: 55000,
        [BOB_UID]: 55000,
      },
      participantNames: {
        [ALICE_UID]: "Alice",
        [BOB_UID]: "Bob",
      },
      participantStatuses: {
        [ALICE_UID]: "PAID",
        [BOB_UID]: "UNPAID",
      },
      overallStatus: "OPEN",
      chatId: CHAT_ID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered participant query succeeds
  await assertSucceeds(
    bobDb.collection("splitBills").where("participantUids", "array-contains", BOB_UID).get()
  );

  // Unfiltered scraping blocked
  await assertFails(aliceDb.collection("splitBills").get());

  // Outsider Eve blocked
  await assertFails(eveDb.collection("splitBills").doc("bill_1").get());

  // Bob CANNOT skip directly to PAID
  await assertFails(
    bobDb.collection("splitBills").doc("bill_1").update({
      participantStatuses: {
        [ALICE_UID]: "PAID",
        [BOB_UID]: "PAID",
      },
      updatedAt: nowMinus(2000),
    })
  );

  // Bob CANNOT tamper totalAmount
  await assertFails(
    bobDb.collection("splitBills").doc("bill_1").update({
      totalAmount: 50000,
      subtotalAmount: 40000,
      updatedAt: nowMinus(2000),
    })
  );

  // Bob marks himself WAITING_CONFIRMATION -> ALLOWED
  await assertSucceeds(
    bobDb.collection("splitBills").doc("bill_1").update({
      participantStatuses: {
        [ALICE_UID]: "PAID",
        [BOB_UID]: "WAITING_CONFIRMATION",
      },
      updatedAt: nowMinus(2000),
    })
  );

  // Alice confirms PAID and closes bill as SETTLED -> ALLOWED
  await assertSucceeds(
    aliceDb.collection("splitBills").doc("bill_1").update({
      participantStatuses: {
        [ALICE_UID]: "PAID",
        [BOB_UID]: "PAID",
      },
      overallStatus: "SETTLED",
      updatedAt: nowMinus(1000),
    })
  );

  // Terminal state lock: no more updates after SETTLED
  await assertFails(
    aliceDb.collection("splitBills").doc("bill_1").update({
      overallStatus: "OPEN",
      updatedAt: nowMinus(500),
    })
  );
});

test("app_config/latest is read-only public get; list, write, and other docs are denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("app_config").doc("latest").set({
      latestVersionCode: 2,
      latestVersionName: "1.1",
      apkDownloadUrl: "https://example.com/lifeledger-1.1.apk",
      releaseNotes: "Pembaruan tema Salo Purple.",
      isForceUpdate: false,
    });
    await ctx.firestore().collection("app_config").doc("internal").set({
      secret: true,
    });
  });

  const unauth = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(unauth.collection("app_config").doc("latest").get());
  await assertSucceeds(aliceDb.collection("app_config").doc("latest").get());
  await assertFails(unauth.collection("app_config").doc("internal").get());
  await assertFails(aliceDb.collection("app_config").doc("internal").get());
  await assertFails(unauth.collection("app_config").get());
  await assertFails(aliceDb.collection("app_config").get());
  await assertFails(
    aliceDb.collection("app_config").doc("latest").update({
      latestVersionCode: 99,
    })
  );
  await assertFails(
    unauth.collection("app_config").doc("latest").set({
      latestVersionCode: 99,
    })
  );
});
