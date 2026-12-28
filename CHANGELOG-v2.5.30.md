# 2.5.30 — Global Stability Edition
- Removed Neural assistant dialog and all three entry points (home, settings, utility hub).
- Retained ordinary Shizuku Doctor, existing extraction and backup logic, and language preferences.
- Added 53 exact English translations and localized several direct/dynamic ZIP progress and error messages. Existing raw data is not automatically translated.
- Renamed Indonesian language option to Bahasa Indonesia.
- Bumped versionName to 2.5.30 and versionCode to 80; UserService unchanged at 39.
- Included the last bilingual admin HTML, with release title updated; authentication code unchanged.

## Validation and limitations
Kotlin PSI syntax checks and local JVM backup/language tests, JSON/XML parsing, admin JavaScript syntax checks and ZIP integrity checks. No Android SDK/Gradle build or device/Firebase login test available. English coverage is still partial; dynamic server messages and older strings may remain untranslated. No claim that all pre-existing bugs are resolved. Existing restore does not remove new files introduced by scripts; no new uninstall engine introduced. Existing Firebase rules, signing and mandatory Shizuku gate unchanged.
