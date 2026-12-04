package com.gbastudio.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbastudio.app.data.EraInfo
import com.gbastudio.app.data.FamitsuAward
import com.gbastudio.app.data.FamitsuTier
import com.gbastudio.app.data.MuseumGenre
import com.gbastudio.app.data.StudioInfo
import com.gbastudio.app.ui.theme.LocalLauncherPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object MuseumTheme {
    val ObsidianBg = Color(0xFF060911)
    val ObsidianPanel = Color(0xCC0D1322)
    val ObsidianCard = Color(0xCC131B2E)
    val GlassBorder = Color(0x28FFFFFF)
    val GlassBorderActive = Color(0xAA38BDF8)
    val AccentCyan = Color(0xFF38BDF8)
    val AccentViolet = Color(0xFF7C4DFF)
    val AccentEmerald = Color(0xFF10B981)
    val PlatinumTop = Color(0xFFF8FAFC)
    val PlatinumBottom = Color(0xFF94A3B8)
    val GoldTop = Color(0xFFFDE68A)
    val GoldBottom = Color(0xFFD97706)
    val SilverTop = Color(0xFFE2E8F0)
    val SilverBottom = Color(0xFF64748B)
}

fun tierPalette(tier: FamitsuTier): Triple<Color, Color, Color> = when (tier) {
    FamitsuTier.PLATINUM -> Triple(Color(0xFFF8FAFC), Color(0xFF38BDF8), Color(0xFF0F172A))
    FamitsuTier.GOLD -> Triple(Color(0xFFFDE047), Color(0xFFD97706), Color(0xFF271500))
    FamitsuTier.SILVER -> Triple(Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF0F172A))
}

@Composable
fun FamitsuTierMedalIcon(
    tier: FamitsuTier,
    size: Dp = 24.dp
) {
    val (cTop, cBot, innerTint) = tierPalette(tier)
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val shield = Path().apply {
            moveTo(w * 0.50f, h * 0.06f)
            lineTo(w * 0.90f, h * 0.24f)
            lineTo(w * 0.82f, h * 0.72f)
            lineTo(w * 0.50f, h * 0.94f)
            lineTo(w * 0.18f, h * 0.72f)
            lineTo(w * 0.10f, h * 0.24f)
            close()
        }
        drawPath(
            path = shield,
            brush = Brush.linearGradient(listOf(cTop, cBot), start = Offset.Zero, end = Offset(w, h))
        )
        drawPath(
            path = shield,
            color = Color.White.copy(alpha = 0.75f),
            style = Stroke(width = w * 0.06f)
        )
        // Inner 4-point crown star representing 4 Famitsu reviewers
        val cx = w * 0.50f
        val cy = h * 0.48f
        val rOuter = w * 0.22f
        val rInner = w * 0.09f
        val star = Path()
        for (i in 0 until 8) {
            val angle = -PI / 2.0 + i * (PI / 4.0)
            val rad = if (i % 2 == 0) rOuter else rInner
            val px = cx + (cos(angle) * rad).toFloat()
            val py = cy + (sin(angle) * rad).toFloat()
            if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
        }
        star.close()
        drawPath(star, color = innerTint.copy(alpha = 0.85f))
    }
}

@Composable
fun FamitsuMedalBadge(
    award: FamitsuAward,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val (cTop, cBot, textCol) = tierPalette(award.tier)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(cTop.copy(alpha = 0.95f), cBot.copy(alpha = 0.92f))))
            .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = if (compact) 2.dp else 3.dp)
    ) {
        FamitsuTierMedalIcon(tier = award.tier, size = if (compact) 13.dp else 16.dp)
        Text(
            text = "${award.tier.shortLabel} ${award.score}",
            color = textCol,
            fontSize = if (compact) 9.sp else 11.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
fun FamitsuDotBadge(
    award: FamitsuAward,
    modifier: Modifier = Modifier
) {
    val (cTop, cBot, textCol) = tierPalette(award.tier)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.linearGradient(listOf(cTop, cBot)))
            .border(0.8.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
        FamitsuTierMedalIcon(tier = award.tier, size = 10.dp)
        Text(
            text = "${award.score}",
            color = textCol,
            fontSize = 8.sp,
            fontWeight = FontWeight.Black
        )
    }
}

fun genreVectorIcon(genre: MuseumGenre): ImageVector = when (genre) {
    MuseumGenre.RPG -> Icons.Default.AutoAwesome
    MuseumGenre.SRPG -> Icons.Default.GridView
    MuseumGenre.ACTION -> Icons.Default.Bolt
    MuseumGenre.ADVENTURE -> Icons.Default.Explore
    MuseumGenre.RACING_SPORTS -> Icons.Default.SportsEsports
    MuseumGenre.FIGHTING_SHOOTER -> Icons.Default.LocalFireDepartment
    MuseumGenre.SIM_CARD -> Icons.Default.Style
    MuseumGenre.MUSIC_PUZZLE -> Icons.Default.MusicNote
}

@Composable
fun GenreIconBadge(
    genre: MuseumGenre,
    size: Dp = 24.dp
) {
    val col = Color(genre.accentArgb)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(col.copy(alpha = 0.92f), col.copy(alpha = 0.45f))))
            .border(1.dp, col.copy(alpha = 0.8f), CircleShape)
    ) {
        Icon(
            imageVector = genreVectorIcon(genre),
            contentDescription = genre.label,
            tint = Color.White,
            modifier = Modifier.size(size * 0.58f)
        )
    }
}

@Composable
fun StudioEmblemBadge(
    studio: StudioInfo,
    size: Dp = 24.dp
) {
    val palette = LocalLauncherPalette.current
    val col = Color(studio.accentArgb)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = size * 1.45f, height = size)
            .clip(RoundedCornerShape(6.dp))
            .background(if (palette.isLight) col.copy(alpha = 0.12f) else Color(0xFF101626))
            .border(0.8.dp, col.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 3.dp, vertical = 2.dp)
    ) {
        StudioBrandLogo(
            studioId = studio.id,
            displayName = studio.displayName,
            monogram = studio.monogram,
            accentColor = col,
            isHero = false,
            compact = true
        )
    }
}

@Composable
fun YearEraBadge(
    era: EraInfo,
    size: Dp = 24.dp
) {
    val col = Color(era.accentArgb)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(7.dp))
            .background(col.copy(alpha = 0.26f))
            .border(1.dp, col.copy(alpha = 0.85f), RoundedCornerShape(7.dp))
    ) {
        val shortYr = era.yearKey.takeLast(2).let { if (era.yearKey.endsWith("+")) "07+" else "'$it" }
        Text(
            text = shortYr,
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.36f).sp
        )
    }
}

@Composable
fun SeriesEmblemCanvas(
    seriesName: String,
    size: Dp = 24.dp
) {
    val paletteColors = listOf(
        Color(0xFFEF4444), Color(0xFF38BDF8), Color(0xFF8B5CF6), Color(0xFFF59E0B),
        Color(0xFF10B981), Color(0xFFEC4899), Color(0xFF06B6D4), Color(0xFF6366F1)
    )
    val accent = when {
        seriesName.contains("宝可梦") -> Color(0xFFEF4444)
        seriesName.contains("火焰") || seriesName.contains("纹章") -> Color(0xFF38BDF8)
        seriesName.contains("恶魔城") -> Color(0xFFA855F7)
        seriesName.contains("塞尔达") -> Color(0xFFFACC15)
        seriesName.contains("马力欧") || seriesName.contains("马里奥") -> Color(0xFFF97316)
        seriesName.contains("银河战士") -> Color(0xFFFB7185)
        seriesName.contains("黄金太阳") -> Color(0xFFFBBF24)
        seriesName.contains("最终幻想") -> Color(0xFF60A5FA)
        seriesName.contains("洛克人") -> Color(0xFF0EA5E9)
        seriesName.contains("星之卡比") -> Color(0xFFF472B6)
        else -> paletteColors[abs(seriesName.hashCode()) % paletteColors.size]
    }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val c = Offset(w / 2f, h / 2f)
        val r = w * 0.46f

        drawCircle(
            brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.25f))),
            radius = r,
            center = c
        )
        drawCircle(color = accent, radius = r, center = c, style = Stroke(width = w * 0.07f))

        when {
            seriesName.contains("宝可梦") -> {
                // Iconic Pokeball ring
                drawLine(Color.White, Offset(w * 0.14f, h * 0.50f), Offset(w * 0.86f, h * 0.50f), strokeWidth = w * 0.08f)
                drawCircle(Color(0xFF0B101D), radius = w * 0.14f, center = c)
                drawCircle(Color.White, radius = w * 0.09f, center = c)
            }
            seriesName.contains("塞尔达") -> {
                // Triforce 3 triangles
                fun tri(cx: Float, topY: Float, s: Float) {
                    val p = Path().apply {
                        moveTo(cx, topY)
                        lineTo(cx + s * 0.5f, topY + s * 0.86f)
                        lineTo(cx - s * 0.5f, topY + s * 0.86f)
                        close()
                    }
                    drawPath(p, color = Color.White)
                }
                tri(w * 0.50f, h * 0.20f, w * 0.30f)
                tri(w * 0.35f, h * 0.48f, w * 0.30f)
                tri(w * 0.65f, h * 0.48f, w * 0.30f)
            }
            seriesName.contains("恶魔城") -> {
                // Gothic crescent moon
                drawArc(
                    color = Color.White,
                    startAngle = 35f,
                    sweepAngle = 240f,
                    useCenter = false,
                    topLeft = Offset(w * 0.26f, h * 0.26f),
                    size = Size(w * 0.48f, h * 0.48f),
                    style = Stroke(width = w * 0.10f, cap = StrokeCap.Round)
                )
            }
            seriesName.contains("火焰") || seriesName.contains("纹章") -> {
                // Emblem crest diamond + cross
                val d = Path().apply {
                    moveTo(w * 0.5f, h * 0.18f)
                    lineTo(w * 0.78f, h * 0.48f)
                    lineTo(w * 0.5f, h * 0.82f)
                    lineTo(w * 0.22f, h * 0.48f)
                    close()
                }
                drawPath(d, Color.White.copy(alpha = 0.9f), style = Stroke(width = w * 0.08f))
                drawCircle(Color.White, radius = w * 0.08f, center = c)
            }
            seriesName.contains("最终幻想") -> {
                // Faceted Crystal shard
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.16f)
                    lineTo(w * 0.70f, h * 0.50f)
                    lineTo(w * 0.50f, h * 0.84f)
                    lineTo(w * 0.30f, h * 0.50f)
                    close()
                }
                drawPath(p, color = Color.White)
            }
            else -> {
                // Crisp 5-point classic cartridge star emblem
                val star = Path()
                for (i in 0 until 10) {
                    val ang = -PI / 2.0 + i * (PI / 5.0)
                    val rad = if (i % 2 == 0) w * 0.25f else w * 0.11f
                    val px = w * 0.5f + (cos(ang) * rad).toFloat()
                    val py = h * 0.5f + (sin(ang) * rad).toFloat()
                    if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
                }
                star.close()
                drawPath(star, color = Color.White)
            }
        }
    }
}

@Composable
fun VisualCategoryCard(
    title: String,
    subtitle: String? = null,
    count: Int? = null,
    selected: Boolean,
    accentColor: Color = MuseumTheme.AccentCyan,
    onClick: () -> Unit,
    leadingIcon: @Composable () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) accentColor.copy(alpha = 0.26f) else MuseumTheme.ObsidianCard
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accentColor else MuseumTheme.GlassBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        leadingIcon()
        Column {
            Text(
                text = title,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = accentColor.copy(alpha = 0.9f),
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (count != null) {
            Text(
                text = count.toString(),
                color = if (selected) Color(0xFF04141D) else Color(0xFFCBD5E1),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) accentColor else Color(0x28FFFFFF))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
fun KeycapLegend(
    keyText: String,
    actionText: String
) {
    val palette = LocalLauncherPalette.current
    val upperKey = keyText.trim().uppercase()
    val coloredButtonSpec: Pair<Color, Color>? = if (palette.useColoredAbxyCaps) {
        when (upperKey) {
            "A" -> Color(0xFFD6333B) to Color.White
            "B" -> Color(0xFFF59E0B) to Color(0xFF1A1000)
            "X" -> Color(0xFF5B5FEF) to Color.White
            "Y" -> Color(0xFF2EE59D) to Color(0xFF042016)
            else -> null
        }
    } else null

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (coloredButtonSpec != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(coloredButtonSpec.first)
                    .border(0.8.dp, Color.White.copy(alpha = 0.45f), CircleShape)
            ) {
                Text(
                    text = upperKey,
                    color = coloredButtonSpec.second,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
            }
        } else {
            val shape = RoundedCornerShape(palette.chipRadiusDp.coerceIn(3, 8).dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(shape)
                    .background(palette.keycapBg)
                    .border(0.8.dp, palette.keycapBorder, shape)
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = keyText,
                    color = palette.keycapText,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        Text(
            text = actionText,
            color = palette.textSecondary,
            fontSize = 10.sp,
            maxLines = 1
        )
        Spacer(Modifier.width(2.dp))
    }
}
