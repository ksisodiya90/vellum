package dev.localvault.secure.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ClipboardBannerState(
    val active: Boolean = false,
    val label: String = "",
    val remainingSec: Int = 0,
    val totalSec: Int = 45,
)

data class ToastState(
    val id: Long = 0L,
    val title: String = "",
    val subtitle: String = "",
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val progressDurationMs: Long = 0L,
)

/**
 * Hardened clipboard controller (fixes M8):
 * - Tags copied secrets with EXTRA_IS_SENSITIVE (API 33+) AND a private marker extra.
 * - Uses getPrimaryClipDescription() before clearing so unrelated clips copied elsewhere are NOT wiped.
 * - Matches toast progress duration to actual toast visibility window.
 * - Supports generic action buttons (e.g., "Undo" delete or "Clear" clipboard).
 */
class VaultClipboardManager(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    private val markerKey = "dev.localvault.secure.CLIP_MARKER"

    private val _banner = MutableStateFlow(ClipboardBannerState())
    val banner: StateFlow<ClipboardBannerState> = _banner.asStateFlow()

    private val _toast = MutableStateFlow<ToastState?>(null)
    val toast: StateFlow<ToastState?> = _toast.asStateFlow()

    private var timerJob: Job? = null
    private var toastHideJob: Job? = null
    private var hasCopiedSecret = false
    private var activeMarkerId: String? = null
    private var toastCounter = 0L

    fun copy(text: String, label: String, autoClearEnabled: Boolean, timeoutSec: Int = 45) {
        if (text.isEmpty()) {
            showToast("Nothing to copy", "$label is empty", durationMs = 2200L)
            return
        }

        val marker = System.nanoTime().toString()
        val clip = ClipData.newPlainText("Vellum secret", text).apply {
            description.extras = PersistableBundle().apply {
                putString(markerKey, marker)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
        }

        val ok = runCatching { clipboard.setPrimaryClip(clip) }.isSuccess
        if (!ok) {
            showToast("Copy failed", "Content too large or clipboard unavailable", durationMs = 2800L)
            return
        }

        hasCopiedSecret = true
        activeMarkerId = marker
        timerJob?.cancel()

        if (autoClearEnabled) {
            val total = timeoutSec.coerceIn(15, 120)
            _banner.value = ClipboardBannerState(true, label, total, total)
            showToast(
                title = "Copied $label",
                subtitle = "Clears automatically in ${total}s",
                actionLabel = "Clear",
                onAction = { clearNow("cleared") },
                progressDurationMs = 3800L, // matches visible toast duration cleanly!
                durationMs = 3800L,
            )
            timerJob = scope.launch {
                for (sec in total - 1 downTo 1) {
                    delay(1000L)
                    _banner.value = _banner.value.copy(remainingSec = sec)
                }
                delay(1000L)
                clearNow(reason = "${total}s elapsed")
            }
        } else {
            _banner.value = ClipboardBannerState(false)
            showToast(
                title = "Copied $label",
                subtitle = "Auto-clear is off",
                actionLabel = "Clear",
                onAction = { clearNow("cleared") },
                durationMs = 2600L,
            )
        }
    }

    fun onAutoClearSettingChanged(enabled: Boolean) {
        if (!enabled) {
            timerJob?.cancel()
            timerJob = null
            hasCopiedSecret = false
            activeMarkerId = null
            _banner.value = ClipboardBannerState(false)
        }
    }

    fun onBackground(autoClearEnabled: Boolean) {
        if (autoClearEnabled && hasCopiedSecret) {
            clearNow(showFeedback = false)
        } else {
            dismissToast()
        }
    }

    fun clearNow(reason: String = "", showFeedback: Boolean = true, force: Boolean = false) {
        timerJob?.cancel()
        timerJob = null
        val owned = force || isStillOurClip()
        if (owned) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    clipboard.clearPrimaryClip()
                } else {
                    clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
                }
            } catch (_: Exception) {
                runCatching { clipboard.setPrimaryClip(ClipData.newPlainText("", "")) }
            }
        }
        hasCopiedSecret = false
        activeMarkerId = null
        _banner.value = ClipboardBannerState(false)
        if (showFeedback && owned) {
            showToast("Clipboard cleared", reason, durationMs = 2200L)
        } else if (!showFeedback) {
            dismissToast()
        }
    }

    private fun isStillOurClip(): Boolean {
        val marker = activeMarkerId ?: return false
        return runCatching {
            val desc = clipboard.primaryClipDescription ?: return false
            val clipMarker = desc.extras?.getString(markerKey)
            clipMarker == marker
        }.getOrDefault(false)
    }

    @Synchronized
    fun dismissToast() {
        toastHideJob?.cancel()
        toastHideJob = null
        _toast.value = null
    }

    @Synchronized
    fun showToast(
        title: String,
        subtitle: String = "",
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
        progressDurationMs: Long = 0L,
        durationMs: Long = 2800L,
    ) {
        toastHideJob?.cancel()
        toastCounter += 1
        val nextId = toastCounter
        _toast.value = ToastState(nextId, title, subtitle, actionLabel, onAction, progressDurationMs)
        toastHideJob = scope.launch {
            delay(durationMs)
            synchronized(this@VaultClipboardManager) {
                if (_toast.value?.id == nextId) {
                    _toast.value = null
                }
            }
        }
    }
}
