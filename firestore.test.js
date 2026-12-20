const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_meldin";
const ADMIN_EMAIL = "contact.meldin@gmail.com";
const CLAIM_ADMIN_UID = "claim_admin_999";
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

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb
      .collection("posts")
      .where("type", "in", ["LONG_VIDEO", "SHORT_VIDEO", "IMAGE", "ARTICLE"])
      .get()
  );
  await assertFails(
    unauthDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      type: "ARTICLE",
      title: "Hack",
      description: "Nope",
      category: "Physics",
      likesCount: 0,
      commentsCount: 0,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
  await assertFails(unauthDb.collection("profiles").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("categories").doc("physics").get());
});

test("Email spoofing with unverified admin email cannot access admin-only actions", async () => {
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();

  await assertFails(
    spoofDb.collection("categories").doc("physics").set({
      id: "physics",
      name: "Physics",
      sortOrder: 1,
      active: true,
    })
  );
  await assertFails(spoofDb.collection("reports").get());
  await assertFails(spoofDb.collection("admin_audit_logs").get());
});

test("Former admin email and /admins doc fallback cannot access admin actions", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("admins").doc("old_admin_uid").set({
      uid: "old_admin_uid",
    });
  });

  const oldAdminDb = testEnv
    .authenticatedContext("old_admin_uid", {
      email: "moheyeldinemad9@gmail.com",
      email_verified: true,
    })
    .firestore();

  await assertFails(
    oldAdminDb.collection("categories").doc("math").set({
      id: "math",
      name: "Mathematics",
      sortOrder: 1,
      active: true,
    })
  );
  await assertFails(oldAdminDb.collection("admins").doc("old_admin_uid").get());
});

test("Open publishing: any non-suspended user can publish, edit, and delete own posts without spoofing badge/status", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();
  const claimAdminDb = testEnv
    .authenticatedContext(CLAIM_ADMIN_UID, { admin: true })
    .firestore();
  const created = pastDate(5000);

  // Alice (unverified regular user) can create a public post
  await assertSucceeds(
    aliceDb.collection("posts").doc("alice_post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorVerified: false,
      type: "ARTICLE",
      title: "Introduction to Linear Algebra",
      description: "Vectors and eigenvalues explained simply.",
      category: "Mathematics",
      categoryId: "mathematics",
      subcategoryIds: ["linear_algebra"],
      subcategoryNames: ["Linear Algebra"],
      countryCode: "EG",
      moderationStatus: "ACTIVE",
      likesCount: 0,
      commentsCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice cannot spoof authorVerified: true
  await assertFails(
    aliceDb.collection("posts").doc("alice_spoof_badge").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorVerified: true,
      type: "ARTICLE",
      title: "Fake Badge",
      description: "Trying to spoof verification",
      category: "Mathematics",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice cannot publish as Bob
  await assertFails(
    aliceDb.collection("posts").doc("alice_as_bob").set({
      authorId: BOB_UID,
      authorName: "Bob",
      type: "ARTICLE",
      title: "Impersonation",
      description: "Should fail",
      category: "Mathematics",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject ghost @DocumentId field `id`
  await assertFails(
    aliceDb.collection("posts").doc("post_bad_id").set({
      id: "post_bad_id",
      authorId: ALICE_UID,
      authorName: "Alice",
      type: "ARTICLE",
      title: "Bad ID",
      description: "Has id field",
      category: "Physics",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot edit or delete Alice's post
  await assertFails(
    bobDb.collection("posts").doc("alice_post_1").update({
      title: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("posts").doc("alice_post_1").delete());

  // Alice can edit own post title & mark edited, but cannot forge likesCount or authorVerified
  await assertSucceeds(
    aliceDb.collection("posts").doc("alice_post_1").update({
      title: "Intro to Linear Algebra (Updated)",
      isEdited: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("posts").doc("alice_post_1").update({
      authorVerified: true,
      updatedAt: pastDate(900),
    })
  );
  await assertFails(
    aliceDb.collection("posts").doc("alice_post_1").update({
      moderationStatus: "REMOVED",
      updatedAt: pastDate(900),
    })
  );

  // Custom claim admin CAN moderate (set REMOVED) and delete any post
  await assertSucceeds(
    claimAdminDb.collection("posts").doc("alice_post_1").update({
      moderationStatus: "REMOVED",
      updatedAt: pastDate(800),
    })
  );
  await assertSucceeds(claimAdminDb.collection("posts").doc("alice_post_1").delete());
});

test("Suspended users cannot publish posts or comments", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("profiles").doc(BOB_UID).set({
      uid: BOB_UID,
      displayName: "Bob",
      suspended: true,
      verified: false,
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
    });
    await db.collection("posts").doc("open_post").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      type: "ARTICLE",
      title: "Open Post",
      description: "Desc",
      category: "Physics",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("posts").doc("bob_blocked").set({
      authorId: BOB_UID,
      authorName: "Bob",
      type: "ARTICLE",
      title: "Blocked",
      description: "Suspended user",
      category: "Physics",
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(
    bobDb.collection("posts").doc("open_post").collection("comments").doc("c_blocked").set({
      postId: "open_post",
      userId: BOB_UID,
      authorName: "Bob",
      text: "Should be blocked",
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );
});

test("Drafts are strictly owner-isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t0 = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("drafts").doc("d1").set({
      userId: ALICE_UID,
      type: "ARTICLE",
      title: "Quantum Notes Draft",
      description: "Work in progress",
      category: "Physics",
      categoryId: "physics",
      bodyText: "Wave functions...",
      createdAt: t0,
      updatedAt: t0,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("drafts").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("drafts").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("drafts").doc("d1").delete()
  );
});

test("Profiles protect verified/suspended fields and prevent self-follow", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(CLAIM_ADMIN_UID, { admin: true }).firestore();

  // Alice cannot self-verify or self-suspend on create
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      verified: true,
      suspended: false,
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
    })
  );

  // Alice creates valid profile
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      username: "alice_edu",
      bio: "Physics student",
      countryCode: "EG",
      verified: false,
      suspended: false,
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
    })
  );

  // Alice cannot promote herself to verified
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      verified: true,
    })
  );

  // Bob can read Alice's profile
  await assertSucceeds(bobDb.collection("profiles").doc(ALICE_UID).get());

  // Bob cannot self-follow
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("following").doc(BOB_UID).set({
      targetId: BOB_UID,
      createdAt: pastDate(2000),
    })
  );
  await assertFails(
    bobDb.collection("profiles").doc(BOB_UID).collection("followers").doc(BOB_UID).set({
      followerId: BOB_UID,
      createdAt: pastDate(2000),
    })
  );

  // Bob follows Alice and bumps followersCount by +1
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("following").doc(ALICE_UID).set({
      targetId: ALICE_UID,
      targetName: "Alice",
      createdAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("profiles").doc(ALICE_UID).collection("followers").doc(BOB_UID).set({
      followerId: BOB_UID,
      followerName: "Bob",
      createdAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("profiles").doc(ALICE_UID).update({
      followersCount: 1,
      updatedAt: pastDate(1500),
    })
  );

  // Bob cannot jump followersCount by +100 or edit Alice's bio
  await assertFails(
    bobDb.collection("profiles").doc(ALICE_UID).update({
      followersCount: 100,
    })
  );
  await assertFails(
    bobDb.collection("profiles").doc(ALICE_UID).update({
      bio: "Hacked",
    })
  );

  // Admin can verify Alice
  await assertSucceeds(
    adminDb.collection("profiles").doc(ALICE_UID).update({
      verified: true,
    })
  );
});

test("Categories are readable by signed-in users and writable only by admins", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const claimAdminDb = testEnv.authenticatedContext(CLAIM_ADMIN_UID, { admin: true }).firestore();

  await assertFails(
    aliceDb.collection("categories").doc("physics").set({
      id: "physics",
      name: "Physics",
      sortOrder: 3,
      active: true,
    })
  );
  await assertSucceeds(
    claimAdminDb.collection("categories").doc("physics").set({
      id: "physics",
      name: "Physics",
      nameAr: "الفيزياء",
      sortOrder: 3,
      active: true,
      subcategories: [{ id: "optics", name: "Optics", nameAr: "البصريات" }],
    })
  );
  await assertSucceeds(aliceDb.collection("categories").get());
  await assertFails(aliceDb.collection("categories").doc("physics").delete());
});

test("Verification applications enforce PENDING_REVIEW start, ADDITIONAL_INFO_REQUIRED resubmission, and admin-only decisions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const t0 = pastDate(5000);

  // Cannot skip directly to APPROVED
  await assertFails(
    aliceDb.collection("verification_applications").doc("app_bad").set({
      userId: ALICE_UID,
      fullName: "Alice Researcher",
      username: "alice_edu",
      bio: "Teaching calculus",
      reason: "Publishing verified university calculus lectures.",
      status: "APPROVED",
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Alice submits valid PENDING_REVIEW application
  await assertSucceeds(
    aliceDb.collection("verification_applications").doc("app_1").set({
      userId: ALICE_UID,
      fullName: "Alice Researcher",
      username: "alice_edu",
      bio: "Teaching calculus",
      reason: "Publishing verified university calculus lectures.",
      evidenceLinks: ["https://example.edu/alice"],
      status: "PENDING_REVIEW",
      internalNotes: "",
      history: ["Submitted"],
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Bob cannot read Alice's application
  await assertFails(bobDb.collection("verification_applications").doc("app_1").get());

  // Alice cannot approve her own application
  await assertFails(
    aliceDb.collection("verification_applications").doc("app_1").update({
      status: "APPROVED",
      updatedAt: pastDate(3000),
    })
  );

  // Admin requests additional info
  await assertSucceeds(
    adminDb.collection("verification_applications").doc("app_1").update({
      status: "ADDITIONAL_INFO_REQUIRED",
      requestedInfo: "Please share your institutional profile link.",
      internalNotes: "Looks promising",
      updatedAt: pastDate(3000),
    })
  );

  // Alice responds with extra info and moves back to PENDING_REVIEW without altering internalNotes
  await assertSucceeds(
    aliceDb.collection("verification_applications").doc("app_1").update({
      status: "PENDING_REVIEW",
      additionalInfo: "Link to faculty page added.",
      evidenceLinks: ["https://example.edu/alice", "https://example.edu/faculty"],
      history: ["Submitted", "Additional info provided"],
      updatedAt: pastDate(2000),
    })
  );

  // Admin approves
  await assertSucceeds(
    adminDb.collection("verification_applications").doc("app_1").update({
      status: "APPROVED",
      adminFeedback: "Welcome to verified Meldin creators.",
      reviewedBy: ADMIN_UID,
      updatedAt: pastDate(1000),
    })
  );
});

test("Notifications, reports, and immutable audit logs enforce role-based access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const claimAdminDb = testEnv.authenticatedContext(CLAIM_ADMIN_UID, { admin: true }).firestore();
  const t0 = pastDate(4000);

  // Bob can send a NEW_FOLLOWER notification to Alice with his actorId
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").set({
      type: "NEW_FOLLOWER",
      title: "New follower",
      body: "Bob started following you",
      read: false,
      actorId: BOB_UID,
      actorName: "Bob",
      createdAt: t0,
    })
  );

  // Bob cannot spoof a VERIFICATION notification
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_spoof").set({
      type: "VERIFICATION",
      title: "Approved!",
      body: "Fake approval",
      read: false,
      actorId: BOB_UID,
      createdAt: t0,
    })
  );

  // Admin can send VERIFICATION notification
  await assertSucceeds(
    claimAdminDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_admin").set({
      type: "VERIFICATION",
      title: "Verification Approved",
      body: "Your Meldin badge is active.",
      read: false,
      createdAt: t0,
    })
  );

  // Alice can mark her notification read, Bob cannot read it
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").update({
      read: true,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").get()
  );

  // Reports: signed-in user creates OPEN report; only admin reads/resolves
  await assertSucceeds(
    aliceDb.collection("reports").doc("r1").set({
      reporterId: ALICE_UID,
      targetType: "POST",
      targetId: "post_bad",
      reason: "Contains spam links unrelated to education.",
      status: "OPEN",
      createdAt: t0,
    })
  );
  await assertFails(aliceDb.collection("reports").get());
  await assertSucceeds(claimAdminDb.collection("reports").get());
  await assertSucceeds(
    claimAdminDb.collection("reports").doc("r1").update({
      status: "RESOLVED",
      adminNote: "Reviewed and removed.",
      resolvedBy: CLAIM_ADMIN_UID,
    })
  );

  // Audit logs: admin-only create/read, strictly immutable (no update/delete)
  await assertFails(
    aliceDb.collection("admin_audit_logs").doc("log1").set({
      adminId: ALICE_UID,
      action: "APPROVE",
      targetType: "USER",
      targetId: ALICE_UID,
      createdAt: t0,
    })
  );
  await assertSucceeds(
    claimAdminDb.collection("admin_audit_logs").doc("log1").set({
      adminId: CLAIM_ADMIN_UID,
      action: "RESOLVE_REPORT",
      targetType: "REPORT",
      targetId: "r1",
      summary: "Removed spam post",
      createdAt: t0,
    })
  );
  await assertFails(
    claimAdminDb.collection("admin_audit_logs").doc("log1").update({ summary: "Tampered" })
  );
  await assertFails(claimAdminDb.collection("admin_audit_logs").doc("log1").delete());
});

test("Users can comment on posts, edit/delete only their own comments, and update counters by 1", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t0 = pastDate(10000);

  await assertSucceeds(
    adminDb.collection("posts").doc("post_1").set({
      authorId: ADMIN_UID,
      authorName: "Meldin Official",
      authorVerified: true,
      type: "ARTICLE",
      title: "Welcome to Meldin",
      description: "First post",
      bodyText: "Full article content.",
      category: "Education",
      likesCount: 0,
      commentsCount: 0,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").collection("comments").doc("c_1").set({
      postId: "post_1",
      userId: ALICE_UID,
      authorName: "Alice",
      authorVerified: false,
      text: "Great article!",
      createdAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").update({
      commentsCount: 1,
      updatedAt: pastDate(3000),
    })
  );
  await assertFails(
    aliceDb.collection("posts").doc("post_1").update({
      commentsCount: 50,
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("comments").where("postId", "==", "post_1").get()
  );
  await assertFails(
    bobDb.collection("posts").doc("post_1").collection("comments").doc("c_1").update({
      text: "Edited by Bob",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("posts").doc("post_1").collection("comments").doc("c_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").collection("comments").doc("c_1").delete()
  );
});

test("Personal library (saved_posts), Private Studio (private_items), likes, and dislikes stay isolated", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t0 = pastDate(5000);

  await assertSucceeds(
    adminDb.collection("posts").doc("post_eng").set({
      authorId: ADMIN_UID,
      authorName: "Meldin Official",
      authorVerified: true,
      type: "LONG_VIDEO",
      title: "Engagement Test",
      description: "Testing real metrics",
      category: "Science & Research",
      likesCount: 0,
      dislikesCount: 0,
      savesCount: 0,
      sharesCount: 0,
      viewsCount: 0,
      commentsCount: 0,
      reportCount: 0,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_posts").doc("post_eng").set({
      postId: "post_eng",
      userId: ALICE_UID,
      type: "LONG_VIDEO",
      title: "Engagement Test",
      savedAt: t0,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved_posts").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private_items").doc("priv_1").set({
      userId: ALICE_UID,
      type: "ARTICLE",
      title: "Private Note",
      description: "Personal study",
      category: "Education",
      createdAt: t0,
      updatedAt: t0,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("private_items").get());

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_eng").collection("dislikes").doc(ALICE_UID).set({
      userId: ALICE_UID,
      createdAt: pastDate(3000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_eng").update({
      dislikesCount: 1,
      updatedAt: pastDate(3000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_eng").update({
      likesCount: 1,
      dislikesCount: 0,
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_eng").update({
      reportCount: 1,
      viewsCount: 1,
      savesCount: 1,
      sharesCount: 1,
      updatedAt: pastDate(1500),
    })
  );
  await assertFails(
    aliceDb.collection("posts").doc("post_eng").update({
      viewsCount: 0,
      updatedAt: pastDate(1000),
    })
  );
});
