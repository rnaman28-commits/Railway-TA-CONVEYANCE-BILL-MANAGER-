const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_railway_01";
const BOB_UID = "bob_railway_02";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    name: "Rajesh Kumar",
    nameHindi: "राजेश कुमार",
    desig: "Technician-II (TRD)",
    empid: "12345678",
    payLevel: "L1-5",
    dailyRate: 625,
    basicPay: "29200",
    payScale: "Level-4 / 2400/-",
    branch: "TRD",
    hq: "SSE/TRD/NSZ",
    division: "BHOPAL",
    activeDepotId: "NSZ_DEFAULT",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTaEntry(uid, ts) {
  return {
    userId: uid,
    month: "2026-12",
    date: "2026-12-10",
    km: "45",
    slab: 0.7,
    percent: 70,
    purpose: "OHE MAINTENANCE WORK",
    amount: 437.5,
    outTrain: "DETC150/2",
    outDep: "08:00",
    outArr: "09:15",
    outFrom: "NSZ",
    outTo: "ODG",
    retTrain: "DETC150/2",
    retDep: "16:00",
    retArr: "17:30",
    retFrom: "ODG",
    retTo: "NSZ",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validBreakdown(uid, ts) {
  return {
    userId: uid,
    month: "2026-12",
    date: "2026-12-10",
    time: "22:30",
    vehicle: "T/W 230051",
    place: "NSZ KM 810",
    purpose: "AS PER TPC MSG B/D OHE FAULT ATTEND",
    amount: 625,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validConveyance(uid, ts) {
  return {
    userId: uid,
    month: "2026-12",
    date: "2026-12-11",
    fromStn: "NSZ",
    toStn: "ODG STN",
    mode: "Bus",
    km: "41",
    amount: 90,
    purpose: "OHE कार्य हेतु",
    includeReturn: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validDepot(uid, ts) {
  return {
    userId: uid,
    title: "NSZ Rate List (Default)",
    baseFrom: "NSZ",
    routes: [{ from: "NSZ", to: "CHOPRA", km: 6, day: 40, night: 50 }],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validDiary(uid, ts) {
  return {
    userId: uid,
    date: "2026-12-12",
    tag: "BREAKDOWN",
    location: "NSZ-ODG KM 810/12",
    note: "Attended OHE dropper fault with tower wagon.",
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("taEntries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("conveyanceEntries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("diaryEntries").get());
});

test("Authenticated owner can CRUD profile and partial-update mutable fields only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      payLevel: "L6-8",
      dailyRate: 1000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost/shadow field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      name: "Tampered",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Authenticated owner can CRUD TA, Breakdown, Conveyance, Depot, Diary, and Activity Logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  // TA Entries
  await assertSucceeds(userRef.collection("taEntries").doc("ta_1").set(validTaEntry(ALICE_UID, ts)));
  await assertSucceeds(userRef.collection("taEntries").get());
  await assertSucceeds(
    userRef.collection("taEntries").doc("ta_1").update({
      amount: 700,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Reject @DocumentId `id` field in payload
  await assertFails(
    userRef.collection("taEntries").doc("ta_2").set({
      ...validTaEntry(ALICE_UID, ts),
      id: "ta_2",
    })
  );
  await assertSucceeds(userRef.collection("taEntries").doc("ta_1").delete());

  // Breakdown Entries
  await assertSucceeds(userRef.collection("breakdownEntries").doc("bd_1").set(validBreakdown(ALICE_UID, ts)));
  await assertSucceeds(userRef.collection("breakdownEntries").get());

  // Conveyance Entries
  await assertSucceeds(userRef.collection("conveyanceEntries").doc("conv_1").set(validConveyance(ALICE_UID, ts)));
  await assertSucceeds(userRef.collection("conveyanceEntries").get());

  // Depot Rate Lists
  await assertSucceeds(userRef.collection("depotLists").doc("NSZ_DEFAULT").set(validDepot(ALICE_UID, ts)));
  await assertSucceeds(userRef.collection("depotLists").get());
  await assertSucceeds(
    userRef.collection("depotLists").doc("NSZ_DEFAULT").update({
      routes: [
        { from: "NSZ", to: "CHOPRA", km: 6, day: 40, night: 50 },
        { from: "NSZ", to: "ODG STN", km: 41, day: 90, night: 110 },
      ],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Diary Entries
  await assertSucceeds(userRef.collection("diaryEntries").doc("diary_1").set(validDiary(ALICE_UID, ts)));
  await assertSucceeds(userRef.collection("diaryEntries").get());
  // Invalid diary tag rejected
  await assertFails(
    userRef.collection("diaryEntries").doc("diary_bad").set({
      ...validDiary(ALICE_UID, ts),
      tag: "INVALID_TAG",
    })
  );

  // Activity Logs (create + list + delete allowed, update denied)
  await assertSucceeds(
    userRef.collection("activityLogs").doc("log_1").set({
      userId: ALICE_UID,
      text: "Added TA Journey (2026-12-10: NSZ -> ODG)",
      createdAt: ts,
    })
  );
  await assertSucceeds(userRef.collection("activityLogs").get());
  await assertFails(userRef.collection("activityLogs").doc("log_1").update({ text: "Edited" }));
  await assertSucceeds(userRef.collection("activityLogs").doc("log_1").delete());
});

test("Cross-user isolation: Bob cannot read or write Alice's data", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts));
    await db.collection("users").doc(ALICE_UID).collection("taEntries").doc("ta_1").set(validTaEntry(ALICE_UID, ts));
    await db.collection("users").doc(ALICE_UID).collection("diaryEntries").doc("d_1").set(validDiary(ALICE_UID, ts));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("taEntries").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("taEntries").doc("ta_1").delete());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("diaryEntries").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("taEntries").doc("spoof").set(validTaEntry(BOB_UID, ts))
  );
});
