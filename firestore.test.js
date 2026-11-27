const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_1 = { uid: "admin_alamin", email: "alaminjibon021@gmail.com" };
const ADMIN_2 = { uid: "admin_nilrmp", email: "nilrmp@gmail.com" };
const ADMIN_3 = { uid: "admin_cyber", email: "cybercrimerab@gmail.com" };
const STAFF_A_UID = "staff_alice";
const STAFF_B_UID = "staff_bob";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function adminContext(admin = ADMIN_2, emailVerified = true) {
  return testEnv.authenticatedContext(admin.uid, {
    email: admin.email,
    email_verified: emailVerified,
  });
}

function staffContext(uid, email = `${uid}@office.local`) {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: true,
  });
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

test("Unauthenticated users can only read public ui_copy doc and are denied across all private collections and writes", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(db.collection("app_config").doc("ui_copy").get());
  await assertFails(db.collection("app_config").get());
  await assertFails(db.collection("app_config").doc("other_doc").get());
  await assertFails(db.collection("app_config").doc("ui_copy").set({ maintenanceMode: true }));
  await assertFails(db.collection("staff_profiles").doc(STAFF_A_UID).get());
  await assertFails(db.collection("office_files").get());
  await assertFails(db.collection("office_notes").get());
  await assertFails(db.collection("recovery_logs").get());
  await assertFails(db.collection("admins").get());
});

test("All three verified admin emails have full control over app_config and staff; unverified or staff denied", async () => {
  const aliceDb = staffContext(STAFF_A_UID, "alice@office.local").firestore();
  const a1Db = adminContext(ADMIN_1, true).firestore();
  const a2Db = adminContext(ADMIN_2, true).firestore();
  const a3Db = adminContext(ADMIN_3, true).firestore();
  const spoofA1Db = adminContext(ADMIN_1, false).firestore();

  const cfgPayload = (uid) => ({
    allowStaffUploads: true,
    allowStaffDeleteFiles: false,
    allowStaffNotes: true,
    maintenanceMode: false,
    maintenanceMessage: "Maintenance",
    announcementBanner: "Welcome to OfficeVault",
    strings: {
      app_title: "MyOffice Pro",
      nav_files: "ডকুমেন্টস",
    },
    updatedBy: uid,
    updatedAt: pastDate(1000),
  });

  // Staff and unverified email cannot write app_config
  await assertFails(aliceDb.collection("app_config").doc("ui_copy").set(cfgPayload(STAFF_A_UID)));
  await assertFails(spoofA1Db.collection("app_config").doc("ui_copy").set(cfgPayload(ADMIN_1.uid)));

  // All 3 verified admins can write /app_config/ui_copy
  await assertSucceeds(a1Db.collection("app_config").doc("ui_copy").set(cfgPayload(ADMIN_1.uid)));
  await assertSucceeds(a2Db.collection("app_config").doc("ui_copy").set(cfgPayload(ADMIN_2.uid)));
  await assertSucceeds(a3Db.collection("app_config").doc("ui_copy").set(cfgPayload(ADMIN_3.uid)));

  // Signed-in staff can read live ui_copy, but cannot read other config docs or list collection
  await assertSucceeds(aliceDb.collection("app_config").doc("ui_copy").get());
  await assertFails(aliceDb.collection("app_config").get());
  await assertFails(aliceDb.collection("app_config").doc("other_doc").get());
});

test("Staff profile: owner creates & updates own fields; only admin can suspend or delete", async () => {
  const aliceDb = staffContext(STAFF_A_UID, "alice@office.local").firestore();
  const bobDb = staffContext(STAFF_B_UID, "bob@office.local").firestore();
  const adminDb = adminContext(ADMIN_3, true).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("staff_profiles").doc(STAFF_A_UID).set({
      userId: STAFF_A_UID,
      displayName: "Alice Rahman",
      email: "alice@office.local",
      phoneNumber: "01711000001",
      department: "Accounts",
      consentAccepted: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Staff cannot modify suspended field
  await assertFails(
    aliceDb.collection("staff_profiles").doc(STAFF_A_UID).update({
      suspended: true,
      updatedAt: pastDate(1000),
    })
  );

  // Admin can edit staff profile AND toggle suspended
  await assertSucceeds(
    adminDb.collection("staff_profiles").doc(STAFF_A_UID).update({
      displayName: "Alice Rahman (Senior)",
      department: "Audit",
      suspended: true,
      updatedAt: pastDate(1000),
    })
  );

  // Cross-staff isolation still enforced
  await assertFails(bobDb.collection("staff_profiles").doc(STAFF_A_UID).get());
  await assertFails(bobDb.collection("staff_profiles").get());

  // Admin can delete staff profile; staff cannot
  await assertFails(aliceDb.collection("staff_profiles").doc(STAFF_A_UID).delete());
  await assertSucceeds(adminDb.collection("staff_profiles").doc(STAFF_A_UID).delete());
});

test("Office files & notes: staff isolated; all admins can inspect, edit, rename, create, and delete", async () => {
  const aliceDb = staffContext(STAFF_A_UID).firestore();
  const bobDb = staffContext(STAFF_B_UID).firestore();
  const admin1Db = adminContext(ADMIN_1, true).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("office_files").doc("file_1").set({
      ownerUid: STAFF_A_UID,
      ownerName: "Alice Rahman",
      ownerPhone: "01711000001",
      fileName: "invoice_nov.jpg",
      mimeType: "image/jpeg",
      category: "PHOTO",
      sizeBytes: 120400,
      cloudSynced: true,
      inlineDataBase64: "dGVzdA==",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin can rename and delete any staff file
  await assertSucceeds(
    admin1Db.collection("office_files").doc("file_1").update({
      fileName: "invoice_verified.jpg",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("office_files").doc("file_1").delete());
  await assertSucceeds(admin1Db.collection("office_files").doc("file_1").delete());

  // Admin can create, edit, and delete a note under a staff folder
  await assertSucceeds(
    admin1Db.collection("office_notes").doc("note_admin_1").set({
      ownerUid: STAFF_A_UID,
      ownerName: "Alice Rahman",
      ownerPhone: "01711000001",
      title: "Admin Instruction",
      content: "Submit monthly report by Thursday.",
      colorTag: 2,
      pinned: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    admin1Db.collection("office_notes").doc("note_admin_1").update({
      title: "Admin Instruction (Updated)",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("office_notes").doc("note_admin_1").get());
  await assertSucceeds(admin1Db.collection("office_notes").doc("note_admin_1").delete());
});

test("Recovery audit logs & admins collection enforce strict RBAC and immutability", async () => {
  const aliceDb = staffContext(STAFF_A_UID).firestore();
  const a1Db = adminContext(ADMIN_1, true).firestore();
  const a3Db = adminContext(ADMIN_3, true).firestore();

  // Admin 1 can promote a user to admin, Admin 3 can list & delete
  await assertSucceeds(
    a1Db.collection("admins").doc(STAFF_A_UID).set({
      email: "alice@office.local",
      grantedBy: ADMIN_1.uid,
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(a3Db.collection("admins").get());
  await assertSucceeds(a3Db.collection("admins").doc(STAFF_A_UID).delete());

  // Admin 3 can write recovery log, but cannot mutate or delete it
  await assertSucceeds(
    a3Db.collection("recovery_logs").doc("log_1").set({
      adminUid: ADMIN_3.uid,
      adminEmail: ADMIN_3.email,
      staffUid: STAFF_A_UID,
      staffPhone: "01711000001",
      fileName: "invoice_nov.jpg",
      createdAt: pastDate(1000),
    })
  );
  await assertFails(a3Db.collection("recovery_logs").doc("log_1").update({ fileName: "x" }));
  await assertFails(a3Db.collection("recovery_logs").doc("log_1").delete());
  await assertSucceeds(aliceDb.collection("recovery_logs").where("staffUid", "==", STAFF_A_UID).get());
});
