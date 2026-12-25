package dev.localvault.secure.crypto

import android.app.KeyguardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.VaultItem
import java.io.File
import java.nio.charset.StandardCharsets
import java.time.YearMonth
import java.util.Arrays
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class VaultAuditReport(
    val totalLogins: Int,
    val weakPasswordItemIds: List<String>,
    val emptyPasswordItemIds: List<String>,
    val reusedPasswordGroups: List<List<String>>, // item IDs sharing same password
    val expiredCardIds: List<String>,
    val expiringSoonCardIds: List<String>,
    val weakPinItemIds: List<String> = emptyList(),
    val reusedPinGroups: List<List<String>> = emptyList(),
    val insecureHttpLoginIds: List<String> = emptyList(),
) {
    val reusedLoginCount: Int get() = reusedPasswordGroups.sumOf { it.size }
    val reusedPinCount: Int get() = reusedPinGroups.sumOf { it.size }
    val issueCount: Int get() = weakPasswordItemIds.size + emptyPasswordItemIds.size +
        reusedPasswordGroups.size + expiredCardIds.size + expiringSoonCardIds.size +
        weakPinItemIds.size + reusedPinGroups.size + insecureHttpLoginIds.size
    val healthScore: Int
        get() {
            val penalty = weakPasswordItemIds.size * 12 +
                emptyPasswordItemIds.size * 10 +
                reusedPasswordGroups.size * 15 +
                expiredCardIds.size * 10 +
                expiringSoonCardIds.size * 4 +
                weakPinItemIds.size * 8 +
                reusedPinGroups.size * 10 +
                insecureHttpLoginIds.size * 6
            return (100 - penalty).coerceIn(0, 100)
        }
}

data class DevicePosture(
    val deviceLockEnabled: Boolean,
    val biometricReady: Boolean,
    val keyLevel: KeySecurityLevel,
    val rootOrDebugAdvisory: Boolean,
)

object SecurityAudit {
    private val COMMON_WEAK_PINS = setOf(
        "0000", "1111", "2222", "3333", "4444", "5555", "6666", "7777", "8888", "9999",
        "1234", "4321", "1212", "1122", "2580", "0852", "1990", "2000", "1004", "0007",
        "000000", "111111", "123456", "654321", "123123", "112233", "121212", "159753", "258025",
    )

    fun analyzeVault(items: List<VaultItem>, nowMonth: YearMonth = YearMonth.now()): VaultAuditReport {
        val logins = items.filter { it.type == ItemType.LOGIN }
        val weakIds = mutableListOf<String>()
        val emptyIds = mutableListOf<String>()
        val insecureHttpIds = mutableListOf<String>()
        val byPasswordTag = HashMap<String, MutableList<String>>()
        val byPinTag = HashMap<String, MutableList<String>>()
        val weakPinIds = mutableListOf<String>()

        // Ephemeral per-audit HMAC key avoids computing plain SHA-256 digests of user secrets in RAM.
        val ephemeralKey = VaultCrypto.randomBytes(32)
        val mac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(ephemeralKey, "HmacSHA256"))
        }

        try {
            fun tagSecret(domain: Byte, secret: String): String {
                mac.reset()
                mac.update(domain)
                val bytes = secret.toByteArray(StandardCharsets.UTF_8)
                return try {
                    mac.doFinal(bytes).joinToString("") { "%02x".format(it) }
                } finally {
                    Arrays.fill(bytes, 0.toByte())
                }
            }

            for (login in logins) {
                val urlLower = login.url.trim().lowercase(Locale.ROOT)
                if (urlLower.startsWith("http://") &&
                    !urlLower.startsWith("http://localhost") &&
                    !urlLower.startsWith("http://127.0.0.1")
                ) {
                    insecureHttpIds.add(login.id)
                }
                if (login.password.isBlank()) {
                    emptyIds.add(login.id)
                    continue
                }
                val strength = PasswordGenerator.estimateStrength(login.password)
                if (login.password.length < 12 || strength.score <= 1) {
                    weakIds.add(login.id)
                }
                byPasswordTag.getOrPut(tagSecret(1, login.password)) { mutableListOf() }.add(login.id)
            }

            val expiredIds = mutableListOf<String>()
            val soonIds = mutableListOf<String>()
            val soonCutoff = nowMonth.plusMonths(2)

            for (item in items) {
                if (item.type == ItemType.CARD) {
                    val norm = CardHelpers.normalizeExpiry(item.expiry)
                    if (norm.length == 5) {
                        val mm = norm.substring(0, 2).toIntOrNull()
                        val yy = norm.substring(3, 5).toIntOrNull()
                        if (mm != null && yy != null && mm in 1..12) {
                            val expYm = runCatching { YearMonth.of(2000 + yy, mm) }.getOrNull()
                            if (expYm != null) {
                                when {
                                    expYm.isBefore(nowMonth) -> expiredIds.add(item.id)
                                    !expYm.isAfter(soonCutoff) -> soonIds.add(item.id)
                                }
                            }
                        }
                    }
                }
                if ((item.type == ItemType.CARD || item.type == ItemType.PIN) && item.pin.isNotBlank()) {
                    val digits = CardHelpers.digitsOnly(item.pin)
                    if (digits.isNotEmpty()) {
                        if (isWeakPin(digits)) weakPinIds.add(item.id)
                        byPinTag.getOrPut(tagSecret(2, digits)) { mutableListOf() }.add(item.id)
                    }
                }
            }

            return VaultAuditReport(
                totalLogins = logins.size,
                weakPasswordItemIds = weakIds,
                emptyPasswordItemIds = emptyIds,
                reusedPasswordGroups = byPasswordTag.values.filter { it.size > 1 }.map { it.toList() },
                expiredCardIds = expiredIds,
                expiringSoonCardIds = soonIds,
                weakPinItemIds = weakPinIds,
                reusedPinGroups = byPinTag.values.filter { it.size > 1 }.map { it.toList() },
                insecureHttpLoginIds = insecureHttpIds,
            )
        } finally {
            Arrays.fill(ephemeralKey, 0.toByte())
        }
    }

    fun isWeakPin(digits: String): Boolean {
        if (digits.length < 4) return true
        if (digits in COMMON_WEAK_PINS) return true
        if (digits.all { it == digits[0] }) return true
        val asc = (1 until digits.length).all { digits[it] - digits[it - 1] == 1 }
        val desc = (1 until digits.length).all { digits[it - 1] - digits[it] == 1 }
        if (asc || desc) return true
        if (digits.length % 2 == 0) {
            val pair = digits.substring(0, 2)
            if (digits == pair.repeat(digits.length / 2)) return true
        }
        return false
    }

    fun inspectDevice(context: Context): DevicePosture {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val deviceLock = km?.isDeviceSecure == true
        val bioReady = BiometricVaultHelper.capability(context) == BiometricCapability.READY
        val keyLevel = if (BiometricVaultHelper.isKeyPresent()) BiometricVaultHelper.keySecurityLevel() else KeySecurityLevel.UNKNOWN
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        return DevicePosture(
            deviceLockEnabled = deviceLock,
            biometricReady = bioReady,
            keyLevel = keyLevel,
            rootOrDebugAdvisory = isDebuggable || checkRootIndicators(),
        )
    }

    private fun checkRootIndicators(): Boolean {
        val tags = Build.TAGS
        if (tags != null && tags.contains("test-keys")) return true
        val paths = listOf(
            "/system/bin/su", "/system/xbin/su", "/sbin/su",
            "/data/local/bin/su", "/vendor/bin/su",
            "/system/app/Superuser.apk", "/system/app/Magisk.apk",
        )
        return paths.any { runCatching { File(it).exists() }.getOrDefault(false) }
    }
}
