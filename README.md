# Vellum

A colorful, offline-only encrypted vault for Android (Kotlin, Jetpack Compose, Material 3 Expressive). Store cards, logins, PINs, recovery/API keys, and notes with zero cloud and zero `INTERNET` permission.

## Download
- **[Vellum.apk (v4.0.0 · arm64-v8a, most phones)](https://github.com/ksisodiya90/vellum/raw/apk/Vellum.apk)** — Android 8.0+ (`8.1 MB`, `versionCode 13`)
  - SHA-256: `f41176fd7ac4a75c22a69a998bad0a25d3bcdd88fa660d51a49e6645f8901323`
- **[Vellum-armeabi-v7a.apk (v4.0.0 · older 32-bit ARM)](https://github.com/ksisodiya90/vellum/raw/apk/Vellum-armeabi-v7a.apk)** — Android 8.0+ (`7.2 MB`, `versionCode 13`)
  - SHA-256: `0e5c7bcfabbc814b889fdb9fa0b47651831434e2abd6c6c794b3864677b7a73b`
- [Browse `apk` branch](https://github.com/ksisodiya90/vellum/tree/apk)

## Highlights
- **Smaller split APKs (v4.0.0):** Per-ABI split packaging shrinks the download **44.5 MB → 11.2 MB → 8.1 MB** (`arm64-v8a`) and **7.2 MB** (`armeabi-v7a`) while keeping 100% offline ML Kit OCR, zero `INTERNET`, and full license compliance.
- **Friendly Settings & OSS licenses (v4.0.0):** Plain-language Settings layout with collapsible **Advanced & device check**, **About & Legal**, and an in-app **Open-source licenses** viewer bundling Apache 2.0, BSD, Bouncy Castle, and full ML Kit third-party notices.
- **IP & trademark cleanup (v4.0.0):** Removed all third-party bank/card-network logo replicas, co-brand aliases, and proprietary tier names in favor of clean user-typed issuer monograms, neutral card-type badges (`CREDIT`, `DEBIT`, `PREPAID`, `VIRTUAL`), and generic style pills (`Standard`, `Gold`, `Platinum`, `Metal`, `Travel`, etc.).
- **Security audit hardening (v4.0.0):** Focused-window Autofill scoping, trusted-browser checks for `webDomain` claims, shared-host public-suffix isolation (`github.io`, `vercel.app`, `pages.dev`, etc.), punycode/unknown-scheme/HTTPS-downgrade warnings, process-wide vault & prefs mutex coordination, lossless browser CSV re-imports preserving 2FA/history/metadata, shared sensitive clipboard TOTP handling, `onStop()` autofill locking, `FLAG_SECURE` during inline peeks, 48dp reveal tap targets, UTF-16-safe scramble-reveal, Unicode CSV formula neutralization, and fail-closed release signing.
- **Scramble-reveal (v3.9.0):** Crisp left-to-right decode animation when revealing card numbers, CVVs, PINs, login passwords (20s inline peek), live 2FA/TOTP codes, Generator outputs, editor fields, and passphrases. Instant hide on pause/lock & Reduced-Motion-aware.
- **Living aurora & silky motion (v3.8.0):** Mood-reactive drifting radial aurora backdrop, breathing shield halo, subtle hero glass shimmer, staggered Bento entrances, and directional slide/scale transitions.
- **Dedicated sections & offline Autofill (v3.6.0–v3.7.0):** 2-column Bento Hub for **Cards**, **PINs** (standalone + linked Card PINs behind step-up reveal), **Logins**, **Keys**, **Notes**, and **Pinned**; plus offline Android Autofill (`Settings → Autofill`).
- **Encrypted & offline:** AES-256-GCM envelope encryption, Argon2id KDF (`46 MiB`), `BiometricPrompt` + Keystore `CryptoObject`, `FLAG_SECURE`, `HIDE_OVERLAY_WINDOWS`, `usesCleartextTraffic="false"`, and `allowBackup="false"`.
- **Everyday tools:** Password/passphrase/PIN generator, offline CameraX + ML Kit card scanner, live TOTP 2FA codes, password history, and compatible JSON/CSV import & export.

## Build
```bash
# Signed with VELLUM_KEYSTORE_* env vars (fails closed if unset)
gradle testDebugUnitTest assembleRelease --no-daemon --console=plain

# Local debug-key sideload build
gradle testDebugUnitTest assembleRelease -PallowDebugSigning=true --no-daemon --console=plain
```

> Independent project; not affiliated with any bank, card network, browser, or password manager. Source code is public to view; only the repository owner can edit or push changes.
