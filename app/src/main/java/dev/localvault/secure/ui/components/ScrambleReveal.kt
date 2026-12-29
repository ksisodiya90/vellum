package dev.localvault.secure.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import dev.localvault.secure.ui.theme.ExpressiveMotion
import kotlinx.coroutines.delay

/** Character pools used while scrambling numbers or passwords before locking into the real text. */
enum class ScrambleCharset(val chars: String) {
    DIGITS("0123456789"),
    PASSWORD("ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz0123456789!@#$%&*?"),
}

/**
 * Pure JVM-testable scramble-reveal frame generator.
 * - Preserves whitespace verbatim so card groups (`4532  8910  ...`) and spaced PINs never jitter width.
 * - Always preserves exact string length (`result.length == target.length`), keeping `OffsetMapping.Identity` safe.
 * - Uses only an ephemeral non-secret seed; never logs or persists secret values.
 */
object ScrambleRevealLogic {
    fun scrambleFrame(
        target: String,
        progress: Float,
        frame: Int,
        charset: ScrambleCharset,
        seed: Int = 0,
    ): String {
        if (target.isEmpty() || progress >= 1f) return target
        val p = progress.coerceIn(0f, 1f)
        // Count atomic grapheme-like units (keeping valid UTF-16 surrogate pairs intact).
        var totalUnits = 0
        var idx = 0
        while (idx < target.length) {
            val ch = target[idx]
            val isPair = Character.isHighSurrogate(ch) && idx + 1 < target.length && Character.isLowSurrogate(target[idx + 1])
            if (!ch.isWhitespace()) totalUnits += 1
            idx += if (isPair) 2 else 1
        }
        if (totalUnits == 0) return target
        val lockedCount = (p * totalUnits).toInt().coerceIn(0, totalUnits)
        val pool = charset.chars
        val out = CharArray(target.length)
        var unitIdx = 0
        idx = 0
        while (idx < target.length) {
            val ch = target[idx]
            val isPair = Character.isHighSurrogate(ch) && idx + 1 < target.length && Character.isLowSurrogate(target[idx + 1])
            if (ch.isWhitespace()) {
                out[idx] = ch
                idx += 1
            } else if (isPair) {
                if (unitIdx < lockedCount) {
                    out[idx] = ch
                    out[idx + 1] = target[idx + 1]
                } else {
                    val h1 = mixHash(seed xor (idx * 0x9E3779B9.toInt()) xor (frame * 0x85EBCA6B.toInt()))
                    val h2 = mixHash(h1 xor 0x517CC1B7)
                    out[idx] = pool[(h1 and 0x7FFFFFFF) % pool.length]
                    out[idx + 1] = pool[(h2 and 0x7FFFFFFF) % pool.length]
                }
                unitIdx += 1
                idx += 2
            } else {
                if (unitIdx < lockedCount) {
                    out[idx] = ch
                } else {
                    val h = mixHash(seed xor (idx * 0x9E3779B9.toInt()) xor (frame * 0x85EBCA6B.toInt()))
                    out[idx] = pool[(h and 0x7FFFFFFF) % pool.length]
                }
                unitIdx += 1
                idx += 1
            }
        }
        return String(out)
    }

    private fun mixHash(x: Int): Int {
        var z = x + 0x9E3779B9.toInt()
        z = (z xor (z ushr 16)) * 0x85EBCA6B.toInt()
        z = (z xor (z ushr 13)) * 0xC2B2AE35.toInt()
        return z xor (z ushr 16)
    }
}

private class ScrambleVisualTransformation(
    private val progress: Float,
    private val frame: Int,
    private val seed: Int,
    private val charset: ScrambleCharset,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val scrambled = ScrambleRevealLogic.scrambleFrame(
            target = text.text,
            progress = progress,
            frame = frame,
            charset = charset,
            seed = seed,
        )
        return TransformedText(AnnotatedString(scrambled), OffsetMapping.Identity)
    }
}

/**
 * Returns the display string for a revealed secret:
 * - When `revealed == false`, snaps immediately to `maskedText` (zero hide delay).
 * - When `revealed == true`, decodes left-to-right via scramble frames and locks onto `target`.
 * - Respects Android Reduced Motion (`ANIMATOR_DURATION_SCALE == 0`).
 */
@Composable
fun rememberScrambleText(
    target: String,
    revealed: Boolean,
    maskedText: String,
    charset: ScrambleCharset,
    durationMs: Int = 360,
    triggerKey: Any? = revealed,
    scrambleOnFirstMount: Boolean = true,
): String {
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }
    var display by remember {
        mutableStateOf(
            when {
                !revealed -> maskedText
                reducedMotion || !scrambleOnFirstMount -> target
                else -> ScrambleRevealLogic.scrambleFrame(target, 0f, 0, charset, System.nanoTime().toInt())
            }
        )
    }
    var hasMounted by remember { mutableStateOf(false) }

    LaunchedEffect(revealed, target, triggerKey) {
        val isFirst = !hasMounted
        hasMounted = true
        if (!revealed) {
            display = maskedText
            return@LaunchedEffect
        }
        if (reducedMotion || target.isEmpty() || (isFirst && !scrambleOnFirstMount)) {
            display = target
            return@LaunchedEffect
        }
        val seed = System.nanoTime().toInt()
        val stepMs = 30L
        val totalFrames = (durationMs / stepMs.toInt()).coerceAtLeast(6)
        for (frame in 0 until totalFrames) {
            val p = frame.toFloat() / totalFrames.toFloat()
            display = ScrambleRevealLogic.scrambleFrame(target, p, frame, charset, seed)
            delay(stepMs)
        }
        display = target
    }

    return if (!revealed) maskedText else display
}

/**
 * VisualTransformation for password/CVV/PIN `OutlinedTextField`s that runs a crisp scramble-reveal
 * strictly on the transition from hidden -> shown, then settles to `VisualTransformation.None`
 * so typing, cursor placement, and selection behave completely normally.
 */
@Composable
fun rememberSecretFieldTransformation(
    revealed: Boolean,
    charset: ScrambleCharset,
    durationMs: Int = 320,
    triggerKey: Any? = revealed,
    scrambleOnFirstMount: Boolean = false,
): VisualTransformation {
    val context = LocalContext.current
    val reducedMotion = remember(context) { ExpressiveMotion.isReducedMotion(context) }
    var progress by remember { mutableFloatStateOf(if (revealed) 1f else 0f) }
    var frame by remember { mutableIntStateOf(0) }
    var seed by remember { mutableIntStateOf(System.nanoTime().toInt()) }
    var animating by remember { mutableStateOf(false) }
    var wasRevealed by remember { mutableStateOf(revealed) }
    var hasMounted by remember { mutableStateOf(false) }

    LaunchedEffect(revealed, triggerKey) {
        val isFirst = !hasMounted
        hasMounted = true
        val becameRevealed = revealed && !wasRevealed
        wasRevealed = revealed

        if (!revealed) {
            animating = false
            progress = 0f
            return@LaunchedEffect
        }
        if (reducedMotion || (isFirst && !scrambleOnFirstMount) || (!becameRevealed && !isFirst)) {
            animating = false
            progress = 1f
            return@LaunchedEffect
        }

        seed = System.nanoTime().toInt()
        animating = true
        val stepMs = 30L
        val totalFrames = (durationMs / stepMs.toInt()).coerceAtLeast(6)
        for (f in 0 until totalFrames) {
            frame = f
            progress = f.toFloat() / totalFrames.toFloat()
            delay(stepMs)
        }
        progress = 1f
        animating = false
    }

    return when {
        !revealed -> PasswordVisualTransformation()
        animating && progress < 1f -> ScrambleVisualTransformation(progress, frame, seed, charset)
        else -> VisualTransformation.None
    }
}
