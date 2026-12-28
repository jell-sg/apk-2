# v2.5.42 — Asset Path Fix

- Preserve real AstcInPack directories rather than flattening into Art/Audio/UI. The Fix Icon archive reported by the user contains an AstcInPack/UI/android/Atlas_Hero_Head.unity3d entry previously mapped to UI/android/Atlas_Hero_Head.unity3d.
- Shared path mapping is used by scan, preview, automatic backup and extraction; AstcInPack backup entries use the existing virtual PACK prefix for correct restore.
- Keep rejection of genuine duplicate destinations; detect case-only collisions conservatively in preview and extraction. Reject dot/NUL and reserved transaction path components.
- Version code 92, UserService 43. Admin and Firebase Rules unchanged.
- JVM tests of actual path matcher and backup live-path mapping: nine valid mappings, four unsafe paths, distinct atlas destinations. Kotlin PSI syntax check passed. Android build and real ZIP/device tests not performed. Existing backups are not migrated; previous incorrectly mapped assets may need official resource repair before new backups.
