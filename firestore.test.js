const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const LEADER_UID = "leader_01";
const MAYOR_UID = "mayor_02";
const CITIZEN_UID = "citizen_03";
const OUTSIDER_UID = "outsider_04";
const VILLAGE_ID = "shahryar_01";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(ms = 2000) {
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

async function seedVillageAndRoles() {
  const ts = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("villages").doc(VILLAGE_ID).set({
      villageId: VILLAGE_ID,
      name: "باغ‌شهر شهریار",
      code: "SHAHR1",
      leaderId: LEADER_UID,
      mayorId: MAYOR_UID,
      biome: "zagros",
      season: "spring",
      weather: "sunny",
      budget: 1500,
      publicPlotQuota: 4,
      publicPlotsAllocated: 0,
      taxRate: 5,
      rulesNote: "همکاری و آبیاری همسایه‌ها پاداش دارد.",
      stateVersion: 1,
      memberCount: 3,
      createdAt: ts,
      updatedAt: ts,
    });
    const baseUser = (uid, name, role) => ({
      userId: uid,
      displayName: name,
      role,
      villageId: VILLAGE_ID,
      coins: 250,
      score: 10,
      xp: 10,
      energy: 100,
      wheat: 2,
      saffron: 0,
      olive: 0,
      pomegranate: 0,
      houseLevel: 1,
      accountStatus: "active",
      mutedUntilMs: 0,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(LEADER_UID).set(baseUser(LEADER_UID, "رهبر", "leader"));
    await db.collection("users").doc(MAYOR_UID).set(baseUser(MAYOR_UID, "شهردار", "mayor"));
    await db.collection("users").doc(CITIZEN_UID).set(baseUser(CITIZEN_UID, "شهروند", "citizen"));
    await db.collection("villages").doc(VILLAGE_ID).collection("plots").doc("plot_0_0").set({
      villageId: VILLAGE_ID,
      gridX: 0,
      gridY: 0,
      ownerId: CITIZEN_UID,
      ownerName: "شهروند",
      status: "owned",
      landLevel: 1,
      cropType: "wheat",
      plantedAtMs: Date.now() - 5000,
      readyAtMs: Date.now() + 60000,
      watered: false,
      houseLevel: 1,
      priceCoins: 100,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users cannot read or write village data", async () => {
  await seedVillageAndRoles();
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("villages").doc(VILLAGE_ID).get());
  await assertFails(db.collection("users").doc(CITIZEN_UID).get());
});

test("PII isolation: only owner can read or delete userProfilesPrivate", async () => {
  const ts = pastDate(5000);
  const aliceDb = testEnv.authenticatedContext(CITIZEN_UID).firestore();
  const leaderDb = testEnv.authenticatedContext(LEADER_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("userProfilesPrivate").doc(CITIZEN_UID).set({
      userId: CITIZEN_UID,
      email: "citizen@example.com",
      fullName: "علی روستایی",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(leaderDb.collection("userProfilesPrivate").doc(CITIZEN_UID).get());
  await assertSucceeds(aliceDb.collection("userProfilesPrivate").doc(CITIZEN_UID).delete());
});

test("Users cannot self-assign leader role or starter riches on create", async () => {
  const ts = pastDate(2000);
  const db = testEnv.authenticatedContext("new_user").firestore();
  await assertFails(
    db.collection("users").doc("new_user").set({
      userId: "new_user",
      displayName: "هکر",
      role: "leader",
      villageId: "",
      coins: 99999,
      score: 500,
      xp: 0,
      energy: 100,
      wheat: 0,
      saffron: 0,
      olive: 0,
      pomegranate: 0,
      houseLevel: 1,
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.collection("users").doc("new_user").set({
      userId: "new_user",
      displayName: "سارا",
      role: "citizen",
      villageId: "",
      coins: 250,
      score: 0,
      xp: 0,
      energy: 100,
      wheat: 0,
      saffron: 0,
      olive: 0,
      pomegranate: 0,
      houseLevel: 1,
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("EventLog and LedgerEntries are strictly append-only (no update/delete)", async () => {
  await seedVillageAndRoles();
  const ts = pastDate(2000);
  const citizenDb = testEnv.authenticatedContext(CITIZEN_UID).firestore();
  const leaderDb = testEnv.authenticatedContext(LEADER_UID).firestore();

  const evRef = citizenDb.collection("villages").doc(VILLAGE_ID).collection("eventLog").doc("ev_001");
  await assertSucceeds(
    evRef.set({
      eventId: "ev_001",
      eventType: "plot.planted.v1",
      occurredAt: ts,
      actorId: CITIZEN_UID,
      actorRole: "citizen",
      villageId: VILLAGE_ID,
      entityType: "plot",
      entityId: "plot_0_0",
      action: "plant",
      actionParams: { crop: "wheat" },
      stateBefore: { cropType: "none" },
      stateAfter: { cropType: "wheat" },
      context: { season: "spring", weather: "sunny" },
      outcome: "success",
      outcomeReason: "planted",
      rewards: { xp: 5 },
      cost: { coins: 15 },
      sessionId: "sess_1",
      deviceInfo: "Android/API34",
      correlationId: "corr_1",
      causationId: "",
      schemaVersion: "1.0",
      source: "client",
      semanticLabel: "farming_decision",
      rewardSignal: 1.5,
    })
  );
  // Even Leader cannot update or delete an event
  await assertFails(leaderDb.collection("villages").doc(VILLAGE_ID).collection("eventLog").doc("ev_001").update({ outcome: "failure" }));
  await assertFails(leaderDb.collection("villages").doc(VILLAGE_ID).collection("eventLog").doc("ev_001").delete());

  // Outsider cannot read village eventLog; Citizen can only query own actorId
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  await assertFails(outsiderDb.collection("villages").doc(VILLAGE_ID).collection("eventLog").doc("ev_001").get());
  await assertSucceeds(citizenDb.collection("villages").doc(VILLAGE_ID).collection("eventLog").where("actorId", "==", CITIZEN_UID).get());
  await assertSucceeds(leaderDb.collection("villages").doc(VILLAGE_ID).collection("eventLog").get());
});

test("Mayor cannot issue permanent_ban or mint coins, while Leader can", async () => {
  await seedVillageAndRoles();
  const ts = pastDate(1000);
  const mayorDb = testEnv.authenticatedContext(MAYOR_UID).firestore();
  const leaderDb = testEnv.authenticatedContext(LEADER_UID).firestore();

  await assertFails(
    mayorDb.collection("villages").doc(VILLAGE_ID).collection("punishments").doc("pun_1").set({
      villageId: VILLAGE_ID,
      targetUserId: CITIZEN_UID,
      targetName: "شهروند",
      issuedBy: MAYOR_UID,
      issuedByRole: "mayor",
      punishmentType: "permanent_ban",
      durationHours: 0,
      fineCoins: 0,
      reason: "تخلف",
      appealText: "",
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    mayorDb.collection("villages").doc(VILLAGE_ID).collection("punishments").doc("pun_2").set({
      villageId: VILLAGE_ID,
      targetUserId: CITIZEN_UID,
      targetName: "شهروند",
      issuedBy: MAYOR_UID,
      issuedByRole: "mayor",
      punishmentType: "fine",
      durationHours: 24,
      fineCoins: 20,
      reason: "تخلف از سهمیه آب",
      appealText: "",
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Mayor cannot mint coins/score on citizen
  await assertFails(mayorDb.collection("users").doc(CITIZEN_UID).update({ coins: 5000, updatedAt: ts }));
  // Leader can grant coins/score
  await assertSucceeds(leaderDb.collection("users").doc(CITIZEN_UID).update({ coins: 500, score: 50, updatedAt: ts }));
});

test("LedgerEntry cannot be overwritten (idempotency enforced)", async () => {
  await seedVillageAndRoles();
  const ts = pastDate(1000);
  const citizenDb = testEnv.authenticatedContext(CITIZEN_UID).firestore();
  const ref = citizenDb.collection("villages").doc(VILLAGE_ID).collection("ledgerEntries").doc("idem_123");
  const payload = {
    villageId: VILLAGE_ID,
    idempotencyKey: "idem_123",
    actorId: CITIZEN_UID,
    targetUserId: CITIZEN_UID,
    entryType: "seed_purchase",
    coinsDelta: -15,
    scoreDelta: 2,
    budgetDelta: 5,
    reason: "خرید بذر گندم",
    correlationId: "corr_1",
    createdAt: ts,
  };
  await assertSucceeds(ref.set(payload));
  await assertFails(ref.update({ coinsDelta: 999 }));
  await assertFails(ref.delete());
});

test("Future timestamp injection is rejected", async () => {
  await seedVillageAndRoles();
  const future = new Date(Date.now() + 60000);
  const citizenDb = testEnv.authenticatedContext(CITIZEN_UID).firestore();
  await assertFails(
    citizenDb.collection("villages").doc(VILLAGE_ID).collection("chatMessages").doc("msg_future").set({
      villageId: VILLAGE_ID,
      senderId: CITIZEN_UID,
      senderName: "شهروند",
      senderRole: "citizen",
      text: "سلام",
      createdAt: future,
    })
  );
});
