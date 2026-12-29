package dev.localvault.secure.autofill

import android.os.SystemClock
import dev.localvault.secure.model.VaultItem
import kotlinx.coroutines.sync.Mutex
import java.security.SecureRandom
import java.util.Arrays
import java.util.concurrent.atomic.AtomicLong

/**
 * Process-wide coordination locks shared between MainActivity/VaultViewModel and AutofillAuthActivity
 * so concurrent writes, rotations, failure lockouts, and wipes never race or clobber each other (H3).
 */
object VaultCoordination {
    val vaultMutex = Mutex()
    val prefsMutex = Mutex()
}

/**
 * In-memory one-shot buffer for `onSaveRequest` payloads so passwords and credit card
 * numbers NEVER cross Binder inside `PendingIntent` extras or touch disk unencrypted.
 */
object AutofillSaveBuffer {
    private const val TTL_MS = 120_000L
    private const val MAX_ENTRIES = 8
    private val rng = SecureRandom()
    internal var clockMs: () -> Long = { SystemClock.elapsedRealtime() }

    data class PendingSave(
        val item: VaultItem,
        val origin: AutofillOrigin,
        val createdAtElapsedMs: Long,
    )

    private val entries = LinkedHashMap<String, PendingSave>()

    @Synchronized
    fun put(item: VaultItem, origin: AutofillOrigin): String {
        pruneExpired()
        // Keep buffer bounded to avoid unbounded memory growth from repeated save prompts.
        while (entries.size >= MAX_ENTRIES) {
            val oldest = entries.keys.firstOrNull() ?: break
            entries.remove(oldest)
        }
        val bytes = ByteArray(16).also { rng.nextBytes(it) }
        val token = bytes.joinToString("") { "%02x".format(it) }
        Arrays.fill(bytes, 0.toByte())
        entries[token] = PendingSave(item, origin, clockMs())
        return token
    }

    @Synchronized
    fun peek(token: String?): PendingSave? {
        pruneExpired()
        if (token.isNullOrBlank()) return null
        return entries[token]
    }

    @Synchronized
    fun consume(token: String?): PendingSave? {
        pruneExpired()
        if (token.isNullOrBlank()) return null
        return entries.remove(token)
    }

    @Synchronized
    fun clearAll() {
        entries.clear()
    }

    @Synchronized
    private fun pruneExpired() {
        val now = clockMs()
        val it = entries.entries.iterator()
        while (it.hasNext()) {
            if (now - it.next().value.createdAtElapsedMs > TTL_MS) {
                it.remove()
            }
        }
    }
}

/** Coordinates disk vault mutations between MainActivity/VaultViewModel and AutofillAuthActivity. */
object VaultEnvelopeRevision {
    private val version = AtomicLong(0L)
    fun current(): Long = version.get()
    fun bump(): Long = version.incrementAndGet()
}
