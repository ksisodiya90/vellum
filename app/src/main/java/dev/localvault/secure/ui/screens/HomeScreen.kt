package dev.localvault.secure.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import android.os.SystemClock
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import dev.localvault.secure.clipboard.ClipboardBannerState
import dev.localvault.secure.crypto.VaultAuditReport
import dev.localvault.secure.model.CardBranding
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ItemGradient
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.VaultItem
import dev.localvault.secure.model.VaultSortOrder
import dev.localvault.secure.ui.components.BankLogoBadge
import dev.localvault.secure.ui.components.CardNetworkLogoBadge
import dev.localvault.secure.ui.components.CardTierPill
import dev.localvault.secure.ui.components.ClipboardCountdownPill
import dev.localvault.secure.ui.components.InlineCopyChip
import dev.localvault.secure.ui.components.MorphCopyIconButton
import dev.localvault.secure.ui.components.TotpLiveChip
import dev.localvault.secure.ui.components.VellumAppIcon
import dev.localvault.secure.ui.components.VibrantIconTile
import dev.localvault.secure.ui.components.itemTypeIcon
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.swatch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    items: List<VaultItem>,
    audit: VaultAuditReport,
    searchQuery: String,
    activeFilter: ItemType?,
    favoritesOnly: Boolean,
    auditFilterIds: Set<String>?,
    sortOrder: VaultSortOrder,
    clipboardBanner: ClipboardBannerState,
    revealedSecrets: Map<String, Long>,
    onSearchChange: (String) -> Unit,
    onFilterChange: (ItemType?) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onClearAuditFilter: () -> Unit,
    onCycleSort: () -> Unit,
    onLockNow: () -> Unit,
    onClearClipboard: () -> Unit,
    onCopy: (value: String, label: String) -> Unit,
    onRequestReveal: (secretKey: String, label: String) -> Unit,
    onHideSecret: (secretKey: String) -> Unit,
    onEdit: (VaultItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddNew: () -> Unit,
    onScanCard: () -> Unit,
    onLoadSamples: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val focusManager = LocalFocusManager.current

    val counts = remember(items) { ItemType.entries.associateWith { t -> items.count { it.type == t } } }
    val favCount = remember(items) { items.count { it.isFavorite } }

    val filtered = remember(items, searchQuery, activeFilter, favoritesOnly, auditFilterIds, sortOrder) {
        items.filter { item ->
            (auditFilterIds == null || item.id in auditFilterIds) &&
                (!favoritesOnly || item.isFavorite) &&
                (activeFilter == null || item.type == activeFilter) &&
                CardHelpers.matchesSearch(item, searchQuery)
        }.let { list ->
            when (sortOrder) {
                VaultSortOrder.FAVORITES_FIRST -> list.sortedByDescending { it.isFavorite }
                VaultSortOrder.NAME_ASC -> list.sortedBy { displayTitle(it).lowercase() }
                VaultSortOrder.RECENT -> list.sortedByDescending { it.updatedAt }
            }
        }
    }

    val grouped = remember(filtered) {
        ItemType.entries.mapNotNull { t -> filtered.filter { it.type == t }.takeIf { it.isNotEmpty() }?.let { t to it } }
    }

    // Distinct per-section auto gradients so the first 12 cards / passwords never share a color!
    val colorMapByType = remember(grouped) {
        grouped.associate { (type, groupItems) -> type to ItemGradient.assignDistinctMap(groupItems) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Soft refreshing aurora wash peeking gently behind the top header
        Canvas(modifier = Modifier.fillMaxWidth().height(260.dp)) {
            drawCircle(
                color = Color(0xFF19A7CE).copy(alpha = if (extras.isDark) 0.14f else 0.11f),
                radius = size.width * 0.48f,
                center = Offset(size.width * 0.10f, size.height * 0.18f),
            )
            drawCircle(
                color = Color(0xFF6B5CE0).copy(alpha = if (extras.isDark) 0.14f else 0.09f),
                radius = size.width * 0.42f,
                center = Offset(size.width * 0.88f, size.height * 0.10f),
            )
            drawCircle(
                color = Color(0xFFF4845F).copy(alpha = if (extras.isDark) 0.10f else 0.08f),
                radius = size.width * 0.34f,
                center = Offset(size.width * 0.56f, size.height * 0.52f),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 16.dp, bottom = 148.dp),
        ) {
            // Calm App-Icon-Only Header (tap the Vellum shield for a playful spring bounce!)
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        VellumAppIcon(size = 46.dp, cornerRadius = 15.dp, contentDescription = "Vellum")
                        Text(
                            "${items.size} ${if (items.size == 1) "item" else "items"} · Offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    FilledTonalIconButton(onClick = onLockNow) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Lock Vellum")
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            if (clipboardBanner.active) {
                item(key = "clip_pill") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        ClipboardCountdownPill(state = clipboardBanner, onClearNow = onClearClipboard)
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            if (auditFilterIds != null) {
                item(key = "audit_filter") {
                    Surface(
                        shape = CircleShape,
                        color = cs.tertiaryContainer,
                        contentColor = cs.onTertiaryContainer,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Showing ${auditFilterIds.size} flagged audit item(s)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                            TextButton(onClick = onClearAuditFilter) { Text("Clear") }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            // Search Pill (56dp, Scan card shortcut inside trailing edge!)
            item(key = "search") {
                Surface(
                    shape = CircleShape,
                    color = extras.cardSurface,
                    shadowElevation = if (extras.isDark) 0.dp else 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(56.dp)
                        .border(1.dp, cs.outlineVariant.copy(alpha = 0.4f), CircleShape),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = Color(0xFF0E88A8), modifier = Modifier.size(22.dp))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text("Search cards, logins, keys…", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface),
                                cursorBrush = SolidColor(Color(0xFF0E88A8)),
                                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        } else {
                            IconButton(onClick = onScanCard, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = "Scan card", tint = Color(0xFFC23676))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // Colorful Filter Chip Strip + Sort Pill
            item(key = "filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        ColorfulFilterChip(
                            label = "All",
                            count = items.size,
                            selected = activeFilter == null && !favoritesOnly,
                            startColor = Color(0xFF005F78),
                            endColor = Color(0xFF4536B8),
                        ) {
                            onFilterChange(null)
                            if (favoritesOnly) onToggleFavoritesOnly()
                        }
                    }
                    if (favCount > 0) {
                        item {
                            ColorfulFilterChip(
                                label = "Pinned",
                                count = favCount,
                                selected = favoritesOnly,
                                startColor = Color(0xFFB52F45),
                                endColor = Color(0xFFC96F0A),
                            ) { onToggleFavoritesOnly() }
                        }
                    }
                    for (type in ItemType.entries) {
                        val (s, e) = typeHeaderColors(type)
                        item(key = "chip_${type.key}") {
                            ColorfulFilterChip(
                                label = type.plural,
                                count = counts[type] ?: 0,
                                selected = activeFilter == type,
                                startColor = s,
                                endColor = e,
                            ) {
                                onFilterChange(if (activeFilter == type) null else type)
                            }
                        }
                    }
                    item {
                        ColorfulFilterChip(
                            label = sortOrder.label,
                            count = null,
                            selected = false,
                            startColor = Color(0xFF1D4354),
                            endColor = Color(0xFF2E6378),
                        ) { onCycleSort() }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }

            if (items.isEmpty()) {
                item(key = "empty") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        EmptyVaultCard(
                            title = "Your space is ready",
                            subtitle = "Scan a card offline, save colorful logins, or load dummy samples to see every gradient card.",
                            primaryLabel = "Scan card",
                            onPrimary = onScanCard,
                            secondaryLabel = "Load samples",
                            onSecondary = onLoadSamples,
                        )
                    }
                }
            } else if (filtered.isEmpty()) {
                item(key = "no_match") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        EmptyVaultCard(
                            title = "No matching items",
                            subtitle = if (searchQuery.isNotBlank()) "Nothing matched “${searchQuery.trim()}”." else "No items match the current filter.",
                            primaryLabel = if (searchQuery.isNotBlank()) "Clear search" else "Show all",
                            onPrimary = {
                                if (searchQuery.isNotBlank()) onSearchChange("")
                                else { onFilterChange(null); onClearAuditFilter() }
                            },
                        )
                    }
                }
            } else {
                grouped.forEachIndexed { groupIdx, (type, groupItems) ->
                    val (hdrStart, hdrEnd) = typeHeaderColors(type)
                    val groupColorMap = colorMapByType[type].orEmpty()

                    if (groupIdx > 0) {
                        item(key = "grp_gap_${type.key}") { Spacer(Modifier.height(22.dp)) }
                    }
                    item(key = "hdr_${type.key}") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                VibrantIconTile(
                                    icon = itemTypeIcon(type),
                                    startColor = hdrStart,
                                    endColor = hdrEnd,
                                    size = 30.dp,
                                    corner = 10.dp,
                                )
                                Text(type.plural, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(hdrStart.copy(alpha = if (extras.isDark) 0.28f else 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    groupItems.size.toString(),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                                    color = if (extras.isDark) Color.White else hdrStart,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    itemsIndexed(groupItems, key = { _, it -> it.id }) { idx, item ->
                        val isExpiring = item.id in audit.expiredCardIds || item.id in audit.expiringSoonCardIds
                        val isExpired = item.id in audit.expiredCardIds
                        val gradient = groupColorMap[item.id] ?: ItemGradient.pickForItem(item.colorKey, item.id, idx)

                        Box(
                            modifier = Modifier
                                .animateItem(
                                    fadeInSpec = ExpressiveMotion.defaultEffects(),
                                    placementSpec = ExpressiveMotion.defaultSpatial(),
                                    fadeOutSpec = ExpressiveMotion.fastEffects(),
                                )
                                .padding(horizontal = 16.dp),
                        ) {
                            Column {
                                when (item.type) {
                                    ItemType.CARD -> CreditCardGradientTile(
                                        item = item,
                                        gradient = gradient,
                                        isExpired = isExpired,
                                        isExpiringSoon = isExpiring && !isExpired,
                                        revealedSecrets = revealedSecrets,
                                        onCopy = onCopy,
                                        onRequestReveal = onRequestReveal,
                                        onHideSecret = onHideSecret,
                                        onEdit = { onEdit(item) },
                                    )
                                    ItemType.LOGIN -> LoginGradientCard(
                                        item = item,
                                        gradient = gradient,
                                        onCopy = onCopy,
                                        onEdit = { onEdit(item) },
                                    )
                                    ItemType.PIN -> PinGradientCard(
                                        item = item,
                                        gradient = gradient,
                                        revealedSecrets = revealedSecrets,
                                        onCopy = onCopy,
                                        onRequestReveal = onRequestReveal,
                                        onHideSecret = onHideSecret,
                                        onEdit = { onEdit(item) },
                                    )
                                    ItemType.KEY -> KeyGradientCard(
                                        item = item,
                                        gradient = gradient,
                                        onCopy = onCopy,
                                        onEdit = { onEdit(item) },
                                    )
                                    ItemType.NOTE -> NoteGradientCard(
                                        item = item,
                                        gradient = gradient,
                                        isDark = extras.isDark,
                                        onCopy = onCopy,
                                        onEdit = { onEdit(item) },
                                    )
                                }
                                if (idx < groupItems.lastIndex) {
                                    Spacer(Modifier.height(if (item.type == ItemType.CARD) 12.dp else 10.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun typeHeaderColors(type: ItemType): Pair<Color, Color> = when (type) {
    ItemType.CARD -> Color(0xFF12429E) to Color(0xFF0E88A8)
    ItemType.LOGIN -> Color(0xFF4536B8) to Color(0xFFC23676)
    ItemType.PIN -> Color(0xFF212D7D) to Color(0xFF0E88A8)
    ItemType.KEY -> Color(0xFFA84705) to Color(0xFFC96F0A)
    ItemType.NOTE -> Color(0xFF0A6048) to Color(0xFF2E8540)
}

private fun displayTitle(item: VaultItem): String = when (item.type) {
    ItemType.CARD -> item.nickname.ifBlank { item.network.ifBlank { "Untitled card" } }
    ItemType.LOGIN -> item.site.ifBlank { CardHelpers.displayHost(item.url).ifBlank { "Untitled login" } }
    ItemType.PIN -> item.label.ifBlank { item.pinApp.ifBlank { "Untitled PIN" } }
    ItemType.KEY -> item.label.ifBlank { "Untitled key" }
    ItemType.NOTE -> CardHelpers.noteTitleAndBody(item.text).first
}

@Composable
private fun ColorfulFilterChip(
    label: String,
    count: Int?,
    selected: Boolean,
    startColor: Color,
    endColor: Color,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, ExpressiveMotion.fastSpatial(), label = "cfS")
    val corner by animateDpAsState(if (selected) 20.dp else 12.dp, ExpressiveMotion.fastSpatial(), label = "cfC")
    val fg by animateColorAsState(if (selected) Color.White else cs.onSurfaceVariant, ExpressiveMotion.fastEffects(), label = "cfF")

    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .scale(scale)
            .clip(RoundedCornerShape(corner))
            .then(
                if (selected) {
                    Modifier.background(Brush.linearGradient(listOf(startColor, endColor)))
                } else {
                    Modifier
                        .background(cs.surfaceContainerLow)
                        .border(1.dp, cs.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(corner))
                },
            )
            .clickable(interactionSource = interaction, indication = ripple(color = if (selected) Color.White else startColor), onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        if (count != null) {
            Text(
                count.toString(),
                color = if (selected) Color.White.copy(alpha = 0.92f) else startColor,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

/** Standalone tactile credit card gradient tile with interactive number peek & frosted copy pills. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreditCardGradientTile(
    item: VaultItem,
    gradient: ItemGradient,
    isExpired: Boolean,
    isExpiringSoon: Boolean,
    revealedSecrets: Map<String, Long>,
    onCopy: (String, String) -> Unit,
    onRequestReveal: (String, String) -> Unit,
    onHideSecret: (String) -> Unit,
    onEdit: () -> Unit,
) {
    val sw = gradient.swatch()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, ExpressiveMotion.fastSpatial(), label = "cardS")
    var peekNumber by remember(item.id) { mutableStateOf(false) }

    val bank = remember(item.bankKey, item.nickname) {
        CardBranding.findBank(item.bankKey) ?: CardBranding.detectBankFromText(item.nickname)
    }
    val resolvedTierKey = remember(item.cardTier, item.nickname) {
        item.cardTier.ifBlank { CardBranding.detectTierFromText(item.nickname)?.key.orEmpty() }
    }
    val digits = CardHelpers.digitsOnly(item.number)
    val last4 = item.last4.ifBlank { digits.takeLast(4) }
    val displayNumber = when {
        peekNumber && digits.isNotEmpty() -> CardHelpers.formatCardFours(digits)
        last4.isNotBlank() -> "••••  ••••  ••••  $last4"
        else -> "••••  ••••  ••••  ••••"
    }
    val primaryVal = if (item.number.isNotBlank()) CardHelpers.formatCardFours(item.number) else item.last4
    val primaryLabel = if (item.number.isNotBlank()) "Card number" else "Last 4 digits"

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(sw.start, sw.end)))
            .clickable(interactionSource = interaction, indication = ripple(color = Color.White), onClick = onEdit),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.11f), radius = size.height * 0.65f, center = Offset(size.width * 0.94f, size.height * 0.10f))
            drawCircle(Color.White.copy(alpha = 0.06f), radius = size.height * 0.48f, center = Offset(size.width * 0.08f, size.height * 0.94f))
        }
        Column(modifier = Modifier.padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (bank != null) {
                    BankLogoBadge(bank = bank, size = 38.dp, corner = 11.dp)
                } else {
                    // EMV gold chip when no bank selected
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 26.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFFAD97B), Color(0xFFD9A33A)))),
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val lc = Color(0xFF9C6D16).copy(alpha = 0.45f)
                            drawLine(lc, Offset(0f, size.height * 0.36f), Offset(size.width, size.height * 0.36f), 1.dp.toPx())
                            drawLine(lc, Offset(0f, size.height * 0.64f), Offset(size.width, size.height * 0.64f), 1.dp.toPx())
                            drawLine(lc, Offset(size.width * 0.34f, 0f), Offset(size.width * 0.34f, size.height), 1.dp.toPx())
                            drawLine(lc, Offset(size.width * 0.66f, 0f), Offset(size.width * 0.66f, size.height), 1.dp.toPx())
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            displayTitle(item),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (item.isFavorite) {
                            Icon(Icons.Rounded.Star, contentDescription = "Pinned", tint = Color(0xFFFFE082), modifier = Modifier.size(15.dp))
                        }
                    }
                    val sub = buildList {
                        bank?.let { add(it.shortName) }
                        if (item.billDate.isNotBlank()) add("Bill ${item.billDate}")
                        if (item.dueDate.isNotBlank()) add("Due ${item.dueDate}")
                    }.joinToString(" · ")
                    if (sub.isNotEmpty()) {
                        Text(sub, color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    CardNetworkLogoBadge(network = item.network, compact = true)
                    CardTierPill(tierKey = resolvedTierKey)
                }
                MorphCopyIconButton("Copy $primaryLabel", onCopy = { onCopy(primaryVal, primaryLabel) }, onGradient = true)
            }

            // Card number row with EMV chip (when bank logo is in header) + interactive Peek Eye toggle!
            Row(
                modifier = Modifier.fillMaxWidth().padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (bank != null) {
                    Box(
                        modifier = Modifier
                            .size(width = 30.dp, height = 21.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFFAD97B), Color(0xFFD9A33A)))),
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val lc = Color(0xFF9C6D16).copy(alpha = 0.45f)
                            drawLine(lc, Offset(0f, size.height * 0.36f), Offset(size.width, size.height * 0.36f), 0.9.dp.toPx())
                            drawLine(lc, Offset(0f, size.height * 0.64f), Offset(size.width, size.height * 0.64f), 0.9.dp.toPx())
                            drawLine(lc, Offset(size.width * 0.34f, 0f), Offset(size.width * 0.34f, size.height), 0.9.dp.toPx())
                            drawLine(lc, Offset(size.width * 0.66f, 0f), Offset(size.width * 0.66f, size.height), 0.9.dp.toPx())
                        }
                    }
                }
                Text(
                    text = displayNumber,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp,
                    letterSpacing = 0.7.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isExpired || isExpiringSoon) {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(CircleShape)
                            .background(if (isExpired) Color(0xFFFFDAD6) else Color(0xFFFFF0C2))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            if (isExpired) "Expired" else "Soon",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isExpired) Color(0xFF690005) else Color(0xFF5A3700),
                        )
                    }
                }
                if (digits.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.20f))
                            .clickable { peekNumber = !peekNumber },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (peekNumber) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (peekNumber) "Hide card number" else "Peek card number",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Frosted quick-copy chips straight on the card!
            FlowRow(
                modifier = Modifier.padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (item.number.isNotBlank()) {
                    InlineCopyChip(if (last4.isNotBlank()) "•••• $last4" else "Number", { onCopy(CardHelpers.formatCardFours(item.number), "Card number") }, null, true, onGradient = true)
                }
                if (item.expiry.isNotBlank()) {
                    val exp = CardHelpers.normalizeExpiry(item.expiry).ifEmpty { item.expiry }
                    InlineCopyChip(exp, { onCopy(exp, "Expiry") }, "Exp", true, onGradient = true)
                }
                if (item.cvv.isNotBlank()) {
                    val cvvKey = "${item.id}:cvv"
                    ProtectedSecretChip(
                        hint = "CVV",
                        secret = item.cvv,
                        deadlineElapsedMs = revealedSecrets[cvvKey],
                        onUnlock = { onRequestReveal(cvvKey, "${displayTitle(item)} · CVV") },
                        onHide = { onHideSecret(cvvKey) },
                        onCopy = { onCopy(item.cvv, "CVV") },
                    )
                }
                if (item.pin.isNotBlank()) {
                    val pinKey = "${item.id}:pin"
                    ProtectedSecretChip(
                        hint = "PIN",
                        secret = item.pin,
                        deadlineElapsedMs = revealedSecrets[pinKey],
                        onUnlock = { onRequestReveal(pinKey, "${displayTitle(item)} · Card PIN") },
                        onHide = { onHideSecret(pinKey) },
                        onCopy = { onCopy(item.pin, "Card PIN") },
                    )
                }
                if (item.name.isNotBlank()) InlineCopyChip(item.name, { onCopy(item.name, "Name") }, onGradient = true)
            }
        }
    }
}

/**
 * Step-up protected inline chip for Card CVV & Card PIN.
 * Locked: displays Lock icon + starred mask; tapping requests re-auth.
 * Revealed: shows actual digits IN PLACE for 20s with live countdown, tap-to-copy, and instant hide.
 */
@Composable
private fun ProtectedSecretChip(
    hint: String,
    secret: String,
    deadlineElapsedMs: Long?,
    onUnlock: () -> Unit,
    onHide: () -> Unit,
    onCopy: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var nowMs by remember(deadlineElapsedMs) { mutableStateOf(SystemClock.elapsedRealtime()) }
    var copied by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(deadlineElapsedMs) {
        if (deadlineElapsedMs == null) return@LaunchedEffect
        while (true) {
            val cur = SystemClock.elapsedRealtime()
            nowMs = cur
            if (cur >= deadlineElapsedMs) break
            delay(400L)
        }
    }

    val remSec = deadlineElapsedMs?.let { dl ->
        val diff = dl - nowMs
        if (diff > 0L) ((diff + 999L) / 1000L).toInt().coerceAtLeast(1) else null
    }

    if (remSec == null) {
        // Fixed-width mask avoids leaking CVV (3 vs 4) or PIN (4 vs 6) length on locked cards.
        val mask = if (hint == "CVV") "•••" else "••••"
        Row(
            modifier = Modifier
                .heightIn(min = 36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.20f))
                .clickable(onClick = onUnlock)
                .padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = "Locked $hint", tint = Color.White, modifier = Modifier.size(13.dp))
            Text(hint, color = Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            Text(mask, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
    } else {
        Row(
            modifier = Modifier
                .heightIn(min = 36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFFD6FBE2))
                .padding(start = 10.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        if (SystemClock.elapsedRealtime() < deadlineElapsedMs) {
                            onCopy()
                            copied = true
                            scope.launch { delay(1400L); copied = false }
                        } else {
                            onHide()
                        }
                    }
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = "Copy $hint",
                    tint = Color(0xFF06391C),
                    modifier = Modifier.size(13.dp),
                )
                Text(hint, color = Color(0xFF0A552A), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    secret,
                    color = Color(0xFF06391C),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.6.sp,
                )
                Text(
                    "${remSec}s",
                    color = Color(0xFF0A552A).copy(alpha = 0.82f),
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF06391C).copy(alpha = 0.12f))
                    .clickable(onClick = onHide),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.VisibilityOff, contentDescription = "Hide $hint", tint = Color(0xFF06391C), modifier = Modifier.size(14.dp))
            }
        }
    }
}

/** Standalone gradient card for UPI, ATM, mPIN, locker & other 4–12 digit PINs with in-place step-up reveal. */
@Composable
private fun PinGradientCard(
    item: VaultItem,
    gradient: ItemGradient,
    revealedSecrets: Map<String, Long>,
    onCopy: (String, String) -> Unit,
    onRequestReveal: (String, String) -> Unit,
    onHideSecret: (String) -> Unit,
    onEdit: () -> Unit,
) {
    val sw = gradient.swatch()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, ExpressiveMotion.fastSpatial(), label = "pinS")

    val pinKey = "${item.id}:pin"
    val deadline = revealedSecrets[pinKey]
    var nowMs by remember(deadline) { mutableStateOf(SystemClock.elapsedRealtime()) }

    androidx.compose.runtime.LaunchedEffect(deadline) {
        if (deadline == null) return@LaunchedEffect
        while (true) {
            val cur = SystemClock.elapsedRealtime()
            nowMs = cur
            if (cur >= deadline) break
            delay(300L)
        }
    }

    val remMs = deadline?.let { (it - nowMs).coerceAtLeast(0L) } ?: 0L
    val isRevealed = deadline != null && remMs > 0L
    val remSec = ((remMs + 999L) / 1000L).toInt().coerceAtLeast(1)
    val fraction = (remMs / 20_000f).coerceIn(0f, 1f)
    val title = displayTitle(item)
    val bank = remember(item.bankKey, item.pinApp, item.label) {
        CardBranding.findBank(item.bankKey)
            ?: CardBranding.detectBankFromText(item.pinApp)
            ?: CardBranding.detectBankFromText(item.label)
    }
    // Fixed-width mask avoids leaking PIN length while locked.
    val maskedDigits = "• • • •"
    val revealedDigits = item.pin.toCharArray().joinToString(" ")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(sw.start, sw.end)))
            .clickable(interactionSource = interaction, indication = ripple(color = Color.White), onClick = onEdit),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.11f), radius = size.height * 0.78f, center = Offset(size.width * 0.94f, size.height * 0.18f))
        }
        Column(modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                if (bank != null) {
                    BankLogoBadge(bank = bank, size = 44.dp, corner = 13.dp)
                } else {
                    Box(
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = 0.24f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Pin, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (item.isFavorite) Icon(Icons.Rounded.Star, contentDescription = "Pinned", tint = Color(0xFFFFE082), modifier = Modifier.size(15.dp))
                    }
                    if (item.pinApp.isNotBlank()) {
                        Text(item.pinApp, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.86f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (isRevealed) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f))
                            .clickable { onHideSecret(pinKey) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.VisibilityOff, contentDescription = "Hide PIN", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                    MorphCopyIconButton("Copy PIN", onCopy = {
                        if (SystemClock.elapsedRealtime() < deadline) onCopy(item.pin, "PIN")
                        else onHideSecret(pinKey)
                    }, onGradient = true)
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f))
                            .clickable { onRequestReveal(pinKey, "$title · PIN") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Unlock PIN", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
            }

            if (isRevealed) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFD6FBE2))
                        .clickable {
                            if (SystemClock.elapsedRealtime() < deadline) onCopy(item.pin, "PIN")
                            else onHideSecret(pinKey)
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = revealedDigits,
                            color = Color(0xFF06391C),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            letterSpacing = 1.5.sp,
                        )
                        Text(
                            text = "Tap to copy · ${remSec}s",
                            color = Color(0xFF0A552A),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(Color(0xFF06391C).copy(alpha = 0.14f))) {
                        Box(modifier = Modifier.fillMaxWidth(fraction).height(3.dp).clip(CircleShape).background(Color(0xFF0A6048)))
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.20f))
                        .clickable { onRequestReveal(pinKey, "$title · PIN") }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = maskedDigits,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = 1.2.sp,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = Color.White.copy(alpha = 0.90f), modifier = Modifier.size(15.dp))
                        Text("Verify to reveal", color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/** Individual single-color gradient card for each Password / Login! */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoginGradientCard(
    item: VaultItem,
    gradient: ItemGradient,
    onCopy: (String, String) -> Unit,
    onEdit: () -> Unit,
) {
    val sw = gradient.swatch()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, ExpressiveMotion.fastSpatial(), label = "lgS")

    val title = displayTitle(item)
    val initial = title.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "L"
    val host = CardHelpers.displayHost(item.url)
    val primaryVal = item.password.ifEmpty { item.username.ifEmpty { item.url } }
    val primaryLabel = when {
        item.password.isNotEmpty() -> "Password"
        item.username.isNotEmpty() -> "Username"
        else -> "URL"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(sw.start, sw.end)))
            .clickable(interactionSource = interaction, indication = ripple(color = Color.White), onClick = onEdit),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.11f), radius = size.height * 0.75f, center = Offset(size.width * 0.95f, size.height * 0.15f))
        }
        Column(modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = 0.24f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(initial, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (item.isFavorite) Icon(Icons.Rounded.Star, contentDescription = "Pinned", tint = Color(0xFFFFE082), modifier = Modifier.size(15.dp))
                    }
                    if (host.isNotBlank()) {
                        Text(host, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.86f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                MorphCopyIconButton("Copy $primaryLabel", onCopy = { onCopy(primaryVal, primaryLabel) }, onGradient = true)
            }

            FlowRow(
                modifier = Modifier.padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (item.username.isNotBlank()) InlineCopyChip(item.username.take(24), { onCopy(item.username, "Username") }, "User", onGradient = true)
                if (item.password.isNotEmpty()) InlineCopyChip("••••••", { onCopy(item.password, "Password") }, "Pass", true, onGradient = true)
                if (item.totpSecret.isNotBlank()) TotpLiveChip(item.totpSecret, onGradient = true) { code -> onCopy(code, "2FA code") }
                if (item.url.isNotBlank()) InlineCopyChip("URL", { onCopy(item.url, "URL") }, onGradient = true)
            }
        }
    }
}

/** Individual single-color gradient card for API / recovery keys. */
@Composable
private fun KeyGradientCard(
    item: VaultItem,
    gradient: ItemGradient,
    onCopy: (String, String) -> Unit,
    onEdit: () -> Unit,
) {
    val sw = gradient.swatch()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, ExpressiveMotion.fastSpatial(), label = "kyS")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(sw.start, sw.end)))
            .clickable(interactionSource = interaction, indication = ripple(color = Color.White), onClick = onEdit),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.11f), radius = size.height * 0.8f, center = Offset(size.width * 0.95f, size.height * 0.18f))
        }
        Column(modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(topStart = 16.dp, topEnd = 6.dp, bottomEnd = 16.dp, bottomStart = 6.dp)).background(Color.White.copy(alpha = 0.24f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(displayTitle(item), style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (item.isFavorite) Icon(Icons.Rounded.Star, contentDescription = "Pinned", tint = Color(0xFFFFE082), modifier = Modifier.size(15.dp))
                    }
                    Text(CardHelpers.maskKeyPreview(item.value), style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = Color.White.copy(alpha = 0.86f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                MorphCopyIconButton("Copy key", onCopy = { onCopy(item.value, "Key") }, onGradient = true)
            }
            if (item.value.isNotEmpty()) {
                InlineCopyChip(CardHelpers.maskKeyPreview(item.value), { onCopy(item.value, "Key") }, "Copy", true, onGradient = true)
            }
        }
    }
}

/** Cheerful pastel-rich note card with crisp high-contrast ink in both light and dark modes. */
@Composable
private fun NoteGradientCard(
    item: VaultItem,
    gradient: ItemGradient,
    isDark: Boolean,
    onCopy: (String, String) -> Unit,
    onEdit: () -> Unit,
) {
    val sw = gradient.swatch()
    val bgStart = if (isDark) sw.noteDarkStart else sw.noteLightStart
    val bgEnd = if (isDark) sw.noteDarkEnd else sw.noteLightEnd
    val ink = if (isDark) Color.White else sw.noteLightInk
    val iconBg = if (isDark) Color.White.copy(alpha = 0.20f) else sw.start.copy(alpha = 0.14f)
    val iconFg = if (isDark) Color.White else sw.start

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, ExpressiveMotion.fastSpatial(), label = "ntS")
    val (title, body) = CardHelpers.noteTitleAndBody(item.text)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(bgStart, bgEnd)))
            .border(1.dp, (if (isDark) Color.White else sw.start).copy(alpha = 0.16f), RoundedCornerShape(22.dp))
            .clickable(interactionSource = interaction, indication = ripple(color = iconFg), onClick = onEdit),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(modifier = Modifier.size(44.dp).clip(CircleShape).background(iconBg), contentAlignment = Alignment.Center) {
                Icon(itemTypeIcon(ItemType.NOTE), contentDescription = null, tint = iconFg, modifier = Modifier.size(21.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (item.isFavorite) Icon(Icons.Rounded.Star, contentDescription = "Pinned", tint = if (isDark) Color(0xFFFFE082) else Color(0xFFA84705), modifier = Modifier.size(15.dp))
                }
                if (body.isNotBlank()) {
                    Text(body, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.80f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            MorphCopyIconButton("Copy Note", onCopy = { onCopy(item.text, "Note") }, onGradient = isDark)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyVaultCard(
    title: String,
    subtitle: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    Surface(shape = RoundedCornerShape(28.dp), color = extras.cardSurface, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 34.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Playful mini fan of colorful dots around the Vellum icon
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFB52F45), Color(0xFFC96F0A)))))
                VellumAppIcon(size = 66.dp, cornerRadius = 21.dp, contentDescription = null)
                Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF4536B8), Color(0xFF0E88A8)))))
            }
            Text(title, style = MaterialTheme.typography.headlineSmall, color = cs.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onPrimary, shape = CircleShape) { Text(primaryLabel, fontWeight = FontWeight.Bold) }
                if (secondaryLabel != null && onSecondary != null) {
                    FilledTonalButton(onClick = onSecondary, shape = CircleShape) { Text(secondaryLabel, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}
