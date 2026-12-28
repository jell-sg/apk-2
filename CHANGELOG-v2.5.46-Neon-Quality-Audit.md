# RYUZA 2.5.46 — Neon Quality Audit (Preview)

Version code 96. Shizuku UserService 45. Base: 2.5.45 Neon Reimagine Preview.

## Audit / implementation / review

- A1 — Aurora and HUD continuously scheduled frames even when scrolled offscreen; HUD did not stop on window focus loss. Added shared visible-area/focus guard and scroll listener with detach cleanup.
- A2 — Replaced poster views retained queued image downloads; image cache could be published via a non-atomic copy. Cancel obsolete/detached requests, remove cancelled queued work, check interruption before reading/decoding, only promote images by rename; update cache access timestamps. Network reads may still take up to their timeout to unblock.
- A3 — Greeting fade ignored Lite mode; greeting timer survived pause; old home animators could survive transition to license gate. Stop relevant timers/animations and localize greetings explicitly.
- A4 — Privileged preview, backup, restore and extract accepted arbitrary destination strings despite the storage gate supporting only Global MLBB assets. Restrict these entry points to the existing supported root and reject canonical path aliases/reserved directories. Bump UserService version; AIDL unchanged.
- A5 — Merge of two backups silently skipped repeated equivalent destination paths even inside one source archive. Reject within-archive collisions while preserving first-seen files across distinct backups. Legacy full-asset backup routine also includes AstcInPack encoded using the existing PACK convention.

## Actual checks run

- Four standalone Kotlin/JVM regression suites compiled and executed: rollback, backup merge, ZIP integrity, asset path safety. Includes duplicate mapped paths, CRC/size failure, decompression bounds, normal vs AstcInPack paths and symlink aliases.
- Kotlin PSI syntax check: 18 Kotlin/KTS files, zero syntax errors. This is not Android type checking.
- JSON/XML parsed; 31 raster image resources verified; referenced drawable/mipmap names found.
- Compared to base ZIP: no deletion of original files; Firebase Rules, Android manifest, signing workflow and AIDL unchanged. No AI or VIP added.

## Outstanding risks / limits

Android SDK and Gradle unavailable in the audit environment. No Android compilation, actual Shizuku/Binder execution, FPS/memory measurement, Firebase login or visual/device tests. Reconnect Shizuku after installing. Rollback after a process is killed is not an automatic recovery system; existing successful-install restores do not remove all newly added assets. Localization is not complete. Canonical-path guard is a pre-operation check, not a complete solution against concurrent external filesystem changes. Existing installer, logo, theme and data retained. Do not treat this as a production certification or independent third-party audit.

Standalone regression runner: `bash tests/run-regression.sh` (requires Kotlin CLI and JDK). GitHub Actions build workflow remains unchanged. `firebase-config/appControl-v2.5.46.json` is an optional example, not automatically deployed.
