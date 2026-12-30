package dev.localvault.secure

import dev.localvault.secure.autofill.AutofillFieldRole
import dev.localvault.secure.autofill.AutofillFormKind
import dev.localvault.secure.autofill.AutofillMatcher
import dev.localvault.secure.autofill.AutofillOrigin
import dev.localvault.secure.autofill.AutofillSaveBuffer
import dev.localvault.secure.data.VaultStorage
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.VaultItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AutofillMatcherTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    @Test
    fun domainMatchingRespectsSubdomainsIndianSuffixesAndBlocksLookalikes() {
        assertEquals("github.com", AutofillMatcher.normalizeHost("https://user:pass@www.github.com:443/login"))
        assertEquals("hdfcbank.co.in", AutofillMatcher.registrableDomain("netbanking.hdfcbank.co.in"))
        assertEquals("sbi.bank.in", AutofillMatcher.registrableDomain("retail.onlinesbi.sbi.bank.in"))
        assertEquals("192.168.1.10", AutofillMatcher.registrableDomain("http://192.168.1.10:8080/admin"))

        val logins = listOf(
            VaultItem(id = "exact", type = ItemType.LOGIN, site = "GitHub", url = "https://github.com", username = "a@b.c"),
            VaultItem(id = "hdfc", type = ItemType.LOGIN, site = "HDFC Bank", url = "https://hdfcbank.co.in", username = "12345"),
            VaultItem(id = "app", type = ItemType.LOGIN, site = "MyApp", url = "androidapp://com.example.vaulted", username = "u1"),
            VaultItem(id = "evil", type = ItemType.LOGIN, site = "Evil", url = "https://github.com.evil.example", username = "bad"),
        )

        val ghMatches = AutofillMatcher.matchLogins(logins, AutofillOrigin(webDomain = "gist.github.com", webScheme = "https"))
        assertEquals(listOf("exact"), ghMatches.map { it.item.id })
        assertEquals(80, ghMatches.first().score)

        // Lookalike host must NOT match legitimate github.com
        val lookalikeMatches = AutofillMatcher.matchLogins(logins, AutofillOrigin(webDomain = "evilgithub.com", webScheme = "https"))
        assertTrue(lookalikeMatches.isEmpty())

        // Indian multi-part public suffix match
        val hdfcMatches = AutofillMatcher.matchLogins(logins, AutofillOrigin(webDomain = "netbanking.hdfcbank.co.in", webScheme = "https"))
        assertEquals(listOf("hdfc"), hdfcMatches.map { it.item.id })

        // Exact androidapp:// package match
        val appMatches = AutofillMatcher.matchLogins(logins, AutofillOrigin(packageName = "com.example.vaulted"))
        assertEquals(listOf("app"), appMatches.map { it.item.id })
        assertTrue(appMatches.first().isVerifiedMatch)

        // Native package token fallback is flagged as unverified
        val nativeGh = AutofillMatcher.matchLogins(logins, AutofillOrigin(packageName = "com.github.android"))
        assertEquals(listOf("exact"), nativeGh.map { it.item.id })
        assertFalse(nativeGh.first().isVerifiedMatch)

        // Unverified webDomain claim from arbitrary non-browser app must NOT match trusted domain
        val spoofed = AutofillMatcher.matchLogins(
            logins,
            AutofillOrigin(packageName = "com.evil.fake", webDomain = "github.com", webScheme = "https", unverifiedWebClaim = true),
        )
        assertTrue(spoofed.isEmpty())

        // Reject dangerous schemes, leading dots, backslashes, bidi/zero-width chars
        assertEquals("", AutofillMatcher.normalizeHost("android://hash@com.example.app/"))
        assertEquals("", AutofillMatcher.normalizeHost("javascript:alert(1)"))
        assertEquals("", AutofillMatcher.normalizeHost(".github.com"))
        assertEquals("", AutofillMatcher.normalizeHost("github.com\\@evil.com"))
        assertEquals("", AutofillMatcher.normalizeHost("github\u200B.com"))

        // Punycode warning
        assertTrue(AutofillOrigin(webDomain = "xn--pple-43d.com", webScheme = "https").isPunycode)

        // Shared hosting suffixes must isolate tenant subdomains
        assertEquals("alice.github.io", AutofillMatcher.registrableDomain("alice.github.io"))
        assertEquals("bob.pages.dev", AutofillMatcher.registrableDomain("bob.pages.dev"))
        assertEquals("app.vercel.app", AutofillMatcher.registrableDomain("sub.app.vercel.app"))
        val tenantLogins = listOf(VaultItem(id = "t1", type = ItemType.LOGIN, site = "Alice", url = "https://alice.github.io", username = "u"))
        assertTrue(AutofillMatcher.matchLogins(tenantLogins, AutofillOrigin(webDomain = "evil.github.io", webScheme = "https")).isEmpty())

        // HTTP insecure warning (excluding localhost / 127.0.0.1 / [::1]) + unknown scheme flag
        assertTrue(AutofillOrigin(webDomain = "example.com", webScheme = "http").isHttpInsecure)
        assertFalse(AutofillOrigin(webDomain = "localhost", webScheme = "http").isHttpInsecure)
        assertFalse(AutofillOrigin(webDomain = "[::1]", webScheme = "http").isHttpInsecure)
        assertFalse(AutofillOrigin(webDomain = "example.com", webScheme = "https").isHttpInsecure)
        assertTrue(AutofillOrigin(webDomain = "example.com", webScheme = "").isSchemeUnknown)
        assertTrue(AutofillMatcher.requiresInsecureConfirm(logins.first(), AutofillOrigin(webDomain = "github.com", webScheme = "http")))
        assertTrue(AutofillMatcher.requiresInsecureConfirm(logins.first(), AutofillOrigin(webDomain = "github.com", webScheme = "")))
    }

    @Test
    fun fieldClassificationAndCardExpiryFormattingWork() {
        assertEquals(
            AutofillFieldRole.CARD_NUMBER,
            AutofillMatcher.classifyField(listOf("cc-number"), "", "", "", "", false, false, true),
        )
        assertEquals(
            AutofillFieldRole.CARD_CVV,
            AutofillMatcher.classifyField(emptyList(), "et_cvv_input", "", "", "CVV", true, false, true, maxLength = 3),
        )
        assertEquals(
            AutofillFieldRole.CARD_EXP_DATE,
            AutofillMatcher.classifyField(emptyList(), "expiry", "", "", "MM/YY", false, false, false),
        )
        assertEquals(
            AutofillFieldRole.PASSWORD,
            AutofillMatcher.classifyField(listOf("current-password"), "", "", "", "", true, false, false),
        )
        // Numeric OTP field must NOT be mistaken for a login password
        assertNull(
            AutofillMatcher.classifyField(emptyList(), "otp_code", "", "", "Enter OTP", true, false, true, maxLength = 6),
        )

        val roles = setOf(AutofillFieldRole.CARD_NUMBER, AutofillFieldRole.CARD_EXP_DATE, AutofillFieldRole.CARD_CVV)
        assertEquals(AutofillFormKind.CARD, AutofillMatcher.detectFormKind(roles))
        assertEquals(AutofillFormKind.MIXED, AutofillMatcher.detectFormKind(roles + AutofillFieldRole.PASSWORD))

        assertEquals("08/29", AutofillMatcher.formatCardExpiryText("08/29", AutofillFieldRole.CARD_EXP_DATE, "MM/YY", 5))
        assertEquals("08/29", AutofillMatcher.formatCardExpiryText("08/29", AutofillFieldRole.CARD_EXP_DATE, "MM/YYYY", 7))
        assertEquals("10/31", AutofillMatcher.formatCardExpiryText("10/2031", AutofillFieldRole.CARD_EXP_DATE, "MM / YY", 7))
        assertEquals("10/31", AutofillMatcher.formatCardExpiryText("10 / 2031", AutofillFieldRole.CARD_EXP_DATE, "", 0))
        assertEquals("08", AutofillMatcher.formatCardExpiryText("08/29", AutofillFieldRole.CARD_EXP_MONTH, "", 2))
        assertEquals("8", AutofillMatcher.formatCardExpiryText("08/29", AutofillFieldRole.CARD_EXP_MONTH, "", 1))
        assertEquals("29", AutofillMatcher.formatCardExpiryText("08/29", AutofillFieldRole.CARD_EXP_YEAR, "YY", 2))
        assertEquals("31", AutofillMatcher.formatCardExpiryText("10/31", AutofillFieldRole.CARD_EXP_YEAR, "Year", 0))
        assertEquals("2029", AutofillMatcher.formatCardExpiryText("08/29", AutofillFieldRole.CARD_EXP_YEAR, "YYYY", 4))

        val monthOptions = listOf("Month", "01 - Jan", "02 - Feb", "08 - Aug", "12 - Dec")
        val yearOptions = listOf("Year", "2027", "2028", "2029")
        assertEquals(3, AutofillMatcher.findExpiryListIndex("08/29", AutofillFieldRole.CARD_EXP_MONTH, monthOptions))
        assertEquals(3, AutofillMatcher.findExpiryListIndex("08/29", AutofillFieldRole.CARD_EXP_YEAR, yearOptions))
    }

    @Test
    fun saveBufferIsOneShotAndAutofillPrefsPersist() {
        var fakeNow = 1_000L
        val oldClock = AutofillSaveBuffer.clockMs
        AutofillSaveBuffer.clockMs = { fakeNow }
        try {
            val origin = AutofillOrigin(webDomain = "bank.example", webScheme = "https")
            val item = VaultItem(id = "s1", type = ItemType.LOGIN, site = "Bank", username = "u", password = "p")
            val token = AutofillSaveBuffer.put(item, origin)
            assertNotNull(AutofillSaveBuffer.peek(token))
            val consumed = AutofillSaveBuffer.consume(token)
            assertNotNull(consumed)
            assertEquals("bank.example", consumed!!.origin.normalizedWebHost)
            assertNull(AutofillSaveBuffer.consume(token))

            // Verify 2-minute TTL expiry clears unconsumed credentials automatically
            val expToken = AutofillSaveBuffer.put(item, origin)
            fakeNow += 121_000L
            assertNull(AutofillSaveBuffer.peek(expToken))
        } finally {
            AutofillSaveBuffer.clockMs = oldClock
        }

        val storage = VaultStorage(tempDir.newFile("af_v.json"), tempDir.newFile("af_p.json"))
        val savedPrefs = storage.loadPrefs().copy(
            autofillSavePrompt = false,
            autofillRequireStepUpForCvv = true,
            autofillCopyTotp = false,
        )
        storage.savePrefs(savedPrefs)
        val reloaded = storage.loadPrefs()
        assertFalse(reloaded.autofillSavePrompt)
        assertTrue(reloaded.autofillRequireStepUpForCvv)
        assertFalse(reloaded.autofillCopyTotp)
    }

    @Test
    fun expandedCardSignalsAndNewPasswordClassificationWork() {
        assertEquals(
            AutofillFieldRole.CARD_NUMBER,
            AutofillMatcher.classifyField(emptyList(), "et_cardno", "", "", "", false, false, true),
        )
        assertEquals(
            AutofillFieldRole.CARD_NUMBER,
            AutofillMatcher.classifyField(emptyList(), "", "card_num", "", "", false, false, true),
        )
        assertEquals(
            AutofillFieldRole.CARD_NUMBER,
            AutofillMatcher.classifyField(emptyList(), "", "ccno", "", "", false, false, true),
        )
        assertEquals(
            AutofillFieldRole.CARD_NUMBER,
            AutofillMatcher.classifyField(emptyList(), "", "field1", "", "", false, false, true, extraLabel = "Credit card number"),
        )
        assertEquals(
            AutofillFieldRole.CARD_NUMBER,
            AutofillMatcher.classifyField(emptyList(), "", "field2", "", "1234 5678 9012 3456", false, false, true),
        )
        assertEquals(
            AutofillFieldRole.CARD_NUMBER,
            AutofillMatcher.classifyField(emptyList(), "", "card_number", "", "Card number (no CVV)", false, false, true),
        )
        assertEquals(
            AutofillFieldRole.CARD_CVV,
            AutofillMatcher.classifyField(emptyList(), "", "cc_cvv", "", "Credit card security code (CVV)", true, false, true, maxLength = 3),
        )
        // Compact 4-char MMYY expiry box with no slash
        assertEquals("0829", AutofillMatcher.formatCardExpiryText("08/29", AutofillFieldRole.CARD_EXP_DATE, "MMYY", 4))
        assertEquals("08/29", AutofillMatcher.formatCardExpiryText("08/29", AutofillFieldRole.CARD_EXP_DATE, "MM/YY", 4))

        // Distinguish current-password vs new-password & confirm-password
        assertEquals(
            AutofillFieldRole.PASSWORD,
            AutofillMatcher.classifyField(listOf("current-password"), "", "", "", "", true, false, false),
        )
        assertEquals(
            AutofillFieldRole.NEW_PASSWORD,
            AutofillMatcher.classifyField(listOf("new-password"), "", "", "", "", true, false, false),
        )
        assertEquals(
            AutofillFieldRole.NEW_PASSWORD,
            AutofillMatcher.classifyField(emptyList(), "pwd2", "", "", "New password", true, false, false),
        )
        assertEquals(
            AutofillFieldRole.NEW_PASSWORD,
            AutofillMatcher.classifyField(emptyList(), "pwd3", "", "", "Confirm password", true, false, false),
        )
        assertEquals(AutofillFormKind.LOGIN, AutofillMatcher.detectFormKind(setOf(AutofillFieldRole.NEW_PASSWORD)))
    }

    @Test
    fun loginUpdateMatchingAndPasswordHistoryWorkSafely() {
        val existing = listOf(
            VaultItem(
                id = "gh-1",
                type = ItemType.LOGIN,
                site = "GitHub",
                url = "https://github.com",
                username = "Alice@Example.com",
                password = "OldPassword!1",
                totpSecret = "JBSWY3DPEHPK3PXP",
                notes = "Main account",
                isFavorite = true,
                colorKey = "lagoon",
                createdAt = "2026-01-01T00:00:00Z",
                passwordHistory = listOf("Older!0", "Oldest!9", "P3", "P4", "P5"),
            ),
            VaultItem(
                id = "gh-2",
                type = ItemType.LOGIN,
                site = "GitHub Work",
                url = "https://github.com",
                username = "work@company.com",
                password = "WorkPassword!1",
            ),
            VaultItem(
                id = "no-user",
                type = ItemType.LOGIN,
                site = "Portal",
                url = "https://portal.example.in",
                username = "",
                password = "InitPass!1",
            ),
        )

        // Exact host + case-insensitive username matches only Alice
        val ghOrigin = AutofillOrigin(packageName = "com.android.chrome", webDomain = "github.com", webScheme = "https")
        val aliceCand = VaultItem(type = ItemType.LOGIN, site = "Github.com", url = "https://github.com", username = "alice@example.com", password = "NewPassword!2")
        val aliceMatches = AutofillMatcher.findMatchingLoginsForUpdate(existing, aliceCand, ghOrigin)
        assertEquals(listOf("gh-1"), aliceMatches.map { it.existing.id })
        assertTrue(aliceMatches.first().isExactUserMatch)

        // Different username on the same site must NOT offer to overwrite Alice or Work
        val brandNewCand = VaultItem(type = ItemType.LOGIN, site = "Github.com", url = "https://github.com", username = "third@example.com", password = "ThirdPass!3")
        assertTrue(AutofillMatcher.findMatchingLoginsForUpdate(existing, brandNewCand, ghOrigin).isEmpty())

        // Username-less change-password form returns domain matches so the user can choose which account to update
        val pwOnlyCand = VaultItem(type = ItemType.LOGIN, site = "Github.com", url = "https://github.com", username = "", password = "Changed!99")
        val chooserMatches = AutofillMatcher.findMatchingLoginsForUpdate(existing, pwOnlyCand, ghOrigin)
        assertEquals(listOf("gh-1", "gh-2"), chooserMatches.map { it.existing.id })
        assertFalse(chooserMatches.first().isExactUserMatch)

        // Existing login with blank username offers username enrichment
        val portalOrigin = AutofillOrigin(packageName = "com.android.chrome", webDomain = "portal.example.in", webScheme = "https")
        val portalCand = VaultItem(type = ItemType.LOGIN, site = "Portal", url = "https://portal.example.in", username = "me@portal.in", password = "NewPortal!2")
        val portalMatches = AutofillMatcher.findMatchingLoginsForUpdate(existing, portalCand, portalOrigin)
        assertEquals(listOf("no-user"), portalMatches.map { it.existing.id })

        // Unverified webDomain claim from arbitrary non-browser app must NEVER match saved HTTPS login for overwrite
        val spoofOrigin = AutofillOrigin(packageName = "com.evil.spoof", webDomain = "github.com", webScheme = "https", unverifiedWebClaim = true)
        assertTrue(AutofillMatcher.findMatchingLoginsForUpdate(existing, aliceCand, spoofOrigin).isEmpty())

        // Shared hosting suffix tenant isolation
        val tenantOrigin = AutofillOrigin(packageName = "com.android.chrome", webDomain = "evil.github.io", webScheme = "https")
        val tenantItems = listOf(VaultItem(id = "t1", type = ItemType.LOGIN, site = "Alice", url = "https://alice.github.io", username = "u", password = "p1"))
        val tenantCand = VaultItem(type = ItemType.LOGIN, site = "Evil", url = "https://evil.github.io", username = "u", password = "p2")
        assertTrue(AutofillMatcher.findMatchingLoginsForUpdate(tenantItems, tenantCand, tenantOrigin).isEmpty())

        // applyLoginUpdate preserves metadata, never downgrades HTTPS -> HTTP, and caps history at 5
        val httpDowngradeCand = aliceCand.copy(url = "http://github.com")
        val updated = AutofillMatcher.applyLoginUpdate(existing.first(), httpDowngradeCand, "GitHub Personal", nowIso = "2026-12-30T00:00:00Z")
        assertEquals("gh-1", updated.id)
        assertEquals("GitHub Personal", updated.site)
        assertEquals("https://github.com", updated.url)
        assertEquals("Alice@Example.com", updated.username)
        assertEquals("NewPassword!2", updated.password)
        assertEquals("JBSWY3DPEHPK3PXP", updated.totpSecret)
        assertEquals("Main account", updated.notes)
        assertTrue(updated.isFavorite)
        assertEquals("lagoon", updated.colorKey)
        assertEquals("2026-01-01T00:00:00Z", updated.createdAt)
        assertEquals(listOf("OldPassword!1", "Older!0", "Oldest!9", "P3", "P4"), updated.passwordHistory)
    }

    @Test
    fun uiOptionsAndRetroThemesPersistSafely() {
        val storage = VaultStorage(tempDir.newFile("ui_v.json"), tempDir.newFile("ui_p.json"))
        // Verify backward-compatible defaults on fresh prefs
        val defaults = storage.loadPrefs()
        assertEquals(dev.localvault.secure.model.UiStyle.EXPRESSIVE, defaults.uiStyle)
        assertEquals(dev.localvault.secure.model.UiDensity.COMFORTABLE, defaults.uiDensity)
        assertFalse(defaults.crtMode)
        assertFalse(defaults.crtBootAnim)
        assertFalse(defaults.showTelemetryStrip)

        // Verify all 9 palettes round-trip via key
        for (pal in dev.localvault.secure.model.SeedPalette.entries) {
            assertEquals(pal, dev.localvault.secure.model.SeedPalette.fromKey(pal.key))
        }
        assertEquals(9, dev.localvault.secure.model.SeedPalette.entries.size)

        // Persist Cyberpunk + CRT + HUD telemetry + Compact density
        storage.savePrefs(
            defaults.copy(
                palette = dev.localvault.secure.model.SeedPalette.CYBERPUNK,
                uiStyle = dev.localvault.secure.model.UiStyle.HUD,
                uiDensity = dev.localvault.secure.model.UiDensity.COMPACT,
                crtMode = true,
                crtBootAnim = true,
                showTelemetryStrip = true,
            )
        )
        val reloaded = storage.loadPrefs()
        assertEquals(dev.localvault.secure.model.SeedPalette.CYBERPUNK, reloaded.palette)
        assertEquals(dev.localvault.secure.model.UiStyle.HUD, reloaded.uiStyle)
        assertEquals(dev.localvault.secure.model.UiDensity.COMPACT, reloaded.uiDensity)
        assertTrue(reloaded.crtMode)
        assertTrue(reloaded.crtBootAnim)
        assertTrue(reloaded.showTelemetryStrip)
    }

    @Test
    fun themeStudioTokensAndLegacyMigrationWork() {
        val vaultFile = tempDir.newFile("ts_v.json")
        val legacyPrefsFile = tempDir.newFile("ts_legacy_p.json")
        // Simulate pre-v4.7.0 app_prefs.json lacking all 6 new theme studio fields
        legacyPrefsFile.writeText(
            """{"theme":"dark","palette":"cyberpunk","uiStyle":"cyber","uiDensity":"compact","crtMode":true,"showTelemetryStrip":true}"""
        )
        val legacyStorage = VaultStorage(vaultFile, legacyPrefsFile)
        val migrated = legacyStorage.loadPrefs()
        assertEquals(dev.localvault.secure.model.ThemeMode.DARK, migrated.theme)
        assertEquals(dev.localvault.secure.model.SeedPalette.CYBERPUNK, migrated.palette)
        assertEquals(dev.localvault.secure.model.UiStyle.CYBER, migrated.uiStyle)
        assertEquals(dev.localvault.secure.model.ShapePreset.AUTO, migrated.shapePreset)
        assertEquals(dev.localvault.secure.model.FontPreset.AUTO, migrated.fontPreset)
        assertEquals(dev.localvault.secure.model.BorderPreset.AUTO, migrated.borderPreset)
        assertEquals(dev.localvault.secure.model.BackdropPreset.AUTO, migrated.backdropPreset)
        assertEquals(dev.localvault.secure.model.CardColorMode.AUTO, migrated.cardColorMode)
        assertEquals(dev.localvault.secure.model.GlowIntensity.BALANCED, migrated.glowIntensity)

        // Verify all 6 enums round-trip cleanly via fromKey and reject unknown keys gracefully
        for (sp in dev.localvault.secure.model.ShapePreset.entries) {
            assertEquals(sp, dev.localvault.secure.model.ShapePreset.fromKey(sp.key))
        }
        for (fp in dev.localvault.secure.model.FontPreset.entries) {
            assertEquals(fp, dev.localvault.secure.model.FontPreset.fromKey(fp.key))
        }
        for (bp in dev.localvault.secure.model.BorderPreset.entries) {
            assertEquals(bp, dev.localvault.secure.model.BorderPreset.fromKey(bp.key))
        }
        for (bd in dev.localvault.secure.model.BackdropPreset.entries) {
            assertEquals(bd, dev.localvault.secure.model.BackdropPreset.fromKey(bd.key))
        }
        for (cm in dev.localvault.secure.model.CardColorMode.entries) {
            assertEquals(cm, dev.localvault.secure.model.CardColorMode.fromKey(cm.key))
        }
        for (gi in dev.localvault.secure.model.GlowIntensity.entries) {
            assertEquals(gi, dev.localvault.secure.model.GlowIntensity.fromKey(gi.key))
        }
        assertEquals(dev.localvault.secure.model.ShapePreset.AUTO, dev.localvault.secure.model.ShapePreset.fromKey("unknown"))
        assertEquals(dev.localvault.secure.model.FontPreset.AUTO, dev.localvault.secure.model.FontPreset.fromKey("unknown"))
        assertEquals(dev.localvault.secure.model.BorderPreset.AUTO, dev.localvault.secure.model.BorderPreset.fromKey("unknown"))
        assertEquals(dev.localvault.secure.model.BackdropPreset.AUTO, dev.localvault.secure.model.BackdropPreset.fromKey("unknown"))
        assertEquals(dev.localvault.secure.model.CardColorMode.AUTO, dev.localvault.secure.model.CardColorMode.fromKey("unknown"))
        assertEquals(dev.localvault.secure.model.GlowIntensity.BALANCED, dev.localvault.secure.model.GlowIntensity.fromKey("unknown"))

        // Verify resolution rules: only EXPRESSIVE/PILL produces circular shapes
        assertEquals(
            dev.localvault.secure.model.ShapePreset.PILL,
            dev.localvault.secure.ui.theme.resolveShapePreset(
                dev.localvault.secure.model.ShapePreset.AUTO,
                dev.localvault.secure.model.UiStyle.EXPRESSIVE,
            ),
        )
        assertEquals(
            dev.localvault.secure.model.ShapePreset.CHAMFER,
            dev.localvault.secure.ui.theme.resolveShapePreset(
                dev.localvault.secure.model.ShapePreset.AUTO,
                dev.localvault.secure.model.UiStyle.CYBER,
            ),
        )
        assertEquals(
            dev.localvault.secure.model.ShapePreset.TACTICAL,
            dev.localvault.secure.ui.theme.resolveShapePreset(
                dev.localvault.secure.model.ShapePreset.AUTO,
                dev.localvault.secure.model.UiStyle.HUD,
            ),
        )
        assertEquals(
            dev.localvault.secure.model.ShapePreset.SQUARE,
            dev.localvault.secure.ui.theme.resolveShapePreset(
                dev.localvault.secure.model.ShapePreset.AUTO,
                dev.localvault.secure.model.UiStyle.CONSOLE,
            ),
        )
        // Interchangeable override works on any style
        assertEquals(
            dev.localvault.secure.model.ShapePreset.SQUARE,
            dev.localvault.secure.ui.theme.resolveShapePreset(
                dev.localvault.secure.model.ShapePreset.SQUARE,
                dev.localvault.secure.model.UiStyle.EXPRESSIVE,
            ),
        )

        // Full round-trip save & reload of customized theme studio prefs
        legacyStorage.savePrefs(
            migrated.copy(
                shapePreset = dev.localvault.secure.model.ShapePreset.SQUARE,
                fontPreset = dev.localvault.secure.model.FontPreset.CONDENSED,
                borderPreset = dev.localvault.secure.model.BorderPreset.RETICLE,
                backdropPreset = dev.localvault.secure.model.BackdropPreset.DOT_MATRIX,
                cardColorMode = dev.localvault.secure.model.CardColorMode.THEME_SYNC,
                glowIntensity = dev.localvault.secure.model.GlowIntensity.BOLD,
            )
        )
        val reloaded = legacyStorage.loadPrefs()
        assertEquals(dev.localvault.secure.model.ShapePreset.SQUARE, reloaded.shapePreset)
        assertEquals(dev.localvault.secure.model.FontPreset.CONDENSED, reloaded.fontPreset)
        assertEquals(dev.localvault.secure.model.BorderPreset.RETICLE, reloaded.borderPreset)
        assertEquals(dev.localvault.secure.model.BackdropPreset.DOT_MATRIX, reloaded.backdropPreset)
        assertEquals(dev.localvault.secure.model.CardColorMode.THEME_SYNC, reloaded.cardColorMode)
        assertEquals(dev.localvault.secure.model.GlowIntensity.BOLD, reloaded.glowIntensity)
    }
}
