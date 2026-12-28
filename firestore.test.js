const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_harvest_1";
const BOB_UID = "bob_harvest_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validPlayerSavePayload(uid, createdDate, updatedDate = createdDate) {
  return {
    userId: uid,
    displayName: "Coltivatore Pro",
    cash: 25.0,
    lifetimeEarnings: 25.0,
    totalEarningsAllTime: 25.0,
    storedCarrots: 0.0,
    storedCrystalRoots: 0.0,
    storedBitShards: 0.0,
    totalHarvested: 0.0,
    quantumCores: 0,
    hardForkCount: 0,
    currentBiomeTier: 0,
    bestCombo: 0,
    discoveredRelicsCount: 0,
    autoSellEnabled: false,
    upgrades: { scythe_radius: 1, drone_fleet: 1 },
    createdAt: createdDate,
    updatedAt: updatedDate,
  };
}

function validRelicPayload(relicKey, createdDate) {
  return {
    relicKey,
    title: "Chiave Genesi 2009",
    rarity: "LEGGENDARIO",
    bonusLabel: "+35% Valore Vendita",
    bonusMultiplier: 0.35,
    foundEpoch: 0,
    createdAt: createdDate,
    updatedAt: createdDate,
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

test("Unauthenticated user: denied read/write on users and relics", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validPlayerSavePayload(ALICE_UID, now))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("relics").get()
  );
});

test("Owner: valid Kotlin create & partial update payloads succeed on /users/{uid}", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validPlayerSavePayload(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).get()
  );

  // Mirrors GameRepository.savePlayerProgress partial update (createdAt and userId immutable)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Coltivatore Pro",
      cash: 1450.5,
      lifetimeEarnings: 2400.0,
      totalEarningsAllTime: 2400.0,
      storedCarrots: 84.2,
      storedCrystalRoots: 12.0,
      storedBitShards: 3.5,
      totalHarvested: 99.7,
      quantumCores: 0,
      hardForkCount: 0,
      currentBiomeTier: 1,
      bestCombo: 24,
      discoveredRelicsCount: 1,
      autoSellEnabled: true,
      upgrades: { scythe_radius: 3, drone_fleet: 2, auto_broker: 1 },
      updatedAt: updated,
    })
  );
});

test("Security bounds: reject cross-user access, ghost fields, immutable mutation, future timestamps, and listing /users", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set(validPlayerSavePayload(BOB_UID, created));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Cross-user read & write blocked
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ cash: 999999 }));
  // Listing top-level users blocked
  await assertFails(aliceDb.collection("users").get());

  // Ghost field rejected on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validPlayerSavePayload(ALICE_UID, created),
      isAdmin: true,
    })
  );

  // Future timestamp rejected
  const futureDate = new Date(Date.now() + 60000);
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validPlayerSavePayload(ALICE_UID, futureDate))
  );

  // Negative cash rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validPlayerSavePayload(ALICE_UID, created),
      cash: -10.0,
    })
  );

  // Create valid doc, then attempt immutable createdAt overwrite
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validPlayerSavePayload(ALICE_UID, created))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Relics subcollection: owner create/list/get succeed; cross-user and invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Empty subcollection list query succeeds (no existing() access in allow list)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("relics").get());

  // Valid Kotlin create payload (no `id` key because @DocumentId is used)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("relics").doc("genesis_key")
      .set(validRelicPayload("genesis_key", now))
  );

  // Extra `id` key rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("relics").doc("satoshi_root")
      .set({ ...validRelicPayload("satoshi_root", now), id: "satoshi_root" })
  );

  // Invalid rarity enum rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("relics").doc("bad_relic")
      .set({ ...validRelicPayload("bad_relic", now), rarity: "ULTRA_HACK" })
  );

  // Cross-user read/list/write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("relics").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("relics").doc("genesis_key").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("relics").doc("stolen")
      .set(validRelicPayload("stolen", now))
  );
});
