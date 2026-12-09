const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_cpanel_123";
const BOB_UID = "bob_cpanel_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastDate();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("apps").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("categories").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      seeded: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("apps").doc("app_1").set({
      userId: ALICE_UID,
      name: "My Domain",
      url: "https://salam864.shop/",
      categoryId: "cat_domain",
      categoryName: "Domain",
      iconKey: "globe",
      accentHex: "#0EA5E9",
      pinnedQuickAccess: true,
      sortOrder: 0,
      openCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("UserProfile: owner create/get/update succeeds; listing users and cross-user PII access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Salam Admin",
      email: "salam@example.com",
      seeded: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      seeded: true,
      updatedAt: pastDate(1000),
    })
  );

  // Ghost field shadow update fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Listing all users is denied
  await assertFails(aliceDb.collection("users").get());

  // Cross-user PII read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(500),
    })
  );
});

test("Categories: owner CRUD, empty list, reorder succeed; ghost fields & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(5000);

  // Empty subcollection list matches Kotlin repository query
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").orderBy("sortOrder").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").doc("cat_domain").set({
      userId: ALICE_UID,
      name: "Domain",
      slug: "domain",
      colorHex: "#10B981",
      iconKey: "domain",
      sortOrder: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial rename update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").doc("cat_domain").update({
      name: "Domains",
      slug: "domains",
      colorHex: "#059669",
      iconKey: "domain",
      sortOrder: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Reject extra @DocumentId 'id' field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").doc("cat_bad").set({
      id: "cat_bad",
      userId: ALICE_UID,
      name: "Bad",
      slug: "bad",
      colorHex: "#10B981",
      iconKey: "folder",
      sortOrder: 2,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid hex color
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").doc("cat_hex").set({
      userId: ALICE_UID,
      name: "Hex",
      slug: "hex",
      colorHex: "red",
      iconKey: "folder",
      sortOrder: 2,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("categories").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("categories").doc("cat_domain").delete()
  );
});

test("ManagedApps: Kotlin-aligned CRUD, actions, URL security, timestamp bounds, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(8000);

  // Empty list query matching repository
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("apps").orderBy("sortOrder").get()
  );

  // Create without optional null keys (mirrors Kotlin filterValues { it != null })
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("apps").doc("app_salam").set({
      userId: ALICE_UID,
      name: "My Domain",
      url: "https://salam864.shop/",
      categoryId: "cat_domain",
      categoryName: "Domain",
      iconKey: "globe",
      accentHex: "#0EA5E9",
      description: "Primary Cpanel domain website.",
      pinnedQuickAccess: true,
      sortOrder: 0,
      openCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Action: Edit app details
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("apps").doc("app_salam").update({
      name: "Salam Shop",
      url: "https://salam864.shop/",
      iconUrl: "https://salam864.shop/favicon.ico",
      updatedAt: pastDate(2000),
    })
  );

  // Action: Toggle pin / reorder
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("apps").doc("app_salam").update({
      pinnedQuickAccess: false,
      sortOrder: 3,
      updatedAt: pastDate(1500),
    })
  );

  // Action: Change category
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("apps").doc("app_salam").update({
      categoryId: "cat_hosting",
      categoryName: "Hosting",
      updatedAt: pastDate(1200),
    })
  );

  // Action: Open count tracking
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("apps").doc("app_salam").update({
      openCount: 1,
      lastOpenedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Reject javascript: XSS scheme URL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("apps").doc("app_xss").set({
      userId: ALICE_UID,
      name: "Bad",
      url: "javascript:alert(1)",
      categoryId: "cat_domain",
      categoryName: "Domain",
      iconKey: "globe",
      accentHex: "#0EA5E9",
      pinnedQuickAccess: false,
      sortOrder: 1,
      openCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future tampered timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("apps").doc("app_future").set({
      userId: ALICE_UID,
      name: "Future",
      url: "https://salam864.shop/",
      categoryId: "cat_domain",
      categoryName: "Domain",
      iconKey: "globe",
      accentHex: "#0EA5E9",
      pinnedQuickAccess: false,
      sortOrder: 1,
      openCount: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject identity spoofing
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("apps").doc("app_spoof").set({
      userId: BOB_UID,
      name: "Spoof",
      url: "https://salam864.shop/",
      categoryId: "cat_domain",
      categoryName: "Domain",
      iconKey: "globe",
      accentHex: "#0EA5E9",
      pinnedQuickAccess: false,
      sortOrder: 1,
      openCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject value poisoning (oversized name)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("apps").doc("app_salam").update({
      name: "A".repeat(120),
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read/update/delete denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("apps").doc("app_salam").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("apps").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("apps").doc("app_salam").delete()
  );

  // Owner delete succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("apps").doc("app_salam").delete()
  );
});

test("UserSettings: valid enum presets succeed; invalid preset & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set({
      userId: ALICE_UID,
      darkModeEnabled: true,
      accentPreset: "ORANGE",
      layoutMode: "LIST",
      defaultHomeUrl: "https://salam864.shop/",
      javascriptEnabled: true,
      domStorageEnabled: true,
      desktopModeEnabled: false,
      blockPopupsEnabled: true,
      httpsOnlyEnabled: false,
      safeBrowsingEnabled: true,
      autoReloadEnabled: true,
      fullScreenBrowserDefault: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").update({
      accentPreset: "PURPLE",
      layoutMode: "GRID",
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").update({
      accentPreset: "NEON_PINK",
      updatedAt: pastDate(500),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").get()
  );
});
