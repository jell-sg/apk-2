# RYUZA 2.5.47 — Neon Version Guardian (preview)

## APK
- Build 97; existing package, official signing and UserService 45 unchanged.
- Read `/appControl` from RTDB before activating a saved serial and on resume. Foreground polling targets 30 seconds, with network timeout and a maximum 90-second grace from the last successful read. Cold launch fails closed if policy is unavailable. An already received restriction remains active until a valid new policy is read.
- `minSupportedVersionCode` / `blockedVersionCodes` enforce update; `maintenanceEnabled` locks access; `autoExitEnabled` closes the Activity after a five-second countdown for unsupported versions only. No process-kill or silent APK install. Download opens the existing official WhatsApp channel.
- Do not close during recorded active engine operations. Block new extract, preview, repair, restore and backup export entry points while restricted. Existing engine implementation and AIDL unchanged.
- Soft updates retain existing notice. Old APKs can only enforce fields their own code understands; no retroactive auto-exit.

## Admin
- New Version Guardian page; set latest/minimum, auto-exit, maintenance, blacklist, notice, and see reported online sessions grouped by version. Publish validates inputs, asks confirmation before locking and reads back policy. Cyan dark style, stacked sections, constrained long lists, responsive navigation. Existing auth, license, announcements and monitoring retained. New controls use Indonesian labels; complete English localization not audited.

## Setup (do not overwrite production data)
1. Back up existing RTDB Rules, compare and merge `database.rules.json`, publish. Only appControl policy is public read; admins remain the only writers. Do not store secrets in appControl. All other Rules unchanged.
2. Open `admin/RYUZA-Admin-v2.5.47-Version-Guardian.html`, sign in with existing admin and use Kontrol Update. Set latest code 97/name 2.5.47 and minimum 0 at first; disable maintenance and clear blacklist, publish. If appControl is missing, this initializes it. Do not import the example over the entire database.
3. Build with existing GitHub Actions and signing secret, install and test. Publish new APK on official channel first. Then set minimum 97 and Auto Exit on. Existing versions with old mandatory notice may block after next license check but won't gain automatic exit.
4. Emergency unlock: min 0, empty blacklist, maintenance off, save; the APK must reach Firebase to receive changes.

## Checks and limits
Kotlin/JVM standalone policy decisions (13 checks), rollback, backup archive, ZIP integrity and asset path safety; Kotlin PSI syntax, HTML IDs and JS syntax, JSON/XML/ZIP integrity. No Android SDK build, device testing, Firebase Rules emulator or live deployment was performed. Guard relies on official client's lifecycle and reported active operations; not DRM or protection from modified clients. Version monitor uses existing presence records, not verified device attestation. Scheduled updates, direct APK downloading, update hash/signature workflow and new English admin translations not implemented. No VIP/AI changes.
