# Vellum

A colorful, offline-only encrypted vault for Android (Kotlin, Jetpack Compose, Material 3 Expressive). Store cards, logins, PINs, live 2FA codes (with QR scanning), recovery/API keys, and notes with zero cloud tracking and zero `INTERNET` permission.

## Download
- **[Vellum.apk (v4.8.0 · arm64-v8a, most phones)](https://github.com/ksisodiya90/vellum/raw/apk/Vellum.apk)** — Android 8.0+ (`8.2 MB`, `versionCode 22`)
  - SHA-256: `2a9ffe4562faa6ee8041d5df5608b7aafc061c8e779da28598a062801e15087c`
- **[Vellum-armeabi-v7a.apk (v4.8.0 · older 32-bit ARM)](https://github.com/ksisodiya90/vellum/raw/apk/Vellum-armeabi-v7a.apk)** — Android 8.0+ (`7.4 MB`, `versionCode 22`)
  - SHA-256: `7b212297246297896905a7ca8ed5f8211b731647ddaa27b173bad5cb67c60565`
- [Browse `apk` branch](https://github.com/ksisodiya90/vellum/tree/apk)

## Highlights
- **Sectioned Settings & Cleaner Chrome (v4.8.0):** Reorganized **Settings** behind a sticky 3-tab switcher separating **`Security`** (Vault health checkup, **Important · Access & Locks**, **Autofill**, **Privacy & Clipboard**, and **Device check & danger zone**), **`Customize`** (live preview card, **Quick presets**, **Theme & color palette**, **Mix & Match Studio** with each control in its own clean row, and **Retro & CRT effects**), and **`About`** (version hero card, security & privacy summary, and open-source licenses). Removed the telemetry status strip and its toggle completely (legacy prefs JSON files containing `showTelemetryStrip` continue to load safely).
- **Cohesive Theme Studio, Square Skins & Interchangeable Fonts (v4.7.0):** Every element now transforms cohesively with the active theme via unified `LocalVaultShapes`, `themedSwatch`, `CardSurfacePattern`, `VaultProgressRing`, `VaultSwitch`, and `VaultFilterPill`. **Only Material 3 (`Pill`) uses circles** — `Cyber` uses diagonal chamfers + neon dual-tone rims + diagonal stripes, `HUD` uses micro-cut squares + L-reticle corner brackets + octagonal radar + crosshair ticks, and `Console` uses razor-sharp `0dp` rectangles + terminal top rules + square pixel grids + horizontal scan bands. Added **6 interchangeable customization controls** (`Corner shape`, `Font family` using 0 KB native Android families including Condensed, Light, Serif, Tech Mono & Monospace, `Card colors`, `Frame border`, `Backdrop pattern`, and `Glow & scanline intensity`) plus live preview and consistent Autofill/CRT theming.
- **Cyberpunk, HUD, Console & CRT Studio (v4.6.0):** Added 5 new themes (`Cyberpunk`, `Matrix CRT`, `Amber CRT`, `HUD Cyan`, `Synthwave` — **9 total**), 4 interface skins (`Expressive`, chamfered `Cyber`, reticle-bracket `HUD`, monospace `Console`), 4 matching GPU backdrops (Aurora, scrolling Cyber grid, sweeping HUD radar, phosphor matrix), 6 one-tap presets, live preview card, **Roomy/Compact** density, optional **CRT TV scanlines/glass overlay**, **CRT power-on animation** (with Preview button), plus Android UI updates (predictive back opt-in, `680dp` responsive tablet cap, `40dp` chip height, `11sp` min badges).
- **2-digit card expiry fix (v4.5.1):** Combined card expiry autofill always pastes `MM/YY` (e.g., `10/31` instead of `10/2031`, or `1031` on 4-char slashless fields), ambiguous year-only inputs default to 2 digits (`31`), spaced strings like `10 / 2031` normalize cleanly, and pasted 4-digit-year expiries collapse immediately to `MM/YY` in the editor.
- **Autofill card & password-update fixes (v4.5.0):** Switched to Dataset-level authentication for reliable one-tap card/login filling across Android 8–16 & Chrome (capped Chrome compatibility mode at `711900039` per Chrome 137+ guidance), expanded card-number/expiry heuristics & same-origin card window merging, added `NEW_PASSWORD` detection + multi-step username recovery, preserved trusted HTTPS URLs when `webScheme` is empty, and added an **Update password?** prompt (with account chooser, duplicate suppression, and `passwordHistory` preservation).
- **Unified color system (v4.4.0):** Replaced scattered hardcoded rainbow colors across chrome, backdrop, heroes, Bento hub, search pills, filter chips, Backup, Security/Settings, Generator, and revealed-secret pills with theme-harmonized `VaultExtraColors` derived from the active `SeedPalette` (or Material You wallpaper colors) with guaranteed ≥ 4.5:1 white-ink contrast.
- **Refined UI/UX craft (v4.3.0):** Calm 60/30/10 aurora backdrop balance, hue-tinted soft shadows, crisp specular hairline borders, strict 4/8-pt spacing tokens, tighter typography weights, sleek compact heroes putting cards/PINs/2FA codes above the fold, trust badges (`Argon2id · AES-256-GCM · 100% Offline`), status-icon snackbars, smart empty-search quick-jump chips, and reassuring backup/checkup closure pills.
- **2FA QR code scanner (v4.2.0):** Scan standard `otpauth://totp/` website QR codes offline via live camera (**CameraX + ZXing `QRCodeReader`**, **+39 KB** after R8!) or import a QR screenshot via Android's Photo Picker (zero storage permission). Handles dark-mode inverted QRs, real-world spaces/padding, `SHA1`/`SHA256`/`SHA512`, `6`/`8` digits (`4-4` grouping), unknown extra params, and clear diagnostics for unsupported `HOTP` / `otpauth-migration://` QRs.
- **Streamlined navigation & top bar (v4.1.0):** Shared top bar puts **Backup**, **Security & Settings** (with audit badge), and **Lock** within thumb reach; expandable floating dock holds **Cards**, **PIN & Pass** (PINs, Passwords & embedded Generator), **2FA**, and **More** (Keys, Notes grid, Pinned & global search).
- **Encrypted Google Drive backup (v4.1.0):** Save or share ciphertext-only `Argon2id + AES-256-GCM` `.vault.json` backups to Google Drive via Android's document picker or a non-exported, cache-only `FileProvider` (with zero-overwrite cleanup and zero `INTERNET` permission), plus 1-tap **Restore**.
- **Small split APKs:** Compact **`8.2 MB`** (`arm64-v8a`) and **`7.4 MB`** (`armeabi-v7a`) downloads with 100% offline ML Kit OCR, pure-Java QR scanning, and full bundled open-source notices (Apache 2.0, BSD, Bouncy Castle, ZXing, ML Kit).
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
