package dev.localvault.secure.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ParsedCardPaste
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.LocalVaultShapes
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 100% offline CameraX + bundled ML Kit Text Recognition card scanner.
 * - Requests CAMERA permission only when opened.
 * - Processes frames strictly in memory; zero photos written to disk; zero network calls.
 * - ISO/IEC 7810 ID-1 (1.586:1) cutout with corner brackets morphing green on Luhn lock-on.
 */
@Composable
fun CardScannerScreen(
    onScanned: (ParsedCardPaste) -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var permissionDenied by remember { mutableStateOf(false) }
    var permanentlyDenied by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        permissionDenied = !granted
        if (!granted) {
            val activity = context as? Activity
            permanentlyDenied = activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        } else {
            permanentlyDenied = false
        }
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) launcher.launch(Manifest.permission.CAMERA)
    }

    // Re-check permission if user returns from App Settings
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    hasPermission = true
                    permissionDenied = false
                    permanentlyDenied = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val shapes = LocalVaultShapes.current
    val extras = LocalVaultExtraColors.current
    if (!hasPermission) {
        Box(
            modifier = Modifier.fillMaxSize().background(cs.surface).statusBarsPadding().navigationBarsPadding().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(modifier = Modifier.size(72.dp).clip(shapes.tile).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(34.dp))
                }
                Text("Offline Card Scanner", style = MaterialTheme.typography.headlineSmall)
                Text(
                    if (permanentlyDenied) "Camera permission is disabled in system settings. Open Settings to allow it, or enter card details manually."
                    else if (permissionDenied) "Camera permission was denied. You can allow it now or enter card details manually."
                    else "Frames stay strictly on this device using bundled offline OCR. Zero photos are saved and zero internet access exists.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onCancel, shape = shapes.button) { Text("Enter manually") }
                    if (permanentlyDenied) {
                        Button(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                )
                                runCatching { context.startActivity(intent) }
                            },
                            shape = shapes.button,
                        ) { Text("Open settings") }
                    } else {
                        Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }, shape = shapes.button) { Text("Allow camera") }
                    }
                }
            }
        }
        return
    }

    var detected by remember { mutableStateOf<ParsedCardPaste?>(null) }
    var flashOn by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    val disposed = remember { AtomicBoolean(false) }
    var hapticFired by remember { mutableStateOf(false) }
    val recognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val processingFrame = remember { AtomicBoolean(false) }
    val closePending = remember { AtomicBoolean(false) }

    DisposableEffect(Unit) {
        onDispose {
            disposed.set(true)
            runCatching { cameraRef?.cameraControl?.enableTorch(false) }
            runCatching { cameraProviderRef?.unbindAll() }
            if (processingFrame.get()) {
                closePending.set(true)
            } else {
                runCatching { recognizer.close() }
            }
            runCatching { analyzerExecutor.shutdown() }
        }
    }

    val isLuhnOk = detected?.let { CardHelpers.luhnValid(it.digits) == true } == true
    val bracketColor by animateColorAsState(
        targetValue = if (isLuhnOk) Color(0xFF82D99A) else Color.White,
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "brkColor",
    )

    LaunchedEffect(isLuhnOk) {
        if (isLuhnOk && !hapticFired) {
            hapticFired = true
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val future = ProcessCameraProvider.getInstance(ctx)
                future.addListener({
                    val provider = runCatching { future.get() }.getOrNull() ?: return@addListener
                    if (disposed.get()) return@addListener
                    cameraProviderRef = provider
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    analysis.setAnalyzer(analyzerExecutor) { imageProxy ->
                        if (disposed.get()) {
                            imageProxy.close()
                            return@setAnalyzer
                        }
                        val mediaImage = imageProxy.image
                        if (mediaImage == null || !processingFrame.compareAndSet(false, true)) {
                            imageProxy.close()
                            return@setAnalyzer
                        }
                        try {
                            val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                            recognizer.process(input)
                                .addOnSuccessListener { visionText ->
                                    if (disposed.get()) return@addOnSuccessListener
                                    val parsed = CardHelpers.parseCardPaste(visionText.text)
                                    if (parsed != null) {
                                        val cur = detected
                                        val curOk = cur != null && CardHelpers.luhnValid(cur.digits) == true
                                        val newOk = CardHelpers.luhnValid(parsed.digits) == true
                                        if (cur == null || (newOk && !curOk) || (newOk == curOk)) {
                                            val sameCard = cur != null && cur.digits == parsed.digits
                                            detected = if (sameCard) {
                                                parsed.copy(
                                                    expiry = parsed.expiry.ifBlank { cur.expiry },
                                                    cardholderName = parsed.cardholderName.ifBlank { cur.cardholderName },
                                                    cvv = parsed.cvv.ifBlank { cur.cvv },
                                                )
                                            } else {
                                                parsed
                                            }
                                        }
                                    }
                                }
                                .addOnCompleteListener {
                                    processingFrame.set(false)
                                    imageProxy.close()
                                    if (closePending.compareAndSet(true, false)) {
                                        runCatching { recognizer.close() }
                                    }
                                }
                        } catch (_: Throwable) {
                            processingFrame.set(false)
                            imageProxy.close()
                            if (closePending.compareAndSet(true, false)) {
                                runCatching { recognizer.close() }
                            }
                        }
                    }
                    runCatching {
                        provider.unbindAll()
                        cameraRef = provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                    }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            },
        )

        // ISO/IEC 7810 ID-1 (1.586:1) cutout scrim with theme-aware corner brackets
        val cutoutCornerDp = shapes.canvasCornerDp(20.dp)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
        ) {
            drawRect(Color.Black.copy(alpha = 0.62f))
            val cardH = minOf(size.width * 0.86f / 1.586f, size.height * 0.44f)
            val cardW = cardH * 1.586f
            val left = (size.width - cardW) / 2f
            val top = (size.height - cardH) * 0.40f
            val rect = Rect(left, top, left + cardW, top + cardH)
            val r = cutoutCornerDp.toPx()
            drawRoundRect(
                color = Color.Transparent,
                topLeft = Offset(rect.left, rect.top),
                size = Size(rect.width, rect.height),
                cornerRadius = CornerRadius(r, r),
                blendMode = BlendMode.Clear,
            )

            val stroke = 4.dp.toPx()
            val len = 30.dp.toPx()
            val cap = if (shapes.isCircular) StrokeCap.Round else StrokeCap.Square
            // Top-left
            drawLine(bracketColor, Offset(rect.left, rect.top + r), Offset(rect.left, rect.top + len), stroke, cap)
            drawLine(bracketColor, Offset(rect.left + r, rect.top), Offset(rect.left + len, rect.top), stroke, cap)
            // Top-right
            drawLine(bracketColor, Offset(rect.right, rect.top + r), Offset(rect.right, rect.top + len), stroke, cap)
            drawLine(bracketColor, Offset(rect.right - r, rect.top), Offset(rect.right - len, rect.top), stroke, cap)
            // Bottom-left
            drawLine(bracketColor, Offset(rect.left, rect.bottom - r), Offset(rect.left, rect.bottom - len), stroke, cap)
            drawLine(bracketColor, Offset(rect.left + r, rect.bottom), Offset(rect.left + len, rect.bottom), stroke, cap)
            // Bottom-right
            drawLine(bracketColor, Offset(rect.right, rect.bottom - r), Offset(rect.right, rect.bottom - len), stroke, cap)
            drawLine(bracketColor, Offset(rect.right - r, rect.bottom), Offset(rect.right - len, rect.bottom), stroke, cap)
        }

        // Top label
        Column(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(top = 24.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Scan card offline", color = Color.White, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text("Align card inside frame · Processed in memory only", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
        }

        // Live detection status badges
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AnimatedVisibility(visible = detected != null, enter = fadeIn() + scaleIn(ExpressiveMotion.fastSpatial()), exit = fadeOut()) {
                detected?.let { d ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScanFieldPill("•••• ${d.last4}", isLuhnOk)
                        if (d.expiry.isNotEmpty()) ScanFieldPill(d.expiry, true)
                        if (d.cardholderName.isNotEmpty()) ScanFieldPill(d.cardholderName.take(14), true)
                    }
                }
            }

            // Floating theme-aware scanner toolbar
            Surface(shape = shapes.panel, color = Color(0xFF1C2428).copy(alpha = 0.94f), shadowElevation = 8.dp) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            flashOn = !flashOn
                            cameraRef?.cameraControl?.enableTorch(flashOn)
                        },
                        shape = shapes.iconButton,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (flashOn) Color.White else Color.White.copy(alpha = 0.14f),
                            contentColor = if (flashOn) Color.Black else Color.White,
                        ),
                    ) {
                        Icon(if (flashOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff, contentDescription = "Toggle flash")
                    }

                    Button(
                        onClick = { detected?.let(onScanned) },
                        enabled = detected != null,
                        shape = shapes.button,
                        modifier = Modifier.height(44.dp),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (detected != null) "Use card" else "Scanning…", fontWeight = FontWeight.Bold)
                    }

                    FilledTonalIconButton(
                        onClick = onCancel,
                        shape = shapes.iconButton,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close scanner")
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanFieldPill(text: String, ok: Boolean) {
    val shapes = LocalVaultShapes.current
    val extras = LocalVaultExtraColors.current
    Surface(shape = shapes.badge, color = if (ok) Color(0xFF0E5124) else Color(0xFF283238)) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (ok) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(0xFF82D99A), modifier = Modifier.size(14.dp))
            Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = extras.codeFont)
        }
    }
}
