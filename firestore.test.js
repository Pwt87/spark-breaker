const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_player_01";
const BOB_UID = "bob_player_02";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Neon Player",
    countryCode: "IN",
    bestScore: 1450,
    bestWave: 12,
    gamesPlayed: 3,
    totalScore: 3100,
    totalWaves: 29,
    selectedSkin: "neon",
    ownedSkins: ["neon", "wood", "air_balloon"],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validRunPayload(uid, overrides = {}) {
  return {
    userId: uid,
    score: 1450,
    wave: 12,
    maxBalls: 19,
    skinKey: "neon",
    usedContinue: false,
    createdAt: new Date(Date.now() - 1000),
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

test("Unauthenticated users cannot read or write profiles or runs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("runs").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("runs").doc("run_1").set(validRunPayload(ALICE_UID))
  );
});

test("Authenticated owner can create and update their player profile with valid payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));

  // Partial update: record new run stats
  await assertSucceeds(
    profileRef.update({
      bestScore: 2800,
      bestWave: 21,
      gamesPlayed: 4,
      totalScore: 5900,
      totalWaves: 50,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Partial update: equip and sync purchased skin
  await assertSucceeds(
    profileRef.update({
      selectedSkin: "diamond",
      ownedSkins: ["neon", "wood", "air_balloon", "diamond"],
      updatedAt: new Date(Date.now() - 250),
    })
  );

  await assertSucceeds(profileRef.get());
});

test("Profile security guards reject ghost fields, immutable createdAt changes, invalid skins, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  // Reject ghost field / @DocumentId 'id' on create
  await assertFails(
    profileRef.set(validProfilePayload(ALICE_UID, { isAdmin: true }))
  );
  await assertFails(
    profileRef.set(validProfilePayload(ALICE_UID, { id: ALICE_UID }))
  );
  // Reject invalid skin key
  await assertFails(
    profileRef.set(validProfilePayload(ALICE_UID, { selectedSkin: "hacked_skin" }))
  );
  // Reject future timestamp
  await assertFails(
    profileRef.set(validProfilePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Create valid profile first
  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));

  // Reject mutating immutable createdAt
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject value poisoning (negative score / oversized displayName)
  await assertFails(
    profileRef.update({
      bestScore: -10,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    profileRef.update({
      displayName: "x".repeat(80),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user isolation blocks reading or writing another player's profile or runs", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID));
    await db.collection("users").doc(BOB_UID).collection("runs").doc("bob_run_1").set(validRunPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ bestScore: 999999 }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("runs").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("runs").doc("bob_run_1").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("runs").doc("spoof_run").set(validRunPayload(ALICE_UID))
  );
});

test("Authenticated owner can log runs and query their own run history ordered by createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const runsCol = aliceDb.collection("users").doc(ALICE_UID).collection("runs");

  await assertSucceeds(runsCol.doc("run_001").set(validRunPayload(ALICE_UID, { score: 1200, wave: 10 })));
  await assertSucceeds(
    runsCol.doc("run_002").set(validRunPayload(ALICE_UID, { score: 3450, wave: 22, skinKey: "diamond", usedContinue: true }))
  );

  // Mirrors Kotlin repository query: collection("users").document(uid).collection("runs").orderBy("createdAt", DESCENDING).limit(20)
  await assertSucceeds(runsCol.orderBy("createdAt", "desc").limit(20).get());

  // Runs are append-only (updates forbidden)
  await assertFails(runsCol.doc("run_001").update({ score: 999999 }));

  // Reject ghost field or spoofed userId on run creation
  await assertFails(runsCol.doc("run_bad_uid").set(validRunPayload(BOB_UID)));
  await assertFails(runsCol.doc("run_ghost").set(validRunPayload(ALICE_UID, { extra: "nope" })));
});
