package dev.localvault.secure.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.localvault.secure.crypto.PasswordGenerator
import dev.localvault.secure.ui.components.StrengthMeterBar
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.LocalVaultShapes
import dev.localvault.secure.ui.theme.specularBorder
import dev.localvault.secure.ui.theme.tintedElevation
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthTrustBadges() {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf("Argon2id", "AES-256-GCM", "100% Offline").forEach { label ->
            Surface(
                shape = shapes.badge,
                color = extras.cardSurface.copy(alpha = if (extras.isDark) 0.78f else 0.90f),
                modifier = Modifier.specularBorder(shapes.badge, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (label == "100% Offline") {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = extras.success, modifier = Modifier.size(13.dp))
                    }
                    Text(
                        text = if (extras.uppercaseLabels) label.uppercase() else label,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun OnboardingCreateVaultScreen(
    isBusy: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onCreateVault: (CharArray) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    var passphrase by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val strength = remember(passphrase) { PasswordGenerator.estimateStrength(passphrase) }

    fun submit() {
        localError = null
        when {
            passphrase.length < 8 || passphrase.isBlank() -> localError = "Use at least 8 non-space characters (12+ recommended)."
            passphrase != confirm -> localError = "Passphrases do not match."
            else -> {
                val chars = passphrase.toCharArray()
                passphrase = ""
                confirm = ""
                onCreateVault(chars)
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        dev.localvault.secure.ui.components.DynamicAuroraBackdrop(
            mood = dev.localvault.secure.ui.components.AuroraMood.AUTH,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                dev.localvault.secure.ui.components.BreathingIconHalo(modifier = Modifier.size(128.dp))
                dev.localvault.secure.ui.components.VellumAppIcon(
                    size = 76.dp,
                    cornerRadius = 24.dp,
                    contentDescription = "Vellum",
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Create Vellum", style = MaterialTheme.typography.headlineMedium, color = cs.onSurface)
                Text("Private on-device vault with zero cloud accounts", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                AuthTrustBadges()
            }

            val cardShape = shapes.card
            Surface(
                shape = cardShape,
                color = extras.cardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .tintedElevation(if (extras.isDark) 0.dp else 10.dp, cardShape, cs.primary, ambientAlpha = 0.08f, spotAlpha = 0.14f)
                    .specularBorder(cardShape, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
            ) {
                Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it; localError = null; onClearError() },
                        label = { Text("Master passphrase") },
                        placeholder = { Text("4 random words or 12+ chars") },
                        isError = localError != null || errorMessage != null,
                        visualTransformation = dev.localvault.secure.ui.components.rememberSecretFieldTransformation(revealed = showPass, charset = dev.localvault.secure.ui.components.ScrambleCharset.PASSWORD, durationMs = 300, triggerKey = showPass),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle visibility")
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                        shape = shapes.input,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    StrengthMeterBar(strength)

                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it; localError = null; onClearError() },
                        label = { Text("Confirm passphrase") },
                        isError = confirm.isNotEmpty() && confirm != passphrase,
                        visualTransformation = dev.localvault.secure.ui.components.rememberSecretFieldTransformation(revealed = showPass, charset = dev.localvault.secure.ui.components.ScrambleCharset.PASSWORD, durationMs = 300, triggerKey = showPass),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (!isBusy) submit() }),
                        shape = shapes.input,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    val shownError = localError ?: errorMessage
                    AnimatedVisibility(visible = !shownError.isNullOrBlank()) {
                        Surface(shape = shapes.cardCompact, color = cs.errorContainer, modifier = Modifier.fillMaxWidth()) {
                            Text(shownError ?: "", color = cs.onErrorContainer, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(12.dp))
                        }
                    }

                    Button(
                        onClick = ::submit,
                        enabled = !isBusy,
                        shape = shapes.button,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .tintedElevation(if (isBusy) 0.dp else 8.dp, shapes.button, cs.primary, ambientAlpha = 0.22f, spotAlpha = 0.30f),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp), color = cs.onPrimary)
                            Spacer(Modifier.size(8.dp))
                            Text("Encrypting…", fontWeight = FontWeight.Bold)
                        } else {
                            Text("Create vault", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Text(
                text = "Keys never leave this phone and no cloud recovery exists. You can enable fingerprint unlock right after creating your vault.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun UnlockVaultScreen(
    biometricEnrolled: Boolean,
    biometricReady: Boolean,
    bioInvalidatedNotice: Boolean,
    lockoutRemainingMs: Long,
    failedAttempts: Int,
    wipeOnMaxFailures: Boolean,
    isBusy: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onUnlockWithPassphrase: (CharArray) -> Unit,
    onUnlockWithBiometric: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    val haptics = LocalHapticFeedback.current
    var passphrase by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var showPassForm by remember(biometricEnrolled, biometricReady, bioInvalidatedNotice) {
        mutableStateOf(!(biometricEnrolled && biometricReady && !bioInvalidatedNotice))
    }
    var autoPrompted by remember { mutableStateOf(false) }
    val shakeX = remember { Animatable(0f) }

    LaunchedEffect(errorMessage) {
        if (!errorMessage.isNullOrBlank()) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            for (x in listOf(-14f, 12f, -9f, 7f, -4f, 0f)) {
                shakeX.animateTo(x, tween(48))
            }
        }
    }

    val remainingLockSec = ((lockoutRemainingMs.coerceAtLeast(0L)) + 999L) / 1000L
    val isLockedOut = remainingLockSec > 0L

    LaunchedEffect(Unit) {
        if (!autoPrompted && biometricEnrolled && biometricReady && !isLockedOut && !bioInvalidatedNotice) {
            autoPrompted = true
            onUnlockWithBiometric()
        }
    }

    fun submit() {
        if (passphrase.isEmpty() || isLockedOut || isBusy) return
        val chars = passphrase.toCharArray()
        passphrase = ""
        onUnlockWithPassphrase(chars)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        dev.localvault.secure.ui.components.DynamicAuroraBackdrop(
            mood = dev.localvault.secure.ui.components.AuroraMood.AUTH,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .offset { IntOffset(shakeX.value.roundToInt(), 0) },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                dev.localvault.secure.ui.components.BreathingIconHalo(modifier = Modifier.size(128.dp))
                dev.localvault.secure.ui.components.VellumAppIcon(
                    size = 76.dp,
                    cornerRadius = 24.dp,
                    contentDescription = "Vellum",
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Unlock Vellum", style = MaterialTheme.typography.headlineMedium, color = cs.onSurface)
                Text("Your cards, PINs, passwords & 2FA stay on this device", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                AuthTrustBadges()
            }

            AnimatedVisibility(visible = bioInvalidatedNotice) {
                Surface(shape = shapes.cardCompact, color = cs.tertiaryContainer, contentColor = cs.onTertiaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Biometric key invalidated because device biometrics changed. Unlock with your master passphrase to re-enable.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (biometricEnrolled && biometricReady && !bioInvalidatedNotice) {
                Button(
                    onClick = onUnlockWithBiometric,
                    enabled = !isLockedOut && !isBusy,
                    shape = shapes.button,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .tintedElevation(if (isLockedOut || isBusy) 0.dp else 10.dp, shapes.button, cs.primary, ambientAlpha = 0.24f, spotAlpha = 0.34f),
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Unlock with biometrics", fontWeight = FontWeight.Bold)
                }
            }

            AnimatedVisibility(visible = wipeOnMaxFailures && failedAttempts >= 5) {
                Surface(shape = shapes.badge, color = cs.errorContainer) {
                    Text(
                        "${(10 - failedAttempts).coerceAtLeast(0)} attempts left before auto-wipe",
                        color = cs.onErrorContainer,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            if (biometricEnrolled && biometricReady && !bioInvalidatedNotice && !showPassForm) {
                TextButton(onClick = { showPassForm = true }, shape = shapes.button) {
                    Text("Use master passphrase instead")
                }
            }

            AnimatedVisibility(visible = showPassForm) {
                val cardShape = shapes.card
                Surface(
                    shape = cardShape,
                    color = extras.cardSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .tintedElevation(if (extras.isDark) 0.dp else 10.dp, cardShape, cs.primary, ambientAlpha = 0.08f, spotAlpha = 0.14f)
                        .specularBorder(cardShape, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
                ) {
                    Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        OutlinedTextField(
                            value = passphrase,
                            onValueChange = { passphrase = it; onClearError() },
                            label = { Text("Master passphrase") },
                            enabled = !isLockedOut && !isBusy,
                            isError = !errorMessage.isNullOrBlank(),
                            visualTransformation = dev.localvault.secure.ui.components.rememberSecretFieldTransformation(revealed = showPass, charset = dev.localvault.secure.ui.components.ScrambleCharset.PASSWORD, durationMs = 300, triggerKey = showPass),
                            trailingIcon = {
                                IconButton(onClick = { showPass = !showPass }) {
                                    Icon(if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle visibility")
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            shape = shapes.input,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        AnimatedVisibility(visible = isLockedOut || !errorMessage.isNullOrBlank()) {
                            Surface(shape = shapes.cardCompact, color = cs.errorContainer, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = if (isLockedOut) "Too many attempts. Try again in ${remainingLockSec}s." else errorMessage.orEmpty(),
                                    color = cs.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        Button(
                            onClick = ::submit,
                            enabled = passphrase.isNotEmpty() && !isLockedOut && !isBusy,
                            shape = shapes.button,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .tintedElevation(if (passphrase.isNotEmpty() && !isLockedOut && !isBusy) 8.dp else 0.dp, shapes.button, cs.primary, ambientAlpha = 0.22f, spotAlpha = 0.30f),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp), color = cs.onPrimary)
                                Spacer(Modifier.size(8.dp))
                                Text("Unlocking…", fontWeight = FontWeight.Bold)
                            } else {
                                Text("Unlock", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Recovery screen when vault.enc.json exists but cannot be parsed. */
@Composable
fun CorruptVaultRecoveryScreen(
    reason: String,
    onResetVault: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    var confirmReset by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize().background(cs.background).statusBarsPadding().navigationBarsPadding().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(shape = shapes.dialog, color = cs.errorContainer, contentColor = cs.onErrorContainer, modifier = Modifier.fillMaxWidth().specularBorder(shapes.dialog, isOnGradient = false, isDark = extras.isDark, accent = cs.error)) {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(32.dp))
                Text("Vault file could not be read", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Your encrypted vault file appears corrupted ($reason). We blocked automatic overwrite so you don't lose recoverable data.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (!confirmReset) {
                    OutlinedButton(
                        onClick = { confirmReset = true },
                        shape = shapes.button,
                        border = androidx.compose.foundation.BorderStroke(1.dp, cs.onErrorContainer.copy(alpha = 0.5f)),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = cs.onErrorContainer),
                    ) {
                        Text("Reset & start fresh", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = { confirmReset = false },
                            shape = shapes.button,
                            colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = cs.onErrorContainer),
                        ) { Text("Cancel") }
                        Button(
                            onClick = onResetVault,
                            shape = shapes.button,
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = extras.exportDanger,
                                contentColor = androidx.compose.ui.graphics.Color.White,
                            ),
                        ) { Text("Wipe & create new", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}
