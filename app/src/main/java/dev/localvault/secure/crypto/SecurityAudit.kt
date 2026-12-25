package dev.localvault.secure.crypto

import android.app.KeyguardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.VaultItem
import java.io.File
import java.security.MessageDigest
import java.time.YearMonth

data class VaultAuditReport(
    val totalLogins: Int,
    val weakPasswordItemIds: List<String>,
    val emptyPasswordItemIds: List<String>,
    val reusedPasswordGroups: List<List<String>>, // item IDs sharing same password
    val expiredCardIds: List<String>,
    val expiringSoonCardIds: List<String>,
) {
    val reusedLoginCount: Int get() = reusedPasswordGroups.sumOf { it.size }
    val issueCount: Int get() = weakPasswordItemIds.size + emptyPasswordItemIds.size +
        reusedPasswordGroups.size + expiredCardIds.size + expiringSoonCardIds.size
    val healthScore: Int
        get() {
            val penalty = weakPasswordItemIds.size * 12 +
                emptyPasswordItemIds.size * 10 +
                reusedPasswordGroups.size * 15 +
                expiredCardIds.size * 10 +
                expiringSoonCardIds.size * 4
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
    fun analyzeVault(items: List<VaultItem>, nowMonth: YearMonth = YearMonth.now()): VaultAuditReport {
        val logins = items.filter { it.type == ItemType.LOGIN }
        val weakIds = mutableListOf<String>()
        val emptyIds = mutableListOf<String>()
        val byDigest = HashMap<String, MutableList<String>>()
        val sha256 = MessageDigest.getInstance("SHA-256")

        for (login in logins) {
            if (login.password.isEmpty()) {
                emptyIds.add(login.id)
                continue
            }
            val strength = PasswordGenerator.estimateStrength(login.password)
            if (login.password.length < 12 || strength.score <= 1) {
                weakIds.add(login.id)
            }
            val hash = sha256.digest(login.password.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            byDigest.getOrPut(hash) { mutableListOf() }.add(login.id)
        }

        val reusedGroups = byDigest.values.filter { it.size > 1 }.map { it.toList() }

        val expiredIds = mutableListOf<String>()
        val soonIds = mutableListOf<String>()
        val soonCutoff = nowMonth.plusMonths(2)

        for (card in items.filter { it.type == ItemType.CARD }) {
            val norm = CardHelpers.normalizeExpiry(card.expiry)
            if (norm.length == 5) {
                val mm = norm.substring(0, 2).toIntOrNull() ?: continue
                val yy = norm.substring(3, 5).toIntOrNull() ?: continue
                val expYm = YearMonth.of(2000 + yy, mm)
                when {
                    expYm.isBefore(nowMonth) -> expiredIds.add(card.id)
                    !expYm.isAfter(soonCutoff) -> soonIds.add(card.id)
                }
            }
        }

        return VaultAuditReport(
            totalLogins = logins.size,
            weakPasswordItemIds = weakIds,
            emptyPasswordItemIds = emptyIds,
            reusedPasswordGroups = reusedGroups,
            expiredCardIds = expiredIds,
            expiringSoonCardIds = soonIds,
        )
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
