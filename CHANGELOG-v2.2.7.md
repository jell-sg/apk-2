# Ryuza Official Script v2.2.7

## GitHub Actions duplicate drawable resource fix

- Added `scripts/clean-duplicate-drawables.sh` to remove stale JPG copies only when a PNG with the same drawable resource basename exists.
- Added a pre-build GitHub Actions step to run the cleanup before Android resource merging.
- Added a duplicate image-resource audit that fails early with the conflicting filenames if any duplicate basename remains.
- Kept transparent PNG artwork and all `R.drawable.*` references unchanged.
- Bumped Android versionCode to 32 and versionName to 2.2.7.

The source archive already contains the transparent PNG files only. The cleanup is included because an existing GitHub repository can retain old JPG files when new project files are uploaded over the top instead of replacing the repository contents.

## Build status

The cleanup script and archive structure were validated locally. A full Android Gradle build was not run in this environment.
