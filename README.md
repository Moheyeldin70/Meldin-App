# Meldin 2.0

Meldin is an international, open knowledge-sharing Android application built with Kotlin, Jetpack Compose, Material 3, and Firebase. It focuses on educational, scientific, linguistic, technical, and useful informational content — excluding video games and meaningless entertainment.

## Core Features

- **Open Public Publishing**: Any authenticated, non-suspended user can publish long videos, short videos, images, and formatted articles publicly without admin approval or verification.
- **Drafts & Rich Formatting**: Save private drafts under `/users/{uid}/drafts`, preview formatted markdown-style content safely in Compose, attach media via the zero-permission Android Photo Picker, edit/delete your own publications, and tag posts with a country code.
- **20-Category Hierarchical Taxonomy**: Categories A–T (`DefaultTaxonomy.kt`) covering Education, Mathematics, Physics, Chemistry, Biology, Languages (with skill subcategories), Programming & Coding, Web Development, Computer Science, Technology, Medicine & Health Sciences, Engineering, Business & Economics, History, Geography, Arts & Literature, Philosophy & Psychology, Productivity & Personal Development, Science & Research, and Law & Social Sciences. Admins can also manage live categories in Firestore.
- **Discovery Feeds & Centered Home Navigation**: 5-tab navigation (`Explore`, `Publish`, **Home** centered, `Library`, `Account`) with `For You`, `Following`, `Latest`, `Trending`, and `Local` feeds (`FeedRanker.kt`). Local discovery prioritizes your country and nearby region without hiding international content.
- **Meldin Verification System**: Optional trust indicator (never a publishing gate). Users apply through the Verification Center, track statuses (`Not Submitted`, `Pending Review`, `Under Review`, `Additional Information Required`, `Approved`, `Rejected`), receive status-change notifications, and resubmit after rejection. Admins review, note, request info, approve, or reject inside the Admin Hub.
- **Social Graph & Notifications**: Follow/unfollow creators with atomic counter updates, public creator profiles, in-app notification inbox, unread badge, channel preferences, and optional API 33+ notification permission prompt.
- **Admin Hub**: 7-tab moderation console (Overview, Verification, Users, Moderation, Categories, Reports, and immutable Audit Logs) protected by server-verified Firebase Custom Claims (`admin: true`) or the verified owner email (`contact.meldin@gmail.com`).
- **Authentication & Autofill**: Inline Email & Password sign-in/sign-up by default with Google (Credential Manager), Microsoft, Facebook, and Yahoo alternatives side-by-side below, plus Android Autofill support. No anonymous authentication is used.
- **Multilingual & RTL**: 12 languages including full English and Arabic RTL support.

## Architecture

- **UI**: Jetpack Compose + Material 3, adaptive `NavigationBar` (compact) / `NavigationRail` (wide screens), edge-to-edge layout, `48.dp` accessible touch targets.
- **State**: MVVM via `MeldinViewModel` exposing `StateFlow` collected with lifecycle awareness.
- **Data Layer**:
  - `MeldinRepository`: posts, comments, likes/dislikes/views/saves/shares, private items, admin vault, starter pack.
  - `Meldin2Repository`: profiles, follows, drafts, dynamic categories, verification workflow, notifications, reports, moderation, audit logs.
  - `PreferencesManager`: DataStore preferences (theme, language, country code, local discovery toggle, interests).
- **Backend**: Firebase Auth, Cloud Firestore (named database `ai-studio-android-meldin-9d75cee5-fdb7-4cac-bd66-64411c99eb19`), optional Firebase Storage (`storage.rules`), and ready-to-deploy Cloud Functions v2 scaffold (`functions/`).

## Firebase Setup

### 1. Firestore Security Rules
Security rules are defined in `firestore.rules` (see `firebase-blueprint.json` for schema documentation) and tested with `firestore.test.js`.

Run the local rules test suite:
```bash
firebase emulators:exec --only firestore --project demo-no-project \
  "FIRESTORE_EMULATOR_HOST=127.0.0.1:8085 node --test firestore.test.js"
```

Deploy rules:
```bash
firebase deploy --only firestore:rules
```

### 2. Firebase Storage (Manual Console Step)
`storage.rules` is included for user-scoped media uploads (`/posts/{userId}/...`, `/avatars/{userId}/...`). Enable **Firebase Storage** in the Firebase Console and deploy:
```bash
firebase deploy --only storage
```

### 3. Cloud Functions & FCM Push Delivery (Manual Blaze Step)
The `functions/` directory contains Cloud Functions v2 handlers targeting the named Firestore database:
- `dispatchPushNotification`: sends FCM notifications when notification documents are created.
- `onVerificationStatusChange`: notifies users when verification application status changes.
- `setAdminClaim`: HTTPS callable for granting/revoking the `admin: true` custom claim.

Deploy on a Firebase project upgraded to the **Blaze** plan:
```bash
cd functions
npm install
cd ..
firebase deploy --only functions
```

### 4. Granting Admin Custom Claims
After deploying `setAdminClaim` (or using the Firebase Admin SDK locally):
```js
admin.auth().setCustomUserClaims(TARGET_UID, { admin: true });
```
Admins must sign out and back in for the refreshed ID token to include `admin: true`.

### 5. Authentication Providers & SHA-1
In Firebase Console → Authentication → Sign-in method:
- Enable **Email/Password** and **Google** (add your debug & release SHA-1 fingerprints).
- Configure OAuth providers (**Microsoft**, **Facebook**, **Yahoo**) with the Firebase redirect URI if desired.

## GitHub Actions & Secrets

- **`.github/workflows/build-ci.yml`**: Runs JVM/Robolectric unit tests and builds `Meldin-debug.apk` on pushes and pull requests.
- **`.github/workflows/release.yml`**: Runs tests, builds Debug APK plus signed Release APK/AAB (when signing secrets are set), and publishes a GitHub Release on `v*` tags or manual dispatch.

Configure these repository secrets under **Settings → Secrets and variables → Actions**:

| Secret | Purpose |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Base64-encoded upload keystore (`.jks`) |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Key alias (`app/build.gradle.kts` uses `upload`) |
| `ANDROID_KEY_PASSWORD` | Private key password |
| `GOOGLE_SERVICES_JSON` | Contents of `app/google-services.json` (if not committed) |
| `DEBUG_KEYSTORE_BASE64` | Optional base64 debug keystore matching Firebase SHA-1 |

## Manual Release Procedure

1. Verify tests and builds pass locally:
   ```bash
   ./gradlew :app:testDebugUnitTest --console=plain
   ./gradlew :app:assembleDebug --console=plain
   ```
2. Ensure all required GitHub Secrets are configured.
3. Commit and push to GitHub, then tag a release:
   ```bash
   git tag v2.0.0
   git push origin v2.0.0
   ```
4. GitHub Actions (`Meldin Release`) will run tests, build signed artifacts, and publish the GitHub Release automatically.

## Security & Privacy

- **Zero-trust Firestore Rules**: Global default-deny, owner-isolated drafts/library/private studio, bounded ±1 engagement & follower counters, immutable audit logs, and server-side verification badge protection (`authorVerified` / `verified`).
- **Least-Privilege Android Permissions**:
  - `INTERNET`, `ACCESS_NETWORK_STATE` (install-time).
  - `POST_NOTIFICATIONS` (optional runtime request on Android 13+).
  - `ACCESS_COARSE_LOCATION` (optional runtime request only when the user taps detect country; country-level geocoding only, no fine/background location).
  - Media selection uses the zero-permission Android Photo Picker (`PickVisualMedia`).
- **No Anonymous Auth**: All writes require authenticated user identity.
- **ProGuard / R8**: `app/proguard-rules.pro` keeps `@Keep` annotations, Firestore data models, Firebase SDKs, Credential Manager, Coroutines, and Coil.
