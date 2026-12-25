package dev.localvault.secure.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.localvault.secure.model.BankCategory
import dev.localvault.secure.model.CardBranding
import dev.localvault.secure.model.CardTier
import dev.localvault.secure.model.IndianBank
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-quality, resolution-independent vector logos for 35 major Indian & India-active banks.
 * Rendered 100% offline using crisp Compose Canvas geometry on a clean high-contrast plate.
 */
@Composable
fun BankLogoBadge(
    bank: IndianBank,
    size: Dp = 38.dp,
    corner: Dp = 11.dp,
    modifier: Modifier = Modifier,
) {
    val plateBg = when (bank.key) {
        "onecard" -> Color(0xFF14181F)
        "amex_bank" -> Color(0xFF006FCF)
        else -> Color.White
    }
    val borderColor = when (bank.key) {
        "onecard" -> Color(0xFF64748B).copy(alpha = 0.55f)
        "amex_bank" -> Color.White.copy(alpha = 0.65f)
        else -> Color(0xFFCBD5E1).copy(alpha = 0.65f)
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(plateBg)
            .border(1.dp, borderColor, RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center,
    ) {
        when (bank.key) {
            "citi" -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Canvas(modifier = Modifier.size(width = size * 0.44f, height = size * 0.14f)) {
                        drawArc(
                            color = Color(0xFFEE1C25),
                            startAngle = 195f,
                            sweepAngle = 150f,
                            useCenter = false,
                            topLeft = Offset.Zero,
                            size = Size(this.size.width, this.size.height * 2.2f),
                            style = Stroke(width = this.size.height * 0.42f, cap = StrokeCap.Round),
                        )
                    }
                    Text(
                        text = "citi",
                        color = Color(0xFF003B70),
                        fontSize = (size.value * 0.31f).sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                        lineHeight = (size.value * 0.32f).sp,
                    )
                }
            }
            "amex_bank" -> {
                Text(
                    text = "AMEX",
                    color = Color.White,
                    fontSize = (size.value * 0.23f).sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.2.sp,
                )
            }
            else -> {
                Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.14f)) {
                    drawIndianBankMark(bank)
                }
            }
        }
    }
}

private fun DrawScope.drawIndianBankMark(bank: IndianBank) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f
    val primary = Color(bank.primaryHex)
    val secondary = Color(bank.secondaryHex)

    when (bank.key) {
        "hdfc" -> {
            // Iconic crimson outer frame, white cross channel, deep blue core square
            drawRect(color = Color(0xFFED232A), size = Size(w, h))
            val gap = w * 0.16f
            drawRect(color = Color.White, topLeft = Offset(cx - gap / 2f, 0f), size = Size(gap, h))
            drawRect(color = Color.White, topLeft = Offset(0f, cy - gap / 2f), size = Size(w, gap))
            val innerPad = w * 0.20f
            drawRect(color = Color.White, topLeft = Offset(innerPad, innerPad), size = Size(w - 2 * innerPad, h - 2 * innerPad))
            val corePad = w * 0.30f
            drawRect(color = Color(0xFF004C8F), topLeft = Offset(corePad, corePad), size = Size(w - 2 * corePad, h - 2 * corePad))
        }
        "icici" -> {
            // Saffron-to-maroon gradient orb with white stylized 'i' flame
            drawCircle(
                brush = Brush.linearGradient(listOf(Color(0xFFF37E20), Color(0xFFB02A30))),
                radius = w * 0.50f,
                center = Offset(cx, cy),
            )
            drawCircle(color = Color.White, radius = w * 0.11f, center = Offset(cx + w * 0.04f, h * 0.26f))
            val stem = Path().apply {
                moveTo(cx - w * 0.08f, h * 0.43f)
                quadraticTo(cx + w * 0.14f, h * 0.40f, cx + w * 0.08f, h * 0.62f)
                quadraticTo(cx + w * 0.04f, h * 0.78f, cx - w * 0.14f, h * 0.80f)
                quadraticTo(cx - w * 0.05f, h * 0.66f, cx - w * 0.08f, h * 0.43f)
                close()
            }
            drawPath(stem, color = Color.White)
        }
        "axis" -> {
            // Unmistakable burgundy stylized 'A' chevron mark
            val leftLeg = Path().apply {
                moveTo(w * 0.50f, h * 0.08f)
                lineTo(w * 0.08f, h * 0.90f)
                lineTo(w * 0.34f, h * 0.90f)
                lineTo(w * 0.50f, h * 0.54f)
                close()
            }
            val rightLeg = Path().apply {
                moveTo(w * 0.50f, h * 0.08f)
                lineTo(w * 0.92f, h * 0.90f)
                lineTo(w * 0.66f, h * 0.90f)
                lineTo(w * 0.50f, h * 0.54f)
                close()
            }
            val crossCut = Path().apply {
                moveTo(w * 0.33f, h * 0.63f)
                lineTo(w * 0.67f, h * 0.63f)
                lineTo(w * 0.74f, h * 0.76f)
                lineTo(w * 0.26f, h * 0.76f)
                close()
            }
            drawPath(leftLeg, color = Color(0xFF97144D))
            drawPath(rightLeg, color = Color(0xFF7B103E))
            drawPath(crossCut, color = Color(0xFF97144D))
        }
        "sbi" -> {
            // Iconic royal blue keyhole circle
            drawCircle(
                brush = Brush.verticalGradient(listOf(Color(0xFF00AEEF), Color(0xFF0077B6))),
                radius = w * 0.49f,
                center = Offset(cx, cy),
            )
            drawCircle(color = Color.White, radius = w * 0.145f, center = Offset(cx, cy))
            drawRect(color = Color.White, topLeft = Offset(cx - w * 0.068f, cy + w * 0.06f), size = Size(w * 0.136f, h * 0.44f))
        }
        "kotak" -> {
            // Bold red badge with crisp white infinity loop + blue inner accents
            drawRoundRect(color = Color(0xFFED1C24), size = Size(w, h), cornerRadius = CornerRadius(w * 0.22f))
            val stroke = Stroke(width = w * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawCircle(color = Color.White, radius = w * 0.18f, center = Offset(w * 0.31f, cy), style = stroke)
            drawCircle(color = Color.White, radius = w * 0.18f, center = Offset(w * 0.69f, cy), style = stroke)
            drawCircle(color = Color(0xFF003874), radius = w * 0.075f, center = Offset(w * 0.31f, cy))
            drawCircle(color = Color(0xFF003874), radius = w * 0.075f, center = Offset(w * 0.69f, cy))
        }
        "bob" -> {
            // Vermilion-orange sunburst circle with white twin 'B' curves
            drawCircle(color = Color(0xFFF26522), radius = w * 0.49f, center = Offset(cx, cy))
            val s = Stroke(width = w * 0.105f, cap = StrokeCap.Round)
            drawArc(Color.White, 210f, 240f, false, Offset(w * 0.14f, h * 0.18f), Size(w * 0.46f, h * 0.64f), style = s)
            drawArc(Color.White, -30f, 240f, false, Offset(w * 0.40f, h * 0.18f), Size(w * 0.46f, h * 0.64f), style = s)
            drawCircle(Color.White, radius = w * 0.06f, center = Offset(cx, h * 0.26f))
        }
        "pnb" -> {
            // Maroon heritage square with golden curved P emblem
            drawRoundRect(color = Color(0xFFA20A3A), size = Size(w, h), cornerRadius = CornerRadius(w * 0.18f))
            drawRect(color = Color(0xFFFDB913), topLeft = Offset(w * 0.20f, h * 0.16f), size = Size(w * 0.16f, h * 0.68f))
            drawArc(Color(0xFFFDB913), -90f, 180f, true, Offset(w * 0.28f, h * 0.16f), Size(w * 0.48f, h * 0.40f))
            drawArc(Color(0xFFA20A3A), -90f, 180f, true, Offset(w * 0.34f, h * 0.26f), Size(w * 0.28f, h * 0.20f))
        }
        "canara" -> {
            // Iconic overlapping sky-blue and golden triangles
            val leftTri = Path().apply {
                moveTo(w * 0.06f, h * 0.86f)
                lineTo(w * 0.48f, h * 0.12f)
                lineTo(w * 0.72f, h * 0.86f)
                close()
            }
            val rightTri = Path().apply {
                moveTo(w * 0.30f, h * 0.86f)
                lineTo(w * 0.62f, h * 0.22f)
                lineTo(w * 0.94f, h * 0.86f)
                close()
            }
            drawPath(leftTri, color = Color(0xFF009FE3))
            drawPath(rightTri, color = Color(0xFFFFD100))
            val innerCut = Path().apply {
                moveTo(w * 0.36f, h * 0.86f)
                lineTo(w * 0.56f, h * 0.46f)
                lineTo(w * 0.69f, h * 0.86f)
                close()
            }
            drawPath(innerCut, color = Color(0xFF0077B6))
        }
        "indusind" -> {
            // Maroon diamond badge with gold twin-arch emblem
            drawRoundRect(color = Color(0xFF98272A), size = Size(w, h), cornerRadius = CornerRadius(w * 0.20f))
            val arch = Stroke(width = w * 0.10f, cap = StrokeCap.Round)
            drawArc(Color(0xFFF3C653), 180f, 180f, false, Offset(w * 0.18f, h * 0.28f), Size(w * 0.64f, h * 0.56f), style = arch)
            drawArc(Color(0xFFF3C653), 180f, 180f, false, Offset(w * 0.30f, h * 0.46f), Size(w * 0.40f, h * 0.40f), style = arch)
            drawCircle(Color.White, radius = w * 0.08f, center = Offset(cx, h * 0.26f))
        }
        "idfc" -> {
            // Rich burgundy square with crisp double diagonal white bands
            drawRoundRect(color = Color(0xFF9C1D26), size = Size(w, h), cornerRadius = CornerRadius(w * 0.18f))
            val bar1 = Path().apply {
                moveTo(w * 0.18f, h * 0.22f); lineTo(w * 0.56f, h * 0.22f)
                lineTo(w * 0.46f, h * 0.42f); lineTo(w * 0.18f, h * 0.42f); close()
            }
            val bar2 = Path().apply {
                moveTo(w * 0.18f, h * 0.54f); lineTo(w * 0.82f, h * 0.54f)
                lineTo(w * 0.70f, h * 0.76f); lineTo(w * 0.18f, h * 0.76f); close()
            }
            drawPath(bar1, Color.White)
            drawPath(bar2, Color.White)
        }
        "yes" -> {
            // Royal blue rounded emblem with dynamic crimson check-tick
            drawCircle(color = Color(0xFF0060AA), radius = w * 0.48f, center = Offset(cx, cy))
            val check = Path().apply {
                moveTo(w * 0.22f, h * 0.52f)
                lineTo(w * 0.43f, h * 0.74f)
                lineTo(w * 0.82f, h * 0.28f)
            }
            drawPath(check, color = Color.White, style = Stroke(width = w * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            val accent = Path().apply {
                moveTo(w * 0.43f, h * 0.74f)
                lineTo(w * 0.84f, h * 0.26f)
            }
            drawPath(accent, color = Color(0xFFED1C24), style = Stroke(width = w * 0.06f, cap = StrokeCap.Round))
        }
        "rbl" -> {
            // Navy & crimson vertical interlocking pillars
            drawRoundRect(color = Color(0xFF1A3A7E), topLeft = Offset(w * 0.12f, h * 0.10f), size = Size(w * 0.34f, h * 0.80f), cornerRadius = CornerRadius(w * 0.08f))
            drawRoundRect(color = Color(0xFFE31E24), topLeft = Offset(w * 0.54f, h * 0.10f), size = Size(w * 0.34f, h * 0.80f), cornerRadius = CornerRadius(w * 0.08f))
            drawRect(color = Color.White, topLeft = Offset(w * 0.26f, h * 0.44f), size = Size(w * 0.48f, h * 0.13f))
        }
        "federal" -> {
            // Navy square with bold golden diagonal ribbon
            drawRoundRect(color = Color(0xFF00488E), size = Size(w, h), cornerRadius = CornerRadius(w * 0.16f))
            val ribbon = Path().apply {
                moveTo(w * 0.08f, h * 0.72f); lineTo(w * 0.68f, h * 0.10f)
                lineTo(w * 0.94f, h * 0.10f); lineTo(w * 0.30f, h * 0.90f); close()
            }
            drawPath(ribbon, color = Color(0xFFF7941D))
            drawCircle(color = Color.White, radius = w * 0.10f, center = Offset(w * 0.32f, h * 0.30f))
        }
        "au" -> {
            // Purple orb with saffron twin-petal arch
            drawCircle(color = Color(0xFF6A2B85), radius = w * 0.48f, center = Offset(cx, cy))
            val petal = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
            drawArc(Color(0xFFF58220), 200f, 140f, false, Offset(w * 0.16f, h * 0.20f), Size(w * 0.68f, h * 0.60f), style = petal)
            drawArc(Color.White, 20f, 140f, false, Offset(w * 0.20f, h * 0.22f), Size(w * 0.60f, h * 0.54f), style = petal)
        }
        "idbi" -> {
            // Emerald green leaf/cube split with orange diagonal wedge
            drawRoundRect(color = Color(0xFF006B47), size = Size(w, h), cornerRadius = CornerRadius(w * 0.22f))
            val wedge = Path().apply {
                moveTo(w * 0.22f, h * 0.78f); lineTo(w * 0.78f, h * 0.20f)
                lineTo(w * 0.84f, h * 0.58f); lineTo(w * 0.54f, h * 0.84f); close()
            }
            drawPath(wedge, color = Color(0xFFF37021))
            drawCircle(color = Color.White, radius = w * 0.11f, center = Offset(w * 0.32f, h * 0.32f))
        }
        "bandhan" -> {
            // Blue & crimson interlocking rings
            val st = Stroke(width = w * 0.13f)
            drawCircle(Color(0xFF004A8F), radius = w * 0.27f, center = Offset(w * 0.38f, cy), style = st)
            drawCircle(Color(0xFFD62828), radius = w * 0.27f, center = Offset(w * 0.62f, cy), style = st)
        }
        "union" -> {
            // Royal blue & crimson twin U-ribbons
            val st = Stroke(width = w * 0.13f, cap = StrokeCap.Round)
            drawArc(Color(0xFF004F9F), 0f, 180f, false, Offset(w * 0.12f, h * 0.18f), Size(w * 0.52f, h * 0.64f), style = st)
            drawArc(Color(0xFFE31837), 0f, 180f, false, Offset(w * 0.36f, h * 0.18f), Size(w * 0.52f, h * 0.64f), style = st)
            drawLine(Color(0xFF004F9F), Offset(w * 0.12f, h * 0.18f), Offset(w * 0.12f, h * 0.50f), strokeWidth = w * 0.13f, cap = StrokeCap.Round)
            drawLine(Color(0xFFE31837), Offset(w * 0.88f, h * 0.18f), Offset(w * 0.88f, h * 0.50f), strokeWidth = w * 0.13f, cap = StrokeCap.Round)
        }
        "boi" -> {
            // Royal blue circle with saffron-gold 5-point star
            drawCircle(color = Color(0xFF0054A6), radius = w * 0.48f, center = Offset(cx, cy))
            drawStar(center = Offset(cx, cy), outerR = w * 0.30f, innerR = w * 0.13f, color = Color(0xFFF7941D))
            drawCircle(color = Color.White, radius = w * 0.06f, center = Offset(cx, cy))
        }
        "hsbc" -> {
            // Iconic red-and-white double-triangle hexagon bowtie
            val leftTri = Path().apply {
                moveTo(0f, cy); lineTo(w * 0.25f, h * 0.16f); lineTo(w * 0.25f, h * 0.84f); close()
            }
            val rightTri = Path().apply {
                moveTo(w, cy); lineTo(w * 0.75f, h * 0.16f); lineTo(w * 0.75f, h * 0.84f); close()
            }
            val topTri = Path().apply {
                moveTo(w * 0.25f, h * 0.16f); lineTo(w * 0.75f, h * 0.16f); lineTo(cx, cy); close()
            }
            val botTri = Path().apply {
                moveTo(w * 0.25f, h * 0.84f); lineTo(w * 0.75f, h * 0.84f); lineTo(cx, cy); close()
            }
            drawPath(leftTri, Color(0xFFDB0011))
            drawPath(rightTri, Color(0xFFDB0011))
            drawPath(topTri, Color(0xFFDB0011))
            drawPath(botTri, Color(0xFFDB0011))
        }
        "sc" -> {
            // Iconic blue & green intertwined S-helix ribbon
            val st = Stroke(width = w * 0.16f, cap = StrokeCap.Round)
            drawArc(Color(0xFF0473EA), 130f, 220f, false, Offset(w * 0.22f, h * 0.08f), Size(w * 0.56f, h * 0.50f), style = st)
            drawArc(Color(0xFF38D200), -50f, 220f, false, Offset(w * 0.22f, h * 0.42f), Size(w * 0.56f, h * 0.50f), style = st)
        }
        "dbs" -> {
            // Bold crimson 4-point starburst spark
            drawStar(center = Offset(cx, cy), outerR = w * 0.48f, innerR = w * 0.16f, points = 4, color = Color(0xFFE31E24))
            drawCircle(color = Color.White, radius = w * 0.08f, center = Offset(cx, cy))
        }
        "onecard" -> {
            // Sleek metallic silver ring on dark obsidian plate
            drawCircle(
                brush = Brush.linearGradient(listOf(Color(0xFFF8FAFC), Color(0xFF94A3B8))),
                radius = w * 0.36f,
                center = Offset(cx, cy),
                style = Stroke(width = w * 0.13f),
            )
            drawCircle(color = Color(0xFFF59E0B), radius = w * 0.07f, center = Offset(w * 0.72f, h * 0.28f))
        }
        "indianbank" -> {
            // Navy circle with gold 4-petal lotus
            drawCircle(color = primary, radius = w * 0.48f, center = Offset(cx, cy))
            drawStar(center = Offset(cx, cy), outerR = w * 0.34f, innerR = w * 0.14f, points = 6, color = secondary)
            drawCircle(color = primary, radius = w * 0.10f, center = Offset(cx, cy))
        }
        "cbi" -> {
            // Intersecting royal blue and crimson ovals
            val st = Stroke(width = w * 0.11f)
            drawOval(primary, topLeft = Offset(w * 0.10f, h * 0.24f), size = Size(w * 0.56f, h * 0.52f), style = st)
            drawOval(secondary, topLeft = Offset(w * 0.34f, h * 0.24f), size = Size(w * 0.56f, h * 0.52f), style = st)
        }
        "iob" -> {
            // Blue concentric wave arcs
            val st = Stroke(width = w * 0.10f, cap = StrokeCap.Round)
            drawArc(primary, 190f, 160f, false, Offset(w * 0.08f, h * 0.20f), Size(w * 0.84f, h * 0.84f), style = st)
            drawArc(secondary, 190f, 160f, false, Offset(w * 0.22f, h * 0.36f), Size(w * 0.56f, h * 0.56f), style = st)
            drawCircle(primary, radius = w * 0.09f, center = Offset(cx, h * 0.22f))
        }
        "uco" -> {
            // Navy octagonal shield with golden inner diamond
            drawRoundRect(color = primary, size = Size(w, h), cornerRadius = CornerRadius(w * 0.28f))
            val d = Path().apply {
                moveTo(cx, h * 0.18f); lineTo(w * 0.82f, cy); lineTo(cx, h * 0.82f); lineTo(w * 0.18f, cy); close()
            }
            drawPath(d, color = secondary, style = Stroke(width = w * 0.11f, join = StrokeJoin.Round))
            drawCircle(color = Color.White, radius = w * 0.08f, center = Offset(cx, cy))
        }
        "bom", "sib", "ktk", "kvb", "dcb", "equitas", "psb" -> {
            // Distinct crisp dual-color geometric crests for regional & SFB banks
            drawRoundRect(color = primary, size = Size(w, h), cornerRadius = CornerRadius(w * 0.24f))
            val p = when (bank.key) {
                "bom" -> Path().apply {
                    moveTo(w * 0.22f, h * 0.78f); lineTo(w * 0.22f, h * 0.34f); lineTo(cx, h * 0.18f)
                    lineTo(w * 0.78f, h * 0.34f); lineTo(w * 0.78f, h * 0.78f); close()
                }
                "sib" -> Path().apply {
                    moveTo(cx, h * 0.16f); lineTo(w * 0.82f, cy); lineTo(cx, h * 0.84f); lineTo(w * 0.18f, cy); close()
                }
                "ktk" -> Path().apply {
                    moveTo(w * 0.20f, h * 0.80f); lineTo(cx, h * 0.18f); lineTo(w * 0.80f, h * 0.80f); close()
                }
                "kvb" -> Path().apply {
                    moveTo(w * 0.18f, h * 0.22f); lineTo(w * 0.82f, h * 0.22f); lineTo(w * 0.82f, h * 0.56f)
                    lineTo(cx, h * 0.84f); lineTo(w * 0.18f, h * 0.56f); close()
                }
                "psb" -> Path().apply {
                    moveTo(cx, h * 0.16f); lineTo(w * 0.76f, h * 0.48f); lineTo(cx, h * 0.84f); lineTo(w * 0.24f, h * 0.48f); close()
                }
                else -> Path().apply {
                    moveTo(w * 0.16f, h * 0.66f); lineTo(w * 0.84f, h * 0.26f); lineTo(w * 0.84f, h * 0.48f); lineTo(w * 0.16f, h * 0.84f); close()
                }
            }
            drawPath(p, color = if (bank.key == "sib") Color.White else secondary)
            drawCircle(color = Color.White, radius = w * 0.10f, center = Offset(cx, cy))
        }
        else -> {
            drawCircle(color = primary, radius = w * 0.48f, center = Offset(cx, cy))
            drawCircle(color = secondary, radius = w * 0.22f, center = Offset(cx, cy))
        }
    }
}

private fun DrawScope.drawStar(
    center: Offset,
    outerR: Float,
    innerR: Float,
    points: Int = 5,
    color: Color,
) {
    val path = Path()
    val step = PI / points
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) outerR else innerR
        val angle = i * step - PI / 2.0
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = color)
}

/**
 * High-quality distinctive card network logo pill (Visa, Mastercard, RuPay, Amex, Diners Club,
 * Discover, JCB, UnionPay, Maestro) with optional metallic foil tier badge underneath.
 */
@Composable
fun CardNetworkLogoBadge(
    network: String,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val norm = network.trim()
    val isAmex = norm.equals("Amex", ignoreCase = true)
    val plateColor = if (isAmex) Color(0xFF006FCF) else Color.White
    val h = if (compact) 26.dp else 30.dp
    val padH = if (compact) 8.dp else 10.dp

    Box(
        modifier = modifier
            .height(h)
            .clip(RoundedCornerShape(8.dp))
            .background(plateColor)
            .border(
                width = 1.dp,
                color = if (isAmex) Color.White.copy(alpha = 0.65f) else Color(0xFFCBD5E1).copy(alpha = 0.55f),
                shape = RoundedCornerShape(8.dp),
            )
            .padding(horizontal = padH),
        contentAlignment = Alignment.Center,
    ) {
        when (norm) {
            "Visa" -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(modifier = Modifier.size(width = 7.dp, height = 14.dp)) {
                        val tip = Path().apply {
                            moveTo(0f, size.height * 0.12f)
                            lineTo(size.width * 0.78f, size.height * 0.12f)
                            lineTo(size.width, size.height * 0.42f)
                            lineTo(size.width * 0.42f, size.height * 0.42f)
                            close()
                        }
                        drawPath(tip, color = Color(0xFFF7B600))
                    }
                    Text(
                        text = "VISA",
                        color = Color(0xFF1434CB),
                        fontSize = if (compact) 12.sp else 13.5.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 0.4.sp,
                    )
                }
            }
            "Mastercard" -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Canvas(modifier = Modifier.size(width = if (compact) 28.dp else 32.dp, height = if (compact) 17.dp else 19.dp)) {
                        val r = size.height * 0.48f
                        val cy = size.height / 2f
                        val lx = size.width * 0.35f
                        val rx = size.width * 0.65f
                        val leftPath = Path().apply {
                            addOval(androidx.compose.ui.geometry.Rect(Offset(lx - r, cy - r), Size(r * 2f, r * 2f)))
                        }
                        drawCircle(Color(0xFFEB001B), radius = r, center = Offset(lx, cy))
                        drawCircle(Color(0xFFF79E1B), radius = r, center = Offset(rx, cy))
                        clipPath(leftPath) {
                            drawCircle(Color(0xFFFF5F00), radius = r, center = Offset(rx, cy))
                        }
                    }
                    if (!compact) {
                        Text(
                            text = "MC",
                            color = Color(0xFF1F2937),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
            "RuPay" -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "RuPay",
                        color = Color(0xFF1B3668),
                        fontSize = if (compact) 11.sp else 12.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = (-0.2).sp,
                    )
                    Canvas(modifier = Modifier.size(width = 10.dp, height = 12.dp)) {
                        val orange = Path().apply {
                            moveTo(size.width * 0.05f, size.height * 0.12f)
                            lineTo(size.width * 0.60f, size.height * 0.50f)
                            lineTo(size.width * 0.05f, size.height * 0.88f)
                            lineTo(size.width * 0.28f, size.height * 0.50f)
                            close()
                        }
                        val green = Path().apply {
                            moveTo(size.width * 0.42f, size.height * 0.12f)
                            lineTo(size.width * 0.98f, size.height * 0.50f)
                            lineTo(size.width * 0.42f, size.height * 0.88f)
                            lineTo(size.width * 0.65f, size.height * 0.50f)
                            close()
                        }
                        drawPath(orange, color = Color(0xFFF26522))
                        drawPath(green, color = Color(0xFF00A651))
                    }
                }
            }
            "Amex" -> {
                Text(
                    text = "AMEX",
                    color = Color.White,
                    fontSize = if (compact) 10.5.sp else 11.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp,
                )
            }
            "Diners Club" -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Canvas(modifier = Modifier.size(16.dp)) {
                        val r = size.minDimension / 2f
                        val c = Offset(size.width / 2f, size.height / 2f)
                        drawCircle(color = Color(0xFF0062A3), radius = r, center = c)
                        drawArc(Color.White, 105f, 150f, false, Offset(c.x - r * 0.62f, c.y - r * 0.62f), Size(r * 1.24f, r * 1.24f), style = Stroke(width = r * 0.28f))
                        drawArc(Color.White, -75f, 150f, false, Offset(c.x - r * 0.62f, c.y - r * 0.62f), Size(r * 1.24f, r * 1.24f), style = Stroke(width = r * 0.28f))
                        drawRect(Color.White, topLeft = Offset(c.x - r * 0.14f, c.y - r * 0.65f), size = Size(r * 0.28f, r * 1.30f))
                    }
                    Text(
                        text = if (compact) "DINERS" else "Diners Club",
                        color = Color(0xFF004B87),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            "Discover" -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("DISC", color = Color(0xFF1F2937), fontSize = 10.sp, fontWeight = FontWeight.Black)
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFFF6000)))
                    Text("VER", color = Color(0xFF1F2937), fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
            }
            "JCB" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(1.5.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(Color(0xFF0E4C96) to "J", Color(0xFFE60027) to "C", Color(0xFF007B40) to "B").forEach { (col, ch) ->
                        Box(
                            modifier = Modifier.size(width = 11.dp, height = 16.dp).clip(RoundedCornerShape(3.dp)).background(col),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(ch, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
            "UnionPay" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(1.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(Color(0xFFE21836), Color(0xFF00447C), Color(0xFF007B84)).forEachIndexed { idx, col ->
                        Box(
                            modifier = Modifier.size(width = 10.dp, height = 16.dp).clip(RoundedCornerShape(2.dp)).background(col),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (idx == 1) Text("UP", color = Color.White, fontSize = 6.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
            "Maestro" -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Canvas(modifier = Modifier.size(width = 26.dp, height = 16.dp)) {
                        val r = size.height * 0.48f
                        val cy = size.height / 2f
                        val lx = size.width * 0.35f
                        val rx = size.width * 0.65f
                        val leftPath = Path().apply {
                            addOval(androidx.compose.ui.geometry.Rect(Offset(lx - r, cy - r), Size(r * 2f, r * 2f)))
                        }
                        drawCircle(Color(0xFFEB001B), radius = r, center = Offset(lx, cy))
                        drawCircle(Color(0xFF0099DF), radius = r, center = Offset(rx, cy))
                        clipPath(leftPath) {
                            drawCircle(Color(0xFF7B2CBF), radius = r, center = Offset(rx, cy))
                        }
                    }
                    if (!compact) Text("Maestro", color = Color(0xFF1F2937), fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            else -> {
                Text(
                    text = if (norm.isBlank()) "CARD" else norm.take(6).uppercase(),
                    color = Color(0xFF1E293B),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp,
                )
            }
        }
    }
}

/** Metallic foil pill distinguishing Visa Infinite/Signature, Mastercard World Elite/World, RuPay Select, etc. */
@Composable
fun CardTierPill(tierKey: String, modifier: Modifier = Modifier) {
    val tier = CardTier.fromKey(tierKey) ?: return
    val (bgBrush, textColor, borderColor) = when (tier) {
        CardTier.INFINITE, CardTier.BLACK, CardTier.WORLD_ELITE -> Triple(
            Brush.linearGradient(listOf(Color(0xFF18181B), Color(0xFF3F3F46))),
            Color(0xFFFDE68A),
            Color(0xFFF59E0B).copy(alpha = 0.65f),
        )
        CardTier.SIGNATURE, CardTier.WORLD, CardTier.SELECT, CardTier.PRIVILEGE, CardTier.RESERVE -> Triple(
            Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF334155))),
            Color(0xFFF1F5F9),
            Color.White.copy(alpha = 0.45f),
        )
        CardTier.PLATINUM, CardTier.METAL -> Triple(
            Brush.linearGradient(listOf(Color(0xFFF8FAFC), Color(0xFFCBD5E1))),
            Color(0xFF0F172A),
            Color.White.copy(alpha = 0.85f),
        )
        CardTier.GOLD -> Triple(
            Brush.linearGradient(listOf(Color(0xFFFEF3C7), Color(0xFFD97706))),
            Color(0xFF451A03),
            Color(0xFFFDE68A).copy(alpha = 0.85f),
        )
        CardTier.BUSINESS, CardTier.CORPORATE, CardTier.CLASSIC, CardTier.STANDARD -> Triple(
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.16f))),
            Color.White,
            Color.White.copy(alpha = 0.35f),
        )
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgBrush)
            .border(0.8.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = tier.shortBadge,
            color = textColor,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.6.sp,
            maxLines = 1,
        )
    }
}

/**
 * Searchable, categorized picker dialog listing all 35 major Indian & India-active banks
 * with high-quality vector logos.
 */
@Composable
fun BankPickerDialog(
    selectedBankKey: String,
    blockScreenshots: Boolean,
    onSelectBank: (IndianBank?) -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    var activeCategory by remember { mutableStateOf<BankCategory?>(null) }

    val filteredBanks = remember(query, activeCategory) {
        CardBranding.searchBanks(query, activeCategory)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            SecureDialogWindow(blockScreenshots)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Select bank / issuer", style = MaterialTheme.typography.titleLarge)
                if (selectedBankKey.isNotBlank()) {
                    TextButton(onClick = { onSelectBank(null); onDismiss() }) { Text("Clear") }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                // Search field
                Surface(
                    shape = CircleShape,
                    color = cs.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text("HDFC, SBI, ICICI, Axis, BoB…", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = cs.onSurface),
                                cursorBrush = SolidColor(cs.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Category filter chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        BankFilterChip("All", activeCategory == null) { activeCategory = null }
                    }
                    items(BankCategory.entries) { cat ->
                        BankFilterChip(cat.label, activeCategory == cat) {
                            activeCategory = if (activeCategory == cat) null else cat
                        }
                    }
                }

                // Bank list
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(filteredBanks, key = { it.key }) { bank ->
                        val isSelected = selectedBankKey.equals(bank.key, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) cs.primaryContainer else cs.surfaceContainerLow)
                                .clickable { onSelectBank(bank); onDismiss() }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            BankLogoBadge(bank = bank, size = 40.dp, corner = 11.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    bank.fullName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) cs.onPrimaryContainer else cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    bank.category.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) cs.onPrimaryContainer.copy(alpha = 0.78f) else cs.onSurfaceVariant,
                                )
                            }
                            if (isSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = cs.onPrimaryContainer, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    if (filteredBanks.isEmpty()) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                                Text("No matching bank found", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun BankFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(CircleShape)
            .background(if (selected) cs.primary else cs.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) cs.onPrimary else cs.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

/** Tactile bank picker button row used inside EditorSheet for Cards and standalone PINs. */
@Composable
fun BankSelectorRow(
    selectedBank: IndianBank?,
    onClick: () -> Unit,
    onMatchColor: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerHigh,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (selectedBank != null) {
                BankLogoBadge(bank = selectedBank, size = 38.dp, corner = 11.dp)
            } else {
                Box(
                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(cs.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = selectedBank?.fullName ?: "Select bank / issuer",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = selectedBank?.let { "${it.category.label} · Tap to change" } ?: "35 Indian & global bank logos",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (selectedBank != null && onMatchColor != null) {
                Surface(
                    shape = CircleShape,
                    color = Color(selectedBank.primaryHex),
                    modifier = Modifier.clickable(onClick = onMatchColor),
                ) {
                    Text(
                        "Match",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}
