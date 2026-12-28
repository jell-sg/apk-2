# 2.5.22 — Mandatory Storage & Client Setup

- Add a full-screen setup gate after valid license/initial permission onboarding and before the Home workspace is constructed. Existing users must also pass the gate on each new Activity/session. It does not store a permanent pass flag.
- Detect the supported installed/enabled MLBB Global package (`com.mobile.legends`); add narrowly scoped manifest package visibility for MLBB and Shizuku.
- Verify Shizuku server, permission, live extractor binder, ping, and actual read/write/delete access in the existing game assets directory. The probe uses a uniquely named temporary file and deletes it, without modifying existing assets. It will not create the game's assets directory when it is absent.
- Recheck access when Save & Continue is pressed. A failed probe, missing client, revoked permission, dead binder, or timed-out probe leaves the gate locked. Close exits rather than revealing Home.
- Show the four reference engine options. Shizuku Direct is the supported engine. Wireless ADB opens Shizuku to configure its server, not a separate embedded ADB client. Folder Access and Legacy Folder Access are explicitly unavailable, not simulated. No fake success status or storage-access bypass.
- Existing catalog, backup, extraction, licensing, signing and Home layout remain in place. Bump UserService from 36 to 37 to include the new AIDL method; versionName 2.5.22, versionCode 72.

## Verification and limitations

- Kotlin parser check on MainActivity.kt and ExtractUserService.kt; XML/JSON validation; AIDL method and version checks; ZIP integrity.
- Host JVM smoke test of the same access-probe logic with a temporary fixture: invalid path rejected, missing folder rejected, two successful probes, original file unchanged and no temporary residue.
- This is not a complete Android Gradle build or on-device Shizuku test. Root-directory probing does not guarantee access to every nested file, and a forcibly killed service may leave a temporary probe file. Only Global is supported in the original backend; no separate regional client/SAF/ADB engine is added.

## GitHub Actions device checklist

1. Build via existing workflow/signing bundle. Install/update without changing the package name.
2. Verify a valid license opens setup, including when the prior onboarding preference is already set.
3. Verify missing or disabled MLBB, inactive Shizuku, denied Shizuku permission, or missing assets folder cannot enable Save & Continue.
4. Start Shizuku, grant permission, and download MLBB resources. Verify the real test succeeds and a second test is required on Save & Continue.
5. Stop Shizuku after a successful probe but before pressing Save. Verify no Home entry until reconnected and tested.
6. Test Close/Back and relaunch; the setup is required again. Confirm normal install/backup/restore after successful entry.
