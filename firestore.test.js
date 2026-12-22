const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_belfosa_1";
const BOB_UID = "bob_other_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validClient(userId, localId = 1, ts = pastDate()) {
  return {
    userId,
    localId,
    name: "Camila Mendoza",
    phone: "809-555-0142",
    notes: "Acabado brillante rosa empolvado.",
    memberSince: "feb 2025",
    avatarUrl: "",
    baseVisitsCount: 8,
    baseTotalSpent: 13500,
    archived: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validService(userId, localId = 1, ts = pastDate()) {
  return {
    userId,
    localId,
    name: "Manicura Semipermanente",
    durationMinutes: 60,
    price: 1200,
    active: true,
    imageKey: "manicura",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAppointment(userId, localId = 1, ts = pastDate()) {
  return {
    userId,
    localId,
    clientId: 1,
    serviceId: 1,
    dateIso: "2026-12-22",
    startHour: 10,
    startMinute: 0,
    durationMinutes: 60,
    price: 1200,
    status: "CONFIRMADA",
    paymentStatus: "PENDIENTE",
    paymentMethod: "EFECTIVO",
    notes: "Diseño minimalista",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTimeBlock(userId, localId = 1, ts = pastDate()) {
  return {
    userId,
    localId,
    dateIso: "2026-12-25",
    startHour: 0,
    startMinute: 0,
    endHour: 23,
    endMinute: 59,
    reason: "Feriado de Navidad",
    fullDay: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSettings(userId, ts = pastDate()) {
  return {
    userId,
    businessName: "BELFOSA NAILS",
    currencyLabel: "Pesos (RD$)",
    pinCode: "2026",
    openHour: 9,
    openMinute: 0,
    closeHour: 19,
    closeMinute: 0,
    lunchStartHour: 13,
    lunchStartMinute: 0,
    lunchEndHour: 14,
    lunchEndMinute: 0,
    bufferMinutes: 15,
    workingDaysCsv: "1,2,3,4,5,6",
    notificationsEnabled: true,
    lastBackupLabel: "Hoy, 08:00 AM",
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users are denied all reads and writes", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection(`users/${ALICE_UID}/clients`).get());
  await assertFails(unauth.doc(`users/${ALICE_UID}/clients/1`).set(validClient(ALICE_UID)));
  await assertFails(unauth.doc(`users/${ALICE_UID}/settings/salon`).set(validSettings(ALICE_UID)));
});

test("Owner can create, list, partially update, and delete all BELFOSA entities", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(15000);

  await assertSucceeds(alice.doc(`users/${ALICE_UID}/clients/1`).set(validClient(ALICE_UID, 1, created)));
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/clients`).get());
  await assertSucceeds(alice.doc(`users/${ALICE_UID}/clients/1`).update({
    phone: "809-555-9999",
    archived: true,
    updatedAt: pastDate(1000),
  }));

  await assertSucceeds(alice.doc(`users/${ALICE_UID}/services/1`).set(validService(ALICE_UID, 1, created)));
  await assertSucceeds(alice.doc(`users/${ALICE_UID}/services/1`).update({
    price: 1350,
    active: false,
    updatedAt: pastDate(1000),
  }));

  await assertSucceeds(alice.doc(`users/${ALICE_UID}/appointments/1`).set(validAppointment(ALICE_UID, 1, created)));
  await assertSucceeds(alice.doc(`users/${ALICE_UID}/appointments/1`).update({
    paymentStatus: "PAGADO",
    paymentMethod: "TRANSFERENCIA",
    status: "COMPLETADA",
    updatedAt: pastDate(1000),
  }));

  await assertSucceeds(alice.doc(`users/${ALICE_UID}/timeBlocks/1`).set(validTimeBlock(ALICE_UID, 1, created)));
  await assertSucceeds(alice.doc(`users/${ALICE_UID}/timeBlocks/1`).delete());

  await assertSucceeds(alice.doc(`users/${ALICE_UID}/settings/salon`).set(validSettings(ALICE_UID, created)));
  await assertSucceeds(alice.doc(`users/${ALICE_UID}/settings/salon`).update({
    businessName: "Studio Glow RD",
    pinCode: "4321",
    lastBackupLabel: "Hoy, 09:15 AM",
    updatedAt: pastDate(1000),
  }));
});

test("Cross-user access is strictly denied across all subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await admin.doc(`users/${BOB_UID}/clients/1`).set(validClient(BOB_UID));
    await admin.doc(`users/${BOB_UID}/appointments/1`).set(validAppointment(BOB_UID));
    await admin.doc(`users/${BOB_UID}/settings/salon`).set(validSettings(BOB_UID));
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.doc(`users/${BOB_UID}/clients/1`).get());
  await assertFails(alice.collection(`users/${BOB_UID}/clients`).get());
  await assertFails(alice.doc(`users/${BOB_UID}/appointments/1`).update({
    status: "CANCELADA",
    updatedAt: pastDate(1000),
  }));
  await assertFails(alice.doc(`users/${BOB_UID}/settings/salon`).get());
});

test("Security bounds reject ghost fields, @DocumentId id key, future timestamps, invalid enums, and immutable mutations", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  // Ghost field
  await assertFails(alice.doc(`users/${ALICE_UID}/clients/2`).set({
    ...validClient(ALICE_UID, 2, created),
    isAdmin: true,
  }));

  // Explicit @DocumentId 'id' key forbidden
  await assertFails(alice.doc(`users/${ALICE_UID}/clients/3`).set({
    id: "3",
    ...validClient(ALICE_UID, 3, created),
  }));

  // Future timestamp rejected
  await assertFails(alice.doc(`users/${ALICE_UID}/services/2`).set(
    validService(ALICE_UID, 2, new Date(Date.now() + 60000))
  ));

  // Invalid appointment status enum
  await assertFails(alice.doc(`users/${ALICE_UID}/appointments/2`).set({
    ...validAppointment(ALICE_UID, 2, created),
    status: "HACKED",
  }));

  // Invalid PIN format
  await assertFails(alice.doc(`users/${ALICE_UID}/settings/salon`).set({
    ...validSettings(ALICE_UID, created),
    pinCode: "abc",
  }));

  // Immutable createdAt / localId cannot be altered on update
  await assertSucceeds(alice.doc(`users/${ALICE_UID}/clients/1`).set(validClient(ALICE_UID, 1, created)));
  await assertFails(alice.doc(`users/${ALICE_UID}/clients/1`).update({
    createdAt: pastDate(500),
    updatedAt: pastDate(500),
  }));
  await assertFails(alice.doc(`users/${ALICE_UID}/clients/1`).update({
    localId: 99,
    updatedAt: pastDate(500),
  }));

  // Invalid dateIso format
  await assertFails(alice.doc(`users/${ALICE_UID}/appointments/3`).set({
    ...validAppointment(ALICE_UID, 3, created),
    dateIso: "22/12/2026",
  }));

  // Invalid archived type rejected
  await assertFails(alice.doc(`users/${ALICE_UID}/clients/4`).set({
    ...validClient(ALICE_UID, 4, created),
    archived: "yes",
  }));

  // Empty businessName rejected
  await assertFails(alice.doc(`users/${ALICE_UID}/settings/salon`).set({
    ...validSettings(ALICE_UID, created),
    businessName: "",
  }));

  // Empty collection list succeeds for owner
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/timeBlocks`).get());
});

test("Optional isDemo boolean flag is accepted and non-boolean values are rejected", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(alice.doc(`users/${ALICE_UID}/clients/10`).set({
    ...validClient(ALICE_UID, 10, created),
    isDemo: true,
  }));
  await assertSucceeds(alice.doc(`users/${ALICE_UID}/clients/10`).update({
    isDemo: false,
    updatedAt: pastDate(1000),
  }));
  await assertSucceeds(alice.doc(`users/${ALICE_UID}/services/10`).set({
    ...validService(ALICE_UID, 10, created),
    isDemo: true,
  }));
  await assertSucceeds(alice.doc(`users/${ALICE_UID}/appointments/10`).set({
    ...validAppointment(ALICE_UID, 10, created),
    isDemo: true,
  }));
  await assertSucceeds(alice.doc(`users/${ALICE_UID}/timeBlocks/10`).set({
    ...validTimeBlock(ALICE_UID, 10, created),
    isDemo: true,
  }));

  await assertFails(alice.doc(`users/${ALICE_UID}/clients/11`).set({
    ...validClient(ALICE_UID, 11, created),
    isDemo: "true",
  }));
  await assertFails(alice.doc(`users/${ALICE_UID}/services/11`).set({
    ...validService(ALICE_UID, 11, created),
    isDemo: 1,
  }));
  await assertFails(alice.doc(`users/${ALICE_UID}/appointments/11`).set({
    ...validAppointment(ALICE_UID, 11, created),
    isDemo: "yes",
  }));
  await assertFails(alice.doc(`users/${ALICE_UID}/timeBlocks/11`).set({
    ...validTimeBlock(ALICE_UID, 11, created),
    isDemo: "false",
  }));
});

