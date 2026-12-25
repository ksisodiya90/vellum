package dev.localvault.secure.crypto

import dev.localvault.secure.model.StepUpPinConfig
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.Arrays
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

const val VAULT_FORMAT = "secure-vault-v1"
const val VAULT_VERSION = 1
const val BIO_KEY_ALIAS = "secure_vault_bio_kek_v1"
const val BIO_KEY_PREFIX = "secure_vault_bio_kek_"
private val SAFE_BIO_ALIAS_REGEX = Regex("^secure_vault_bio_kek_[a-zA-Z0-9_]{1,40}$")
private val STEP_UP_PIN_DOMAIN_V2 = "vellum-stepup-pin-v1".toByteArray(StandardCharsets.UTF_8)

// OWASP 2025/2026 baseline for Argon2id (46 MiB, t=2, p=1)
const val DEFAULT_ARGON2_MEMORY_KIB = 47_104
const val DEFAULT_ARGON2_ITERATIONS = 2
const val DEFAULT_ARGON2_PARALLELISM = 1

private const val MAX_JSON_DEPTH = 32
private const val DEK_BYTES = 32
private const val SALT_BYTES = 32
private const val GCM_IV_BYTES = 12
private const val GCM_TAG_BITS = 128

data class KdfParams(
    val algorithm: String,
    val saltB64: String,
    val memoryKiB: Int = DEFAULT_ARGON2_MEMORY_KIB,
    val iterations: Int = DEFAULT_ARGON2_ITERATIONS,
    val parallelism: Int = DEFAULT_ARGON2_PARALLELISM,
)

data class WrappedSlot(
    val ivB64: String,
    val wrappedDekB64: String,
    val keyAlias: String? = null,
)

data class EncryptedPayload(
    val ivB64: String,
    val ciphertextB64: String,
)

data class VaultEnvelope(
    val format: String = VAULT_FORMAT,
    val version: Int = VAULT_VERSION,
    val kdf: KdfParams,
    val passwordSlot: WrappedSlot,
    val biometricSlot: WrappedSlot? = null,
    val payload: EncryptedPayload,
    val updatedAt: String = Instant.now().toString(),
)

class PayloadDecryptionException(cause: Throwable) : Exception("Vault payload decryption failed", cause)

/**
 * Pure platform-JCA AES-256-GCM envelope encryption + BouncyCastle Argon2id KDF.
 * Enforces mobile-safe KDF bounds, JSON nesting depth cap, exact slot sizes,
 * and explicit domain separation on Step-Up 6-digit PINs.
 */
object VaultCrypto {
    private val rng = SecureRandom()

    fun randomBytes(length: Int): ByteArray = ByteArray(length).also { rng.nextBytes(it) }
    fun encodeB64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
    fun decodeB64(b64: String): ByteArray = Base64.getDecoder().decode(b64)

    fun isValidBioAlias(alias: String): Boolean = alias == BIO_KEY_ALIAS || SAFE_BIO_ALIAS_REGEX.matches(alias)

    fun generateBioKeyAlias(): String {
        val bytes = randomBytes(8)
        val hex = bytes.joinToString("") { "%02x".format(it) }
        Arrays.fill(bytes, 0.toByte())
        return "${BIO_KEY_PREFIX}$hex"
    }

    /** Fast streaming check preventing deeply nested JSON StackOverflowError before org.json parsing. */
    fun checkJsonDepth(raw: String, maxDepth: Int = MAX_JSON_DEPTH) {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in 0 until raw.length) {
            val c = raw[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    '{', '[' -> {
                        depth += 1
                        if (depth > maxDepth) throw IllegalArgumentException("JSON nesting exceeds safe limit.")
                    }
                    '}', ']' -> {
                        if (depth > 0) depth -= 1
                    }
                }
            }
        }
    }

    fun passwordAad(kdf: KdfParams): ByteArray =
        "$VAULT_FORMAT|pw|${kdf.algorithm}|${kdf.saltB64}|${kdf.memoryKiB}|${kdf.iterations}|${kdf.parallelism}"
            .toByteArray(StandardCharsets.UTF_8)

    fun biometricAad(keyAlias: String): ByteArray =
        "$VAULT_FORMAT|bio|$keyAlias".toByteArray(StandardCharsets.UTF_8)

    fun payloadAad(version: Int, saltB64: String): ByteArray =
        "$VAULT_FORMAT|payload|$version|$saltB64".toByteArray(StandardCharsets.UTF_8)

    fun defaultArgon2Kdf(): KdfParams = KdfParams(
        algorithm = "argon2id",
        saltB64 = encodeB64(randomBytes(SALT_BYTES)),
        memoryKiB = DEFAULT_ARGON2_MEMORY_KIB,
        iterations = DEFAULT_ARGON2_ITERATIONS,
        parallelism = DEFAULT_ARGON2_PARALLELISM,
    )

    fun validateKdfParams(kdf: KdfParams) {
        val salt = decodeB64(kdf.saltB64)
        try {
            require(salt.size in 16..64) { "Invalid salt length: ${salt.size}" }
            when (kdf.algorithm) {
                "argon2id" -> {
                    require(kdf.memoryKiB in 8_192..98_304) { "Unsafe Argon2id memoryKiB: ${kdf.memoryKiB}" }
                    require(kdf.iterations in 1..10) { "Unsafe Argon2id iterations: ${kdf.iterations}" }
                    require(kdf.parallelism in 1..4) { "Unsafe Argon2id parallelism: ${kdf.parallelism}" }
                    require(kdf.memoryKiB.toLong() * kdf.iterations.toLong() <= 524_288L) { "Argon2id cost exceeds safe mobile limit" }
                }
                "pbkdf2-sha256" -> {
                    require(kdf.iterations in 100_000..1_200_000) { "Unsafe PBKDF2 iterations: ${kdf.iterations}" }
                }
                else -> throw IllegalArgumentException("Unsupported KDF algorithm: ${kdf.algorithm}")
            }
        } finally {
            Arrays.fill(salt, 0.toByte())
        }
    }

    fun deriveKek(passphrase: CharArray, kdf: KdfParams): ByteArray {
        validateKdfParams(kdf)
        val salt = decodeB64(kdf.saltB64)
        return when (kdf.algorithm) {
            "argon2id" -> {
                val utf8 = charsToUtf8(passphrase)
                try {
                    val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                        .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                        .withMemoryAsKB(kdf.memoryKiB)
                        .withIterations(kdf.iterations)
                        .withParallelism(kdf.parallelism)
                        .withSalt(salt)
                        .build()
                    val generator = Argon2BytesGenerator()
                    generator.init(params)
                    ByteArray(DEK_BYTES).also { out -> generator.generateBytes(utf8, out) }
                } finally {
                    Arrays.fill(utf8, 0.toByte())
                    Arrays.fill(salt, 0.toByte())
                }
            }
            "pbkdf2-sha256" -> {
                val spec = PBEKeySpec(passphrase, salt, kdf.iterations, DEK_BYTES * 8)
                var secretKeyBytes: ByteArray? = null
                try {
                    secretKeyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
                    return secretKeyBytes.copyOf()
                } finally {
                    secretKeyBytes?.let { Arrays.fill(it, 0.toByte()) }
                    spec.clearPassword()
                    Arrays.fill(salt, 0.toByte())
                }
            }
            else -> throw IllegalArgumentException("Unsupported KDF algorithm: ${kdf.algorithm}")
        }
    }

    fun aesGcmEncrypt(key: ByteArray, plaintext: ByteArray, aad: ByteArray): Pair<ByteArray, ByteArray> {
        val iv = randomBytes(GCM_IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        return iv to cipher.doFinal(plaintext)
    }

    fun aesGcmDecrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray {
        require(iv.size == GCM_IV_BYTES) { "Invalid GCM IV length: ${iv.size}" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        return cipher.doFinal(ciphertext)
    }

    fun createEnvelope(
        passphrase: CharArray,
        plaintextPayload: ByteArray,
        kdf: KdfParams = defaultArgon2Kdf(),
    ): Pair<VaultEnvelope, ByteArray> {
        require(kdf.algorithm == "argon2id") { "New envelopes must use Argon2id." }
        val dek = randomBytes(DEK_BYTES)
        val kek = deriveKek(passphrase, kdf)
        try {
            val (pwIv, wrappedDek) = aesGcmEncrypt(kek, dek, passwordAad(kdf))
            val (payloadIv, ciphertext) = aesGcmEncrypt(dek, plaintextPayload, payloadAad(VAULT_VERSION, kdf.saltB64))
            val env = VaultEnvelope(
                format = VAULT_FORMAT,
                version = VAULT_VERSION,
                kdf = kdf,
                passwordSlot = WrappedSlot(encodeB64(pwIv), encodeB64(wrappedDek)),
                biometricSlot = null,
                payload = EncryptedPayload(encodeB64(payloadIv), encodeB64(ciphertext)),
                updatedAt = Instant.now().toString(),
            )
            return env to dek
        } catch (t: Throwable) {
            Arrays.fill(dek, 0.toByte())
            throw t
        } finally {
            Arrays.fill(kek, 0.toByte())
        }
    }

    fun unlockWithPassphrase(envelope: VaultEnvelope, passphrase: CharArray): Pair<ByteArray, ByteArray> {
        val kek = deriveKek(passphrase, envelope.kdf)
        try {
            val dek = aesGcmDecrypt(
                kek,
                decodeB64(envelope.passwordSlot.ivB64),
                decodeB64(envelope.passwordSlot.wrappedDekB64),
                passwordAad(envelope.kdf),
            )
            try {
                return dek to decryptPayload(envelope, dek)
            } catch (t: Throwable) {
                Arrays.fill(dek, 0.toByte())
                throw PayloadDecryptionException(t)
            }
        } finally {
            Arrays.fill(kek, 0.toByte())
        }
    }

    fun verifyPassphrase(envelope: VaultEnvelope, passphrase: CharArray): Boolean {
        val kek = deriveKek(passphrase, envelope.kdf)
        var dek: ByteArray? = null
        return try {
            dek = aesGcmDecrypt(
                kek,
                decodeB64(envelope.passwordSlot.ivB64),
                decodeB64(envelope.passwordSlot.wrappedDekB64),
                passwordAad(envelope.kdf),
            )
            true
        } catch (_: Exception) {
            false
        } finally {
            dek?.let { Arrays.fill(it, 0.toByte()) }
            Arrays.fill(kek, 0.toByte())
        }
    }

    /** Hashes a 6-digit Step-Up Security PIN using Argon2id with domain separation on v2+. */
    fun hashStepUpPin(
        pin: CharArray,
        salt: ByteArray,
        memoryKiB: Int = 16_384,
        iterations: Int = 2,
        parallelism: Int = 1,
        version: Int = 2,
    ): ByteArray {
        require(salt.size in 16..64) { "Invalid step-up PIN salt length" }
        require(memoryKiB in 8_192..98_304) { "Unsafe Argon2id memoryKiB" }
        require(iterations in 1..10) { "Unsafe Argon2id iterations" }
        require(parallelism in 1..4) { "Unsafe Argon2id parallelism" }
        require(memoryKiB.toLong() * iterations.toLong() <= 524_288L) { "Argon2id cost exceeds safe mobile limit" }
        require(version in 1..2) { "Unsupported step-up PIN hash version" }
        val utf8 = charsToUtf8(pin)
        return try {
            val builder = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withMemoryAsKB(memoryKiB)
                .withIterations(iterations)
                .withParallelism(parallelism)
                .withSalt(salt)
            if (version >= 2) {
                builder.withAdditional(STEP_UP_PIN_DOMAIN_V2)
            }
            val generator = Argon2BytesGenerator()
            generator.init(builder.build())
            ByteArray(DEK_BYTES).also { out -> generator.generateBytes(utf8, out) }
        } finally {
            Arrays.fill(utf8, 0.toByte())
        }
    }

    fun isSixDigitAsciiPin(pin: CharArray): Boolean = pin.size == 6 && pin.all { it in '0'..'9' }

    private val COMMON_SIX_DIGIT_PINS = setOf(
        "112233", "223344", "159753", "258025", "147258", "090909", "102030", "131313", "696969",
    )

    fun isStrongSixDigitPin(pin: CharArray): Boolean {
        if (!isSixDigitAsciiPin(pin)) return false
        if (pin.all { it == pin[0] }) return false
        val asc = (1 until 6).all { pin[it] - pin[it - 1] == 1 }
        val desc = (1 until 6).all { pin[it - 1] - pin[it] == 1 }
        if (asc || desc) return false
        if (pin[0] == pin[2] && pin[2] == pin[4] && pin[1] == pin[3] && pin[3] == pin[5]) return false
        if (pin[0] == pin[3] && pin[1] == pin[4] && pin[2] == pin[5]) return false
        val str = String(pin)
        return str !in COMMON_SIX_DIGIT_PINS
    }

    fun createStepUpPinConfig(pin: CharArray): StepUpPinConfig {
        require(isSixDigitAsciiPin(pin)) { "Security PIN must be exactly 6 digits." }
        require(isStrongSixDigitPin(pin)) { "Choose a less predictable 6-digit PIN (avoid repeating or sequential digits)." }
        val salt = randomBytes(SALT_BYTES)
        var hash: ByteArray? = null
        return try {
            hash = hashStepUpPin(pin, salt, version = 2)
            StepUpPinConfig(
                saltB64 = encodeB64(salt),
                hashB64 = encodeB64(hash),
                memoryKiB = 16_384,
                iterations = 2,
                parallelism = 1,
                version = 2,
            )
        } finally {
            Arrays.fill(salt, 0.toByte())
            hash?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    fun verifyStepUpPin(pin: CharArray, config: StepUpPinConfig): Boolean {
        if (!isSixDigitAsciiPin(pin)) return false
        if (config.version !in 1..2) return false
        val salt = runCatching { decodeB64(config.saltB64) }.getOrNull() ?: return false
        val expected = runCatching { decodeB64(config.hashB64) }.getOrNull() ?: run {
            Arrays.fill(salt, 0.toByte())
            return false
        }
        if (salt.size !in 16..64 || expected.size !in 16..64) {
            Arrays.fill(salt, 0.toByte())
            Arrays.fill(expected, 0.toByte())
            return false
        }
        if (config.memoryKiB !in 8_192..98_304 ||
            config.iterations !in 1..10 ||
            config.parallelism !in 1..4 ||
            config.memoryKiB.toLong() * config.iterations.toLong() > 524_288L
        ) {
            Arrays.fill(salt, 0.toByte())
            Arrays.fill(expected, 0.toByte())
            return false
        }
        var actual: ByteArray? = null
        return try {
            actual = hashStepUpPin(pin, salt, config.memoryKiB, config.iterations, config.parallelism, config.version)
            MessageDigest.isEqual(actual, expected)
        } catch (_: Exception) {
            false
        } finally {
            Arrays.fill(salt, 0.toByte())
            Arrays.fill(expected, 0.toByte())
            actual?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    fun decryptPayload(envelope: VaultEnvelope, dek: ByteArray): ByteArray = aesGcmDecrypt(
        dek,
        decodeB64(envelope.payload.ivB64),
        decodeB64(envelope.payload.ciphertextB64),
        payloadAad(envelope.version, envelope.kdf.saltB64),
    )

    fun updatePayload(envelope: VaultEnvelope, dek: ByteArray, plaintextPayload: ByteArray): VaultEnvelope {
        val (iv, ct) = aesGcmEncrypt(dek, plaintextPayload, payloadAad(envelope.version, envelope.kdf.saltB64))
        return envelope.copy(
            payload = EncryptedPayload(encodeB64(iv), encodeB64(ct)),
            updatedAt = Instant.now().toString(),
        )
    }

    fun wrapDekWithBiometricCipher(dek: ByteArray, cipher: Cipher, alias: String = BIO_KEY_ALIAS): WrappedSlot {
        require(isValidBioAlias(alias)) { "Invalid biometric key alias" }
        val iv = cipher.iv ?: throw IllegalStateException("Biometric cipher missing IV")
        require(iv.size == GCM_IV_BYTES) { "Invalid biometric GCM IV size" }
        cipher.updateAAD(biometricAad(alias))
        val wrapped = cipher.doFinal(dek)
        return WrappedSlot(encodeB64(iv), encodeB64(wrapped), alias)
    }

    fun unwrapDekWithBiometricCipher(slot: WrappedSlot, cipher: Cipher): ByteArray {
        val alias = slot.keyAlias ?: BIO_KEY_ALIAS
        require(isValidBioAlias(alias)) { "Invalid biometric key alias" }
        cipher.updateAAD(biometricAad(alias))
        return cipher.doFinal(decodeB64(slot.wrappedDekB64))
    }

    fun rotatePassphraseAndDek(
        newPassphrase: CharArray,
        plaintextPayload: ByteArray,
        kdf: KdfParams = defaultArgon2Kdf(),
    ): Pair<VaultEnvelope, ByteArray> = createEnvelope(newPassphrase, plaintextPayload, kdf)

    fun isEncryptedEnvelope(rawJson: String): Boolean = try {
        val trimmed = rawJson.trim()
        checkJsonDepth(trimmed)
        val obj = JSONObject(trimmed)
        obj.optString("format") == VAULT_FORMAT && obj.has("passwordSlot") && obj.has("payload")
    } catch (_: Exception) {
        false
    }

    fun encodeEnvelope(envelope: VaultEnvelope): JSONObject {
        val root = JSONObject()
        root.put("format", envelope.format)
        root.put("version", envelope.version)

        val kdf = JSONObject()
        kdf.put("algorithm", envelope.kdf.algorithm)
        kdf.put("saltB64", envelope.kdf.saltB64)
        kdf.put("memoryKiB", envelope.kdf.memoryKiB)
        kdf.put("iterations", envelope.kdf.iterations)
        kdf.put("parallelism", envelope.kdf.parallelism)
        root.put("kdf", kdf)

        val pw = JSONObject()
        pw.put("ivB64", envelope.passwordSlot.ivB64)
        pw.put("wrappedDekB64", envelope.passwordSlot.wrappedDekB64)
        root.put("passwordSlot", pw)

        envelope.biometricSlot?.let { bio ->
            val bObj = JSONObject()
            bObj.put("keyAlias", bio.keyAlias ?: BIO_KEY_ALIAS)
            bObj.put("ivB64", bio.ivB64)
            bObj.put("wrappedDekB64", bio.wrappedDekB64)
            root.put("biometricSlot", bObj)
        }

        val payload = JSONObject()
        payload.put("ivB64", envelope.payload.ivB64)
        payload.put("ciphertextB64", envelope.payload.ciphertextB64)
        root.put("payload", payload)

        root.put("updatedAt", envelope.updatedAt)
        return root
    }

    fun decodeEnvelope(rawJson: String): VaultEnvelope {
        val trimmed = rawJson.trim()
        checkJsonDepth(trimmed)
        val root = JSONObject(trimmed)
        val format = root.getString("format")
        require(format == VAULT_FORMAT) { "Unrecognized vault format: $format" }
        val version = root.getInt("version")
        require(version == VAULT_VERSION) { "Unsupported vault version: $version" }

        val kObj = root.getJSONObject("kdf")
        val kdf = KdfParams(
            algorithm = kObj.getString("algorithm"),
            saltB64 = kObj.getString("saltB64"),
            memoryKiB = kObj.optInt("memoryKiB", DEFAULT_ARGON2_MEMORY_KIB),
            iterations = kObj.getInt("iterations"),
            parallelism = kObj.optInt("parallelism", DEFAULT_ARGON2_PARALLELISM),
        )
        validateKdfParams(kdf)

        val pwObj = root.getJSONObject("passwordSlot")
        val pwIvB64 = pwObj.getString("ivB64")
        val pwWrappedB64 = pwObj.getString("wrappedDekB64")
        require(decodeB64(pwIvB64).size == GCM_IV_BYTES) { "Invalid password slot IV size" }
        require(decodeB64(pwWrappedB64).size == DEK_BYTES + 16) { "Invalid wrapped DEK size" }

        val bioSlot = root.optJSONObject("biometricSlot")?.let { bObj ->
            val alias = bObj.optString("keyAlias", BIO_KEY_ALIAS).ifBlank { BIO_KEY_ALIAS }
            require(isValidBioAlias(alias)) { "Unexpected biometric key alias" }
            val bioIvB64 = bObj.getString("ivB64")
            val bioWrappedB64 = bObj.getString("wrappedDekB64")
            require(decodeB64(bioIvB64).size == GCM_IV_BYTES) { "Invalid biometric slot IV size" }
            require(decodeB64(bioWrappedB64).size == DEK_BYTES + 16) { "Invalid biometric wrapped DEK size" }
            WrappedSlot(bioIvB64, bioWrappedB64, alias)
        }

        val pObj = root.getJSONObject("payload")
        val pIvB64 = pObj.getString("ivB64")
        val pCtB64 = pObj.getString("ciphertextB64")
        require(decodeB64(pIvB64).size == GCM_IV_BYTES) { "Invalid payload IV size" }
        require(decodeB64(pCtB64).size >= 16) { "Invalid payload ciphertext size" }

        return VaultEnvelope(
            format = format,
            version = version,
            kdf = kdf,
            passwordSlot = WrappedSlot(pwIvB64, pwWrappedB64),
            biometricSlot = bioSlot,
            payload = EncryptedPayload(pIvB64, pCtB64),
            updatedAt = if (root.isNull("updatedAt")) Instant.now().toString() else root.optString("updatedAt", Instant.now().toString()),
        )
    }

    private fun charsToUtf8(chars: CharArray): ByteArray {
        val cb = java.nio.CharBuffer.wrap(chars)
        val bb: ByteBuffer = StandardCharsets.UTF_8.encode(cb)
        return ByteArray(bb.remaining()).also { bb.get(it) }.also {
            if (bb.hasArray()) Arrays.fill(bb.array(), 0.toByte())
        }
    }
}
