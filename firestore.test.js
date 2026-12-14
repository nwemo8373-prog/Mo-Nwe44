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
const ADMIN_UID = "admin_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated user cannot access private projects or public_videos", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(unauthDb.collection("public_videos").where("privacy", "==", "PUBLIC").get());
});

test("User profile & projects enforce strict owner isolation, validation, and terminal state lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Creator",
      preferredLanguage: "ar",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Create valid project (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_001").set({
      userId: ALICE_UID,
      title: "حلم الرسام",
      description: "أنيمي بالقلم الرصاص",
      style: "PENCIL_ANIME",
      status: "DRAFT",
      privacy: "PRIVATE",
      aspectRatio: "RATIO_16_9",
      quality: "FHD_1080P",
      durationSec: 60,
      scriptSummary: "Scene 1...",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_002").set({
      userId: ALICE_UID,
      title: "Ghost",
      description: "Test",
      style: "PENCIL_ANIME",
      status: "DRAFT",
      privacy: "PRIVATE",
      aspectRatio: "RATIO_16_9",
      quality: "HD_720P",
      durationSec: 60,
      isAdmin: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user read/write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_001").update({ title: "Hijack" }));

  // Valid transition to COMPLETED
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_001").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: cannot revert COMPLETED back to DRAFT
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_001").update({
      status: "DRAFT",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Public videos enforce query filters, privacy, and safe counter increments", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("public_videos").doc("negm-anime-001").set({
      ownerId: ALICE_UID,
      creatorName: "Alice",
      slug: "negm-anime-001",
      title: "قصة أنيمي تحفيزية",
      description: "وصف الفيديو",
      category: "أنيمي Pencil Sketch",
      style: "PENCIL_ANIME",
      privacy: "PUBLIC",
      aspectRatio: "RATIO_16_9",
      quality: "FHD_1080P",
      durationSec: 60,
      viewsCount: 0,
      downloadsCount: 0,
      sharesCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Filtered public list succeeds
  await assertSucceeds(bobDb.collection("public_videos").where("privacy", "==", "PUBLIC").get());
  // Unfiltered list fails
  await assertFails(bobDb.collection("public_videos").get());

  // Bob can increment viewsCount by +1
  await assertSucceeds(
    bobDb.collection("public_videos").doc("negm-anime-001").update({
      viewsCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot jump viewsCount by +500 or change title
  await assertFails(
    bobDb.collection("public_videos").doc("negm-anime-001").update({
      viewsCount: 500,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    bobDb.collection("public_videos").doc("negm-anime-001").update({
      title: "Vandalized",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Admin privileges require verified email or admins doc (blocks email spoofing)", async () => {
  const spoofedAdminDb = testEnv
    .authenticatedContext(BOB_UID, { email: "nwemo8373@gmail.com", email_verified: false })
    .firestore();
  const verifiedAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: "nwemo8373@gmail.com", email_verified: true })
    .firestore();

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("admin_logs").doc("log_001").set({
      userId: ALICE_UID,
      level: "INFO",
      source: "VideoEngine",
      message: "Rendered MP4",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(spoofedAdminDb.collection("admin_logs").get());
  await assertSucceeds(verifiedAdminDb.collection("admin_logs").get());
});
