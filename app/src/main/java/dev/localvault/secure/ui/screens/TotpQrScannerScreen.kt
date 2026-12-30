package dev.localvault.secure.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import dev.localvault.secure.crypto.OtpAuthMetadata
import dev.localvault.secure.crypto.OtpAuthParseResult
import dev.localvault.secure.crypto.TotpGenerator
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Arrays
import java.util.EnumMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class ScannedTotpPayload(
    val rawUri: String,
    val metadata: OtpAuthMetadata,
)

/**
 * 100% offline 2FA QR scanner using CameraX + ZXing QRCodeReader (pure Java, zero native libs):
 * - Directly instantiates QRCodeReader so R8 strips unused barcode formats and shrinks APK impact.
 * - Supports standard `otpauth://totp/...` QR codes plus inverted (dark-mode) QR codes.
 * - Supports importing a QR screenshot/photo via Android Photo Picker (zero storage permission).
 * - Processes frames strictly in memory; zero photos saved to disk; zero raw secrets displayed on viewfinder.
 */
@Composable
fun TotpQrScannerScreen(
    onScanned: (ScannedTotpPayload) -> Unit,
    onBeforeLaunchPicker: () -> Unit = {},
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var permissionDenied by remember { mutableStateOf(false) }
    var permanentlyDenied by remember { mutableStateOf(false) }

    var scannedValid by remember { mutableStateOf<ScannedTotpPayload?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var hapticFired by remember { mutableStateOf(false) }
    var decodingGallery by remember { mutableStateOf(false) }

    fun handleQrText(rawText: String) {
        when (val res = TotpGenerator.parseOtpAuthDetailed(rawText)) {
            is OtpAuthParseResult.Valid -> {
                scanError = null
                scannedValid = ScannedTotpPayload(rawText.trim(), res.metadata)
            }
            is OtpAuthParseResult.Invalid -> {
                if (scannedValid == null) {
                    scanError = res.message
                }
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        decodingGallery = true
        scanError = null
        scope.launch(Dispatchers.IO) {
            val qrText = decodeQrFromUri(context, uri)
            withContext(Dispatchers.Main) {
                decodingGallery = false
                if (qrText == null) {
                    scanError = "No QR code found in that image. Try cropping closer to the QR."
                } else {
                    handleQrText(qrText)
                }
            }
        }
    }

    fun launchPhotoPicker() {
        onBeforeLaunchPicker()
        runCatching {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure {
            scanError = "Photo picker is unavailable on this device."
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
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
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    LaunchedEffect(scannedValid) {
        if (scannedValid != null && !hapticFired) {
            hapticFired = true
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    // Re-check camera permission if user returns from App Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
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
    // Permission fallback also allows importing a QR screenshot/image directly with zero camera permission!
    if (!hasPermission) {
        Box(
            modifier = Modifier.fillMaxSize().background(cs.surface).statusBarsPadding().navigationBarsPadding().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    modifier = Modifier.size(72.dp).clip(shapes.tile).background(cs.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(34.dp))
                }
                Text("Scan 2FA QR Code", style = MaterialTheme.typography.headlineSmall)
                Text(
                    if (permanentlyDenied) "Camera permission is turned off in Settings. Allow it to scan live, or pick a QR screenshot from photos."
                    else if (permissionDenied) "Camera permission was denied. Allow it to scan live, or pick a QR screenshot from photos."
                    else "Reads standard otpauth://totp QR codes strictly offline in memory. Zero images are saved.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                scannedValid?.let { valid ->
                    ValidTotpPreviewCard(valid)
                    Button(
                        onClick = { onScanned(valid) },
                        shape = shapes.button,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Add 2FA account", fontWeight = FontWeight.Bold)
                    }
                }
                if (!scanError.isNullOrBlank()) {
                    Surface(shape = shapes.cardCompact, color = cs.errorContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(scanError!!, color = cs.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp), textAlign = TextAlign.Center)
                    }
                }
                FilledTonalButton(
                    onClick = ::launchPhotoPicker,
                    enabled = !decodingGallery,
                    shape = shapes.button,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(if (decodingGallery) "Reading image…" else "Pick QR photo / screenshot", fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onCancel, shape = shapes.button) { Text("Back") }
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
                        Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }, shape = shapes.button) { Text("Allow camera") }
                    }
                }
            }
        }
        return
    }

    var flashOn by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    val disposed = remember { AtomicBoolean(false) }
    val processingFrame = remember { AtomicBoolean(false) }
    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val qrReader = remember { QRCodeReader() }

    DisposableEffect(Unit) {
        onDispose {
            disposed.set(true)
            runCatching { cameraRef?.cameraControl?.enableTorch(false) }
            runCatching { cameraProviderRef?.unbindAll() }
            runCatching { analyzerExecutor.shutdown() }
        }
    }

    val bracketColor by animateColorAsState(
        targetValue = when {
            scannedValid != null -> Color(0xFF82D99A)
            scanError != null -> Color(0xFFFFD580)
            else -> Color.White
        },
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "qrBrkColor",
    )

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
                    val mainExec = ContextCompat.getMainExecutor(ctx)
                    analysis.setAnalyzer(analyzerExecutor) { imageProxy ->
                        if (disposed.get() || scannedValid != null || !processingFrame.compareAndSet(false, true)) {
                            imageProxy.close()
                            return@setAnalyzer
                        }
                        try {
                            val decoded = decodeQrFromImageProxy(imageProxy, qrReader)
                            if (decoded != null && !disposed.get()) {
                                mainExec.execute {
                                    if (!disposed.get() && scannedValid == null) {
                                        handleQrText(decoded)
                                    }
                                }
                            }
                        } catch (_: Throwable) {
                            // Ignore malformed camera frame and continue scanning
                        } finally {
                            processingFrame.set(false)
                            imageProxy.close()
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

        // Square 1:1 QR viewfinder cutout with theme-aware brackets
        val qrCutoutCornerDp = shapes.canvasCornerDp(24.dp)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
        ) {
            drawRect(Color.Black.copy(alpha = 0.64f))
            val side = minOf(size.width * 0.72f, size.height * 0.42f)
            val left = (size.width - side) / 2f
            val top = (size.height - side) * 0.38f
            val rect = Rect(left, top, left + side, top + side)
            val r = qrCutoutCornerDp.toPx()
            drawRoundRect(
                color = Color.Transparent,
                topLeft = Offset(rect.left, rect.top),
                size = Size(rect.width, rect.height),
                cornerRadius = CornerRadius(r, r),
                blendMode = BlendMode.Clear,
            )

            val stroke = 4.dp.toPx()
            val len = 34.dp.toPx()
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

        // Top prompt
        Column(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(top = 24.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Scan 2FA QR offline", color = Color.White, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                "Point at a website's otpauth:// QR code · Supports dark mode",
                color = Color.White.copy(alpha = 0.82f),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }

        // Status cards + floating controls
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AnimatedVisibility(visible = scannedValid != null, enter = fadeIn() + scaleIn(ExpressiveMotion.fastSpatial()), exit = fadeOut()) {
                scannedValid?.let { valid -> ValidTotpPreviewCard(valid) }
            }

            AnimatedVisibility(visible = scannedValid == null && !scanError.isNullOrBlank(), enter = fadeIn(), exit = fadeOut()) {
                Surface(shape = shapes.cardCompact, color = Color(0xFF472C00).copy(alpha = 0.94f)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = Color(0xFFFFD580), modifier = Modifier.size(18.dp))
                        Text(scanError.orEmpty(), color = Color.White, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Surface(shape = shapes.panel, color = Color(0xFF1C2428).copy(alpha = 0.94f), shadowElevation = 8.dp) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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

                    FilledTonalIconButton(
                        onClick = ::launchPhotoPicker,
                        enabled = !decodingGallery,
                        shape = shapes.iconButton,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Pick QR image")
                    }

                    Button(
                        onClick = { scannedValid?.let(onScanned) },
                        enabled = scannedValid != null,
                        shape = shapes.button,
                        modifier = Modifier.height(44.dp),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(
                            when {
                                scannedValid != null -> "Add 2FA"
                                decodingGallery -> "Reading…"
                                else -> "Scanning…"
                            },
                            fontWeight = FontWeight.Bold,
                        )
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
private fun ValidTotpPreviewCard(payload: ScannedTotpPayload) {
    val shapes = LocalVaultShapes.current
    val meta = payload.metadata
    val cfg = meta.config
    val algoTag = when (cfg.algorithm) {
        "HmacSHA256" -> "SHA-256"
        "HmacSHA512" -> "SHA-512"
        else -> "SHA-1"
    }
    val heading = meta.issuer.ifBlank { meta.account.ifBlank { "2FA Account" } }
    val sub = if (meta.issuer.isNotBlank() && meta.account.isNotBlank()) meta.account else "${cfg.digits} digits · ${cfg.periodSec}s · $algoTag"
    Surface(shape = shapes.cardCompact, color = Color(0xFF0E5124).copy(alpha = 0.96f)) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(0xFF82D99A), modifier = Modifier.size(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(heading, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sub, color = Color(0xFFD6FBE2), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (meta.issuer.isNotBlank() && meta.account.isNotBlank()) {
                    Text("${cfg.digits} digits · ${cfg.periodSec}s · $algoTag", color = Color(0xFF82D99A), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

private val QR_DECODE_HINTS: Map<DecodeHintType, Any> = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
    put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
    put(DecodeHintType.CHARACTER_SET, "UTF-8")
    put(DecodeHintType.TRY_HARDER, true)
}

internal fun decodeQrFromLuminance(source: LuminanceSource, reader: QRCodeReader): String? {
    val candidates = arrayOf(
        BinaryBitmap(HybridBinarizer(source)),
        BinaryBitmap(GlobalHistogramBinarizer(source)),
        BinaryBitmap(HybridBinarizer(source.invert())),
    )
    for (bmp in candidates) {
        try {
            val res = reader.decode(bmp, QR_DECODE_HINTS)
            if (!res.text.isNullOrBlank()) return res.text
        } catch (_: Exception) {
            // Try next binarizer / inverted luminance
        } finally {
            reader.reset()
        }
    }
    return null
}

private fun decodeQrFromImageProxy(imageProxy: ImageProxy, reader: QRCodeReader): String? {
    val plane = imageProxy.planes.firstOrNull() ?: return null
    val width = imageProxy.width
    val height = imageProxy.height
    if (width <= 0 || height <= 0) return null
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    val buf = plane.buffer
    val yData = ByteArray(width * height)
    if (pixelStride == 1 && rowStride == width) {
        buf.rewind()
        buf.get(yData, 0, minOf(buf.remaining(), yData.size))
    } else {
        for (row in 0 until height) {
            val rowStart = row * rowStride
            if (rowStart >= buf.limit()) break
            for (col in 0 until width) {
                val srcIdx = rowStart + col * pixelStride
                if (srcIdx < buf.limit()) {
                    yData[row * width + col] = buf.get(srcIdx)
                }
            }
        }
    }
    val source = PlanarYUVLuminanceSource(yData, width, height, 0, 0, width, height, false)
    return decodeQrFromLuminance(source, reader)
}

private fun decodeQrFromUri(context: Context, uri: Uri): String? {
    val maxSide = 1600
    var bitmap: Bitmap? = null
    var pixels: IntArray? = null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val w = bitmap.width
        val h = bitmap.height
        pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val source = RGBLuminanceSource(w, h, pixels)
        decodeQrFromLuminance(source, QRCodeReader())
    } catch (_: Throwable) {
        null
    } finally {
        pixels?.let { Arrays.fill(it, 0) }
        bitmap?.let { if (!it.isRecycled) it.recycle() }
    }
}
