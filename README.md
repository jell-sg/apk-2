# Ryuza Official Script — v2.5.36 VIP Spark Preview

Android package: `com.ryuzaofficialscriptml`. Version code 86.

Build via existing GitHub Actions. Keep `RYUZA_SIGNING_BUNDLE` unchanged.

VIP uses Realtime Database and Anonymous Authentication, no Cloud Functions. See README-VIP-SPARK.md and CHANGELOG-v2.5.36-VIP-Spark.md for setup and limitations. Use database.rules.json at the project root, not historical rules files.


## v2.5.37 Studio Preview
Use `Ryuza-Admin-v2.5.37-Studio.html`. Keep deployed Spark v2.5.36 Rules (identical). See CHANGELOG-v2.5.37-Studio.md. Test product edit, order approval, VIP download, theme switches and smaller screens before publishing.

## v2.5.38 VIP Download Fix
Use Ryuza-Admin-v2.5.38-VIP-Download-Fix.html. Keep the existing Spark Rules; no Cloud Functions. VIP download follows up to five HTTPS redirects, requires a ZIP file, and reports HTTP failures. Edit product links in admin, then use Perbarui link unduhan for each affected active order (approval snapshots the URL). No serial or expiration change is needed. Test with the actual file host and Android build before release.
