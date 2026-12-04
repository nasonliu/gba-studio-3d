package com.gbastudio.app.ui.launcher

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gbastudio.app.GbaStudioApp
import com.gbastudio.app.cheats.CheatToggleItem
import com.gbastudio.app.data.AggregatedGame
import com.gbastudio.app.data.RomEditionKind
import com.gbastudio.app.data.UserRomEntry
import com.gbastudio.app.engine.GbaCoreType
import com.gbastudio.app.engine.ShaderCatalog
import com.gbastudio.app.ui.components.FamitsuMedalBadge
import com.gbastudio.app.ui.components.GenreIconBadge
import com.gbastudio.app.ui.components.MuseumTheme
import com.gbastudio.app.ui.components.StudioEmblemBadge
import com.gbastudio.app.ui.components.tierPalette
import com.gbastudio.app.ui.theme.LocalLauncherPalette

@Composable
fun GameDetailDialog(
    game: AggregatedGame,
    onDismiss: () -> Unit,
    onLaunch: (rom: UserRomEntry, loadSlot: Int?) -> Unit,
    onSelectVersion: (UserRomEntry) -> Unit,
    onToggleFavorite: (AggregatedGame) -> Unit,
    onRomUpdated: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as GbaStudioApp
    val rom = game.activeRom

    var selectedTab by remember { mutableIntStateOf(0) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    val deck = remember(rom.romId, refreshTrigger) { app.cheatManager.loadCheatDeck(rom) }
    val slots = remember(rom.romId, refreshTrigger) { app.saveManager.listSlots(rom.romId, includeAuto = true) }
    val coverBmp = remember(game.artworkRom.romId) {
        app.mediaPack.loadCoverBitmapForRom(game.artworkRom)
    }
    val award = game.famitsuAward
    val genre = game.resolvedGenre
    val studio = game.resolvedStudio

    var coreOverride by remember(rom.romId) { mutableStateOf(rom.coreOverride) }
    var shaderOverride by remember(rom.romId) { mutableStateOf(rom.shaderOverride) }
    var bezelOverride by remember(rom.romId) { mutableStateOf(rom.bezelOverride) }
    var patchUri by remember(rom.romId) { mutableStateOf(rom.patchUri) }
    var autoCheats by remember { mutableStateOf(app.prefs.autoApplyCheats) }

    var newCheatDesc by remember { mutableStateOf("") }
    var newCheatCode by remember { mutableStateOf("") }

    val patchPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            patchUri = uri.toString()
            app.userDb.updateOverrides(rom.romId, coreOverride, shaderOverride, bezelOverride, patchUri)
            onRomUpdated()
        }
    }

    val chtPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val text = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            if (!text.isNullOrBlank()) {
                app.cheatManager.importChtContent(rom.romId, text)
                refreshTrigger++
            }
        }
    }

    val palette = LocalLauncherPalette.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints {
            val isCompact = maxWidth <= 620.dp
            Row(
                modifier = Modifier
                    .fillMaxWidth(if (isCompact) 0.96f else 0.92f)
                    .fillMaxHeight(if (isCompact) 0.94f else 0.88f)
                    .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                    .background(palette.bgDialog)
                    .border(1.dp, palette.borderFocus.copy(alpha = 0.55f), RoundedCornerShape(palette.cardRadiusDp.dp))
                    .padding(if (isCompact) 12.dp else 18.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 12.dp else 18.dp)
            ) {
                // Left summary column
                Column(
                    modifier = Modifier.width(if (isCompact) 142.dp else 240.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(
                        bitmap = coverBmp.asImageBitmap(),
                        contentDescription = game.displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                    )
                    Text(
                        text = game.displayTitle,
                        color = palette.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (game.isMultiVersion) {
                        Text(
                            text = "${game.versionCount} 个收录版本 · 当前：${game.activeEdition.fullLabel}",
                            color = palette.primary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (rom.englishTitle.isNotBlank() && rom.englishTitle != game.displayTitle) {
                        Text(
                            text = rom.englishTitle,
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StudioEmblemBadge(studio = studio, size = 18.dp)
                        GenreIconBadge(genre = genre, size = 18.dp)
                        if (award != null) {
                            FamitsuMedalBadge(award = award, compact = true)
                        }
                    }
                    Text(
                        text = listOfNotNull(
                            rom.serial.takeIf { it.isNotBlank() },
                            game.resolvedSeries.takeIf { it.isNotBlank() },
                            game.releaseYear.takeIf { it.isNotBlank() },
                            genre.label,
                            studio.displayName
                        ).joinToString(" · "),
                        color = palette.textSecondary,
                        fontSize = 11.sp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onLaunch(rom, null) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.ctaBg),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = palette.onCta)
                        Spacer(Modifier.width(6.dp))
                        Text("启动 (${game.activeEdition.badgeLabel})", color = palette.onCta, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onToggleFavorite(game) },
                        modifier = Modifier.fillMaxWidth().height(36.dp)
                    ) {
                        Icon(
                            imageVector = if (game.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = null,
                            tint = if (game.isFavorite) Color(0xFFFF4D6D) else palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (game.isFavorite) "已收入珍藏馆" else "加入珍藏馆", fontSize = 12.sp, color = palette.textPrimary)
                    }
                    val autoSlot = slots.firstOrNull { it.slot == -1 && it.exists }
                    if (autoSlot != null) {
                        OutlinedButton(
                            onClick = { onLaunch(rom, -1) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("继续自动存档 (${autoSlot.formattedTime})", fontSize = 12.sp, color = palette.primary)
                        }
                    }
                }
            }

            // Right detail tabs
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val tabTitles = listOf(
                        "概览与档案",
                        "金手指 (${deck.enabledCount}/${deck.totalCount})",
                        "核心 / 滤镜 / 补丁"
                    )
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = Color.Transparent,
                        contentColor = palette.primary,
                        modifier = Modifier.weight(1f)
                    ) {
                        tabTitles.forEachIndexed { idx, title ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                text = { Text(title, color = if (selectedTab == idx) palette.textPrimary else palette.textMuted, fontSize = 13.sp, maxLines = 1) }
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "关闭", tint = palette.textPrimary)
                    }
                }

                Spacer(Modifier.height(10.dp))

                when (selectedTab) {
                    0 -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (game.isMultiVersion) {
                                item {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                                            .background(palette.bgElevated)
                                            .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(palette.cardRadiusDp.dp))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            "收录版本切换 (${game.versionCount} 版 · 点击切换当前启动 ROM)",
                                            color = palette.primary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        game.versions.forEach { ver ->
                                            val isCurr = ver.rom.romId == rom.romId
                                            val edCol = when (ver.edition) {
                                                RomEditionKind.CHINESE -> Color(0xFF34D399)
                                                RomEditionKind.USA -> Color(0xFF38BDF8)
                                                RomEditionKind.JAPAN -> Color(0xFFF472B6)
                                                RomEditionKind.EUROPE -> Color(0xFFA78BFA)
                                                RomEditionKind.HACK -> Color(0xFFFBBF24)
                                                RomEditionKind.OTHER -> Color(0xFF94A3B8)
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
                                                    .background(if (isCurr) palette.primary.copy(alpha = 0.16f) else palette.bgSubtle)
                                                    .border(
                                                        1.dp,
                                                        if (isCurr) palette.borderFocus else palette.borderSubtle,
                                                        RoundedCornerShape(palette.chipRadiusDp.dp)
                                                    )
                                                    .clickable { onSelectVersion(ver.rom) }
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    ver.edition.badgeLabel,
                                                    color = Color(0xFF0A0D14),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .background(edCol, RoundedCornerShape(5.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(ver.rom.fileName, color = palette.textPrimary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(ver.versionTag, color = palette.textMuted, fontSize = 10.sp, maxLines = 1)
                                                }
                                                Text(
                                                    if (isCurr) "当前" else "切换",
                                                    color = if (isCurr) palette.primary else palette.textSecondary,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (award != null) {
                                item {
                                    val (_, cBot, _) = tierPalette(award.tier)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                                            .background(cBot.copy(alpha = 0.14f))
                                            .border(1.dp, cBot.copy(alpha = 0.55f), RoundedCornerShape(palette.cardRadiusDp.dp))
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        FamitsuMedalBadge(award = award)
                                        Text(award.note, color = palette.textPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                            item {
                                Text("匹配方式：${rom.matchSource} · CRC32: ${rom.crc32.ifBlank { "--" }}", color = palette.textMuted, fontSize = 12.sp)
                                if (rom.description.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(rom.description, color = palette.textSecondary, fontSize = 13.sp)
                                }
                            }
                            item {
                                Text("即时存档槽（点击直接读档启动）", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Spacer(Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(slots) { slot ->
                                        Column(
                                            modifier = Modifier
                                                .width(150.dp)
                                                .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
                                                .background(if (slot.exists) palette.bgElevated else palette.bgSubtle)
                                                .border(
                                                    1.dp,
                                                    if (slot.exists) palette.borderFocus else palette.borderSubtle,
                                                    RoundedCornerShape(palette.chipRadiusDp.dp)
                                                )
                                                .clickable(enabled = slot.exists) { onLaunch(rom, slot.slot) }
                                                .padding(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(1.5f)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color.Black),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (slot.thumbnail != null) {
                                                    Image(
                                                        bitmap = slot.thumbnail.asImageBitmap(),
                                                        contentDescription = null,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    Text("空槽", color = Color(0xFF94A3B8), fontSize = 11.sp)
                                                }
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(slot.label, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                            Text(slot.formattedTime, color = palette.textMuted, fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(checked = autoCheats, onCheckedChange = {
                                        autoCheats = it
                                        app.prefs.autoApplyCheats = it
                                    })
                                    Spacer(Modifier.width(8.dp))
                                    Text("启动/读档自动应用已勾选金手指（含主码）", color = palette.textPrimary, fontSize = 13.sp)
                                }
                                OutlinedButton(onClick = { chtPicker.launch(arrayOf("*/*")) }) {
                                    Text("导入 .cht", color = palette.primary, fontSize = 12.sp)
                                }
                            }

                            // Add custom cheat inline
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newCheatDesc,
                                    onValueChange = { newCheatDesc = it },
                                    label = { Text("名称", fontSize = 11.sp, color = palette.textSecondary) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = palette.textPrimary,
                                        unfocusedTextColor = palette.textPrimary,
                                        focusedBorderColor = palette.borderFocus,
                                        unfocusedBorderColor = palette.borderSubtle
                                    ),
                                    modifier = Modifier.weight(0.38f)
                                )
                                OutlinedTextField(
                                    value = newCheatCode,
                                    onValueChange = { newCheatCode = it },
                                    label = { Text("支持 CB/GS/VBA格式 02xxxxxx:yyyy", fontSize = 11.sp, color = palette.textSecondary) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = palette.textPrimary,
                                        unfocusedTextColor = palette.textPrimary,
                                        focusedBorderColor = palette.borderFocus,
                                        unfocusedBorderColor = palette.borderSubtle
                                    ),
                                    modifier = Modifier.weight(0.47f)
                                )
                                Button(
                                    onClick = {
                                        if (app.cheatManager.addManualCheat(rom.romId, newCheatDesc, newCheatCode)) {
                                            newCheatDesc = ""
                                            newCheatCode = ""
                                            refreshTrigger++
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.ctaBg)
                                ) {
                                    Text("添加", color = palette.onCta)
                                }
                            }

                            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (deck.customCheats.isNotEmpty()) {
                                    item { Text("自定义金手指", color = palette.secondaryAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                    items(deck.customCheats, key = { it.key }) { item ->
                                        CheatRowItem(
                                            item = item,
                                            onToggle = {
                                                app.cheatManager.setCheatEnabled(rom.romId, item, !item.enabled)
                                                refreshTrigger++
                                            },
                                            onDelete = item.customId?.let { cid ->
                                                {
                                                    app.cheatManager.deleteCustomCheat(cid)
                                                    refreshTrigger++
                                                }
                                            }
                                        )
                                    }
                                }
                                deck.builtInGroups.forEach { (grpTitle, items) ->
                                    item {
                                        Spacer(Modifier.height(4.dp))
                                        Text("内置库 · $grpTitle (${items.size})", color = palette.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    items(items, key = { it.key }) { item ->
                                        CheatRowItem(
                                            item = item,
                                            onToggle = {
                                                app.cheatManager.setCheatEnabled(rom.romId, item, !item.enabled)
                                                refreshTrigger++
                                            }
                                        )
                                    }
                                }
                                if (deck.totalCount == 0) {
                                    item {
                                        Text(
                                            "未在离线库找到该 ROM 的金手指，你可在上方手动输入或导入 .cht 文件。",
                                            color = palette.textMuted,
                                            fontSize = 13.sp,
                                            modifier = Modifier.padding(top = 12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                Text("专属模拟器核心覆盖", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        SelectChip("跟随全局", coreOverride == null) {
                                            coreOverride = null
                                            app.userDb.updateOverrides(rom.romId, null, shaderOverride, bezelOverride, patchUri)
                                            onRomUpdated()
                                        }
                                    }
                                    items(GbaCoreType.entries) { core ->
                                        SelectChip(core.displayName, coreOverride == core.id) {
                                            coreOverride = core.id
                                            app.userDb.updateOverrides(rom.romId, coreOverride, shaderOverride, bezelOverride, patchUri)
                                            onRomUpdated()
                                        }
                                    }
                                }
                            }

                            item {
                                HorizontalDivider(color = palette.borderSubtle)
                                Spacer(Modifier.height(6.dp))
                                Text("专属点对点滤镜 Shader", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        SelectChip("跟随全局", shaderOverride == null) {
                                            shaderOverride = null
                                            app.userDb.updateOverrides(rom.romId, coreOverride, null, bezelOverride, patchUri)
                                            onRomUpdated()
                                        }
                                    }
                                    items(ShaderCatalog.shaders) { s ->
                                        SelectChip(s.name, shaderOverride == s.id) {
                                            shaderOverride = s.id
                                            app.userDb.updateOverrides(rom.romId, coreOverride, s.id, bezelOverride, patchUri)
                                            onRomUpdated()
                                        }
                                    }
                                }
                            }

                            item {
                                HorizontalDivider(color = palette.borderSubtle)
                                Spacer(Modifier.height(6.dp))
                                Text("专属遮罩边框", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        SelectChip("跟随全局", bezelOverride == null) {
                                            bezelOverride = null
                                            app.userDb.updateOverrides(rom.romId, coreOverride, shaderOverride, null, patchUri)
                                            onRomUpdated()
                                        }
                                    }
                                    items(ShaderCatalog.bezels) { b ->
                                        SelectChip(b.name, bezelOverride == b.id) {
                                            bezelOverride = b.id
                                            app.userDb.updateOverrides(rom.romId, coreOverride, shaderOverride, b.id, patchUri)
                                            onRomUpdated()
                                        }
                                    }
                                }
                            }

                            item {
                                HorizontalDivider(color = palette.borderSubtle)
                                Spacer(Modifier.height(6.dp))
                                Text("运行时软打补丁（IPS / UPS / BPS）", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(onClick = { patchPicker.launch(arrayOf("*/*")) }) {
                                        Text(if (patchUri.isBlank()) "选择补丁文件" else "更换补丁文件", color = palette.primary)
                                    }
                                    if (patchUri.isNotBlank()) {
                                        Text("已挂载补丁", color = palette.secondaryAccent, fontSize = 12.sp)
                                        OutlinedButton(onClick = {
                                            patchUri = ""
                                            app.userDb.updateOverrides(rom.romId, coreOverride, shaderOverride, bezelOverride, "")
                                            onRomUpdated()
                                        }) { Text("清除", color = Color(0xFFDC2626)) }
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
}

@Composable
private fun CheatRowItem(
    item: CheatToggleItem,
    onToggle: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
            .background(if (item.enabled) palette.primary.copy(alpha = 0.16f) else palette.bgElevated)
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = item.enabled,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(checkedColor = palette.primary, checkmarkColor = palette.onPrimary)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (item.isMaster) {
                    Text(
                        text = "主码 M",
                        color = Color(0xFF1E1B4B),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(Color(0xFFFBBF24), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
                Text(item.desc, color = palette.textPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("${item.cheatType} · ${item.code}", color = palette.textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.Delete, contentDescription = "删除", tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun SelectChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(palette.chipRadiusDp.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) palette.primary else palette.bgSubtle)
            .border(1.dp, if (selected) palette.borderFocus else palette.borderSubtle, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = text,
            color = if (selected) palette.onPrimary else palette.textPrimary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}
