package dev.localvault.secure.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.localvault.secure.clipboard.ClipboardBannerState
import dev.localvault.secure.crypto.VaultAuditReport
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ItemGradient
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.VaultItem
import dev.localvault.secure.model.VaultSection
import dev.localvault.secure.model.VaultSortOrder
import dev.localvault.secure.ui.components.ClipboardCountdownPill
import dev.localvault.secure.ui.components.ExpressiveSegmentedControl
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.LocalVaultShapes
import dev.localvault.secure.ui.theme.specularBorder
import dev.localvault.secure.ui.theme.tintedElevation

enum class PinPassTab(val label: String) {
    PINS("PINs"),
    PASSWORDS("Passwords"),
    GENERATOR("Generator"),
}

/**
 * Combined PIN & Passwords destination with smooth segmented switching between:
 * - PINs (standalone UPI/ATM/mPINs + linked Card PINs behind step-up reveal)
 * - Passwords (logins with 20s inline peek, filters & browser CSV import shortcut)
 * - Generator (inline cryptographic password, passphrase & PIN generator)
 */
@Composable
fun PinsAndPasswordsScreen(
    items: List<VaultItem>,
    audit: VaultAuditReport,
    searchQuery: String,
    sortOrder: VaultSortOrder,
    clipboardBanner: ClipboardBannerState,
    revealedSecrets: Map<String, Long>,
    selectedSubTab: PinPassTab,
    onSubTabChange: (PinPassTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onCycleSort: () -> Unit,
    onClearClipboard: () -> Unit,
    onCopy: (String, String) -> Unit,
    onRequestReveal: (String, String) -> Unit,
    onHideSecret: (String) -> Unit,
    onPeekChanged: (Boolean) -> Unit,
    onEdit: (VaultItem) -> Unit,
    onAddOfType: (ItemType) -> Unit,
    onCreateLoginWithPassword: (String) -> Unit,
    onOpenCardsTab: () -> Unit,
    onOpenBrowserImport: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val focusManager = LocalFocusManager.current

    var pinSubFilter by remember { mutableStateOf("ALL") }
    var loginSubFilter by remember { mutableStateOf("ALL") }

    val cards = remember(items) { items.filter { it.type == ItemType.CARD } }
    val cardsWithPin = remember(cards) { cards.filter { it.pin.isNotBlank() } }
    val standalonePins = remember(items) { items.filter { it.type == ItemType.PIN } }
    val logins = remember(items) { items.filter { it.type == ItemType.LOGIN } }

    val flaggedLoginSet = remember(audit) {
        (audit.weakPasswordItemIds + audit.emptyPasswordItemIds + audit.insecureHttpLoginIds + audit.reusedPasswordGroups.flatten()).toSet()
    }
    val weakOrReusedPinSet = remember(audit) {
        (audit.weakPinItemIds + audit.reusedPinGroups.flatten()).toSet()
    }

    val pinColors = remember(standalonePins) { ItemGradient.assignDistinctMap(standalonePins) }
    val cardColors = remember(cards) { ItemGradient.assignDistinctMap(cards) }
    val loginColors = remember(logins) { ItemGradient.assignDistinctMap(logins) }

    fun sortList(list: List<VaultItem>): List<VaultItem> = when (sortOrder) {
        VaultSortOrder.FAVORITES_FIRST -> list.sortedByDescending { it.isFavorite }
        VaultSortOrder.NAME_ASC -> list.sortedBy { displayTitle(it).lowercase() }
        VaultSortOrder.RECENT -> list.sortedByDescending { it.updatedAt }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (clipboardBanner.active) {
            item(key = "pp_clip") {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    ClipboardCountdownPill(state = clipboardBanner, onClearNow = onClearClipboard)
                }
            }
        }

        // Connected Segmented Control (PINs | Passwords | Generator)
        item(key = "pp_seg") {
            ExpressiveSegmentedControl(
                options = PinPassTab.entries.map { it to it.label },
                selected = selectedSubTab,
                onSelect = onSubTabChange,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        if (selectedSubTab != PinPassTab.GENERATOR) {
            item(key = "pp_search") {
                val accent = if (selectedSubTab == PinPassTab.PINS) extras.brandInk else extras.brandStart
                val shapes = LocalVaultShapes.current
                val placeholder = if (selectedSubTab == PinPassTab.PINS) "Search UPI, ATM & card PINs…" else "Search sites, usernames…"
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
                                Text(placeholder, color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                        }
                    }
                }
            }
        }

        when (selectedSubTab) {
            PinPassTab.PINS -> {
                val filteredStandalone = sortList(standalonePins.filter { CardHelpers.matchesSearch(it, searchQuery) })
                val filteredCardPins = sortList(cardsWithPin.filter { CardHelpers.matchesSearch(it, searchQuery) })
                val showStandalone = pinSubFilter == "ALL" || pinSubFilter == "STANDALONE"
                val showLinkedCards = pinSubFilter == "ALL" || pinSubFilter == "CARD_PINS"

                item(key = "pp_hero_pins") {
                    val badges = buildList {
                        add("Fresh auth · 20s hide")
                        if (standalonePins.isNotEmpty()) add("${standalonePins.size} UPI / ATM")
                        if (cardsWithPin.isNotEmpty()) add("${cardsWithPin.size} Card PINs")
                        if (weakOrReusedPinSet.isNotEmpty()) add("${weakOrReusedPinSet.size} weak / reused")
                    }
                    SectionHeroBanner(
                        section = VaultSection.PINS,
                        title = "PIN Vault",
                        subtitle = "UPI, ATM, mPINs & card PINs hidden behind biometric or 6-digit PIN verification.",
                        count = standalonePins.size + cardsWithPin.size,
                        badges = badges,
                        primaryActionLabel = "Add PIN",
                        onPrimaryAction = { onAddOfType(ItemType.PIN) },
                    )
                }

                item(key = "pp_pin_filters") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item { ColorfulFilterChip("All", standalonePins.size + cardsWithPin.size, pinSubFilter == "ALL", extras.brandStart, extras.brandEnd) { pinSubFilter = "ALL" } }
                        item { ColorfulFilterChip("UPI & Bank", standalonePins.size, pinSubFilter == "STANDALONE", extras.brandToneStart, extras.brandToneEnd) { pinSubFilter = "STANDALONE" } }
                        item { ColorfulFilterChip("Card PINs", cardsWithPin.size, pinSubFilter == "CARD_PINS", extras.brandStart, extras.brandToneEnd) { pinSubFilter = "CARD_PINS" } }
                    }
                }

                val anyVisible = (showStandalone && filteredStandalone.isNotEmpty()) || (showLinkedCards && filteredCardPins.isNotEmpty())
                if (!anyVisible) {
                    item(key = "pp_pins_empty") {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            EmptyVaultCard(
                                title = if (standalonePins.isEmpty() && cardsWithPin.isEmpty()) "No PINs saved yet" else "No matching PINs",
                                subtitle = if (standalonePins.isEmpty() && cardsWithPin.isEmpty()) "Store UPI, ATM, locker & mPINs safely — or add a PIN inside any card." else "Try switching the filter or clearing search.",
                                primaryLabel = "Add UPI / ATM PIN",
                                onPrimary = { onAddOfType(ItemType.PIN) },
                                secondaryLabel = if (cards.isNotEmpty() && cardsWithPin.isEmpty()) "Open Cards" else null,
                                onSecondary = if (cards.isNotEmpty() && cardsWithPin.isEmpty()) onOpenCardsTab else null,
                            )
                        }
                    }
                } else {
                    if (showStandalone && filteredStandalone.isNotEmpty()) {
                        item(key = "pp_pin_hdr_standalone") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("UPI, ATM & Standalone PINs", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = cs.onSurface)
                                Text(filteredStandalone.size.toString(), style = MaterialTheme.typography.labelMedium.copy(fontFamily = extras.codeFont), color = extras.brandInk, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        itemsIndexed(filteredStandalone, key = { _, it -> "pp_sp_${it.id}" }) { idx, item ->
                            Box(Modifier.padding(horizontal = 16.dp)) {
                                PinGradientCard(
                                    item = item,
                                    gradient = pinColors[item.id] ?: ItemGradient.pickForItem(item.colorKey, item.id, idx),
                                    revealedSecrets = revealedSecrets,
                                    onCopy = onCopy,
                                    onRequestReveal = onRequestReveal,
                                    onHideSecret = onHideSecret,
                                    onEdit = { onEdit(item) },
                                )
                            }
                        }
                    }

                    if (showLinkedCards && filteredCardPins.isNotEmpty()) {
                        if (showStandalone && filteredStandalone.isNotEmpty()) {
                            item(key = "pp_pin_gap") { Spacer(Modifier.height(6.dp)) }
                        }
                        item(key = "pp_pin_hdr_cards") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Card PINs (from your Cards)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = cs.onSurface)
                                Text(filteredCardPins.size.toString(), style = MaterialTheme.typography.labelMedium.copy(fontFamily = extras.codeFont), color = extras.brandInk, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        itemsIndexed(filteredCardPins, key = { _, it -> "pp_cp_${it.id}" }) { idx, card ->
                            Box(Modifier.padding(horizontal = 16.dp)) {
                                LinkedCardPinTile(
                                    card = card,
                                    gradient = cardColors[card.id] ?: ItemGradient.pickForItem(card.colorKey, card.id, idx),
                                    revealedSecrets = revealedSecrets,
                                    onCopy = onCopy,
                                    onRequestReveal = onRequestReveal,
                                    onHideSecret = onHideSecret,
                                    onEditCard = { onEdit(card) },
                                )
                            }
                        }
                    }
                }
            }

            PinPassTab.PASSWORDS -> {
                val totpCount = logins.count { it.totpSecret.isNotBlank() }
                val filteredLogins = sortList(
                    logins.filter { login ->
                        CardHelpers.matchesSearch(login, searchQuery) && when (loginSubFilter) {
                            "2FA" -> login.totpSecret.isNotBlank()
                            "FLAGGED" -> login.id in flaggedLoginSet
                            "PINNED" -> login.isFavorite
                            else -> true
                        }
                    },
                )

                item(key = "pp_hero_logins") {
                    val badges = buildList {
                        if (totpCount > 0) add("$totpCount with 2FA")
                        if (flaggedLoginSet.isNotEmpty()) add("${flaggedLoginSet.size} flagged")
                        add("Autofill & browser CSV")
                    }
                    SectionHeroBanner(
                        section = VaultSection.LOGINS,
                        title = "Passwords & Logins",
                        subtitle = "Websites, app passwords & live 2FA codes ready for offline autofill.",
                        count = logins.size,
                        badges = badges,
                        primaryActionLabel = "Add login",
                        onPrimaryAction = { onAddOfType(ItemType.LOGIN) },
                        secondaryActionLabel = "Import CSV",
                        onSecondaryAction = onOpenBrowserImport,
                    )
                }

                if (logins.isNotEmpty()) {
                    item(key = "pp_login_filters") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item { ColorfulFilterChip("All", logins.size, loginSubFilter == "ALL", extras.brandStart, extras.brandEnd) { loginSubFilter = "ALL" } }
                            if (totpCount > 0) {
                                item { ColorfulFilterChip("2FA", totpCount, loginSubFilter == "2FA", extras.brandToneStart, extras.brandToneEnd) { loginSubFilter = if (loginSubFilter == "2FA") "ALL" else "2FA" } }
                            }
                            if (flaggedLoginSet.isNotEmpty()) {
                                item { ColorfulFilterChip("Flagged", flaggedLoginSet.size, loginSubFilter == "FLAGGED", extras.exportDanger, extras.accentStart) { loginSubFilter = if (loginSubFilter == "FLAGGED") "ALL" else "FLAGGED" } }
                            }
                            item { ColorfulFilterChip("Pinned", logins.count { it.isFavorite }, loginSubFilter == "PINNED", extras.accentStart, extras.accentEnd) { loginSubFilter = if (loginSubFilter == "PINNED") "ALL" else "PINNED" } }
                            item { ColorfulFilterChip(sortOrder.label, null, false, extras.brandToneStart, extras.brandToneEnd) { onCycleSort() } }
                        }
                    }
                }

                if (filteredLogins.isEmpty()) {
                    item(key = "pp_logins_empty") {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            EmptyVaultCard(
                                title = if (logins.isEmpty()) "No logins yet" else "No matching logins",
                                subtitle = if (logins.isEmpty()) "Add a login manually or import a compatible browser CSV export in seconds." else "Try clearing search or filters.",
                                primaryLabel = if (logins.isEmpty()) "Import browser CSV" else "Clear filter",
                                onPrimary = { if (logins.isEmpty()) onOpenBrowserImport() else { loginSubFilter = "ALL"; onSearchChange("") } },
                                secondaryLabel = if (logins.isEmpty()) "Add login" else null,
                                onSecondary = if (logins.isEmpty()) ({ onAddOfType(ItemType.LOGIN) }) else null,
                            )
                        }
                    }
                } else {
                    itemsIndexed(filteredLogins, key = { _, it -> "pp_lg_${it.id}" }) { idx, item ->
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            LoginGradientCard(
                                item = item,
                                gradient = loginColors[item.id] ?: ItemGradient.pickForItem(item.colorKey, item.id, idx),
                                onCopy = onCopy,
                                onPeekChanged = onPeekChanged,
                                onEdit = { onEdit(item) },
                            )
                        }
                    }
                }
            }

            PinPassTab.GENERATOR -> {
                item(key = "pp_gen") {
                    AnimatedContent(
                        targetState = Unit,
                        transitionSpec = { fadeIn(ExpressiveMotion.fastEffects()) togetherWith fadeOut(ExpressiveMotion.fastEffects()) },
                        label = "ppGen",
                    ) {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            GeneratorInlineContent(
                                onCopy = onCopy,
                                onCreateLoginWithPassword = onCreateLoginWithPassword,
                            )
                        }
                    }
                }
            }
        }
    }
}
