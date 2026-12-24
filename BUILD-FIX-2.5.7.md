# Build fix v2.5.7

Fixed the Kotlin Release compilation error at `MainActivity.kt` in the catalog category scroller.

- Replaced the invalid `HorizontalScrollView.LayoutParams` reference with `FrameLayout.LayoutParams` for the child container hosted by `HorizontalScrollView`.
- Kept version name, version code, package ID, Firebase configuration, and signing workflow unchanged.

Build this source with the existing GitHub Actions workflow and the same `RYUZA_SIGNING_BUNDLE` secret.
