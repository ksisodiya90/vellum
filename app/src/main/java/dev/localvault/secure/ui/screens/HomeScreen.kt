package dev.localvault.secure.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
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
import dev.localvault.secure.model.VaultSection
import dev.localvault.secure.model.VaultSortOrder
import dev.localvault.secure.ui.components.CardTierPill
import dev.localvault.secure.ui.components.CardTypeBadge
import dev.localvault.secure.ui.components.ClipboardCountdownPill
import dev.localvault.secure.ui.components.InlineCopyChip
import dev.localvault.secure.ui.components.IssuerMonogramBadge
import dev.localvault.secure.ui.components.MorphCopyIconButton
import dev.localvault.secure.ui.components.ScrambleCharset
import dev.localvault.secure.ui.components.rememberScrambleText
import dev.localvault.secure.ui.components.TotpLiveChip
import dev.localvault.secure.ui.components.VellumAppIcon
import dev.localvault.secure.ui.components.VibrantIconTile
import dev.localvault.secure.ui.components.itemTypeIcon
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.specularBorder
import dev.localvault.secure.ui.theme.tintedElevation
import dev.localvault.secure.ui.theme.swatch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    items: List<VaultItem>,
    audit: VaultAuditReport,
    activeSection: VaultSection?,
    searchQuery: String,
    activeFilter: ItemType?,
    favoritesOnly: Boolean,
    auditFilterIds: Set<String>?,
    sortOrder: VaultSortOrder,
    clipboardBanner: ClipboardBannerState,
    revealedSecrets: Map<String, Long>,
    onSectionChange: (VaultSection?) -> Unit,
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
    onPeekChanged: (Boolean) -> Unit = {},
    onEdit: (VaultItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddNew: () -> Unit,
    onAddOfType: (ItemType) -> Unit,
    onScanCard: () -> Unit,
    onOpenChromeImport: () -> Unit,
    onLoadSamples: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val focusManager = LocalFocusManager.current

    var cardSubFilter by remember(activeSection) { mutableStateOf("ALL") }
    var pinSubFilter by remember(activeSection) { mutableStateOf("ALL") }
    var loginSubFilter by remember(activeSection) { mutableStateOf("ALL") }

    val cards = remember(items) { items.filter { it.type == ItemType.CARD } }
    val logins = remember(items) { items.filter { it.type == ItemType.LOGIN } }
    val standalonePins = remember(items) { items.filter { it.type == ItemType.PIN } }
    val cardsWithPin = remember(cards) { cards.filter { it.pin.isNotBlank() } }
    val keys = remember(items) { items.filter { it.type == ItemType.KEY } }
    val notes = remember(items) { items.filter { it.type == ItemType.NOTE } }
    val pinnedItems = remember(items) { items.filter { it.isFavorite } }

    val expiringCardSet = remember(audit) { (audit.expiredCardIds + audit.expiringSoonCardIds).toSet() }
    val flaggedLoginSet = remember(audit) {
        (audit.weakPasswordItemIds + audit.emptyPasswordItemIds + audit.insecureHttpLoginIds + audit.reusedPasswordGroups.flatten()).toSet()
    }
    val weakOrReusedPinSet = remember(audit) {
        (audit.weakPinItemIds + audit.reusedPinGroups.flatten()).toSet()
    }

    val countsBySection = remember(cards, standalonePins, cardsWithPin, logins, keys, notes, pinnedItems) {
        mapOf(
            VaultSection.CARDS to cards.size,
            VaultSection.PINS to (standalonePins.size + cardsWithPin.size),
            VaultSection.LOGINS to logins.size,
            VaultSection.KEYS to keys.size,
            VaultSection.NOTES to notes.size,
            VaultSection.PINNED to pinnedItems.size,
        )
    }

    val sectionMetas = remember(cards, standalonePins, cardsWithPin, logins, keys, notes, pinnedItems, expiringCardSet) {
        val issuerNames = cards.mapNotNull {
            CardBranding.displayIssuerName(it.bankKey).takeIf { n -> n.isNotBlank() }
        }.distinct()
        val cardsSub = when {
            expiringCardSet.isNotEmpty() -> "${expiringCardSet.size} expiring soon"
            issuerNames.isNotEmpty() -> issuerNames.take(3).joinToString(" · ")
            else -> "Credit, debit & prepaid cards"
        }
        val pinsSub = when {
            standalonePins.isNotEmpty() && cardsWithPin.isNotEmpty() -> "${standalonePins.size} banking · ${cardsWithPin.size} Card"
            cardsWithPin.isNotEmpty() -> "${cardsWithPin.size} linked from Cards"
            standalonePins.isNotEmpty() -> "Biometric reveal lock"
            else -> "Bank, ATM & Card PINs"
        }
        val totpCount = logins.count { it.totpSecret.isNotBlank() }
        val loginsSub = when {
            totpCount > 0 -> "$totpCount with 2FA"
            logins.isNotEmpty() -> "Autofill & browser CSV"
            else -> "Import browser CSV"
        }
        listOf(
            SectionMeta(VaultSection.CARDS, cards.size, cardsSub),
            SectionMeta(VaultSection.PINS, standalonePins.size + cardsWithPin.size, pinsSub),
            SectionMeta(VaultSection.LOGINS, logins.size, loginsSub),
            SectionMeta(VaultSection.KEYS, keys.size, if (keys.isEmpty()) "API & recovery keys" else "Masked 1-tap copy"),
            SectionMeta(VaultSection.NOTES, notes.size, if (notes.isEmpty()) "Wi-Fi & locker codes" else "Pastel note grid"),
            SectionMeta(VaultSection.PINNED, pinnedItems.size, if (pinnedItems.isEmpty()) "Star favorites" else "Quick access"),
        )
    }

    fun sortList(list: List<VaultItem>): List<VaultItem> = when (sortOrder) {
        VaultSortOrder.FAVORITES_FIRST -> list.sortedByDescending { it.isFavorite }
        VaultSortOrder.NAME_ASC -> list.sortedBy { displayTitle(it).lowercase() }
        VaultSortOrder.RECENT -> list.sortedByDescending { it.updatedAt }
    }

    val filtered = remember(items, searchQuery, activeFilter, favoritesOnly, auditFilterIds, sortOrder) {
        items.filter { item ->
            (auditFilterIds == null || item.id in auditFilterIds) &&
                (!favoritesOnly || item.isFavorite) &&
                (activeFilter == null || item.type == activeFilter) &&
                CardHelpers.matchesSearch(item, searchQuery)
        }.let(::sortList)
    }

    val grouped = remember(filtered) {
        ItemType.entries.mapNotNull { t -> filtered.filter { it.type == t }.takeIf { it.isNotEmpty() }?.let { t to it } }
    }

    val colorMapByType = remember(items) {
        ItemType.entries.associateWith { t -> ItemGradient.assignDistinctMap(items.filter { it.type == t }) }
    }

    AnimatedContent(
        targetState = activeSection,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            val fromIdx = initialState?.ordinal ?: -1
            val toIdx = targetState?.ordinal ?: -1
            val dir = if (toIdx >= fromIdx) 1 else -1
            (slideInHorizontally(ExpressiveMotion.defaultSpatial()) { dir * it / 6 } +
                scaleIn(ExpressiveMotion.defaultSpatial(), initialScale = 0.96f) +
                fadeIn(ExpressiveMotion.fastEffects())) togetherWith
                (slideOutHorizontally(ExpressiveMotion.defaultSpatial()) { -dir * it / 6 } +
                    scaleOut(ExpressiveMotion.fastEffects(), targetScale = 0.96f) +
                    fadeOut(ExpressiveMotion.fastEffects()))
        },
        label = "sectionSharedAxis",
    ) { curSection ->
        val curPlaceholder = when (curSection) {
            VaultSection.CARDS -> "Search cards, banks, last 4…"
            VaultSection.PINS -> "Search UPI, ATM & card PINs…"
            VaultSection.LOGINS -> "Search sites, usernames…"
            VaultSection.KEYS -> "Search API & recovery keys…"
            VaultSection.NOTES -> "Search private notes…"
            VaultSection.PINNED -> "Search pinned favorites…"
            null -> "Search cards, logins, PINs, keys…"
        }
        val curShowOverviewBento = curSection == null && searchQuery.isBlank() && auditFilterIds == null && items.isNotEmpty()

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 16.dp, bottom = 148.dp),
        ) {
            // Header: Overview shows Vellum shield icon only; Dedicated section shows Back arrow + section title
            item(key = "header") {
                if (curSection == null) {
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
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilledTonalIconButton(onClick = { onSectionChange(null) }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to sections")
                            }
                            Spacer(Modifier.size(4.dp))
                            Column {
                                Text(curSection.label, style = MaterialTheme.typography.headlineSmall, color = cs.onSurface, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    "${countsBySection[curSection] ?: 0} saved · Offline",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                        FilledTonalIconButton(onClick = onLockNow) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Lock Vellum")
                        }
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

            if (auditFilterIds != null && curSection == null) {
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
                                Text(curPlaceholder, color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

            // ===================== DEDICATED SECTION VIEW =====================
            if (curSection != null) {
                item(key = "sec_switcher") {
                    SectionSwitcherRow(
                        activeSection = curSection,
                        countsBySection = countsBySection,
                        onSelectSection = { target ->
                            onSearchChange("")
                            onSectionChange(target)
                        },
                    )
                    Spacer(Modifier.height(14.dp))
                }

                when (curSection) {
                    VaultSection.CARDS -> {
                        val issuerOpts = cards.mapNotNull {
                            CardBranding.displayIssuerName(it.bankKey).takeIf { n -> n.isNotBlank() }
                        }.distinct()
                        val typeOpts = cards.mapNotNull { it.network.takeIf { n -> n.isNotBlank() } }.distinct()
                        val filteredCards = sortList(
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
                            }
                        )
                        val cardColors = colorMapByType[ItemType.CARD].orEmpty()

                        item(key = "hero_cards") {
                            val badges = buildList {
                                if (issuerOpts.isNotEmpty()) add("${issuerOpts.size} ${if (issuerOpts.size == 1) "issuer" else "issuers"}")
                                if (typeOpts.isNotEmpty()) add(typeOpts.take(3).joinToString(" · "))
                                if (cardsWithPin.isNotEmpty()) add("${cardsWithPin.size} with PIN")
                                if (expiringCardSet.isNotEmpty()) add("${expiringCardSet.size} expiring")
                            }
                            SectionHeroBanner(
                                section = VaultSection.CARDS,
                                title = "Card Wallet",
                                subtitle = "Custom-colored cards with masked numbers & step-up CVV/PIN.",
                                count = cards.size,
                                badges = badges,
                                primaryActionLabel = "Scan card",
                                onPrimaryAction = onScanCard,
                                secondaryActionLabel = "Add card",
                                onSecondaryAction = { onAddOfType(ItemType.CARD) },
                            )
                            Spacer(Modifier.height(14.dp))
                        }

                        if (cards.any { it.billDate.isNotBlank() || it.dueDate.isNotBlank() }) {
                            item(key = "card_dates") {
                                UpcomingCardDatesStrip(cards = cards, onEditCard = onEdit)
                                Spacer(Modifier.height(14.dp))
                            }
                        }

                        if (cards.isNotEmpty()) {
                            item(key = "card_filters") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    item {
                                        ColorfulFilterChip("All", cards.size, cardSubFilter == "ALL", Color(0xFF12429E), Color(0xFF0E88A8)) { cardSubFilter = "ALL" }
                                    }
                                    if (expiringCardSet.isNotEmpty()) {
                                        item {
                                            ColorfulFilterChip("Expiring", expiringCardSet.size, cardSubFilter == "EXPIRING", Color(0xFFB52F45), Color(0xFFC96F0A)) {
                                                cardSubFilter = if (cardSubFilter == "EXPIRING") "ALL" else "EXPIRING"
                                            }
                                        }
                                    }
                                    issuerOpts.forEach { issuerName ->
                                        item(key = "ci_$issuerName") {
                                            ColorfulFilterChip(issuerName, null, cardSubFilter == "ISSUER:$issuerName", Color(0xFF12429E), Color(0xFF0E88A8)) {
                                                cardSubFilter = if (cardSubFilter == "ISSUER:$issuerName") "ALL" else "ISSUER:$issuerName"
                                            }
                                        }
                                    }
                                    typeOpts.forEach { cType ->
                                        item(key = "ct_$cType") {
                                            ColorfulFilterChip(cType, null, cardSubFilter == "TYPE:$cType", Color(0xFF005F78), Color(0xFF4536B8)) {
                                                cardSubFilter = if (cardSubFilter == "TYPE:$cType") "ALL" else "TYPE:$cType"
                                            }
                                        }
                                    }
                                    item {
                                        ColorfulFilterChip(sortOrder.label, null, false, Color(0xFF1D4354), Color(0xFF2E6378)) { onCycleSort() }
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                            }
                        }

                        if (filteredCards.isEmpty()) {
                            item(key = "cards_empty") {
                                Box(Modifier.padding(horizontal = 16.dp)) {
                                    EmptyVaultCard(
                                        title = if (cards.isEmpty()) "No cards yet" else "No matching cards",
                                        subtitle = if (cards.isEmpty()) "Scan a card offline with your camera or enter details manually." else "Try clearing your search or filter.",
                                        primaryLabel = if (cards.isEmpty()) "Scan card" else "Clear filter",
                                        onPrimary = { if (cards.isEmpty()) onScanCard() else { cardSubFilter = "ALL"; onSearchChange("") } },
                                        secondaryLabel = if (cards.isEmpty()) "Add card" else null,
                                        onSecondary = if (cards.isEmpty()) ({ onAddOfType(ItemType.CARD) }) else null,
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(filteredCards, key = { _, it -> "sc_${it.id}" }) { idx, card ->
                                val isExpired = card.id in audit.expiredCardIds
                                val isSoon = card.id in audit.expiringSoonCardIds && !isExpired
                                Box(Modifier.padding(horizontal = 16.dp)) {
                                    Column {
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
                                        if (idx < filteredCards.lastIndex) Spacer(Modifier.height(12.dp))
                                    }
                                }
                            }
                        }
                    }

                    VaultSection.PINS -> {
                        val filteredStandalone = sortList(standalonePins.filter { CardHelpers.matchesSearch(it, searchQuery) })
                        val filteredCardPins = sortList(cardsWithPin.filter { CardHelpers.matchesSearch(it, searchQuery) })
                        val showStandalone = pinSubFilter == "ALL" || pinSubFilter == "STANDALONE"
                        val showLinkedCards = pinSubFilter == "ALL" || pinSubFilter == "CARD_PINS"
                        val pinColors = colorMapByType[ItemType.PIN].orEmpty()
                        val cardColors = colorMapByType[ItemType.CARD].orEmpty()

                        item(key = "hero_pins") {
                            val badges = buildList {
                                add("Fresh auth · 20s hide")
                                if (standalonePins.isNotEmpty()) add("${standalonePins.size} UPI / ATM")
                                if (cardsWithPin.isNotEmpty()) add("${cardsWithPin.size} Card PINs")
                                if (weakOrReusedPinSet.isNotEmpty()) add("${weakOrReusedPinSet.size} weak / reused")
                            }
                            SectionHeroBanner(
                                section = VaultSection.PINS,
                                title = "PIN Vault",
                                subtitle = "UPI, ATM, mPINs & card PINs — all hidden behind biometric or 6-digit PIN verification.",
                                count = standalonePins.size + cardsWithPin.size,
                                badges = badges,
                                primaryActionLabel = "Add PIN",
                                onPrimaryAction = { onAddOfType(ItemType.PIN) },
                            )
                            Spacer(Modifier.height(14.dp))
                        }

                        item(key = "pin_filters") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                item {
                                    ColorfulFilterChip("All", standalonePins.size + cardsWithPin.size, pinSubFilter == "ALL", Color(0xFF212D7D), Color(0xFF007799)) { pinSubFilter = "ALL" }
                                }
                                item {
                                    ColorfulFilterChip("UPI & Bank", standalonePins.size, pinSubFilter == "STANDALONE", Color(0xFF005F78), Color(0xFF0E88A8)) { pinSubFilter = "STANDALONE" }
                                }
                                item {
                                    ColorfulFilterChip("Card PINs", cardsWithPin.size, pinSubFilter == "CARD_PINS", Color(0xFF12429E), Color(0xFF4536B8)) { pinSubFilter = "CARD_PINS" }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                        }

                        val anyVisible = (showStandalone && filteredStandalone.isNotEmpty()) || (showLinkedCards && filteredCardPins.isNotEmpty())
                        if (!anyVisible) {
                            item(key = "pins_empty") {
                                Box(Modifier.padding(horizontal = 16.dp)) {
                                    EmptyVaultCard(
                                        title = if (standalonePins.isEmpty() && cardsWithPin.isEmpty()) "No PINs saved yet" else "No matching PINs",
                                        subtitle = if (standalonePins.isEmpty() && cardsWithPin.isEmpty()) "Store UPI, ATM, locker & mPINs safely — or add a PIN inside any card." else "Try switching the filter or clearing search.",
                                        primaryLabel = "Add UPI / ATM PIN",
                                        onPrimary = { onAddOfType(ItemType.PIN) },
                                        secondaryLabel = if (cards.isNotEmpty() && cardsWithPin.isEmpty()) "Open Cards" else null,
                                        onSecondary = if (cards.isNotEmpty() && cardsWithPin.isEmpty()) ({ onSectionChange(VaultSection.CARDS) }) else null,
                                    )
                                }
                            }
                        } else {
                            if (showStandalone && filteredStandalone.isNotEmpty()) {
                                item(key = "pin_hdr_standalone") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("UPI, ATM & Standalone PINs", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = cs.onSurface)
                                        Text(filteredStandalone.size.toString(), style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace), color = Color(0xFF007799), fontWeight = FontWeight.ExtraBold)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                }
                                itemsIndexed(filteredStandalone, key = { _, it -> "sp_${it.id}" }) { idx, item ->
                                    Box(Modifier.padding(horizontal = 16.dp)) {
                                        Column {
                                            PinGradientCard(
                                                item = item,
                                                gradient = pinColors[item.id] ?: ItemGradient.pickForItem(item.colorKey, item.id, idx),
                                                revealedSecrets = revealedSecrets,
                                                onCopy = onCopy,
                                                onRequestReveal = onRequestReveal,
                                                onHideSecret = onHideSecret,
                                                onEdit = { onEdit(item) },
                                            )
                                            if (idx < filteredStandalone.lastIndex) Spacer(Modifier.height(10.dp))
                                        }
                                    }
                                }
                            }

                            if (showLinkedCards && filteredCardPins.isNotEmpty()) {
                                if (showStandalone && filteredStandalone.isNotEmpty()) {
                                    item(key = "pin_grp_gap") { Spacer(Modifier.height(20.dp)) }
                                }
                                item(key = "pin_hdr_cards") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Card PINs (from your Cards)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = cs.onSurface)
                                        Text(filteredCardPins.size.toString(), style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace), color = Color(0xFF12429E), fontWeight = FontWeight.ExtraBold)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                }
                                itemsIndexed(filteredCardPins, key = { _, it -> "scp_${it.id}" }) { idx, card ->
                                    Box(Modifier.padding(horizontal = 16.dp)) {
                                        Column {
                                            LinkedCardPinTile(
                                                card = card,
                                                gradient = cardColors[card.id] ?: ItemGradient.pickForItem(card.colorKey, card.id, idx),
                                                revealedSecrets = revealedSecrets,
                                                onCopy = onCopy,
                                                onRequestReveal = onRequestReveal,
                                                onHideSecret = onHideSecret,
                                                onEditCard = { onEdit(card) },
                                            )
                                            if (idx < filteredCardPins.lastIndex) Spacer(Modifier.height(10.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    VaultSection.LOGINS -> {
                        val totpLoginsCount = logins.count { it.totpSecret.isNotBlank() }
                        val filteredLogins = sortList(
                            logins.filter { login ->
                                CardHelpers.matchesSearch(login, searchQuery) && when (loginSubFilter) {
                                    "2FA" -> login.totpSecret.isNotBlank()
                                    "FLAGGED" -> login.id in flaggedLoginSet
                                    "PINNED" -> login.isFavorite
                                    else -> true
                                }
                            }
                        )
                        val loginColors = colorMapByType[ItemType.LOGIN].orEmpty()

                        item(key = "hero_logins") {
                            val badges = buildList {
                                if (totpLoginsCount > 0) add("$totpLoginsCount with 2FA")
                                if (flaggedLoginSet.isNotEmpty()) add("${flaggedLoginSet.size} flagged")
                                add("Autofill & browser CSV")
                            }
                            SectionHeroBanner(
                                section = VaultSection.LOGINS,
                                title = "Logins",
                                subtitle = "Websites, app passwords & live 2FA codes ready for offline autofill.",
                                count = logins.size,
                                badges = badges,
                                primaryActionLabel = "Add login",
                                onPrimaryAction = { onAddOfType(ItemType.LOGIN) },
                                secondaryActionLabel = "Import browser CSV",
                                onSecondaryAction = onOpenChromeImport,
                            )
                            Spacer(Modifier.height(14.dp))
                        }

                        if (logins.isNotEmpty()) {
                            item(key = "login_filters") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    item { ColorfulFilterChip("All", logins.size, loginSubFilter == "ALL", Color(0xFF4536B8), Color(0xFFC23676)) { loginSubFilter = "ALL" } }
                                    if (totpLoginsCount > 0) {
                                        item { ColorfulFilterChip("2FA", totpLoginsCount, loginSubFilter == "2FA", Color(0xFF0A6048), Color(0xFF13866B)) { loginSubFilter = if (loginSubFilter == "2FA") "ALL" else "2FA" } }
                                    }
                                    if (flaggedLoginSet.isNotEmpty()) {
                                        item { ColorfulFilterChip("Flagged", flaggedLoginSet.size, loginSubFilter == "FLAGGED", Color(0xFFB52F45), Color(0xFFC96F0A)) { loginSubFilter = if (loginSubFilter == "FLAGGED") "ALL" else "FLAGGED" } }
                                    }
                                    item { ColorfulFilterChip("Pinned", logins.count { it.isFavorite }, loginSubFilter == "PINNED", Color(0xFFA84705), Color(0xFFC96F0A)) { loginSubFilter = if (loginSubFilter == "PINNED") "ALL" else "PINNED" } }
                                    item { ColorfulFilterChip(sortOrder.label, null, false, Color(0xFF1D4354), Color(0xFF2E6378)) { onCycleSort() } }
                                }
                                Spacer(Modifier.height(14.dp))
                            }
                        }

                        if (filteredLogins.isEmpty()) {
                            item(key = "logins_empty") {
                                Box(Modifier.padding(horizontal = 16.dp)) {
                                    EmptyVaultCard(
                                        title = if (logins.isEmpty()) "No logins yet" else "No matching logins",
                                        subtitle = if (logins.isEmpty()) "Add a login manually or import a compatible browser CSV export in seconds." else "Try clearing search or filters.",
                                        primaryLabel = if (logins.isEmpty()) "Import browser CSV" else "Clear filter",
                                        onPrimary = { if (logins.isEmpty()) onOpenChromeImport() else { loginSubFilter = "ALL"; onSearchChange("") } },
                                        secondaryLabel = if (logins.isEmpty()) "Add login" else null,
                                        onSecondary = if (logins.isEmpty()) ({ onAddOfType(ItemType.LOGIN) }) else null,
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(filteredLogins, key = { _, it -> "sl_${it.id}" }) { idx, item ->
                                Box(Modifier.padding(horizontal = 16.dp)) {
                                    Column {
                                        LoginGradientCard(
                                            item = item,
                                            gradient = loginColors[item.id] ?: ItemGradient.pickForItem(item.colorKey, item.id, idx),
                                            onCopy = onCopy,
                                            onPeekChanged = onPeekChanged,
                                            onEdit = { onEdit(item) },
                                        )
                                        if (idx < filteredLogins.lastIndex) Spacer(Modifier.height(10.dp))
                                    }
                                }
                            }
                        }
                    }

                    VaultSection.KEYS -> {
                        val filteredKeys = sortList(keys.filter { CardHelpers.matchesSearch(it, searchQuery) })
                        val keyColors = colorMapByType[ItemType.KEY].orEmpty()

                        item(key = "hero_keys") {
                            SectionHeroBanner(
                                section = VaultSection.KEYS,
                                title = "Keys & Tokens",
                                subtitle = "API keys, recovery codes & sensitive tokens with masked preview.",
                                count = keys.size,
                                badges = listOf("Encrypted offline", "1-tap copy"),
                                primaryActionLabel = "Add key",
                                onPrimaryAction = { onAddOfType(ItemType.KEY) },
                            )
                            Spacer(Modifier.height(14.dp))
                        }

                        if (filteredKeys.isEmpty()) {
                            item(key = "keys_empty") {
                                Box(Modifier.padding(horizontal = 16.dp)) {
                                    EmptyVaultCard(
                                        title = if (keys.isEmpty()) "No keys yet" else "No matching keys",
                                        subtitle = "Save backup recovery codes, SSH passphrases, or API tokens.",
                                        primaryLabel = "Add key",
                                        onPrimary = { onAddOfType(ItemType.KEY) },
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(filteredKeys, key = { _, it -> "sk_${it.id}" }) { idx, item ->
                                Box(Modifier.padding(horizontal = 16.dp)) {
                                    Column {
                                        KeyGradientCard(
                                            item = item,
                                            gradient = keyColors[item.id] ?: ItemGradient.pickForItem(item.colorKey, item.id, idx),
                                            onCopy = onCopy,
                                            onEdit = { onEdit(item) },
                                        )
                                        if (idx < filteredKeys.lastIndex) Spacer(Modifier.height(10.dp))
                                    }
                                }
                            }
                        }
                    }

                    VaultSection.NOTES -> {
                        val filteredNotes = sortList(notes.filter { CardHelpers.matchesSearch(it, searchQuery) })
                        val noteColors = colorMapByType[ItemType.NOTE].orEmpty()
                        val pairs = filteredNotes.mapIndexed { idx, item ->
                            item to (noteColors[item.id] ?: ItemGradient.pickForItem(item.colorKey, item.id, idx))
                        }.chunked(2)

                        item(key = "hero_notes") {
                            SectionHeroBanner(
                                section = VaultSection.NOTES,
                                title = "Private Notes",
                                subtitle = "Wi-Fi passwords, locker codes & quick snippets in a pastel grid.",
                                count = notes.size,
                                badges = listOf("2-col grid", "Instant copy"),
                                primaryActionLabel = "Add note",
                                onPrimaryAction = { onAddOfType(ItemType.NOTE) },
                            )
                            Spacer(Modifier.height(14.dp))
                        }

                        if (pairs.isEmpty()) {
                            item(key = "notes_empty") {
                                Box(Modifier.padding(horizontal = 16.dp)) {
                                    EmptyVaultCard(
                                        title = if (notes.isEmpty()) "No notes yet" else "No matching notes",
                                        subtitle = "Jot down home Wi-Fi, gate codes, or insurance details privately.",
                                        primaryLabel = "Add note",
                                        onPrimary = { onAddOfType(ItemType.NOTE) },
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(pairs, key = { idx, pair -> "np_${pair.first().first.id}_$idx" }) { idx, pair ->
                                Column {
                                    NoteGridPairRow(
                                        pair = pair,
                                        isDark = extras.isDark,
                                        onCopy = onCopy,
                                        onEdit = onEdit,
                                    )
                                    if (idx < pairs.lastIndex) Spacer(Modifier.height(10.dp))
                                }
                            }
                        }
                    }

                    VaultSection.PINNED -> {
                        val filteredPinned = sortList(pinnedItems.filter { CardHelpers.matchesSearch(it, searchQuery) })

                        item(key = "hero_pinned") {
                            SectionHeroBanner(
                                section = VaultSection.PINNED,
                                title = "Pinned Favorites",
                                subtitle = "Your most-used cards, logins, PINs, keys & notes in one quick spot.",
                                count = pinnedItems.size,
                                badges = listOf("Star any item to pin"),
                            )
                            Spacer(Modifier.height(14.dp))
                        }

                        if (filteredPinned.isEmpty()) {
                            item(key = "pinned_empty") {
                                Box(Modifier.padding(horizontal = 16.dp)) {
                                    EmptyVaultCard(
                                        title = "Nothing pinned yet",
                                        subtitle = "Tap the star inside any card, login, PIN, key, or note to pin it here.",
                                        primaryLabel = "Back to Home",
                                        onPrimary = { onSectionChange(null) },
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(filteredPinned, key = { _, it -> "sf_${it.id}" }) { idx, item ->
                                val mapForType = colorMapByType[item.type].orEmpty()
                                val gradient = mapForType[item.id] ?: ItemGradient.pickForItem(item.colorKey, item.id, idx)
                                Box(Modifier.padding(horizontal = 16.dp)) {
                                    Column {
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
                                        if (idx < filteredPinned.lastIndex) Spacer(Modifier.height(10.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // ===================== OVERVIEW HUB + ALL ITEMS =====================
                if (curShowOverviewBento) {
                    item(key = "bento_hdr") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Sections", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = cs.onSurface)
                            Text("Tap to open", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    item(key = "bento_grid") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            SectionBentoGrid(
                                metas = sectionMetas,
                                onSelectSection = { target ->
                                    onSearchChange("")
                                    onSectionChange(target)
                                },
                            )
                        }
                        Spacer(Modifier.height(22.dp))
                    }
                }

                // Empty state vs Search / Grouped All-Items list
                if (items.isEmpty()) {
                    item(key = "empty") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            EmptyVaultCard(
                                title = "Your space is ready",
                                subtitle = "Scan a card offline, import a browser passwords CSV, or load sample items to explore every section.",
                                primaryLabel = "Scan card",
                                onPrimary = onScanCard,
                                secondaryLabel = "Import browser CSV",
                                onSecondary = onOpenChromeImport,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            TextButton(onClick = onLoadSamples) { Text("Load sample items") }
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
                    if (curShowOverviewBento) {
                        item(key = "all_items_hdr") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Browse all", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = cs.onSurface)
                                ColorfulFilterChip(
                                    label = sortOrder.label,
                                    count = null,
                                    selected = false,
                                    startColor = Color(0xFF1D4354),
                                    endColor = Color(0xFF2E6378),
                                ) { onCycleSort() }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    grouped.forEachIndexed { groupIdx, (type, groupItems) ->
                        val groupColorMap = colorMapByType[type].orEmpty()

                        if (groupIdx > 0) {
                            item(key = "grp_gap_${type.key}") { Spacer(Modifier.height(22.dp)) }
                        }
                        item(key = "hdr_${type.key}") {
                            val (hdrStart, hdrEnd) = typeHeaderColors(type)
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
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(hdrStart.copy(alpha = if (extras.isDark) 0.28f else 0.14f))
                                            .padding(horizontal = 9.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            groupItems.size.toString(),
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                                            color = if (extras.isDark) Color.White else hdrStart,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { onSectionChange(itemTypeToSection(type)) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("View all", style = MaterialTheme.typography.labelMedium, color = hdrStart, fontWeight = FontWeight.Bold)
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = hdrStart, modifier = Modifier.size(16.dp))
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
                                            onPeekChanged = onPeekChanged,
                                            onEdit = { onEdit(item) },
                                        )
                                        ItemType.LOGIN -> LoginGradientCard(
                                            item = item,
                                            gradient = gradient,
                                            onCopy = onCopy,
                                            onPeekChanged = onPeekChanged,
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
}

@Composable
internal fun typeHeaderColors(type: ItemType): Pair<Color, Color> = sectionGradient(itemTypeToSection(type))

internal fun displayTitle(item: VaultItem): String = when (item.type) {
    ItemType.CARD -> item.nickname.ifBlank { item.network.ifBlank { "Untitled card" } }
    ItemType.LOGIN -> item.site.ifBlank { CardHelpers.displayHost(item.url).ifBlank { "Untitled login" } }
    ItemType.PIN -> item.label.ifBlank { item.pinApp.ifBlank { "Untitled PIN" } }
    ItemType.KEY -> item.label.ifBlank { "Untitled key" }
    ItemType.NOTE -> CardHelpers.noteTitleAndBody(item.text).first
}

@Composable
internal fun ColorfulFilterChip(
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

    val chipShape = RoundedCornerShape(corner)
    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .scale(scale)
            .then(
                if (selected) Modifier.tintedElevation(4.dp, chipShape, startColor, ambientAlpha = 0.14f, spotAlpha = 0.22f)
                else Modifier,
            )
            .clip(chipShape)
            .then(
                if (selected) {
                    Modifier
                        .background(Brush.linearGradient(listOf(startColor, endColor)))
                        .specularBorder(chipShape, isOnGradient = true)
                } else {
                    Modifier
                        .background(cs.surfaceContainerLow)
                        .border(1.dp, cs.outlineVariant.copy(alpha = 0.45f), chipShape)
                },
            )
            .clickable(interactionSource = interaction, indication = ripple(color = if (selected) Color.White else startColor), onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (count != null) {
            Text(
                count.toString(),
                color = if (selected) Color.White.copy(alpha = 0.92f) else startColor,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Standalone tactile credit card gradient tile with interactive number peek & frosted copy pills. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CreditCardGradientTile(
    item: VaultItem,
    gradient: ItemGradient,
    isExpired: Boolean,
    isExpiringSoon: Boolean,
    revealedSecrets: Map<String, Long>,
    onCopy: (String, String) -> Unit,
    onRequestReveal: (String, String) -> Unit,
    onHideSecret: (String) -> Unit,
    onPeekChanged: (Boolean) -> Unit = {},
    onEdit: () -> Unit,
) {
    val sw = gradient.swatch()
    val extras = LocalVaultExtraColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, ExpressiveMotion.fastSpatial(), label = "cardS")
    var peekNumber by remember(item.id) { mutableStateOf(false) }
    var peekDeadlineMs by remember(item.id) { mutableStateOf(0L) }

    androidx.compose.runtime.LaunchedEffect(peekNumber, peekDeadlineMs) {
        if (!peekNumber) return@LaunchedEffect
        while (true) {
            if (SystemClock.elapsedRealtime() >= peekDeadlineMs) {
                peekNumber = false
                break
            }
            delay(400L)
        }
    }
    val lcOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lcOwner, peekNumber) {
        if (peekNumber) onPeekChanged(true)
        val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
            if (ev == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) peekNumber = false
        }
        lcOwner.lifecycle.addObserver(obs)
        onDispose {
            lcOwner.lifecycle.removeObserver(obs)
            if (peekNumber) onPeekChanged(false)
        }
    }

    val issuer = remember(item.bankKey) { CardBranding.displayIssuerName(item.bankKey) }
    val resolvedTierKey = item.cardTier
    val digits = CardHelpers.digitsOnly(item.number)
    val last4 = item.last4.ifBlank { digits.takeLast(4) }
    val maskedCardNumber = if (last4.isNotBlank()) "••••  ••••  ••••  $last4" else "••••  ••••  ••••  ••••"
    val fullCardFormatted = if (digits.isNotEmpty()) CardHelpers.formatCardFours(digits) else maskedCardNumber
    val displayNumber = rememberScrambleText(
        target = fullCardFormatted,
        revealed = peekNumber && digits.isNotEmpty(),
        maskedText = maskedCardNumber,
        charset = ScrambleCharset.DIGITS,
        durationMs = 460,
        triggerKey = peekNumber,
    )
    val primaryVal = if (item.number.isNotBlank()) CardHelpers.formatCardFours(item.number) else item.last4
    val primaryLabel = if (item.number.isNotBlank()) "Card number" else "Last 4 digits"
    val cardShape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .tintedElevation(if (extras.isDark) 6.dp else 12.dp, cardShape, sw.start, ambientAlpha = 0.20f, spotAlpha = 0.30f)
            .clip(cardShape)
            .background(Brush.linearGradient(listOf(sw.start, sw.end)))
            .specularBorder(cardShape, isOnGradient = true)
            .clickable(interactionSource = interaction, indication = ripple(color = Color.White), onClick = onEdit),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.11f), radius = size.height * 0.65f, center = Offset(size.width * 0.94f, size.height * 0.10f))
            drawCircle(Color.White.copy(alpha = 0.06f), radius = size.height * 0.48f, center = Offset(size.width * 0.08f, size.height * 0.94f))
        }
        Column(modifier = Modifier.padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (issuer.isNotBlank()) {
                    IssuerMonogramBadge(issuer = issuer, size = 38.dp, corner = 11.dp)
                } else {
                    // EMV gold chip when no issuer name entered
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
                            Icon(Icons.Rounded.Star, contentDescription = "Pinned", tint = LocalVaultExtraColors.current.starGold, modifier = Modifier.size(15.dp))
                        }
                    }
                    val sub = buildList {
                        if (issuer.isNotBlank()) add(issuer)
                        if (item.billDate.isNotBlank()) add("Bill ${item.billDate}")
                        if (item.dueDate.isNotBlank()) add("Due ${item.dueDate}")
                    }.joinToString(" · ")
                    if (sub.isNotEmpty()) {
                        Text(sub, color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    CardTypeBadge(cardType = item.network, digits = digits, compact = true)
                    CardTierPill(tierKey = resolvedTierKey)
                }
                MorphCopyIconButton("Copy $primaryLabel", onCopy = { onCopy(primaryVal, primaryLabel) }, onGradient = true)
            }

            // Card number row with EMV chip (when issuer monogram is in header) + 20s auto-hide Peek Eye toggle
            Row(
                modifier = Modifier.fillMaxWidth().padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (issuer.isNotBlank()) {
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
                            .background(if (isExpired) Color(0xFFFFDAD6) else extras.warningContainer)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            if (isExpired) "Expired" else "Soon",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isExpired) Color(0xFF690005) else extras.onWarningContainer,
                        )
                    }
                }
                if (digits.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.20f))
                            .clickable {
                                if (peekNumber) {
                                    peekNumber = false
                                } else {
                                    peekDeadlineMs = SystemClock.elapsedRealtime() + 20_000L
                                    peekNumber = true
                                }
                            },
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
        val tileExtras = LocalVaultExtraColors.current
        Row(
            modifier = Modifier
                .heightIn(min = 36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(tileExtras.revealContainer)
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
                    tint = tileExtras.onRevealContainer,
                    modifier = Modifier.size(13.dp),
                )
                val scrambledSecret = rememberScrambleText(
                    target = secret,
                    revealed = true,
                    maskedText = if (hint == "CVV") "•••" else "••••",
                    charset = ScrambleCharset.DIGITS,
                    durationMs = 340,
                    triggerKey = deadlineElapsedMs,
                )
                Text(hint, color = tileExtras.onRevealSubtle, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    scrambledSecret,
                    color = tileExtras.onRevealContainer,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.6.sp,
                )
                Text(
                    "${remSec}s",
                    color = tileExtras.onRevealSubtle.copy(alpha = 0.82f),
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(tileExtras.onRevealContainer.copy(alpha = 0.12f))
                    .clickable(onClick = onHide),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.VisibilityOff, contentDescription = "Hide $hint", tint = tileExtras.onRevealContainer, modifier = Modifier.size(14.dp))
            }
        }
    }
}

/** Standalone gradient card for UPI, ATM, mPIN, locker & other 4–12 digit PINs with in-place step-up reveal. */
@Composable
internal fun PinGradientCard(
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
    val issuer = remember(item.bankKey) { CardBranding.displayIssuerName(item.bankKey) }
    // Fixed-width mask avoids leaking PIN length while locked.
    val maskedDigits = "• • • •"
    val revealedDigits = item.pin.toCharArray().joinToString(" ")

    val extras = LocalVaultExtraColors.current
    val cardShape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .tintedElevation(if (extras.isDark) 6.dp else 10.dp, cardShape, sw.start, ambientAlpha = 0.18f, spotAlpha = 0.28f)
            .clip(cardShape)
            .background(Brush.linearGradient(listOf(sw.start, sw.end)))
            .specularBorder(cardShape, isOnGradient = true)
            .clickable(interactionSource = interaction, indication = ripple(color = Color.White), onClick = onEdit),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.11f), radius = size.height * 0.78f, center = Offset(size.width * 0.94f, size.height * 0.18f))
        }
        Column(modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                if (issuer.isNotBlank()) {
                    IssuerMonogramBadge(issuer = issuer, size = 44.dp, corner = 13.dp)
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
                        if (item.isFavorite) Icon(Icons.Rounded.Star, contentDescription = "Pinned", tint = LocalVaultExtraColors.current.starGold, modifier = Modifier.size(15.dp))
                    }
                    if (item.pinApp.isNotBlank()) {
                        Text(item.pinApp, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.86f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (isRevealed) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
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
                            .size(48.dp)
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
                val scrambledPin = rememberScrambleText(
                    target = revealedDigits,
                    revealed = true,
                    maskedText = maskedDigits,
                    charset = ScrambleCharset.DIGITS,
                    durationMs = 380,
                    triggerKey = deadline,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(extras.revealContainer)
                        .clickable {
                            if (SystemClock.elapsedRealtime() < deadline) onCopy(item.pin, "PIN")
                            else onHideSecret(pinKey)
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = scrambledPin,
                            color = extras.onRevealContainer,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            letterSpacing = 1.5.sp,
                        )
                        Text(
                            text = "Tap to copy · ${remSec}s",
                            color = extras.onRevealSubtle,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(extras.onRevealContainer.copy(alpha = 0.14f))) {
                        Box(modifier = Modifier.fillMaxWidth(fraction).height(3.dp).clip(CircleShape).background(extras.revealProgress))
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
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
internal fun LoginGradientCard(
    item: VaultItem,
    gradient: ItemGradient,
    onCopy: (String, String) -> Unit,
    onPeekChanged: (Boolean) -> Unit = {},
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
    var peekPassword by remember(item.id) { mutableStateOf(false) }
    var peekDeadlineMs by remember(item.id) { mutableStateOf(0L) }
    var peekNowMs by remember(item.id) { mutableStateOf(0L) }
    androidx.compose.runtime.LaunchedEffect(peekPassword, peekDeadlineMs) {
        if (!peekPassword) return@LaunchedEffect
        while (true) {
            val cur = SystemClock.elapsedRealtime()
            peekNowMs = cur
            if (cur >= peekDeadlineMs) {
                peekPassword = false
                break
            }
            delay(400L)
        }
    }
    val lcOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lcOwner, peekPassword) {
        if (peekPassword) onPeekChanged(true)
        val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
            if (ev == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) peekPassword = false
        }
        lcOwner.lifecycle.addObserver(obs)
        onDispose {
            lcOwner.lifecycle.removeObserver(obs)
            if (peekPassword) onPeekChanged(false)
        }
    }

    val extras = LocalVaultExtraColors.current
    val cardShape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .tintedElevation(if (extras.isDark) 6.dp else 10.dp, cardShape, sw.start, ambientAlpha = 0.18f, spotAlpha = 0.28f)
            .clip(cardShape)
            .background(Brush.linearGradient(listOf(sw.start, sw.end)))
            .specularBorder(cardShape, isOnGradient = true)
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
                        if (item.isFavorite) Icon(Icons.Rounded.Star, contentDescription = "Pinned", tint = LocalVaultExtraColors.current.starGold, modifier = Modifier.size(15.dp))
                    }
                    if (host.isNotBlank()) {
                        Text(host, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.86f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (item.password.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.20f))
                            .clickable {
                                if (peekPassword) {
                                    peekPassword = false
                                } else {
                                    val now = SystemClock.elapsedRealtime()
                                    peekNowMs = now
                                    peekDeadlineMs = now + 20_000L
                                    peekPassword = true
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (peekPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (peekPassword) "Hide password" else "Show password",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                MorphCopyIconButton("Copy $primaryLabel", onCopy = { onCopy(primaryVal, primaryLabel) }, onGradient = true)
            }

            if (peekPassword && item.password.isNotEmpty()) {
                val remSec = ((peekDeadlineMs - peekNowMs).coerceAtLeast(0L) + 999L) / 1000L
                val frac = ((peekDeadlineMs - peekNowMs).coerceAtLeast(0L) / 20_000f).coerceIn(0f, 1f)
                val scrambledPw = rememberScrambleText(
                    target = item.password,
                    revealed = true,
                    maskedText = "••••••",
                    charset = ScrambleCharset.PASSWORD,
                    durationMs = if (item.password.length > 14) 480 else 380,
                    triggerKey = peekDeadlineMs,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(extras.revealContainer)
                        .clickable { onCopy(item.password, "Password") }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = scrambledPw,
                            color = extras.onRevealContainer,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        Text(
                            text = "${remSec.coerceAtLeast(1L)}s",
                            color = extras.onRevealSubtle,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(extras.onRevealContainer.copy(alpha = 0.14f))) {
                        Box(modifier = Modifier.fillMaxWidth(frac).height(3.dp).clip(CircleShape).background(extras.revealProgress))
                    }
                }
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
internal fun KeyGradientCard(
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
                        if (item.isFavorite) Icon(Icons.Rounded.Star, contentDescription = "Pinned", tint = LocalVaultExtraColors.current.starGold, modifier = Modifier.size(15.dp))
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
internal fun NoteGradientCard(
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
                    if (item.isFavorite) {
                        val noteExtras = LocalVaultExtraColors.current
                        Icon(Icons.Rounded.Star, contentDescription = "Pinned", tint = if (isDark) noteExtras.starGold else noteExtras.warning, modifier = Modifier.size(15.dp))
                    }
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
internal fun EmptyVaultCard(
    title: String,
    subtitle: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val cardShape = RoundedCornerShape(24.dp)
    Surface(
        shape = cardShape,
        color = extras.cardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .tintedElevation(if (extras.isDark) 0.dp else 6.dp, cardShape, cs.primary, ambientAlpha = 0.06f, spotAlpha = 0.12f)
            .specularBorder(cardShape, isOnGradient = false, isDark = extras.isDark, accent = cs.primary),
    ) {
        Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // Playful mini fan of colorful dots around the Vellum icon
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(Brush.linearGradient(listOf(extras.brandStart, extras.brandEnd))))
                VellumAppIcon(size = 66.dp, cornerRadius = 21.dp, contentDescription = null)
                Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(Brush.linearGradient(listOf(extras.brandToneStart, extras.brandToneEnd))))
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
