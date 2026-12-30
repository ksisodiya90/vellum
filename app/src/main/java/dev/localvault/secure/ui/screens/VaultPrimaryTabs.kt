package dev.localvault.secure.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.localvault.secure.clipboard.ClipboardBannerState
import dev.localvault.secure.crypto.VaultAuditReport
import dev.localvault.secure.model.CardBranding
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ItemGradient
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.VaultItem
import dev.localvault.secure.model.VaultSection
import dev.localvault.secure.model.VaultSortOrder
import dev.localvault.secure.ui.components.ClipboardCountdownPill
import dev.localvault.secure.ui.components.VibrantIconTile
import dev.localvault.secure.ui.components.itemTypeIcon
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.LocalVaultShapes
import dev.localvault.secure.ui.theme.specularBorder
import dev.localvault.secure.ui.theme.tintedElevation
import kotlinx.coroutines.launch

/**
 * Dedicated Cards primary tab reusing all v4.0.0 gradient card tiles, billing strip,
 * issuer/type/expiring filters, and step-up CVV/PIN reveal controls.
 */
@Composable
fun CardsTabContent(
    items: List<VaultItem>,
    audit: VaultAuditReport,
    searchQuery: String,
    sortOrder: VaultSortOrder,
    clipboardBanner: ClipboardBannerState,
    revealedSecrets: Map<String, Long>,
    onSearchChange: (String) -> Unit,
    onCycleSort: () -> Unit,
    onClearClipboard: () -> Unit,
    onCopy: (String, String) -> Unit,
    onRequestReveal: (String, String) -> Unit,
    onHideSecret: (String) -> Unit,
    onPeekChanged: (Boolean) -> Unit,
    onEdit: (VaultItem) -> Unit,
    onAddCard: () -> Unit,
    onScanCard: () -> Unit,
    onOpenBrowserImport: () -> Unit,
    onLoadSamples: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val focusManager = LocalFocusManager.current

    var cardSubFilter by remember { mutableStateOf("ALL") }

    val cards = remember(items) { items.filter { it.type == ItemType.CARD } }
    val cardsWithPin = remember(cards) { cards.filter { it.pin.isNotBlank() } }
    val expiringCardSet = remember(audit) { (audit.expiredCardIds + audit.expiringSoonCardIds).toSet() }
    val cardColors = remember(cards) { ItemGradient.assignDistinctMap(cards) }

    val issuerOpts = remember(cards) {
        cards.mapNotNull { CardBranding.displayIssuerName(it.bankKey).takeIf { n -> n.isNotBlank() } }.distinct()
    }
    val typeOpts = remember(cards) {
        cards.mapNotNull { it.network.takeIf { n -> n.isNotBlank() } }.distinct()
    }

    fun sortList(list: List<VaultItem>): List<VaultItem> = when (sortOrder) {
        VaultSortOrder.FAVORITES_FIRST -> list.sortedByDescending { it.isFavorite }
        VaultSortOrder.NAME_ASC -> list.sortedBy { displayTitle(it).lowercase() }
        VaultSortOrder.RECENT -> list.sortedByDescending { it.updatedAt }
    }

    val filteredCards = remember(cards, searchQuery, cardSubFilter, sortOrder, expiringCardSet) {
        sortList(
            cards.filter { card ->
                CardHelpers.matchesSearch(card, searchQuery) && when {
                    cardSubFilter == "EXPIRING" -> card.id in expiringCardSet
                    cardSubFilter.startsWith("ISSUER:") -> {
                        val iName = cardSubFilter.removePrefix("ISSUER:")
                        CardBranding.displayIssuerName(card.bankKey).equals(iName, ignoreCase = true)
                    }
                    cardSubFilter.startsWith("TYPE:") -> card.network.equals(cardSubFilter.removePrefix("TYPE:"), ignoreCase = true)
                    else -> true
                }
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (clipboardBanner.active) {
            item(key = "ct_clip") {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    ClipboardCountdownPill(state = clipboardBanner, onClearNow = onClearClipboard)
                }
            }
        }

        // Search Bar
        item(key = "ct_search") {
            val accent = extras.brandInk
            val shapes = LocalVaultShapes.current
            Surface(
                shape = shapes.searchBar,
                color = extras.cardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(52.dp)
                    .tintedElevation(if (extras.isDark) 0.dp else 4.dp, shapes.searchBar, accent, ambientAlpha = 0.08f, spotAlpha = 0.14f)
                    .specularBorder(shapes.searchBar, isOnGradient = false, isDark = extras.isDark, accent = accent),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text("Search cards, issuers, last 4…", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface),
                            cursorBrush = SolidColor(accent),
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
                            Icon(Icons.Rounded.CameraAlt, contentDescription = "Scan card", tint = accent)
                        }
                    }
                }
            }
        }

        // Card Wallet Hero Banner
        item(key = "ct_hero") {
            val badges = buildList {
                if (issuerOpts.isNotEmpty()) add("${issuerOpts.size} ${if (issuerOpts.size == 1) "issuer" else "issuers"}")
                if (typeOpts.isNotEmpty()) add(typeOpts.take(3).joinToString(" · "))
                if (cardsWithPin.isNotEmpty()) add("${cardsWithPin.size} with PIN")
                if (expiringCardSet.isNotEmpty()) add("${expiringCardSet.size} expiring")
            }
            SectionHeroBanner(
                section = VaultSection.CARDS,
                title = "Card Wallet",
                subtitle = "Gradient cards with masked numbers & step-up CVV/PIN reveal.",
                count = cards.size,
                badges = badges,
                primaryActionLabel = "Scan card",
                onPrimaryAction = onScanCard,
                secondaryActionLabel = "Add card",
                onSecondaryAction = onAddCard,
            )
        }

        if (cards.any { it.billDate.isNotBlank() || it.dueDate.isNotBlank() }) {
            item(key = "ct_dates") {
                UpcomingCardDatesStrip(cards = cards, onEditCard = onEdit)
            }
        }

        if (cards.isNotEmpty()) {
            item(key = "ct_filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        ColorfulFilterChip("All", cards.size, cardSubFilter == "ALL", extras.brandStart, extras.brandEnd) { cardSubFilter = "ALL" }
                    }
                    if (expiringCardSet.isNotEmpty()) {
                        item {
                            ColorfulFilterChip("Expiring", expiringCardSet.size, cardSubFilter == "EXPIRING", extras.exportDanger, extras.accentStart) {
                                cardSubFilter = if (cardSubFilter == "EXPIRING") "ALL" else "EXPIRING"
                            }
                        }
                    }
                    issuerOpts.forEach { issuerName ->
                        item(key = "cti_$issuerName") {
                            ColorfulFilterChip(issuerName, null, cardSubFilter == "ISSUER:$issuerName", extras.brandStart, extras.brandToneEnd) {
                                cardSubFilter = if (cardSubFilter == "ISSUER:$issuerName") "ALL" else "ISSUER:$issuerName"
                            }
                        }
                    }
                    typeOpts.forEach { cType ->
                        item(key = "ctt_$cType") {
                            ColorfulFilterChip(cType, null, cardSubFilter == "TYPE:$cType", extras.brandToneStart, extras.brandToneEnd) {
                                cardSubFilter = if (cardSubFilter == "TYPE:$cType") "ALL" else "TYPE:$cType"
                            }
                        }
                    }
                    item {
                        ColorfulFilterChip(sortOrder.label, null, false, extras.brandToneStart, extras.brandToneEnd) { onCycleSort() }
                    }
                }
            }
        }

        if (filteredCards.isEmpty()) {
            item(key = "ct_empty") {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    EmptyVaultCard(
                        title = if (items.isEmpty()) "Welcome to Vellum" else if (cards.isEmpty()) "No cards yet" else "No matching cards",
                        subtitle = when {
                            items.isEmpty() -> "Scan a card offline with your camera, import a browser CSV, or load sample items to explore."
                            cards.isEmpty() -> "Scan a card offline with your camera or enter details manually."
                            else -> "Try clearing your search or filter."
                        },
                        primaryLabel = if (cards.isEmpty()) "Scan card" else "Clear filter",
                        onPrimary = { if (cards.isEmpty()) onScanCard() else { cardSubFilter = "ALL"; onSearchChange("") } },
                        secondaryLabel = when {
                            items.isEmpty() -> "Import CSV"
                            cards.isEmpty() -> "Add card"
                            else -> null
                        },
                        onSecondary = when {
                            items.isEmpty() -> onOpenBrowserImport
                            cards.isEmpty() -> onAddCard
                            else -> null
                        },
                    )
                }
                if (items.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = onLoadSamples) { Text("Load sample items") }
                    }
                }
            }
        } else {
            itemsIndexed(filteredCards, key = { _, it -> "ct_${it.id}" }) { idx, card ->
                val isExpired = card.id in audit.expiredCardIds
                val isSoon = card.id in audit.expiringSoonCardIds && !isExpired
                Box(Modifier.padding(horizontal = 16.dp)) {
                    CreditCardGradientTile(
                        item = card,
                        gradient = cardColors[card.id] ?: ItemGradient.pickForItem(card.colorKey, card.id, idx),
                        isExpired = isExpired,
                        isExpiringSoon = isSoon,
                        revealedSecrets = revealedSecrets,
                        onCopy = onCopy,
                        onRequestReveal = onRequestReveal,
                        onHideSecret = onHideSecret,
                        onPeekChanged = onPeekChanged,
                        onEdit = { onEdit(card) },
                    )
                }
            }
        }
    }
}

/**
 * More primary tab housing Keys, Notes (2-col pastel grid), Pinned favorites,
 * Card Scanner shortcut, and global search across every item type.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MoreTabContent(
    items: List<VaultItem>,
    audit: VaultAuditReport,
    searchQuery: String,
    auditFilterIds: Set<String>?,
    sortOrder: VaultSortOrder,
    clipboardBanner: ClipboardBannerState,
    revealedSecrets: Map<String, Long>,
    onSearchChange: (String) -> Unit,
    onClearAuditFilter: () -> Unit,
    onCycleSort: () -> Unit,
    onClearClipboard: () -> Unit,
    onCopy: (String, String) -> Unit,
    onRequestReveal: (String, String) -> Unit,
    onHideSecret: (String) -> Unit,
    onPeekChanged: (Boolean) -> Unit,
    onEdit: (VaultItem) -> Unit,
    onAddOfType: (ItemType) -> Unit,
    onScanCard: () -> Unit,
    onJumpToCards: () -> Unit,
    onJumpToPins: () -> Unit,
    onJumpToLogins: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val cards = remember(items) { items.filter { it.type == ItemType.CARD } }
    val standalonePins = remember(items) { items.filter { it.type == ItemType.PIN } }
    val cardsWithPin = remember(cards) { cards.filter { it.pin.isNotBlank() } }
    val logins = remember(items) { items.filter { it.type == ItemType.LOGIN } }
    val keys = remember(items) { items.filter { it.type == ItemType.KEY } }
    val notes = remember(items) { items.filter { it.type == ItemType.NOTE } }
    val pinnedItems = remember(items) { items.filter { it.isFavorite } }

    val colorMapByType = remember(items) {
        ItemType.entries.associateWith { t -> ItemGradient.assignDistinctMap(items.filter { it.type == t }) }
    }

    fun sortList(list: List<VaultItem>): List<VaultItem> = when (sortOrder) {
        VaultSortOrder.FAVORITES_FIRST -> list.sortedByDescending { it.isFavorite }
        VaultSortOrder.NAME_ASC -> list.sortedBy { displayTitle(it).lowercase() }
        VaultSortOrder.RECENT -> list.sortedByDescending { it.updatedAt }
    }

    val isSearchingAll = searchQuery.isNotBlank() || auditFilterIds != null
    val filteredAll = remember(items, searchQuery, auditFilterIds, sortOrder) {
        items.filter { item ->
            (auditFilterIds == null || item.id in auditFilterIds) &&
                CardHelpers.matchesSearch(item, searchQuery)
        }.let(::sortList)
    }
    val groupedAll = remember(filteredAll) {
        ItemType.entries.mapNotNull { t -> filteredAll.filter { it.type == t }.takeIf { it.isNotEmpty() }?.let { t to it } }
    }

    val bentoMetas = remember(keys, notes, pinnedItems, cards, standalonePins, cardsWithPin, logins) {
        listOf(
            SectionMeta(VaultSection.KEYS, keys.size, if (keys.isEmpty()) "API & recovery keys" else "Masked 1-tap copy"),
            SectionMeta(VaultSection.NOTES, notes.size, if (notes.isEmpty()) "Wi-Fi & locker codes" else "Pastel note grid"),
            SectionMeta(VaultSection.PINNED, pinnedItems.size, if (pinnedItems.isEmpty()) "Star favorites" else "Quick access"),
            SectionMeta(VaultSection.CARDS, cards.size, "Open Card Wallet"),
            SectionMeta(VaultSection.PINS, standalonePins.size + cardsWithPin.size, "UPI, ATM & Card PINs"),
            SectionMeta(VaultSection.LOGINS, logins.size, "Passwords & Autofill"),
        )
    }

    val notePairs = remember(notes, colorMapByType, sortOrder) {
        val sorted = sortList(notes)
        val noteColors = colorMapByType[ItemType.NOTE].orEmpty()
        sorted.mapIndexed { idx, item ->
            item to (noteColors[item.id] ?: ItemGradient.pickForItem(item.colorKey, item.id, idx))
        }.chunked(2)
    }

    val baseOffset = (if (clipboardBanner.active) 1 else 0) + (if (auditFilterIds != null) 1 else 0)
    val keysHeaderIdx = baseOffset + 3 // search + bento_hdr + bento
    val notesHeaderIdx = keysHeaderIdx + 1 + keys.size.coerceAtLeast(1)
    val pinnedHeaderIdx = notesHeaderIdx + 1 + notePairs.size.coerceAtLeast(1)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (clipboardBanner.active) {
            item(key = "mt_clip") {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    ClipboardCountdownPill(state = clipboardBanner, onClearNow = onClearClipboard)
                }
            }
        }

        if (auditFilterIds != null) {
            item(key = "mt_audit_filter") {
                val shapes = LocalVaultShapes.current
                Surface(
                    shape = shapes.panel,
                    color = cs.tertiaryContainer,
                    contentColor = cs.onTertiaryContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).specularBorder(shapes.panel, isOnGradient = false, isDark = extras.isDark, accent = cs.tertiary),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Showing ${auditFilterIds.size} flagged audit item(s)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearAuditFilter, shape = shapes.button) { Text("Clear") }
                    }
                }
            }
        }

        // Global search bar
        item(key = "mt_search") {
            val accent = extras.brandInk
            val shapes = LocalVaultShapes.current
            Surface(
                shape = shapes.searchBar,
                color = extras.cardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(52.dp)
                    .tintedElevation(if (extras.isDark) 0.dp else 4.dp, shapes.searchBar, accent, ambientAlpha = 0.08f, spotAlpha = 0.14f)
                    .specularBorder(shapes.searchBar, isOnGradient = false, isDark = extras.isDark, accent = accent),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text("Search everything across Vellum…", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface),
                            cursorBrush = SolidColor(accent),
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
                            Icon(Icons.Rounded.CameraAlt, contentDescription = "Scan card", tint = accent)
                        }
                    }
                }
            }
        }

        if (isSearchingAll) {
            if (filteredAll.isEmpty()) {
                item(key = "mt_empty_search") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        EmptyVaultCard(
                            title = "No matching items",
                            subtitle = if (searchQuery.isNotBlank()) "Nothing matched “${searchQuery.trim()}”. Jump straight to a section below:" else "No items match the current filter.",
                            primaryLabel = "Clear search",
                            onPrimary = {
                                onSearchChange("")
                                onClearAuditFilter()
                            },
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { ColorfulFilterChip("Cards", cards.size, false, extras.brandStart, extras.brandEnd) { onSearchChange(""); onClearAuditFilter(); onJumpToCards() } }
                            item { ColorfulFilterChip("PINs", standalonePins.size + cardsWithPin.size, false, extras.brandToneStart, extras.brandToneEnd) { onSearchChange(""); onClearAuditFilter(); onJumpToPins() } }
                            item { ColorfulFilterChip("Passwords", logins.size, false, extras.brandStart, extras.brandToneEnd) { onSearchChange(""); onClearAuditFilter(); onJumpToLogins() } }
                        }
                    }
                }
            } else {
                groupedAll.forEach { (type, groupItems) ->
                    val groupColorMap = colorMapByType[type].orEmpty()
                    item(key = "mt_gh_${type.key}") {
                        val (hdrStart, hdrEnd) = typeHeaderColors(type)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            VibrantIconTile(itemTypeIcon(type), hdrStart, hdrEnd, size = 30.dp, corner = 10.dp)
                            Text(type.plural, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                            Text(
                                groupItems.size.toString(),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = extras.codeFont, fontFeatureSettings = "tnum"),
                                color = if (extras.isDark) Color.White else hdrStart,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                    itemsIndexed(groupItems, key = { _, it -> "mt_sr_${it.id}" }) { idx, item ->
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
                            when (item.type) {
                                ItemType.CARD -> CreditCardGradientTile(
                                    item = item,
                                    gradient = gradient,
                                    isExpired = item.id in audit.expiredCardIds,
                                    isExpiringSoon = item.id in audit.expiringSoonCardIds && item.id !in audit.expiredCardIds,
                                    revealedSecrets = revealedSecrets,
                                    onCopy = onCopy,
                                    onRequestReveal = onRequestReveal,
                                    onHideSecret = onHideSecret,
                                    onPeekChanged = onPeekChanged,
                                    onEdit = { onEdit(item) },
                                )
                                ItemType.LOGIN -> LoginGradientCard(item, gradient, onCopy, onPeekChanged) { onEdit(item) }
                                ItemType.PIN -> PinGradientCard(item, gradient, revealedSecrets, onCopy, onRequestReveal, onHideSecret) { onEdit(item) }
                                ItemType.KEY -> KeyGradientCard(item, gradient, onCopy) { onEdit(item) }
                                ItemType.NOTE -> NoteGradientCard(item, gradient, extras.isDark, onCopy) { onEdit(item) }
                            }
                        }
                    }
                }
            }
        } else {
            // Bento Overview
            item(key = "mt_bento_hdr") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("All sections", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = cs.onSurface)
                    ColorfulFilterChip(sortOrder.label, null, false, extras.brandToneStart, extras.brandToneEnd) { onCycleSort() }
                }
            }
            item(key = "mt_bento") {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    SectionBentoGrid(
                        metas = bentoMetas,
                        onSelectSection = { target ->
                            when (target) {
                                VaultSection.CARDS -> onJumpToCards()
                                VaultSection.PINS -> onJumpToPins()
                                VaultSection.LOGINS -> onJumpToLogins()
                                VaultSection.KEYS -> scope.launch { listState.animateScrollToItem(keysHeaderIdx) }
                                VaultSection.NOTES -> scope.launch { listState.animateScrollToItem(notesHeaderIdx) }
                                VaultSection.PINNED -> if (pinnedItems.isNotEmpty()) scope.launch { listState.animateScrollToItem(pinnedHeaderIdx) }
                            }
                        },
                    )
                }
            }

            // Keys Section
            item(key = "mt_keys_hdr") {
                Spacer(Modifier.height(4.dp))
                MoreSectionHeader(
                    title = "Keys & Tokens",
                    count = keys.size,
                    type = ItemType.KEY,
                    actionLabel = "Add key",
                    onAction = { onAddOfType(ItemType.KEY) },
                )
            }
            if (keys.isEmpty()) {
                item(key = "mt_keys_empty") {
                    val shapes = LocalVaultShapes.current
                    Surface(shape = shapes.cardCompact, color = extras.cardSurface, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).specularBorder(shapes.cardCompact, isOnGradient = false, isDark = extras.isDark, accent = cs.primary).clickable { onAddOfType(ItemType.KEY) }) {
                        Text("Tap to save API tokens, SSH passphrases, or recovery codes.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(16.dp))
                    }
                }
            } else {
                val sortedKeys = sortList(keys)
                val keyColors = colorMapByType[ItemType.KEY].orEmpty()
                itemsIndexed(sortedKeys, key = { _, it -> "mt_k_${it.id}" }) { idx, item ->
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        KeyGradientCard(
                            item = item,
                            gradient = keyColors[item.id] ?: ItemGradient.pickForItem(item.colorKey, item.id, idx),
                            onCopy = onCopy,
                            onEdit = { onEdit(item) },
                        )
                    }
                }
            }

            // Notes 2-Column Pastel Grid Section
            item(key = "mt_notes_hdr") {
                Spacer(Modifier.height(4.dp))
                MoreSectionHeader(
                    title = "Private Notes",
                    count = notes.size,
                    type = ItemType.NOTE,
                    actionLabel = "Add note",
                    onAction = { onAddOfType(ItemType.NOTE) },
                )
            }
            if (notePairs.isEmpty()) {
                item(key = "mt_notes_empty") {
                    val shapes = LocalVaultShapes.current
                    Surface(shape = shapes.cardCompact, color = extras.cardSurface, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).specularBorder(shapes.cardCompact, isOnGradient = false, isDark = extras.isDark, accent = cs.primary).clickable { onAddOfType(ItemType.NOTE) }) {
                        Text("Tap to jot down Wi-Fi passwords, gate codes, or locker notes.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(16.dp))
                    }
                }
            } else {
                itemsIndexed(notePairs, key = { idx, pair -> "mt_np_${pair.first().first.id}_$idx" }) { _, pair ->
                    NoteGridPairRow(
                        pair = pair,
                        isDark = extras.isDark,
                        onCopy = onCopy,
                        onEdit = onEdit,
                    )
                }
            }

            // Pinned Favorites Section
            if (pinnedItems.isNotEmpty()) {
                item(key = "mt_pinned_hdr") {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        VibrantIconTile(sectionIcon(VaultSection.PINNED), extras.accentStart, extras.brandEnd, size = 30.dp, corner = 10.dp)
                        Text("Pinned favorites", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                        Text(
                            pinnedItems.size.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = extras.codeFont, fontFeatureSettings = "tnum"),
                            color = extras.brandInk,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
                itemsIndexed(sortList(pinnedItems), key = { _, it -> "mt_fav_${it.id}" }) { idx, item ->
                    val mapForType = colorMapByType[item.type].orEmpty()
                    val gradient = mapForType[item.id] ?: ItemGradient.pickForItem(item.colorKey, item.id, idx)
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        when (item.type) {
                            ItemType.CARD -> CreditCardGradientTile(
                                item = item,
                                gradient = gradient,
                                isExpired = item.id in audit.expiredCardIds,
                                isExpiringSoon = item.id in audit.expiringSoonCardIds && item.id !in audit.expiredCardIds,
                                revealedSecrets = revealedSecrets,
                                onCopy = onCopy,
                                onRequestReveal = onRequestReveal,
                                onHideSecret = onHideSecret,
                                onPeekChanged = onPeekChanged,
                                onEdit = { onEdit(item) },
                            )
                            ItemType.LOGIN -> LoginGradientCard(item, gradient, onCopy, onPeekChanged) { onEdit(item) }
                            ItemType.PIN -> PinGradientCard(item, gradient, revealedSecrets, onCopy, onRequestReveal, onHideSecret) { onEdit(item) }
                            ItemType.KEY -> KeyGradientCard(item, gradient, onCopy) { onEdit(item) }
                            ItemType.NOTE -> NoteGradientCard(item, gradient, extras.isDark, onCopy) { onEdit(item) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreSectionHeader(
    title: String,
    count: Int,
    type: ItemType,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val shapes = LocalVaultShapes.current
    val (hdrStart, hdrEnd) = typeHeaderColors(type)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            VibrantIconTile(itemTypeIcon(type), hdrStart, hdrEnd, size = 30.dp, corner = 10.dp)
            Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
            Box(
                modifier = Modifier
                    .clip(shapes.badge)
                    .background(hdrStart.copy(alpha = if (extras.isDark) 0.28f else 0.14f))
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            ) {
                Text(
                    count.toString(),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = extras.codeFont, fontFeatureSettings = "tnum"),
                    color = if (extras.isDark) Color.White else hdrStart,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
        Row(
            modifier = Modifier
                .clip(shapes.chip)
                .clickable(onClick = onAction)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(actionLabel, style = MaterialTheme.typography.labelMedium, color = hdrStart, fontWeight = FontWeight.Bold)
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = hdrStart, modifier = Modifier.size(16.dp))
        }
    }
}
