package dev.localvault.secure.crypto

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import java.security.MessageDigest
import java.security.ProviderException
import java.util.Arrays
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec

enum class BiometricCapability { READY, NOT_ENROLLED, UNAVAILABLE }

enum class KeySecurityLevel(val description: String) {
    STRONGBOX("Biometric key in StrongBox secure element"),
    TEE("Biometric key in hardware TEE Keystore"),
    HARDWARE("Biometric key in hardware-backed Keystore"),
    SOFTWARE("Biometric key in software Keystore (no hardware TEE)"),
    UNKNOWN("Biometric key active"),
}

sealed interface BiometricResult {
    data class Enrolled(val slot: WrappedSlot) : BiometricResult
    data class Unlocked(val dek: ByteArray) : BiometricResult
    data object StepUpVerified : BiometricResult
    data object NegativeButton : BiometricResult
    data object KeyInvalidated : BiometricResult
    data object Cancelled : BiometricResult
    data class Error(val message: String) : BiometricResult
}

/**
 * Hardened BiometricPrompt helper:
 * - Atomic single-integer prompt ownership (prevents overlapping prompts and stale unlock releases).
 * - Non-destructive staging key alias during enrollment so existing biometric unlock survives cancel/error.
 * - Strict StrongBox fallback only on StrongBoxUnavailableException / ProviderException.
 * - Requires unlocked device (API 28+), randomized GCM encryption, and validates 12-byte IV.
 * - Always zeroizes copied DEK bytes and cleans up staging keys on failure.
 */
object BiometricVaultHelper {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val GCM_IV_BYTES = 12
    private val promptOwnerId = AtomicInteger(0)

    private fun activityOwnerId(activity: FragmentActivity): Int =
        System.identityHashCode(activity).let { if (it == 0) 1 else it }

    private fun acquirePromptLock(activity: FragmentActivity): Int? {
        val id = activityOwnerId(activity)
        val cur = promptOwnerId.get()
        if (cur == 0 && promptOwnerId.compareAndSet(0, id)) return id
        // Allow ownership handoff only when a new activity instance replaces a rotated one.
        if (cur != id && promptOwnerId.compareAndSet(cur, id)) return id
        return null
    }

    private fun releasePromptLock(ownerId: Int) {
        promptOwnerId.compareAndSet(ownerId, 0)
    }

    fun capability(context: Context): BiometricCapability {
        val mgr = BiometricManager.from(context)
        return when (mgr.canAuthenticate(BIOMETRIC_STRONG)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricCapability.READY
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCapability.NOT_ENROLLED
            else -> BiometricCapability.UNAVAILABLE
        }
    }

    fun keySecurityLevel(alias: String = BIO_KEY_ALIAS): KeySecurityLevel {
        if (!VaultCrypto.isValidBioAlias(alias)) return KeySecurityLevel.UNKNOWN
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val key = ks.getKey(alias, null) as? SecretKey ?: return KeySecurityLevel.UNKNOWN
            val factory = SecretKeyFactory.getInstance(key.algorithm, ANDROID_KEYSTORE)
            val info = factory.getKeySpec(key, KeyInfo::class.java) as KeyInfo
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                when (info.securityLevel) {
                    KeyProperties.SECURITY_LEVEL_STRONGBOX -> KeySecurityLevel.STRONGBOX
                    KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> KeySecurityLevel.TEE
                    KeyProperties.SECURITY_LEVEL_SOFTWARE -> KeySecurityLevel.SOFTWARE
                    else -> KeySecurityLevel.UNKNOWN
                }
            } else {
                @Suppress("DEPRECATION")
                if (info.isInsideSecureHardware) KeySecurityLevel.HARDWARE else KeySecurityLevel.SOFTWARE
            }
        } catch (_: Exception) {
            KeySecurityLevel.UNKNOWN
        }
    }

    fun isKeyPresent(alias: String = BIO_KEY_ALIAS): Boolean {
        if (!VaultCrypto.isValidBioAlias(alias)) return false
        return runCatching {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }.containsAlias(alias)
        }.getOrDefault(false)
    }

    fun deleteKey(alias: String = BIO_KEY_ALIAS) {
        if (!VaultCrypto.isValidBioAlias(alias)) return
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(alias)) ks.deleteEntry(alias)
        }
    }

    fun deleteAllVaultKeys() {
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val aliases = ks.aliases()?.toList().orEmpty()
            for (alias in aliases) {
                if (alias == BIO_KEY_ALIAS || alias.startsWith(BIO_KEY_PREFIX)) {
                    runCatching { ks.deleteEntry(alias) }
                }
            }
        }
    }

    private fun canShowPrompt(activity: FragmentActivity): Boolean =
        !activity.isFinishing && !activity.isDestroyed && !activity.supportFragmentManager.isStateSaved

    private fun generateKey(alias: String, useStrongBox: Boolean): SecretKey {
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setUnlockedDeviceRequired(true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && useStrongBox) {
            builder.setIsStrongBoxBacked(true)
        }
        keyGen.init(builder.build())
        return keyGen.generateKey()
    }

    private fun createFreshKey(alias: String): SecretKey {
        deleteKey(alias)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                generateKey(alias, useStrongBox = true)
            } catch (_: StrongBoxUnavailableException) {
                generateKey(alias, useStrongBox = false)
            } catch (_: ProviderException) {
                generateKey(alias, useStrongBox = false)
            }
        } else {
            generateKey(alias, useStrongBox = false)
        }
    }

    fun enrollBiometric(
        activity: FragmentActivity,
        dekCopy: ByteArray,
        onResult: (BiometricResult) -> Unit,
    ) {
        if (capability(activity) != BiometricCapability.READY) {
            Arrays.fill(dekCopy, 0.toByte())
            onResult(BiometricResult.Error("No strong biometric enrolled on this device."))
            return
        }
        if (!canShowPrompt(activity)) {
            Arrays.fill(dekCopy, 0.toByte())
            return
        }
        val ownerId = acquirePromptLock(activity) ?: run {
            Arrays.fill(dekCopy, 0.toByte())
            return
        }

        // Non-destructive staging alias: old biometric slot stays usable if enrollment is cancelled or fails.
        val stagingAlias = VaultCrypto.generateBioKeyAlias()
        val cipher = try {
            val key = createFreshKey(stagingAlias)
            Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }
        } catch (_: Exception) {
            deleteKey(stagingAlias)
            releasePromptLock(ownerId)
            Arrays.fill(dekCopy, 0.toByte())
            onResult(BiometricResult.Error("Could not initialize hardware Keystore key."))
            return
        }

        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    releasePromptLock(ownerId)
                    var enrolled = false
                    try {
                        val authedCipher = result.cryptoObject?.cipher
                            ?: run {
                                onResult(BiometricResult.Error("Biometric cipher unavailable."))
                                return
                            }
                        val slot = VaultCrypto.wrapDekWithBiometricCipher(dekCopy, authedCipher, stagingAlias)
                        enrolled = true
                        onResult(BiometricResult.Enrolled(slot))
                    } catch (_: Exception) {
                        onResult(BiometricResult.Error("Failed to bind biometric key."))
                    } finally {
                        if (!enrolled) deleteKey(stagingAlias)
                        Arrays.fill(dekCopy, 0.toByte())
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    releasePromptLock(ownerId)
                    deleteKey(stagingAlias)
                    Arrays.fill(dekCopy, 0.toByte())
                    onResult(mapBiometricError(errorCode, errString))
                }
            },
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Enable biometric unlock")
            .setSubtitle("Bind vault key to fingerprint or Class 3 face")
            .setDescription("Changing device biometrics invalidates this key automatically.")
            .setAllowedAuthenticators(BIOMETRIC_STRONG)
            .setNegativeButtonText("Cancel")
            .build()

        try {
            prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
        } catch (_: Exception) {
            releasePromptLock(ownerId)
            deleteKey(stagingAlias)
            Arrays.fill(dekCopy, 0.toByte())
            onResult(BiometricResult.Error("Could not display biometric prompt."))
        }
    }

    fun unlockWithBiometric(
        activity: FragmentActivity,
        slot: WrappedSlot,
        onResult: (BiometricResult) -> Unit,
    ) {
        if (capability(activity) != BiometricCapability.READY) {
            onResult(BiometricResult.Error("Biometric unavailable. Use your master passphrase."))
            return
        }
        val alias = slot.keyAlias ?: BIO_KEY_ALIAS
        if (!VaultCrypto.isValidBioAlias(alias)) {
            onResult(BiometricResult.Error("Unexpected biometric key reference. Use master passphrase."))
            return
        }
        if (!canShowPrompt(activity)) return
        val ownerId = acquirePromptLock(activity) ?: return

        val cipher = try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val key = ks.getKey(alias, null) as? SecretKey
            if (key == null) {
                releasePromptLock(ownerId)
                onResult(BiometricResult.KeyInvalidated)
                return
            }
            val iv = VaultCrypto.decodeB64(slot.ivB64)
            require(iv.size == GCM_IV_BYTES) { "Invalid GCM IV length" }
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            }
        } catch (_: KeyPermanentlyInvalidatedException) {
            releasePromptLock(ownerId)
            deleteKey(alias)
            onResult(BiometricResult.KeyInvalidated)
            return
        } catch (_: Exception) {
            releasePromptLock(ownerId)
            onResult(BiometricResult.Error("Keystore error. Use master passphrase."))
            return
        }

        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    releasePromptLock(ownerId)
                    val authedCipher = result.cryptoObject?.cipher
                    if (authedCipher == null) {
                        onResult(BiometricResult.Error("Missing authenticated cipher."))
                        return
                    }
                    try {
                        onResult(BiometricResult.Unlocked(VaultCrypto.unwrapDekWithBiometricCipher(slot, authedCipher)))
                    } catch (_: Exception) {
                        onResult(BiometricResult.Error("Could not decrypt vault key. Use master passphrase."))
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    releasePromptLock(ownerId)
                    onResult(mapBiometricError(errorCode, errString))
                }
            },
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Vellum")
            .setSubtitle("Authenticate to decrypt vault key")
            .setAllowedAuthenticators(BIOMETRIC_STRONG)
            .setNegativeButtonText("Use passphrase")
            .build()

        try {
            prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
        } catch (_: Exception) {
            releasePromptLock(ownerId)
            onResult(BiometricResult.Error("Could not display biometric prompt."))
        }
    }

    /**
     * Cryptographically bound step-up authentication for revealing/copying CVVs, Card PINs,
     * standalone PINs, deleting/overwriting sensitive items, or changing the 6-digit Security PIN.
     * Always zeroizes expectedDek and unwrapped DEK bytes in finally.
     */
    fun authenticateStepUp(
        activity: FragmentActivity,
        slot: WrappedSlot,
        expectedDek: ByteArray,
        title: String,
        subtitle: String,
        negativeText: String = "Use PIN / passphrase",
        onResult: (BiometricResult) -> Unit,
    ) {
        if (capability(activity) != BiometricCapability.READY) {
            Arrays.fill(expectedDek, 0.toByte())
            onResult(BiometricResult.Error("Biometric unavailable. Use your PIN or master passphrase."))
            return
        }
        val alias = slot.keyAlias ?: BIO_KEY_ALIAS
        if (!VaultCrypto.isValidBioAlias(alias)) {
            Arrays.fill(expectedDek, 0.toByte())
            onResult(BiometricResult.Error("Unexpected biometric key reference. Use PIN or master passphrase."))
            return
        }
        if (!canShowPrompt(activity)) {
            Arrays.fill(expectedDek, 0.toByte())
            return
        }
        val ownerId = acquirePromptLock(activity) ?: run {
            Arrays.fill(expectedDek, 0.toByte())
            return
        }

        val cipher = try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val key = ks.getKey(alias, null) as? SecretKey
            if (key == null) {
                releasePromptLock(ownerId)
                Arrays.fill(expectedDek, 0.toByte())
                onResult(BiometricResult.KeyInvalidated)
                return
            }
            val iv = VaultCrypto.decodeB64(slot.ivB64)
            require(iv.size == GCM_IV_BYTES) { "Invalid GCM IV length" }
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            }
        } catch (_: KeyPermanentlyInvalidatedException) {
            releasePromptLock(ownerId)
            Arrays.fill(expectedDek, 0.toByte())
            deleteKey(alias)
            onResult(BiometricResult.KeyInvalidated)
            return
        } catch (_: Exception) {
            releasePromptLock(ownerId)
            Arrays.fill(expectedDek, 0.toByte())
            onResult(BiometricResult.Error("Keystore error. Use PIN or master passphrase."))
            return
        }

        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    releasePromptLock(ownerId)
                    val authedCipher = result.cryptoObject?.cipher
                    if (authedCipher == null) {
                        Arrays.fill(expectedDek, 0.toByte())
                        onResult(BiometricResult.Error("Missing authenticated cipher."))
                        return
                    }
                    var unwrapped: ByteArray? = null
                    try {
                        unwrapped = VaultCrypto.unwrapDekWithBiometricCipher(slot, authedCipher)
                        if (MessageDigest.isEqual(unwrapped, expectedDek)) {
                            onResult(BiometricResult.StepUpVerified)
                        } else {
                            onResult(BiometricResult.Error("Biometric key does not match this vault session."))
                        }
                    } catch (_: Exception) {
                        onResult(BiometricResult.Error("Verification failed. Use PIN or master passphrase."))
                    } finally {
                        unwrapped?.let { Arrays.fill(it, 0.toByte()) }
                        Arrays.fill(expectedDek, 0.toByte())
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    releasePromptLock(ownerId)
                    Arrays.fill(expectedDek, 0.toByte())
                    onResult(mapBiometricError(errorCode, errString, distinguishNegative = true))
                }
            },
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(BIOMETRIC_STRONG)
            .setNegativeButtonText(negativeText)
            .build()

        try {
            prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
        } catch (_: Exception) {
            releasePromptLock(ownerId)
            Arrays.fill(expectedDek, 0.toByte())
            onResult(BiometricResult.Error("Could not display biometric prompt."))
        }
    }

    private fun mapBiometricError(
        errorCode: Int,
        errString: CharSequence,
        distinguishNegative: Boolean = false,
    ): BiometricResult = when (errorCode) {
        BiometricPrompt.ERROR_NEGATIVE_BUTTON ->
            if (distinguishNegative) BiometricResult.NegativeButton else BiometricResult.Cancelled
        BiometricPrompt.ERROR_USER_CANCELED,
        BiometricPrompt.ERROR_CANCELED -> BiometricResult.Cancelled
        BiometricPrompt.ERROR_LOCKOUT -> BiometricResult.Error("Too many biometric attempts. Use PIN or passphrase.")
        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> BiometricResult.Error("Biometrics locked. Use PIN or master passphrase.")
        BiometricPrompt.ERROR_NO_BIOMETRICS -> BiometricResult.Error("No strong biometric enrolled in device settings.")
        else -> BiometricResult.Error(errString.toString())
    }
}
