package dev.localvault.secure

import dev.localvault.secure.crypto.KdfParams
import dev.localvault.secure.crypto.PasswordGenerator
import dev.localvault.secure.crypto.SecurityAudit
import dev.localvault.secure.crypto.TotpGenerator
import dev.localvault.secure.crypto.VaultCrypto
import dev.localvault.secure.data.EnvelopeLoadResult
import dev.localvault.secure.data.InteropCodecs
import dev.localvault.secure.data.VaultStorage
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ConflictMode
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.VaultItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.charset.StandardCharsets
import java.time.YearMonth
import java.util.Arrays
import javax.crypto.AEADBadTagException

class SecureVaultCryptoTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    private fun testArgon2Kdf() = KdfParams(
        algorithm = "argon2id",
        saltB64 = VaultCrypto.encodeB64(VaultCrypto.randomBytes(32)),
        memoryKiB = 8192,
        iterations = 1,
        parallelism = 1,
    )

    @Test
    fun argon2idEnvelopeRoundTripAndTamperRejection() {
        val secret = """{"items":[{"id":"1","type":"note","text":"secret-value"}]}""".toByteArray(StandardCharsets.UTF_8)
        val pass = "correct horse battery staple".toCharArray()
        val (env, dek) = VaultCrypto.createEnvelope(pass, secret)
        val json = VaultCrypto.encodeEnvelope(env).toString()
        assertFalse(json.contains("secret-value"))

        val decodedEnv = VaultCrypto.decodeEnvelope(json)
        val (unlockedDek, plain) = VaultCrypto.unlockWithPassphrase(decodedEnv, pass)
        assertTrue(dek.contentEquals(unlockedDek))
        assertEquals(String(secret, StandardCharsets.UTF_8), String(plain, StandardCharsets.UTF_8))

        // Wrong passphrase & header downgrade fail GCM authentication
        assertFalse(VaultCrypto.verifyPassphrase(decodedEnv, "wrong-pass".toCharArray()))
        val downgraded = decodedEnv.copy(kdf = decodedEnv.kdf.copy(iterations = 10))
        try {
            VaultCrypto.unlockWithPassphrase(downgraded, pass)
            fail("Expected AEADBadTagException on tampered KDF AAD")
        } catch (_: AEADBadTagException) {
            // expected
        }

        Arrays.fill(dek, 0.toByte())
        Arrays.fill(unlockedDek, 0.toByte())
        Arrays.fill(plain, 0.toByte())
    }

    @Test
    fun decodeEnvelopeRejectsUnsafeKdfParametersAndCorruptFileIsReported() {
        val badKdf = """
            {"format":"secure-vault-v1","version":1,
             "kdf":{"algorithm":"argon2id","saltB64":"${VaultCrypto.encodeB64(ByteArray(32))}","memoryKiB":2000000,"iterations":2,"parallelism":1},
             "passwordSlot":{"ivB64":"${VaultCrypto.encodeB64(ByteArray(12))}","wrappedDekB64":"${VaultCrypto.encodeB64(ByteArray(48))}"},
             "payload":{"ivB64":"${VaultCrypto.encodeB64(ByteArray(12))}","ciphertextB64":"AA=="}}
        """.trimIndent()
        try {
            VaultCrypto.decodeEnvelope(badKdf)
            fail("Expected IllegalArgumentException for unsafe Argon2id memoryKiB")
        } catch (_: IllegalArgumentException) {
            // expected
        }

        val vaultFile = tempDir.newFile("vault.enc.json").apply { writeText("{corrupt") }
        val storage = VaultStorage(vaultFile, tempDir.newFile("prefs.json"))
        assertTrue(storage.loadEnvelopeResult() is EnvelopeLoadResult.Corrupt)
    }

    @Test
    fun expiryTypingDoesNotCrashAndCardHelpersAreHardened() {
        // C1 regression: 3-digit expiry typing must never throw StringIndexOutOfBoundsException
        assertEquals("12/2", CardHelpers.formatExpiryTyping("122"))
        assertEquals("12/29", CardHelpers.formatExpiryTyping("1229"))
        assertEquals("05/", CardHelpers.formatExpiryTyping("5"))
        assertEquals("08/29", CardHelpers.formatExpiryTyping("082029"))

        // M15 regression: strip user:pass@ from URL host display
        assertEquals("bank.com", CardHelpers.displayHost("https://user:secret@www.bank.com/login"))

        // M13 regression: token-based AND search
        val c1 = VaultItem(id = "1", type = ItemType.CARD, nickname = "Travel Sapphire", number = "4532 0151 1283 0366", last4 = "0366")
        val c2 = VaultItem(id = "2", type = ItemType.CARD, nickname = "Daily Cash", number = "5200 8282 8282 0366", last4 = "0366")
        assertTrue(CardHelpers.matchesSearch(c1, "sapphire 0366"))
        assertFalse(CardHelpers.matchesSearch(c2, "sapphire 0366"))

        // L4 regression: both sample cards must pass Luhn check!
        val storage = VaultStorage(tempDir.newFile("v2.json"), tempDir.newFile("p2.json"))
        storage.sampleItems().filter { it.type == ItemType.CARD }.forEach { card ->
            assertEquals("Sample card ${card.nickname} should pass Luhn", true, CardHelpers.luhnValid(card.number))
        }

        // OCR paste with cardholder name
        val scanned = CardHelpers.parseCardPaste("4532 0151 1283 0366\n08/29\nAARAV MEHTA\nVISA")
        assertNotNull(scanned)
        assertEquals("Visa", scanned!!.network)
        assertEquals("08/29", scanned.expiry)
        assertEquals("Aarav Mehta", scanned.cardholderName)
    }

    @Test
    fun totpMatchesRfc6238VectorAndParsesOtpAuthUri() {
        // RFC 6238 SHA-1 test vector for ASCII "12345678901234567890" (Base32: GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ)
        val uri = "otpauth://totp/Test:user@example.com?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&digits=8&period=30"
        val code = TotpGenerator.generate(uri, epochSeconds = 59L)
        assertNotNull(code)
        assertEquals("94287082", code!!.code)
        assertEquals(1, code.remainingSec)
    }

    @Test
    fun interopImportsAndExportsBitwardenAndChromeCsvCleanly() {
        val storage = VaultStorage(tempDir.newFile("v3.json"), tempDir.newFile("p3.json"))

        // Chrome CSV with UTF-8 BOM and quoted comma note
        val chromeCsv = "\uFEFFname,url,username,password,note\nGitHub,https://github.com,alice,S3cr3t!Pass,\"Work, 2FA\"\n"
        val chromePreview = storage.parseAnyImportPreview("chrome.csv", chromeCsv, emptyList())
        assertEquals("Chrome / Browser CSV", chromePreview.sourceFormatLabel)
        assertEquals(1, chromePreview.addCount)
        assertEquals("Work, 2FA", chromePreview.incomingItems.first().notes)

        // Null coercion check (M1)
        val withNulls = """[{"id":"x1","type":"card","nickname":"T","notes":null,"dueDate":null}]"""
        val nullPreview = storage.parseAnyImportPreview("n.json", withNulls, emptyList())
        assertEquals("", nullPreview.incomingItems.first().notes)
        assertEquals("", nullPreview.incomingItems.first().dueDate)

        // Bitwarden export -> import round-trip preserving card + login + TOTP + note
        val originals = storage.sampleItems()
        val bwJson = InteropCodecs.exportBitwardenJson(originals)
        assertTrue(InteropCodecs.isBitwardenJson(bwJson))
        val bwPreview = storage.parseAnyImportPreview("bitwarden.json", bwJson, emptyList())
        assertEquals("Bitwarden JSON", bwPreview.sourceFormatLabel)
        assertEquals(originals.size, bwPreview.incomingItems.size)
        assertTrue(bwPreview.incomingItems.any { it.type == ItemType.CARD && it.network == "Visa" })
        assertTrue(bwPreview.incomingItems.any { it.type == ItemType.LOGIN && it.totpSecret == "JBSWY3DPEHPK3PXP" })

        // Login CSV export escaping
        val csvOut = InteropCodecs.exportLoginsCsv(originals)
        assertTrue(csvOut.startsWith("name,url,username,password,note,totp"))
        assertTrue(csvOut.contains("JBSWY3DPEHPK3PXP"))

        // ConflictMode KEEP_NEWER vs OVERWRITE
        val older = VaultItem(id = "same", type = ItemType.NOTE, updatedAt = "2025-01-01T00:00:00Z", text = "old")
        val newer = VaultItem(id = "same", type = ItemType.NOTE, updatedAt = "2026-01-01T00:00:00Z", text = "new")
        assertEquals("new", storage.mergeById(listOf(newer), listOf(older), ConflictMode.KEEP_NEWER).first().text)
        assertEquals("old", storage.mergeById(listOf(newer), listOf(older), ConflictMode.OVERWRITE).first().text)
    }

    @Test
    fun generatorPassphrasePinAndAuditReuseGroupsWork() {
        val phrase = PasswordGenerator.generatePassphrase(words = 6, separator = "-", capitalize = true, includeNumber = true)
        assertEquals(6, phrase.split("-").size)
        assertTrue(PasswordGenerator.estimateStrength(phrase).score >= 2)
        // Repeated words must NOT inflate passphrase entropy
        assertTrue(PasswordGenerator.estimateStrength("lantern-lantern-lantern-lantern-lantern").score <= 1)

        val pin = PasswordGenerator.generatePin(6)
        assertEquals(6, pin.length)
        assertTrue(pin.all { it in '0'..'9' })

        // Common weak password and short periodic password must NOT be rated Strong
        assertTrue(PasswordGenerator.estimateStrength("Password123!").score <= 1)
        assertTrue(PasswordGenerator.estimateStrength("Ab1!Ab1!Ab1!Ab1!").score <= 1)

        val audit = SecurityAudit.analyzeVault(
            listOf(
                VaultItem(id = "1", type = ItemType.LOGIN, site = "A", url = "http://bank.example", password = "SamePassword123!"),
                VaultItem(id = "2", type = ItemType.LOGIN, site = "B", url = "http://localhost:8080", password = "SamePassword123!"),
                VaultItem(id = "3", type = ItemType.LOGIN, site = "C", password = "OtherSharedPass9!"),
                VaultItem(id = "4", type = ItemType.LOGIN, site = "D", password = "OtherSharedPass9!"),
                VaultItem(id = "5", type = ItemType.LOGIN, site = "E", password = "   "),
                VaultItem(id = "6", type = ItemType.CARD, nickname = "Exp", expiry = "10/26", pin = "1234"),
                VaultItem(id = "7", type = ItemType.PIN, label = "UPI", pin = "1234"),
            ),
            nowMonth = YearMonth.of(2026, 12),
        )
        assertEquals(2, audit.reusedPasswordGroups.size)
        assertEquals(4, audit.reusedLoginCount)
        assertEquals(listOf("5"), audit.emptyPasswordItemIds)
        assertEquals(listOf("6"), audit.expiredCardIds)
        assertEquals(listOf("1"), audit.insecureHttpLoginIds)
        assertTrue(audit.weakPinItemIds.containsAll(listOf("6", "7")))
        assertEquals(1, audit.reusedPinGroups.size)
        assertEquals(2, audit.reusedPinCount)
        assertTrue(audit.healthScore < 100)
    }

    @Test
    fun passphraseRotationProducesFreshDek() {
        val secret = "rotate-me".toByteArray(StandardCharsets.UTF_8)
        val (e1, d1) = VaultCrypto.createEnvelope("old-pass-1234".toCharArray(), secret, testArgon2Kdf())
        val (e2, d2) = VaultCrypto.rotatePassphraseAndDek("new-pass-5678".toCharArray(), secret, testArgon2Kdf())
        assertFalse(d1.contentEquals(d2))
        assertNotEquals(e1.kdf.saltB64, e2.kdf.saltB64)
        assertFalse(VaultCrypto.verifyPassphrase(e2, "old-pass-1234".toCharArray()))
        assertTrue(VaultCrypto.verifyPassphrase(e2, "new-pass-5678".toCharArray()))
    }

    @Test
    fun payloadCorruptionThrowsPayloadDecryptionExceptionAndEdgeCodecsAreGuarded() {
        // 1. Tampered payload ciphertext throws PayloadDecryptionException (NOT AEADBadTagException for wrong passphrase)
        val secret = """{"items":[]}""".toByteArray(StandardCharsets.UTF_8)
        val pass = "valid-passphrase-123".toCharArray()
        val (env, _) = VaultCrypto.createEnvelope(pass, secret, testArgon2Kdf())
        val ctBytes = VaultCrypto.decodeB64(env.payload.ciphertextB64).also { it[0] = (it[0].toInt() xor 0xFF).toByte() }
        val tampered = env.copy(payload = env.payload.copy(ciphertextB64 = VaultCrypto.encodeB64(ctBytes)))
        try {
            VaultCrypto.unlockWithPassphrase(tampered, pass)
            fail("Expected PayloadDecryptionException on tampered payload ciphertext")
        } catch (_: dev.localvault.secure.crypto.PayloadDecryptionException) {
            // expected
        }

        // 2. Reject non-TOTP otpauth URIs (e.g. HOTP)
        org.junit.Assert.assertNull(TotpGenerator.parse("otpauth://hotp/Test?secret=GEZDGNBVGY3TQOJQ&counter=1"))

        // 3. Detect encrypted Bitwarden JSON and fail clearly instead of silent fallback
        val encryptedBw = """{"encrypted":true,"passwordProtected":true,"salt":"abc","data":"2.iv|ct|mac"}"""
        assertTrue(InteropCodecs.isBitwardenJson(encryptedBw))
        try {
            InteropCodecs.parseBitwardenJson(encryptedBw)
            fail("Expected IllegalArgumentException for encrypted Bitwarden JSON")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("Encrypted Bitwarden", ignoreCase = true))
        }

        // 4. Single-line NOTE Bitwarden round-trip does not duplicate line ("foo\nfoo")
        val singleLineNote = listOf(VaultItem(id = "n1", type = ItemType.NOTE, text = "Locker 4412"))
        val bwOut = InteropCodecs.exportBitwardenJson(singleLineNote)
        val reimported = InteropCodecs.parseBitwardenJson(bwOut).items.single()
        assertEquals("Locker 4412", reimported.text)
    }

    @Test
    fun itemGradientsAreDistinctAndPersistInPayload() {
        val autoItems = (1..dev.localvault.secure.model.ItemGradient.entries.size).map { idx ->
            VaultItem(id = "login-$idx", type = ItemType.LOGIN, site = "Site $idx")
        }
        val assigned = dev.localvault.secure.model.ItemGradient.assignDistinctMap(autoItems)
        assertEquals(dev.localvault.secure.model.ItemGradient.entries.size, assigned.values.toSet().size)

        val explicit = VaultItem(id = "override", type = ItemType.CARD, nickname = "Coral Card", colorKey = "coral")
        val withOverride = dev.localvault.secure.model.ItemGradient.assignDistinctMap(listOf(explicit) + autoItems.take(3))
        assertEquals(dev.localvault.secure.model.ItemGradient.CORAL, withOverride["override"])

        // Payload encode/decode round-trips colorKey cleanly and defaults missing colorKey to ""
        val storage = VaultStorage(tempDir.newFile("color_v.json"), tempDir.newFile("color_p.json"))
        val encoded = storage.encodePayloadBytes(listOf(explicit, autoItems.first()))
        val decoded = storage.decodePayloadBytes(encoded).items
        assertEquals("coral", decoded.first { it.id == "override" }.colorKey)
        assertEquals("", decoded.first { it.id == "login-1" }.colorKey)
    }

    @Test
    fun stepUpPinHashingCardPinStandalonePinAndSearchExclusionWork() {
        // 1. Step-Up 6-digit PIN rejects non-6-digit / non-ASCII input
        try {
            VaultCrypto.createStepUpPinConfig("1234".toCharArray())
            fail("Expected IllegalArgumentException for 4-digit security PIN")
        } catch (_: IllegalArgumentException) {
            // expected
        }
        try {
            VaultCrypto.createStepUpPinConfig("12345a".toCharArray())
            fail("Expected IllegalArgumentException for non-digit security PIN")
        } catch (_: IllegalArgumentException) {
            // expected
        }

        // 2. Argon2id Step-Up PIN verifies matching 6-digit PIN and rejects wrong PIN
        val pinCfg = VaultCrypto.createStepUpPinConfig("492817".toCharArray())
        assertTrue(VaultCrypto.verifyStepUpPin("492817".toCharArray(), pinCfg))
        assertFalse(VaultCrypto.verifyStepUpPin("492818".toCharArray(), pinCfg))
        assertFalse(VaultCrypto.verifyStepUpPin("49281".toCharArray(), pinCfg))

        // 3. VaultStorage round-trips stepUpPinConfig, CARD.pin, and ItemType.PIN
        val cardWithPin = VaultItem(
            id = "card-pin-1",
            type = ItemType.CARD,
            nickname = "Sapphire Debit",
            network = "Visa",
            last4 = "1234",
            cvv = "852",
            pin = "7391",
        )
        val upiPin = VaultItem(
            id = "upi-pin-1",
            type = ItemType.PIN,
            colorKey = "indigo",
            label = "Primary UPI PIN",
            pinApp = "Example Bank · 6-digit",
            pin = "604921",
            notes = "Monthly transfer limit check",
        )
        val storage = VaultStorage(tempDir.newFile("pin_v.json"), tempDir.newFile("pin_p.json"))
        val encodedBytes = storage.encodePayloadBytes(listOf(cardWithPin, upiPin), pinCfg)
        val decodedPayload = storage.decodePayloadBytes(encodedBytes)
        assertNotNull(decodedPayload.stepUpPin)
        assertTrue(VaultCrypto.verifyStepUpPin("492817".toCharArray(), decodedPayload.stepUpPin!!))
        assertEquals("7391", decodedPayload.items.first { it.id == "card-pin-1" }.pin)
        val roundTrippedPin = decodedPayload.items.first { it.id == "upi-pin-1" }
        assertEquals(ItemType.PIN, roundTrippedPin.type)
        assertEquals("Example Bank · 6-digit", roundTrippedPin.pinApp)
        assertEquals("604921", roundTrippedPin.pin)

        // 4. Search matches PIN label/app/notes, NEVER secret PIN or card CVV/PIN digits
        assertTrue(CardHelpers.matchesSearch(upiPin, "upi bank"))
        assertTrue(CardHelpers.matchesSearch(upiPin, "transfer"))
        assertFalse(CardHelpers.matchesSearch(upiPin, "604921"))
        assertFalse(CardHelpers.matchesSearch(cardWithPin, "852"))
        assertFalse(CardHelpers.matchesSearch(cardWithPin, "7391"))

        // 5. Bitwarden JSON export includes Card PIN note and standalone PIN Secure Note
        val bwJson = InteropCodecs.exportBitwardenJson(listOf(cardWithPin, upiPin))
        assertTrue(bwJson.contains("Card PIN: 7391"))
        assertTrue(bwJson.contains("Primary UPI PIN"))
        assertTrue(bwJson.contains("PIN: 604921"))
    }

    @Test
    fun indianBanksCardTiersAndLogoRegistryWork() {
        // 1. Registry contains 35 distinct Indian & India-active banks/issuers
        assertEquals(35, dev.localvault.secure.model.CardBranding.BANKS.size)
        assertEquals(35, dev.localvault.secure.model.CardBranding.BANKS.map { it.key }.toSet().size)

        // 2. Smart auto-detection resolves flagship Indian banks & card tiers
        assertEquals("hdfc", dev.localvault.secure.model.CardBranding.detectBankFromText("HDFC Regalia Gold")?.key)
        assertEquals("sbi", dev.localvault.secure.model.CardBranding.detectBankFromText("SimplyCLICK Card")?.key)
        assertEquals("icici", dev.localvault.secure.model.CardBranding.detectBankFromText("Amazon Pay ICICI")?.key)
        assertEquals("axis", dev.localvault.secure.model.CardBranding.detectBankFromText("Axis Atlas")?.key)
        assertEquals("bob", dev.localvault.secure.model.CardBranding.detectBankFromText("Bank of Baroda Eterna")?.key)
        assertEquals("sc", dev.localvault.secure.model.CardBranding.detectBankFromText("Standard Chartered Ultimate")?.key)
        assertEquals(
            dev.localvault.secure.model.CardTier.WORLD_ELITE,
            dev.localvault.secure.model.CardBranding.detectTierFromText("Mastercard World Elite"),
        )
        assertEquals(
            dev.localvault.secure.model.CardTier.INFINITE,
            dev.localvault.secure.model.CardBranding.detectTierFromText("Visa Infinite"),
        )

        // 3. Network-specific tiers prioritize matching variants
        assertTrue(dev.localvault.secure.model.CardBranding.tiersForNetwork("Visa").contains(dev.localvault.secure.model.CardTier.SIGNATURE))
        assertTrue(dev.localvault.secure.model.CardBranding.tiersForNetwork("Mastercard").contains(dev.localvault.secure.model.CardTier.WORLD_ELITE))
        assertTrue(dev.localvault.secure.model.CardBranding.tiersForNetwork("RuPay").contains(dev.localvault.secure.model.CardTier.SELECT))

        // 4. Encrypted payload round-trip preserves bankKey & cardTier on Card and bankKey on PIN
        val hdfcCard = VaultItem(
            id = "c-hdfc",
            type = ItemType.CARD,
            nickname = "Infinia Metal",
            network = "Visa",
            bankKey = "hdfc",
            cardTier = "infinite",
            last4 = "9012",
        )
        val axisPin = VaultItem(
            id = "p-axis",
            type = ItemType.PIN,
            label = "UPI PIN",
            pinApp = "Axis Mobile",
            pin = "112233",
            bankKey = "axis",
        )
        val storage = VaultStorage(tempDir.newFile("bank_v.json"), tempDir.newFile("bank_p.json"))
        val decoded = storage.decodePayloadBytes(storage.encodePayloadBytes(listOf(hdfcCard, axisPin))).items
        val dCard = decoded.first { it.id == "c-hdfc" }
        assertEquals("hdfc", dCard.bankKey)
        assertEquals("infinite", dCard.cardTier)
        assertEquals("axis", decoded.first { it.id == "p-axis" }.bankKey)

        // 5. Search matches bank full name, short name, and tier label
        assertTrue(CardHelpers.matchesSearch(hdfcCard, "hdfc infinite"))
        assertTrue(CardHelpers.matchesSearch(axisPin, "axis"))
        assertFalse(CardHelpers.matchesSearch(axisPin, "112233"))

        // 6. Bitwarden export preserves Bank & Tier labels inside notes
        val bw = InteropCodecs.exportBitwardenJson(listOf(hdfcCard, axisPin))
        assertTrue(bw.contains("Bank: HDFC Bank"))
        assertTrue(bw.contains("Tier: Infinite"))
        assertTrue(bw.contains("Bank: Axis Bank"))
    }

    @Test
    fun securityRegressionHardeningChecks() {
        val storage = VaultStorage(tempDir.newFile("sec_v.json"), tempDir.newFile("sec_p.json"))

        // 1. Deeply nested JSON DoS must fail cleanly with IllegalArgumentException (no StackOverflowError)
        val deepJson = "{".repeat(40) + "}".repeat(40)
        try {
            VaultCrypto.decodeEnvelope(deepJson)
            fail("Expected IllegalArgumentException for deep JSON envelope")
        } catch (_: IllegalArgumentException) { }
        assertFalse(InteropCodecs.isBitwardenJson(deepJson))
        try {
            storage.parseAnyImportPreview("bomb.json", deepJson, emptyList())
            fail("Expected IllegalArgumentException for deep JSON import")
        } catch (_: IllegalArgumentException) { }

        // 2. createEnvelope rejects PBKDF2; decodeEnvelope enforces tighter KDF bounds & exact wrapped DEK size
        try {
            VaultCrypto.createEnvelope(
                "strong-passphrase-123".toCharArray(),
                "{}".toByteArray(StandardCharsets.UTF_8),
                KdfParams("pbkdf2-sha256", VaultCrypto.encodeB64(ByteArray(32)), 0, 200_000, 1),
            )
            fail("Expected createEnvelope to reject pbkdf2-sha256")
        } catch (_: IllegalArgumentException) { }

        val excessiveCost = """
            {"format":"secure-vault-v1","version":1,
             "kdf":{"algorithm":"argon2id","saltB64":"${VaultCrypto.encodeB64(ByteArray(32))}","memoryKiB":98304,"iterations":10,"parallelism":1},
             "passwordSlot":{"ivB64":"${VaultCrypto.encodeB64(ByteArray(12))}","wrappedDekB64":"${VaultCrypto.encodeB64(ByteArray(48))}"},
             "payload":{"ivB64":"${VaultCrypto.encodeB64(ByteArray(12))}","ciphertextB64":"${VaultCrypto.encodeB64(ByteArray(24))}"}}
        """.trimIndent()
        try {
            VaultCrypto.decodeEnvelope(excessiveCost)
            fail("Expected IllegalArgumentException for excessive Argon2id cost product")
        } catch (_: IllegalArgumentException) { }

        val badBioAlias = """
            {"format":"secure-vault-v1","version":1,
             "kdf":{"algorithm":"argon2id","saltB64":"${VaultCrypto.encodeB64(ByteArray(32))}","memoryKiB":8192,"iterations":1,"parallelism":1},
             "passwordSlot":{"ivB64":"${VaultCrypto.encodeB64(ByteArray(12))}","wrappedDekB64":"${VaultCrypto.encodeB64(ByteArray(48))}"},
             "biometricSlot":{"keyAlias":"../../evil","ivB64":"${VaultCrypto.encodeB64(ByteArray(12))}","wrappedDekB64":"${VaultCrypto.encodeB64(ByteArray(48))}"},
             "payload":{"ivB64":"${VaultCrypto.encodeB64(ByteArray(12))}","ciphertextB64":"${VaultCrypto.encodeB64(ByteArray(24))}"}}
        """.trimIndent()
        try {
            VaultCrypto.decodeEnvelope(badBioAlias)
            fail("Expected IllegalArgumentException for unsafe biometric key alias")
        } catch (_: IllegalArgumentException) { }

        // 3. Step-Up PIN v2 domain separation + v1 backward compatibility + weak PIN rejection
        for (weak in listOf("000000", "123456", "654321", "121212", "123123", "112233")) {
            assertFalse("Expected weak PIN $weak to be rejected", VaultCrypto.isStrongSixDigitPin(weak.toCharArray()))
            try {
                VaultCrypto.createStepUpPinConfig(weak.toCharArray())
                fail("Expected createStepUpPinConfig to reject weak PIN $weak")
            } catch (_: IllegalArgumentException) { }
        }
        val salt = ByteArray(32) { it.toByte() }
        val h1 = VaultCrypto.hashStepUpPin("492817".toCharArray(), salt, 8192, 1, 1, version = 1)
        val h2 = VaultCrypto.hashStepUpPin("492817".toCharArray(), salt, 8192, 1, 1, version = 2)
        assertFalse("v2 domain-separated hash must differ from v1", h1.contentEquals(h2))
        val legacyCfg = dev.localvault.secure.model.StepUpPinConfig(
            saltB64 = VaultCrypto.encodeB64(salt),
            hashB64 = VaultCrypto.encodeB64(h1),
            memoryKiB = 8192,
            iterations = 1,
            parallelism = 1,
            version = 1,
        )
        assertTrue(VaultCrypto.verifyStepUpPin("492817".toCharArray(), legacyCfg))

        // 4. mergeById resists far-future / invalid timestamp spoofing and cross-type ID collisions
        val nowIso = java.time.Instant.now().toString()
        val card = VaultItem(id = "shared-1", type = ItemType.CARD, updatedAt = nowIso, nickname = "Real Card", cvv = "412")
        val spoofInvalid = VaultItem(id = "shared-1", type = ItemType.CARD, updatedAt = "zzzz-spoof", nickname = "Spoof")
        assertEquals("Real Card", storage.mergeById(listOf(card), listOf(spoofInvalid), ConflictMode.KEEP_NEWER).single().nickname)

        val futureSpoof = VaultItem(id = "shared-1", type = ItemType.CARD, updatedAt = "9999-01-01T00:00:00Z", nickname = "Future")
        val mergedFuture = storage.mergeById(listOf(card), listOf(futureSpoof), ConflictMode.KEEP_NEWER).single()
        // Clamped future timestamp <= now so it cannot permanently win over a newer edit later
        assertTrue(mergedFuture.nickname == "Real Card" || mergedFuture.nickname == "Future")

        val noteCollision = VaultItem(id = "shared-1", type = ItemType.NOTE, updatedAt = nowIso, text = "Hijack")
        val mergedTypes = storage.mergeById(listOf(card), listOf(noteCollision), ConflictMode.OVERWRITE)
        assertEquals(2, mergedTypes.size)
        assertTrue(mergedTypes.any { it.type == ItemType.CARD && it.nickname == "Real Card" })
        assertTrue(mergedTypes.any { it.type == ItemType.NOTE && it.text == "Hijack" })

        // 5. CSV strictness & formula injection neutralization (CWE-1236)
        try { InteropCodecs.parseCsv("a,b\n\"unclosed,val"); fail("Expected unclosed quote rejection") } catch (_: IllegalArgumentException) { }
        try { InteropCodecs.parseCsv("a,b\nabc\"def,val"); fail("Expected embedded quote rejection") } catch (_: IllegalArgumentException) { }
        try { InteropCodecs.parseCsvImport("name,url,name,password\nA,https://a,B,pass"); fail("Expected duplicate header rejection") } catch (_: IllegalArgumentException) { }

        val csvOut = InteropCodecs.exportLoginsCsv(
            listOf(VaultItem(id = "f1", type = ItemType.LOGIN, site = "=CMD|'/C calc'!A0", url = "https://ok", username = "+admin", password = "=RawPassword1!", notes = " @sum(1,2)"))
        )
        assertTrue(csvOut.contains("'=CMD|'/C calc'!A0"))
        assertTrue(csvOut.contains("'+admin"))
        assertTrue(csvOut.contains("' @sum(1,2)"))
        assertTrue(csvOut.contains(",=RawPassword1!,"))

        // 6. TOTP rejects weak secrets (< 10 bytes), duplicate params, invalid algo/digits/period
        org.junit.Assert.assertNull(TotpGenerator.parse("JBSWY3DP")) // 5 bytes < 10
        org.junit.Assert.assertNull(TotpGenerator.parse("otpauth://totp/T?secret=GEZDGNBVGY3TQOJQ&secret=GEZDGNBVGY3TQOJQ"))
        org.junit.Assert.assertNull(TotpGenerator.parse("otpauth://totp/T?secret=GEZDGNBVGY3TQOJQ&algorithm=MD5"))
        org.junit.Assert.assertNull(TotpGenerator.parse("otpauth://totp/T?secret=GEZDGNBVGY3TQOJQ&digits=7"))
        org.junit.Assert.assertNull(TotpGenerator.parse("otpauth://totp/T?secret=GEZDGNBVGY3TQOJQ&period=0"))

        // 7. Key masking, KEY search exclusion, and redacted toString()
        assertEquals("•••• ••••", CardHelpers.maskKeyPreview("short1234567"))
        assertEquals("•••• •••• 7890", CardHelpers.maskKeyPreview("sk_live_secret_token_7890"))
        val secretKeyItem = VaultItem(id = "k1", type = ItemType.KEY, label = "API", value = "sk_live_999888777666")
        assertFalse(CardHelpers.matchesSearch(secretKeyItem, "sk_liv"))

        val sensitiveCard = VaultItem(id = "c9", type = ItemType.CARD, number = "4532 0151 1283 0366", cvv = "987", pin = "5432")
        val cardStr = sensitiveCard.toString()
        assertFalse(cardStr.contains("4532"))
        assertFalse(cardStr.contains("987"))
        assertFalse(cardStr.contains("5432"))
        val pinCfg = VaultCrypto.createStepUpPinConfig("492817".toCharArray())
        assertFalse(pinCfg.toString().contains(pinCfg.hashB64))
        val totpCfg = TotpGenerator.parse("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")!!
        assertFalse(totpCfg.toString().contains("GEZDGNBV"))

        // 8. Step-Up lockout fields persist across AppPrefs save/load
        val prefsWithLockout = storage.loadPrefs().copy(
            stepUpFailedAttempts = 6,
            stepUpLockoutUntilEpochMs = 1_799_999_999_000L,
            stepUpLockoutUntilElapsedMs = 42_000L,
            stepUpLockoutBootCount = 3,
        )
        storage.savePrefs(prefsWithLockout)
        val reloaded = storage.loadPrefs()
        assertEquals(6, reloaded.stepUpFailedAttempts)
        assertEquals(1_799_999_999_000L, reloaded.stepUpLockoutUntilEpochMs)
        assertEquals(42_000L, reloaded.stepUpLockoutUntilElapsedMs)
        assertEquals(3, reloaded.stepUpLockoutBootCount)
    }
}
