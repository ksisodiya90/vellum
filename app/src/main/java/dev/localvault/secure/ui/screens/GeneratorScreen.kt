package dev.localvault.secure.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.localvault.secure.crypto.GeneratorMode
import dev.localvault.secure.crypto.PasswordGenerator
import dev.localvault.secure.ui.components.CardSurfacePattern
import dev.localvault.secure.ui.components.ExpressiveSegmentedControl
import dev.localvault.secure.ui.components.VaultSwitch
import dev.localvault.secure.ui.components.VibrantIconTile
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.LocalVaultShapes
import dev.localvault.secure.ui.theme.specularBorder
import dev.localvault.secure.ui.theme.tintedElevation
import kotlin.math.roundToInt

/**
 * Cheerful, strength-reactive Password & Passphrase Generator tab:
 * - Animated gradient hero card shifting Coral -> Mango -> Lagoon -> Mint with strength
 * - High-contrast syntax-colored monospace output (letters / golden digits / mint symbols)
 * - Bouncy 360° spinning dice, tactile Copy pill, and colorful category toggle chips
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeneratorScreen(
    onCopy: (String, String) -> Unit,
    onCreateLoginWithPassword: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VibrantIconTile(
                    icon = Icons.Rounded.AutoAwesome,
                    startColor = dev.localvault.secure.ui.theme.LocalVaultExtraColors.current.brandStart,
                    endColor = dev.localvault.secure.ui.theme.LocalVaultExtraColors.current.brandEnd,
                    size = 46.dp,
                    corner = 15.dp,
                )
                Column {
                    Text("Generator", style = MaterialTheme.typography.displaySmall, color = cs.onSurface)
                    Text("Cryptographic offline SecureRandom", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }
        item {
            GeneratorInlineContent(
                onCopy = onCopy,
                onCreateLoginWithPassword = onCreateLoginWithPassword,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeneratorInlineContent(
    onCopy: (String, String) -> Unit,
    onCreateLoginWithPassword: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    val haptics = LocalHapticFeedback.current

    var mode by remember { mutableStateOf(GeneratorMode.RANDOM) }
    var randLen by remember { mutableFloatStateOf(20f) }
    var useUpper by remember { mutableStateOf(true) }
    var useLower by remember { mutableStateOf(true) }
    var useDigits by remember { mutableStateOf(true) }
    var useSymbols by remember { mutableStateOf(true) }
    var avoidAmbiguous by remember { mutableStateOf(false) }

    var wordCount by remember { mutableFloatStateOf(5f) }
    var capitalizeWords by remember { mutableStateOf(true) }
    var includeWordNumber by remember { mutableStateOf(true) }

    var pinLen by remember { mutableFloatStateOf(6f) }

    var diceSpins by remember { mutableIntStateOf(0) }
    val diceRotation by animateFloatAsState(diceSpins * 360f, ExpressiveMotion.fastSpatial(), label = "diceRot")

    fun buildValue(
        targetMode: GeneratorMode = mode,
        len: Int = randLen.roundToInt(),
        words: Int = wordCount.roundToInt(),
        pLen: Int = pinLen.roundToInt(),
        u: Boolean = useUpper,
        l: Boolean = useLower,
        d: Boolean = useDigits,
        s: Boolean = useSymbols,
        aa: Boolean = avoidAmbiguous,
        cap: Boolean = capitalizeWords,
        num: Boolean = includeWordNumber,
    ): String = when (targetMode) {
        GeneratorMode.RANDOM -> PasswordGenerator.generateRandom(len, u, l, d, s, aa)
        GeneratorMode.PASSPHRASE -> PasswordGenerator.generatePassphrase(words, "-", cap, num)
        GeneratorMode.PIN -> PasswordGenerator.generatePin(pLen)
    }

    var value by remember { mutableStateOf(buildValue()) }
    val strength = remember(value) { PasswordGenerator.estimateStrength(value) }
    val enabledPoolCount = listOf(useUpper, useLower, useDigits, useSymbols).count { it }

    // Smoothly morph hero gradient colors within the active theme + semantic status family!
    val genExtras = extras
    val (targetG1, targetG2) = when (strength.score) {
        0 -> genExtras.exportDanger to genExtras.accentStart // Weak (semantic danger)
        1 -> genExtras.accentStart to genExtras.accentEnd // Fair / Amber warning family
        2 -> genExtras.brandToneStart to genExtras.brandEnd // Good (tonal brand)
        else -> genExtras.brandStart to genExtras.brandEnd // Strong (primary brand)
    }
    val g1 by animateColorAsState(targetG1, ExpressiveMotion.defaultEffects(), label = "genG1")
    val g2 by animateColorAsState(targetG2, ExpressiveMotion.defaultEffects(), label = "genG2")

    val modeAccent = when (mode) {
        GeneratorMode.RANDOM -> genExtras.brandStart
        GeneratorMode.PASSPHRASE -> genExtras.brandToneStart
        GeneratorMode.PIN -> genExtras.accentStart
    }

    fun regenerate() {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        diceSpins += 1
        value = buildValue()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Vibrant Strength-Reactive Gradient Hero Card
        val heroShape = shapes.card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .tintedElevation(if (extras.isDark) 6.dp else 10.dp, heroShape, g1, ambientAlpha = 0.18f, spotAlpha = 0.28f)
                .clip(heroShape)
                .background(Brush.linearGradient(listOf(g1, g2)))
                .specularBorder(heroShape, isOnGradient = true, isDark = extras.isDark),
        ) {
                CardSurfacePattern(modifier = Modifier.matchParentSize())
                Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Mood & entropy badge header
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            modifier = Modifier
                                .clip(shapes.badge)
                                .background(Color.White.copy(alpha = 0.22f))
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = when (mode) {
                                    GeneratorMode.RANDOM -> Icons.Rounded.Key
                                    GeneratorMode.PASSPHRASE -> Icons.Rounded.TextFields
                                    GeneratorMode.PIN -> Icons.Rounded.Pin
                                },
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(strength.label, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "~${strength.entropyBits} bits",
                            color = Color.White.copy(alpha = 0.90f),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = extras.codeFont, fontFeatureSettings = "tnum"),
                        )
                    }

                    val genCharset = if (mode == GeneratorMode.PIN) {
                        dev.localvault.secure.ui.components.ScrambleCharset.DIGITS
                    } else {
                        dev.localvault.secure.ui.components.ScrambleCharset.PASSWORD
                    }
                    val scrambledOutput = dev.localvault.secure.ui.components.rememberScrambleText(
                        target = value,
                        revealed = true,
                        maskedText = "",
                        charset = genCharset,
                        durationMs = if (value.length > 24) 400 else 320,
                        triggerKey = "$mode:$diceSpins:$value",
                    )
                    val displayColored = remember(scrambledOutput) {
                        buildAnnotatedString {
                            for (c in scrambledOutput) {
                                when {
                                    c.isDigit() -> withStyle(SpanStyle(color = Color(0xFFFFE082), fontWeight = FontWeight.ExtraBold)) { append(c) }
                                    !c.isLetter() -> withStyle(SpanStyle(color = Color(0xFF9EF7D7), fontWeight = FontWeight.ExtraBold)) { append(c) }
                                    else -> withStyle(SpanStyle(color = Color.White)) { append(c) }
                                }
                            }
                        }
                    }
                    Text(
                        text = displayColored,
                        fontFamily = extras.codeFont,
                        fontSize = if (value.length > 28) 18.sp else 22.sp,
                        lineHeight = 30.sp,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Frosted 4-bar strength indicator
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        val filled = if (strength.entropyBits <= 0) 0 else (strength.score + 1).coerceIn(1, 4)
                        repeat(4) { idx ->
                            val barColor by animateColorAsState(
                                if (idx < filled) Color.White else Color.White.copy(alpha = 0.28f),
                                ExpressiveMotion.fastEffects(),
                                label = "gb$idx",
                            )
                            Box(modifier = Modifier.weight(1f).height(6.dp).clip(shapes.indicator).background(barColor))
                        }
                    }

                    // Frosted Floating Action Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.panel)
                            .background(Color.White.copy(alpha = 0.18f))
                            .padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(shapes.iconButton)
                                .background(Color.White.copy(alpha = 0.24f))
                                .clickable(onClick = ::regenerate),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Casino,
                                contentDescription = "Regenerate",
                                tint = Color.White,
                                modifier = Modifier.graphicsLayer { rotationZ = diceRotation },
                            )
                        }
                        Button(
                            onClick = { onCopy(value, if (mode == GeneratorMode.PIN) "PIN" else "Generated password") },
                            shape = shapes.button,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = g1),
                            modifier = Modifier.weight(1f).height(44.dp),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Copy", fontWeight = FontWeight.ExtraBold)
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(shapes.iconButton)
                                .background(Color.White.copy(alpha = 0.24f))
                                .clickable { onCreateLoginWithPassword(value) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Save as new Login", tint = Color.White)
                        }
                    }
                }
        }

        // Mode Switcher
        ExpressiveSegmentedControl(
            options = GeneratorMode.entries.map { it to it.label },
            selected = mode,
            onSelect = { next ->
                mode = next
                diceSpins += 1
                value = buildValue(targetMode = next)
            },
        )

        // Mode-specific Colorful Controls Card
        val controlsShape = shapes.card
        Surface(
            shape = controlsShape,
            color = extras.cardSurface,
            modifier = Modifier
                .fillMaxWidth()
                .tintedElevation(if (extras.isDark) 0.dp else 4.dp, controlsShape, modeAccent, ambientAlpha = 0.05f, spotAlpha = 0.10f)
                .specularBorder(controlsShape, isOnGradient = false, isDark = extras.isDark, accent = modeAccent),
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (mode) {
                    GeneratorMode.RANDOM -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Length", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${randLen.roundToInt()} characters",
                                fontFamily = extras.codeFont,
                                fontWeight = FontWeight.Bold,
                                color = modeAccent,
                            )
                        }
                        Slider(
                            value = randLen,
                            onValueChange = { next ->
                                val prevInt = randLen.roundToInt()
                                randLen = next
                                if (next.roundToInt() != prevInt) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    value = buildValue(len = next.roundToInt())
                                }
                            },
                            valueRange = 8f..64f,
                            colors = SliderDefaults.colors(thumbColor = modeAccent, activeTrackColor = modeAccent),
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ColorfulPoolChip("A–Z", useUpper, genExtras.brandStart) {
                                if (!useUpper || enabledPoolCount > 1) { useUpper = !useUpper; value = buildValue(u = useUpper) }
                            }
                            ColorfulPoolChip("a–z", useLower, genExtras.brandEnd) {
                                if (!useLower || enabledPoolCount > 1) { useLower = !useLower; value = buildValue(l = useLower) }
                            }
                            ColorfulPoolChip("0–9", useDigits, genExtras.brandToneStart) {
                                if (!useDigits || enabledPoolCount > 1) { useDigits = !useDigits; value = buildValue(d = useDigits) }
                            }
                            ColorfulPoolChip("!@#", useSymbols, genExtras.accentStart) {
                                if (!useSymbols || enabledPoolCount > 1) { useSymbols = !useSymbols; value = buildValue(s = useSymbols) }
                            }
                            ColorfulPoolChip("No 0/O/1/l", avoidAmbiguous, genExtras.brandToneEnd) {
                                avoidAmbiguous = !avoidAmbiguous; value = buildValue(aa = avoidAmbiguous)
                            }
                        }
                    }

                    GeneratorMode.PASSPHRASE -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Words", style = MaterialTheme.typography.titleMedium)
                            Text("${wordCount.roundToInt()} words", fontFamily = extras.codeFont, fontWeight = FontWeight.Bold, color = modeAccent)
                        }
                        Slider(
                            value = wordCount,
                            onValueChange = { next ->
                                val prevInt = wordCount.roundToInt()
                                wordCount = next
                                if (next.roundToInt() != prevInt) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    value = buildValue(words = next.roundToInt())
                                }
                            },
                            valueRange = 4f..10f,
                            steps = 5,
                            colors = SliderDefaults.colors(thumbColor = modeAccent, activeTrackColor = modeAccent),
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Capitalize words", style = MaterialTheme.typography.bodyMedium)
                            VaultSwitch(checked = capitalizeWords, onCheckedChange = { capitalizeWords = it; value = buildValue(cap = it) })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Include random number", style = MaterialTheme.typography.bodyMedium)
                            VaultSwitch(checked = includeWordNumber, onCheckedChange = { includeWordNumber = it; value = buildValue(num = it) })
                        }
                    }

                    GeneratorMode.PIN -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Digits", style = MaterialTheme.typography.titleMedium)
                            Text("${pinLen.roundToInt()} digits", fontFamily = extras.codeFont, fontWeight = FontWeight.Bold, color = modeAccent)
                        }
                        Slider(
                            value = pinLen,
                            onValueChange = { next ->
                                val prevInt = pinLen.roundToInt()
                                pinLen = next
                                if (next.roundToInt() != prevInt) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    value = buildValue(pLen = next.roundToInt())
                                }
                            },
                            valueRange = 4f..12f,
                            steps = 7,
                            colors = SliderDefaults.colors(thumbColor = modeAccent, activeTrackColor = modeAccent),
                        )
                        Text("For ATM PINs, door locks, or short numeric passcodes.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorfulPoolChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shapes = LocalVaultShapes.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, ExpressiveMotion.fastSpatial(), label = "pcS")
    val bg by animateColorAsState(if (selected) accent else cs.surfaceContainerLow, ExpressiveMotion.fastEffects(), label = "pcB")
    val fg by animateColorAsState(if (selected) Color.White else cs.onSurface, ExpressiveMotion.fastEffects(), label = "pcF")

    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .scale(scale)
            .clip(shapes.chip)
            .background(bg)
            .border(1.dp, if (selected) accent else cs.outlineVariant.copy(alpha = 0.5f), shapes.chip)
            .clickable(interactionSource = interaction, indication = ripple(), onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        }
        Text(label, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}
