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

test("Anti-cheat: citizens cannot mint excessive coins, teleport villages, or jump house levels", async () => {
  await seedVillageAndRoles();
  const ts = pastDate(1000);
  const citizenDb = testEnv.authenticatedContext(CITIZEN_UID).firestore();

  // Huge coin spike rejected
  await assertFails(citizenDb.collection("users").doc(CITIZEN_UID).update({ coins: 50000, updatedAt: ts }));
  // Valid harvest reward succeeds
  await assertSucceeds(citizenDb.collection("users").doc(CITIZEN_UID).update({ coins: 340, score: 25, xp: 30, wheat: 5, updatedAt: ts }));
  // Teleporting to another village rejected
  await assertFails(citizenDb.collection("users").doc(CITIZEN_UID).update({ villageId: "other_village", updatedAt: ts }));
  // Jumping house level by +5 rejected
  await assertFails(citizenDb.collection("users").doc(CITIZEN_UID).update({ houseLevel: 6, updatedAt: ts }));
});

test("Anti-cheat: fake memberCount inflation, citizen broadcast, and actorRole spoofing are denied", async () => {
  await seedVillageAndRoles();
  const ts = pastDate(1000);
  const citizenDb = testEnv.authenticatedContext(CITIZEN_UID).firestore();

  // Citizen cannot inflate memberCount directly
  await assertFails(citizenDb.collection("villages").doc(VILLAGE_ID).update({ memberCount: 4, stateVersion: 2, updatedAt: ts }));
  // Citizen cannot broadcast 'all' notification
  await assertFails(
    citizenDb.collection("villages").doc(VILLAGE_ID).collection("notifications").doc("ntf_fake").set({
      villageId: VILLAGE_ID,
      recipientId: "all",
      title: "جعلی",
      body: "اعلان جعلی",
      category: "info",
      readFlag: false,
      createdAt: ts,
    })
  );
  // Citizen cannot spoof leader actorRole in eventLog
  await assertFails(
    citizenDb.collection("villages").doc(VILLAGE_ID).collection("eventLog").doc("ev_spoof").set({
      eventId: "ev_spoof",
      eventType: "leader.grant.v1",
      occurredAt: ts,
      actorId: CITIZEN_UID,
      actorRole: "leader",
      villageId: VILLAGE_ID,
      entityType: "user",
      entityId: CITIZEN_UID,
      action: "grant",
      actionParams: {},
      stateBefore: {},
      stateAfter: {},
      context: {},
      outcome: "success",
      outcomeReason: "ok",
      rewards: {},
      cost: {},
      sessionId: "sess_1",
      deviceInfo: "Android/API34",
      correlationId: "corr_1",
      causationId: "",
      schemaVersion: "1.0",
      source: "client",
      semanticLabel: "spoof",
      rewardSignal: 1.0,
    })
  );
});

test("Global Admin requires verified email; root admin manages allowlist and cross-village data", async () => {
  await seedVillageAndRoles();
  const ts = pastDate(1000);

  const unverifiedRoot = testEnv.authenticatedContext("root_unv", {
    email: "ariyaarmoon@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(unverifiedRoot.collection("systemConfig").doc("admins").get());
  await assertFails(unverifiedRoot.collection("users").get());

  const verifiedRoot = testEnv.authenticatedContext("root_ok", {
    email: "ariyaarmoon@gmail.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    verifiedRoot.collection("systemConfig").doc("admins").set({
      adminEmails: ["co-admin@example.com"],
      adminUids: ["co_admin_uid"],
      updatedBy: "root_ok",
      updatedAt: ts,
    })
  );
  await assertSucceeds(verifiedRoot.collection("users").get());
  await assertSucceeds(verifiedRoot.collection("villages").doc(VILLAGE_ID).update({ season: "autumn", stateVersion: 2, updatedAt: ts }));

  // PII remains private even from verified global admin
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("userProfilesPrivate").doc(CITIZEN_UID).set({
      userId: CITIZEN_UID,
      email: "hidden@example.com",
      fullName: "نام خصوصی",
      createdAt: ts,
      updatedAt: ts,
    });
  });
  await assertFails(verifiedRoot.collection("userProfilesPrivate").doc(CITIZEN_UID).get());
  await assertFails(verifiedRoot.collection("userProfilesPrivate").get());

  // Allowlisted secondary admin gets cross-village read but cannot edit allowlist
  const coAdmin = testEnv.authenticatedContext("co_admin_uid", {
    email: "co-admin@example.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(coAdmin.collection("villages").get());
  await assertFails(
    coAdmin.collection("systemConfig").doc("admins").update({
      adminEmails: ["hacker@example.com"],
      updatedBy: "co_admin_uid",
      updatedAt: ts,
    })
  );
});

test("Plot purchase enforces atomic coin deduction and vote ID uniqueness is enforced", async () => {
  await seedVillageAndRoles();
  const ts = pastDate(1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("villages").doc(VILLAGE_ID).collection("plots").doc("plot_1_0").set({
      villageId: VILLAGE_ID,
      gridX: 1,
      gridY: 0,
      ownerId: "",
      ownerName: "",
      status: "empty_public",
      landLevel: 1,
      cropType: "none",
      plantedAtMs: 0,
      readyAtMs: 0,
      watered: false,
      houseLevel: 0,
      priceCoins: 100,
      createdAt: ts,
      updatedAt: ts,
    });
  });
  const citizenDb = testEnv.authenticatedContext(CITIZEN_UID).firestore();
  // Free plot claim without coin deduction fails
  await assertFails(
    citizenDb.collection("villages").doc(VILLAGE_ID).collection("plots").doc("plot_1_0").update({
      ownerId: CITIZEN_UID,
      ownerName: "شهروند",
      status: "owned",
      updatedAt: ts,
    })
  );
  // Atomic batch deducting 100 coins succeeds
  const batch = citizenDb.batch();
  batch.update(citizenDb.collection("villages").doc(VILLAGE_ID).collection("plots").doc("plot_1_0"), {
    ownerId: CITIZEN_UID,
    ownerName: "شهروند",
    status: "owned",
    updatedAt: ts,
  });
  batch.update(citizenDb.collection("users").doc(CITIZEN_UID), {
    coins: 150,
    updatedAt: ts,
  });
  await assertSucceeds(batch.commit());

  // Non-deterministic vote ID fails
  await assertFails(
    citizenDb.collection("villages").doc(VILLAGE_ID).collection("votes").doc("random_vote_99").set({
      villageId: VILLAGE_ID,
      proposalId: "prp_1",
      userId: CITIZEN_UID,
      choice: "yes",
      createdAt: ts,
    })
  );
  // Deterministic vote ID succeeds
  await assertSucceeds(
    citizenDb.collection("villages").doc(VILLAGE_ID).collection("votes").doc(`prp_1_${CITIZEN_UID}`).set({
      villageId: VILLAGE_ID,
      proposalId: "prp_1",
      userId: CITIZEN_UID,
      choice: "yes",
      createdAt: ts,
    })
  );
});

test("Atomic village join binds memberCount increment to user villageId transition", async () => {
  await seedVillageAndRoles();
  const ts = pastDate(1000);
  const joinerId = "joiner_09";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(joinerId).set({
      userId: joinerId,
      displayName: "تازه‌وارد",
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
    });
  });
  const joinerDb = testEnv.authenticatedContext(joinerId).firestore();
  const batch = joinerDb.batch();
  batch.update(joinerDb.collection("users").doc(joinerId), {
    villageId: VILLAGE_ID,
    updatedAt: ts,
  });
  batch.update(joinerDb.collection("villages").doc(VILLAGE_ID), {
    memberCount: 4,
    stateVersion: 2,
    updatedAt: ts,
  });
  await assertSucceeds(batch.commit());
});

test("Isometric buildings: owner can place and upgrade by +1, cannot jump buildingLevel by +2", async () => {
  await seedVillageAndRoles();
  const ts = pastDate(1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("villages").doc(VILLAGE_ID).collection("plots").doc("plot_0_1").set({
      villageId: VILLAGE_ID,
      gridX: 0,
      gridY: 1,
      ownerId: CITIZEN_UID,
      ownerName: "شهروند",
      status: "owned",
      landLevel: 1,
      cropType: "none",
      plantedAtMs: 0,
      readyAtMs: 0,
      watered: false,
      houseLevel: 0,
      priceCoins: 115,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const citizenDb = testEnv.authenticatedContext(CITIZEN_UID).firestore();
  const plotRef = citizenDb.collection("villages").doc(VILLAGE_ID).collection("plots").doc("plot_0_1");

  // Place windcatcher at level 1 -> allowed
  await assertSucceeds(plotRef.update({
    buildingType: "windcatcher",
    buildingLevel: 1,
    updatedAt: ts,
  }));

  // Upgrade jumping +2 levels -> denied
  await assertFails(plotRef.update({
    buildingLevel: 3,
    updatedAt: ts,
  }));

  // Upgrade by +1 -> allowed
  await assertSucceeds(plotRef.update({
    buildingLevel: 2,
    landLevel: 2,
    updatedAt: ts,
  }));
});

test("Isometric swap: atomic swap between own plots succeeds; cross-owner or tampered swaps fail", async () => {
  await seedVillageAndRoles();
  const ts = pastDate(1000);
  const now = Date.now();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const plotsCol = ctx.firestore().collection("villages").doc(VILLAGE_ID).collection("plots");
    await plotsCol.doc("plot_0_1").set({
      villageId: VILLAGE_ID,
      gridX: 0,
      gridY: 1,
      ownerId: CITIZEN_UID,
      ownerName: "شهروند",
      status: "owned",
      landLevel: 2,
      cropType: "none",
      plantedAtMs: 0,
      readyAtMs: 0,
      watered: false,
      houseLevel: 0,
      buildingType: "bazaar",
      buildingLevel: 2,
      priceCoins: 115,
      createdAt: ts,
      updatedAt: ts,
    });
    await plotsCol.doc("plot_2_0").set({
      villageId: VILLAGE_ID,
      gridX: 2,
      gridY: 0,
      ownerId: MAYOR_UID,
      ownerName: "شهردار",
      status: "owned",
      landLevel: 1,
      cropType: "saffron",
      plantedAtMs: now - 4000,
      readyAtMs: now + 30000,
      watered: false,
      houseLevel: 1,
      buildingType: "windcatcher",
      buildingLevel: 1,
      priceCoins: 130,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const citizenDb = testEnv.authenticatedContext(CITIZEN_UID).firestore();
  const plotsCol = citizenDb.collection("villages").doc(VILLAGE_ID).collection("plots");

  // Read plot_0_0 exact timestamps for fair swap
  let plot00;
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    plot00 = (await ctx.firestore().collection("villages").doc(VILLAGE_ID).collection("plots").doc("plot_0_0").get()).data();
  });

  // Valid atomic swap between citizen's own plot_0_0 and plot_0_1
  const validBatch = citizenDb.batch();
  validBatch.update(plotsCol.doc("plot_0_0"), {
    cropType: "none",
    plantedAtMs: 0,
    readyAtMs: 0,
    watered: false,
    houseLevel: 0,
    landLevel: 2,
    buildingType: "bazaar",
    buildingLevel: 2,
    swappedWith: "plot_0_1",
    updatedAt: ts,
  });
  validBatch.update(plotsCol.doc("plot_0_1"), {
    cropType: plot00.cropType,
    plantedAtMs: plot00.plantedAtMs,
    readyAtMs: plot00.readyAtMs,
    watered: plot00.watered,
    houseLevel: plot00.houseLevel,
    landLevel: plot00.landLevel,
    buildingType: "none",
    buildingLevel: 0,
    swappedWith: "plot_0_0",
    updatedAt: ts,
  });
  await assertSucceeds(validBatch.commit());

  // Tampered swap trying to forge higher buildingLevel fails
  const forgedBatch = citizenDb.batch();
  forgedBatch.update(plotsCol.doc("plot_0_1"), {
    cropType: "none",
    plantedAtMs: 0,
    readyAtMs: 0,
    watered: false,
    houseLevel: 0,
    landLevel: 2,
    buildingType: "bazaar",
    buildingLevel: 9,
    swappedWith: "plot_0_0",
    updatedAt: ts,
  });
  forgedBatch.update(plotsCol.doc("plot_0_0"), {
    cropType: plot00.cropType,
    plantedAtMs: plot00.plantedAtMs,
    readyAtMs: plot00.readyAtMs,
    watered: plot00.watered,
    houseLevel: plot00.houseLevel,
    landLevel: plot00.landLevel,
    buildingType: "none",
    buildingLevel: 0,
    swappedWith: "plot_0_1",
    updatedAt: ts,
  });
  await assertFails(forgedBatch.commit());

  // Cross-owner swap with mayor's plot_2_0 fails
  const stealBatch = citizenDb.batch();
  stealBatch.update(plotsCol.doc("plot_0_0"), {
    cropType: "saffron",
    plantedAtMs: now - 4000,
    readyAtMs: now + 30000,
    watered: false,
    houseLevel: 1,
    landLevel: 1,
    buildingType: "windcatcher",
    buildingLevel: 1,
    swappedWith: "plot_2_0",
    updatedAt: ts,
  });
  stealBatch.update(plotsCol.doc("plot_2_0"), {
    cropType: "none",
    plantedAtMs: 0,
    readyAtMs: 0,
    watered: false,
    houseLevel: 0,
    landLevel: 2,
    buildingType: "bazaar",
    buildingLevel: 2,
    swappedWith: "plot_0_0",
    updatedAt: ts,
  });
  await assertFails(stealBatch.commit());

  // Tampered swap trying to shorten crop readyAtMs fails
  const timerCheatBatch = citizenDb.batch();
  timerCheatBatch.update(plotsCol.doc("plot_0_0"), {
    cropType: plot00.cropType,
    plantedAtMs: plot00.plantedAtMs,
    readyAtMs: 0,
    watered: plot00.watered,
    houseLevel: plot00.houseLevel,
    landLevel: plot00.landLevel,
    buildingType: "none",
    buildingLevel: 0,
    swappedWith: "plot_0_1",
    updatedAt: ts,
  });
  timerCheatBatch.update(plotsCol.doc("plot_0_1"), {
    cropType: "none",
    plantedAtMs: 0,
    readyAtMs: 0,
    watered: false,
    houseLevel: 0,
    landLevel: 2,
    buildingType: "bazaar",
    buildingLevel: 2,
    swappedWith: "plot_0_0",
    updatedAt: ts,
  });
  await assertFails(timerCheatBatch.commit());
});

test("Hay Day farms: neighbor can read, water, and like, but cannot steal inventory or alter fields size", async () => {
  await seedVillageAndRoles();
  const ts = pastDate(1000);
  const citizenDb = testEnv.authenticatedContext(CITIZEN_UID).firestore();
  const mayorDb = testEnv.authenticatedContext(MAYOR_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const farmRef = citizenDb.collection("villages").doc(VILLAGE_ID).collection("farms").doc(CITIZEN_UID);

  const starterFarm = {
    ownerId: CITIZEN_UID,
    ownerName: "شهروند",
    villageId: VILLAGE_ID,
    farmLevel: 1,
    xp: 10,
    siloCapacity: 50,
    barnCapacity: 50,
    inventory: { wheat: 6 },
    fieldsRaw: [
      { id: "f_0_0", gridCol: 0, gridRow: 0, cropKey: "wheat", plantedAtMs: Date.now() - 4000, readyAtMs: Date.now() + 20000, watered: false, wateredBy: "" },
      { id: "f_1_0", gridCol: 1, gridRow: 0, cropKey: "none", plantedAtMs: 0, readyAtMs: 0, watered: false, wateredBy: "" },
    ],
    pensRaw: [{ id: "pen_chicken", kind: "chicken", count: 3, status: "hungry", readyAtMs: 0 }],
    machinesRaw: [{ id: "m_mill", kind: "mill", queue: [] }],
    ordersRaw: [],
    likes: 0,
    lastActiveMs: Date.now(),
    truckReturnAtMs: 0,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(farmRef.set(starterFarm));

  // Outsider cannot read farm
  await assertFails(outsiderDb.collection("villages").doc(VILLAGE_ID).collection("farms").doc(CITIZEN_UID).get());
  // Neighbor (mayor) can read, water, and like
  const neighborRef = mayorDb.collection("villages").doc(VILLAGE_ID).collection("farms").doc(CITIZEN_UID);
  await assertSucceeds(neighborRef.get());
  await assertSucceeds(neighborRef.update({
    fieldsRaw: [
      { ...starterFarm.fieldsRaw[0], watered: true, wateredBy: MAYOR_UID },
      starterFarm.fieldsRaw[1],
    ],
    updatedAt: ts,
  }));
  await assertSucceeds(neighborRef.update({ likes: 1, updatedAt: ts }));
  // Neighbor cannot overwrite inventory
  await assertFails(neighborRef.update({ inventory: { wheat: 999 }, updatedAt: ts }));
  // Neighbor cannot jump likes by +10
  await assertFails(neighborRef.update({ likes: 11, updatedAt: ts }));
  // Neighbor cannot delete fields
  await assertFails(neighborRef.update({ fieldsRaw: [], updatedAt: ts }));
});

test("Roadside shop: atomic purchase succeeds with coin deduction, free grab and seller self-buy fail", async () => {
  await seedVillageAndRoles();
  const ts = pastDate(1000);
  const citizenDb = testEnv.authenticatedContext(CITIZEN_UID).firestore();
  const mayorDb = testEnv.authenticatedContext(MAYOR_UID).firestore();

  const listingRef = citizenDb.collection("villages").doc(VILLAGE_ID).collection("roadsideListings").doc("rs_001");
  await assertSucceeds(listingRef.set({
    villageId: VILLAGE_ID,
    sellerId: CITIZEN_UID,
    sellerName: "شهروند",
    itemKey: "bread",
    quantity: 2,
    priceCoins: 80,
    status: "open",
    buyerId: "",
    buyerName: "",
    createdAt: ts,
    updatedAt: ts,
  }));

  // Seller cannot self-buy
  await assertFails(listingRef.update({ status: "sold", buyerId: CITIZEN_UID, buyerName: "شهروند", updatedAt: ts }));
  // Buyer cannot grab without paying coins
  const mayorListingRef = mayorDb.collection("villages").doc(VILLAGE_ID).collection("roadsideListings").doc("rs_001");
  await assertFails(mayorListingRef.update({ status: "sold", buyerId: MAYOR_UID, buyerName: "شهردار", updatedAt: ts }));

  // Atomic purchase deducting 80 coins succeeds
  const batch = mayorDb.batch();
  batch.update(mayorListingRef, { status: "sold", buyerId: MAYOR_UID, buyerName: "شهردار", updatedAt: ts });
  batch.update(mayorDb.collection("users").doc(MAYOR_UID), { coins: 170, score: 15, updatedAt: ts });
  await assertSucceeds(batch.commit());
});


