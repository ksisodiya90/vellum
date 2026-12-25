# Vellum

A colorful, offline-only encrypted vault for Android (Kotlin, Jetpack Compose, Material 3 Expressive). Store cards, logins, PINs, recovery/API keys, and notes with zero cloud and zero `INTERNET` permission.

## Highlights
- **Encrypted & offline:** AES-256-GCM envelope encryption, Argon2id KDF (`46 MiB`), `BiometricPrompt` + Keystore `CryptoObject`, `FLAG_SECURE`, and `allowBackup="false"`.
- **Reveal lock for CVV & PINs:** Save card PINs and standalone UPI/ATM/mPINs; viewing or copying any CVV or PIN requires fresh biometric, passphrase, or Argon2id 6-digit security PIN verification and auto-hides after 20s.
- **Playful & colorful:** Standalone gradient cards, unique per-item gradients with a live swatch picker, a floating pill toolbar, and a colored `+` menu.
- **Everyday tools:** Password/passphrase/PIN generator, offline CameraX + ML Kit card scanner, live TOTP 2FA codes, password history, and Bitwarden/Chrome/KeePass/1Password import & export.

## Build
```bash
gradle testDebugUnitTest assembleRelease --no-daemon --console=plain
```

> Source code is public to view; only the repository owner can edit or push changes.
