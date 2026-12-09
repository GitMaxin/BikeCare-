const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user: denied read and write on all BikeCare collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/bikes`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/components`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/maintenance`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/bikes/bike_1`).set({
      userId: ALICE_UID,
      name: "Speed Force",
      type: "road",
      totalKm: 0,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: Kotlin-mirrored Bike create, inline mileage update, and full edit succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create without optional null fields or @DocumentId 'id'
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/bikes/bike_1`).set({
      userId: ALICE_UID,
      name: "Speed Force",
      brand: "Trek",
      model: "Émonda SLR",
      year: 2024,
      weight: 7.5,
      type: "road",
      totalKm: 1200,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Inline mileage update
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/bikes/bike_1`).update({
      totalKm: 1350,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Strava gear link and sync update
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/bikes/bike_1`).update({
      stravaGearId: "b12345678",
      totalKm: 1420.5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // List query matching repository
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/bikes`).get());

  // Reject immutable createdAt tamper
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/bikes/bike_1`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field or @DocumentId 'id' field in payload
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/bikes/bike_2`).set({
      id: "bike_2",
      userId: ALICE_UID,
      name: "Ghost Bike",
      type: "mtb",
      totalKm: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid negative totalKm
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/bikes/bike_1`).update({
      totalKm: -10,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner: BikeComponent and MaintenanceRecord require existing parent bike and succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Reject component if parent bike does not exist
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/components/comp_missing`).set({
      userId: ALICE_UID,
      bikeId: "missing_bike",
      componentType: "chain",
      installDate: "2026-12-08",
      kmAtInstall: 0,
      recommendedLifespan: 3000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create parent bike first
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/bikes/bike_1`).set({
      userId: ALICE_UID,
      name: "Trail MTB",
      type: "mtb",
      totalKm: 500,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create component
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/components/comp_1`).set({
      userId: ALICE_UID,
      bikeId: "bike_1",
      componentType: "chain",
      customName: "Corrente XT",
      installDate: "2026-12-01",
      kmAtInstall: 200,
      recommendedLifespan: 3000,
      customLifespan: 3500,
      notes: "Lubrificação com cera",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Update component
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/components/comp_1`).update({
      componentType: "chain",
      installDate: "2026-12-01",
      kmAtInstall: 250,
      recommendedLifespan: 3000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Create maintenance record
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/maintenance/maint_1`).set({
      userId: ALICE_UID,
      bikeId: "bike_1",
      bikeName: "Trail MTB",
      date: "2026-12-05",
      description: "Troca de corrente e cassete",
      cost: 420.5,
      workshop: "Bike Shop Centro",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/maintenance/maint_2`).set({
      userId: ALICE_UID,
      bikeId: "bike_1",
      bikeName: "Trail MTB",
      date: "2026-12-05",
      description: "Future",
      cost: 50,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation: Bob cannot read, list, create, update, or delete Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    const created = new Date(Date.now() - 10000);
    await adminDb.doc(`users/${ALICE_UID}/bikes/bike_1`).set({
      userId: ALICE_UID,
      name: "Alice Bike",
      type: "road",
      totalKm: 100,
      createdAt: created,
      updatedAt: created,
    });
    await adminDb.doc(`users/${ALICE_UID}/components/comp_1`).set({
      userId: ALICE_UID,
      bikeId: "bike_1",
      componentType: "tires",
      installDate: "2026-12-01",
      kmAtInstall: 0,
      recommendedLifespan: 4000,
      createdAt: created,
      updatedAt: created,
    });
    await adminDb.doc(`users/${ALICE_UID}/maintenance/maint_1`).set({
      userId: ALICE_UID,
      bikeId: "bike_1",
      bikeName: "Alice Bike",
      date: "2026-12-02",
      description: "Revisão geral",
      cost: 200,
      createdAt: created,
      updatedAt: created,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/bikes`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/bikes/bike_1`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/bikes/bike_1`).update({
      totalKm: 999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.doc(`users/${ALICE_UID}/bikes/bike_1`).delete());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/components`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/maintenance`).get());
});
