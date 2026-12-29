package dev.localvault.secure.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.localvault.secure.crypto.PasswordGenerator
import dev.localvault.secure.crypto.TotpGenerator
import dev.localvault.secure.model.CardBranding
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.CardTier
import dev.localvault.secure.model.ItemGradient
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.ParsedCardPaste
import dev.localvault.secure.model.VaultItem
import dev.localvault.secure.ui.components.BankLogoBadge
import dev.localvault.secure.ui.components.BankPickerDialog
import dev.localvault.secure.ui.components.BankSelectorRow
import dev.localvault.secure.ui.components.CardMiniPreview
import dev.localvault.secure.ui.components.CardNetworkLogoBadge
import dev.localvault.secure.ui.components.CardTierPill
import dev.localvault.secure.ui.components.ExpressiveSegmentedControl
import dev.localvault.secure.ui.components.GradientSwatchPicker
import dev.localvault.secure.ui.components.ItemGradientPreviewBanner
import dev.localvault.secure.ui.components.SecureDialogWindow
import dev.localvault.secure.ui.components.StrengthMeterBar
import dev.localvault.secure.ui.components.TotpLiveChip
import dev.localvault.secure.ui.components.TypeBadge
import dev.localvault.secure.ui.components.itemTypeIcon
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import kotlinx.coroutines.delay
import java.time.Instant
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorSheet(
    existingItem: VaultItem?,
    defaultType: ItemType,
    blockScreenshots: Boolean = true,
    prefillScan: ParsedCardPaste? = null,
    prefillPassword: String? = null,
    revealedSecrets: Map<String, Long> = emptyMap(),
    onRequestReveal: (secretKey: String, label: String) -> Unit = { _, _ -> },
    onHideSecret: (secretKey: String) -> Unit = {},
    onRequestScanCard: () -> Unit,
    onCopyTotp: (String) -> Unit,
    onCopyHistoryItem: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (VaultItem) -> Unit,
    onDelete: (VaultItem) -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val extras = LocalVaultExtraColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = existingItem != null

    var type by remember(existingItem, prefillScan, prefillPassword) {
        mutableStateOf(
            when {
                existingItem != null -> existingItem.type
                prefillScan != null -> ItemType.CARD
                prefillPassword != null -> ItemType.LOGIN
                else -> defaultType
            }
        )
    }
    var isFavorite by remember(existingItem) { mutableStateOf(existingItem?.isFavorite ?: false) }
    var colorKey by remember(existingItem) { mutableStateOf(existingItem?.colorKey.orEmpty()) }
    val previewId = remember(existingItem) { existingItem?.id ?: UUID.randomUUID().toString() }
    val resolvedAutoGradient = remember(previewId) { ItemGradient.pickForItem("", previewId) }
    val activeGradient = remember(colorKey, resolvedAutoGradient) { ItemGradient.fromKey(colorKey) ?: resolvedAutoGradient }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showReplacePassConfirm by remember { mutableStateOf(false) }

    // Reactive elapsedRealtime tick so locked saved CVV/PIN fields automatically re-lock after 20s
    var nowMs by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(revealedSecrets) {
        if (revealedSecrets.isEmpty()) return@LaunchedEffect
        while (true) {
            val cur = SystemClock.elapsedRealtime()
            nowMs = cur
            if (revealedSecrets.values.none { it > cur }) break
            delay(400L)
        }
    }

    val cvvKey = "$previewId:cvv"
    val pinKey = "$previewId:pin"
    val hasSavedCvv = existingItem?.type == ItemType.CARD && existingItem.cvv.isNotBlank()
    val hasSavedCardPin = existingItem?.type == ItemType.CARD && existingItem.pin.isNotBlank()
    val hasSavedStandalonePin = existingItem?.type == ItemType.PIN && existingItem.pin.isNotBlank()
    val cvvLocked = hasSavedCvv && (revealedSecrets[cvvKey] ?: 0L) <= nowMs
    val cardPinLocked = hasSavedCardPin && (revealedSecrets[pinKey] ?: 0L) <= nowMs
    val standalonePinLocked = hasSavedStandalonePin && (revealedSecrets[pinKey] ?: 0L) <= nowMs

    // Never hydrate locked CVV/PIN plaintext into Compose TextField state; only load after step-up unlock.
    var cvvEdited by remember(existingItem?.id) { mutableStateOf(false) }
    var cardPinEdited by remember(existingItem?.id) { mutableStateOf(false) }
    var standalonePinEdited by remember(existingItem?.id) { mutableStateOf(false) }

    // Card fields
    var cardNumber by remember(existingItem, prefillScan) {
        mutableStateOf(CardHelpers.digitsOnly(prefillScan?.digits ?: existingItem?.number.orEmpty()).take(19))
    }
    var cardNickname by remember(existingItem) { mutableStateOf(existingItem?.nickname.orEmpty()) }
    var cardNetwork by remember(existingItem, prefillScan) {
        mutableStateOf(prefillScan?.network?.ifEmpty { null } ?: existingItem?.network.orEmpty())
    }
    var cardLast4 by remember(existingItem, prefillScan) {
        mutableStateOf(prefillScan?.last4?.ifEmpty { null } ?: existingItem?.last4.orEmpty())
    }
    var cardExpiry by remember(existingItem, prefillScan) {
        mutableStateOf(prefillScan?.expiry?.ifEmpty { null } ?: existingItem?.expiry.orEmpty())
    }
    var cardCvv by remember(existingItem, prefillScan) {
        mutableStateOf(
            when {
                hasSavedCvv -> "" // stays empty while locked; ignores prefillScan.cvv so locked CVV cannot be overwritten
                else -> prefillScan?.cvv.orEmpty()
            }
        )
    }
    var cardPin by remember(existingItem) { mutableStateOf("") }
    var cardBankKey by remember(existingItem) { mutableStateOf(existingItem?.bankKey.orEmpty()) }
    var cardTier by remember(existingItem) { mutableStateOf(existingItem?.cardTier.orEmpty()) }
    var cardName by remember(existingItem, prefillScan) {
        mutableStateOf(prefillScan?.cardholderName?.ifEmpty { null } ?: existingItem?.name.orEmpty())
    }
    var cardBillDate by remember(existingItem) { mutableStateOf(existingItem?.billDate.orEmpty()) }
    var cardDueDate by remember(existingItem) { mutableStateOf(existingItem?.dueDate.orEmpty()) }
    var cardNotes by remember(existingItem) { mutableStateOf(existingItem?.notes.orEmpty()) }
    var autofillLabel by remember(prefillScan) { mutableStateOf(if (prefillScan != null) "Scanned offline from card" else null) }
    var previewRevealed by remember(existingItem?.id) { mutableStateOf(false) }
    var showNewCvv by remember(existingItem?.id) { mutableStateOf(false) }
    var showNewCardPin by remember(existingItem?.id) { mutableStateOf(false) }
    var networkExpanded by remember { mutableStateOf(false) }
    var showBankPickerForCard by remember { mutableStateOf(false) }

    // Login fields
    var loginSite by remember(existingItem) { mutableStateOf(existingItem?.site.orEmpty()) }
    var loginUrl by remember(existingItem) { mutableStateOf(existingItem?.url.orEmpty()) }
    var loginUsername by remember(existingItem) { mutableStateOf(existingItem?.username.orEmpty()) }
    var loginPassword by remember(existingItem, prefillPassword) { mutableStateOf(prefillPassword ?: existingItem?.password.orEmpty()) }
    var loginTotp by remember(existingItem) { mutableStateOf(existingItem?.totpSecret.orEmpty()) }
    var loginNotes by remember(existingItem) { mutableStateOf(existingItem?.notes.orEmpty()) }
    var showPassword by remember(existingItem?.id) { mutableStateOf(prefillPassword != null) }
    var showTotp by remember(existingItem?.id) { mutableStateOf(false) }
    var showHistory by remember(existingItem?.id) { mutableStateOf(false) }
    var revealedHistoryIdx by remember(existingItem?.id) { mutableStateOf<Int?>(null) }

    // Standalone PIN fields
    var pinLabel by remember(existingItem) { mutableStateOf(existingItem?.label.orEmpty()) }
    var pinApp by remember(existingItem) { mutableStateOf(existingItem?.pinApp.orEmpty()) }
    var pinValue by remember(existingItem) { mutableStateOf("") }
    var pinNotes by remember(existingItem) { mutableStateOf(existingItem?.notes.orEmpty()) }
    var pinBankKey by remember(existingItem) { mutableStateOf(existingItem?.bankKey.orEmpty()) }
    var showBankPickerForPin by remember { mutableStateOf(false) }
    var showNewPinValue by remember(existingItem?.id) { mutableStateOf(false) }

    // Key fields
    var keyLabel by remember(existingItem) { mutableStateOf(existingItem?.label.orEmpty()) }
    var keyValue by remember(existingItem) { mutableStateOf(existingItem?.value.orEmpty()) }
    var keyNotes by remember(existingItem) { mutableStateOf(existingItem?.notes.orEmpty()) }
    var showKeyValue by remember(existingItem?.id) { mutableStateOf(existingItem == null) }

    // Note field
    var noteText by remember(existingItem) { mutableStateOf(existingItem?.text.orEmpty()) }

    LaunchedEffect(cvvLocked, existingItem?.id) {
        if (!hasSavedCvv) return@LaunchedEffect
        if (!cvvLocked && !cvvEdited) cardCvv = existingItem!!.cvv
        else if (cvvLocked) { cardCvv = ""; cvvEdited = false }
    }
    LaunchedEffect(cardPinLocked, existingItem?.id) {
        if (!hasSavedCardPin) return@LaunchedEffect
        if (!cardPinLocked && !cardPinEdited) cardPin = existingItem!!.pin
        else if (cardPinLocked) { cardPin = ""; cardPinEdited = false }
    }
    LaunchedEffect(standalonePinLocked, existingItem?.id) {
        if (!hasSavedStandalonePin) return@LaunchedEffect
        if (!standalonePinLocked && !standalonePinEdited) pinValue = existingItem!!.pin
        else if (standalonePinLocked) { pinValue = ""; standalonePinEdited = false }
    }

    var dirty by remember { mutableStateOf(prefillScan != null || prefillPassword != null) }
    val fieldShape = RoundedCornerShape(16.dp)

    fun applySmartPaste(raw: String) {
        val parsed = CardHelpers.parseCardPaste(raw.take(4096)) ?: return
        dirty = true
        cardNumber = parsed.digits.take(19)
        val filled = mutableListOf<String>()
        if (parsed.last4.isNotEmpty()) { cardLast4 = parsed.last4; filled.add("last4") }
        if (parsed.network.isNotEmpty()) { cardNetwork = parsed.network; filled.add(parsed.network) }
        if (parsed.expiry.isNotEmpty()) { cardExpiry = parsed.expiry; filled.add("expiry") }
        if (parsed.cvv.isNotEmpty() && !hasSavedCvv && cardCvv.isBlank()) { cardCvv = parsed.cvv; cvvEdited = true; filled.add("CVV") }
        if (parsed.cardholderName.isNotEmpty() && cardName.isBlank()) { cardName = parsed.cardholderName; filled.add("name") }
        autofillLabel = if (filled.isNotEmpty()) "Filled ${filled.joinToString(", ")}" else "Auto-filled"
    }

    fun pasteFromClipboard() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val txt = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.take(4096).orEmpty()
        if (txt.isNotBlank()) applySmartPaste(txt)
    }

    fun requestClose() {
        if (dirty) showDiscardConfirm = true else onDismiss()
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = {
                SecureDialogWindow(blockScreenshots)
                Text("Discard changes?")
            },
            text = { Text("Unsaved edits will be lost.") },
            confirmButton = {
                Button(onClick = { showDiscardConfirm = false; onDismiss() }, shape = CircleShape) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("Keep editing") }
            },
        )
    }

    if (showReplacePassConfirm) {
        AlertDialog(
            onDismissRequest = { showReplacePassConfirm = false },
            title = {
                SecureDialogWindow(blockScreenshots)
                Text("Replace password?")
            },
            text = { Text("Your current password will be saved in Password History when you tap Save.") },
            confirmButton = {
                Button(
                    onClick = {
                        showReplacePassConfirm = false
                        loginPassword = PasswordGenerator.generateRandom(20, true, true, true, true)
                        showPassword = true
                        dirty = true
                    },
                    shape = CircleShape,
                ) { Text("Generate") }
            },
            dismissButton = {
                TextButton(onClick = { showReplacePassConfirm = false }) { Text("Cancel") }
            },
        )
    }

    if (showBankPickerForCard) {
        BankPickerDialog(
            selectedBankKey = cardBankKey,
            blockScreenshots = blockScreenshots,
            onSelectBank = { bank ->
                cardBankKey = bank?.key.orEmpty()
                dirty = true
            },
            onDismiss = { showBankPickerForCard = false },
        )
    }

    if (showBankPickerForPin) {
        BankPickerDialog(
            selectedBankKey = pinBankKey,
            blockScreenshots = blockScreenshots,
            onSelectBank = { bank ->
                pinBankKey = bank?.key.orEmpty()
                dirty = true
            },
            onDismiss = { showBankPickerForPin = false },
        )
    }

    ModalBottomSheet(
        onDismissRequest = ::requestClose,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = cs.surfaceContainerLow,
    ) {
        SecureDialogWindow(
            blockScreenshots = blockScreenshots,
            forceSecure = (hasSavedCvv && !cvvLocked) || (hasSavedCardPin && !cardPinLocked) || (hasSavedStandalonePin && !standalonePinLocked),
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = ::requestClose) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                    Text(if (isEditing) "Edit ${type.singular.lowercase()}" else "Add item", style = MaterialTheme.typography.titleLarge)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { isFavorite = !isFavorite; dirty = true }) {
                        Icon(
                            if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Pin item",
                            tint = if (isFavorite) extras.warning else cs.onSurfaceVariant,
                        )
                    }
                    if (isEditing) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = cs.error)
                        }
                    }
                }
            }
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Delete confirmation
                AnimatedVisibility(visible = showDeleteConfirm) {
                    Surface(shape = RoundedCornerShape(16.dp), color = cs.errorContainer, contentColor = cs.onErrorContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Delete this item? You'll have 5 seconds to undo.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(
                                    onClick = { showDeleteConfirm = false },
                                    colors = ButtonDefaults.textButtonColors(contentColor = cs.onErrorContainer),
                                ) { Text("Cancel") }
                                Spacer(Modifier.size(8.dp))
                                Button(
                                    onClick = { existingItem?.let(onDelete) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = extras.exportDanger, contentColor = Color.White),
                                ) { Text("Delete") }
                            }
                        }
                    }
                }

                // Type chooser when adding, clean badge when editing (fixes 1.74:1 disabled contrast!)
                if (!isEditing) {
                    ExpressiveSegmentedControl(
                        options = ItemType.entries.map { it to it.singular },
                        selected = type,
                        onSelect = { type = it; errorMsg = null },
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TypeBadge(type, cardNetwork)
                        Text(type.singular, style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant)
                    }
                }

                errorMsg?.let { msg ->
                    Surface(shape = RoundedCornerShape(12.dp), color = cs.errorContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(msg, color = cs.onErrorContainer, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(12.dp))
                    }
                }

                AnimatedContent(
                    targetState = type,
                    transitionSpec = { fadeIn(ExpressiveMotion.fastEffects()) togetherWith fadeOut(ExpressiveMotion.fastEffects()) },
                    label = "editorTypeBody",
                ) { activeType ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (activeType) {
                            ItemType.CARD -> {
                                val selectedBank = remember(cardBankKey) { CardBranding.findBank(cardBankKey) }
                                val suggestedBank = remember(cardBankKey, cardNickname) {
                                    if (cardBankKey.isBlank()) CardBranding.detectBankFromText(cardNickname) else null
                                }
                                CardMiniPreview(
                                    nickname = cardNickname,
                                    network = cardNetwork,
                                    number = cardNumber,
                                    expiry = cardExpiry,
                                    holderName = cardName,
                                    revealed = previewRevealed,
                                    gradient = activeGradient,
                                    bankKey = cardBankKey,
                                    cardTier = cardTier,
                                    onToggleReveal = { previewRevealed = !previewRevealed },
                                )
                                BankSelectorRow(
                                    selectedBank = selectedBank,
                                    onClick = { showBankPickerForCard = true },
                                    onMatchColor = selectedBank?.let { b ->
                                        {
                                            colorKey = b.suggestedGradient.key
                                            dirty = true
                                        }
                                    },
                                )
                                AnimatedVisibility(visible = suggestedBank != null) {
                                    suggestedBank?.let { sBank ->
                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(cs.primaryContainer)
                                                .clickable {
                                                    cardBankKey = sBank.key
                                                    if (colorKey.isBlank()) colorKey = sBank.suggestedGradient.key
                                                    dirty = true
                                                }
                                                .padding(start = 8.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            BankLogoBadge(bank = sBank, size = 24.dp, corner = 7.dp)
                                            Text(
                                                "Detected ${sBank.fullName} · Tap to apply",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = cs.onPrimaryContainer,
                                            )
                                        }
                                    }
                                }
                                GradientSwatchPicker(
                                    selectedKey = colorKey,
                                    resolvedAuto = resolvedAutoGradient,
                                    onSelectKey = { colorKey = it; dirty = true },
                                )

                                // Quick actions: Scan offline + Smart paste
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    FilledTonalButton(onClick = onRequestScanCard, shape = CircleShape, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text("Scan card")
                                    }
                                    OutlinedButton(onClick = ::pasteFromClipboard, shape = CircleShape, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text("Smart paste")
                                    }
                                }

                                AnimatedVisibility(visible = autofillLabel != null) {
                                    Row(
                                        modifier = Modifier.clip(CircleShape).background(extras.successContainer).padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = extras.onSuccessContainer, modifier = Modifier.size(14.dp))
                                        Text(autofillLabel.orEmpty(), style = MaterialTheme.typography.labelMedium, color = extras.onSuccessContainer)
                                    }
                                }

                                val luhn = CardHelpers.luhnValid(cardNumber)
                                OutlinedTextField(
                                    value = CardHelpers.formatCardFours(cardNumber),
                                    onValueChange = { raw ->
                                        dirty = true
                                        val delta = raw.length - CardHelpers.formatCardFours(cardNumber).length
                                        if (delta >= 6 || raw.contains("/") || raw.contains("|") || raw.contains("\n")) {
                                            applySmartPaste(raw)
                                        } else {
                                            val d = CardHelpers.digitsOnly(raw).take(19)
                                            cardNumber = d
                                            if (d.length >= 4) cardLast4 = d.takeLast(4)
                                            CardHelpers.detectCardNetwork(d).takeIf { it.isNotEmpty() }?.let { cardNetwork = it }
                                        }
                                    },
                                    label = { Text("Card number") },
                                    supportingText = {
                                        val (txt, col) = when {
                                            cardNumber.isEmpty() -> "Tap preview above to reveal or mask digits." to cs.onSurfaceVariant
                                            luhn == true -> "${cardNumber.length} digits · Luhn check OK" to extras.success
                                            luhn == false -> "${cardNumber.length} digits · Check digit mismatch (still allowed)" to cs.error
                                            else -> "${cardNumber.length} digits" to cs.onSurfaceVariant
                                        }
                                        Text(txt, color = col, style = MaterialTheme.typography.bodySmall)
                                    },
                                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                    shape = fieldShape,
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                OutlinedTextField(
                                    value = cardNickname,
                                    onValueChange = { cardNickname = it; dirty = true },
                                    label = { Text("Nickname") },
                                    placeholder = { Text("e.g. Travel Sapphire") },
                                    shape = fieldShape,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                // Row 1: Expiry & Last 4
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedTextField(
                                        value = cardExpiry,
                                        onValueChange = { raw ->
                                            dirty = true
                                            val norm = CardHelpers.normalizeExpiry(raw)
                                            cardExpiry = when {
                                                raw.length > cardExpiry.length + 2 && norm.isNotEmpty() -> norm
                                                raw.length > cardExpiry.length && !raw.contains("/") -> CardHelpers.formatExpiryTyping(raw)
                                                else -> raw.take(7)
                                            }
                                        },
                                        label = { Text("Expiry (MM/YY)") },
                                        placeholder = { Text("08/29") },
                                        textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                        shape = fieldShape,
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedTextField(
                                        value = cardLast4,
                                        onValueChange = { cardLast4 = CardHelpers.digitsOnly(it).take(4); dirty = true },
                                        label = { Text("Last 4") },
                                        textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                        shape = fieldShape,
                                        singleLine = true,
                                        modifier = Modifier.weight(0.85f),
                                    )
                                }

                                // Row 2: Step-up protected CVV & Card PIN (4–6 digits)
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedTextField(
                                        value = cardCvv,
                                        onValueChange = { if (!cvvLocked) { cardCvv = CardHelpers.digitsOnly(it).take(4); cvvEdited = true; dirty = true } },
                                        readOnly = cvvLocked,
                                        label = { Text("CVV") },
                                        placeholder = if (cvvLocked) ({ Text("•••") }) else null,
                                        supportingText = if (hasSavedCvv) {
                                            { Text(if (cvvLocked) "Locked · tap lock" else "Unlocked (20s)", style = MaterialTheme.typography.labelSmall) }
                                        } else null,
                                        visualTransformation = dev.localvault.secure.ui.components.rememberSecretFieldTransformation(
                                            revealed = !cvvLocked && (hasSavedCvv || showNewCvv),
                                            charset = dev.localvault.secure.ui.components.ScrambleCharset.DIGITS,
                                            durationMs = 320,
                                            triggerKey = if (hasSavedCvv) revealedSecrets[cvvKey] else showNewCvv,
                                        ),
                                        trailingIcon = {
                                            if (cvvLocked) {
                                                IconButton(onClick = { onRequestReveal(cvvKey, "${cardNickname.ifBlank { "Card" }} · CVV") }) {
                                                    Icon(Icons.Rounded.Lock, contentDescription = "Verify to view CVV")
                                                }
                                            } else if (hasSavedCvv) {
                                                IconButton(onClick = { onHideSecret(cvvKey) }) {
                                                    Icon(Icons.Rounded.VisibilityOff, contentDescription = "Lock CVV")
                                                }
                                            } else {
                                                IconButton(onClick = { showNewCvv = !showNewCvv }) {
                                                    Icon(if (showNewCvv) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle CVV")
                                                }
                                            }
                                        },
                                        textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                                        shape = fieldShape,
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedTextField(
                                        value = cardPin,
                                        onValueChange = { if (!cardPinLocked) { cardPin = CardHelpers.digitsOnly(it).take(6); cardPinEdited = true; dirty = true } },
                                        readOnly = cardPinLocked,
                                        label = { Text("Card PIN") },
                                        placeholder = { Text(if (cardPinLocked) "••••" else "4–6 digits") },
                                        supportingText = if (hasSavedCardPin) {
                                            { Text(if (cardPinLocked) "Locked · tap lock" else "Unlocked (20s)", style = MaterialTheme.typography.labelSmall) }
                                        } else null,
                                        visualTransformation = dev.localvault.secure.ui.components.rememberSecretFieldTransformation(
                                            revealed = !cardPinLocked && (hasSavedCardPin || showNewCardPin),
                                            charset = dev.localvault.secure.ui.components.ScrambleCharset.DIGITS,
                                            durationMs = 320,
                                            triggerKey = if (hasSavedCardPin) revealedSecrets[pinKey] else showNewCardPin,
                                        ),
                                        trailingIcon = {
                                            if (cardPinLocked) {
                                                IconButton(onClick = { onRequestReveal(pinKey, "${cardNickname.ifBlank { "Card" }} · Card PIN") }) {
                                                    Icon(Icons.Rounded.Lock, contentDescription = "Verify to view Card PIN")
                                                }
                                            } else if (hasSavedCardPin) {
                                                IconButton(onClick = { onHideSecret(pinKey) }) {
                                                    Icon(Icons.Rounded.VisibilityOff, contentDescription = "Lock Card PIN")
                                                }
                                            } else {
                                                IconButton(onClick = { showNewCardPin = !showNewCardPin }) {
                                                    Icon(if (showNewCardPin) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle Card PIN")
                                                }
                                            }
                                        },
                                        textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                                        shape = fieldShape,
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                ExposedDropdownMenuBox(expanded = networkExpanded, onExpandedChange = { networkExpanded = it }, modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = cardNetwork.ifEmpty { "Auto / Other" },
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Card network") },
                                        leadingIcon = {
                                            CardNetworkLogoBadge(network = cardNetwork, compact = true, modifier = Modifier.padding(start = 8.dp, end = 4.dp))
                                        },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(networkExpanded) },
                                        shape = fieldShape,
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                                    )
                                    ExposedDropdownMenu(expanded = networkExpanded, onDismissRequest = { networkExpanded = false }) {
                                        CardHelpers.NETWORKS.forEach { net ->
                                            DropdownMenuItem(
                                                leadingIcon = { CardNetworkLogoBadge(network = net, compact = true) },
                                                text = { Text(net.ifEmpty { "Auto / Other" }, fontWeight = if (cardNetwork == net) FontWeight.Bold else FontWeight.Normal) },
                                                onClick = { cardNetwork = net; networkExpanded = false; dirty = true },
                                            )
                                        }
                                    }
                                }

                                // Dynamic Card Tier / Type selector (Visa Infinite/Signature, Mastercard World Elite, RuPay Select, etc.)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Card variant / tier", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                                        CardTier.fromKey(cardTier)?.let { activeTier ->
                                            Text(activeTier.label, style = MaterialTheme.typography.labelMedium, color = cs.primary)
                                        }
                                    }
                                    val tierOptions = remember(cardNetwork) { CardBranding.tiersForNetwork(cardNetwork) }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        item(key = "tier_none") {
                                            val sel = cardTier.isBlank()
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (sel) cs.primary else cs.surfaceContainerHigh)
                                                    .clickable { cardTier = ""; dirty = true }
                                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    "None",
                                                    color = if (sel) cs.onPrimary else cs.onSurfaceVariant,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                        items(tierOptions, key = { it.key }) { tierOpt ->
                                            val sel = cardTier.equals(tierOpt.key, ignoreCase = true)
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (sel) cs.primaryContainer else cs.surfaceContainerHigh)
                                                    .clickable { cardTier = if (sel) "" else tierOpt.key; dirty = true }
                                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                CardTierPill(tierKey = tierOpt.key)
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(cardName, { cardName = it; dirty = true }, label = { Text("Name on card") }, shape = fieldShape, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), modifier = Modifier.fillMaxWidth())

                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedTextField(cardBillDate, { cardBillDate = it; dirty = true }, label = { Text("Bill day") }, placeholder = { Text("1–31") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = fieldShape, singleLine = true, modifier = Modifier.weight(1f))
                                    OutlinedTextField(cardDueDate, { cardDueDate = it; dirty = true }, label = { Text("Due day") }, placeholder = { Text("1–31") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = fieldShape, singleLine = true, modifier = Modifier.weight(1f))
                                }

                                OutlinedTextField(cardNotes, { cardNotes = it; dirty = true }, label = { Text("Notes") }, shape = fieldShape, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                            }

                            ItemType.LOGIN -> {
                                val pwStrength = remember(loginPassword) { PasswordGenerator.estimateStrength(loginPassword) }
                                ItemGradientPreviewBanner(
                                    title = loginSite.ifBlank { CardHelpers.displayHost(loginUrl).ifBlank { "New password" } },
                                    subtitle = loginUsername.ifBlank { CardHelpers.displayHost(loginUrl) },
                                    icon = itemTypeIcon(ItemType.LOGIN),
                                    gradient = activeGradient,
                                )
                                GradientSwatchPicker(
                                    selectedKey = colorKey,
                                    resolvedAuto = resolvedAutoGradient,
                                    onSelectKey = { colorKey = it; dirty = true },
                                )
                                OutlinedTextField(loginSite, { loginSite = it; dirty = true }, label = { Text("Site") }, shape = fieldShape, singleLine = true, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next), modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(loginUrl, { loginUrl = it; dirty = true }, label = { Text("URL") }, placeholder = { Text("https://example.com") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false, imeAction = ImeAction.Next), shape = fieldShape, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(loginUsername, { loginUsername = it; dirty = true }, label = { Text("Username") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false, imeAction = ImeAction.Next), shape = fieldShape, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(
                                    value = loginPassword,
                                    onValueChange = { loginPassword = it; dirty = true },
                                    label = { Text("Password") },
                                    visualTransformation = dev.localvault.secure.ui.components.rememberSecretFieldTransformation(
                                        revealed = showPassword,
                                        charset = dev.localvault.secure.ui.components.ScrambleCharset.PASSWORD,
                                        durationMs = 340,
                                        triggerKey = showPassword,
                                    ),
                                    trailingIcon = {
                                        IconButton(onClick = { showPassword = !showPassword }) {
                                            Icon(if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle password")
                                        }
                                    },
                                    textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                                    shape = fieldShape,
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                StrengthMeterBar(pwStrength)
                                FilledTonalButton(
                                    onClick = {
                                        if (loginPassword.isNotEmpty()) showReplacePassConfirm = true
                                        else {
                                            loginPassword = PasswordGenerator.generateRandom(20, true, true, true, true)
                                            showPassword = true
                                            dirty = true
                                        }
                                    },
                                    shape = CircleShape,
                                ) {
                                    Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(8.dp))
                                    Text("Generate strong password")
                                }

                                OutlinedTextField(
                                    value = loginTotp,
                                    onValueChange = { loginTotp = it; dirty = true },
                                    label = { Text("2FA / TOTP secret (optional)") },
                                    placeholder = { Text("Base32 key or otpauth:// URI") },
                                    visualTransformation = dev.localvault.secure.ui.components.rememberSecretFieldTransformation(
                                        revealed = showTotp,
                                        charset = dev.localvault.secure.ui.components.ScrambleCharset.PASSWORD,
                                        durationMs = 320,
                                        triggerKey = showTotp,
                                    ),
                                    trailingIcon = {
                                        IconButton(onClick = { showTotp = !showTotp }) {
                                            Icon(if (showTotp) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle 2FA secret")
                                        }
                                    },
                                    supportingText = {
                                        if (loginTotp.isNotBlank() && TotpGenerator.parse(loginTotp) == null) {
                                            Text("Invalid Base32 secret or otpauth:// URI", color = cs.error)
                                        } else {
                                            Text("Generates offline 30s authenticator codes on the Home row.")
                                        }
                                    },
                                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.5.sp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                                    shape = fieldShape,
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (TotpGenerator.parse(loginTotp) != null) {
                                    TotpLiveChip(loginTotp) { onCopyTotp(it) }
                                }

                                // Password History Accordion (masked by default behind per-row eye toggle)
                                val hist = existingItem?.passwordHistory.orEmpty()
                                if (hist.isNotEmpty()) {
                                    Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                                        Column {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().clickable { showHistory = !showHistory; if (!showHistory) revealedHistoryIdx = null }.padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Text("Password history (${hist.size})", style = MaterialTheme.typography.labelLarge)
                                                }
                                                Icon(if (showHistory) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
                                            }
                                            AnimatedVisibility(visible = showHistory) {
                                                Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    hist.forEachIndexed { idx, oldPw ->
                                                        val shown = revealedHistoryIdx == idx
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(cs.surface).clickable { onCopyHistoryItem(oldPw) }.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            val shownHistoryText = dev.localvault.secure.ui.components.rememberScrambleText(
                                                                target = oldPw,
                                                                revealed = shown,
                                                                maskedText = "••••••••••••",
                                                                charset = dev.localvault.secure.ui.components.ScrambleCharset.PASSWORD,
                                                                durationMs = 340,
                                                                triggerKey = shown,
                                                            )
                                                            Text(shownHistoryText, fontFamily = FontFamily.Monospace, fontSize = 12.5.sp, modifier = Modifier.weight(1f), maxLines = 1)
                                                            IconButton(onClick = { revealedHistoryIdx = if (shown) null else idx }) {
                                                                Icon(if (shown) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle history entry", modifier = Modifier.size(18.dp))
                                                            }
                                                            TextButton(onClick = { onCopyHistoryItem(oldPw) }) {
                                                                Text("Copy", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(loginNotes, { loginNotes = it; dirty = true }, label = { Text("Notes") }, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false), shape = fieldShape, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                            }

                            ItemType.PIN -> {
                                val pinLen = CardHelpers.digitsOnly(pinValue).length
                                val selectedPinBank = remember(pinBankKey) { CardBranding.findBank(pinBankKey) }
                                val previewMask = if (standalonePinLocked) "••••" else if (pinLen > 0) "•".repeat(pinLen.coerceAtMost(12)) else "4 or 6-digit PIN"
                                ItemGradientPreviewBanner(
                                    title = pinLabel.ifBlank { pinApp.ifBlank { "New PIN" } },
                                    subtitle = listOfNotNull(selectedPinBank?.shortName, pinApp.takeIf { it.isNotBlank() }, previewMask).joinToString(" · "),
                                    icon = itemTypeIcon(ItemType.PIN),
                                    gradient = activeGradient,
                                )
                                BankSelectorRow(
                                    selectedBank = selectedPinBank,
                                    onClick = { showBankPickerForPin = true },
                                    onMatchColor = selectedPinBank?.let { b ->
                                        {
                                            colorKey = b.suggestedGradient.key
                                            dirty = true
                                        }
                                    },
                                )
                                GradientSwatchPicker(
                                    selectedKey = colorKey,
                                    resolvedAuto = resolvedAutoGradient,
                                    onSelectKey = { colorKey = it; dirty = true },
                                )
                                OutlinedTextField(
                                    value = pinLabel,
                                    onValueChange = { pinLabel = it; dirty = true },
                                    label = { Text("Label") },
                                    placeholder = { Text("e.g. UPI PIN, ATM PIN, Locker") },
                                    shape = fieldShape,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = pinApp,
                                    onValueChange = { pinApp = it; dirty = true },
                                    label = { Text("Bank / App (optional)") },
                                    placeholder = { Text("e.g. HDFC UPI · 6-digit") },
                                    shape = fieldShape,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = pinValue,
                                    onValueChange = { if (!standalonePinLocked) { pinValue = CardHelpers.digitsOnly(it).take(12); standalonePinEdited = true; dirty = true } },
                                    readOnly = standalonePinLocked,
                                    label = { Text("PIN (4–12 digits)") },
                                    placeholder = if (standalonePinLocked) ({ Text("••••••") }) else null,
                                    supportingText = {
                                        val msg = when {
                                            standalonePinLocked -> "Locked · tap lock icon to verify before viewing or editing."
                                            hasSavedStandalonePin -> "Unlocked for 20s · saved encrypted inside vault."
                                            pinLen in listOf(4, 6) -> "$pinLen-digit PIN · protected behind step-up lock."
                                            pinLen > 0 -> "$pinLen digits (enter 4–12 digits)"
                                            else -> "Requires fingerprint, 6-digit security PIN, or passphrase to reveal."
                                        }
                                        Text(msg, style = MaterialTheme.typography.bodySmall)
                                    },
                                    visualTransformation = dev.localvault.secure.ui.components.rememberSecretFieldTransformation(
                                        revealed = !standalonePinLocked && (hasSavedStandalonePin || showNewPinValue),
                                        charset = dev.localvault.secure.ui.components.ScrambleCharset.DIGITS,
                                        durationMs = 340,
                                        triggerKey = if (hasSavedStandalonePin) revealedSecrets[pinKey] else showNewPinValue,
                                    ),
                                    trailingIcon = {
                                        if (standalonePinLocked) {
                                            IconButton(onClick = { onRequestReveal(pinKey, "${pinLabel.ifBlank { "PIN" }} · PIN") }) {
                                                Icon(Icons.Rounded.Lock, contentDescription = "Verify to view PIN")
                                            }
                                        } else if (hasSavedStandalonePin) {
                                            IconButton(onClick = { onHideSecret(pinKey) }) {
                                                Icon(Icons.Rounded.VisibilityOff, contentDescription = "Lock PIN")
                                            }
                                        } else {
                                            IconButton(onClick = { showNewPinValue = !showNewPinValue }) {
                                                Icon(if (showNewPinValue) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle PIN")
                                            }
                                        }
                                    },
                                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 16.sp, letterSpacing = 1.sp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                                    shape = fieldShape,
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(pinNotes, { pinNotes = it; dirty = true }, label = { Text("Notes") }, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false), shape = fieldShape, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                            }

                            ItemType.KEY -> {
                                ItemGradientPreviewBanner(
                                    title = keyLabel.ifBlank { "New key" },
                                    subtitle = CardHelpers.maskKeyPreview(keyValue),
                                    icon = itemTypeIcon(ItemType.KEY),
                                    gradient = activeGradient,
                                )
                                GradientSwatchPicker(
                                    selectedKey = colorKey,
                                    resolvedAuto = resolvedAutoGradient,
                                    onSelectKey = { colorKey = it; dirty = true },
                                )
                                OutlinedTextField(keyLabel, { keyLabel = it; dirty = true }, label = { Text("Label") }, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false), shape = fieldShape, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(
                                    value = keyValue,
                                    onValueChange = { keyValue = it; dirty = true },
                                    label = { Text("Value") },
                                    visualTransformation = dev.localvault.secure.ui.components.rememberSecretFieldTransformation(
                                        revealed = showKeyValue,
                                        charset = dev.localvault.secure.ui.components.ScrambleCharset.PASSWORD,
                                        durationMs = 360,
                                        triggerKey = showKeyValue,
                                    ),
                                    trailingIcon = {
                                        IconButton(onClick = { showKeyValue = !showKeyValue }) {
                                            Icon(if (showKeyValue) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle key visibility")
                                        }
                                    },
                                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                                    shape = fieldShape,
                                    minLines = if (showKeyValue) 3 else 1,
                                    maxLines = 8,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(keyNotes, { keyNotes = it; dirty = true }, label = { Text("Notes") }, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false), shape = fieldShape, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                            }

                            ItemType.NOTE -> {
                                val (nTitle, _) = CardHelpers.noteTitleAndBody(noteText)
                                ItemGradientPreviewBanner(
                                    title = nTitle.ifBlank { "New note" },
                                    subtitle = "Colored private note",
                                    icon = itemTypeIcon(ItemType.NOTE),
                                    gradient = activeGradient,
                                )
                                GradientSwatchPicker(
                                    selectedKey = colorKey,
                                    resolvedAuto = resolvedAutoGradient,
                                    onSelectKey = { colorKey = it; dirty = true },
                                )
                                OutlinedTextField(noteText, { noteText = it; dirty = true }, label = { Text("Free text") }, placeholder = { Text("First line becomes row title") }, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false), shape = fieldShape, minLines = 6, maxLines = 12, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = ::requestClose) { Text("Cancel") }
                Spacer(Modifier.size(8.dp))
                Button(
                    shape = CircleShape,
                    modifier = Modifier.height(48.dp),
                    onClick = {
                        val now = Instant.now().toString()
                        val id = existingItem?.id ?: previewId
                        val createdAt = existingItem?.createdAt ?: now
                        when (type) {
                            ItemType.CARD -> {
                                val digits = CardHelpers.digitsOnly(cardNumber)
                                val l4 = CardHelpers.digitsOnly(cardLast4).takeLast(4).ifEmpty { digits.takeLast(4) }
                                val finalCvv = if (hasSavedCvv && !cvvEdited && (cvvLocked || cardCvv.isBlank())) {
                                    existingItem!!.cvv
                                } else {
                                    CardHelpers.digitsOnly(cardCvv).take(4)
                                }
                                val pinDigits = if (hasSavedCardPin && !cardPinEdited && (cardPinLocked || cardPin.isBlank())) {
                                    existingItem!!.pin
                                } else {
                                    CardHelpers.digitsOnly(cardPin).take(6)
                                }
                                if (cardNickname.isBlank() && digits.isEmpty() && l4.isEmpty()) {
                                    errorMsg = "Enter a nickname, card number, or last 4 digits."; return@Button
                                }
                                if (pinDigits.isNotEmpty() && pinDigits.length !in 4..6) {
                                    errorMsg = "Card PIN must be 4 to 6 digits."; return@Button
                                }
                                onSave(
                                    VaultItem(
                                        id = id,
                                        type = ItemType.CARD,
                                        createdAt = createdAt,
                                        updatedAt = now,
                                        isFavorite = isFavorite,
                                        colorKey = colorKey,
                                        nickname = cardNickname.trim(),
                                        network = cardNetwork.ifBlank { CardHelpers.detectCardNetwork(digits) },
                                        last4 = l4,
                                        number = if (digits.isNotEmpty()) CardHelpers.formatCardFours(digits) else "",
                                        expiry = CardHelpers.normalizeExpiry(cardExpiry).ifEmpty { cardExpiry.trim() },
                                        cvv = finalCvv,
                                        pin = pinDigits,
                                        bankKey = cardBankKey,
                                        cardTier = cardTier,
                                        name = cardName.trim(),
                                        billDate = cardBillDate.trim(),
                                        dueDate = cardDueDate.trim(),
                                        notes = cardNotes.trim(),
                                    ),
                                )
                            }
                            ItemType.LOGIN -> {
                                if (loginSite.isBlank() && loginUrl.isBlank() && loginUsername.isBlank()) {
                                    errorMsg = "Enter a site, URL, or username."; return@Button
                                }
                                if (loginTotp.isNotBlank() && TotpGenerator.parse(loginTotp) == null) {
                                    errorMsg = "Invalid TOTP secret or otpauth:// URI."; return@Button
                                }
                                onSave(VaultItem(id, ItemType.LOGIN, createdAt, now, isFavorite, colorKey, site = loginSite.trim(), url = loginUrl.trim(), username = loginUsername.trim(), password = loginPassword, totpSecret = loginTotp.trim(), notes = loginNotes.trim()))
                            }
                            ItemType.PIN -> {
                                val pinDigits = if (hasSavedStandalonePin && !standalonePinEdited && (standalonePinLocked || pinValue.isBlank())) {
                                    existingItem!!.pin
                                } else {
                                    CardHelpers.digitsOnly(pinValue).take(12)
                                }
                                if (pinLabel.isBlank() && pinApp.isBlank()) {
                                    errorMsg = "Enter a label or bank/app name."; return@Button
                                }
                                if (pinDigits.length !in 4..12) {
                                    errorMsg = "Enter a 4 to 12 digit PIN."; return@Button
                                }
                                onSave(VaultItem(id, ItemType.PIN, createdAt, now, isFavorite, colorKey, label = pinLabel.trim(), pinApp = pinApp.trim(), pin = pinDigits, bankKey = pinBankKey, notes = pinNotes.trim()))
                            }
                            ItemType.KEY -> {
                                if (keyLabel.isBlank() && keyValue.isBlank()) {
                                    errorMsg = "Enter a label or key value."; return@Button
                                }
                                onSave(VaultItem(id, ItemType.KEY, createdAt, now, isFavorite, colorKey, label = keyLabel.trim(), value = keyValue, notes = keyNotes.trim()))
                            }
                            ItemType.NOTE -> {
                                if (noteText.isBlank()) {
                                    errorMsg = "Enter some text for the note."; return@Button
                                }
                                onSave(VaultItem(id, ItemType.NOTE, createdAt, now, isFavorite, colorKey, text = noteText))
                            }
                        }
                    },
                ) { Text("Save", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp)) }
            }
        }
    }
}
