# 2.5.29 — Global Neural Intelligence (Preview)

- Version code 79; extractor service protocol unchanged (39).
- English is the initial UI preference. Language controls are available on the serial gate and Settings. Changing language from Settings restarts the Activity and rechecks licensing and storage access. Busy operations block the switch.
- LocalLanguage provides 305 exact phrase translations for common interface text. Some legacy/dynamic messages, generated admin rows, Firebase announcement content, and service errors remain untranslated. This is not complete localization.
- Ryuza Neural is a local rule-based assistant, not a generative model. It uses actual client/server/permission/binder checks, backup archive counts/sizes, last recorded diagnostic error, catalogue matching/search, potential duplicate ZIP groups (name and size, not content hash), and device memory. ZIP inspection and Shizuku read/write testing use the existing tools. No remote AI API or model download.
- Existing backup, restore, licensing, and storage checkpoint remain unchanged. No new automatic file deletion, cross-script conflict resolver, or verified duplicate hashing.
- Admin HTML is delivered separately, based on the v2.5.28 Login Fix. English/Indonesian switching applies to static labels; some dynamic data and error messages remain in their original language.
- Kotlin PSI syntax, language smoke test and admin JavaScript syntax tested. No Android SDK build, live Firebase login or device test performed.
