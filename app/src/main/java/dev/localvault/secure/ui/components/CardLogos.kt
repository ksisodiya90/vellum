package dev.localvault.secure.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.localvault.secure.model.CardBranding
import dev.localvault.secure.model.CardHelpers
import dev.localvault.secure.model.CardTier
import dev.localvault.secure.ui.theme.LocalVaultShapes

/**
 * Trademark-free frosted monogram badge for any user-typed issuer/bank name.
 * Falls back to a clean generic bank icon when no issuer name is set.
 */
@Composable
fun IssuerMonogramBadge(
    issuer: String,
    size: Dp = 38.dp,
    corner: Dp = 11.dp,
    modifier: Modifier = Modifier,
) {
    val shapes = LocalVaultShapes.current
    val badgeShape = if (shapes.isCircular) RoundedCornerShape(corner) else shapes.tileSmall
    val label = CardBranding.displayIssuerName(issuer)
    val mono = CardBranding.monogramFor(label)
    Box(
        modifier = modifier
            .size(size)
            .clip(badgeShape)
            .background(Color.White.copy(alpha = 0.24f))
            .border(1.dp, Color.White.copy(alpha = 0.30f), badgeShape),
        contentAlignment = Alignment.Center,
    ) {
        if (mono.isNotEmpty()) {
            Text(
                text = mono,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.34f).sp,
                letterSpacing = 0.4.sp,
                maxLines = 1,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.AccountBalance,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.52f),
            )
        }
    }
}

/**
 * Neutral, trademark-free pill showing generic card type (`CREDIT`, `DEBIT`, `PREPAID`, etc.)
 * or neutral digit-count format (`16-DIG`, `15-DIG`, `CARD`). No network logos or brand colors.
 */
@Composable
fun CardTypeBadge(
    cardType: String,
    digits: String = "",
    compact: Boolean = true,
    onLight: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shapes = LocalVaultShapes.current
    val badgeShape = if (shapes.isCircular) RoundedCornerShape(if (compact) 7.dp else 9.dp) else shapes.badge
    val text = CardHelpers.cardBadgeLabel(cardType, digits)
    val bg = if (onLight) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White.copy(alpha = 0.22f)
    val border = if (onLight) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.28f)
    val fg = if (onLight) MaterialTheme.colorScheme.onSurface else Color.White

    Box(
        modifier = modifier
            .clip(badgeShape)
            .background(bg)
            .border(0.8.dp, border, badgeShape)
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 3.dp else 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = if (compact) 10.5.sp else 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}

/** Generic metallic badge for non-proprietary card styles (`Standard`, `Gold`, `Platinum`, `Metal`, etc.). */
@Composable
fun CardTierPill(
    tierKey: String,
    modifier: Modifier = Modifier,
) {
    val tier = CardTier.fromKey(tierKey) ?: return
    val shapes = LocalVaultShapes.current
    val pillShape = shapes.badge
    val (bgBrush, fg) = when (tier) {
        CardTier.GOLD -> Brush.linearGradient(listOf(Color(0xFFF6D365), Color(0xFFDDA137))) to Color(0xFF3E2600)
        CardTier.PLATINUM -> Brush.linearGradient(listOf(Color(0xFFCBD5E1), Color(0xFF94A3B8))) to Color(0xFF0F172A)
        CardTier.METAL -> Brush.linearGradient(listOf(Color(0xFF475569), Color(0xFF1E293B))) to Color(0xFFF1F5F9)
        CardTier.CORPORATE, CardTier.BUSINESS -> Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A))) to Color(0xFFE2E8F0)
        else -> Brush.linearGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.16f))) to Color.White
    }
    Box(
        modifier = modifier
            .clip(pillShape)
            .background(bgBrush)
            .border(0.6.dp, Color.White.copy(alpha = 0.28f), pillShape)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = tier.shortBadge,
            color = fg,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.7.sp,
            maxLines = 1,
        )
    }
}

/** Free-text issuer/bank input with generic category chips (zero third-party bank trademarks). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IssuerInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String = "Issuer / Bank (optional)",
    placeholder: String = "e.g. Primary Bank, Credit Union",
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val shapes = LocalVaultShapes.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = { onValueChange(it.take(60)) },
            label = { Text(label) },
            placeholder = { Text(placeholder) },
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(30.dp)
                        .clip(shapes.tileSmall)
                        .background(cs.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    val mono = CardBranding.monogramFor(value)
                    if (mono.isNotEmpty()) {
                        Text(mono, color = cs.onPrimaryContainer, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    } else {
                        Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(16.dp))
                    }
                }
            },
            shape = shapes.input,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CardBranding.GENERIC_CATEGORIES.forEach { cat ->
                val selected = value.equals(cat, ignoreCase = true)
                Surface(
                    shape = shapes.chip,
                    color = if (selected) cs.primaryContainer else cs.surfaceContainerHigh,
                    modifier = Modifier.clickable { onValueChange(if (selected) "" else cat) },
                ) {
                    Text(
                        text = cat,
                        color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}
