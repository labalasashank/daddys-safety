# Firebase Setup Guide — Daddy's Safety

Both apps (`:app-parent` and `:app-kids`) share one Firebase project. No real credentials are checked into this repository.

## 1. Create the Firebase Project

1. Open the [Firebase Console](https://console.firebase.google.com/) and create a project (e.g., `daddys-safety-dev`).
2. Enable **Authentication** → Email/Password (plus additional providers if desired later).
3. Enable **Cloud Firestore** in production mode (we will deploy `firebase/firestore.rules`).
4. Enable **Firebase Cloud Messaging (FCM)**.
5. Enable **Firebase App Check** (Play Integrity for release builds, Debug provider for local dev builds).
6. Upgrade to Blaze plan when deploying **Cloud Functions** (required by Firebase for outbound runtime / Gen 2 functions).

## 2. Register Both Android Apps

Register **four** Android app entries (or two for release + two for debug):

| App | Package Name | Config Destination |
|---|---|---|
| Daddy's Safety Parent (Release) | `com.daddyssafety.parent` | `app-parent/google-services.json` |
| Daddy's Safety Parent (Debug) | `com.daddyssafety.parent.debug` | Included in same `app-parent/google-services.json` |
| Daddy's Safety Kids (Release) | `com.daddyssafety.kids` | `app-kids/google-services.json` |
| Daddy's Safety Kids (Debug) | `com.daddyssafety.kids.debug` | Included in same `app-kids/google-services.json` |

> Template files (`google-services.json.template`) are provided in each module folder. Real `google-services.json` files are ignored by `.gitignore`.

As soon as `app-parent/google-services.json` and `app-kids/google-services.json` exist, Gradle automatically applies `com.google.gms.google-services`, and `FirebaseStatusProvider` reports **Firebase Ready** with the live `projectId`.

## 3. Deploy Firestore Rules, Indexes & Cloud Functions

Install **Node.js 20 LTS** and the Firebase CLI first:

```powershell
npm install -g firebase-tools
firebase login
cd "d:\Daddy's Safety\firebase"
firebase use --add   # select your project
firebase deploy --only firestore:rules,firestore:indexes
cd functions
npm install
npm run build
cd ..
firebase deploy --only functions
```

## 4. Firestore Collections (14 total)

Defined in `core/firebase/.../FirestoreCollections.kt`:

- `families`
- `users`
- `children`
- `devices`
- `pairingSessions`
- `appUsage`
- `appRestrictions`
- `screenTimePolicies`
- `locationSharing`
- `geofences`
- `notifications`
- `emergencyEvents`
- `monitoringSessions`
- `auditLogs`

## 5. Production Release Signing (Separate from Debug)

1. Generate a private upload keystore outside the repository.
2. Provide keystore path and passwords via environment variables or a gitignored `signing.properties`.
3. Add SHA-1 and SHA-256 fingerprints for your release keystore to Firebase Console so App Check and Auth work in production.
