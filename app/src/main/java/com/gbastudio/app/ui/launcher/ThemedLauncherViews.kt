package com.gbastudio.app.ui.launcher

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbastudio.app.GbaStudioApp
import com.gbastudio.app.data.AggregatedGame
import com.gbastudio.app.data.CartridgeShellSpec
import com.gbastudio.app.data.FamitsuTier
import com.gbastudio.app.data.LauncherViewMode
import com.gbastudio.app.data.MuseumTaxonomy
import com.gbastudio.app.data.RomArtworkBundle
import com.gbastudio.app.data.UserRomEntry
import com.gbastudio.app.engine.DeviceProfile
import com.gbastudio.app.ui.components.FamitsuDotBadge
import com.gbastudio.app.ui.components.FamitsuMedalBadge
import com.gbastudio.app.ui.components.GameVideoOrSnapPreview
import com.gbastudio.app.ui.components.GenreIconBadge
import com.gbastudio.app.ui.components.HallCardThumbnail
import com.gbastudio.app.ui.components.HallHeroShowcase
import com.gbastudio.app.ui.components.KeycapLegend
import com.gbastudio.app.ui.components.StudioEmblemBadge
import com.gbastudio.app.ui.components.YearEraBadge
import com.gbastudio.app.ui.showcase3d.Gba3DShowcase
import com.gbastudio.app.ui.theme.LauncherPalette
import com.gbastudio.app.ui.theme.LauncherThemeId
import com.gbastudio.app.ui.theme.LocalLauncherPalette
import com.gbastudio.app.ui.theme.LocalLauncherThemeId
import kotlin.math.abs

@Composable
internal fun Modifier.themedSurfaceContainer(
    palette: LauncherPalette,
    bg: Color = palette.bgElevated,
    border: Color = palette.borderSubtle,
    borderWidth: Dp = 1.dp,
    radiusDp: Int = palette.cardRadiusDp
): Modifier {
    val shape = RoundedCornerShape(radiusDp.dp)
    return if (palette.usePixelDoubleBorder) {
        this
            .clip(shape)
            .background(bg)
            .border(1.5.dp, Color(0xFF070C18), shape)
            .padding(1.5.dp)
            .border(1.dp, border, RoundedCornerShape((radiusDp - 1).coerceAtLeast(2).dp))
    } else {
        this
            .clip(shape)
            .background(bg)
            .border(
                borderWidth,
                Brush.verticalGradient(
                    listOf(
                        if (border == palette.borderSubtle && !palette.isLight) Color.White.copy(alpha = 0.18f) else border,
                        border
                    )
                ),
                shape
            )
    }
}

@Composable
internal fun Modifier.themedPrimaryCta(
    palette: LauncherPalette,
    radiusDp: Int = palette.buttonRadiusDp
): Modifier {
    val shape = RoundedCornerShape(radiusDp.dp)
    val topCol = palette.ctaBg
    val botCol = Color(
        red = (topCol.red * 0.80f).coerceIn(0f, 1f),
        green = (topCol.green * 0.80f).coerceIn(0f, 1f),
        blue = (topCol.blue * 0.80f).coerceIn(0f, 1f),
        alpha = topCol.alpha
    )
    return this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(topCol, botCol)))
        .border(0.9.dp, Color.White.copy(alpha = if (palette.isLight) 0.16f else 0.28f), shape)
}

@Composable
internal fun ThemedHudCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    isCompact: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val shape = if (palette.buttonRadiusDp >= 12) CircleShape else RoundedCornerShape(palette.chipRadiusDp.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(if (isCompact) 26.dp else 30.dp)
            .clip(shape)
            .background(palette.bgSubtle)
            .border(0.8.dp, palette.borderSubtle, shape)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(if (isCompact) 14.dp else 16.dp)
        )
    }
}

/**
 * Unified top navigation bar for K1, K2, K3 and K5.
 * On KPA (isCompact = true) avoids overflowing horizontal tab pills by using crisp [L1] < Active Hall > [R1].
 */
@Composable
internal fun ShoulderHallTopBar(
    tab: LibraryFilterTab,
    mode: LauncherViewMode,
    inHallHub: Boolean,
    itemCountLabel: String,
    profile: DeviceProfile,
    isCompact: Boolean,
    onCycleTab: (Int) -> Unit,
    onSelectTab: (LibraryFilterTab) -> Unit,
    onCycleViewMode: () -> Unit,
    onSelectViewMode: (LauncherViewMode) -> Unit,
    onOpenThemes: () -> Unit,
    onToggleSearch: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val themeId = LocalLauncherThemeId.current
    val palette = LocalLauncherPalette.current
    val tabs = LibraryFilterTab.entries
    val curIdx = tabs.indexOf(tab).coerceAtLeast(0)
    val prevTab = tabs[(curIdx - 1 + tabs.size) % tabs.size]
    val nextTab = tabs[(curIdx + 1) % tabs.size]

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Brand / Pixel-Perfect Badge
            if (themeId == LauncherThemeId.KYOTO_GALLERY) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(palette.primary)
                    )
                    if (!isCompact) {
                        Text(
                            "GBA STUDIO · 掌机博物馆",
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = palette.displayFont
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
                            .background(palette.primary)
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            if (isCompact) "GBA 3D" else "GBA STUDIO 3D",
                            color = palette.onPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp
                        )
                    }
                    if (profile.isKonkrPocketAdvance) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
                                .background(palette.bgSubtle)
                                .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(palette.chipRadiusDp.dp))
                                .padding(horizontal = 5.dp, vertical = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(palette.secondaryAccent)
                            )
                            Text("4×", color = palette.textPrimary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Center Navigation
            if (isCompact) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ShoulderCap("L1", palette) { onCycleTab(-1) }
                    Spacer(Modifier.width(5.dp))
                    if (themeId == LauncherThemeId.POCKET_STAGE) {
                        Text(
                            prevTab.shortLabel,
                            color = palette.textMuted,
                            fontSize = 10.sp,
                            modifier = Modifier.clickable { onCycleTab(-1) }.padding(horizontal = 4.dp)
                        )
                    }
                    when (themeId) {
                        LauncherThemeId.KYOTO_GALLERY -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable { onCycleTab(1) }
                                    .padding(horizontal = 8.dp)
                            ) {
                                Text(
                                    tab.label,
                                    color = palette.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Box(
                                    modifier = Modifier
                                        .width(26.dp)
                                        .height(2.dp)
                                        .background(palette.primary)
                                )
                            }
                        }
                        LauncherThemeId.GBA_OS_LIST -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .themedSurfaceContainer(
                                        palette,
                                        bg = palette.bgElevated,
                                        border = palette.primary,
                                        radiusDp = 4
                                    )
                                    .clickable { onCycleTab(1) }
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                Text("▶ ${tab.shortLabel}", color = palette.primary, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        else -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(palette.buttonRadiusDp.dp))
                                    .background(palette.primary)
                                    .clickable { onCycleTab(1) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(tabIcon(tab), contentDescription = null, tint = palette.onPrimary, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(tab.shortLabel, color = palette.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (themeId == LauncherThemeId.POCKET_STAGE) {
                        Text(
                            nextTab.shortLabel,
                            color = palette.textMuted,
                            fontSize = 10.sp,
                            modifier = Modifier.clickable { onCycleTab(1) }.padding(horizontal = 4.dp)
                        )
                    }
                    Spacer(Modifier.width(5.dp))
                    ShoulderCap("R1", palette) { onCycleTab(1) }
                }
            } else {
                val tabRowState = rememberLazyListState()
                LaunchedEffect(tab) {
                    tabRowState.animateScrollToItem(curIdx)
                }
                LazyRow(
                    state = tabRowState,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(tabs) { t ->
                        val isSel = t == tab
                        if (themeId == LauncherThemeId.KYOTO_GALLERY) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable { onSelectTab(t) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    t.shortLabel,
                                    color = if (isSel) palette.textPrimary else palette.textMuted,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                )
                                if (isSel) {
                                    Box(Modifier.width(24.dp).height(2.dp).background(palette.primary))
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(palette.buttonRadiusDp.dp))
                                    .background(if (isSel) palette.primary else palette.bgElevated)
                                    .border(
                                        0.8.dp,
                                        if (isSel) palette.borderFocus else palette.borderSubtle,
                                        RoundedCornerShape(palette.buttonRadiusDp.dp)
                                    )
                                    .clickable { onSelectTab(t) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    tabIcon(t),
                                    contentDescription = null,
                                    tint = if (isSel) palette.onPrimary else palette.textSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    t.shortLabel,
                                    color = if (isSel) palette.onPrimary else palette.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Right utility bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (themeId == LauncherThemeId.KYOTO_GALLERY && isCompact) {
                    Text(
                        itemCountLabel,
                        color = palette.textSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                }
                if (!inHallHub) {
                    if (isCompact) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
                                .background(palette.bgSubtle)
                                .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(palette.chipRadiusDp.dp))
                                .clickable { onCycleViewMode() }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Icon(viewModeIcon(mode), contentDescription = mode.label, tint = palette.textPrimary, modifier = Modifier.size(13.dp))
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(palette.buttonRadiusDp.dp))
                                .background(palette.bgElevated)
                                .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(palette.buttonRadiusDp.dp))
                                .padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            LauncherViewMode.entries.forEach { vmItem ->
                                val isActiveMode = vmItem == mode
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(25.dp)
                                        .clip(CircleShape)
                                        .background(if (isActiveMode) palette.primary else Color.Transparent)
                                        .clickable { onSelectViewMode(vmItem) }
                                ) {
                                    Icon(
                                        imageVector = viewModeIcon(vmItem),
                                        contentDescription = vmItem.label,
                                        tint = if (isActiveMode) palette.onPrimary else palette.textSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                ThemedHudCircleButton(Icons.Default.Palette, "切换主题", palette.primary, isCompact, onOpenThemes)
                ThemedHudCircleButton(Icons.Default.Search, "搜索", palette.textPrimary, isCompact, onToggleSearch)
                if (!isCompact || themeId != LauncherThemeId.KYOTO_GALLERY) {
                    ThemedHudCircleButton(Icons.Default.SdStorage, "目录", palette.secondaryAccent, isCompact, onOpenBrowser)
                }
                ThemedHudCircleButton(Icons.Default.Settings, "设置", palette.textSecondary, isCompact, onOpenSettings)
            }
        }

        if (themeId == LauncherThemeId.KYOTO_GALLERY) {
            Spacer(Modifier.height(4.dp))
            HorizontalDivider(thickness = 1.dp, color = palette.borderSubtle)
        }
    }
}

@Composable
private fun ShoulderCap(text: String, palette: LauncherPalette, onClick: () -> Unit) {
    Text(
        text = text,
        color = palette.keycapText,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(palette.keycapBg)
            .border(0.8.dp, palette.keycapBorder, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 2.dp)
    )
}

/**
 * K4 (MINI_DECK) dedicated full-height narrow Left Hardware Mode Rail.
 */
@Composable
internal fun MiniDeckLeftRail(
    activeTab: LibraryFilterTab,
    isCompact: Boolean,
    onSelectTab: (LibraryFilterTab) -> Unit,
    onCycleTab: (Int) -> Unit,
    onOpenThemes: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val railListState = rememberLazyListState()
    LaunchedEffect(activeTab) {
        val idx = LibraryFilterTab.entries.indexOf(activeTab).coerceAtLeast(0)
        railListState.animateScrollToItem(idx)
    }
    Column(
        modifier = Modifier
            .width(if (isCompact) 48.dp else 68.dp)
            .fillMaxHeight()
            .background(palette.bgElevated)
            .padding(vertical = 4.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            "L1 ▲",
            color = palette.textSecondary,
            fontSize = 8.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(palette.bgSubtle)
                .clickable { onCycleTab(-1) }
                .padding(vertical = 3.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )

        LazyColumn(
            state = railListState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(LibraryFilterTab.entries) { t ->
                val isSel = t == activeTab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isSel) palette.primary else palette.bgSubtle.copy(alpha = 0.5f))
                        .border(
                            0.8.dp,
                            if (isSel) palette.primary else Color.Transparent,
                            RoundedCornerShape(4.dp)
                        )
                        .clickable { onSelectTab(t) }
                        .padding(vertical = if (isCompact) 5.dp else 7.dp, horizontal = 2.dp)
                ) {
                    Icon(
                        imageVector = tabIcon(t),
                        contentDescription = t.shortLabel,
                        tint = if (isSel) palette.onPrimary else palette.textSecondary,
                        modifier = Modifier.size(if (isCompact) 14.dp else 16.dp)
                    )
                    Text(
                        text = t.shortLabel,
                        color = if (isSel) palette.onPrimary else palette.textSecondary,
                        fontSize = if (isCompact) 9.sp else 10.sp,
                        fontWeight = if (isSel) FontWeight.Black else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Icon(
                Icons.Default.Palette,
                contentDescription = "主题",
                tint = palette.primary,
                modifier = Modifier.size(16.dp).clickable(onClick = onOpenThemes)
            )
            Icon(
                Icons.Default.Search,
                contentDescription = "搜索",
                tint = palette.textSecondary,
                modifier = Modifier.size(16.dp).clickable(onClick = onOpenSearch)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Icon(
                Icons.Default.SdStorage,
                contentDescription = "目录",
                tint = palette.secondaryAccent,
                modifier = Modifier.size(16.dp).clickable(onClick = onOpenBrowser)
            )
            Icon(
                Icons.Default.Settings,
                contentDescription = "设置",
                tint = palette.textSecondary,
                modifier = Modifier.size(16.dp).clickable(onClick = onOpenSettings)
            )
        }
        Text(
            "R1 ▼",
            color = palette.textSecondary,
            fontSize = 8.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(palette.bgSubtle)
                .clickable { onCycleTab(1) }
                .padding(vertical = 3.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
internal fun ThemedBreadcrumbBar(
    tab: LibraryFilterTab,
    enteredHall: MuseumHallCard,
    gameCount: Int,
    isCompact: Boolean,
    onExitHall: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
            .background(palette.bgElevated)
            .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(palette.chipRadiusDp.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                "‹ 返回${tab.shortLabel} (B)",
                color = palette.onPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
                    .background(palette.primary)
                    .clickable(onClick = onExitHall)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            )
            Text(
                enteredHall.title,
                color = palette.textPrimary,
                fontSize = if (isCompact) 11.sp else 13.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            "${gameCount} 作",
            color = palette.textSecondary,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
internal fun ThemedFooterBar(
    inHallHub: Boolean,
    activeGame: AggregatedGame?,
    activeEnteredHall: MuseumHallCard?,
    hallCount: Int,
    gameCount: Int,
    isCompact: Boolean,
    hasAnalogSticks: Boolean
) {
    val themeId = LocalLauncherThemeId.current
    val palette = LocalLauncherPalette.current

    Column(modifier = Modifier.fillMaxWidth()) {
        if (themeId == LauncherThemeId.KYOTO_GALLERY) {
            HorizontalDivider(thickness = 1.dp, color = palette.borderSubtle)
            Spacer(Modifier.height(3.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 6.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (inHallHub) {
                    item { KeycapLegend("A", "进馆") }
                    if (themeId == LauncherThemeId.GBA_OS_LIST) {
                        item { KeycapLegend("↑↓", "选馆") }
                    } else {
                        item { KeycapLegend("方向", "选馆") }
                    }
                    item { KeycapLegend("L1/R1", "分类") }
                    item { KeycapLegend("START", "主题/设置") }
                } else {
                    item { KeycapLegend("A", "启动") }
                    if (activeGame?.isMultiVersion == true) {
                        item { KeycapLegend("X", "换版(${activeGame.versionCount})") }
                    } else {
                        item { KeycapLegend("X", "收藏") }
                    }
                    item { KeycapLegend("Y", "档案") }
                    if (activeEnteredHall != null) {
                        item { KeycapLegend("B", "回展馆") }
                    } else if (themeId == LauncherThemeId.GBA_OS_LIST) {
                        item { KeycapLegend("↑↓", "选作") }
                    } else {
                        item { KeycapLegend("←→", "翻页") }
                    }
                    if (!isCompact) {
                        item { KeycapLegend("L2/R2", "切视图") }
                    }
                    if (!isCompact) {
                        item { KeycapLegend(if (hasAnalogSticks) "右摇杆" else "SEL+方向", "转3D") }
                    }
                    item { KeycapLegend("START", "主题/设置") }
                }
            }
            Text(
                if (inHallHub) "${hallCount} 馆" else "${gameCount} 款",
                color = palette.secondaryAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

// =====================================================================
// LAYER 1 HALL HUB — ADAPTS ALL 5 THEMES FOR KPA 960x640 AND 16:9 WIDE
// =====================================================================

@Composable
internal fun ThemedHallHubView(
    halls: List<MuseumHallCard>,
    selectedIndex: Int,
    focusedHall: MuseumHallCard,
    packRev: Int,
    isCompact: Boolean,
    vm: LauncherViewModel,
    onSelectHall: (Int) -> Unit,
    onEnterHall: (MuseumHallCard) -> Unit
) {
    val themeId = LocalLauncherThemeId.current
    when (themeId) {
        LauncherThemeId.POCKET_CAROUSEL -> {
            CarouselHallHubView(
                halls, selectedIndex, focusedHall, packRev, isCompact, vm,
                onSelectHall, onEnterHall
            )
        }
        LauncherThemeId.GBA_OS_LIST -> {
            GbaOsListHallHubView(
                halls, selectedIndex, focusedHall, packRev, isCompact, vm,
                onSelectHall, onEnterHall
            )
        }
        else -> {
            SplitHallHubView(
                halls, selectedIndex, focusedHall, packRev, isCompact, vm,
                onSelectHall, onEnterHall
            )
        }
    }
}

@Composable
private fun SplitHallHubView(
    halls: List<MuseumHallCard>,
    selectedIndex: Int,
    focusedHall: MuseumHallCard,
    packRev: Int,
    isCompact: Boolean,
    vm: LauncherViewModel,
    onSelectHall: (Int) -> Unit,
    onEnterHall: (MuseumHallCard) -> Unit
) {
    val themeId = LocalLauncherThemeId.current
    val palette = LocalLauncherPalette.current
    val gridState = rememberLazyGridState()
    LaunchedEffect(selectedIndex) {
        if (selectedIndex in halls.indices) {
            gridState.animateScrollToItem(selectedIndex)
        }
    }
    val cols = if (isCompact) 2 else 3

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 14.dp)
    ) {
        // Left: Curated Museum Exhibit Showcase + Hall Action Card
        Column(
            modifier = Modifier
                .weight(if (isCompact) 0.45f else 0.40f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(
                        when (themeId) {
                            LauncherThemeId.POCKET_STAGE -> Modifier
                                .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                                .background(palette.bgElevated.copy(alpha = 0.72f))
                                .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(palette.cardRadiusDp.dp))
                            LauncherThemeId.KYOTO_GALLERY -> Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.bgElevated)
                                .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(4.dp))
                            else -> Modifier.themedSurfaceContainer(palette, bg = Color(0xFF0E1117), border = palette.borderSubtle)
                        }
                    )
            ) {
                if (themeId == LauncherThemeId.MINI_DECK) {
                    CrosshairReticleOverlay(palette.primary)
                }
                HallHeroShowcase(
                    hall = focusedHall,
                    vm = vm,
                    packRev = packRev,
                    isCompact = isCompact,
                    modifier = Modifier.fillMaxSize()
                )
                Text(
                    focusedHall.badgeLabel,
                    color = palette.onPrimary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
                        .background(palette.primary)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .themedSurfaceContainer(palette, bg = palette.bgElevated, border = palette.borderSubtle)
                    .padding(if (isCompact) 8.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        focusedHall.title,
                        color = palette.textPrimary,
                        fontSize = if (isCompact) 14.sp else 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = palette.displayFont,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${focusedHall.count} 作",
                        color = palette.secondaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                if (!isCompact && focusedHall.previewGames.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        focusedHall.previewGames.take(3).forEach { pg ->
                            val bmp = rememberAsyncGameCover(pg, packRev, vm)
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(palette.bgSubtle)
                            ) {
                                if (bmp != null) {
                                    Image(bmp.asImageBitmap(), pg.displayTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                            }
                        }
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isCompact) 30.dp else 36.dp)
                        .themedPrimaryCta(palette)
                        .clickable { onEnterHall(focusedHall) }
                ) {
                    Text(
                        if (focusedHall.count > 0) "▶ 进入展馆 (A)" else "暂无藏品",
                        color = palette.onCta,
                        fontSize = if (isCompact) 11.sp else 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (themeId == LauncherThemeId.KYOTO_GALLERY) {
            Box(Modifier.width(1.dp).fillMaxHeight().background(palette.borderSubtle))
        }

        // Right: Refined Museum Category Grid
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(cols),
            modifier = Modifier.weight(if (isCompact) 0.55f else 0.60f).fillMaxHeight(),
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 7.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 7.dp else 10.dp)
        ) {
            itemsIndexed(halls, key = { _, h -> h.id }) { idx, hall ->
                val isSel = idx == selectedIndex
                val scale by animateFloatAsState(if (isSel) 1.03f else 1.0f, label = "hallScale")
                Column(
                    modifier = Modifier
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .themedSurfaceContainer(
                            palette,
                            bg = if (isSel) palette.primary.copy(alpha = 0.14f) else palette.bgElevated,
                            border = if (isSel) palette.borderFocus else palette.borderSubtle,
                            borderWidth = if (isSel) 2.dp else 0.8.dp
                        )
                        .clickable { if (isSel) onEnterHall(hall) else onSelectHall(idx) }
                        .padding(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape((palette.cardRadiusDp - 2).coerceAtLeast(2).dp))
                    ) {
                        HallCardThumbnail(
                            hall = hall,
                            vm = vm,
                            packRev = packRev,
                            isSelected = isSel,
                            compact = false,
                            modifier = Modifier.fillMaxSize()
                        )
                        Text(
                            "${hall.count}",
                            color = palette.onPrimary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.primary)
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        hall.title,
                        color = if (isSel) palette.textPrimary else palette.textSecondary,
                        fontSize = if (isCompact) 11.sp else 12.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CarouselHallHubView(
    halls: List<MuseumHallCard>,
    selectedIndex: Int,
    focusedHall: MuseumHallCard,
    packRev: Int,
    isCompact: Boolean,
    vm: LauncherViewModel,
    onSelectHall: (Int) -> Unit,
    onEnterHall: (MuseumHallCard) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val heroSize = minOf(maxHeight * 0.90f, if (isCompact) 168.dp else 216.dp)
            val sideSize = heroSize * 0.72f
            val farSize = heroSize * 0.56f

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 14.dp)
            ) {
                listOf(-2, -1, 0, 1, 2).forEach { offset ->
                    val targetIdx = selectedIndex + offset
                    if (targetIdx !in halls.indices) {
                        Spacer(Modifier.width(if (abs(offset) == 1) sideSize else farSize))
                    } else {
                        val h = halls[targetIdx]
                        if (offset == 0) {
                            Box(
                                modifier = Modifier
                                    .size(heroSize)
                                    .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                                    .background(if (palette.isLight) palette.bgElevated else Color(0xFF0A0F1A))
                                    .border(2.5.dp, palette.borderFocus, RoundedCornerShape(palette.cardRadiusDp.dp))
                                    .clickable { onEnterHall(h) }
                            ) {
                                HallHeroShowcase(
                                    hall = h,
                                    vm = vm,
                                    packRev = packRev,
                                    isCompact = isCompact,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Text(
                                    h.badgeLabel,
                                    color = Color(0xFF0A0D14),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(palette.secondaryAccent)
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        } else {
                            val sz = if (abs(offset) == 1) sideSize else farSize
                            Box(
                                modifier = Modifier
                                    .size(sz)
                                    .graphicsLayer { alpha = if (abs(offset) == 1) 0.88f else 0.50f }
                                    .clip(RoundedCornerShape((palette.cardRadiusDp - 2).dp))
                                    .background(palette.bgElevated)
                                    .border(1.dp, palette.borderSubtle, RoundedCornerShape((palette.cardRadiusDp - 2).dp))
                                    .clickable { onSelectHall(targetIdx) }
                            ) {
                                HallCardThumbnail(
                                    hall = h,
                                    vm = vm,
                                    packRev = packRev,
                                    isSelected = false,
                                    compact = false,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom unified bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                .background(palette.bgElevated)
                .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(palette.cardRadiusDp.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    focusedHall.title,
                    color = palette.textPrimary,
                    fontSize = if (isCompact) 16.sp else 20.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${focusedHall.subtitle} · 共 ${focusedHall.count} 款藏品",
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(if (isCompact) 34.dp else 38.dp)
                    .themedPrimaryCta(palette)
                    .clickable { onEnterHall(focusedHall) }
                    .padding(horizontal = 16.dp)
            ) {
                Text("▶ 进入展馆 (A)", color = palette.onCta, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun GbaOsListHallHubView(
    halls: List<MuseumHallCard>,
    selectedIndex: Int,
    focusedHall: MuseumHallCard,
    packRev: Int,
    isCompact: Boolean,
    vm: LauncherViewModel,
    onSelectHall: (Int) -> Unit,
    onEnterHall: (MuseumHallCard) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        if (selectedIndex in halls.indices) {
            listState.animateScrollToItem((selectedIndex - 2).coerceAtLeast(0))
        }
    }

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp)
    ) {
        // Left: Fast 6-row D-Pad hall list
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(0.46f)
                .fillMaxHeight()
                .themedSurfaceContainer(palette, bg = palette.bgElevated, border = palette.borderSubtle)
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            itemsIndexed(halls, key = { _, h -> h.id }) { idx, hall ->
                val isSel = idx == selectedIndex
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isCompact) 36.dp else 42.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isSel) palette.primary else Color.Transparent)
                        .clickable { if (isSel) onEnterHall(hall) else onSelectHall(idx) }
                        .padding(horizontal = 6.dp)
                ) {
                    if (isSel) {
                        Text("▶", color = palette.onPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (palette.isLight) palette.bgSubtle else Color(0xFF0A0E1B))
                    ) {
                        HallCardThumbnail(
                            hall = hall,
                            vm = vm,
                            packRev = packRev,
                            isSelected = isSel,
                            compact = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Text(
                        hall.title,
                        color = if (isSel) palette.onPrimary else palette.textPrimary,
                        fontSize = if (isCompact) 12.sp else 13.sp,
                        fontWeight = if (isSel) FontWeight.Black else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${hall.count}",
                        color = if (isSel) palette.onPrimary else palette.textMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        // Right: Museum Artwork Exhibit + Enter button
        Column(
            modifier = Modifier.weight(0.54f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .themedSurfaceContainer(
                        palette,
                        bg = if (palette.isLight) palette.bgElevated else Color(0xFF090F20),
                        border = palette.borderSubtle
                    )
            ) {
                HallHeroShowcase(
                    hall = focusedHall,
                    vm = vm,
                    packRev = packRev,
                    isCompact = isCompact,
                    modifier = Modifier.fillMaxSize()
                )
                Text(
                    "${focusedHall.badgeLabel} · ${focusedHall.subtitle}",
                    color = palette.secondaryAccent,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .background(if (palette.isLight) palette.bgCanvas.copy(alpha = 0.88f) else Color(0xBB090F20), RoundedCornerShape(3.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCompact) 36.dp else 40.dp)
                    .themedPrimaryCta(palette, radiusDp = 4)
                    .clickable { onEnterHall(focusedHall) }
            ) {
                Text(
                    "▶ 进入《${focusedHall.title}》 (${focusedHall.count} 作) [A]",
                    color = palette.onCta,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// =====================================================================
// LAYER 2 STAGE — 5 DISTINCT KPA-NATIVE GAME STAGE IMPLEMENTATIONS
// =====================================================================

@Composable
internal fun K1PocketStageView(
    games: List<AggregatedGame>,
    selectedIndex: Int,
    activeGame: AggregatedGame,
    artworkBundle: RomArtworkBundle?,
    shellSpec: CartridgeShellSpec,
    packRev: Int,
    previewAudio: Boolean,
    videoPlaybackActive: Boolean,
    onTogglePreviewAudio: () -> Unit,
    stickVelX: Float,
    stickVelY: Float,
    show3DCanvas: Boolean,
    isCompact: Boolean,
    hasAnalogSticks: Boolean,
    vm: LauncherViewModel,
    onSelect: (Int) -> Unit,
    onLaunch: (UserRomEntry) -> Unit,
    onOpenVersions: (AggregatedGame) -> Unit,
    onDetail: (AggregatedGame) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val activeRom = activeGame.activeRom
    val award = activeGame.famitsuAward
    val studio = activeGame.resolvedStudio
    val cheatCount by produceState(0, activeRom.romId, packRev) {
        value = vm.loadCheatCountAsync(activeRom)
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 8.dp)
    ) {
        // Middle open stage over full-bleed gameplay backdrop
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Borderless floating 3D retail box + cart
            Box(
                modifier = Modifier
                    .weight(if (isCompact) 0.45f else 0.47f)
                    .fillMaxHeight()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.radialGradient(listOf(palette.primary.copy(alpha = 0.24f), Color.Transparent)))
                )
                if (show3DCanvas && artworkBundle != null) {
                    Gba3DShowcase(
                        coverBitmap = artworkBundle.frontCover,
                        backBitmap = artworkBundle.backCover,
                        spineBitmap = artworkBundle.spine,
                        labelBitmap = artworkBundle.cartLabel,
                        shellSpec = shellSpec,
                        stickVelX = stickVelX,
                        stickVelY = stickVelY,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Text(
                    if (hasAnalogSticks) "右摇杆微调视角" else "拖/双击 3D复位",
                    color = palette.textSecondary,
                    fontSize = 9.sp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x78101426))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            // Right: Bold readable handheld dossier + coral CTA (no cramped video sub-box!)
            Column(
                modifier = Modifier
                    .weight(if (isCompact) 0.55f else 0.53f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (award != null) {
                        FamitsuMedalBadge(award = award, compact = isCompact)
                    } else {
                        BadgeTag(activeGame.activeEdition.badgeLabel, editionBadgeColor(activeGame.activeEdition))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x88191F38))
                            .clickable(onClick = onTogglePreviewAudio)
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Icon(
                            if (previewAudio) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "预览音",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(if (previewAudio) "BGM" else "静音", color = palette.textSecondary, fontSize = 9.sp)
                    }
                }

                Spacer(Modifier.height(if (isCompact) 4.dp else 7.dp))
                Text(
                    text = activeGame.displayTitle,
                    color = palette.textPrimary,
                    fontSize = if (isCompact) 19.sp else 25.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudioEmblemBadge(studio = studio, size = if (isCompact) 18.dp else 21.dp)
                    Text(
                        text = listOfNotNull(
                            studio.displayName,
                            activeGame.releaseYear.takeIf { it.isNotBlank() },
                            activeGame.resolvedGenre.label,
                            if (cheatCount > 0) "$cheatCount 作弊" else null
                        ).joinToString(" · "),
                        color = palette.textSecondary,
                        fontSize = if (isCompact) 10.sp else 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (activeGame.isMultiVersion) {
                    Spacer(Modifier.height(if (isCompact) 5.dp else 8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(activeGame.versions.take(4)) { ver ->
                            val isCurr = ver.rom.romId == activeRom.romId
                            Text(
                                text = if (isCurr) "● ${ver.edition.badgeLabel}" else ver.edition.badgeLabel,
                                color = if (isCurr) palette.onPrimary else palette.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = if (isCurr) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isCurr) palette.primary else Color(0xAA191F38))
                                    .border(0.8.dp, if (isCurr) palette.borderFocus else palette.borderSubtle, RoundedCornerShape(10.dp))
                                    .clickable { vm.selectVersionForGroup(activeGame, ver.rom) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(if (isCompact) 7.dp else 12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(if (isCompact) 36.dp else 42.dp)
                            .themedPrimaryCta(palette)
                            .clickable { onLaunch(activeRom) }
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = palette.onCta, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("启动游戏 (A)", color = palette.onCta, fontSize = if (isCompact) 12.sp else 13.sp, fontWeight = FontWeight.Bold)
                    }
                    if (activeGame.isMultiVersion) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .height(if (isCompact) 36.dp else 42.dp)
                                .clip(RoundedCornerShape(palette.buttonRadiusDp.dp))
                                .background(Color(0xCC191F38))
                                .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(palette.buttonRadiusDp.dp))
                                .clickable { onOpenVersions(activeGame) }
                                .padding(horizontal = 10.dp)
                        ) {
                            Text("版本(X)", color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .height(if (isCompact) 36.dp else 42.dp)
                            .clip(RoundedCornerShape(palette.buttonRadiusDp.dp))
                            .background(Color(0xCC191F38))
                            .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(palette.buttonRadiusDp.dp))
                            .clickable { onDetail(activeGame) }
                            .padding(horizontal = 10.dp)
                    ) {
                        Text(if (cheatCount > 0) "档案·${cheatCount}(Y)" else "档案(Y)", color = palette.textPrimary, fontSize = 11.sp)
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(if (isCompact) 36.dp else 42.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC191F38))
                            .border(0.8.dp, if (activeGame.isFavorite) palette.ctaBg else palette.borderSubtle, CircleShape)
                            .clickable { vm.toggleFavorite(activeGame) }
                    ) {
                        Icon(
                            if (activeGame.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "收藏",
                            tint = if (activeGame.isFavorite) Color(0xFFFF6B71) else palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Chunky 5-Card Bottom Dock on KPA, expanding smoothly on wider displays
        K1ChunkyCartridgeDock(games, selectedIndex, packRev, isCompact, vm, onSelect, onLaunch)
    }
}

@Composable
private fun K1ChunkyCartridgeDock(
    games: List<AggregatedGame>,
    selectedIndex: Int,
    packRev: Int,
    isCompact: Boolean,
    vm: LauncherViewModel,
    onSelect: (Int) -> Unit,
    onLaunch: (UserRomEntry) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val rowState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        rowState.animateScrollToItem((selectedIndex - 2).coerceAtLeast(0))
    }
    val tileSize = if (isCompact) 58.dp else 72.dp
    LazyRow(
        state = rowState,
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 12.dp),
        contentPadding = PaddingValues(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(tileSize + 14.dp)
    ) {
        itemsIndexed(games, key = { _, g -> g.groupKey }) { idx, item ->
            val isSel = idx == selectedIndex
            val bmp = rememberAsyncGameCover(item, packRev, vm)
            val aw = item.famitsuAward
            Box(
                modifier = Modifier
                    .offset(y = if (isSel) (-4).dp else 0.dp)
                    .size(if (isSel) tileSize + 6.dp else tileSize)
                    .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                    .background(palette.bgElevated)
                    .border(
                        if (isSel) 2.5.dp else 0.8.dp,
                        if (isSel) palette.borderFocus else palette.borderSubtle,
                        RoundedCornerShape(palette.cardRadiusDp.dp)
                    )
                    .clickable { if (isSel) onLaunch(item.activeRom) else onSelect(idx) }
            ) {
                if (bmp != null) {
                    Image(bmp.asImageBitmap(), item.displayTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                if (aw != null) {
                    FamitsuDotBadge(award = aw, modifier = Modifier.align(Alignment.TopEnd).padding(3.dp))
                }
            }
        }
    }
}

@Composable
internal fun K2KyotoGalleryView(
    games: List<AggregatedGame>,
    selectedIndex: Int,
    activeGame: AggregatedGame,
    artworkBundle: RomArtworkBundle?,
    shellSpec: CartridgeShellSpec,
    packRev: Int,
    previewAudio: Boolean,
    videoPlaybackActive: Boolean,
    onTogglePreviewAudio: () -> Unit,
    stickVelX: Float,
    stickVelY: Float,
    show3DCanvas: Boolean,
    isCompact: Boolean,
    hasAnalogSticks: Boolean,
    vm: LauncherViewModel,
    onSelect: (Int) -> Unit,
    onLaunch: (UserRomEntry) -> Unit,
    onOpenVersions: (AggregatedGame) -> Unit,
    onDetail: (AggregatedGame) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val activeRom = activeGame.activeRom
    val award = activeGame.famitsuAward
    val studio = activeGame.resolvedStudio
    val cheatCount by produceState(0, activeRom.romId, packRev) {
        value = vm.loadCheatCountAsync(activeRom)
    }

    // NO bottom thumbnail strip -> full 82% vertical height for KPA 3:2!
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 16.dp)
    ) {
        // Left: Studio Vitrine + Museum Placard
        Column(
            modifier = Modifier
                .weight(0.47f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                .background(palette.bgElevated)
                .padding(if (isCompact) 6.dp else 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (show3DCanvas && artworkBundle != null) {
                    Gba3DShowcase(
                        coverBitmap = artworkBundle.frontCover,
                        backBitmap = artworkBundle.backCover,
                        spineBitmap = artworkBundle.spine,
                        labelBitmap = artworkBundle.cartLabel,
                        shellSpec = shellSpec,
                        stickVelX = stickVelX,
                        stickVelY = stickVelY,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    listOfNotNull(
                        activeRom.serial.takeIf { it.isNotBlank() },
                        activeGame.releaseYear.takeIf { it.isNotBlank() },
                        if (isCompact) "4×" else null
                    ).joinToString(" · ").ifBlank { "SPECIMEN ${selectedIndex + 1}" },
                    color = palette.textMuted,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    StudioEmblemBadge(studio = studio, size = 16.dp)
                    Text(
                        studio.displayName,
                        color = palette.textSecondary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }
            }
        }

        Box(Modifier.width(1.dp).fillMaxHeight().background(palette.borderSubtle))

        // Right: Editorial title + Gold Stamp + Crisp 3:2 Preview + Rectangular Controls
        Column(
            modifier = Modifier.weight(0.53f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    activeGame.displayTitle,
                    color = palette.textPrimary,
                    fontSize = if (isCompact) 17.sp else 22.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = palette.displayFont,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (award != null) {
                    Text(
                        "${award.tier.shortLabel} ${award.score}/40",
                        color = palette.secondaryAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .border(1.dp, palette.secondaryAccent, RoundedCornerShape(3.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            if (!isCompact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("类型 ${activeGame.resolvedGenre.label}", color = palette.textSecondary, fontSize = 11.sp)
                    Text("版本 ${activeGame.versionCount} 语种", color = palette.textSecondary, fontSize = 11.sp)
                    Text("金手指 $cheatCount 项", color = palette.textSecondary, fontSize = 11.sp)
                }
            }

            // Native 3:2 large gameplay window
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(palette.cardRadiusDp.dp))
            ) {
                if (artworkBundle != null) {
                    GameVideoOrSnapPreview(
                        videoUri = activeRom.videoUri,
                        externalVideoGameId = activeGame.artworkRom.pmGameId,
                        packRevision = packRev,
                        snapBitmap = artworkBundle.snap,
                        fallbackCover = artworkBundle.frontCover,
                        audioEnabled = previewAudio,
                        playbackActive = videoPlaybackActive,
                        onToggleAudio = onTogglePreviewAudio,
                        cornerRadius = palette.cardRadiusDp.dp,
                        showScrim = false,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (activeGame.isMultiVersion) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(palette.chipRadiusDp.dp))
                ) {
                    activeGame.versions.take(4).forEach { ver ->
                        val isCurr = ver.rom.romId == activeRom.romId
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .background(if (isCurr) palette.textPrimary else palette.bgCanvas)
                                .clickable { vm.selectVersionForGroup(activeGame, ver.rom) }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                ver.edition.badgeLabel,
                                color = if (isCurr) palette.bgCanvas else palette.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = if (isCurr) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(if (isCompact) 34.dp else 38.dp)
                        .themedPrimaryCta(palette)
                        .clickable { onLaunch(activeRom) }
                ) {
                    Text(
                        "开始游玩 A",
                        color = palette.onCta,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(if (isCompact) 34.dp else 38.dp)
                        .clip(RoundedCornerShape(palette.buttonRadiusDp.dp))
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(palette.buttonRadiusDp.dp))
                        .clickable { onDetail(activeGame) }
                        .padding(horizontal = 12.dp)
                ) {
                    Text("档案 Y", color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(if (isCompact) 34.dp else 38.dp)
                        .clip(RoundedCornerShape(palette.buttonRadiusDp.dp))
                        .border(1.dp, if (activeGame.isFavorite) palette.primary else palette.borderSubtle, RoundedCornerShape(palette.buttonRadiusDp.dp))
                        .clickable { vm.toggleFavorite(activeGame) }
                ) {
                    Icon(
                        if (activeGame.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "收藏",
                        tint = if (activeGame.isFavorite) palette.primary else palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun K3PocketCarouselView(
    games: List<AggregatedGame>,
    selectedIndex: Int,
    activeGame: AggregatedGame,
    artworkBundle: RomArtworkBundle?,
    shellSpec: CartridgeShellSpec,
    packRev: Int,
    previewAudio: Boolean,
    videoPlaybackActive: Boolean,
    onTogglePreviewAudio: () -> Unit,
    stickVelX: Float,
    stickVelY: Float,
    show3DCanvas: Boolean,
    isCompact: Boolean,
    hasAnalogSticks: Boolean,
    vm: LauncherViewModel,
    onSelect: (Int) -> Unit,
    onLaunch: (UserRomEntry) -> Unit,
    onOpenVersions: (AggregatedGame) -> Unit,
    onDetail: (AggregatedGame) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val activeRom = activeGame.activeRom
    val award = activeGame.famitsuAward
    val studio = activeGame.resolvedStudio
    val cheatCount by produceState(0, activeRom.romId, packRev) {
        value = vm.loadCheatCountAsync(activeRom)
    }
    var heroShowsVideo by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp)
    ) {
        // Giant Switch-inspired Horizontal Focus Carousel
        BoxWithConstraints(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val heroSize = minOf(maxHeight * 0.92f, if (isCompact) 172.dp else 230.dp)
            val sideSize = heroSize * 0.72f
            val farSize = heroSize * 0.56f

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 14.dp)
            ) {
                listOf(-2, -1, 0, 1, 2).forEach { offset ->
                    val targetIdx = selectedIndex + offset
                    if (targetIdx !in games.indices) {
                        Spacer(Modifier.width(if (abs(offset) == 1) sideSize else farSize))
                    } else {
                        val item = games[targetIdx]
                        if (offset == 0) {
                            Box(
                                modifier = Modifier
                                    .size(heroSize)
                                    .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                                    .background(Color(0xFF0A0E17))
                                    .border(2.5.dp, palette.borderFocus, RoundedCornerShape(palette.cardRadiusDp.dp))
                            ) {
                                if (heroShowsVideo && artworkBundle != null) {
                                    GameVideoOrSnapPreview(
                                        videoUri = activeRom.videoUri,
                                        externalVideoGameId = activeGame.artworkRom.pmGameId,
                                        packRevision = packRev,
                                        snapBitmap = artworkBundle.snap,
                                        fallbackCover = artworkBundle.frontCover,
                                        audioEnabled = previewAudio,
                                        playbackActive = videoPlaybackActive,
                                        onToggleAudio = onTogglePreviewAudio,
                                        cornerRadius = palette.cardRadiusDp.dp,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else if (show3DCanvas && artworkBundle != null) {
                                    Gba3DShowcase(
                                        coverBitmap = artworkBundle.frontCover,
                                        backBitmap = artworkBundle.backCover,
                                        spineBitmap = artworkBundle.spine,
                                        labelBitmap = artworkBundle.cartLabel,
                                        shellSpec = shellSpec,
                                        stickVelX = stickVelX,
                                        stickVelY = stickVelY,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                if (award != null) {
                                    FamitsuDotBadge(
                                        award = award,
                                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xCC0D121D))
                                        .border(0.8.dp, palette.borderFocus.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                        .clickable { heroShowsVideo = !heroShowsVideo }
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Icon(Icons.Default.ViewInAr, contentDescription = null, tint = palette.primary, modifier = Modifier.size(11.dp))
                                    Text(
                                        if (heroShowsVideo) "切回3D" else "切实机",
                                        color = palette.textPrimary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            val bmp = rememberAsyncGameCover(item, packRev, vm)
                            val sz = if (abs(offset) == 1) sideSize else farSize
                            Box(
                                modifier = Modifier
                                    .size(sz)
                                    .graphicsLayer { alpha = if (abs(offset) == 1) 0.86f else 0.45f }
                                    .clip(RoundedCornerShape((palette.cardRadiusDp - 2).dp))
                                    .background(palette.bgElevated)
                                    .border(1.dp, palette.borderSubtle, RoundedCornerShape((palette.cardRadiusDp - 2).dp))
                                    .clickable { onSelect(targetIdx) }
                            ) {
                                if (bmp != null) {
                                    Image(bmp.asImageBitmap(), item.displayTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                            }
                        }
                    }
                }
            }
        }

        // Full-Width Focus Action Deck
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                .background(palette.bgElevated)
                .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(palette.cardRadiusDp.dp))
                .padding(horizontal = if (isCompact) 10.dp else 14.dp, vertical = if (isCompact) 7.dp else 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    activeGame.displayTitle,
                    color = palette.textPrimary,
                    fontSize = if (isCompact) 17.sp else 21.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOfNotNull(
                        if (activeGame.isMultiVersion) "${activeGame.activeEdition.badgeLabel}(1/${activeGame.versionCount})" else activeGame.activeEdition.badgeLabel,
                        studio.displayName,
                        activeGame.releaseYear.takeIf { it.isNotBlank() },
                        if (cheatCount > 0) "${cheatCount}作弊" else null
                    ).joinToString(" · "),
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(if (isCompact) 34.dp else 38.dp)
                        .themedPrimaryCta(palette)
                        .clickable { onLaunch(activeRom) }
                        .padding(horizontal = if (isCompact) 12.dp else 16.dp)
                ) {
                    Text("▶ 启动 (A)", color = palette.onCta, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (activeGame.isMultiVersion) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(if (isCompact) 34.dp else 38.dp)
                            .clip(RoundedCornerShape(palette.buttonRadiusDp.dp))
                            .background(palette.bgSubtle)
                            .clickable { onOpenVersions(activeGame) }
                            .padding(horizontal = 10.dp)
                    ) {
                        Text("换版 (X)", color = palette.textPrimary, fontSize = 11.sp)
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(if (isCompact) 34.dp else 38.dp)
                        .clip(RoundedCornerShape(palette.buttonRadiusDp.dp))
                        .background(palette.bgSubtle)
                        .clickable { onDetail(activeGame) }
                        .padding(horizontal = 10.dp)
                ) {
                    Text("档案 (Y)", color = palette.textPrimary, fontSize = 11.sp)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(if (isCompact) 34.dp else 38.dp)
                        .clip(CircleShape)
                        .background(palette.bgSubtle)
                        .clickable { vm.toggleFavorite(activeGame) }
                ) {
                    Icon(
                        if (activeGame.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "收藏",
                        tint = if (activeGame.isFavorite) Color(0xFFFF4D6D) else palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun MiniDeckTelemetryBar(
    titleLabel: String,
    profile: DeviceProfile,
    mode: LauncherViewMode,
    onCycleViewMode: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(palette.bgElevated)
            .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(palette.primary))
            Text(
                titleLabel,
                color = palette.textPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "${if (profile.isKonkrPocketAdvance) "4× " else ""}${profile.screenWidthPx}×${profile.screenHeightPx}",
                color = palette.textMuted,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                mode.label.take(4),
                color = palette.onPrimary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(palette.primary)
                    .clickable(onClick = onCycleViewMode)
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
internal fun K4MiniDeckStageView(
    games: List<AggregatedGame>,
    selectedIndex: Int,
    activeGame: AggregatedGame,
    artworkBundle: RomArtworkBundle?,
    shellSpec: CartridgeShellSpec,
    packRev: Int,
    previewAudio: Boolean,
    videoPlaybackActive: Boolean,
    onTogglePreviewAudio: () -> Unit,
    stickVelX: Float,
    stickVelY: Float,
    show3DCanvas: Boolean,
    isCompact: Boolean,
    hasAnalogSticks: Boolean,
    profile: DeviceProfile,
    tab: LibraryFilterTab,
    enteredHall: MuseumHallCard?,
    mode: LauncherViewMode,
    onCycleViewMode: () -> Unit,
    vm: LauncherViewModel,
    onSelect: (Int) -> Unit,
    onLaunch: (UserRomEntry) -> Unit,
    onOpenVersions: (AggregatedGame) -> Unit,
    onDetail: (AggregatedGame) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val activeRom = activeGame.activeRom
    val award = activeGame.famitsuAward

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 6.dp)
    ) {
        MiniDeckTelemetryBar(
            titleLabel = "${enteredHall?.title ?: tab.shortLabel} · ${selectedIndex + 1}/${games.size.coerceAtLeast(1)}",
            profile = profile,
            mode = mode,
            onCycleViewMode = onCycleViewMode
        )

        // Dual-Bay Stage
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp)
        ) {
            // Left: Precision Crosshair 3D Inspection Bay
            Box(
                modifier = Modifier
                    .weight(0.46f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF0E1014))
                    .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(4.dp))
            ) {
                CrosshairReticleOverlay(palette.primary)
                if (show3DCanvas && artworkBundle != null) {
                    Gba3DShowcase(
                        coverBitmap = artworkBundle.frontCover,
                        backBitmap = artworkBundle.backCover,
                        spineBitmap = artworkBundle.spine,
                        labelBitmap = artworkBundle.cartLabel,
                        shellSpec = shellSpec,
                        stickVelX = stickVelX,
                        stickVelY = stickVelY,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Text(
                    "${activeRom.serial.ifBlank { "GBA-3D" }} · ${if (hasAnalogSticks) "R-STICK" else "拖/双击"}",
                    color = palette.textSecondary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .background(Color(0xAA0E1014), RoundedCornerShape(3.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }

            // Right: Compact Header + Live 3:2 Monitor
            Column(
                modifier = Modifier.weight(0.54f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.bgElevated)
                        .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        activeGame.displayTitle,
                        color = palette.textPrimary,
                        fontSize = if (isCompact) 14.sp else 17.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(4.dp))
                    if (award != null) {
                        Text(
                            "${award.score}/40",
                            color = palette.secondaryAccent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .border(0.8.dp, palette.secondaryAccent, RoundedCornerShape(3.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        if (activeGame.isMultiVersion) "${activeGame.activeEdition.badgeLabel} 1/${activeGame.versionCount}" else activeGame.activeEdition.badgeLabel,
                        color = palette.onPrimary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(palette.textPrimary)
                            .clickable { if (activeGame.isMultiVersion) onOpenVersions(activeGame) }
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(4.dp))
                ) {
                    if (artworkBundle != null) {
                        GameVideoOrSnapPreview(
                            videoUri = activeRom.videoUri,
                            externalVideoGameId = activeGame.artworkRom.pmGameId,
                            packRevision = packRev,
                            snapBitmap = artworkBundle.snap,
                            fallbackCover = artworkBundle.frontCover,
                            audioEnabled = previewAudio,
                            playbackActive = videoPlaybackActive,
                            onToggleAudio = onTogglePreviewAudio,
                            cornerRadius = 4.dp,
                            badgeTextOverride = "LIVE 60FPS",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // Bottom Tactile Launch Bar: 3 crisp neighbor covers + safety-orange trigger
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCompact) 48.dp else 56.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(-1, 0, 1).forEach { off ->
                    val idx = selectedIndex + off
                    if (idx in games.indices) {
                        val g = games[idx]
                        val isCur = off == 0
                        val bmp = rememberAsyncGameCover(g, packRev, vm)
                        Box(
                            modifier = Modifier
                                .size(if (isCompact) 44.dp else 52.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.bgElevated)
                                .border(if (isCur) 2.dp else 0.8.dp, if (isCur) palette.primary else palette.borderSubtle, RoundedCornerShape(4.dp))
                                .clickable { if (isCur) onLaunch(g.activeRom) else onSelect(idx) }
                        ) {
                            if (bmp != null) {
                                Image(bmp.asImageBitmap(), g.displayTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        }
                    } else {
                        Box(Modifier.size(if (isCompact) 44.dp else 52.dp).background(palette.bgElevated.copy(alpha = 0.4f), RoundedCornerShape(4.dp)))
                    }
                }
            }

            if (activeGame.isMultiVersion) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.bgElevated)
                        .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(4.dp))
                        .clickable { onOpenVersions(activeGame) }
                        .padding(horizontal = 9.dp)
                ) {
                    Text("[X] 版本", color = palette.textPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.bgElevated)
                    .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(4.dp))
                    .clickable { onDetail(activeGame) }
                    .padding(horizontal = 9.dp)
            ) {
                Text("[Y] 档案", color = palette.textPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .themedPrimaryCta(palette, radiusDp = 4)
                    .clickable { onLaunch(activeRom) }
            ) {
                Text("[ A ] 启动卡带", color = palette.onCta, fontSize = if (isCompact) 12.sp else 13.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
private fun CrosshairReticleOverlay(accent: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val gridCol = Color(0x14FFFFFF)
        val step = 28.dp.toPx()
        var x = step
        while (x < w) {
            drawLine(gridCol, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
            x += step
        }
        var y = step
        while (y < h) {
            drawLine(gridCol, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            y += step
        }
        val b = 10.dp.toPx()
        val m = 6.dp.toPx()
        drawLine(accent.copy(alpha = 0.7f), Offset(m, m), Offset(m + b, m), strokeWidth = 2f)
        drawLine(accent.copy(alpha = 0.7f), Offset(m, m), Offset(m, m + b), strokeWidth = 2f)
        drawLine(accent.copy(alpha = 0.7f), Offset(w - m, m), Offset(w - m - b, m), strokeWidth = 2f)
        drawLine(accent.copy(alpha = 0.7f), Offset(w - m, m), Offset(w - m, m + b), strokeWidth = 2f)
        drawLine(accent.copy(alpha = 0.7f), Offset(m, h - m), Offset(m + b, h - m), strokeWidth = 2f)
        drawLine(accent.copy(alpha = 0.7f), Offset(m, h - m), Offset(m, h - m - b), strokeWidth = 2f)
        drawLine(accent.copy(alpha = 0.7f), Offset(w - m, h - m), Offset(w - m - b, h - m), strokeWidth = 2f)
        drawLine(accent.copy(alpha = 0.7f), Offset(w - m, h - m), Offset(w - m, h - m - b), strokeWidth = 2f)
    }
}

@Composable
internal fun K5GbaOsListStageView(
    games: List<AggregatedGame>,
    selectedIndex: Int,
    activeGame: AggregatedGame,
    artworkBundle: RomArtworkBundle?,
    shellSpec: CartridgeShellSpec,
    packRev: Int,
    previewAudio: Boolean,
    videoPlaybackActive: Boolean,
    onTogglePreviewAudio: () -> Unit,
    stickVelX: Float,
    stickVelY: Float,
    show3DCanvas: Boolean,
    isCompact: Boolean,
    hasAnalogSticks: Boolean,
    vm: LauncherViewModel,
    onSelect: (Int) -> Unit,
    onLaunch: (UserRomEntry) -> Unit,
    onOpenVersions: (AggregatedGame) -> Unit,
    onDetail: (AggregatedGame) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val activeRom = activeGame.activeRom
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        if (selectedIndex in games.indices) {
            listState.animateScrollToItem((selectedIndex - 2).coerceAtLeast(0))
        }
    }
    val cheatCount by produceState(0, activeRom.romId, packRev) {
        value = vm.loadCheatCountAsync(activeRom)
    }
    var rightPaneShows3D by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 7.dp else 12.dp)
    ) {
        // Left: Crisp 6-Row Fast D-Pad Game List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(0.46f)
                .fillMaxHeight()
                .themedSurfaceContainer(palette, bg = palette.bgElevated, border = palette.borderSubtle)
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            itemsIndexed(games, key = { _, g -> g.groupKey }) { idx, item ->
                val isSel = idx == selectedIndex
                val bmp = rememberAsyncGameCover(item, packRev, vm)
                val aw = item.famitsuAward
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isCompact) 36.dp else 44.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isSel) palette.primary else Color.Transparent)
                        .clickable { if (isSel) onLaunch(item.activeRom) else onSelect(idx) }
                        .padding(horizontal = 5.dp)
                ) {
                    if (isSel) {
                        Text("▶", color = palette.onPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                    Box(
                        modifier = Modifier
                            .size(if (isCompact) 24.dp else 30.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF0A0E1B))
                    ) {
                        if (bmp != null) {
                            Image(bmp.asImageBitmap(), item.displayTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            item.displayTitle,
                            color = if (isSel) palette.onPrimary else palette.textPrimary,
                            fontSize = if (isCompact) 11.sp else 12.sp,
                            fontWeight = if (isSel) FontWeight.Black else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = listOfNotNull(
                            aw?.let { "${it.tier.shortLabel}${it.score}" },
                            if (item.isMultiVersion) "${item.versionCount}版" else item.activeEdition.badgeLabel
                        ).joinToString(" · ")
                        Text(
                            meta,
                            color = if (isSel) palette.onPrimary.copy(alpha = 0.85f) else palette.textMuted,
                            fontSize = 9.sp,
                            maxLines = 1
                        )
                    }
                    Text(
                        item.resolvedGenre.name.take(3),
                        color = if (isSel) palette.onPrimary else palette.textSecondary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .border(0.6.dp, if (isSel) palette.onPrimary.copy(alpha = 0.4f) else palette.borderSubtle, RoundedCornerShape(3.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }

        // Right: Unified Native 3:2 Monitor & 3D Showcase + JRPG Command Row
        Column(
            modifier = Modifier.weight(0.54f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .themedSurfaceContainer(palette, bg = Color(0xFF0A1022), border = palette.borderSubtle)
                    .padding(5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // GBA Screen Bezel Header with clean 1-tap toggle between 3:2 Live Video & 3D Box Showcase
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        activeGame.displayTitle,
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(4.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(palette.bgSubtle)
                            .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(3.dp))
                    ) {
                        Text(
                            "实机",
                            color = if (!rightPaneShows3D) palette.onPrimary else palette.textSecondary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(if (!rightPaneShows3D) palette.primary else Color.Transparent)
                                .clickable { rightPaneShows3D = false }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        Text(
                            "3D盒",
                            color = if (rightPaneShows3D) palette.onPrimary else palette.textSecondary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(if (rightPaneShows3D) palette.primary else Color.Transparent)
                                .clickable { rightPaneShows3D = true }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (rightPaneShows3D) {
                        if (show3DCanvas && artworkBundle != null) {
                            Gba3DShowcase(
                                coverBitmap = artworkBundle.frontCover,
                                backBitmap = artworkBundle.backCover,
                                spineBitmap = artworkBundle.spine,
                                labelBitmap = artworkBundle.cartLabel,
                                shellSpec = shellSpec,
                                stickVelX = stickVelX,
                                stickVelY = stickVelY,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else if (artworkBundle != null) {
                        GameVideoOrSnapPreview(
                            videoUri = activeRom.videoUri,
                            externalVideoGameId = activeGame.artworkRom.pmGameId,
                            packRevision = packRev,
                            snapBitmap = artworkBundle.snap,
                            fallbackCover = artworkBundle.frontCover,
                            audioEnabled = previewAudio,
                            playbackActive = videoPlaybackActive,
                            onToggleAudio = onTogglePreviewAudio,
                            cornerRadius = 4.dp,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Mini clickable corner cover badge to flip straight to 3D showcase
                        Image(
                            bitmap = artworkBundle.frontCover.asImageBitmap(),
                            contentDescription = "切 3D",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp)
                                .size(if (isCompact) 36.dp else 44.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .border(1.5.dp, palette.primary, RoundedCornerShape(4.dp))
                                .clickable { rightPaneShows3D = true }
                        )
                    }
                }
            }

            // JRPG Command Action Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCompact) 36.dp else 40.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .themedPrimaryCta(palette, radiusDp = 4)
                        .clickable { onLaunch(activeRom) }
                ) {
                    Text("▶ 启动 [A]", color = palette.onCta, fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxHeight()
                        .themedSurfaceContainer(palette, bg = palette.bgElevated, border = palette.borderSubtle, radiusDp = 4)
                        .clickable {
                            if (activeGame.isMultiVersion) onOpenVersions(activeGame) else vm.toggleFavorite(activeGame)
                        }
                        .padding(horizontal = 8.dp)
                ) {
                    Text(
                        if (activeGame.isMultiVersion) "${activeGame.activeEdition.badgeLabel} [X]" else if (activeGame.isFavorite) "已藏 [X]" else "收藏 [X]",
                        color = palette.textPrimary,
                        fontSize = 10.sp
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxHeight()
                        .themedSurfaceContainer(palette, bg = palette.bgElevated, border = palette.borderSubtle, radiusDp = 4)
                        .clickable { onDetail(activeGame) }
                        .padding(horizontal = 8.dp)
                ) {
                    Text(
                        if (cheatCount > 0) "图鉴·$cheatCount [Y]" else "图鉴 [Y]",
                        color = palette.textPrimary,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}
