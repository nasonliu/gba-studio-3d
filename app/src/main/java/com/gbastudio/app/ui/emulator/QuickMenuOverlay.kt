package com.gbastudio.app.ui.emulator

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.gbastudio.app.GbaStudioApp
import com.gbastudio.app.cheats.CheatToggleItem
import com.gbastudio.app.data.UserRomEntry
import com.gbastudio.app.engine.ColorCorrectionMode
import com.gbastudio.app.engine.GbaCoreType
import com.gbastudio.app.engine.ScalingMode
import com.gbastudio.app.engine.ShaderCatalog
import com.gbastudio.app.engine.ShaderPreviewGenerator
import com.gbastudio.app.engine.ViewportRect
import com.gbastudio.app.input.GamepadMapper
import com.gbastudio.app.input.HotkeyAction
import com.gbastudio.app.ui.launcher.SelectChip

@Composable
fun QuickMenuOverlay(
    rom: UserRomEntry,
    viewportRect: ViewportRect,
    currentSlot: Int,
    shaderId: Int,
    colorCorrectionId: Int,
    interframeBlend: Float,
    bezelId: Int,
    scalingMode: ScalingMode,
    coreType: GbaCoreType,
    autoApplyCheats: Boolean,
    keepSramOnLoad: Boolean,
    runAheadFrames: Int,
    rtcOffsetHours: Int,
    solarSensorLevel: Int,
    isKonkrPocketAdvance: Boolean,
    activeSection: Int,
    menuCursor: Int,
    menuRefreshTick: Int,
    onSectionChanged: (Int) -> Unit,
    onResume: () -> Unit,
    onSelectSlot: (Int) -> Unit,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onShaderChanged: (Int, Int, Float) -> Unit,
    onBezelChanged: (Int) -> Unit,
    onScalingModeChanged: (ScalingMode) -> Unit,
    onAutoApplyCheatsChanged: (Boolean) -> Unit,
    onKeepSramChanged: (Boolean) -> Unit,
    onRunAheadChanged: (Int) -> Unit,
    onRtcOffsetChanged: (Int) -> Unit,
    onSolarLevelChanged: (Int) -> Unit,
    onCheatsUpdated: () -> Unit,
    onSwitchCore: (GbaCoreType) -> Unit,
    onResetGame: () -> Unit,
    onExitGame: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as GbaStudioApp

    val slots = remember(rom.romId, menuRefreshTick) { app.saveManager.listSlots(rom.romId, includeAuto = true) }
    val deck = remember(rom.romId, menuRefreshTick) { app.cheatManager.loadCheatDeck(rom) }
    val flatCheats = remember(deck) { deck.customCheats + deck.builtInGroups.flatMap { it.second } }

    var newCheatDesc by remember { mutableStateOf("") }
    var newCheatCode by remember { mutableStateOf("") }

    val chtPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val txt = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            if (!txt.isNullOrBlank()) {
                app.cheatManager.importChtContent(rom.romId, txt)
                onCheatsUpdated()
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth <= 620.dp
        val drawerRatio = if (isCompact) 0.72f else 0.58f

        // Tap outside right preview area resumes
        Box(modifier = Modifier.fillMaxSize().clickable(onClick = onResume))

        Column(
            modifier = Modifier
                .fillMaxWidth(drawerRatio)
                .fillMaxHeight()
                .background(Color(0xE00B101D))
                .border(1.dp, Color(0x5538BDF8))
                .clickable(enabled = false) {}
                .padding(if (isCompact) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        rom.displayTitle,
                        color = Color.White,
                        fontSize = if (isCompact) 13.sp else 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(viewportRect.summaryLabel, color = Color(0xFF7DD3FC), fontSize = if (isCompact) 10.sp else 11.sp)
                }
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C4DFF)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(if (isCompact) 30.dp else 34.dp)
                ) { Text("继续 (B)", fontSize = if (isCompact) 11.sp else 12.sp) }
            }

            // Section pills (L1/R1)
            val tabs = listOf("存读档", "滤镜 Shader", "点对点与遮罩", "金手指(${deck.enabledCount})", "核心与增强")
            val tabScroll = rememberLazyListState()
            LaunchedEffect(activeSection) { tabScroll.animateScrollToItem(activeSection) }
            LazyRow(state = tabScroll, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(tabs.indices.toList()) { idx ->
                    SelectChip(tabs[idx], activeSection == idx) { onSectionChanged(idx) }
                }
            }

            // Section body
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (activeSection) {
                    0 -> {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = { onSaveSlot(currentSlot) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.weight(1f).height(if (isCompact) 30.dp else 36.dp)
                                ) { Text("存[槽${currentSlot + 1}](A)", fontSize = 11.sp) }
                                OutlinedButton(
                                    onClick = { onLoadSlot(currentSlot) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.weight(1f).height(if (isCompact) 30.dp else 36.dp)
                                ) { Text("读[槽${currentSlot + 1}](X)", fontSize = 11.sp, color = Color.White) }
                                OutlinedButton(
                                    onClick = onResetGame,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(if (isCompact) 30.dp else 36.dp)
                                ) { Text("重启", fontSize = 11.sp, color = Color.White) }
                                OutlinedButton(
                                    onClick = onExitGame,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(if (isCompact) 30.dp else 36.dp)
                                ) { Text("退出", fontSize = 11.sp, color = Color(0xFFFCA5A5)) }
                            }

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(if (isCompact) 2 else 3),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(slots) { slot ->
                                    val isCur = slot.slot == currentSlot
                                    Column(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isCur) Color(0x337C4DFF) else Color(0xFF151C2C))
                                            .border(if (isCur) 2.dp else 1.dp, if (isCur) Color(0xFF38BDF8) else Color(0x22FFFFFF), RoundedCornerShape(8.dp))
                                            .clickable { if (slot.slot >= 0) onSelectSlot(slot.slot) }
                                            .padding(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(4.dp)).background(Color.Black),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (slot.thumbnail != null) {
                                                Image(bitmap = slot.thumbnail.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                            } else {
                                                Text("空槽", color = Color(0xFF64748B), fontSize = 10.sp)
                                            }
                                        }
                                        Text(slot.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Text(slot.formattedTime, color = Color(0xFF94A3B8), fontSize = 9.sp, maxLines = 1)
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 3.dp)) {
                                            if (slot.slot >= 0) {
                                                Text(
                                                    "存",
                                                    color = Color(0xFFA7F3D0),
                                                    fontSize = 10.sp,
                                                    modifier = Modifier
                                                        .background(Color(0x3310B981), RoundedCornerShape(4.dp))
                                                        .clickable { onSaveSlot(slot.slot) }
                                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (slot.exists) {
                                                Text(
                                                    "读",
                                                    color = Color(0xFF7DD3FC),
                                                    fontSize = 10.sp,
                                                    modifier = Modifier
                                                        .background(Color(0x3338BDF8), RoundedCornerShape(4.dp))
                                                        .clickable { onLoadSlot(slot.slot) }
                                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        val listState = rememberLazyListState()
                        LaunchedEffect(menuCursor) {
                            listState.animateScrollToItem(menuCursor.coerceIn(0, ShaderCatalog.shaders.lastIndex))
                        }
                        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                Text("↑↓ 切换滤镜右侧即时预览 · ←→ 切换色彩还原", color = Color(0xFF94A3B8), fontSize = 10.sp)
                            }
                            itemsIndexed(ShaderCatalog.shaders) { idx, s ->
                                val isSel = s.id == shaderId
                                val isFocused = idx == menuCursor
                                val prevBmp = remember(s.id) { ShaderPreviewGenerator.getPreview(s.id) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSel) Color(0x447C4DFF) else Color(0xFF151C2C))
                                        .border(if (isFocused) 2.dp else 1.dp, if (isFocused) Color(0xFFFBBF24) else if (isSel) Color(0xFF38BDF8) else Color(0x22FFFFFF), RoundedCornerShape(8.dp))
                                        .clickable { onShaderChanged(s.id, colorCorrectionId, interframeBlend) }
                                        .padding(if (isCompact) 7.dp else 9.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(
                                        bitmap = prevBmp.asImageBitmap(),
                                        contentDescription = s.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(if (isCompact) 58.dp else 68.dp)
                                            .height(if (isCompact) 35.dp else 41.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(s.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(s.description, color = Color(0xFF94A3B8), fontSize = 10.sp, maxLines = 2)
                                    }
                                    Text(s.category, color = Color(0xFF7DD3FC), fontSize = 9.sp)
                                }
                            }
                            item {
                                Text("GBA 色彩还原矩阵 (←→ 切换)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                    items(ColorCorrectionMode.entries) { c ->
                                        SelectChip(c.label, colorCorrectionId == c.id) {
                                            onShaderChanged(shaderId, c.id, interframeBlend)
                                        }
                                    }
                                }
                            }
                            item {
                                Text("LCD 残影混合: ${(interframeBlend * 100).toInt()}%", color = Color.White, fontSize = 11.sp)
                                Slider(
                                    value = interframeBlend,
                                    onValueChange = { onShaderChanged(shaderId, colorCorrectionId, it) },
                                    valueRange = 0f..0.6f
                                )
                            }
                        }
                    }

                    2 -> {
                        val listState = rememberLazyListState()
                        LaunchedEffect(menuCursor) {
                            listState.animateScrollToItem(menuCursor.coerceIn(0, ShaderCatalog.bezels.lastIndex))
                        }
                        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0x3338BDF8))
                                        .padding(8.dp)
                                ) {
                                    Text("当前视口：${viewportRect.summaryLabel}", color = Color(0xFFE0F2FE), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (isKonkrPocketAdvance || (viewportRect.surfaceWidth == 960 && viewportRect.surfaceHeight == 640)) {
                                item {
                                    Text("KONKR Pocket Advance 一键点对点模式 (←→ 快速切换)", color = Color(0xFFFBBF24), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                        SelectChip("KPA 4× 满屏 (960×640)", scalingMode == ScalingMode.AUTO_INTEGER) {
                                            onScalingModeChanged(ScalingMode.AUTO_INTEGER)
                                        }
                                        SelectChip("KPA 3× 带框 (720×480)", scalingMode == ScalingMode.MANUAL_3X) {
                                            onScalingModeChanged(ScalingMode.MANUAL_3X)
                                        }
                                    }
                                }
                            }
                            item {
                                Text("全部缩放策略", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                    items(ScalingMode.entries) { m ->
                                        SelectChip(m.label, scalingMode == m) { onScalingModeChanged(m) }
                                    }
                                }
                            }
                            item {
                                Text("遮罩边框（↑↓ 移动右侧实时预览；4×满屏时自动跳过边框省电）", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            itemsIndexed(ShaderCatalog.bezels) { idx, b ->
                                val isSel = b.id == bezelId
                                val isFocused = idx == menuCursor
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSel) Color(0x447C4DFF) else Color(0xFF151C2C))
                                        .border(if (isFocused) 2.dp else 1.dp, if (isFocused) Color(0xFFFBBF24) else if (isSel) Color(0xFF38BDF8) else Color(0x22FFFFFF), RoundedCornerShape(8.dp))
                                        .clickable { onBezelChanged(b.id) }
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(b.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text(b.description, color = Color(0xFF94A3B8), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }

                    3 -> {
                        val cheatListState = rememberLazyListState()
                        LaunchedEffect(menuCursor) {
                            if (flatCheats.isNotEmpty()) {
                                cheatListState.animateScrollToItem(menuCursor.coerceIn(0, flatCheats.lastIndex))
                            }
                        }
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(checked = autoApplyCheats, onCheckedChange = onAutoApplyCheatsChanged)
                                    Spacer(Modifier.width(6.dp))
                                    Text("自动应用 (↑↓选/A开关)", color = Color.White, fontSize = 11.sp)
                                }
                                OutlinedButton(onClick = { chtPicker.launch(arrayOf("*/*")) }) {
                                    Text("导入 .cht", fontSize = 10.sp)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newCheatDesc,
                                    onValueChange = { newCheatDesc = it },
                                    label = { Text("名称", fontSize = 10.sp) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                                    modifier = Modifier.weight(0.35f)
                                )
                                OutlinedTextField(
                                    value = newCheatCode,
                                    onValueChange = { newCheatCode = it },
                                    label = { Text("代码(支持 02xxxxxx:yy)", fontSize = 10.sp) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                                    modifier = Modifier.weight(0.45f)
                                )
                                Button(onClick = {
                                    if (app.cheatManager.addManualCheat(rom.romId, newCheatDesc, newCheatCode)) {
                                        newCheatDesc = ""
                                        newCheatCode = ""
                                        onCheatsUpdated()
                                    }
                                }) { Text("加", fontSize = 11.sp) }
                            }

                            LazyColumn(state = cheatListState, modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                itemsIndexed(flatCheats, key = { _, c -> c.key }) { idx, item ->
                                    QuickCheatRow(
                                        item = item,
                                        focused = idx == menuCursor,
                                        onToggle = {
                                            app.cheatManager.setCheatEnabled(rom.romId, item, !item.enabled)
                                            onCheatsUpdated()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    4 -> {
                        LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                Text("Run-Ahead 低延迟与卡带增强", color = Color(0xFFFBBF24), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("读即时档保留电池存档 (SRAM 保护)", color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                    Switch(checked = keepSramOnLoad, onCheckedChange = onKeepSramChanged)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("Run-Ahead 降延迟（防爆音单实例预执行）", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                    items(listOf(0 to "关闭", 1 to "1 帧 (推荐)", 2 to "2 帧")) { (f, lbl) ->
                                        SelectChip(lbl, runAheadFrames == f) { onRunAheadChanged(f) }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val sign = if (rtcOffsetHours > 0) "+$rtcOffsetHours" else "$rtcOffsetHours"
                                    Text("卡带 RTC 偏移: ${sign}h", color = Color.White, fontSize = 11.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        OutlinedButton(
                                            onClick = { onRtcOffsetChanged((rtcOffsetHours - 1).coerceIn(-12, 12)) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) { Text("-1h", fontSize = 10.sp) }
                                        OutlinedButton(
                                            onClick = { onRtcOffsetChanged(0) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) { Text("归零", fontSize = 10.sp) }
                                        OutlinedButton(
                                            onClick = { onRtcOffsetChanged((rtcOffsetHours + 1).coerceIn(-12, 12)) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) { Text("+1h", fontSize = 10.sp) }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("太阳能亮度 (《我们的太阳》): $solarSensorLevel / 10", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                                Slider(
                                    value = solarSensorLevel.toFloat(),
                                    onValueChange = { onSolarLevelChanged(it.toInt().coerceIn(0, 10)) },
                                    valueRange = 0f..10f,
                                    steps = 9
                                )
                            }
                            item {
                                Text("切换核心 (↑↓选择 · A确认切换并重加载)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    GbaCoreType.entries.forEachIndexed { idx, c ->
                                        val focused = idx == menuCursor
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (c == coreType) Color(0x447C4DFF) else Color(0xFF151C2C))
                                                .border(if (focused) 2.dp else 1.dp, if (focused) Color(0xFFFBBF24) else Color(0x22FFFFFF), RoundedCornerShape(8.dp))
                                                .clickable { onSwitchCore(c) }
                                                .padding(8.dp)
                                        ) {
                                            Text(c.displayName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            if (app.prefs.kpaDirectHotkeysEnabled) {
                                item {
                                    Text("KPA 单键直达热键", color = Color(0xFFA7F3D0), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    val defDirect = com.gbastudio.app.input.HotkeyManager.defaultKpaDirectBindings()
                                    HotkeyAction.entries.forEach { act ->
                                        val tok = app.prefs.getDirectHotkeyBinding(act.key, defDirect[act].orEmpty())
                                        if (tok.isNotBlank()) {
                                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(act.label, color = Color.White, fontSize = 11.sp)
                                                Text(GamepadMapper.formatTokenDisplay(tok), color = Color(0xFFA7F3D0), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                val mod = app.prefs.hotkeyModifier
                                Text("传统组合热键", color = Color(0xFF7DD3FC), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                HotkeyAction.entries.forEach { act ->
                                    val trig = app.prefs.getHotkeyBinding(act.key, act.defaultTrigger)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(act.label, color = Color.White, fontSize = 11.sp)
                                        Text("$mod + $trig", color = Color(0xFFFBBF24), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom controller hint in Quick Menu
            Text(
                "L1/R1 切页 · ↑↓ 选行(滤镜实时预览) · ←→ 切槽/4×与3× · A 确认 · B/RC 关闭",
                color = Color(0xFF94A3B8),
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickCheatRow(
    item: CheatToggleItem,
    focused: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (item.enabled) Color(0x337C4DFF) else Color(0xFF151C2C))
            .border(if (focused) 1.5.dp else 0.5.dp, if (focused) Color(0xFFFBBF24) else Color(0x22FFFFFF), RoundedCornerShape(6.dp))
            .clickable(onClick = onToggle)
            .padding(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = item.enabled,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(checkedColor = Color(0xFF7C4DFF))
        )
        Column {
            Text(item.desc, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${item.cheatType} · ${item.code}", color = Color(0xFF94A3B8), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
