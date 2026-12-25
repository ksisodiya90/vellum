package dev.localvault.secure.crypto

import java.net.URI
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
)

data class TotpCode(
    val code: String,
    val remainingSec: Int,
    val periodSec: Int,
)

/**
 * Pure RFC 6238 / RFC 4226 TOTP generator with zero external dependencies and zero network calls.
 * Accepts either a raw Base32 secret or a full `otpauth://totp/...` URI.
 */
object TotpGenerator {
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun parse(rawInput: String): TotpConfig? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        if (trimmed.startsWith("otpauth://", ignoreCase = true)) {
            return runCatching {
                val uri = URI(trimmed)
                if (!uri.host.equals("totp", ignoreCase = true)) return null
                val query = uri.rawQuery ?: return null
                val params = query.split('&').mapNotNull { part ->
                    val eq = part.indexOf('=')
                    if (eq <= 0) null
                    else part.substring(0, eq).lowercase(Locale.ROOT) to
                        java.net.URLDecoder.decode(part.substring(eq + 1), "UTF-8")
                }.toMap()
                val secret = cleanBase32(params["secret"] ?: return null)
                if (decodeBase32(secret).isEmpty()) return null
                val algo = when (params["algorithm"]?.uppercase(Locale.ROOT)) {
                    "SHA256" -> "HmacSHA256"
                    "SHA512" -> "HmacSHA512"
                    else -> "HmacSHA1"
                }
                val digits = params["digits"]?.toIntOrNull()?.takeIf { it in 6..8 } ?: 6
                val period = params["period"]?.toIntOrNull()?.takeIf { it in 10..120 } ?: 30
                TotpConfig(secret, algo, digits, period)
            }.getOrNull()
        }

        val cleaned = cleanBase32(trimmed)
        if (cleaned.length < 8) return null
        return if (decodeBase32(cleaned).isNotEmpty()) TotpConfig(cleaned) else null
    }

    fun generate(rawInput: String, epochSeconds: Long = System.currentTimeMillis() / 1000L): TotpCode? {
        val cfg = parse(rawInput) ?: return null
        return generateForConfig(cfg, epochSeconds)
    }

    fun generateForConfig(cfg: TotpConfig, epochSeconds: Long = System.currentTimeMillis() / 1000L): TotpCode {
        val keyBytes = decodeBase32(cfg.secretBase32)
        val counter = Math.floorDiv(epochSeconds, cfg.periodSec.toLong())
        val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()

        val mac = Mac.getInstance(cfg.algorithm)
        mac.init(SecretKeySpec(keyBytes, cfg.algorithm))
        val hmac = mac.doFinal(counterBytes)

        val offset = hmac[hmac.size - 1].toInt() and 0x0F
        val binary =
            ((hmac[offset].toInt() and 0x7F) shl 24) or
                ((hmac[offset + 1].toInt() and 0xFF) shl 16) or
                ((hmac[offset + 2].toInt() and 0xFF) shl 8) or
                (hmac[offset + 3].toInt() and 0xFF)

        val mod = 10.0.pow(cfg.digits.toDouble()).toInt()
        val otp = (binary % mod).toString().padStart(cfg.digits, '0')
        val rem = (cfg.periodSec - Math.floorMod(epochSeconds, cfg.periodSec.toLong())).toInt()
        keyBytes.fill(0)
        return TotpCode(otp, rem, cfg.periodSec)
    }

    fun formatCode(code: String): String =
        if (code.length == 6) "${code.substring(0, 3)} ${code.substring(3, 6)}" else code

    private fun cleanBase32(raw: String): String =
        raw.uppercase(Locale.ROOT).filter { it != ' ' && it != '-' && it != '=' }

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
