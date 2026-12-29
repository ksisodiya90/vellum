package dev.localvault.secure.crypto

import java.nio.ByteBuffer
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

data class TotpConfig(
    val secretBase32: String,
    val algorithm: String = "HmacSHA1", // HmacSHA1 | HmacSHA256 | HmacSHA512
    val digits: Int = 6,
    val periodSec: Int = 30,
) {
    override fun toString(): String = "TotpConfig(alg=$algorithm, digits=$digits, period=$periodSec, <redacted>)"
}

data class TotpCode(
    val code: String,
    val remainingSec: Int,
    val periodSec: Int,
) {
    override fun toString(): String = "TotpCode(<redacted>, rem=${remainingSec}s)"
}

data class OtpAuthMetadata(
    val config: TotpConfig,
    val issuer: String = "",
    val account: String = "",
) {
    override fun toString(): String = "OtpAuthMetadata(hasIssuer=${issuer.isNotBlank()}, hasAccount=${account.isNotBlank()}, cfg=$config)"
}

enum class OtpAuthParseError {
    EMPTY,
    INVALID_FORMAT,
    HOTP_UNSUPPORTED,
    MIGRATION_UNSUPPORTED,
    INVALID_SECRET,
    INVALID_PARAMS,
}

sealed interface OtpAuthParseResult {
    data class Valid(val metadata: OtpAuthMetadata) : OtpAuthParseResult
    data class Invalid(val error: OtpAuthParseError, val message: String) : OtpAuthParseResult
}

/**
 * Pure RFC 6238 / RFC 4226 TOTP generator with zero external dependencies and zero network calls.
 * Follows Google Authenticator Key URI Format & draft-andesco-otpauth-uri-01 conventions:
 * - Accepts strict `otpauth://totp/<label>?secret=...` URIs (with optional issuer, algorithm, digits, period).
 * - Accepts raw RFC 4648 Base32 secrets (>= 10 bytes / 80 bits; spaces, hyphens & '=' padding tolerated).
 * - Explicitly classifies `otpauth://hotp/` and `otpauth-migration://` URIs instead of failing generically.
 */
object TotpGenerator {
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val MIN_SECRET_BYTES = 10 // 80 bits minimum per RFC 4226

    fun parse(rawInput: String): TotpConfig? = parseOtpAuthMetadata(rawInput)?.config

    fun parseOtpAuthMetadata(rawInput: String): OtpAuthMetadata? =
        (parseOtpAuthDetailed(rawInput) as? OtpAuthParseResult.Valid)?.metadata

    fun parseOtpAuthDetailed(rawInput: String): OtpAuthParseResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return OtpAuthParseResult.Invalid(OtpAuthParseError.EMPTY, "Empty setup key or QR code.")
        }
        if (trimmed.length > 2048) {
            return OtpAuthParseResult.Invalid(OtpAuthParseError.INVALID_FORMAT, "QR payload is too long.")
        }

        if (trimmed.startsWith("otpauth-migration://", ignoreCase = true)) {
            return OtpAuthParseResult.Invalid(
                OtpAuthParseError.MIGRATION_UNSUPPORTED,
                "This is a batch account-transfer QR (otpauth-migration://). Scan each website's individual setup QR instead.",
            )
        }

        if (trimmed.contains("://")) {
            if (!trimmed.startsWith("otpauth://", ignoreCase = true)) {
                return OtpAuthParseResult.Invalid(
                    OtpAuthParseError.INVALID_FORMAT,
                    "Not a 2FA setup QR code (expected otpauth://totp/…).",
                )
            }
            return parseOtpAuthUri(trimmed)
        }

        val cleaned = cleanBase32(trimmed)
        if (cleaned.isEmpty()) {
            return OtpAuthParseResult.Invalid(OtpAuthParseError.INVALID_SECRET, "Setup key is not valid Base32.")
        }
        val decoded = decodeBase32(cleaned)
        val ok = decoded.size >= MIN_SECRET_BYTES
        decoded.fill(0)
        return if (ok) {
            OtpAuthParseResult.Valid(OtpAuthMetadata(config = TotpConfig(cleaned)))
        } else {
            OtpAuthParseResult.Invalid(
                OtpAuthParseError.INVALID_SECRET,
                "Base32 setup key is invalid or too short (needs at least 10 bytes / 16 Base32 characters).",
            )
        }
    }

    private fun parseOtpAuthUri(trimmed: String): OtpAuthParseResult {
        val afterScheme = trimmed.substring("otpauth://".length)
        val qIdx = afterScheme.indexOf('?')
        val authorityAndPath = if (qIdx >= 0) afterScheme.substring(0, qIdx) else afterScheme
        val rawQuery = if (qIdx >= 0) afterScheme.substring(qIdx + 1) else ""
        // Strip optional URI fragment (defensive, shouldn't appear in standard otpauth URIs).
        val cleanQuery = rawQuery.substringBefore('#')

        val slashIdx = authorityAndPath.indexOf('/')
        val otpType = (if (slashIdx >= 0) authorityAndPath.substring(0, slashIdx) else authorityAndPath)
            .lowercase(Locale.ROOT)
        val rawLabel = if (slashIdx >= 0) authorityAndPath.substring(slashIdx + 1).trimStart('/') else ""

        if (otpType == "hotp") {
            return OtpAuthParseResult.Invalid(
                OtpAuthParseError.HOTP_UNSUPPORTED,
                "Counter-based (HOTP) 2FA codes aren't supported yet — only time-based (TOTP).",
            )
        }
        if (otpType != "totp") {
            return OtpAuthParseResult.Invalid(
                OtpAuthParseError.INVALID_FORMAT,
                "Unsupported otpauth type (expected otpauth://totp/…).",
            )
        }
        if (cleanQuery.isBlank()) {
            return OtpAuthParseResult.Invalid(
                OtpAuthParseError.INVALID_PARAMS,
                "2FA QR code is missing required secret parameter.",
            )
        }

        return try {
            val params = LinkedHashMap<String, String>()
            for (part in cleanQuery.split('&')) {
                if (part.isEmpty()) continue
                val eq = part.indexOf('=')
                if (eq <= 0) {
                    return OtpAuthParseResult.Invalid(OtpAuthParseError.INVALID_PARAMS, "Malformed 2FA query parameter.")
                }
                val k = part.substring(0, eq).lowercase(Locale.ROOT)
                if (k in params) {
                    return OtpAuthParseResult.Invalid(OtpAuthParseError.INVALID_PARAMS, "Duplicate '$k' parameter rejected.")
                }
                // Decode percent-encoding safely while allowing literal spaces in real-world issuer names.
                val rawVal = part.substring(eq + 1)
                params[k] = java.net.URLDecoder.decode(rawVal, "UTF-8")
            }

            val secretRaw = params["secret"]
                ?: return OtpAuthParseResult.Invalid(OtpAuthParseError.INVALID_SECRET, "2FA QR code has no secret key.")
            val secret = cleanBase32(secretRaw)
            val decoded = decodeBase32(secret)
            val okSecret = decoded.size >= MIN_SECRET_BYTES
            decoded.fill(0)
            if (!okSecret) {
                return OtpAuthParseResult.Invalid(
                    OtpAuthParseError.INVALID_SECRET,
                    "2FA secret key is invalid or shorter than 80 bits.",
                )
            }

            val algoRaw = params["algorithm"]?.trim()?.uppercase(Locale.ROOT)
            val algo = when (algoRaw) {
                null, "", "SHA1" -> "HmacSHA1"
                "SHA256" -> "HmacSHA256"
                "SHA512" -> "HmacSHA512"
                else -> return OtpAuthParseResult.Invalid(
                    OtpAuthParseError.INVALID_PARAMS,
                    "Unsupported TOTP algorithm '$algoRaw' (expected SHA1, SHA256, or SHA512).",
                )
            }

            val digitsRaw = params["digits"]?.trim()
            val digits = if (digitsRaw.isNullOrEmpty()) 6 else digitsRaw.toIntOrNull()?.takeIf { it == 6 || it == 8 }
                ?: return OtpAuthParseResult.Invalid(
                    OtpAuthParseError.INVALID_PARAMS,
                    "Unsupported digit count '$digitsRaw' (expected 6 or 8).",
                )

            val periodRaw = params["period"]?.trim()
            val period = if (periodRaw.isNullOrEmpty()) 30 else periodRaw.toIntOrNull()?.takeIf { it in 10..120 }
                ?: return OtpAuthParseResult.Invalid(
                    OtpAuthParseError.INVALID_PARAMS,
                    "Unsupported period '${periodRaw}s' (expected 10–120 seconds).",
                )

            // Per Key URI Format: preserve literal '+' inside email addresses in URI path before URL decoding.
            val decodedLabel = if (rawLabel.isNotEmpty()) {
                java.net.URLDecoder.decode(rawLabel.replace("+", "%2B"), "UTF-8").trim()
            } else ""
            val colonIdx = decodedLabel.indexOf(':')
            val pathIssuer = if (colonIdx >= 0) decodedLabel.substring(0, colonIdx).trim() else ""
            val account = (if (colonIdx >= 0) decodedLabel.substring(colonIdx + 1) else decodedLabel).trim().take(120)
            val paramIssuer = params["issuer"]?.trim().orEmpty()
            val issuer = paramIssuer.ifBlank { pathIssuer }.take(80)

            OtpAuthParseResult.Valid(
                OtpAuthMetadata(
                    config = TotpConfig(secret, algo, digits, period),
                    issuer = issuer,
                    account = account,
                ),
            )
        } catch (_: Exception) {
            OtpAuthParseResult.Invalid(OtpAuthParseError.INVALID_FORMAT, "Could not parse 2FA QR URI.")
        }
    }

    fun generate(rawInput: String, epochSeconds: Long = System.currentTimeMillis() / 1000L): TotpCode? {
        val cfg = parse(rawInput) ?: return null
        return runCatching { generateForConfig(cfg, epochSeconds) }.getOrNull()
    }

    fun generateForConfig(cfg: TotpConfig, epochSeconds: Long = System.currentTimeMillis() / 1000L): TotpCode {
        require(cfg.periodSec in 10..120) { "Invalid TOTP period" }
        require(cfg.digits == 6 || cfg.digits == 8) { "Invalid TOTP digits" }
        require(cfg.algorithm in setOf("HmacSHA1", "HmacSHA256", "HmacSHA512")) { "Unsupported TOTP algorithm" }
        val keyBytes = decodeBase32(cfg.secretBase32)
        require(keyBytes.size >= MIN_SECRET_BYTES) { "TOTP secret too short" }
        var hmac: ByteArray? = null
        try {
            val counter = Math.floorDiv(epochSeconds, cfg.periodSec.toLong())
            val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()

            val mac = Mac.getInstance(cfg.algorithm)
            mac.init(SecretKeySpec(keyBytes, cfg.algorithm))
            hmac = mac.doFinal(counterBytes)

            val offset = hmac[hmac.size - 1].toInt() and 0x0F
            val binary =
                ((hmac[offset].toInt() and 0x7F) shl 24) or
                    ((hmac[offset + 1].toInt() and 0xFF) shl 16) or
                    ((hmac[offset + 2].toInt() and 0xFF) shl 8) or
                    (hmac[offset + 3].toInt() and 0xFF)

            val mod = 10.0.pow(cfg.digits.toDouble()).toInt()
            val otp = (binary % mod).toString().padStart(cfg.digits, '0')
            val rem = (cfg.periodSec - Math.floorMod(epochSeconds, cfg.periodSec.toLong())).toInt()
            return TotpCode(otp, rem, cfg.periodSec)
        } finally {
            keyBytes.fill(0)
            hmac?.fill(0)
        }
    }

    fun formatCode(code: String): String = when (code.length) {
        6 -> "${code.substring(0, 3)} ${code.substring(3, 6)}"
        8 -> "${code.substring(0, 4)} ${code.substring(4, 8)}"
        else -> code
    }

    private fun cleanBase32(raw: String): String =
        raw.uppercase(Locale.ROOT).filter { !it.isWhitespace() && it != '-' }.trimEnd('=')

    private fun decodeBase32(clean: String): ByteArray {
        var buffer = 0
        var bitsLeft = 0
        val out = ArrayList<Byte>((clean.length * 5) / 8)
        for (c in clean) {
            val valIdx = BASE32_ALPHABET.indexOf(c)
            if (valIdx < 0) return ByteArray(0)
            buffer = (buffer shl 5) or valIdx
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                out.add(((buffer shr bitsLeft) and 0xFF).toByte())
            }
        }
        return out.toByteArray()
    }
}
