package dev.localvault.secure.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.localvault.secure.crypto.PasswordGenerator
import dev.localvault.secure.ui.components.StrengthMeterBar
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import kotlin.math.roundToInt

@Composable
fun OnboardingCreateVaultScreen(
    isBusy: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onCreateVault: (CharArray) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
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
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = androidx.compose.ui.graphics.Color(0xFF19A7CE).copy(alpha = if (extras.isDark) 0.16f else 0.13f),
                radius = size.width * 0.62f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.12f, size.height * 0.14f),
            )
            drawCircle(
                color = androidx.compose.ui.graphics.Color(0xFF6B5CE0).copy(alpha = if (extras.isDark) 0.18f else 0.12f),
                radius = size.width * 0.56f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.92f, size.height * 0.28f),
            )
            drawCircle(
                color = androidx.compose.ui.graphics.Color(0xFFF4845F).copy(alpha = if (extras.isDark) 0.14f else 0.11f),
                radius = size.width * 0.54f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.85f, size.height * 0.88f),
            )
            drawCircle(
                color = androidx.compose.ui.graphics.Color(0xFF2CB58B).copy(alpha = if (extras.isDark) 0.14f else 0.11f),
                radius = size.width * 0.52f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.12f, size.height * 0.86f),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            dev.localvault.secure.ui.components.VellumAppIcon(
                size = 76.dp,
                cornerRadius = 24.dp,
                contentDescription = "Vellum",
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Create Vellum", style = MaterialTheme.typography.headlineMedium, color = cs.onSurface)
                Text("Offline encrypted vault · Zero cloud", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
            }

            Surface(shape = RoundedCornerShape(28.dp), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it; localError = null; onClearError() },
                        label = { Text("Master passphrase") },
                        placeholder = { Text("4 random words or 12+ chars") },
                        isError = localError != null || errorMessage != null,
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle visibility")
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    StrengthMeterBar(strength)

                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it; localError = null; onClearError() },
                        label = { Text("Confirm passphrase") },
                        isError = confirm.isNotEmpty() && confirm != passphrase,
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (!isBusy) submit() }),
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    val shownError = localError ?: errorMessage
                    AnimatedVisibility(visible = !shownError.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(12.dp), color = cs.errorContainer, modifier = Modifier.fillMaxWidth()) {
                            Text(shownError ?: "", color = cs.onErrorContainer, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(12.dp))
                        }
                    }

                    Button(
                        onClick = ::submit,
                        enabled = !isBusy,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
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
                text = "No cloud recovery exists. Keep your master passphrase safe — you can add biometric unlock right after setup.",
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
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = androidx.compose.ui.graphics.Color(0xFF19A7CE).copy(alpha = if (extras.isDark) 0.16f else 0.13f),
                radius = size.width * 0.60f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.10f, size.height * 0.16f),
            )
            drawCircle(
                color = androidx.compose.ui.graphics.Color(0xFF6B5CE0).copy(alpha = if (extras.isDark) 0.18f else 0.12f),
                radius = size.width * 0.54f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.90f, size.height * 0.24f),
            )
            drawCircle(
                color = androidx.compose.ui.graphics.Color(0xFFF4845F).copy(alpha = if (extras.isDark) 0.14f else 0.10f),
                radius = size.width * 0.52f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.86f, size.height * 0.86f),
            )
            drawCircle(
                color = androidx.compose.ui.graphics.Color(0xFF2CB58B).copy(alpha = if (extras.isDark) 0.14f else 0.10f),
                radius = size.width * 0.50f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.14f, size.height * 0.88f),
            )
        }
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
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            dev.localvault.secure.ui.components.VellumAppIcon(
                size = 76.dp,
                cornerRadius = 24.dp,
                contentDescription = "Vellum",
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Unlock Vellum", style = MaterialTheme.typography.headlineMedium, color = cs.onSurface)
                Text("Offline encrypted vault", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            }

            AnimatedVisibility(visible = bioInvalidatedNotice) {
                Surface(shape = RoundedCornerShape(16.dp), color = cs.tertiaryContainer, contentColor = cs.onTertiaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Biometric key invalidated because device biometrics changed. Unlock with your master passphrase to re-enable.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // Primary 1-tap Biometric CTA when enrolled
            if (biometricEnrolled && biometricReady && !bioInvalidatedNotice) {
                Button(
                    onClick = onUnlockWithBiometric,
                    enabled = !isLockedOut && !isBusy,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Unlock with biometrics", fontWeight = FontWeight.Bold)
                }
            }

            AnimatedVisibility(visible = wipeOnMaxFailures && failedAttempts >= 5) {
                Surface(shape = CircleShape, color = cs.errorContainer) {
                    Text(
                        "${(10 - failedAttempts).coerceAtLeast(0)} attempts left before auto-wipe",
                        color = cs.onErrorContainer,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            if (biometricEnrolled && biometricReady && !bioInvalidatedNotice && !showPassForm) {
                TextButton(onClick = { showPassForm = true }) {
                    Text("Use master passphrase instead")
                }
            }

            AnimatedVisibility(visible = showPassForm) {
                Surface(shape = RoundedCornerShape(28.dp), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = passphrase,
                            onValueChange = { passphrase = it; onClearError() },
                            label = { Text("Master passphrase") },
                            enabled = !isLockedOut && !isBusy,
                            isError = !errorMessage.isNullOrBlank(),
                            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPass = !showPass }) {
                                    Icon(if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle visibility")
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            shape = RoundedCornerShape(16.dp),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        AnimatedVisibility(visible = isLockedOut || !errorMessage.isNullOrBlank()) {
                            Surface(shape = RoundedCornerShape(12.dp), color = cs.errorContainer, modifier = Modifier.fillMaxWidth()) {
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
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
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

/** Recovery screen when vault.enc.json exists but cannot be parsed (fixes H1 silent overwrite!). */
@Composable
fun CorruptVaultRecoveryScreen(
    reason: String,
    onResetVault: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    var confirmReset by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize().background(cs.background).statusBarsPadding().navigationBarsPadding().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(shape = RoundedCornerShape(28.dp), color = cs.errorContainer, contentColor = cs.onErrorContainer, modifier = Modifier.fillMaxWidth()) {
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
                        shape = CircleShape,
                        border = androidx.compose.foundation.BorderStroke(1.dp, cs.onErrorContainer.copy(alpha = 0.5f)),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = cs.onErrorContainer),
                    ) {
                        Text("Reset & start fresh", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = { confirmReset = false },
                            colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = cs.onErrorContainer),
                        ) { Text("Cancel") }
                        Button(
                            onClick = onResetVault,
                            shape = CircleShape,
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
