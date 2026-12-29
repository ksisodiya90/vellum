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
 * Hardened clipboard controller:
 * - Synchronized state transitions and timer marker verification.
 * - Neutral empty clip label so observers cannot fingerprint Vellum as clip origin.
 * - Tags copied secrets with EXTRA_IS_SENSITIVE (API 33+) AND private marker extra.
 * - Handles Android 10+ background null primaryClipDescription via pendingClear retry on foreground.
 * - Clears any live secret clip if user disables auto-clear.
 */
class VaultClipboardManager(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val clipboard = context.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    private val markerKey = "dev.localvault.secure.CLIP_MARKER"

    companion object {
        @Volatile
        private var instance: VaultClipboardManager? = null

        fun shared(context: Context): VaultClipboardManager =
            instance ?: synchronized(this) {
                instance ?: VaultClipboardManager(
                    context = context.applicationContext,
                    scope = kotlinx.coroutines.CoroutineScope(
                        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate
                    ),
                ).also { instance = it }
            }
    }

    private val _banner = MutableStateFlow(ClipboardBannerState())
    val banner: StateFlow<ClipboardBannerState> = _banner.asStateFlow()

    private val _toast = MutableStateFlow<ToastState?>(null)
    val toast: StateFlow<ToastState?> = _toast.asStateFlow()

    private var timerJob: Job? = null
    private var toastHideJob: Job? = null
    private var hasCopiedSecret = false
    private var activeMarkerId: String? = null
    private var pendingClear = false
    private var toastCounter = 0L

    private enum class ClipOwnership { OURS, OTHER, UNKNOWN }

    fun copy(text: String, label: String, autoClearEnabled: Boolean, timeoutSec: Int = 45) {
        if (text.isEmpty()) {
            showToast("Nothing to copy", "$label is empty", durationMs = 2200L)
            return
        }

        val marker = java.util.UUID.randomUUID().toString()
        // Neutral label avoids leaking secret origin app name to clipboard listeners/keyboards.
        val clip = ClipData.newPlainText("", text).apply {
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

        synchronized(this) {
            hasCopiedSecret = true
            activeMarkerId = marker
            pendingClear = false
            timerJob?.cancel()
            timerJob = null
        }

        if (autoClearEnabled) {
            val total = timeoutSec.coerceIn(15, 120)
            _banner.value = ClipboardBannerState(true, label, total, total)
            showToast(
                title = "Copied $label",
                subtitle = "Clears automatically in ${total}s",
                actionLabel = "Clear",
                onAction = { clearNow("cleared") },
                progressDurationMs = 3800L,
                durationMs = 3800L,
            )
            val job = scope.launch {
                for (sec in total - 1 downTo 1) {
                    delay(1000L)
                    synchronized(this@VaultClipboardManager) {
                        if (activeMarkerId != marker) return@launch
                    }
                    _banner.value = _banner.value.copy(remainingSec = sec)
                }
                delay(1000L)
                clearNow(reason = "${total}s elapsed", expectedMarker = marker)
            }
            synchronized(this) {
                if (activeMarkerId == marker) timerJob = job else job.cancel()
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
            val shouldClear = synchronized(this) { hasCopiedSecret }
            if (shouldClear) {
                clearNow(reason = "auto-clear turned off", showFeedback = false)
            } else {
                synchronized(this) {
                    timerJob?.cancel()
                    timerJob = null
                    pendingClear = false
                }
                _banner.value = ClipboardBannerState(false)
            }
        }
    }

    fun onBackground(autoClearEnabled: Boolean) {
        val hasSecret = synchronized(this) { hasCopiedSecret }
        if (autoClearEnabled && hasSecret) {
            clearNow(showFeedback = false)
        } else {
            dismissToast()
        }
    }

    fun onForeground() {
        val needsRetry = synchronized(this) { pendingClear && hasCopiedSecret }
        if (needsRetry) {
            clearNow(reason = "cleared on return", showFeedback = false)
        }
    }

    fun clearNow(
        reason: String = "",
        showFeedback: Boolean = true,
        force: Boolean = false,
        expectedMarker: String? = null,
    ) {
        val markerSnapshot = synchronized(this) {
            if (expectedMarker != null && activeMarkerId != expectedMarker) return
            timerJob?.cancel()
            timerJob = null
            activeMarkerId
        }

        val ownership = if (force) ClipOwnership.OURS else checkClipOwnership(markerSnapshot)
        when (ownership) {
            ClipOwnership.OURS -> {
                performClear()
                synchronized(this) {
                    if (activeMarkerId == markerSnapshot || force) {
                        hasCopiedSecret = false
                        activeMarkerId = null
                        pendingClear = false
                    }
                }
                _banner.value = ClipboardBannerState(false)
                if (showFeedback) {
                    showToast("Clipboard cleared", reason, durationMs = 2200L)
                } else {
                    dismissToast()
                }
            }
            ClipOwnership.OTHER -> {
                // Another app already replaced the clipboard; clear tracking without wiping their clip.
                synchronized(this) {
                    if (activeMarkerId == markerSnapshot) {
                        hasCopiedSecret = false
                        activeMarkerId = null
                        pendingClear = false
                    }
                }
                _banner.value = ClipboardBannerState(false)
                if (!showFeedback) dismissToast()
            }
            ClipOwnership.UNKNOWN -> {
                // Android 10+ hides primaryClipDescription in background. Preserve marker & retry on foreground.
                synchronized(this) {
                    if (activeMarkerId == markerSnapshot) {
                        pendingClear = true
                    }
                }
                _banner.value = ClipboardBannerState(false)
                if (!showFeedback) dismissToast()
            }
        }
    }

    private fun performClear() {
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

    private fun checkClipOwnership(marker: String?): ClipOwnership {
        if (marker == null) return ClipOwnership.OTHER
        return try {
            val desc = clipboard.primaryClipDescription ?: return ClipOwnership.UNKNOWN
            val clipMarker = desc.extras?.getString(markerKey)
            if (clipMarker == marker) ClipOwnership.OURS else ClipOwnership.OTHER
        } catch (_: Exception) {
            ClipOwnership.UNKNOWN
        }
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
