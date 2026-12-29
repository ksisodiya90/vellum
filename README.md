# Vellum

A colorful, offline-only encrypted vault for Android (Kotlin, Jetpack Compose, Material 3 Expressive). Store cards, logins, PINs, live 2FA codes (with QR scanning), recovery/API keys, and notes with zero cloud tracking and zero `INTERNET` permission.

## Download
- **[Vellum.apk (v4.2.0 · arm64-v8a, most phones)](https://github.com/ksisodiya90/vellum/raw/apk/Vellum.apk)** — Android 8.0+ (`8.2 MB`, `versionCode 15`)
  - SHA-256: `8ba9bb5cb8ecb664fcd5484ff09a36a1a6ba06028d960d7d8edbef05653687b3`
- **[Vellum-armeabi-v7a.apk (v4.2.0 · older 32-bit ARM)](https://github.com/ksisodiya90/vellum/raw/apk/Vellum-armeabi-v7a.apk)** — Android 8.0+ (`7.3 MB`, `versionCode 15`)
  - SHA-256: `e10301b64c54bf29e7bf335e74c4364ac4a9e642f5d016fb34c37a679eb8dfc8`
- [Browse `apk` branch](https://github.com/ksisodiya90/vellum/tree/apk)

## Highlights
- **2FA QR code scanner (v4.2.0):** Scan standard `otpauth://totp/` website QR codes offline via live camera (**CameraX + ZXing `QRCodeReader`**, **+39 KB** after R8!) or import a QR screenshot via Android's Photo Picker (zero storage permission). Handles dark-mode inverted QRs, real-world spaces/padding, `SHA1`/`SHA256`/`SHA512`, `6`/`8` digits (`4-4` grouping), unknown extra params, and clear diagnostics for unsupported `HOTP` / `otpauth-migration://` QRs.
- **Streamlined navigation & top bar (v4.1.0):** Shared top bar puts **Backup**, **Security & Settings** (with audit badge), and **Lock** within thumb reach; expandable floating dock holds **Cards**, **PIN & Pass** (PINs, Passwords & embedded Generator), **2FA**, and **More** (Keys, Notes grid, Pinned & global search).
- **Encrypted Google Drive backup (v4.1.0):** Save or share ciphertext-only `Argon2id + AES-256-GCM` `.vault.json` backups to Google Drive via Android's document picker or a non-exported, cache-only `FileProvider` (with zero-overwrite cleanup and zero `INTERNET` permission), plus 1-tap **Restore**.
- **Small split APKs:** Compact **`8.2 MB`** (`arm64-v8a`) and **`7.3 MB`** (`armeabi-v7a`) downloads with 100% offline ML Kit OCR, pure-Java QR scanning, and full bundled open-source notices (Apache 2.0, BSD, Bouncy Castle, ZXing, ML Kit).
- **Security & privacy:** AES-256-GCM envelope encryption, Argon2id KDF (`46 MiB`), `BiometricPrompt` + Keystore `CryptoObject`, step-up lock for CVVs/PINs, offline Android Autofill with focused-window/trusted-browser checks, `FLAG_SECURE`, `HIDE_OVERLAY_WINDOWS`, `usesCleartextTraffic="false"`, and `allowBackup="false"`.
- **Everyday tools:** Scramble-reveal animations, mood-reactive aurora backdrop, password/passphrase/PIN generator, offline card scanner, password history, and compatible JSON/CSV import & export.

## Build
```bash
# Signed with VELLUM_KEYSTORE_* env vars (fails closed if unset)
gradle testDebugUnitTest assembleRelease --no-daemon --console=plain

# Local debug-key sideload build
gradle testDebugUnitTest assembleRelease -PallowDebugSigning=true --no-daemon --console=plain
```

> Independent project; not affiliated with any bank, card network, browser, or password manager. Source code is public to view; only the repository owner can edit or push changes.
