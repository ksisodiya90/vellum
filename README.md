# Vellum

A colorful, offline-only encrypted vault for Android (Kotlin, Jetpack Compose, Material 3 Expressive). Store cards, logins, PINs, recovery/API keys, and notes with zero cloud and zero `INTERNET` permission.

## Download
- **[Download Vellum.apk (v3.4.0)](https://github.com/ksisodiya90/vellum/raw/apk/Vellum.apk)** — Android 8.0+ (`~44.4 MB`, `versionCode 7`) · [Browse `apk` branch](https://github.com/ksisodiya90/vellum/tree/apk)
- SHA-256: `b93cf3cbcf782b7d5b83d4e01a0634dccd466a2117ecb6fb3dd617eabda404a9`

## Highlights
- **Encrypted & offline:** AES-256-GCM envelope encryption, Argon2id KDF (`46 MiB`), `BiometricPrompt` + Keystore `CryptoObject`, `FLAG_SECURE`, and `allowBackup="false"`.
- **Distinctive card branding:** 35 crisp offline vector logos for major Indian & global banks (HDFC, ICICI, SBI, Axis, Kotak, BoB, IDFC, IndusInd, PNB, Canara, HSBC, Amex, etc.), 9 card network logos (Visa, Mastercard, RuPay, Amex, Diners, Discover, JCB, UnionPay, Maestro), and metallic card tier pills (Infinite, Signature, World Elite, Select, Platinum, Gold).
- **Reveal lock for CVV & PINs:** Save card PINs and standalone UPI/ATM/mPINs; viewing or copying any CVV or PIN requires fresh biometric, passphrase, or Argon2id 6-digit security PIN verification and auto-hides after 20s.
- **Playful & colorful:** Standalone gradient cards, unique per-item gradients with a live swatch picker, a floating pill toolbar, and a colored `+` menu.
- **Everyday tools:** Password/passphrase/PIN generator, offline CameraX + ML Kit card scanner, live TOTP 2FA codes, password history, and Bitwarden/Chrome/KeePass/1Password import & export.

## Build
```bash
gradle testDebugUnitTest assembleRelease --no-daemon --console=plain
```

> Source code is public to view; only the repository owner can edit or push changes.
