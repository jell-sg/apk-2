# Dynamic Island and iOS Activity UI — v2.5.9

The app now includes an in-app, iPhone-inspired Dynamic Island pill. It is an application-local overlay and does not request Android overlay permission.

## States connected to real application work
- Idle: compact `RYUZA OFFICIAL / READY` pill.
- Shizuku: permission request, binding, binder loss, extractor health check, and recovery retry.
- ZIP: Download-folder scan, archive validation, and preview/storage check.
- Download: actual byte count and Content-Length progress for the Hero & Skill patch.
- Install: actual file/byte progress from the Shizuku extractor callback.
- Results: success/error state and summary.

The island expands from a compact pill for active work and collapses back to the idle pill after a result. The content area reserves a safe band so the overlay does not cover the page header.

## Dialog consistency
All reusable Android dialogs use the shared premium presenter with rounded surfaces, blue iOS-inspired primary buttons, consistent typography, softened dim, and entrance animation. The Shizuku guide dialog also uses the same presenter.

No Firebase Rules change is required for this UI-only update.
