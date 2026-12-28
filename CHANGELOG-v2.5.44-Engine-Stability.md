# 2.5.44 — Engine Stability (preview)

Base: 2.5.43 Resource Repair. Version code 94, Shizuku UserService 44.

- Shared bounded ZIP CRC/size validation for scan, preview, extraction and backup archive reads/merge. Compare per-path size and CRC between extraction passes, including skipped files. Reject changed content before replacing that file; existing in-process rollback protects earlier writes.
- Sequential ZIP fallback counts decompressed ignored entries and stops on errors rather than implicitly draining them without a bound.
- Restore manifest returned via file descriptor (AIDL transaction 13, older IDs preserved). Validate manifest size before committing. Fix restore rollback to check original exists before atomically replacing target; unique stage temp names. Block new installs if install or restore rollback remains.
- Serialize FD-based backup service method with extract/restore; guard reconnect/restore during preview and resource-patch operations.
- Console adapts HUD height for short displays; fixed Close footer outside scrollable body. Backup cards follow theme surface.
- Fix Hero & Skill Icons remains in Backup. Existing Firebase rules, signing and admin unchanged; VIP/AI not reintroduced.

## Tests performed
- Kotlin PSI syntax parser for all .kt/.kts (not Android typechecking).
- JVM: tests/ZipIntegrityTest.kt, tests/SkinBackupArchiveTest.kt, tests/InstallRollbackTest.kt.
- Parse all JSON/XML; ZIP integrity.

Run JVM tests with Kotlin CLI (optional):
```
K=app/src/main/java/com/ryuzaofficialscriptml
kotlinc "$K/ZipIntegrity.kt" "$K/SkinBackupArchive.kt" "$K/InstallRollback.kt" tests/*.kt -d /tmp/ryuza-tests.jar
for t in ZipIntegrityTest SkinBackupArchiveTest InstallRollbackTest; do
  kotlin -classpath /tmp/ryuza-tests.jar com.ryuzaofficialscriptml.${t}Kt
done
```

## Limits / device test required
No Android SDK/Gradle/device in audit environment. Build via existing GitHub Actions with RYUZA_SIGNING_BUNDLE. Reconnect Shizuku after updating. Test ordinary skin ZIP, actual Fix Icon ZIP (including AstcInPack), large backup restore, failed install, both languages and small screens. No guarantee of FPS or bug-free release. In-process rollback does not yet automatically recover from sudden process death; preserve unresolved recovery directories. Successful restore does not remove files newly introduced by a previously successful install. Archive content is not a guarantee of game compatibility. No full UI rewrite or complete translation audit performed.
