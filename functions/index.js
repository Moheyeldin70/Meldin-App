/**
 * Meldin 2.0 — Cloud Functions v2 Scaffold
 *
 * NOTE: Deploying Cloud Functions requires Firebase Blaze plan and manual CLI deployment:
 *   cd functions && npm install && firebase deploy --only functions
 *
 * Database target: ai-studio-android-meldin-9d75cee5-fdb7-4cac-bd66-64411c99eb19
 */
const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const admin = require("firebase-admin");

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-meldin-9d75cee5-fdb7-4cac-bd66-64411c99eb19";
const db = admin.firestore();
db.settings({ databaseId: DATABASE_ID });

/**
 * 1) Push FCM notification whenever a document is created inside /users/{userId}/notifications/{notifId}.
 */
exports.dispatchPushNotification = onDocumentCreated(
  {
    document: "users/{userId}/notifications/{notifId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const data = event.data?.data();
    const userId = event.params.userId;
    if (!data) return;

    const profileSnap = await db.collection("profiles").doc(userId).get();
    const fcmToken = profileSnap.get("fcmToken");
    if (!fcmToken) return;

    try {
      await admin.messaging().send({
        token: fcmToken,
        notification: {
          title: data.title || "Meldin",
          body: data.body || "",
        },
        data: {
          type: data.type || "ACCOUNT",
          targetPostId: data.targetPostId || "",
          targetUserId: data.targetUserId || "",
        },
      });
    } catch (err) {
      console.error("FCM delivery failed:", err.message);
    }
  }
);

/**
 * 2) Sync verification badge to /profiles/{userId} and notify user whenever admin updates application status.
 */
exports.onVerificationStatusChange = onDocumentUpdated(
  {
    document: "verification_applications/{appId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const before = event.data?.before?.data();
    const after = event.data?.after?.data();
    if (!before || !after || before.status === after.status) return;

    const userId = after.userId;
    const isApproved = after.status === "APPROVED";

    if (isApproved) {
      await db.collection("profiles").doc(userId).set(
        {
          verified: true,
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    }

    await db.collection("users").doc(userId).collection("notifications").add({
      type: "VERIFICATION",
      title: `Verification: ${after.status.replaceAll("_", " ")}`,
      body: after.adminFeedback || after.requestedInfo || "Your Meldin verification application status has changed.",
      read: false,
      targetUserId: userId,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  }
);

/**
 * 3) Callable admin function to assign Firebase Custom Claim `admin: true/false`.
 * Caller must already hold `admin: true` or verified owner email.
 */
exports.setAdminClaim = onCall(async (request) => {
  const token = request.auth?.token;
  const callerIsAdmin =
    token?.admin === true ||
    (token?.email === "contact.meldin@gmail.com" && token?.email_verified === true);

  if (!callerIsAdmin) {
    throw new HttpsError("permission-denied", "Only authorized admins can grant admin claims.");
  }

  const { targetUid, grantAdmin } = request.data || {};
  if (!targetUid || typeof grantAdmin !== "boolean") {
    throw new HttpsError("invalid-argument", "Provide targetUid (string) and grantAdmin (boolean).");
  }

  await admin.auth().setCustomUserClaims(targetUid, { admin: grantAdmin });
  return { ok: true, targetUid, admin: grantAdmin };
});
