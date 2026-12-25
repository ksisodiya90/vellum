# Vellum

A colorful, offline-only encrypted vault for Android (Kotlin, Jetpack Compose, Material 3 Expressive). Store cards, logins, PINs, recovery/API keys, and notes with zero cloud and zero `INTERNET` permission.

## Download
- **[Download Vellum.apk (v3.5.0)](https://github.com/ksisodiya90/vellum/raw/apk/Vellum.apk)** — Android 8.0+ (`~44.4 MB`, `versionCode 8`) · [Browse `apk` branch](https://github.com/ksisodiya90/vellum/tree/apk)
- SHA-256: `9f26cf2b2d5bfffbecac557c61f621246e9641e213bead0780726193d21fbf60`

## Highlights
- **Encrypted & offline:** AES-256-GCM envelope encryption, Argon2id KDF (`46 MiB`), `BiometricPrompt` + Keystore `CryptoObject`, `FLAG_SECURE`, `HIDE_OVERLAY_WINDOWS`, `usesCleartextTraffic="false"`, and `allowBackup="false"`.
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
