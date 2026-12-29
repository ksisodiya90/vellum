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
        assertEquals("08/2029", AutofillMatcher.formatCardExpiryText("08/29", AutofillFieldRole.CARD_EXP_DATE, "MM/YYYY", 7))
        assertEquals("08", AutofillMatcher.formatCardExpiryText("08/29", AutofillFieldRole.CARD_EXP_MONTH, "", 2))
        assertEquals("8", AutofillMatcher.formatCardExpiryText("08/29", AutofillFieldRole.CARD_EXP_MONTH, "", 1))
        assertEquals("29", AutofillMatcher.formatCardExpiryText("08/29", AutofillFieldRole.CARD_EXP_YEAR, "YY", 2))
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
}
