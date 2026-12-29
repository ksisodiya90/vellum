# Vellum

A colorful, offline-only encrypted vault for Android (Kotlin, Jetpack Compose, Material 3 Expressive). Store cards, logins, PINs, recovery/API keys, and notes with zero cloud and zero `INTERNET` permission.

## Download
- **[Download Vellum.apk (v3.9.0)](https://github.com/ksisodiya90/vellum/raw/apk/Vellum.apk)** — Android 8.0+ (`~11.2 MB`, `versionCode 12`) · [Browse `apk` branch](https://github.com/ksisodiya90/vellum/tree/apk)
- SHA-256: `16f302323dd5081aa0cf70cd3d73d1eeb130bce32bee68be5b4ce256fc3f69fd`

## Highlights
- **Scramble-reveal (v3.9.0):** Crisp left-to-right decode animation whenever you reveal card numbers, CVVs, Card/UPI/ATM PINs, login passwords (new 20s inline peek on cards), live 2FA/TOTP rotations, Generator outputs, editor fields, password history, and auth passphrases. Instant hide on lock/toggle-off & Reduced-Motion-aware.
- **Living aurora & silky motion (v3.8.0):** Mood-reactive drifting radial aurora backdrop, breathing shield halo, subtle hero glass shimmer, staggered Bento entrances, and directional slide/scale transitions (all GPU draw-phase & Reduced-Motion-aware). APK shrunk **44.5 MB → 11.2 MB** (`arm64-v8a` + `armeabi-v7a`, compressed native libs, English resources, unused BouncyCastle tables stripped) with zero features lost.
- **Dedicated sections (v3.7.0):** Colorful 2-column Bento Hub with full-screen views for **Cards** (bank/network filters & billing dates), **PINs** (UPI/ATM + linked Card PINs behind step-up reveal), **Logins** (2FA/audit filters & Chrome CSV shortcut), **Keys**, **Notes** (2-column pastel grid), and **Pinned**.
- **Smart Chrome CSV import:** Auto-detects Chrome `Passwords.csv` (including `android://` app URIs) and matches unique existing logins by `(host, username)` so re-imports update without duplicating. *(Chrome exports passwords only, not cards.)*
- **Encrypted & offline:** AES-256-GCM envelope encryption, Argon2id KDF (`46 MiB`), `BiometricPrompt` + Keystore `CryptoObject`, `FLAG_SECURE`, `HIDE_OVERLAY_WINDOWS`, `usesCleartextTraffic="false"`, and `allowBackup="false"`.
- **Offline Autofill (v3.6.0):** Fill logins and credit cards across apps and browsers with API 30+ inline keyboard chips, domain/public-suffix matching, `http://` warnings, optional save prompts, CVV step-up gating, and live TOTP auto-copy. Enable in `Security → Enable Vellum Autofill` (in Chrome: `Settings → Autofill services → Autofill using another service`).
- **Red-team hardened (v3.5.0):** Master-passphrase re-auth gates encrypted & plaintext exports, atomic DEK-rotation locking, persistent Argon2id Step-Up PIN lockout, domain-separated v2 PIN hashing, JSON/CSV DoS & formula-injection guards, privacy veil on `ON_PAUSE`, background auto-lock timer, Android 10+ clipboard clear retry, and autofill exclusion.
- **Distinctive card branding:** 35 crisp offline vector logos for major Indian & global banks (HDFC, ICICI, SBI, Axis, Kotak, BoB, IDFC, IndusInd, PNB, Canara, HSBC, Amex, etc.), 9 card network logos (Visa, Mastercard, RuPay, Amex, Diners, Discover, JCB, UnionPay, Maestro), and metallic card tier pills (Infinite, Signature, World Elite, Select, Platinum, Gold).
- **Reveal lock for CVV & PINs:** Save card PINs and standalone UPI/ATM/mPINs; viewing or copying any CVV or PIN requires fresh biometric, passphrase, or Argon2id 6-digit security PIN verification and auto-hides after 20s.
- **Playful & colorful:** Standalone gradient cards, unique per-item gradients with a live swatch picker, a floating pill toolbar, and a colored `+` menu.
- **Everyday tools:** Password/passphrase/PIN generator, offline CameraX + ML Kit card scanner, live TOTP 2FA codes, password history, and Bitwarden/Chrome/KeePass/1Password import & export.

## Build
```bash
gradle testDebugUnitTest assembleRelease --no-daemon --console=plain
```

> Source code is public to view; only the repository owner can edit or push changes.
