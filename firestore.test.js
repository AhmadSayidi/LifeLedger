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
const ALICE_CODE = "LL-AL1C3";
const BOB_CODE = "LL-B0B45";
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
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("friends").get()
  );
  await assertFails(
    unauth.collection("public_profiles").doc(ALICE_CODE).set({
      userId: ALICE_UID,
      friendCode: ALICE_CODE,
      displayName: "Anon",
      level: 1,
      totalXp: 0,
      weeklyXp: 0,
      currentStreak: 0,
      weekKey: WEEK_KEY,
      updatedAt: nowMinus(),
    })
  );
});

test("Private user profile: owner CRUD works; cross-user read/write & ghost fields denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = nowMinus(10000);

  // Valid create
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

  // Owner read & partial update
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice K.",
      level: 4,
      totalXp: 450,
      weeklyXp: 250,
      currentStreak: 6,
      weekKey: WEEK_KEY,
      updatedAt: nowMinus(1000),
    })
  );

  // Cross-user read & write blocked (PII email protected)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      weeklyXp: 9999,
      updatedAt: nowMinus(500),
    })
  );

  // Immutable friendCode mutation blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      friendCode: "LL-HACK1",
      updatedAt: nowMinus(500),
    })
  );

  // Immutable createdAt mutation blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: nowMinus(500),
      updatedAt: nowMinus(500),
    })
  );

  // Ghost financial field blocked
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      friendCode: BOB_CODE,
      level: 1,
      totalXp: 0,
      weeklyXp: 0,
      currentStreak: 0,
      weekKey: WEEK_KEY,
      balance: 5000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Future timestamp blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyXp: 300,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Public profiles: exact friendCode lookup works; scraping list & hijack blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    bobDb.collection("public_profiles").doc(BOB_CODE).set({
      userId: BOB_UID,
      friendCode: BOB_CODE,
      displayName: "Bob",
      level: 5,
      totalXp: 700,
      weeklyXp: 180,
      currentStreak: 7,
      weekKey: WEEK_KEY,
      updatedAt: nowMinus(5000),
    })
  );

  // Alice can lookup Bob by exact friendCode
  await assertSucceeds(aliceDb.collection("public_profiles").doc(BOB_CODE).get());

  // Unfiltered list scraping blocked
  await assertFails(aliceDb.collection("public_profiles").get());

  // Owner-filtered list succeeds
  await assertSucceeds(
    bobDb.collection("public_profiles").where("userId", "==", BOB_UID).get()
  );

  // Alice cannot update/hijack Bob's public profile
  await assertFails(
    aliceDb.collection("public_profiles").doc(BOB_CODE).update({
      weeklyXp: 0,
      updatedAt: nowMinus(1000),
    })
  );

  // Email PII strictly forbidden on public_profiles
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
      updatedAt: nowMinus(1000),
    })
  );
});

test("Friends subcollection: requires existing public profile, prevents self-add & cross-user access", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("public_profiles").doc(BOB_CODE).set({
      userId: BOB_UID,
      friendCode: BOB_CODE,
      displayName: "Bob",
      level: 5,
      totalXp: 700,
      weeklyXp: 180,
      currentStreak: 7,
      weekKey: WEEK_KEY,
      updatedAt: nowMinus(5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const added = nowMinus(2000);

  // Valid friend add when public profile exists
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("friends")
      .doc(BOB_UID)
      .set({
        friendUid: BOB_UID,
        friendCode: BOB_CODE,
        displayName: "Bob",
        level: 5,
        totalXp: 700,
        weeklyXp: 180,
        currentStreak: 7,
        weekKey: WEEK_KEY,
        addedAt: added,
        updatedAt: added,
      })
  );

  // Owner can list friends (including when empty)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").get()
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("friends").get()
  );

  // Cross-user cannot read or delete Alice's friends
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("friends").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("friends")
      .doc(BOB_UID)
      .delete()
  );

  // Self-add blocked
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("friends")
      .doc(ALICE_UID)
      .set({
        friendUid: ALICE_UID,
        friendCode: ALICE_CODE,
        displayName: "Self",
        level: 1,
        totalXp: 0,
        weeklyXp: 0,
        currentStreak: 0,
        weekKey: WEEK_KEY,
        addedAt: added,
        updatedAt: added,
      })
  );

  // Adding non-existent friend code blocked by exists()
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("friends")
      .doc("ghost_uid_999")
      .set({
        friendUid: "ghost_uid_999",
        friendCode: "LL-ZZZZZ",
        displayName: "Ghost",
        level: 1,
        totalXp: 0,
        weeklyXp: 0,
        currentStreak: 0,
        weekKey: WEEK_KEY,
        addedAt: added,
        updatedAt: added,
      })
  );

  // Owner partial cache refresh succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("friends")
      .doc(BOB_UID)
      .update({
        displayName: "Bob M.",
        level: 6,
        totalXp: 850,
        weeklyXp: 230,
        currentStreak: 8,
        weekKey: WEEK_KEY,
        updatedAt: nowMinus(500),
      })
  );

  // Owner can remove friend
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("friends")
      .doc(BOB_UID)
      .delete()
  );
});
