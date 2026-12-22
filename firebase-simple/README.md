# Ryuza Official Script — Simple Serial Key (Realtime Database)

This version avoids Cloud Functions and Firestore. It uses Firebase Authentication (Email/Password) plus Firebase Realtime Database.

## How the simple license flow works

1. You choose/type the serial key yourself in `public/admin.html`.
2. The admin page derives a Firebase Authentication account from that key in a deterministic way. The raw serial is not stored in Realtime Database.
3. The admin page writes a license record under `/licenses/{authUid}` with `active`, `expiresAtMs`, `label`, and `keyLast4`.
4. The APK derives the same credentials from the entered serial, signs in to Firebase Auth, and reads only `/licenses/{itsOwnUid}`.
5. The APK opens only when that record exists, is active, and its expiry is still in the future. It rechecks while the app remains open.
6. While the app is in the foreground, the APK writes a heartbeat to `/presence/{authUid}/{sessionId}` every 45 seconds. The app marks it offline on background; the admin page treats heartbeats older than 90 seconds as offline.

No Cloud Functions, service account, Firestore, or Blaze plan for Functions is needed.

## Firebase Console setup

1. Open Firebase project `skinml-8871f`.
2. In **Authentication → Sign-in method**, enable **Email/Password**.
3. Make sure **Realtime Database** exists and its URL matches the APK config: `https://skinml-8871f.firebaseio.com`.
4. In **Authentication → Users**, create your admin user using Email/Password. Copy its UID.
5. Your admin Authentication UID is already set to:

   `9SeBQEIngxarlC5THvz61k6iO8V2`

   In Realtime Database → Data, create `/admins` if it does not exist, then add the child key below with Boolean value `true`:

   ```json
   {
     "9SeBQEIngxarlC5THvz61k6iO8V2": true
   }
   ```

   The same setup is included in `Ryuza-Admin-UID-Setup.json`. Import that file's content **inside the `/admins` node only**. Do not import it at the database root because that could replace existing database data.

6. Publish the current `database.rules.json` in Realtime Database → Rules. It lets an admin read/write the license list and read presence data. A valid licence account can write only its own presence session and read only its own licence record; normal users cannot read the global presence list or write licence data.

## Publish the HTML admin page

Install Firebase CLI and run from this folder:

```bash
npm install -g firebase-tools
firebase login
firebase use skinml-8871f
firebase deploy --only database,hosting
```

Open `https://skinml-8871f.web.app/admin.html` or `https://skinml-8871f.web.app/admin`.

If your project uses a different Hosting site domain, use the URL shown by Firebase after deploy. Add that domain under Authentication → Settings → Authorized domains if Firebase asks.

## Create a serial key

- Log in with the admin email/password.
- Enter a serial key you made yourself (10–64 uppercase letters, numbers, hyphens, or underscores).
- Set its expiry date/time and optional customer note.
- Press **SIMPAN SERIAL KEY**.
- Send that exact serial to the user.

Suggested: use at least 16–24 random characters, for example `RYUZA-6Q8M-4K2P-9Z7W`. Do not use predictable keys such as `RYUZA12345`.

You can change expiry, revoke, reactivate, or delete each license from the list. Deleting a license removes its database record; the Authentication account remains harmlessly in place and can be reused if the same serial is re-added.

## Database structure

```text
admins/
  ADMIN_AUTH_UID: true
licenses/
  LICENSE_AUTH_UID/
    label: "Customer name"
    keyLast4: "9Z7W"
    active: true
    expiresAtMs: 1799999999000
    createdAtMs: 1797000000000
    updatedAtMs: 1797000000000
presence/
  LICENSE_AUTH_UID/
    INSTALL_SESSION_ID/
      online: true
      lastSeenAtMs: 1797000000000  // resolved by Firebase server timestamp
```

The serial itself is not stored in the database. The APK and admin page derive the same Firebase Auth credentials from the manually chosen key.

## Important limits

- Online connection is required to validate the key. This simple version fails closed when Firebase cannot be reached.
- Expiry is checked by the APK against the device clock after reading the Firebase record. Without server-side code, a determined user who modifies the APK or device clock may bypass client-side checks. This is a simple licensing gate, not an unbreakable DRM system.
- Someone who has a valid serial can share it with others; this simple version does not bind the key to one device.
- Firebase Authentication accounts created for keys cannot be removed by the client-side admin page. Deleting/revoking the Realtime Database license record is enough to block the unmodified APK.
- Never set `.read: true` or `.write: true` on the database root. Do not place an Admin SDK service-account key in the APK or HTML page.


## v2.0.1 security update

Publish the latest `database.rules.json`. Normal licence accounts can read their own record only when `active === true` and `expiresAtMs > now` (Firebase server time). Admins retain access to the full `/licenses` node. Newly-created keys in the admin page must be at least 20 characters and contain a mix of letters and digits. The APK encrypts cached serial/refresh-token values with Android Keystore and checks expiry against Firebase response time.

This no-Functions approach is only a hardening layer, not absolute anti-tamper protection. A patched local APK can skip an in-app gate; true enforcement needs a trusted server-side validator and attestation such as App Check/Play Integrity.


## Live usage statistics (v2.1.9)

The admin dashboard subscribes to `/presence` and `/licenses` in realtime. It displays unique serial-key accounts with a fresh heartbeat (90-second window), the count of active/unexpired license records, the total number of stored licence accounts, and a masked live-user list. One serial key used on multiple devices is counted as one account, with its session count shown in the list. The APK sends heartbeat updates every 45 seconds only while foregrounded. Stale presence records may remain in the database but are not counted as online.

The `presence` rules are intentionally restricted: a valid user account may write only under its own auth UID; only an admin may read the full presence tree. Deploy the supplied `database.rules.json` before expecting live statistics.

## Device details in admin dashboard (v2.3.3)
Publish the root `database.rules.json` / `Ryuza-Realtime-Database-Rules-Device-Info.json` to Realtime Database. The app sends brand/model, Android release/API, battery percentage/status, charging state, and app version in each authenticated presence session. Admin read access remains restricted to `/presence`; a user can only write beneath their own authenticated UID.
