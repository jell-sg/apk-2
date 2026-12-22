# Ryuza Official Script v2.1.2

## Kotlin compile fixes
- `HorizontalScrollView.fillViewport` was changed to the correct Kotlin synthetic property `isFillViewport`.
- The invalid `HorizontalScrollView.LayoutParams` reference was changed to `FrameLayout.LayoutParams`, matching the `HorizontalScrollView` child container.
- App versionCode incremented to 17 and versionName set to 2.1.2.

All existing v2.1.1 features, including automatic ZIP scanning in Download, saved-skin catalog, Firebase serial-key gate, native skin catalog, Shizuku extraction, and the target assets folder, are retained.
