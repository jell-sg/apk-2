# v2.5.10 — Compile fix: crossfadeIllustration

- Added the missing `crossfadeIllustration(ImageView, fromRes, toRes, durationMs)` helper used by the result illustration cycle.
- Uses Android `TransitionDrawable` with cross-fade enabled and a bounded transition duration.
- Falls back to setting the next illustration directly if drawable transition setup fails.
- Kept app version `2.5.10` / versionCode `60`; this is a compile fix for the failed build, not a new release version.
