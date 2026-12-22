# Ryuza Official Script v2.2.8

## Gradle-level duplicate drawable guard

- Moved duplicate drawable cleanup into `app/build.gradle.kts` and attached it directly to every Android `merge*Resources` task.
- The cleanup runs regardless of which GitHub Actions workflow invokes Gradle.
- Searches every `src/main/res/drawable*` qualifier directory, groups images by Android resource basename, and keeps one preferred image format (PNG first to preserve transparency).
- Keeps the shell cleanup script as an early CI audit, now covering all drawable qualifier directories.
- This fixes old JPG files retained by GitHub when new files are uploaded over an existing repository instead of deleting/replacing the repository contents.
- Bumped Android versionCode to 33 and versionName to 2.2.8.

## Build status

The duplicate-cleanup logic was tested against a simulated stale-repository overlay containing the reported JPG/PNG pairs. The archive and static project checks passed. A full Android Gradle build was not run in this environment.
