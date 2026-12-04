package com.gbastudio.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbastudio.app.data.AggregatedGame
import com.gbastudio.app.data.FamitsuTier
import com.gbastudio.app.data.MuseumGenre
import com.gbastudio.app.data.MuseumTaxonomy
import com.gbastudio.app.ui.launcher.LauncherViewModel
import com.gbastudio.app.ui.launcher.LibraryFilterTab
import com.gbastudio.app.ui.launcher.MuseumHallCard
import com.gbastudio.app.ui.theme.LocalLauncherPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object MuseumAssetCache {
    private val trophyCache = ConcurrentHashMap<FamitsuTier, Bitmap>()

    fun peekTrophy(tier: FamitsuTier): Bitmap? =
        trophyCache[tier]?.takeIf { !it.isRecycled }

    suspend fun loadTrophy(context: Context, tier: FamitsuTier): Bitmap? {
        peekTrophy(tier)?.let { return it }
        return withContext(Dispatchers.IO) {
            val file = when (tier) {
                FamitsuTier.PLATINUM -> "museum/trophy_platinum.webp"
                FamitsuTier.GOLD -> "museum/trophy_gold.webp"
                FamitsuTier.SILVER -> "museum/trophy_silver.webp"
            }
            runCatching {
                context.assets.open(file).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()?.also { bmp ->
                trophyCache[tier] = bmp
            }
        }
    }
}

@Composable
fun rememberFamitsuTrophyBitmap(tier: FamitsuTier): Bitmap? {
    val context = LocalContext.current
    val cached = remember(tier) { MuseumAssetCache.peekTrophy(tier) }
    val bmp by produceState(initialValue = cached, key1 = tier) {
        value = cached ?: MuseumAssetCache.loadTrophy(context, tier)
    }
    return bmp
}

@Composable
fun FamitsuTrophyImage(
    tier: FamitsuTier,
    modifier: Modifier = Modifier
) {
    val bmp = rememberFamitsuTrophyBitmap(tier)
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = tier.label,
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.High,
            modifier = modifier
        )
    } else {
        Box(contentAlignment = Alignment.Center, modifier = modifier) {
            FamitsuTierMedalIcon(tier = tier, size = 48.dp)
        }
    }
}

@Composable
private fun rememberHallGameCover(
    game: AggregatedGame?,
    packRev: Int,
    vm: LauncherViewModel
): Bitmap? {
    val romId = game?.artworkRom?.romId ?: return null
    val cached = remember(romId, packRev) { vm.peekCoverBitmap(game) }
    val bmp by produceState(initialValue = cached, key1 = romId, key2 = packRev) {
        value = cached ?: vm.loadCoverBitmapAsync(game)
    }
    return bmp
}

@Composable
private fun rememberHallGameSnap(
    game: AggregatedGame?,
    packRev: Int,
    vm: LauncherViewModel
): Bitmap? {
    val romId = game?.artworkRom?.romId ?: return null
    val cached = remember(romId, packRev) { vm.peekSnapBitmap(game) }
    val bmp by produceState(initialValue = cached, key1 = romId, key2 = packRev) {
        value = cached ?: vm.loadSnapBitmapAsync(game)
    }
    return bmp
}

/**
 * Refined Layer 1 category thumbnail card (grids, carousel flanking cards, and K5 compact rows).
 * Uses zero voxel cubes: studio vector logos, painted trophies, official series character box art,
 * sleek console silhouettes, and layered genre medallions.
 */
@Composable
fun HallCardThumbnail(
    hall: MuseumHallCard,
    vm: LauncherViewModel,
    packRev: Int,
    isSelected: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val accent = Color(hall.accentArgb)
    val leadGame = hall.previewGames.firstOrNull()
    val leadCover = rememberHallGameCover(leadGame, packRev, vm)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(
                if (palette.isLight) {
                    Brush.radialGradient(listOf(palette.bgCanvas, palette.bgElevated))
                } else {
                    Brush.radialGradient(listOf(accent.copy(alpha = 0.24f), Color(0xFF0A0E1B)))
                }
            )
    ) {
        when (hall.tab) {
            LibraryFilterTab.STUDIO -> {
                val rawStudioName = hall.voxelKey.removePrefix("studio:")
                val studioInfo = remember(hall.studioId, rawStudioName, hall.title) {
                    MuseumTaxonomy.normalizeStudio(hall.title, rawStudioName)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (compact) 2.dp else 7.dp)
                ) {
                    StudioBrandLogo(
                        studioId = hall.studioId ?: studioInfo.id,
                        displayName = studioInfo.displayName,
                        monogram = hall.badgeLabel.ifBlank { studioInfo.monogram },
                        accentColor = accent,
                        isHero = false,
                        compact = compact,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            LibraryFilterTab.FAMITSU -> {
                val tier = hall.famitsuTier ?: FamitsuTier.SILVER
                val haloCol = when (tier) {
                    FamitsuTier.PLATINUM -> Color(0xFF60A5FA)
                    FamitsuTier.GOLD -> Color(0xFFF59E0B)
                    FamitsuTier.SILVER -> Color(0xFF94A3B8)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    haloCol.copy(alpha = if (palette.isLight) 0.20f else 0.34f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                FamitsuTrophyImage(
                    tier = tier,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (compact) 2.dp else 6.dp)
                )
            }

            LibraryFilterTab.SERIES -> {
                if (leadCover != null) {
                    Image(
                        bitmap = leadCover.asImageBitmap(),
                        contentDescription = hall.title,
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.Medium,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle readability vignette around bottom edge
                    if (!compact) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            Color.Transparent,
                                            Color(0x55080B14)
                                        )
                                    )
                                )
                        )
                    }
                } else {
                    SeriesEmblemCanvas(
                        seriesName = hall.seriesName ?: hall.title,
                        size = if (compact) 20.dp else 44.dp
                    )
                }
            }

            LibraryFilterTab.YEAR -> {
                if (leadCover != null && !compact) {
                    Image(
                        bitmap = leadCover.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = if (palette.isLight) 0.14f else 0.20f }
                    )
                }
                EraHardwareArtwork(
                    yearKey = hall.yearKey ?: "2003",
                    accentColor = accent,
                    compact = compact,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (compact) 2.dp else 8.dp)
                )
            }

            LibraryFilterTab.GENRE -> {
                val leadSnap = rememberHallGameSnap(leadGame, packRev, vm) ?: leadCover
                if (leadSnap != null && !compact) {
                    Image(
                        bitmap = leadSnap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = if (palette.isLight) 0.16f else 0.25f }
                    )
                }
                GenreEmblemArtwork(
                    genre = hall.genre ?: MuseumGenre.ACTION,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (compact) 3.dp else 10.dp)
                )
            }

            else -> {
                if (leadCover != null) {
                    Image(
                        bitmap = leadCover.asImageBitmap(),
                        contentDescription = hall.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        if (isSelected && !compact) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape((palette.cardRadiusDp - 2).coerceAtLeast(2).dp))
            )
        }
    }
}

/**
 * Large stationary centerpiece exhibit for Layer 1 Hall Hub (replaces Voxel3DShowcase).
 * Showcases original game character boxes, in-game scenes, painted trophies, or authentic studio logos.
 */
@Composable
fun HallHeroShowcase(
    hall: MuseumHallCard,
    vm: LauncherViewModel,
    packRev: Int,
    isCompact: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val accent = Color(hall.accentArgb)
    val preview = hall.previewGames
    val p0 = preview.getOrNull(0)
    val p1 = preview.getOrNull(1)
    val p2 = preview.getOrNull(2)
    val c0 = rememberHallGameCover(p0, packRev, vm)
    val c1 = rememberHallGameCover(p1, packRev, vm)
    val c2 = rememberHallGameCover(p2, packRev, vm)
    val snap0 = rememberHallGameSnap(p0, packRev, vm)

    Box(modifier = modifier) {
        // Soft scrimmed in-game scene / cover backdrop for authentic atmosphere
        val sceneBg = snap0 ?: c0
        if (sceneBg != null) {
            Image(
                bitmap = sceneBg.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (palette.isLight) 0.14f else 0.24f }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                if (palette.isLight) palette.bgElevated.copy(alpha = 0.65f) else Color(0xCC0A0F1B),
                                Color.Transparent,
                                if (palette.isLight) palette.bgElevated.copy(alpha = 0.86f) else Color(0xE80A0F1B)
                            )
                        )
                    )
            )
        }

        // Radial studio spotlight
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(accent.copy(alpha = if (palette.isLight) 0.18f else 0.30f), Color.Transparent)
                    )
                )
        )

        when (hall.tab) {
            LibraryFilterTab.SERIES -> {
                // Fanned 3-box official character box-art diorama + flagship snap inset
                BoxWithConstraints(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (isCompact) 8.dp else 12.dp, vertical = if (isCompact) 14.dp else 18.dp)
                ) {
                    val mainSz = minOf(maxWidth * 0.62f, maxHeight * 0.86f)
                    val sideSz = mainSz * 0.78f

                    if (c1 != null) {
                        Image(
                            bitmap = c1.asImageBitmap(),
                            contentDescription = p1?.displayTitle,
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.Medium,
                            modifier = Modifier
                                .offset(x = -(mainSz * 0.44f), y = 8.dp)
                                .size(sideSz)
                                .graphicsLayer {
                                    rotationZ = -9f
                                    alpha = 0.90f
                                }
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(8.dp))
                        )
                    }
                    if (c2 != null) {
                        Image(
                            bitmap = c2.asImageBitmap(),
                            contentDescription = p2?.displayTitle,
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.Medium,
                            modifier = Modifier
                                .offset(x = mainSz * 0.44f, y = 8.dp)
                                .size(sideSz)
                                .graphicsLayer {
                                    rotationZ = 9f
                                    alpha = 0.90f
                                }
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(8.dp))
                        )
                    }
                    if (c0 != null) {
                        Box(
                            modifier = Modifier
                                .size(mainSz)
                                .shadow(12.dp, RoundedCornerShape(10.dp))
                                .clip(RoundedCornerShape(10.dp))
                                .border(2.dp, accent.copy(alpha = 0.9f), RoundedCornerShape(10.dp))
                        ) {
                            Image(
                                bitmap = c0.asImageBitmap(),
                                contentDescription = p0?.displayTitle,
                                contentScale = ContentScale.Crop,
                                filterQuality = FilterQuality.High,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        SeriesEmblemCanvas(seriesName = hall.seriesName ?: hall.title, size = 72.dp)
                    }

                    if (snap0 != null && !isCompact) {
                        Image(
                            bitmap = snap0.asImageBitmap(),
                            contentDescription = "实机画面",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .width(72.dp)
                                .height(48.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                        )
                    }
                }
            }

            LibraryFilterTab.FAMITSU -> {
                val tier = hall.famitsuTier ?: FamitsuTier.SILVER
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    FamitsuTrophyImage(
                        tier = tier,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(0.74f)
                    )
                    val covers = listOfNotNull(c0, c1, c2)
                    if (covers.isNotEmpty() && !isCompact) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            covers.forEach { bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(5.dp))
                                )
                            }
                        }
                    }
                }
            }

            LibraryFilterTab.STUDIO -> {
                val rawStudioName = hall.voxelKey.removePrefix("studio:")
                val studioInfo = remember(hall.studioId, rawStudioName, hall.title) {
                    MuseumTaxonomy.normalizeStudio(hall.title, rawStudioName)
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(0.84f)
                    ) {
                        StudioBrandLogo(
                            studioId = hall.studioId ?: studioInfo.id,
                            displayName = studioInfo.displayName,
                            monogram = hall.badgeLabel.ifBlank { studioInfo.monogram },
                            accentColor = accent,
                            isHero = true,
                            compact = false,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    val covers = listOfNotNull(c0, c1, c2)
                    if (covers.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            covers.forEach { bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(if (isCompact) 30.dp else 36.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(5.dp))
                                )
                            }
                        }
                    }
                }
            }

            LibraryFilterTab.YEAR -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    EraHardwareArtwork(
                        yearKey = hall.yearKey ?: "2003",
                        accentColor = accent,
                        compact = false,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(0.82f)
                    )
                    val covers = listOfNotNull(c0, c1, c2)
                    if (covers.isNotEmpty() && !isCompact) {
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            covers.forEach { bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .border(0.8.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                                )
                            }
                        }
                    }
                }
            }

            LibraryFilterTab.GENRE -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    GenreEmblemArtwork(
                        genre = hall.genre ?: MuseumGenre.ACTION,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(if (isCompact) 6.dp else 10.dp)
                    )
                    val covers = listOfNotNull(c0, c1, c2)
                    if (covers.isNotEmpty() && !isCompact) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            covers.forEach { bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .border(0.8.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                if (c0 != null) {
                    Image(
                        bitmap = c0.asImageBitmap(),
                        contentDescription = hall.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(10.dp)
                    )
                }
            }
        }
    }
}

/**
 * Sleek vector hardware console illustrations for GBA Era Halls (2001 AGB-001 through 2006+ Micro/AGS-101).
 */
@Composable
fun EraHardwareArtwork(
    yearKey: String,
    accentColor: Color,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = minOf(w, h)
        val cx = w / 2f
        val cy = h / 2f

        when (yearKey) {
            "2001", "2002" -> {
                // AGB-001 Classic horizontal GBA (Indigo 2001 / Translucent Glacier 2002)
                val shellTop = if (yearKey == "2002") Color(0xFFA5F3FC) else Color(0xFF4F46E5)
                val shellBot = if (yearKey == "2002") Color(0xFF38BDF8) else Color(0xFF312E81)
                val bw = s * 0.90f
                val bh = s * 0.52f
                val left = cx - bw / 2f
                val top = cy - bh / 2f
                // Left/Right shoulders
                drawRoundRect(
                    color = Color(0xFFD1D5DB),
                    topLeft = Offset(left + bw * 0.04f, top - bh * 0.06f),
                    size = Size(bw * 0.22f, bh * 0.14f),
                    cornerRadius = CornerRadius(s * 0.04f)
                )
                drawRoundRect(
                    color = Color(0xFFD1D5DB),
                    topLeft = Offset(left + bw * 0.74f, top - bh * 0.06f),
                    size = Size(bw * 0.22f, bh * 0.14f),
                    cornerRadius = CornerRadius(s * 0.04f)
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(shellTop, shellBot)),
                    topLeft = Offset(left, top),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(s * 0.12f)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.35f),
                    topLeft = Offset(left, top),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(s * 0.12f),
                    style = Stroke(width = s * 0.025f)
                )
                // Dark lens + illuminated GBA LCD
                val sw = bw * 0.44f
                val sh = bh * 0.66f
                drawRoundRect(
                    color = Color(0xFF111827),
                    topLeft = Offset(cx - sw / 2f, cy - sh / 2f),
                    size = Size(sw, sh),
                    cornerRadius = CornerRadius(s * 0.04f)
                )
                drawRect(
                    brush = Brush.linearGradient(listOf(accentColor, Color(0xFFE0F2FE))),
                    topLeft = Offset(cx - sw * 0.40f, cy - sh * 0.38f),
                    size = Size(sw * 0.80f, sh * 0.72f)
                )
                // D-pad & A/B buttons
                val dCx = left + bw * 0.15f
                drawRect(Color(0xFF9CA3AF), Offset(dCx - s * 0.06f, cy - s * 0.022f), Size(s * 0.12f, s * 0.044f))
                drawRect(Color(0xFF9CA3AF), Offset(dCx - s * 0.022f, cy - s * 0.06f), Size(s * 0.044f, s * 0.12f))
                drawCircle(Color(0xFF9CA3AF), s * 0.036f, Offset(left + bw * 0.81f, cy + s * 0.02f))
                drawCircle(Color(0xFF9CA3AF), s * 0.036f, Offset(left + bw * 0.89f, cy - s * 0.03f))
            }

            "2003", "2004", "2006" -> {
                // GBA SP Clamshell (2003 Platinum Silver / 2004 Famicom Edition / 2006 Pearl Blue AGS-101)
                val lidTop = when (yearKey) {
                    "2004" -> Color(0xFFF3EEDF)
                    "2006" -> Color(0xFF38BDF8)
                    else -> Color(0xFFE2E8F0)
                }
                val lidBot = when (yearKey) {
                    "2004" -> Color(0xFFC5BDA8)
                    "2006" -> Color(0xFF0284C7)
                    else -> Color(0xFF94A3B8)
                }
                val deckCol = if (yearKey == "2004") Color(0xFF881337) else lidBot
                val cw = s * 0.56f
                val halfH = s * 0.40f
                val left = cx - cw / 2f
                // Top screen shell
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(lidTop, lidBot)),
                    topLeft = Offset(left, cy - halfH * 1.06f),
                    size = Size(cw, halfH * 0.96f),
                    cornerRadius = CornerRadius(s * 0.05f)
                )
                // Backlit LCD window
                drawRoundRect(
                    color = Color(0xFF0F172A),
                    topLeft = Offset(left + cw * 0.10f, cy - halfH * 0.94f),
                    size = Size(cw * 0.80f, halfH * 0.72f),
                    cornerRadius = CornerRadius(s * 0.03f)
                )
                drawRect(
                    brush = Brush.linearGradient(listOf(accentColor, Color(0xFFFEF08A))),
                    topLeft = Offset(left + cw * 0.16f, cy - halfH * 0.86f),
                    size = Size(cw * 0.68f, halfH * 0.56f)
                )
                // Metallic center hinge barrel
                drawRoundRect(
                    color = Color(0xFF334155),
                    topLeft = Offset(left + cw * 0.04f, cy - s * 0.04f),
                    size = Size(cw * 0.92f, s * 0.08f),
                    cornerRadius = CornerRadius(s * 0.03f)
                )
                // Lower deck
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(lidTop, deckCol)),
                    topLeft = Offset(left, cy + s * 0.04f),
                    size = Size(cw, halfH * 0.96f),
                    cornerRadius = CornerRadius(s * 0.05f)
                )
                // Controls on SP deck
                val dy = cy + halfH * 0.44f
                drawCircle(Color(0xFF1E293B), s * 0.075f, Offset(left + cw * 0.25f, dy))
                drawCircle(Color(0xFF1E293B), s * 0.038f, Offset(left + cw * 0.70f, dy + s * 0.02f))
                drawCircle(Color(0xFF1E293B), s * 0.038f, Offset(left + cw * 0.82f, dy - s * 0.02f))
            }

            "2005" -> {
                // Game Boy Micro (Famicom Gold/Crimson faceplate)
                val bw = s * 0.86f
                val bh = s * 0.44f
                val left = cx - bw / 2f
                val top = cy - bh / 2f
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFFBE123C), Color(0xFF7F1D1D))),
                    topLeft = Offset(left, top),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(s * 0.08f)
                )
                // Brushed gold faceplate
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(Color(0xFFFDE68A), Color(0xFFD97706))),
                    topLeft = Offset(left + bw * 0.06f, top + bh * 0.12f),
                    size = Size(bw * 0.88f, bh * 0.76f),
                    cornerRadius = CornerRadius(s * 0.05f)
                )
                // High-density backlit Micro screen
                drawRoundRect(
                    color = Color(0xFF0F172A),
                    topLeft = Offset(cx - bw * 0.20f, top + bh * 0.20f),
                    size = Size(bw * 0.40f, bh * 0.60f),
                    cornerRadius = CornerRadius(s * 0.02f)
                )
                drawRect(
                    brush = Brush.linearGradient(listOf(Color(0xFF38BDF8), accentColor)),
                    topLeft = Offset(cx - bw * 0.16f, top + bh * 0.25f),
                    size = Size(bw * 0.32f, bh * 0.50f)
                )
                drawCircle(Color(0xFF1F2937), s * 0.055f, Offset(left + bw * 0.17f, cy))
                drawCircle(Color(0xFF1F2937), s * 0.035f, Offset(left + bw * 0.78f, cy + s * 0.02f))
                drawCircle(Color(0xFF1F2937), s * 0.035f, Offset(left + bw * 0.86f, cy - s * 0.02f))
            }

            else -> {
                // 2007+ Collector Cartridge Edition silhouette
                val cw = s * 0.74f
                val ch = s * 0.52f
                val left = cx - cw / 2f
                val top = cy - ch / 2f
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(accentColor, Color(0xFF0F172A))),
                    topLeft = Offset(left, top),
                    size = Size(cw, ch),
                    cornerRadius = CornerRadius(s * 0.06f)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.4f),
                    topLeft = Offset(left, top),
                    size = Size(cw, ch),
                    cornerRadius = CornerRadius(s * 0.06f),
                    style = Stroke(width = s * 0.025f)
                )
                drawRoundRect(
                    color = Color(0xFF111827),
                    topLeft = Offset(left + cw * 0.14f, top + ch * 0.26f),
                    size = Size(cw * 0.72f, ch * 0.56f),
                    cornerRadius = CornerRadius(s * 0.04f)
                )
            }
        }
    }
}

/**
 * Refined layered metallic/glass medallion emblem for the 8 game genres (zero pixel cubes).
 */
@Composable
fun GenreEmblemArtwork(
    genre: MuseumGenre,
    modifier: Modifier = Modifier
) {
    val accent = Color(genre.accentArgb)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = minOf(w, h)
        val cx = w / 2f
        val cy = h / 2f

        // Layered beveled medallion plate
        drawCircle(
            brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.88f), accent.copy(alpha = 0.24f))),
            radius = s * 0.45f,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.55f),
            radius = s * 0.45f,
            center = Offset(cx, cy),
            style = Stroke(width = s * 0.04f)
        )
        drawCircle(
            color = Color(0xFF0B1020).copy(alpha = 0.55f),
            radius = s * 0.35f,
            center = Offset(cx, cy)
        )

        val fg = Color.White
        val gold = Color(0xFFFDE68A)
        when (genre) {
            MuseumGenre.RPG -> {
                // Heroic Sword & Shield Crest
                val blade = Path().apply {
                    moveTo(cx, cy - s * 0.27f)
                    lineTo(cx + s * 0.055f, cy - s * 0.12f)
                    lineTo(cx + s * 0.045f, cy + s * 0.10f)
                    lineTo(cx - s * 0.045f, cy + s * 0.10f)
                    lineTo(cx - s * 0.055f, cy - s * 0.12f)
                    close()
                }
                drawPath(blade, fg)
                drawLine(gold, Offset(cx - s * 0.14f, cy + s * 0.10f), Offset(cx + s * 0.14f, cy + s * 0.10f), strokeWidth = s * 0.05f, cap = StrokeCap.Round)
                drawLine(gold, Offset(cx, cy + s * 0.10f), Offset(cx, cy + s * 0.24f), strokeWidth = s * 0.045f, cap = StrokeCap.Round)
            }
            MuseumGenre.SRPG -> {
                // Tactical Grid & Crown Marker
                val half = s * 0.19f
                drawRect(fg.copy(alpha = 0.35f), Offset(cx - half, cy - half), Size(half * 2f, half * 2f), style = Stroke(width = s * 0.025f))
                drawLine(fg.copy(alpha = 0.45f), Offset(cx, cy - half), Offset(cx, cy + half), strokeWidth = s * 0.02f)
                drawLine(fg.copy(alpha = 0.45f), Offset(cx - half, cy), Offset(cx + half, cy), strokeWidth = s * 0.02f)
                drawCircle(gold, s * 0.09f, Offset(cx, cy))
            }
            MuseumGenre.ACTION -> {
                // Kinetic Lightning Bolt
                val bolt = Path().apply {
                    moveTo(cx + s * 0.05f, cy - s * 0.24f)
                    lineTo(cx - s * 0.13f, cy + s * 0.02f)
                    lineTo(cx + s * 0.01f, cy + s * 0.02f)
                    lineTo(cx - s * 0.06f, cy + s * 0.24f)
                    lineTo(cx + s * 0.14f, cy - s * 0.02f)
                    lineTo(cx, cy - s * 0.02f)
                    close()
                }
                drawPath(bolt, gold)
            }
            MuseumGenre.ADVENTURE -> {
                // Golden Compass Rose
                drawCircle(fg.copy(alpha = 0.55f), s * 0.22f, Offset(cx, cy), style = Stroke(width = s * 0.028f))
                val needleN = Path().apply {
                    moveTo(cx, cy - s * 0.22f)
                    lineTo(cx + s * 0.07f, cy)
                    lineTo(cx - s * 0.07f, cy)
                    close()
                }
                val needleS = Path().apply {
                    moveTo(cx, cy + s * 0.22f)
                    lineTo(cx + s * 0.07f, cy)
                    lineTo(cx - s * 0.07f, cy)
                    close()
                }
                drawPath(needleN, gold)
                drawPath(needleS, fg)
            }
            MuseumGenre.RACING_SPORTS -> {
                // Aerodynamic Speed Crest & Checkered Arc
                drawArc(gold, 150f, 240f, false, Offset(cx - s * 0.21f, cy - s * 0.21f), Size(s * 0.42f, s * 0.42f), style = Stroke(width = s * 0.055f, cap = StrokeCap.Round))
                drawCircle(fg, s * 0.08f, Offset(cx, cy))
            }
            MuseumGenre.FIGHTING_SHOOTER -> {
                // Precision Target Crosshair + Burst Core
                drawCircle(fg, s * 0.21f, Offset(cx, cy), style = Stroke(width = s * 0.032f))
                drawLine(gold, Offset(cx - s * 0.27f, cy), Offset(cx + s * 0.27f, cy), strokeWidth = s * 0.03f, cap = StrokeCap.Round)
                drawLine(gold, Offset(cx, cy - s * 0.27f), Offset(cx, cy + s * 0.27f), strokeWidth = s * 0.03f, cap = StrokeCap.Round)
                drawCircle(Color(0xFFEF4444), s * 0.075f, Offset(cx, cy))
            }
            MuseumGenre.SIM_CARD -> {
                // Fanned Collectible Cards
                drawRoundRect(fg.copy(alpha = 0.65f), Offset(cx - s * 0.17f, cy - s * 0.19f), Size(s * 0.20f, s * 0.29f), CornerRadius(s * 0.03f))
                drawRoundRect(gold, Offset(cx - s * 0.03f, cy - s * 0.13f), Size(s * 0.20f, s * 0.29f), CornerRadius(s * 0.03f))
            }
            MuseumGenre.MUSIC_PUZZLE -> {
                // Harmonic Ring + Beamed Note
                drawCircle(gold.copy(alpha = 0.7f), s * 0.22f, Offset(cx, cy), style = Stroke(width = s * 0.03f))
                drawCircle(fg, s * 0.075f, Offset(cx - s * 0.05f, cy + s * 0.09f))
                drawLine(fg, Offset(cx + s * 0.01f, cy + s * 0.09f), Offset(cx + s * 0.01f, cy - s * 0.14f), strokeWidth = s * 0.04f, cap = StrokeCap.Round)
                drawLine(gold, Offset(cx + s * 0.01f, cy - s * 0.14f), Offset(cx + s * 0.13f, cy - s * 0.08f), strokeWidth = s * 0.045f, cap = StrokeCap.Round)
            }
        }
    }
}
