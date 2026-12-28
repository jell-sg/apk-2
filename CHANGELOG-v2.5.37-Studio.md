# 2.5.37 Studio (preview)

- Theme-driven VIP palette, redesigned checkout duration selector and payment total, inline modal feedback, compact catalog actions and revised home navigation.
- Correct stale VIP tab refresh, refresh only changed data or countdown minute, hide expired download controls, estimated server time for display; authorization remains Rules-based.
- Check displayed price against fresh catalog before creating order. Validate phone input.
- Admin product editor scrolls to populated form, preserves edit ID and displays mode and save result; product thumbnails; retain prior ServerTime approval fix.
- Refine shared theme surfaces, typography, spacing, navigation motion and HUD palette. Respect Lite and Android animator settings.
- Firebase Rules unchanged from 2.5.36. Spark only. No change to signing, Shizuku version, existing data paths or QRIS.
- Validation: Kotlin PSI syntax, JS syntax, mocked product form edit/reset, JSON/XML and ZIP integrity. No Android SDK/Gradle or live Firebase available; UI not device-rendered. Some legacy secondary dialogs, translations and fixed colors remain.
