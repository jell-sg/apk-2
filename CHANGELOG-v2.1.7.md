# Ryuza Official Script v2.1.7

## ZIP reader compatibility
- Replaced the single-pass-only ZIP reader with `ZipFile` central-directory reading as the primary path. This handles more standard ZIP layouts, including ZIP64 and entries using data descriptors when supported by the Android runtime.
- For content providers that expose non-seekable file descriptors, the service stages the archive to a temporary file before reading it.
- Added a sequential `ZipInputStream` fallback when the central directory is absent or non-standard but local ZIP records remain readable.
- Error messages now identify the failing archive entry and its compression method when an entry cannot be decompressed.
- Preserved limits of 100,000 entries and 2 GiB uncompressed matched assets. Temporary staging is capped at 3 GiB.
- Bumped the Shizuku UserService generation to 23 so the updated reader is loaded after installing this release.

## Version
- `versionCode = 22`
- `versionName = 2.1.7`

## Compatibility note
- Password-encrypted archives and uncommon compression methods such as Deflate64/AES may still require an archive library that supports those formats. The updated error message should identify the failing entry/method instead of reporting every failure as an invalid ZIP.
