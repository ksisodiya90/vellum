# Vellum

A colorful, offline-only encrypted vault for Android (Kotlin, Jetpack Compose, Material 3 Expressive). Store cards, logins, PINs, live 2FA codes, recovery/API keys, and notes with zero cloud tracking and zero `INTERNET` permission.

## Download
- **[Vellum.apk (v4.1.0 · arm64-v8a, most phones)](https://github.com/ksisodiya90/vellum/raw/apk/Vellum.apk)** — Android 8.0+ (`8.1 MB`, `versionCode 14`)
  - SHA-256: `b2194ddcac3a44d05a0658aeb059ca95e0b6829284404c7ee205ee4ec934bd02`
- **[Vellum-armeabi-v7a.apk (v4.1.0 · older 32-bit ARM)](https://github.com/ksisodiya90/vellum/raw/apk/Vellum-armeabi-v7a.apk)** — Android 8.0+ (`7.3 MB`, `versionCode 14`)
  - SHA-256: `3a33d8e52125235e21b03b9c9d5090e55e202d3f7ac0ed07a65d329f4ee3e2df`
- [Browse `apk` branch](https://github.com/ksisodiya90/vellum/tree/apk)

## Highlights
- **Streamlined navigation & top bar (v4.1.0):** Shared top bar places **Backup**, **Security & Settings** (with audit badge), and **Lock** within thumb reach; expandable floating bottom dock puts **Cards**, **PIN & Pass** (PINs, Passwords & embedded Generator), **2FA**, and **More** (Keys, Notes grid, Pinned & global search) front and center.
- **2FA Authenticator tab (v4.1.0):** Dedicated offline RFC 6238 TOTP authenticator backed by encrypted login entries — live circular countdown rings, scramble-reveal rollover, 1-tap sensitive copy, and smart clipboard paste for `otpauth://` links (issuer/account auto-fill) or Base32 keys.
- **Encrypted Google Drive backup (v4.1.0):** Save or share ciphertext-only `Argon2id + AES-256-GCM` `.vault.json` backups to Google Drive via Android's document picker or a non-exported, cache-only `FileProvider` (with zero-overwrite cleanup and zero `INTERNET` permission), plus 1-tap **Restore**.
- **Smaller split APKs (v4.0.0–v4.1.0):** Per-ABI split packaging stays compact at **`8.1 MB`** (`arm64-v8a`) and **`7.3 MB`** (`armeabi-v7a`) with 100% offline ML Kit OCR and full bundled open-source notices.
- **Friendly Settings & trademark-free design (v4.0.0):** Plain-language Settings with collapsible **Advanced & device check**, **About & Legal**, in-app **Open-source licenses** viewer, user-typed issuer monograms, neutral card-type badges (`CREDIT`, `DEBIT`, `PREPAID`, `VIRTUAL`), and generic style pills.
- **Security & privacy:** AES-256-GCM envelope encryption, Argon2id KDF (`46 MiB`), `BiometricPrompt` + Keystore `CryptoObject`, step-up lock for CVVs/PINs, offline Android Autofill with focused-window/trusted-browser checks, `FLAG_SECURE`, `HIDE_OVERLAY_WINDOWS`, `usesCleartextTraffic="false"`, and `allowBackup="false"`.
- **Everyday tools:** Scramble-reveal animations, mood-reactive aurora backdrop, password/passphrase/PIN generator, offline CameraX + ML Kit card scanner, password history, and compatible JSON/CSV import & export.

## Build
```bash
# Signed with VELLUM_KEYSTORE_* env vars (fails closed if unset)
gradle testDebugUnitTest assembleRelease --no-daemon --console=plain

# Local debug-key sideload build
gradle testDebugUnitTest assembleRelease -PallowDebugSigning=true --no-daemon --console=plain
```

> Independent project; not affiliated with any bank, card network, browser, or password manager. Source code is public to view; only the repository owner can edit or push changes.
