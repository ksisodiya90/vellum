package dev.localvault.secure

import dev.localvault.secure.ui.components.ScrambleCharset
import dev.localvault.secure.ui.components.ScrambleRevealLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrambleRevealTest {

    @Test
    fun completedProgressReturnsExactTargetForDigitsAndPasswords() {
        val card = "4532  8910  2345  6789"
        val pass = "V3llum!Str0ng#Pass_2026"
        assertEquals(card, ScrambleRevealLogic.scrambleFrame(card, 1f, 10, ScrambleCharset.DIGITS, seed = 42))
        assertEquals(pass, ScrambleRevealLogic.scrambleFrame(pass, 1.5f, 10, ScrambleCharset.PASSWORD, seed = 99))
        assertEquals("", ScrambleRevealLogic.scrambleFrame("", 0f, 0, ScrambleCharset.PASSWORD))
    }

    @Test
    fun preservesLengthWhitespaceAndCharsetAtIntermediateFrames() {
        val card = "4532  8910  2345  6789"
        val f0 = ScrambleRevealLogic.scrambleFrame(card, 0f, 1, ScrambleCharset.DIGITS, seed = 7)
        assertEquals(card.length, f0.length)
        for (i in card.indices) {
            if (card[i].isWhitespace()) {
                assertEquals(card[i], f0[i])
            } else {
                assertTrue("Expected digit at $i, got ${f0[i]}", f0[i] in ScrambleCharset.DIGITS.chars)
            }
        }

        val pin = "4 8 2 9 1 0"
        val fMid = ScrambleRevealLogic.scrambleFrame(pin, 0.5f, 3, ScrambleCharset.DIGITS, seed = 13)
        assertEquals(pin.length, fMid.length)
        // First 3 non-whitespace digits ("4", "8", "2") are locked at 50% progress.
        assertEquals('4', fMid[0])
        assertEquals(' ', fMid[1])
        assertEquals('8', fMid[2])
        assertEquals(' ', fMid[3])
        assertEquals('2', fMid[4])
        assertEquals(' ', fMid[5])
        assertTrue(fMid[6] in '0'..'9')
        assertTrue(fMid[8] in '0'..'9')
        assertTrue(fMid[10] in '0'..'9')
    }

    @Test
    fun passwordCharsetProducesOnlyAllowedPoolGlyphsAndLocksLeftToRight() {
        val secret = "Xy9!Ab3#Mn"
        val half = ScrambleRevealLogic.scrambleFrame(secret, 0.5f, 5, ScrambleCharset.PASSWORD, seed = 1234)
        assertEquals(secret.length, half.length)
        assertEquals(secret.substring(0, 5), half.substring(0, 5))
        for (i in 5 until secret.length) {
            assertTrue("Unexpected char ${half[i]}", half[i] in ScrambleCharset.PASSWORD.chars)
        }
    }

    @Test
    fun surrogatePairEmojiDoesNotSplitOrCorruptLength() {
        val secret = "ab\uD83D\uDD11cd" // ab🔑cd (length 6 UTF-16 units, 5 code points)
        val mid = ScrambleRevealLogic.scrambleFrame(secret, 0.5f, 3, ScrambleCharset.PASSWORD, seed = 21)
        assertEquals(secret.length, mid.length)
        // Ensure zero lone surrogates exist in any intermediate frame
        for (i in mid.indices) {
            val ch = mid[i]
            if (Character.isHighSurrogate(ch)) {
                assertTrue("Lone high surrogate at $i", i + 1 < mid.length && Character.isLowSurrogate(mid[i + 1]))
            } else if (Character.isLowSurrogate(ch)) {
                assertTrue("Lone low surrogate at $i", i > 0 && Character.isHighSurrogate(mid[i - 1]))
            }
        }
        assertEquals(secret, ScrambleRevealLogic.scrambleFrame(secret, 1f, 3, ScrambleCharset.PASSWORD, seed = 21))
    }
}
