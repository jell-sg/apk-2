#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
K=app/src/main/java/com/ryuzaofficialscriptml
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
kotlinc "$K/InstallRollback.kt" "$K/SkinBackupArchive.kt" "$K/ZipIntegrity.kt" "$K/AssetPathSafety.kt" "$K/VersionGuardian.kt" tests/*Test.kt -include-runtime -d "$TMP/tests.jar"
for T in InstallRollbackTest SkinBackupArchiveTest ZipIntegrityTest AssetPathSafetyTest VersionGuardianTest; do
  java -cp "$TMP/tests.jar" "com.ryuzaofficialscriptml.${T}Kt"
done
