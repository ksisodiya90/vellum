# SecureVault v3.0 — Polished Design, Interop & Security Prompt

## Rewritten Prompt
> Redesign and upgrade **SecureVault** (offline-only Android Kotlin + Jetpack Compose password & credit-card vault, zero `INTERNET` permission) to feel calm, minimalistic, tactile, and meticulously crafted under the **Material 3 Expressive** design system while adding high-value vault workflows and fixing all concurrency, crypto, and UX issues.
>
> ### Visual Design, Spacing & Motion (Material 3 Expressive)
> - Strictly follow a **4dp/8dp spacing grid**, unified **4dp-grid shape scale**, and M3 type scale with `tnum` tabular numerals on card numbers, expiries, TOTP codes, entropy bits, and counts.
> - Fix **dark-mode tonal surface separation** (cards cleanly elevated above background in both light and dark modes), give every seed palette (`Ocean`, `Cobalt`, `Terracotta`, `Sage`) its own harmonized neutrals (no teal leakage), define explicit `inverseSurface`/`inverseOnSurface`/`inversePrimary` tokens (zero default lavender leakage), ensure ≥4.5:1 WCAG contrast on all badges/icons, and sync status/navigation bar icon polarity dynamically.
> - Use **dual spring motion physics**: bouncy **spatial springs** (corner morphs, press scales, list placement `animateItem()`, shared-axis tab transitions, expandable FAB menu, dice spin, scanner bracket lock-on) and critically damped **effects springs** (color/alpha/elevation with zero overshoot), respecting system reduced-motion.
> - Use **48dp minimum touch targets**, proper ripples/semantics, true **2dp segmented card stacks** (`20dp` outer / `4dp` inner corners), and a **4-tab Navigation Bar** bringing **Generator** to the forefront: `Vault` | `Generator` | `Security` (with alert badge) | `Backup`. Place snackbars in `Scaffold(snackbarHost)` so they never overlap the FAB.
>
> ### Core Features to Add & Polish
> - **Password & Passphrase Generator (Dedicated Tab):** Syntax-colored monospace readout (letters / digits / symbols), `Random | Passphrase | PIN` connected mode switcher, discrete haptic slider (`8–64` chars / `4–8` words), guard preventing empty character pools, fixed 4-bar strength meter, floating pill toolbar (`Regenerate` · `Copy` · `Use in Login`).
> - **Offline Camera Card Scanner:** On-demand `CAMERA` permission (zero `INTERNET`, bundled offline ML Kit Text Recognition + CameraX), ISO/IEC 7810 ID-1 (`1.586:1`) cutout overlay, corner brackets that spring-morph green on Luhn-valid lock-on, live detection chips (`Number`, `Expiry`, `Name`), flash toggle, zero disk image saving, smooth handoff into `EditorSheet` with a live **visual card mini-preview**.
> - **Cross-Vault Import & Export (Interoperability):** Import encrypted SecureVault JSON, plaintext JSON, **Bitwarden JSON/CSV**, **Chrome/Edge/Brave CSV**, **1Password CSV**, **KeePassXC CSV**, and **Firefox CSV** with deduplicated preview, `assignedIdCount` warning, and conflict resolution (`Keep newer` vs `Overwrite`). Export encrypted SecureVault `.vault.json` (default, fresh Argon2id salt/DEK), **Bitwarden JSON** (cards + logins + keys/notes), **Chrome/Bitwarden Login CSV**, or plaintext JSON — with all unencrypted exports gated behind master passphrase re-auth and a calm collapsible warning. Track `Last backed up` date.
> - **High-Value Vault Essentials:** **TOTP / 2FA codes** (RFC 6238 Base32 / `otpauth://` URI paste, live 30s countdown ring + one-tap copy chip), **Favorites/pinned items**, **5-second Undo Delete**, **Password History** (last 5 previous login passwords), and **tappable Health Audit findings** that filter the Vault tab.
>
> ### Hardening & Bug Fixes
> - Move session state, `Mutex`-serialized atomic writes (`File.createTempFile` + `fd.sync()` + `ATOMIC_MOVE`), `sessionGeneration` guards, and DEK copying into an **`AndroidViewModel`** so rotation never logs out or corrupts saves.
> - Fix the 3-digit expiry `StringIndexOutOfBoundsException`, SAF `ON_STOP` empty-backup race, `CHANGE_MASTER_PASS` premature Keystore deletion, `loadEnvelope()` corruption masking, corrupt-payload auto-wipe, `System.currentTimeMillis()` lockout bypass (`elapsedRealtime()`), bounded import reads & KDF parameter validation, `JSONObject` `"null"` string coercion, `openOutputStream(uri, "wt")`, `filterTouchesWhenObscured` on Dialog/Sheet windows, and clipboard ownership check before wiping.
> - Enforce zero `INTERNET` / `ACCESS_NETWORK_STATE` permissions via `tools:node="remove"`, keep `allowBackup="false"`, run unit tests, and verify release APK with `aapt2` and `apksigner`.

---

# Vellum v3.2 — Colorful, Gradient-Rich & Playful Refresh

## Rewritten Prompt
> Refresh **Vellum** (offline-only Android Kotlin + Jetpack Compose encrypted vault, zero `INTERNET` permission) into a **cheerful, vibrant, playful, and interactive** Material 3 Expressive experience — without sacrificing cryptographic security, accessibility, or visual calm.
>
> ### Per-Card & Per-Password Gradient Identity
> - Give **every credit card** its own **distinct, standalone rounded gradient card** (generous spacing between cards, decorative geometric sheen, EMV chip, network pill, optional due/bill pill, interactive tap-to-peek eye toggle to reveal/mask digits in place, and frosted quick-copy chips).
> - Give **every password/login, key, and note** its own **single-color gradient card** (12 curated cheerful presets: Lagoon, Coral, Mango, Berry, Iris, Mint, Cobalt, Plum, Sunset, Meadow, Indigo, Harbor) with **auto-assigned distinct gradients** per section so items never blend into a monochrome list — plus a live **gradient swatch picker** inside `EditorSheet` (persisted encrypted inside `VaultItem.colorKey`, never in plaintext metadata).
> - Maintain **≥4.5:1 WCAG contrast** on every gradient card using deep-rich white-ink stops on vibrant cards/logins/keys, frosted translucent white copy pills & live TOTP chips, and high-contrast light/dark pastel gradients for notes.
>
> ### Colorful Icons & Playful Interactivity
> - Give every tab in the **floating pill navigation bar** its own vibrant active color (`Home` = Lagoon, `Generator` = Iris, `Security` = Mint, `Backup` = Coral), make the morphing `+` FAB and staggered pop-up menu pills vivid individual gradients, and add **colorful gradient icon tiles** across Home section headers, Security settings/posture rows, and Backup cards.
> - Upgrade **Generator** with a live **strength-reactive gradient hero card** (shifting smoothly from Coral → Mango → Lagoon → Mint as entropy rises), bright high-contrast monospace character coloring, playful colorful pool chips, and a bouncy 360° dice spin.
> - Upgrade **Security** with a **multi-color sweep-gradient health score ring**, **Backup** with joyful Lagoon→Iris and Mint→Sky hero cards, and **Auth** screens with soft ambient aurora gradient orbs and a tap-to-bounce Vellum shield mark.
> - Add delightful spring press-bounce (`scale 0.97f`), celebratory copy-check pop animations, and colorful active filter chips — while preserving **100% offline encryption**, `FLAG_SECURE`, biometric `CryptoObject`, zero `INTERNET` / `ACCESS_NETWORK_STATE`, and `allowBackup="false"`.
