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
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("community_posts").where("visibility", "==", "community").get()
  );
  await assertFails(
    unauth.collection("chat_messages").where("channel", "==", "general").get()
  );
});

test("User profile: owner create, partial update, PII isolation, and ghost-field rejection", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  const ts = new Date(Date.now() - 5000);
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      fullName: "Alice Researcher",
      firstName: "Alice",
      lastName: "Researcher",
      address: "",
      city: "Boston",
      state: "MA",
      country: "USA",
      phone: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update preserving immutable fields
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      fullName: "Alice M. Researcher",
      firstName: "Alice",
      lastName: "M. Researcher",
      address: "100 Main St",
      city: "Cambridge",
      state: "MA",
      country: "USA",
      phone: "555-0100",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot read Alice's PII
  await assertFails(bob.collection("users").doc(ALICE_UID).get());

  // Shadow/ghost field injection rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Future timestamp rejected
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      email: "bob@example.com",
      fullName: "Bob",
      firstName: "Bob",
      lastName: "",
      address: "",
      city: "",
      state: "",
      country: "",
      phone: "",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("User workspace_files and reports subcollections: owner CRUD & cross-user denial", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("workspace_files").doc("file_1").set({
      userId: ALICE_UID,
      role: "MASTER",
      fileName: "thesis.txt",
      sourceLabel: "Device",
      content: "Original academic research content.",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("workspace_files")
      .where("role", "==", "MASTER")
      .get()
  );

  // Extra @DocumentId id key rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("workspace_files").doc("file_2").set({
      id: "file_2",
      userId: ALICE_UID,
      role: "CANDIDATE",
      fileName: "draft.txt",
      sourceLabel: "Paste",
      content: "Candidate text.",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Saved report create, list, delete
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("reports").doc("rep_1").set({
      userId: ALICE_UID,
      title: "Text Overlap • 42%",
      moduleName: "Text Overlap & Phrase Matching",
      masterName: "thesis.txt",
      candidateName: "draft.txt",
      similarityPercent: 42,
      matchCount: 3,
      summaryText: "Moderate overlap detected.",
      reportHtml: "<html><body>Report</body></html>",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("reports").get()
  );

  // Bob cannot list or delete Alice's files or reports
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("workspace_files").get()
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("reports").doc("rep_1").delete()
  );
});

test("Community posts: filtered query succeeds, unfiltered fails, non-admin cannot post announcements", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, {
    email: "gajanankhirao@gmail.com",
    email_verified: true,
  }).firestore();
  const spoofedAdmin = testEnv.authenticatedContext("spoof_1", {
    email: "gajanankhirao@gmail.com",
    email_verified: false,
  }).firestore();

  const ts = new Date(Date.now() - 2000);

  // Regular discussion post succeeds
  await assertSucceeds(
    alice.collection("community_posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      visibility: "community",
      title: "",
      message: "Helpful citation tip for APA 7th.",
      announcement: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered query matches rule
  await assertSucceeds(
    alice.collection("community_posts").where("visibility", "==", "community").get()
  );

  // Unfiltered query fails
  await assertFails(alice.collection("community_posts").get());

  // Non-admin cannot publish announcement
  await assertFails(
    alice.collection("community_posts").doc("ann_fail").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      visibility: "community",
      title: "Fake Admin Notice",
      message: "Should fail",
      announcement: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unverified email spoof cannot publish announcement
  await assertFails(
    spoofedAdmin.collection("community_posts").doc("ann_spoof").set({
      authorId: "spoof_1",
      authorName: "Spoofer",
      visibility: "community",
      title: "Spoofed Notice",
      message: "Should fail",
      announcement: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Verified admin can publish announcement
  await assertSucceeds(
    admin.collection("community_posts").doc("ann_ok").set({
      authorId: ADMIN_UID,
      authorName: "Admin",
      visibility: "community",
      title: "Welcome",
      message: "Verified admin notice",
      announcement: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Chat messages: channel query succeeds, optional attachment omitted or present works, immutable updates fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("chat_messages").doc("msg_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      channel: "general",
      message: "Hello research peers!",
      createdAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("chat_messages").doc("msg_2").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      channel: "general",
      message: "Shared file: notes.txt",
      attachmentName: "notes.txt",
      attachmentPreview: "Preview text...",
      createdAt: ts,
    })
  );

  // Filtered query succeeds, unfiltered fails
  await assertSucceeds(
    bob.collection("chat_messages").where("channel", "==", "general").get()
  );
  await assertFails(bob.collection("chat_messages").get());

  // Spoofed authorId rejected
  await assertFails(
    bob.collection("chat_messages").doc("msg_3").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      channel: "general",
      message: "Impersonated message",
      createdAt: ts,
    })
  );

  // Update rejected (immutable)
  await assertFails(
    alice.collection("chat_messages").doc("msg_1").update({ message: "Edited" })
  );
});

test("User purchases, billing entitlements, and self-service account deletion rules", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      fullName: "Alice",
      firstName: "Alice",
      lastName: "",
      address: "",
      city: "",
      state: "",
      country: "",
      phone: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create purchase record
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("purchases").doc("pur_1").set({
      userId: ALICE_UID,
      productId: "docusimilarity_credits_pack",
      title: "25 Deep AI Credits Pack",
      purchaseType: "INAPP",
      formattedPrice: "$4.99",
      creditsGranted: 25,
      purchaseTokenHash: "sha256_token_abc",
      status: "VERIFIED",
      createdAt: ts,
    })
  );

  // Cross-user read/create rejected
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("purchases").get()
  );

  // Purchase record update rejected (immutable audit log)
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("purchases").doc("pur_1").update({
      creditsGranted: 9999,
    })
  );

  // Billing entitlement create & update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("entitlements").doc("billing_state").set({
      userId: ALICE_UID,
      remainingCredits: 35,
      activePlanId: "docusimilarity_pro_monthly",
      proActive: true,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("entitlements").doc("billing_state").update({
      userId: ALICE_UID,
      remainingCredits: 34,
      activePlanId: "docusimilarity_pro_monthly",
      proActive: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Clients cannot mint rewarded ad events directly (server-verified only)
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("reward_events").doc("rw_spoof").set({
      userId: ALICE_UID,
      transactionId: "rw_spoof",
      customData: "spoof",
      adUnitId: "ca-app-pub-3940256099942544/5224354917",
      creditsGranted: 999,
      verificationMode: "CLIENT_SPOOF",
      ssvVerified: true,
      createdAt: ts,
    })
  );

  // Bob cannot delete Alice's account; Alice can delete her own records
  await assertFails(bob.collection("users").doc(ALICE_UID).delete());
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("purchases").doc("pur_1").delete());
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("entitlements").doc("billing_state").delete());
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).delete());
});
