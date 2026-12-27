# Ryuza Official Script v2.0.1 — Serial Key Hardening

- Realtime Database rules now deny user reads for inactive or expired licences using Firebase server time (`now`).
- Added per-device Android Keystore AES/GCM encryption for cached serial and refresh token.
- Migrates legacy plaintext licence preferences to encrypted storage.
- Cross-checks expiry against Firebase HTTP Date header.
- Periodic Firebase licence revalidation reduced from 120 seconds to 60 seconds.
- Admin page requires newly-created serial keys to be at least 20 characters with mixed letters/digits and varied characters.
- Existing serial keys remain accepted in APK for compatibility.

## Important

This does not provide unbreakable protection against a modified APK. Server-side validation (Cloud Functions/Cloud Run) and app attestation (Firebase App Check/Play Integrity) are needed for stronger anti-tamper protection.
