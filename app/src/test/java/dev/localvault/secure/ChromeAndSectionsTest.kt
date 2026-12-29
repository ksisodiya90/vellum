package dev.localvault.secure

import dev.localvault.secure.data.VaultStorage
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.VaultItem
import dev.localvault.secure.model.VaultSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ChromeAndSectionsTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    @Test
    fun chromeAndroidCsvReimportMatchesExistingLoginsWithoutDuplicating() {
        val storage = VaultStorage(tempDir.newFile("vault.json"), tempDir.newFile("prefs.json"))

        // Initial Chrome Android CSV export (includes android:// app URI and web URLs)
        val firstCsv = buildString {
            append("\uFEFFname,url,username,password,note\n")
            append("GitHub,https://github.com/login,alice@example.com,OldPass!1234,\"Work, primary\"\n")
            append(",android://abcDEF123==@com.instagram.android/,alice_ig,IgPass!5678,\n")
        }
        val firstPreview = storage.parseAnyImportPreview("Chrome Passwords.csv", firstCsv, emptyList())
        assertEquals("Chrome / Browser CSV", firstPreview.sourceFormatLabel)
        assertEquals(2, firstPreview.addCount)
        assertEquals(0, firstPreview.updateCount)

        val igFirst = firstPreview.incomingItems.first { it.url.startsWith("android://") }
        assertEquals("com.instagram.android", igFirst.site)
        assertEquals("com.instagram.android", CardHelpers.displayHost(igFirst.url))

        // Simulate existing vault containing those 2 imported logins + another distinct account on github.com
        val existing = firstPreview.incomingItems + VaultItem(
            id = "gh-bob",
            type = ItemType.LOGIN,
            site = "GitHub (Bob)",
            url = "https://github.com",
            username = "bob@example.com",
            password = "BobPass!9999",
        )

        // Second Chrome export updates GitHub (alice), keeps Instagram (alice_ig), adds Reddit (alice)
        val secondCsv = buildString {
            append("name,url,username,password,note\n")
            append("GitHub,https://www.github.com/session,ALICE@example.com,NewPass!9999,Updated\n")
            append("Instagram,android://differentHash==@com.instagram.android/,alice_ig,IgPass!5678,\n")
            append("Reddit,https://reddit.com,alice,Reddit!4321,\n")
        }
        val secondPreview = storage.parseAnyImportPreview("Chrome Passwords.csv", secondCsv, existing)
        assertEquals(1, secondPreview.addCount)
        assertEquals(2, secondPreview.updateCount)

        val matchedGh = secondPreview.incomingItems.first { it.username.equals("alice@example.com", ignoreCase = true) }
        assertEquals(firstPreview.incomingItems.first { it.site == "GitHub" }.id, matchedGh.id)
        assertEquals("NewPass!9999", matchedGh.password)
        assertEquals(igFirst.id, secondPreview.incomingItems.first { it.username == "alice_ig" }.id)
    }

    @Test
    fun ambiguousExistingLoginsDoNotMergeBlindly() {
        val storage = VaultStorage(tempDir.newFile("vault2.json"), tempDir.newFile("prefs2.json"))
        val existing = listOf(
            VaultItem(id = "dup-1", type = ItemType.LOGIN, site = "Portal A", url = "https://portal.example.com", username = "alice", password = "P1"),
            VaultItem(id = "dup-2", type = ItemType.LOGIN, site = "Portal B", url = "https://portal.example.com", username = "alice", password = "P2"),
        )
        val csv = "name,url,username,password,note\nPortal,https://portal.example.com,alice,P3,\n"
        val preview = storage.parseAnyImportPreview("chrome.csv", csv, existing)
        assertEquals(1, preview.addCount)
        assertEquals(0, preview.updateCount)
    }

    @Test
    fun csvReimportPreservesSecretsMetadataRefusesDowngradeAndIsolatesPorts() {
        val storage = VaultStorage(tempDir.newFile("vault3.json"), tempDir.newFile("prefs3.json"))
        val existing = listOf(
            VaultItem(
                id = "gh-1",
                type = ItemType.LOGIN,
                createdAt = "2025-01-01T00:00:00Z",
                isFavorite = true,
                colorKey = "berry",
                site = "GitHub",
                url = "https://github.com/login",
                username = "alice@example.com",
                password = "OldSecret!1",
                totpSecret = "JBSWY3DPEHPK3PXP",
                passwordHistory = listOf("Older!0"),
                notes = "Keep me",
            ),
            VaultItem(
                id = "admin-8443",
                type = ItemType.LOGIN,
                site = "Router",
                url = "https://home.local:8443",
                username = "admin",
                password = "RouterPass",
            ),
            VaultItem(
                id = "dup-in",
                type = ItemType.LOGIN,
                site = "Shop",
                url = "https://shop.example.com",
                username = "alice",
                password = "Orig",
            ),
        )
        val csv = buildString {
            append("name,url,username,password,note\n")
            // Downgrade attempt http://github.com should NOT overwrite https://github.com/login
            append("GitHub,http://github.com/login,alice@example.com,NewSecret!2,\n")
            // Different port :9000 must NOT collide with :8443
            append("Router2,https://home.local:9000,admin,OtherPass,\n")
            // Ambiguous incoming duplicate rows must NOT blindly merge over dup-in
            append("Shop,https://shop.example.com,alice,First,\n")
            append("Shop,https://shop.example.com,alice,Second,\n")
        }
        val preview = storage.parseAnyImportPreview("passwords.csv", csv, existing)
        assertEquals(1, preview.updateCount)
        assertEquals(3, preview.addCount)

        val mergedGh = preview.incomingItems.first { it.id == "gh-1" }
        assertEquals("JBSWY3DPEHPK3PXP", mergedGh.totpSecret)
        assertEquals(true, mergedGh.isFavorite)
        assertEquals("berry", mergedGh.colorKey)
        assertEquals("2025-01-01T00:00:00Z", mergedGh.createdAt)
        assertEquals("Keep me", mergedGh.notes)
        assertEquals("https://github.com/login", mergedGh.url)
        assertEquals(listOf("OldSecret!1", "Older!0"), mergedGh.passwordHistory)
        assertEquals("NewSecret!2", mergedGh.password)
    }

    @Test
    fun vaultSectionsIncludeCardsPinsAndMoreWithUniqueKeys() {
        val keys = VaultSection.entries.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        assertTrue(VaultSection.CARDS in VaultSection.entries)
        assertTrue(VaultSection.PINS in VaultSection.entries)
        assertTrue(VaultSection.LOGINS in VaultSection.entries)
        assertTrue(VaultSection.KEYS in VaultSection.entries)
        assertTrue(VaultSection.NOTES in VaultSection.entries)
        assertTrue(VaultSection.PINNED in VaultSection.entries)
    }
}
