package dev.localvault.secure.ui.screens

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.localvault.secure.model.CardBranding
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.ItemGradient
import dev.localvault.secure.model.ItemType
import dev.localvault.secure.model.VaultItem
import dev.localvault.secure.model.VaultSection
import dev.localvault.secure.ui.components.CardTypeBadge
import dev.localvault.secure.ui.components.IssuerMonogramBadge
import dev.localvault.secure.ui.components.MorphCopyIconButton
import dev.localvault.secure.ui.components.expressiveEntrance
import dev.localvault.secure.ui.components.heroGlassShimmer
import dev.localvault.secure.ui.components.itemTypeIcon
import dev.localvault.secure.ui.theme.ExpressiveMotion
import dev.localvault.secure.ui.theme.LocalVaultExtraColors
import dev.localvault.secure.ui.theme.specularBorder
import dev.localvault.secure.ui.theme.swatch
import dev.localvault.secure.ui.theme.tintedElevation
import kotlinx.coroutines.delay

@Composable
internal fun sectionGradient(section: VaultSection): Pair<Color, Color> {
    val extras = LocalVaultExtraColors.current
    return when (section) {
        VaultSection.CARDS -> extras.brandStart to extras.brandEnd
        VaultSection.PINS -> extras.brandToneStart to extras.brandToneEnd
        VaultSection.LOGINS -> extras.brandStart to extras.brandToneEnd
        VaultSection.KEYS -> extras.accentStart to extras.accentEnd
        VaultSection.NOTES -> extras.brandToneStart to extras.brandEnd
        VaultSection.PINNED -> extras.accentStart to extras.brandEnd
    }
}

internal fun sectionIcon(section: VaultSection): ImageVector = when (section) {
    VaultSection.CARDS -> Icons.Rounded.CreditCard
    VaultSection.PINS -> Icons.Rounded.Pin
    VaultSection.LOGINS -> Icons.Rounded.Person
    VaultSection.KEYS -> Icons.Rounded.Key
    VaultSection.NOTES -> Icons.Rounded.Description
    VaultSection.PINNED -> Icons.Rounded.Star
}

internal fun sectionToItemType(section: VaultSection): ItemType? = when (section) {
    VaultSection.CARDS -> ItemType.CARD
    VaultSection.PINS -> ItemType.PIN
    VaultSection.LOGINS -> ItemType.LOGIN
    VaultSection.KEYS -> ItemType.KEY
    VaultSection.NOTES -> ItemType.NOTE
    VaultSection.PINNED -> null
}

internal fun itemTypeToSection(type: ItemType): VaultSection = when (type) {
    ItemType.CARD -> VaultSection.CARDS
    ItemType.PIN -> VaultSection.PINS
    ItemType.LOGIN -> VaultSection.LOGINS
    ItemType.KEY -> VaultSection.KEYS
    ItemType.NOTE -> VaultSection.NOTES
}

internal data class SectionMeta(
    val section: VaultSection,
    val count: Int,
    val subtitle: String,
)

/** Colorful 2-column Bento Hub giving 1-tap access to dedicated Cards, PINs, Logins, Keys, Notes & Pinned screens. */
@Composable
internal fun SectionBentoGrid(
    metas: List<SectionMeta>,
    onSelectSection: (VaultSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        metas.chunked(2).forEachIndexed { rowIdx, pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                pair.forEachIndexed { colIdx, meta ->
                    SectionBentoTile(
                        meta = meta,
                        onClick = { onSelectSection(meta.section) },
                        modifier = Modifier
                            .weight(1f)
                            .expressiveEntrance(index = rowIdx * 2 + colIdx),
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SectionBentoTile(
    meta: SectionMeta,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (start, end) = sectionGradient(meta.section)
    val extras = LocalVaultExtraColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, ExpressiveMotion.fastSpatial(), label = "bentoS_${meta.section.key}")
    val tileShape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .height(112.dp)
            .scale(scale)
            .tintedElevation(if (extras.isDark) 4.dp else 8.dp, tileShape, start, ambientAlpha = 0.16f, spotAlpha = 0.24f)
            .clip(tileShape)
            .background(Brush.linearGradient(listOf(start, end)))
            .specularBorder(tileShape, isOnGradient = true)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = Color.White),
                onClick = onClick,
            ),
    ) {
        // Section-specific playful translucent artwork
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.11f),
                radius = size.height * 0.58f,
                center = Offset(size.width * 0.94f, size.height * 0.10f),
            )
            when (meta.section) {
                VaultSection.CARDS -> {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.14f),
                        topLeft = Offset(size.width * 0.64f, size.height * 0.60f),
                        size = Size(size.width * 0.28f, size.height * 0.28f),
                        cornerRadius = CornerRadius(10f, 10f),
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.09f),
                        topLeft = Offset(size.width * 0.57f, size.height * 0.50f),
                        size = Size(size.width * 0.28f, size.height * 0.28f),
                        cornerRadius = CornerRadius(10f, 10f),
                    )
                }
                VaultSection.PINS -> {
                    val dotR = 4.2.dp.toPx()
                    val baseX = size.width * 0.68f
                    val baseY = size.height * 0.54f
                    for (r in 0..1) {
                        for (c in 0..2) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.18f),
                                radius = dotR,
                                center = Offset(baseX + c * 14.dp.toPx(), baseY + r * 14.dp.toPx()),
                            )
                        }
                    }
                }
                VaultSection.NOTES -> {
                    for (i in 0..2) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.15f),
                            topLeft = Offset(size.width * 0.66f, size.height * (0.54f + i * 0.12f)),
                            size = Size(size.width * (0.24f - i * 0.04f), 4.dp.toPx()),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                    }
                }
                else -> {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.07f),
                        radius = size.height * 0.42f,
                        center = Offset(size.width * 0.10f, size.height * 0.96f),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = sectionIcon(meta.section),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Text(
                    text = meta.count.toString(),
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = meta.section.label,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = meta.subtitle,
                    color = Color.White.copy(alpha = 0.86f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 1-tap horizontal section switcher displayed at the top of dedicated section views. */
@Composable
internal fun SectionSwitcherRow(
    activeSection: VaultSection,
    countsBySection: Map<VaultSection, Int>,
    onSelectSection: (VaultSection?) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "sw_home") {
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(if (pressed) 0.92f else 1f, ExpressiveMotion.fastSpatial(), label = "swHomeS")
            Row(
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .scale(scale)
                    .clip(RoundedCornerShape(14.dp))
                    .background(cs.surfaceContainerLow)
                    .border(1.dp, cs.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .clickable(interactionSource = interaction, indication = ripple(), onClick = { onSelectSection(null) })
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Rounded.Home, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Text("All", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant, fontWeight = FontWeight.Bold)
            }
        }
        items(VaultSection.entries, key = { "sw_${it.key}" }) { sec ->
            val selected = sec == activeSection
            val (s, e) = sectionGradient(sec)
            val corner by animateDpAsState(if (selected) 19.dp else 12.dp, ExpressiveMotion.fastSpatial(), label = "swC_${sec.key}")
            val fg by animateColorAsState(if (selected) Color.White else cs.onSurfaceVariant, ExpressiveMotion.fastEffects(), label = "swF_${sec.key}")
            Row(
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(corner))
                    .then(
                        if (selected) Modifier.background(Brush.linearGradient(listOf(s, e)))
                        else Modifier.background(cs.surfaceContainerLow).border(1.dp, cs.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(corner)),
                    )
                    .clickable { onSelectSection(sec) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(sectionIcon(sec), contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
                Text(sec.label, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(
                    (countsBySection[sec] ?: 0).toString(),
                    color = if (selected) Color.White.copy(alpha = 0.90f) else s,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

/** Expressive gradient hero banner displayed at the top of each dedicated section view. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SectionHeroBanner(
    section: VaultSection,
    title: String,
    subtitle: String,
    count: Int,
    badges: List<String>,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val (start, end) = sectionGradient(section)
    val extras = LocalVaultExtraColors.current
    val bannerShape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .tintedElevation(if (extras.isDark) 6.dp else 12.dp, bannerShape, start, ambientAlpha = 0.20f, spotAlpha = 0.30f)
            .clip(bannerShape)
            .background(Brush.linearGradient(listOf(start, end)))
            .specularBorder(bannerShape, isOnGradient = true)
            .heroGlassShimmer(),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.10f), radius = size.height * 0.72f, center = Offset(size.width * 0.92f, size.height * 0.12f))
            drawCircle(Color.White.copy(alpha = 0.05f), radius = size.height * 0.46f, center = Offset(size.width * 0.08f, size.height * 0.96f))
        }
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.20f))
                        .specularBorder(RoundedCornerShape(14.dp), isOnGradient = true),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(sectionIcon(section), contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        count.toString(),
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            // Compact inline footer: primary CTA(s) paired with at most 2 concise stat pills to keep items above the fold.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (primaryActionLabel != null && onPrimaryAction != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = onPrimaryAction,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = start),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 40.dp),
                        ) {
                            Text(primaryActionLabel, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                        }
                        if (secondaryActionLabel != null && onSecondaryAction != null) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.18f))
                                    .specularBorder(CircleShape, isOnGradient = true)
                                    .clickable(onClick = onSecondaryAction)
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(secondaryActionLabel, color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                if (badges.isNotEmpty()) {
                    val primaryBadge = badges.first()
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            primaryBadge,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** Compact horizontal bill/due schedule strip inside the dedicated Cards section. */
@Composable
internal fun UpcomingCardDatesStrip(
    cards: List<VaultItem>,
    onEditCard: (VaultItem) -> Unit,
) {
    val withDates = remember(cards) {
        cards.filter { it.billDate.isNotBlank() || it.dueDate.isNotBlank() }
    }
    if (withDates.isEmpty()) return

    val extras = LocalVaultExtraColors.current
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = extras.brandInk, modifier = Modifier.size(16.dp))
            Text("Billing dates", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant, fontWeight = FontWeight.Bold)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(withDates, key = { "date_${it.id}" }) { card ->
                val issuer = remember(card.bankKey) { CardBranding.displayIssuerName(card.bankKey) }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = extras.cardSurface,
                    modifier = Modifier
                        .border(1.dp, cs.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .clickable { onEditCard(card) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (issuer.isNotBlank()) {
                            IssuerMonogramBadge(issuer = issuer, size = 26.dp, corner = 8.dp)
                        }
                        Column {
                            Text(
                                displayTitle(card),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val dateStr = buildList {
                                if (card.billDate.isNotBlank()) add("Bill ${card.billDate}")
                                if (card.dueDate.isNotBlank()) add("Due ${card.dueDate}")
                            }.joinToString(" · ")
                            Text(
                                dateStr,
                                style = MaterialTheme.typography.labelSmall,
                                color = extras.brandInk,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Surfaces a card's saved PIN directly inside the dedicated PINs section without duplicating data.
 * Fixed-width mask while locked prevents leaking 4 vs 6 digit PIN length.
 */
@Composable
internal fun LinkedCardPinTile(
    card: VaultItem,
    gradient: ItemGradient,
    revealedSecrets: Map<String, Long>,
    onCopy: (String, String) -> Unit,
    onRequestReveal: (String, String) -> Unit,
    onHideSecret: (String) -> Unit,
    onEditCard: () -> Unit,
) {
    val sw = gradient.swatch()
    val pinKey = "${card.id}:pin"
    val deadline = revealedSecrets[pinKey]
    var nowMs by remember(deadline) { mutableStateOf(SystemClock.elapsedRealtime()) }

    LaunchedEffect(deadline) {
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
    val title = displayTitle(card)
    val digits = CardHelpers.digitsOnly(card.number)
    val last4 = card.last4.ifBlank { digits.takeLast(4) }
    val issuer = remember(card.bankKey) { CardBranding.displayIssuerName(card.bankKey) }

    val extras = LocalVaultExtraColors.current
    val cardShape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .tintedElevation(if (extras.isDark) 6.dp else 10.dp, cardShape, sw.start, ambientAlpha = 0.18f, spotAlpha = 0.28f)
            .clip(cardShape)
            .background(Brush.linearGradient(listOf(sw.start, sw.end)))
            .specularBorder(cardShape, isOnGradient = true)
            .clickable(onClick = onEditCard),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.11f), radius = size.height * 0.78f, center = Offset(size.width * 0.94f, size.height * 0.16f))
        }
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (issuer.isNotBlank()) {
                    IssuerMonogramBadge(issuer = issuer, size = 40.dp, corner = 12.dp)
                } else {
                    Box(
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.CreditCard, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (last4.isNotBlank()) "Card PIN · •••• $last4" else "Card PIN",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.86f),
                    )
                }
                CardTypeBadge(cardType = card.network, digits = digits, compact = true)
                if (isRevealed) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f))
                            .clickable { onHideSecret(pinKey) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.VisibilityOff, contentDescription = "Hide PIN", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (isRevealed) {
                val scrambledPin = dev.localvault.secure.ui.components.rememberScrambleText(
                    target = card.pin.toCharArray().joinToString(" "),
                    revealed = true,
                    maskedText = "• • • •",
                    charset = dev.localvault.secure.ui.components.ScrambleCharset.DIGITS,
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
                            if (SystemClock.elapsedRealtime() < deadline) onCopy(card.pin, "Card PIN")
                            else onHideSecret(pinKey)
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = scrambledPin,
                            color = extras.onRevealContainer,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 19.sp,
                            letterSpacing = 1.4.sp,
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
                        .clickable { onRequestReveal(pinKey, "$title · Card PIN") }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "• • • •",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = 1.2.sp,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White.copy(alpha = 0.90f), modifier = Modifier.size(14.dp))
                        Text("Verify to reveal", color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/** 2-column balanced pastel note row used inside the dedicated Notes section. */
@Composable
internal fun NoteGridPairRow(
    pair: List<Pair<VaultItem, ItemGradient>>,
    isDark: Boolean,
    onCopy: (String, String) -> Unit,
    onEdit: (VaultItem) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        pair.forEach { (item, gradient) ->
            NoteGridTile(
                item = item,
                gradient = gradient,
                isDark = isDark,
                onCopy = onCopy,
                onEdit = { onEdit(item) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        if (pair.size == 1) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun NoteGridTile(
    item: VaultItem,
    gradient: ItemGradient,
    isDark: Boolean,
    onCopy: (String, String) -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sw = gradient.swatch()
    val bgStart = if (isDark) sw.noteDarkStart else sw.noteLightStart
    val bgEnd = if (isDark) sw.noteDarkEnd else sw.noteLightEnd
    val ink = if (isDark) Color.White else sw.noteLightInk
    val iconBg = if (isDark) Color.White.copy(alpha = 0.20f) else sw.start.copy(alpha = 0.14f)
    val iconFg = if (isDark) Color.White else sw.start
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, ExpressiveMotion.fastSpatial(), label = "ngS")
    val (title, body) = CardHelpers.noteTitleAndBody(item.text)

    Box(
        modifier = modifier
            .heightIn(min = 136.dp)
            .scale(scale)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(bgStart, bgEnd)))
            .border(1.dp, (if (isDark) Color.White else sw.start).copy(alpha = 0.16f), RoundedCornerShape(22.dp))
            .clickable(interactionSource = interaction, indication = ripple(color = iconFg), onClick = onEdit),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(iconBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(itemTypeIcon(ItemType.NOTE), contentDescription = null, tint = iconFg, modifier = Modifier.size(17.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.isFavorite) {
                        val noteExtras = LocalVaultExtraColors.current
                        Icon(
                            Icons.Rounded.Star,
                            contentDescription = "Pinned",
                            tint = if (isDark) noteExtras.starGold else noteExtras.warning,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(2.dp))
                    }
                    MorphCopyIconButton("Copy Note", onCopy = { onCopy(item.text, "Note") }, onGradient = isDark)
                }
            }
            Column(
                modifier = Modifier.padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = ink,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (body.isNotBlank()) {
                    Text(
                        body,
                        style = MaterialTheme.typography.bodySmall,
                        color = ink.copy(alpha = 0.78f),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
