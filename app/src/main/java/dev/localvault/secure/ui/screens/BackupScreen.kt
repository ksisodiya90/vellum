package dev.localvault.secure.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.localvault.secure.model.ConflictMode
import dev.localvault.secure.model.ExportFormat
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.MergePreview
import dev.localvault.secure.model.VaultItem
import dev.localvault.secure.ui.components.ExpressiveSegmentedControl
import dev.localvault.secure.ui.components.VibrantIconTile
import dev.localvault.secure.ui.components.heroGlassShimmer
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.PlayfulColors
import dev.localvault.secure.ui.theme.specularBorder
import dev.localvault.secure.ui.theme.tintedElevation
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupScreen(
    items: List<VaultItem>,
    lastBackupEpochMs: Long,
    mergePreview: MergePreview?,
    importError: String?,
    onExportEncryptedClick: () -> Unit,
    onSaveToGoogleDriveClick: () -> Unit = onExportEncryptedClick,
    onShareToGoogleDriveClick: () -> Unit = onExportEncryptedClick,
    onExportFormatClick: (ExportFormat) -> Unit,
    onPickImportClick: () -> Unit,
    onConfirmMerge: (ConflictMode) -> Unit,
    onCancelMerge: () -> Unit,
    showScreenHeader: Boolean = true,
    bottomContentPaddingDp: Int = 148,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    var transferExpanded by remember { mutableStateOf(false) }
    var conflictMode by remember { mutableStateOf(ConflictMode.KEEP_NEWER) }

    val counts = remember(items) { ItemType.entries.associateWith { t -> items.count { it.type == t } } }
    val backupStatus = remember(lastBackupEpochMs) {
        if (lastBackupEpochMs <= 0L) "Not backed up yet"
        else "Last backup: ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(lastBackupEpochMs))}"
    }
    val backupOverdue = remember(lastBackupEpochMs) {
        lastBackupEpochMs <= 0L || (System.currentTimeMillis() - lastBackupEpochMs) > 30L * 24 * 60 * 60 * 1000
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (showScreenHeader) 16.dp else 8.dp, bottom = bottomContentPaddingDp.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (showScreenHeader) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    VibrantIconTile(
                        icon = Icons.Rounded.Lock,
                        startColor = extras.brandStart,
                        endColor = extras.brandEnd,
                        size = 46.dp,
                        corner = 15.dp,
                    )
                    Column {
                        Text("Backup", style = MaterialTheme.typography.displaySmall, color = cs.onSurface)
                        Text(backupStatus, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }

        // Theme-harmonized Gradient Hero Encrypted Backup Card
        item {
            val heroShape = RoundedCornerShape(24.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .tintedElevation(if (extras.isDark) 6.dp else 12.dp, heroShape, extras.brandStart, ambientAlpha = 0.20f, spotAlpha = 0.30f)
                    .clip(heroShape)
                    .background(Brush.linearGradient(listOf(extras.brandStart, extras.brandEnd)))
                    .specularBorder(heroShape, isOnGradient = true)
                    .heroGlassShimmer(),
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawCircle(Color.White.copy(alpha = 0.09f), radius = size.height * 0.62f, center = Offset(size.width * 0.90f, size.height * 0.14f))
                    drawCircle(Color.White.copy(alpha = 0.06f), radius = size.height * 0.40f, center = Offset(size.width * 0.12f, size.height * 0.96f))
                }
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.20f))
                                .specularBorder(RoundedCornerShape(14.dp), isOnGradient = true),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Encrypted backup", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("$backupStatus · Argon2id + AES-256-GCM", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f))
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (t in ItemType.entries) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.20f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    "${counts[t] ?: 0} ${t.plural.lowercase()}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onExportEncryptedClick,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = extras.brandStart),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Text("Export encrypted backup", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Zero-Permission Encrypted Google Drive Backup Card
        item {
            val cardShape = RoundedCornerShape(24.dp)
            Surface(
                shape = cardShape,
                color = extras.cardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .tintedElevation(if (extras.isDark) 0.dp else 6.dp, cardShape, extras.brandStart, ambientAlpha = 0.08f, spotAlpha = 0.14f)
                    .specularBorder(cardShape, isOnGradient = false, isDark = extras.isDark, accent = extras.brandStart),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        VibrantIconTile(
                            icon = Icons.Rounded.CloudUpload,
                            startColor = extras.brandStart,
                            endColor = extras.brandEnd,
                            size = 44.dp,
                            corner = 14.dp,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Google Drive backup", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Encrypts on your phone first — Google Drive only sees locked data.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MergePill(
                            text = "Zero internet permission",
                            bg = extras.successContainer,
                            fg = extras.onSuccessContainer,
                        )
                        if (backupOverdue) {
                            MergePill(
                                text = if (lastBackupEpochMs <= 0L) "Recommended" else "Due (>30d)",
                                bg = extras.warningContainer,
                                fg = extras.onWarningContainer,
                            )
                        } else {
                            MergePill(
                                text = "Encrypted & current",
                                bg = extras.successContainer,
                                fg = extras.onSuccessContainer,
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = onSaveToGoogleDriveClick,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Save encrypted to Google Drive", fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = onShareToGoogleDriveClick,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Share to Drive", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onPickImportClick,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Restore", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Text(
                        "Pick Google Drive from the Android save drawer, or tap Share to Drive to send your encrypted .vault.json directly. Vellum stays 100% offline with zero network permissions.",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }

        // Theme-harmonized Import Card
        item {
            val importCardShape = RoundedCornerShape(24.dp)
            Surface(
                shape = importCardShape,
                color = extras.cardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .tintedElevation(if (extras.isDark) 0.dp else 6.dp, importCardShape, extras.brandToneStart, ambientAlpha = 0.08f, spotAlpha = 0.14f)
                    .specularBorder(importCardShape, isOnGradient = false, isDark = extras.isDark, accent = extras.brandToneStart),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        VibrantIconTile(
                            icon = Icons.Rounded.UploadFile,
                            startColor = extras.brandToneStart,
                            endColor = extras.brandToneEnd,
                            size = 42.dp,
                            corner = 14.dp,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Import from any vault", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Supports Vellum JSON backups and compatible browser/password-manager CSV or JSON exports.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }

                    val dashColor = extras.brandInk.copy(alpha = 0.45f)
                    val zoneBg = extras.brandSoft
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(zoneBg)
                            .clickable(onClick = onPickImportClick),
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawRoundRect(
                                color = dashColor,
                                cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                                style = Stroke(
                                    width = 1.8.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)),
                                ),
                            )
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            VibrantIconTile(
                                icon = Icons.Rounded.UploadFile,
                                startColor = extras.brandStart,
                                endColor = extras.brandEnd,
                                size = 44.dp,
                                corner = 22.dp,
                            )
                            Text("Choose CSV or Vault backup file", style = MaterialTheme.typography.titleMedium)
                            Text("Smart-matches logins on re-import · Preserves 2FA & history", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cs.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Import from browser export", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = cs.onSurface)
                            Text(
                                "1. Export saved passwords as CSV from your browser (e.g. Chrome Settings → Password Manager → Export passwords).\n" +
                                    "2. Pick the saved CSV file above (re-imports update matched logins while preserving 2FA secrets and password history).\n" +
                                    "3. Delete the plaintext CSV file afterwards. Browser CSVs only contain logins — add or scan cards in Cards.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }

                    AnimatedVisibility(visible = importError != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                        Surface(shape = RoundedCornerShape(12.dp), color = cs.errorContainer, modifier = Modifier.fillMaxWidth()) {
                            Text(importError.orEmpty(), color = cs.onErrorContainer, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(12.dp))
                        }
                    }

                    AnimatedVisibility(visible = mergePreview != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                        mergePreview?.let { preview ->
                            Surface(shape = RoundedCornerShape(20.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(preview.fileName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(preview.sourceFormatLabel, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MergePill("+${preview.addCount} new", extras.successContainer, extras.onSuccessContainer)
                                        MergePill("${preview.updateCount} matched", extras.brandStart, Color.White)
                                        if (preview.assignedIdCount > 0) {
                                            MergePill("${preview.assignedIdCount} new IDs", extras.warningContainer, extras.onWarningContainer)
                                        }
                                        if (preview.skippedCount > 0) {
                                            MergePill("${preview.skippedCount} skipped", cs.surfaceContainerHighest, cs.onSurfaceVariant)
                                        }
                                    }
                                    if (preview.updateCount > 0) {
                                        ExpressiveSegmentedControl(
                                            options = ConflictMode.entries.map { it to it.label },
                                            selected = conflictMode,
                                            onSelect = { conflictMode = it },
                                        )
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(onClick = onCancelMerge) { Text("Cancel") }
                                        Spacer(Modifier.size(8.dp))
                                        Button(onClick = { onConfirmMerge(conflictMode) }, shape = CircleShape) { Text("Merge items", fontWeight = FontWeight.Bold) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Calm Collapsible Transfer / Export to Other Vaults
        item {
            val transferShape = RoundedCornerShape(24.dp)
            Surface(
                shape = transferShape,
                color = extras.cardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .tintedElevation(if (extras.isDark) 0.dp else 4.dp, transferShape, cs.primary, ambientAlpha = 0.06f, spotAlpha = 0.12f)
                    .specularBorder(transferShape, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { transferExpanded = !transferExpanded }.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                            VibrantIconTile(
                                icon = Icons.Rounded.SwapHoriz,
                                startColor = extras.brandToneStart,
                                endColor = extras.brandToneEnd,
                                size = 40.dp,
                                corner = 13.dp,
                            )
                            Column {
                                Text("Move to another vault", style = MaterialTheme.typography.titleMedium)
                                Text("Export compatible JSON, CSV, or plaintext", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        }
                        Icon(if (transferExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, tint = cs.onSurfaceVariant)
                    }

                    AnimatedVisibility(visible = transferExpanded) {
                        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(shape = RoundedCornerShape(16.dp), color = cs.errorContainer, modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = extras.dangerIconOnContainer, modifier = Modifier.size(18.dp))
                                    Text(
                                        "These exports are unencrypted and require your master passphrase. Do not open exported CSV files in spreadsheet apps. Formula-like metadata cells are prefixed with ' for safety. Import into your target vault right away, then delete the exported file.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onErrorContainer,
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { onExportFormatClick(ExportFormat.BITWARDEN_JSON) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) { Text("Export Bitwarden-compatible JSON") }
                            OutlinedButton(
                                onClick = { onExportFormatClick(ExportFormat.GENERIC_LOGIN_CSV) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) { Text("Export Logins CSV (browser-compatible)") }
                            Button(
                                onClick = { onExportFormatClick(ExportFormat.PLAIN_JSON) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = extras.exportDanger, contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) { Text("Export plaintext JSON", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MergePill(text: String, bg: Color, fg: Color) {
    Box(modifier = Modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
