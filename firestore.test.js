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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/workers`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/attendance`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/payments`).get());

  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/workers`).doc("w_1").set({
      userId: ALICE_UID,
      name: "Raju",
      role: "Mason",
      dailyRate: 800,
      overtimeHourlyRate: 150,
      status: "ACTIVE",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("UserPreferences: owner can create/update/read; cross-user and list denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      currencySymbol: "₹",
      standardShiftHours: 8,
      defaultOtMultiplier: 1.5,
      businessName: "Sunrise Builders",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currencySymbol: "$",
      standardShiftHours: 9,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp & ghost fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Workers: owner create, partial update, list, delete succeed; invalid & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Valid create (no @DocumentId `id` field, optional `phone` included)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/workers`).doc("w_1").set({
      userId: ALICE_UID,
      name: "Mahesh Kumar",
      role: "Mason",
      phone: "9876543210",
      dailyRate: 850.0,
      overtimeHourlyRate: 150.0,
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid list query
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/workers`).get());

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/workers`).doc("w_1").update({
      dailyRate: 900.0,
      status: "INACTIVE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject adding @DocumentId `id` field inside document body
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/workers`).doc("w_2").set({
      id: "w_2",
      userId: ALICE_UID,
      name: "Suresh",
      role: "Helper",
      dailyRate: 600.0,
      overtimeHourlyRate: 100.0,
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject invalid rate or ghost field
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/workers`).doc("w_3").set({
      userId: ALICE_UID,
      name: "Negative Rate",
      role: "Helper",
      dailyRate: -100,
      overtimeHourlyRate: 50,
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection(`users/${ALICE_UID}/workers`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/workers`).doc("w_1").get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/workers`).doc("w_1").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/workers`).doc("w_1").delete());

  // Owner delete succeeds
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/workers`).doc("w_1").delete());
});

test("Attendance: requires existing worker, enforces monthKey parity and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Creating attendance for non-existent worker fails
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/attendance`).doc("missing_2026-11-28").set({
      userId: ALICE_UID,
      workerId: "missing",
      workerName: "Ghost",
      dateKey: "2026-11-28",
      monthKey: "2026-11",
      dayStatus: "PRESENT",
      dayFraction: 1.0,
      overtimeHours: 2.0,
      dailyRateSnapshot: 800.0,
      overtimeRateSnapshot: 150.0,
      earnedAmount: 1100.0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Create worker first
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/workers`).doc("w_1").set({
      userId: ALICE_UID,
      name: "Mahesh Kumar",
      role: "Mason",
      dailyRate: 800.0,
      overtimeHourlyRate: 150.0,
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid attendance create
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/attendance`).doc("w_1_2026-11-28").set({
      userId: ALICE_UID,
      workerId: "w_1",
      workerName: "Mahesh Kumar",
      dateKey: "2026-11-28",
      monthKey: "2026-11",
      dayStatus: "PRESENT",
      dayFraction: 1.0,
      overtimeHours: 2.5,
      dailyRateSnapshot: 800.0,
      overtimeRateSnapshot: 150.0,
      earnedAmount: 1175.0,
      note: "Extra concrete pour",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid filtered query by monthKey (matches Kotlin MonthlyReport query)
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/attendance`)
      .where("monthKey", "==", "2026-11")
      .get()
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/attendance`).doc("w_1_2026-11-28").update({
      dayStatus: "HALF_DAY",
      dayFraction: 0.5,
      overtimeHours: 0.0,
      earnedAmount: 400.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating workerId or dateKey or createdAt
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/attendance`).doc("w_1_2026-11-28").update({
      dateKey: "2026-11-29",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/attendance`).doc("w_1_2026-11-28").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mismatched monthKey vs dateKey
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/attendance`).doc("w_1_2026-11-29").set({
      userId: ALICE_UID,
      workerId: "w_1",
      workerName: "Mahesh Kumar",
      dateKey: "2026-11-29",
      monthKey: "2026-10",
      dayStatus: "PRESENT",
      dayFraction: 1.0,
      overtimeHours: 0.0,
      dailyRateSnapshot: 800.0,
      overtimeRateSnapshot: 150.0,
      earnedAmount: 800.0,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Payments: requires existing worker, positive amount, valid enums, and owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/workers`).doc("w_1").set({
      userId: ALICE_UID,
      name: "Mahesh Kumar",
      role: "Mason",
      dailyRate: 800.0,
      overtimeHourlyRate: 150.0,
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/payments`).doc("pay_1").set({
      userId: ALICE_UID,
      workerId: "w_1",
      workerName: "Mahesh Kumar",
      dateKey: "2026-11-28",
      monthKey: "2026-11",
      amount: 2500.0,
      paymentType: "ADVANCE",
      paymentMethod: "UPI",
      note: "Weekly advance",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject zero or negative payment
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/payments`).doc("pay_2").set({
      userId: ALICE_UID,
      workerId: "w_1",
      workerName: "Mahesh Kumar",
      dateKey: "2026-11-28",
      monthKey: "2026-11",
      amount: 0.0,
      paymentType: "WAGE",
      paymentMethod: "CASH",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user denied
  await assertFails(bobDb.collection(`users/${ALICE_UID}/payments`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/payments`).doc("pay_1").delete());

  // Owner update & delete succeed
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/payments`).doc("pay_1").update({
      amount: 3000.0,
      paymentMethod: "CASH",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/payments`).doc("pay_1").delete());
});
