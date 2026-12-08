package com.gbastudio.app.ui.launcher

import android.net.Uri
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gbastudio.app.GbaStudioApp
import com.gbastudio.app.data.ExternalPackStatus
import com.gbastudio.app.data.Hd2dPreset
import com.gbastudio.app.data.LauncherViewMode
import com.gbastudio.app.data.StorageAccessHelper
import com.gbastudio.app.data.TouchOverlayMode
import com.gbastudio.app.ui.theme.LauncherThemeId
import com.gbastudio.app.ui.theme.LocalLauncherPalette
import com.gbastudio.app.ui.theme.paletteFor
import com.gbastudio.app.engine.ColorCorrectionMode
import com.gbastudio.app.engine.GbaCoreType
import com.gbastudio.app.engine.KpaProfileMode
import com.gbastudio.app.engine.ScalingMode
import com.gbastudio.app.engine.ShaderCatalog
import com.gbastudio.app.engine.ShaderPreviewGenerator
import com.gbastudio.app.input.GamepadMapper
import com.gbastudio.app.input.HotkeyAction
import com.gbastudio.app.input.HotkeyManager
import com.gbastudio.app.input.MotionTiltSolver
import com.gbastudio.app.ui.components.KeycapLegend
import com.gbastudio.app.ui.components.MuseumTheme
import java.io.File
import java.io.FileOutputStream

private enum class SettingsSection(val label: String, val icon: ImageVector) {
    THEME("界面主题", Icons.Default.Palette),
    STORAGE("存储媒体", Icons.Default.SdStorage),
    DISPLAY("画面滤镜", Icons.Default.Tune),
    CORE("核心增强", Icons.Default.Memory),
    CONTROLS("攻氪按键", Icons.Default.Gamepad)
}

private class SettingsRowController(
    val onConfirm: () -> Unit = {},
    val onStep: (Int) -> Unit = {},
    val onSecondary: () -> Unit = {}
)

@Composable
fun SettingsDialog(
    initialSectionIndex: Int = 0,
    activeTheme: LauncherThemeId = LauncherThemeId.POCKET_STAGE,
    onSelectTheme: (LauncherThemeId) -> Unit = {},
    activeViewMode: LauncherViewMode = LauncherViewMode.STAGE_3D,
    onSelectViewMode: (LauncherViewMode) -> Unit = {},
    packStatus: ExternalPackStatus,
    permissionRevision: Int,
    mergeVersions: Boolean,
    onToggleMergeVersions: (Boolean) -> Unit,
    onPickRomFolder: () -> Unit,
    onPickVideoFolder: () -> Unit,
    onRescan: () -> Unit,
    onAutoDetectDownloadPacks: () -> Unit,
    onPickExtPackFolder: () -> Unit,
    onPickExtPackFile: () -> Unit,
    onPickExtMultiSaf: () -> Unit,
    onPickExtImagesZip: () -> Unit,
    onPickExtVideoZip: () -> Unit,
    onPickExtCatalogOrCheats: () -> Unit,
    onClearExtPacks: () -> Unit,
    onDismiss: () -> Unit,
    onKpaProfileChanged: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as GbaStudioApp
    val prefs = app.prefs
    val palette = LocalLauncherPalette.current

    val hasAllFiles = remember(permissionRevision) { StorageAccessHelper.hasAllFilesPermission(context) }

    var activeTab by remember(initialSectionIndex) {
        mutableStateOf(SettingsSection.entries.getOrElse(initialSectionIndex) { SettingsSection.THEME })
    }
    var coreId by remember { mutableStateOf(prefs.defaultCoreId) }
    var shaderId by remember { mutableIntStateOf(prefs.defaultShaderId) }
    var bezelId by remember { mutableIntStateOf(prefs.defaultBezelId) }
    var scalingId by remember { mutableStateOf(prefs.scalingModeId) }
    var colorCorr by remember { mutableIntStateOf(prefs.colorCorrectionId) }
    var interframe by remember { mutableFloatStateOf(prefs.interframeBlend) }
    var autoCheats by remember { mutableStateOf(prefs.autoApplyCheats) }
    var autoSave by remember { mutableStateOf(prefs.autoSaveOnExit) }
    var skipBios by remember { mutableStateOf(prefs.skipBios) }
    var swapAB by remember { mutableStateOf(prefs.swapConfirmAB) }
    var touchMode by remember { mutableStateOf(prefs.touchOverlayMode) }
    var modifierKey by remember { mutableStateOf(prefs.hotkeyModifier) }
    var kpaModeId by remember { mutableStateOf(prefs.kpaProfileMode) }
    var kpaDirectEnabled by remember { mutableStateOf(prefs.kpaDirectHotkeysEnabled) }
    var turboXY by remember { mutableStateOf(prefs.turboXYEnabled) }
    var keepSramOnLoad by remember { mutableStateOf(prefs.keepSaveDataOnLoadState) }
    var runAhead by remember { mutableIntStateOf(prefs.runAheadFrames) }
    var rtcOffset by remember { mutableIntStateOf(prefs.rtcOffsetHours) }
    var solarLevel by remember { mutableIntStateOf(prefs.solarSensorLevel) }
    var hd2dEnabled by remember { mutableStateOf(prefs.hd2dEnabled) }
    var hd2dPresetId by remember { mutableStateOf(prefs.hd2dPresetId) }
    var gyroEnabled by remember { mutableStateOf(prefs.gyroEnabled) }
    var gyroSensitivity by remember { mutableFloatStateOf(prefs.gyroSensitivity) }
    var gyroInvertZ by remember { mutableStateOf(prefs.gyroInvertZ) }
    var rumbleEnabled by remember { mutableStateOf(prefs.rumbleEnabled) }
    var adaptiveHapticsEnabled by remember { mutableStateOf(prefs.adaptiveHapticsEnabled) }
    var uiSfx by remember { mutableStateOf(prefs.uiSfxEnabled) }
    var previewAudio by remember { mutableStateOf(prefs.previewVideoAudioEnabled) }
    var capturingDirectAction by remember { mutableStateOf<HotkeyAction?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    // Gamepad navigation state
    var focusedRowIndex by remember { mutableIntStateOf(0) }
    var focusedSubIndex by remember { mutableIntStateOf(0) }
    val rightListState = rememberLazyListState()
    val themeRowState = rememberLazyListState()
    val viewModeRowState = rememberLazyListState()
    val shaderRowState = rememberLazyListState()
    val colorRowState = rememberLazyListState()
    val scalingRowState = rememberLazyListState()
    val bezelRowState = rememberLazyListState()
    val coreRowState = rememberLazyListState()
    val kpaModeRowState = rememberLazyListState()
    val touchRowState = rememberLazyListState()
    val modKeyRowState = rememberLazyListState()
    val rootFocusRequester = remember { FocusRequester() }

    val customBezelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val out = File(context.filesDir, "custom_bezel.png")
                context.contentResolver.openInputStream(uri)?.use { inp ->
                    FileOutputStream(out).use { fos -> inp.copyTo(fos) }
                }
                prefs.customBezelPath = out.absolutePath
                bezelId = 9
                prefs.defaultBezelId = 9
            }
        }
    }

    val directActionsList = remember {
        listOf(
            HotkeyAction.FAST_FORWARD,
            HotkeyAction.REWIND,
            HotkeyAction.QUICK_SAVE,
            HotkeyAction.QUICK_MENU,
            HotkeyAction.QUICK_LOAD,
            HotkeyAction.NEXT_SHADER
        )
    }
    val modChoices = remember { listOf("SELECT", "L3", "R3", "START") }
    val triggerChoices = remember { listOf("R1", "L1", "R2", "L2", "UP", "DOWN", "LEFT", "RIGHT", "X", "Y", "A", "B") }
    val runAheadChoices = remember { listOf(0, 1, 2) }

    val launchAllFilesSettings = {
        runCatching {
            context.startActivity(StorageAccessHelper.buildAllFilesSettingsIntent(context))
        }
        Unit
    }

    val applyKpaGolden = {
        prefs.applyKpaGoldenDefaults()
        shaderId = prefs.defaultShaderId
        colorCorr = prefs.colorCorrectionId
        interframe = prefs.interframeBlend
        scalingId = prefs.scalingModeId
        bezelId = prefs.defaultBezelId
        touchMode = prefs.touchOverlayMode
        kpaDirectEnabled = prefs.kpaDirectHotkeysEnabled
        turboXY = prefs.turboXYEnabled
        onKpaProfileChanged()
    }

    // Build deterministic ordered interactive controllers for the active tab (1:1 with LazyColumn items)
    val themeRows: List<SettingsRowController> = listOf(
        // 0: 5 KPA Themes live switcher
        SettingsRowController(
            onStep = { d ->
                val list = LauncherThemeId.entries
                val curr = list.indexOf(activeTheme).coerceAtLeast(0)
                onSelectTheme(list[(curr + d + list.size) % list.size])
            },
            onConfirm = {
                val list = LauncherThemeId.entries
                val curr = list.indexOf(activeTheme).coerceAtLeast(0)
                onSelectTheme(list[(curr + 1) % list.size])
            }
        ),
        // 1: View mode switcher
        SettingsRowController(
            onStep = { d ->
                val list = LauncherViewMode.entries
                val curr = list.indexOf(activeViewMode).coerceAtLeast(0)
                onSelectViewMode(list[(curr + d + list.size) % list.size])
            },
            onConfirm = {
                val list = LauncherViewMode.entries
                val curr = list.indexOf(activeViewMode).coerceAtLeast(0)
                onSelectViewMode(list[(curr + 1) % list.size])
            }
        ),
        // 2: KPA 3:2 compact profile mode
        SettingsRowController(
            onStep = { d ->
                val list = KpaProfileMode.entries
                val curr = list.indexOfFirst { it.id == kpaModeId }.coerceAtLeast(0)
                val next = list[(curr + d + list.size) % list.size]
                kpaModeId = next.id
                prefs.kpaProfileMode = next.id
                app.refreshDeviceProfile()
                onKpaProfileChanged()
            },
            onConfirm = {
                val list = KpaProfileMode.entries
                val curr = list.indexOfFirst { it.id == kpaModeId }.coerceAtLeast(0)
                val next = list[(curr + 1) % list.size]
                kpaModeId = next.id
                prefs.kpaProfileMode = next.id
                app.refreshDeviceProfile()
                onKpaProfileChanged()
            }
        )
    )

    val storagePermOffset = if (!hasAllFiles) 1 else 0
    val storageRows: List<SettingsRowController> = buildList {
        if (!hasAllFiles) {
            add(SettingsRowController(onConfirm = launchAllFilesSettings))
        }
        // Row: ROM / Video Directory actions (3 buttons)
        add(SettingsRowController(
            onStep = { d -> focusedSubIndex = (focusedSubIndex + d + 3) % 3 },
            onConfirm = {
                when (focusedSubIndex.coerceIn(0, 2)) {
                    0 -> onPickRomFolder()
                    1 -> onRescan()
                    else -> onPickVideoFolder()
                }
            }
        ))
        // Row: External Pack Mount actions (5 buttons)
        add(SettingsRowController(
            onStep = { d -> focusedSubIndex = (focusedSubIndex + d + 5) % 5 },
            onConfirm = {
                when (focusedSubIndex.coerceIn(0, 4)) {
                    0 -> onAutoDetectDownloadPacks()
                    1 -> onPickExtPackFolder()
                    2 -> onPickExtPackFile()
                    3 -> onPickExtMultiSaf()
                    else -> onClearExtPacks()
                }
            }
        ))
        // Row: Individual Pack Pickers (3 buttons)
        add(SettingsRowController(
            onStep = { d -> focusedSubIndex = (focusedSubIndex + d + 3) % 3 },
            onConfirm = {
                when (focusedSubIndex.coerceIn(0, 2)) {
                    0 -> onPickExtImagesZip()
                    1 -> onPickExtVideoZip()
                    else -> onPickExtCatalogOrCheats()
                }
            }
        ))
        // Row: Merge Versions Toggle
        add(SettingsRowController(
            onStep = { onToggleMergeVersions(!mergeVersions) },
            onConfirm = { onToggleMergeVersions(!mergeVersions) }
        ))
    }

    val displayRows: List<SettingsRowController> = listOf(
        // 0: Shader
        SettingsRowController(
            onStep = { d ->
                val list = ShaderCatalog.shaders
                val curr = list.indexOfFirst { it.id == shaderId }.coerceAtLeast(0)
                val next = list[(curr + d + list.size) % list.size]
                shaderId = next.id
                prefs.defaultShaderId = next.id
            },
            onConfirm = {
                val list = ShaderCatalog.shaders
                val curr = list.indexOfFirst { it.id == shaderId }.coerceAtLeast(0)
                val next = list[(curr + 1) % list.size]
                shaderId = next.id
                prefs.defaultShaderId = next.id
            }
        ),
        // 1: Color correction
        SettingsRowController(
            onStep = { d ->
                val list = ColorCorrectionMode.entries
                val curr = list.indexOfFirst { it.id == colorCorr }.coerceAtLeast(0)
                val next = list[(curr + d + list.size) % list.size]
                colorCorr = next.id
                prefs.colorCorrectionId = next.id
            },
            onConfirm = {
                val list = ColorCorrectionMode.entries
                val curr = list.indexOfFirst { it.id == colorCorr }.coerceAtLeast(0)
                val next = list[(curr + 1) % list.size]
                colorCorr = next.id
                prefs.colorCorrectionId = next.id
            }
        ),
        // 2: Interframe blend
        SettingsRowController(
            onStep = { d ->
                val next = (interframe + d * 0.05f).coerceIn(0f, 0.6f)
                interframe = next
                prefs.interframeBlend = next
            }
        ),
        // 3: Scaling mode
        SettingsRowController(
            onStep = { d ->
                val list = ScalingMode.entries
                val curr = list.indexOfFirst { it.id == scalingId }.coerceAtLeast(0)
                val next = list[(curr + d + list.size) % list.size]
                scalingId = next.id
                prefs.scalingModeId = next.id
            },
            onConfirm = {
                val list = ScalingMode.entries
                val curr = list.indexOfFirst { it.id == scalingId }.coerceAtLeast(0)
                val next = list[(curr + 1) % list.size]
                scalingId = next.id
                prefs.scalingModeId = next.id
            }
        ),
        // 4: Bezel overlay
        SettingsRowController(
            onStep = { d ->
                val list = ShaderCatalog.bezels
                val curr = list.indexOfFirst { it.id == bezelId }.coerceAtLeast(0)
                val next = list[(curr + d + list.size) % list.size]
                bezelId = next.id
                prefs.defaultBezelId = next.id
            },
            onConfirm = {
                val list = ShaderCatalog.bezels
                val curr = list.indexOfFirst { it.id == bezelId }.coerceAtLeast(0)
                val next = list[(curr + 1) % list.size]
                bezelId = next.id
                prefs.defaultBezelId = next.id
            }
        ),
        // 5: Custom PNG bezel button
        SettingsRowController(
            onConfirm = { customBezelPicker.launch(arrayOf("image/png", "image/webp")) }
        ),
        // 6: HD-2D default preset
        SettingsRowController(
            onStep = { d ->
                val list = listOf(Hd2dPreset.OFF, Hd2dPreset.STANDARD, Hd2dPreset.DIORAMA, Hd2dPreset.CINEMA)
                val cur = if (!hd2dEnabled) Hd2dPreset.OFF else Hd2dPreset.fromId(hd2dPresetId)
                val idx = list.indexOf(cur).coerceAtLeast(0)
                val next = list[(idx + d + list.size) % list.size]
                prefs.applyHd2dPreset(next)
                hd2dEnabled = next.enabled
                hd2dPresetId = next.id
            },
            onConfirm = {
                val list = listOf(Hd2dPreset.OFF, Hd2dPreset.STANDARD, Hd2dPreset.DIORAMA, Hd2dPreset.CINEMA)
                val cur = if (!hd2dEnabled) Hd2dPreset.OFF else Hd2dPreset.fromId(hd2dPresetId)
                val idx = list.indexOf(cur).coerceAtLeast(0)
                val next = list[(idx + 1) % list.size]
                prefs.applyHd2dPreset(next)
                hd2dEnabled = next.enabled
                hd2dPresetId = next.id
            }
        ),
        // 7: Reset HD-2D defaults
        SettingsRowController(
            onConfirm = {
                prefs.applyHd2dPreset(Hd2dPreset.STANDARD)
                hd2dEnabled = Hd2dPreset.STANDARD.enabled
                hd2dPresetId = Hd2dPreset.STANDARD.id
            }
        )
    )

    val coreRows: List<SettingsRowController> = listOf(
        // 0: Core selector
        SettingsRowController(
            onStep = { d ->
                val list = GbaCoreType.entries
                val curr = list.indexOfFirst { it.id == coreId }.coerceAtLeast(0)
                val next = list[(curr + d + list.size) % list.size]
                coreId = next.id
                prefs.defaultCoreId = next.id
            },
            onConfirm = {
                val list = GbaCoreType.entries
                val curr = list.indexOfFirst { it.id == coreId }.coerceAtLeast(0)
                val next = list[(curr + 1) % list.size]
                coreId = next.id
                prefs.defaultCoreId = next.id
            }
        ),
        // 1: keepSramOnLoad
        SettingsRowController(
            onStep = { keepSramOnLoad = !keepSramOnLoad; prefs.keepSaveDataOnLoadState = keepSramOnLoad },
            onConfirm = { keepSramOnLoad = !keepSramOnLoad; prefs.keepSaveDataOnLoadState = keepSramOnLoad }
        ),
        // 2: autoCheats
        SettingsRowController(
            onStep = { autoCheats = !autoCheats; prefs.autoApplyCheats = autoCheats },
            onConfirm = { autoCheats = !autoCheats; prefs.autoApplyCheats = autoCheats }
        ),
        // 3: autoSave
        SettingsRowController(
            onStep = { autoSave = !autoSave; prefs.autoSaveOnExit = autoSave },
            onConfirm = { autoSave = !autoSave; prefs.autoSaveOnExit = autoSave }
        ),
        // 4: skipBios
        SettingsRowController(
            onStep = { skipBios = !skipBios; prefs.skipBios = skipBios },
            onConfirm = { skipBios = !skipBios; prefs.skipBios = skipBios }
        ),
        // 5: uiSfx
        SettingsRowController(
            onStep = { uiSfx = !uiSfx; prefs.uiSfxEnabled = uiSfx },
            onConfirm = { uiSfx = !uiSfx; prefs.uiSfxEnabled = uiSfx }
        ),
        // 6: previewAudio
        SettingsRowController(
            onStep = { previewAudio = !previewAudio; prefs.previewVideoAudioEnabled = previewAudio },
            onConfirm = { previewAudio = !previewAudio; prefs.previewVideoAudioEnabled = previewAudio }
        ),
        // 7: runAhead
        SettingsRowController(
            onStep = { d ->
                val curr = runAheadChoices.indexOf(runAhead).coerceAtLeast(0)
                val next = runAheadChoices[(curr + d + runAheadChoices.size) % runAheadChoices.size]
                runAhead = next
                prefs.runAheadFrames = next
            },
            onConfirm = {
                val curr = runAheadChoices.indexOf(runAhead).coerceAtLeast(0)
                val next = runAheadChoices[(curr + 1) % runAheadChoices.size]
                runAhead = next
                prefs.runAheadFrames = next
            }
        ),
        // 8: rtcOffset
        SettingsRowController(
            onStep = { d ->
                rtcOffset = (rtcOffset + d).coerceIn(-12, 12)
                prefs.rtcOffsetHours = rtcOffset
            },
            onConfirm = {
                rtcOffset = (rtcOffset + 1).coerceIn(-12, 12)
                prefs.rtcOffsetHours = rtcOffset
            },
            onSecondary = {
                rtcOffset = 0
                prefs.rtcOffsetHours = 0
            }
        ),
        // 9: solarLevel
        SettingsRowController(
            onStep = { d ->
                solarLevel = (solarLevel + d).coerceIn(0, 10)
                prefs.solarSensorLevel = solarLevel
            }
        ),
        // 10: gyroEnabled
        SettingsRowController(
            onStep = { gyroEnabled = !gyroEnabled; prefs.gyroEnabled = gyroEnabled },
            onConfirm = { gyroEnabled = !gyroEnabled; prefs.gyroEnabled = gyroEnabled }
        ),
        // 11: rumbleEnabled
        SettingsRowController(
            onStep = { rumbleEnabled = !rumbleEnabled; prefs.rumbleEnabled = rumbleEnabled },
            onConfirm = { rumbleEnabled = !rumbleEnabled; prefs.rumbleEnabled = rumbleEnabled }
        ),
        // 12: gyroInvertZ
        SettingsRowController(
            onStep = { gyroInvertZ = !gyroInvertZ; prefs.gyroInvertZ = gyroInvertZ },
            onConfirm = { gyroInvertZ = !gyroInvertZ; prefs.gyroInvertZ = gyroInvertZ }
        ),
        // 13: gyroSensitivity
        SettingsRowController(
            onStep = { d ->
                gyroSensitivity = (gyroSensitivity + d * 0.05f).coerceIn(MotionTiltSolver.MIN_GYRO_SENSITIVITY, MotionTiltSolver.MAX_GYRO_SENSITIVITY)
                prefs.gyroSensitivity = gyroSensitivity
            },
            onSecondary = {
                gyroSensitivity = 1.0f
                prefs.gyroSensitivity = 1.0f
            }
        ),
        // 14: adaptiveHapticsEnabled
        SettingsRowController(
            onStep = { adaptiveHapticsEnabled = !adaptiveHapticsEnabled; prefs.adaptiveHapticsEnabled = adaptiveHapticsEnabled },
            onConfirm = { adaptiveHapticsEnabled = !adaptiveHapticsEnabled; prefs.adaptiveHapticsEnabled = adaptiveHapticsEnabled }
        )
    )

    val controlsRows: List<SettingsRowController> = buildList {
        // 0: KpaProfileMode
        add(SettingsRowController(
            onStep = { d ->
                val list = KpaProfileMode.entries
                val curr = list.indexOfFirst { it.id == kpaModeId }.coerceAtLeast(0)
                val next = list[(curr + d + list.size) % list.size]
                kpaModeId = next.id
                prefs.kpaProfileMode = next.id
                app.refreshDeviceProfile()
                onKpaProfileChanged()
            },
            onConfirm = {
                val list = KpaProfileMode.entries
                val curr = list.indexOfFirst { it.id == kpaModeId }.coerceAtLeast(0)
                val next = list[(curr + 1) % list.size]
                kpaModeId = next.id
                prefs.kpaProfileMode = next.id
                app.refreshDeviceProfile()
                onKpaProfileChanged()
            }
        ))
        // 1: Apply KPA golden config
        add(SettingsRowController(onConfirm = applyKpaGolden))
        // 2: kpaDirectEnabled
        add(SettingsRowController(
            onStep = { kpaDirectEnabled = !kpaDirectEnabled; prefs.kpaDirectHotkeysEnabled = kpaDirectEnabled },
            onConfirm = { kpaDirectEnabled = !kpaDirectEnabled; prefs.kpaDirectHotkeysEnabled = kpaDirectEnabled }
        ))
        // 3: turboXY
        add(SettingsRowController(
            onStep = { turboXY = !turboXY; prefs.turboXYEnabled = turboXY },
            onConfirm = { turboXY = !turboXY; prefs.turboXYEnabled = turboXY }
        ))
        // 4: swapAB
        add(SettingsRowController(
            onStep = { swapAB = !swapAB; prefs.swapConfirmAB = swapAB },
            onConfirm = { swapAB = !swapAB; prefs.swapConfirmAB = swapAB }
        ))
        // 5: touchMode
        add(SettingsRowController(
            onStep = { d ->
                val list = TouchOverlayMode.entries
                val curr = list.indexOfFirst { it.id == touchMode }.coerceAtLeast(0)
                val next = list[(curr + d + list.size) % list.size]
                touchMode = next.id
                prefs.touchOverlayMode = next.id
            },
            onConfirm = {
                val list = TouchOverlayMode.entries
                val curr = list.indexOfFirst { it.id == touchMode }.coerceAtLeast(0)
                val next = list[(curr + 1) % list.size]
                touchMode = next.id
                prefs.touchOverlayMode = next.id
            }
        ))
        // 6..11: Direct hotkeys
        directActionsList.forEach { action ->
            add(SettingsRowController(
                onConfirm = { capturingDirectAction = action },
                onSecondary = {
                    prefs.setDirectHotkeyBinding(action.key, "")
                    refreshKey++
                }
            ))
        }
        // 12: modifier key
        add(SettingsRowController(
            onStep = { d ->
                val curr = modChoices.indexOf(modifierKey).coerceAtLeast(0)
                val next = modChoices[(curr + d + modChoices.size) % modChoices.size]
                modifierKey = next
                prefs.hotkeyModifier = next
            },
            onConfirm = {
                val curr = modChoices.indexOf(modifierKey).coerceAtLeast(0)
                val next = modChoices[(curr + 1) % modChoices.size]
                modifierKey = next
                prefs.hotkeyModifier = next
            }
        ))
        // 13..end: Combo hotkeys
        HotkeyAction.entries.forEach { action ->
            add(SettingsRowController(
                onStep = { d ->
                    val cur = prefs.getHotkeyBinding(action.key, action.defaultTrigger)
                    val currIdx = triggerChoices.indexOf(cur).coerceAtLeast(0)
                    val next = triggerChoices[(currIdx + d + triggerChoices.size) % triggerChoices.size]
                    prefs.setHotkeyBinding(action.key, next)
                    refreshKey++
                },
                onConfirm = {
                    val cur = prefs.getHotkeyBinding(action.key, action.defaultTrigger)
                    val currIdx = triggerChoices.indexOf(cur).coerceAtLeast(0)
                    val next = triggerChoices[(currIdx + 1) % triggerChoices.size]
                    prefs.setHotkeyBinding(action.key, next)
                    refreshKey++
                }
            ))
        }
    }

    val activeRows = when (activeTab) {
        SettingsSection.THEME -> themeRows
        SettingsSection.STORAGE -> storageRows
        SettingsSection.DISPLAY -> displayRows
        SettingsSection.CORE -> coreRows
        SettingsSection.CONTROLS -> controlsRows
    }

    // Clamp focus index safely if list size shrinks (e.g., all-files permission granted)
    LaunchedEffect(activeRows.size) {
        if (focusedRowIndex >= activeRows.size && activeRows.isNotEmpty()) {
            focusedRowIndex = activeRows.size - 1
        }
    }

    // Keep right list & horizontal carousels centered on focused row/chip
    LaunchedEffect(activeTab) {
        focusedRowIndex = 0
        focusedSubIndex = 0
        rightListState.scrollToItem(0)
    }
    LaunchedEffect(focusedRowIndex, activeTab) {
        if (focusedRowIndex in activeRows.indices) {
            rightListState.animateScrollToItem(focusedRowIndex)
        }
    }
    LaunchedEffect(activeTheme) {
        val idx = LauncherThemeId.entries.indexOf(activeTheme)
        if (idx >= 0) themeRowState.animateScrollToItem(idx)
    }
    LaunchedEffect(activeViewMode) {
        val idx = LauncherViewMode.entries.indexOf(activeViewMode)
        if (idx >= 0) viewModeRowState.animateScrollToItem(idx)
    }
    LaunchedEffect(shaderId) {
        val idx = ShaderCatalog.shaders.indexOfFirst { it.id == shaderId }
        if (idx >= 0) shaderRowState.animateScrollToItem(idx)
    }
    LaunchedEffect(colorCorr) {
        val idx = ColorCorrectionMode.entries.indexOfFirst { it.id == colorCorr }
        if (idx >= 0) colorRowState.animateScrollToItem(idx)
    }
    LaunchedEffect(scalingId) {
        val idx = ScalingMode.entries.indexOfFirst { it.id == scalingId }
        if (idx >= 0) scalingRowState.animateScrollToItem(idx)
    }
    LaunchedEffect(bezelId) {
        val idx = ShaderCatalog.bezels.indexOfFirst { it.id == bezelId }
        if (idx >= 0) bezelRowState.animateScrollToItem(idx)
    }
    LaunchedEffect(coreId) {
        val idx = GbaCoreType.entries.indexOfFirst { it.id == coreId }
        if (idx >= 0) coreRowState.animateScrollToItem(idx)
    }
    LaunchedEffect(kpaModeId) {
        val idx = KpaProfileMode.entries.indexOfFirst { it.id == kpaModeId }
        if (idx >= 0) kpaModeRowState.animateScrollToItem(idx)
    }
    LaunchedEffect(touchMode) {
        val idx = TouchOverlayMode.entries.indexOfFirst { it.id == touchMode }
        if (idx >= 0) touchRowState.animateScrollToItem(idx)
    }
    LaunchedEffect(modifierKey) {
        val idx = modChoices.indexOf(modifierKey)
        if (idx >= 0) modKeyRowState.animateScrollToItem(idx)
    }

    LaunchedEffect(capturingDirectAction, activeTab) {
        if (capturingDirectAction == null) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints {
            val isCompact = maxWidth <= 620.dp
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (isCompact) 0.96f else 0.88f)
                    .fillMaxHeight(if (isCompact) 0.94f else 0.88f)
                    .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                    .background(palette.bgDialog)
                    .border(1.dp, palette.borderFocus.copy(alpha = 0.55f), RoundedCornerShape(palette.cardRadiusDp.dp))
                    .padding(if (isCompact) 12.dp else 18.dp)
                    .onPreviewKeyEvent { kev ->
                        if (capturingDirectAction != null) return@onPreviewKeyEvent false
                        val native = kev.nativeKeyEvent
                        if (native.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false

                        val confirmKey = if (swapAB) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
                        val cancelKey = if (swapAB) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B
                        val count = activeRows.size.coerceAtLeast(1)

                        when (native.keyCode) {
                            KeyEvent.KEYCODE_BUTTON_L1 -> {
                                app.uiSfx.playFocus()
                                val tabs = SettingsSection.entries
                                activeTab = tabs[(tabs.indexOf(activeTab) - 1 + tabs.size) % tabs.size]
                                true
                            }
                            KeyEvent.KEYCODE_BUTTON_R1 -> {
                                app.uiSfx.playFocus()
                                val tabs = SettingsSection.entries
                                activeTab = tabs[(tabs.indexOf(activeTab) + 1) % tabs.size]
                                true
                            }
                            KeyEvent.KEYCODE_DPAD_UP -> {
                                app.uiSfx.playFocus()
                                focusedRowIndex = (focusedRowIndex - 1 + count) % count
                                focusedSubIndex = 0
                                true
                            }
                            KeyEvent.KEYCODE_DPAD_DOWN -> {
                                app.uiSfx.playFocus()
                                focusedRowIndex = (focusedRowIndex + 1) % count
                                focusedSubIndex = 0
                                true
                            }
                            KeyEvent.KEYCODE_DPAD_LEFT -> {
                                app.uiSfx.playFocus()
                                activeRows.getOrNull(focusedRowIndex)?.onStep?.invoke(-1)
                                true
                            }
                            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                app.uiSfx.playFocus()
                                activeRows.getOrNull(focusedRowIndex)?.onStep?.invoke(1)
                                true
                            }
                            confirmKey, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                                app.uiSfx.playConfirm()
                                activeRows.getOrNull(focusedRowIndex)?.onConfirm?.invoke()
                                true
                            }
                            KeyEvent.KEYCODE_BUTTON_X -> {
                                app.uiSfx.playFocus()
                                activeRows.getOrNull(focusedRowIndex)?.onSecondary?.invoke()
                                true
                            }
                            cancelKey, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_START -> {
                                app.uiSfx.playBack()
                                onDismiss()
                                true
                            }
                            else -> false
                        }
                    }
                    .focusRequester(rootFocusRequester)
                    .focusable(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
                                .background(palette.primary)
                        ) {
                            Icon(activeTab.icon, contentDescription = null, tint = palette.onPrimary, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            "系统控制中心 · ${activeTab.label}",
                            color = palette.textPrimary,
                            fontSize = if (isCompact) 14.sp else 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "关闭", tint = palette.textPrimary)
                    }
                }

                // Split-Pane Body: Left Console Rail + Right Focusable Settings Rows
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 14.dp)
                ) {
                    // Left Sidebar Navigation Rail
                    Column(
                        modifier = Modifier
                            .width(if (isCompact) 88.dp else 136.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                            .background(palette.bgElevated)
                            .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(palette.cardRadiusDp.dp))
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SettingsSection.entries.forEach { sec ->
                            val isSel = sec == activeTab
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
                                    .background(if (isSel) palette.primary else Color.Transparent)
                                    .clickable {
                                        app.uiSfx.playFocus()
                                        activeTab = sec
                                    }
                                    .padding(horizontal = if (isCompact) 7.dp else 10.dp, vertical = if (isCompact) 8.dp else 10.dp)
                            ) {
                                Icon(
                                    imageVector = sec.icon,
                                    contentDescription = sec.label,
                                    tint = if (isSel) palette.onPrimary else palette.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = sec.label,
                                    color = if (isSel) palette.onPrimary else palette.textSecondary,
                                    fontSize = if (isCompact) 10.sp else 12.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Right Content Column (every item aligns 1:1 with focusedRowIndex)
                    LazyColumn(
                        state = rightListState,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        when (activeTab) {
                            SettingsSection.THEME -> {
                                // 0: 5 KPA-Native Live UI Themes
                                item {
                                    FocusableSettingCard(
                                        focused = focusedRowIndex == 0,
                                        accent = palette.primary,
                                        onFocusTap = { focusedRowIndex = 0 }
                                    ) {
                                        CardHeader(Icons.Default.Palette, "KPA 掌机界面主题（←→ / A 即时切换）", palette.primary)
                                        Text(
                                            "5 套按 960×640 (3:2) 实机比例打造的界面风格与交互结构，支持无重启实时热切",
                                            color = palette.textSecondary,
                                            fontSize = 10.sp
                                        )
                                        LazyRow(state = themeRowState, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(LauncherThemeId.entries) { tid ->
                                                ThemePreviewCard(
                                                    themeId = tid,
                                                    selected = tid == activeTheme,
                                                    onClick = {
                                                        focusedRowIndex = 0
                                                        onSelectTheme(tid)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                // 1: View Mode switcher
                                item {
                                    FocusableSettingCard(
                                        focused = focusedRowIndex == 1,
                                        accent = palette.secondaryAccent,
                                        onFocusTap = { focusedRowIndex = 1 }
                                    ) {
                                        CardHeader(Icons.Default.Tune, "藏品陈列视图模式（L2/R2 · ←→ 切换）", palette.secondaryAccent)
                                        LazyRow(state = viewModeRowState, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(LauncherViewMode.entries) { vmItem ->
                                                SelectChip(vmItem.label, activeViewMode == vmItem) {
                                                    focusedRowIndex = 1
                                                    onSelectViewMode(vmItem)
                                                }
                                            }
                                        }
                                    }
                                }

                                // 2: KPA 3:2 compact profile mode
                                item {
                                    FocusableSettingCard(
                                        focused = focusedRowIndex == 2,
                                        accent = palette.primary,
                                        onFocusTap = { focusedRowIndex = 2 }
                                    ) {
                                        CardHeader(Icons.Default.Gamepad, "KPA 960×640 (3:2) 屏幕排版模式（←→ 切换）", palette.primary)
                                        Text(
                                            "当前设备：${app.deviceProfile.modelSummary}",
                                            color = palette.textSecondary,
                                            fontSize = 10.sp
                                        )
                                        LazyRow(state = kpaModeRowState, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(KpaProfileMode.entries) { m ->
                                                SelectChip(m.label, kpaModeId == m.id) {
                                                    focusedRowIndex = 2
                                                    kpaModeId = m.id
                                                    prefs.kpaProfileMode = m.id
                                                    app.refreshDeviceProfile()
                                                    onKpaProfileChanged()
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            SettingsSection.STORAGE -> {
                                if (!hasAllFiles) {
                                    item {
                                        FocusableSettingCard(
                                            focused = focusedRowIndex == 0,
                                            accent = Color(0xFFF59E0B),
                                            onFocusTap = { focusedRowIndex = 0; focusedSubIndex = 0 }
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Default.LockOpen, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(20.dp))
                                                    Column {
                                                        Text("开启权限以直选 TF 卡 / Download 文件夹", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                        Text("Android 11+ 默认限制系统选框访问 Download，点击或按 A 键授权一次即可", color = palette.textMuted, fontSize = 10.sp)
                                                    }
                                                }
                                                Button(
                                                    onClick = launchAllFilesSettings,
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier.height(30.dp)
                                                ) {
                                                    Text("立即授权", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }

                                val rRom = storagePermOffset
                                item {
                                    val rowFocused = focusedRowIndex == rRom
                                    FocusableSettingCard(
                                        focused = rowFocused,
                                        accent = Color(0xFFFBBF24),
                                        onFocusTap = { focusedRowIndex = rRom }
                                    ) {
                                        CardHeader(Icons.Default.FolderOpen, "游戏与预览视频目录（←→ 选按钮 · A 确认）", Color(0xFFFBBF24))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FocusableActionButton(
                                                text = "浏览 TF 卡选 ROM",
                                                primary = true,
                                                subFocused = rowFocused && focusedSubIndex == 0,
                                                icon = Icons.Default.SdStorage,
                                                onClick = { focusedRowIndex = rRom; focusedSubIndex = 0; onPickRomFolder() }
                                            )
                                            FocusableActionButton(
                                                text = "重扫",
                                                primary = false,
                                                subFocused = rowFocused && focusedSubIndex == 1,
                                                icon = Icons.Default.Refresh,
                                                onClick = { focusedRowIndex = rRom; focusedSubIndex = 1; onRescan() }
                                            )
                                            FocusableActionButton(
                                                text = "独立视频目录",
                                                primary = false,
                                                subFocused = rowFocused && focusedSubIndex == 2,
                                                onClick = { focusedRowIndex = rRom; focusedSubIndex = 2; onPickVideoFolder() }
                                            )
                                        }
                                    }
                                }

                                val rPack = storagePermOffset + 1
                                item {
                                    val rowFocused = focusedRowIndex == rPack
                                    FocusableSettingCard(
                                        focused = rowFocused,
                                        accent = MuseumTheme.AccentCyan,
                                        onFocusTap = { focusedRowIndex = rPack }
                                    ) {
                                        CardHeader(Icons.Default.Bolt, "Pocket Museum 媒体与中文库挂载（←→ 选按钮 · A 确认）", MuseumTheme.AccentCyan)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            MountStatusTile(
                                                title = "3D 全套图包",
                                                value = if (packStatus.imagesMounted) "${packStatus.imageGamesCount} 款 / ${packStatus.imageFilesCount} 图" else "未挂载",
                                                active = packStatus.imagesMounted,
                                                modifier = Modifier.weight(1f)
                                            )
                                            MountStatusTile(
                                                title = "实机视频包",
                                                value = if (packStatus.videoMounted) "${packStatus.videoGamesCount} 部短片" else "未挂载",
                                                active = packStatus.videoMounted,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            MountStatusTile(
                                                title = "中文博物馆目录",
                                                value = if (packStatus.catalogGamesCount > 0) "${packStatus.catalogGamesCount} 款档案" else if (packStatus.bridgeGamesCount > 0) "图包索引 ${packStatus.bridgeGamesCount} 款" else "使用内置库",
                                                active = packStatus.catalogGamesCount > 0 || packStatus.bridgeGamesCount > 0,
                                                modifier = Modifier.weight(1f)
                                            )
                                            MountStatusTile(
                                                title = "中文金手指库",
                                                value = if (packStatus.cheatsCount > 0) "${packStatus.cheatsCount} 条代码" else "使用内置库",
                                                active = packStatus.cheatsCount > 0,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                            item {
                                                FocusableActionButton(
                                                    text = "一键搜 TF 卡/Download",
                                                    primary = true,
                                                    subFocused = rowFocused && focusedSubIndex == 0,
                                                    icon = Icons.Default.Bolt,
                                                    onClick = { focusedRowIndex = rPack; focusedSubIndex = 0; onAutoDetectDownloadPacks() }
                                                )
                                            }
                                            item {
                                                FocusableActionButton(
                                                    text = "浏览文件夹",
                                                    primary = false,
                                                    subFocused = rowFocused && focusedSubIndex == 1,
                                                    onClick = { focusedRowIndex = rPack; focusedSubIndex = 1; onPickExtPackFolder() }
                                                )
                                            }
                                            item {
                                                FocusableActionButton(
                                                    text = "浏览单个包",
                                                    primary = false,
                                                    subFocused = rowFocused && focusedSubIndex == 2,
                                                    onClick = { focusedRowIndex = rPack; focusedSubIndex = 2; onPickExtPackFile() }
                                                )
                                            }
                                            item {
                                                FocusableActionButton(
                                                    text = "系统多选(免权限)",
                                                    primary = false,
                                                    subFocused = rowFocused && focusedSubIndex == 3,
                                                    textColor = palette.primary,
                                                    onClick = { focusedRowIndex = rPack; focusedSubIndex = 3; onPickExtMultiSaf() }
                                                )
                                            }
                                            item {
                                                FocusableActionButton(
                                                    text = "清除",
                                                    primary = false,
                                                    subFocused = rowFocused && focusedSubIndex == 4,
                                                    textColor = Color(0xFFEF4444),
                                                    onClick = { focusedRowIndex = rPack; focusedSubIndex = 4; onClearExtPacks() }
                                                )
                                            }
                                        }
                                    }
                                }

                                val rSingle = storagePermOffset + 2
                                item {
                                    val rowFocused = focusedRowIndex == rSingle
                                    FocusableSettingCard(
                                        focused = rowFocused,
                                        accent = palette.primary,
                                        onFocusTap = { focusedRowIndex = rSingle }
                                    ) {
                                        Text("单独指定外置包（←→ 选按钮 · A 确认）", color = palette.textMuted, fontSize = 10.sp)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                            item {
                                                FocusableActionButton(
                                                    text = "单独指定图包 ZIP",
                                                    primary = false,
                                                    subFocused = rowFocused && focusedSubIndex == 0,
                                                    onClick = { focusedRowIndex = rSingle; focusedSubIndex = 0; onPickExtImagesZip() }
                                                )
                                            }
                                            item {
                                                FocusableActionButton(
                                                    text = "单独指定视频 ZIP",
                                                    primary = false,
                                                    subFocused = rowFocused && focusedSubIndex == 1,
                                                    onClick = { focusedRowIndex = rSingle; focusedSubIndex = 1; onPickExtVideoZip() }
                                                )
                                            }
                                            item {
                                                FocusableActionButton(
                                                    text = "单独导入 APK/SQLite",
                                                    primary = false,
                                                    subFocused = rowFocused && focusedSubIndex == 2,
                                                    onClick = { focusedRowIndex = rSingle; focusedSubIndex = 2; onPickExtCatalogOrCheats() }
                                                )
                                            }
                                        }
                                    }
                                }

                                val rMerge = storagePermOffset + 3
                                item {
                                    FocusableSettingCard(
                                        focused = focusedRowIndex == rMerge,
                                        accent = MuseumTheme.AccentViolet,
                                        onFocusTap = { focusedRowIndex = rMerge }
                                    ) {
                                        CardHeader(Icons.Default.Memory, "藏品版本聚合（A / ←→ 切换）", Color(0xFFA78BFA))
                                        ToggleRow(
                                            label = "自动合并同一游戏的日/美/欧/汉化/改版多版本",
                                            checked = mergeVersions,
                                            onCheckedChange = { focusedRowIndex = rMerge; onToggleMergeVersions(it) }
                                        )
                                        Text(
                                            "开启后默认按「汉化 > 美版 > 日版 > 欧版 > 改版」优先呈现单张封面；按 X 键可切换任意版本",
                                            color = palette.textMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }

                            SettingsSection.DISPLAY -> {
                                // 0: Shader picker
                                item {
                                    FocusableSettingCard(
                                        focused = focusedRowIndex == 0,
                                        accent = MuseumTheme.AccentCyan,
                                        onFocusTap = { focusedRowIndex = 0 }
                                    ) {
                                        CardHeader(Icons.Default.Tune, "点阵 / LCD / CRT Shader 滤镜（←→ 切换）", MuseumTheme.AccentCyan)
                                        LazyRow(state = shaderRowState, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(ShaderCatalog.shaders) { s ->
                                                val isSel = shaderId == s.id
                                                val prevBmp = remember(s.id) { ShaderPreviewGenerator.getPreview(s.id) }
                                                val selShape = RoundedCornerShape(palette.chipRadiusDp.dp)
                                                Column(
                                                    modifier = Modifier
                                                        .width(122.dp)
                                                        .clip(selShape)
                                                        .background(if (isSel) palette.primary else palette.bgSubtle)
                                                        .border(1.5.dp, if (isSel) palette.borderFocus else palette.borderSubtle, selShape)
                                                        .clickable {
                                                            focusedRowIndex = 0
                                                            shaderId = s.id
                                                            prefs.defaultShaderId = s.id
                                                        }
                                                        .padding(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Image(
                                                        bitmap = prevBmp.asImageBitmap(),
                                                        contentDescription = s.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(6.dp))
                                                    )
                                                    Text(
                                                        s.name,
                                                        color = if (isSel) palette.onPrimary else palette.textPrimary,
                                                        fontSize = 11.sp,
                                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // 1: Color Correction
                                item {
                                    FocusableSettingCard(
                                        focused = focusedRowIndex == 1,
                                        accent = MuseumTheme.AccentCyan,
                                        onFocusTap = { focusedRowIndex = 1 }
                                    ) {
                                        Text("GBA 色彩还原矩阵（←→ 切换）", color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        LazyRow(state = colorRowState, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(ColorCorrectionMode.entries) { c ->
                                                SelectChip(c.label, colorCorr == c.id) {
                                                    focusedRowIndex = 1
                                                    colorCorr = c.id
                                                    prefs.colorCorrectionId = c.id
                                                }
                                            }
                                        }
                                    }
                                }

                                // 2: Interframe blend slider
                                item {
                                    FocusableSettingCard(
                                        focused = focusedRowIndex == 2,
                                        accent = palette.primary,
                                        onFocusTap = { focusedRowIndex = 2 }
                                    ) {
                                        Text("LCD 残影混合（←→ 调节）: ${(interframe * 100).toInt()}%", color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        Slider(
                                            value = interframe,
                                            onValueChange = {
                                                focusedRowIndex = 2
                                                interframe = it
                                                prefs.interframeBlend = it
                                            },
                                            valueRange = 0f..0.6f
                                        )
                                    }
                                }

                                // 3: Scaling Mode
                                item {
                                    FocusableSettingCard(
                                        focused = focusedRowIndex == 3,
                                        accent = palette.primary,
                                        onFocusTap = { focusedRowIndex = 3 }
                                    ) {
                                        CardHeader(Icons.Default.Tune, "点对点缩放比例（←→ 切换）", palette.primary)
                                        LazyRow(state = scalingRowState, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(ScalingMode.entries) { mode ->
                                                SelectChip(mode.label, scalingId == mode.id) {
                                                    focusedRowIndex = 3
                                                    scalingId = mode.id
                                                    prefs.scalingModeId = mode.id
                                                }
                                            }
                                        }
                                    }
                                }

                                // 4: Bezel picker
                                item {
                                    FocusableSettingCard(
                                        focused = focusedRowIndex == 4,
                                        accent = palette.primary,
                                        onFocusTap = { focusedRowIndex = 4 }
                                    ) {
                                        Text("边缘遮罩边框（←→ 切换）", color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        LazyRow(state = bezelRowState, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(ShaderCatalog.bezels) { b ->
                                                SelectChip(b.name, bezelId == b.id) {
                                                    focusedRowIndex = 4
                                                    bezelId = b.id
                                                    prefs.defaultBezelId = b.id
                                                }
                                            }
                                        }
                                    }
                                }

                                // 5: Custom PNG Bezel
                                item {
                                    FocusableSettingCard(
                                        focused = focusedRowIndex == 5,
                                        accent = palette.primary,
                                        onFocusTap = { focusedRowIndex = 5 }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("导入自定义 PNG 边框图", color = palette.textPrimary, fontSize = 11.sp)
                                            OutlinedButton(onClick = { focusedRowIndex = 5; customBezelPicker.launch(arrayOf("image/png", "image/webp")) }) {
                                                Text("选择图片 (A)", fontSize = 11.sp, color = palette.primary)
                                            }
                                        }
                                    }
                                }

                                // 6: HD-2D Preset selector
                                item {
                                    FocusableSettingCard(
                                        focused = focusedRowIndex == 6,
                                        accent = MuseumTheme.AccentCyan,
                                        onFocusTap = { focusedRowIndex = 6 }
                                    ) {
                                        CardHeader(Icons.Default.Bolt, "HD-2D 多卷轴透视 / 景深模糊 / 体积光影预设（←→ 切换）", MuseumTheme.AccentCyan)
                                        val presets = listOf(Hd2dPreset.OFF, Hd2dPreset.STANDARD, Hd2dPreset.DIORAMA, Hd2dPreset.CINEMA)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(presets) { p ->
                                                val sel = if (!hd2dEnabled) p == Hd2dPreset.OFF else hd2dPresetId == p.id
                                                SelectChip(p.label, sel) {
                                                    focusedRowIndex = 6
                                                    prefs.applyHd2dPreset(p)
                                                    hd2dEnabled = p.enabled
                                                    hd2dPresetId = p.id
                                                }
                                            }
                                        }
                                        Text(
                                            "自动拆解 2D 游戏 PPU 卷轴/精灵为 4 层景深与真实外扩图块，游戏中按 RC 进入「HD-2D 与体感」可微调每一项",
                                            color = palette.textMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                }

                                // 7: Reset HD-2D Defaults
                                item {
                                    FocusableSettingCard(
                                        focused = focusedRowIndex == 7,
                                        accent = palette.primary,
                                        onFocusTap = { focusedRowIndex = 7 }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("重置 HD-2D 视差、散景模糊与光效为标准推荐值", color = palette.textPrimary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                            OutlinedButton(onClick = {
                                                focusedRowIndex = 7
                                                prefs.applyHd2dPreset(Hd2dPreset.STANDARD)
                                                hd2dEnabled = Hd2dPreset.STANDARD.enabled
                                                hd2dPresetId = Hd2dPreset.STANDARD.id
                                            }) {
                                                Text("重置标准 (A)", fontSize = 11.sp, color = palette.primary)
                                            }
                                        }
                                    }
                                }
                            }

                            SettingsSection.CORE -> {
                                // 0: Core selector
                                item {
                                    FocusableSettingCard(
                                        focused = focusedRowIndex == 0,
                                        accent = MuseumTheme.AccentCyan,
                                        onFocusTap = { focusedRowIndex = 0 }
                                    ) {
                                        CardHeader(Icons.Default.Memory, "默认 GBA 模拟器核心（←→ 切换）", MuseumTheme.AccentCyan)
                                        LazyRow(state = coreRowState, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(GbaCoreType.entries) { core ->
                                                SelectChip(core.displayName, coreId == core.id) {
                                                    focusedRowIndex = 0
                                                    coreId = core.id
                                                    prefs.defaultCoreId = core.id
                                                }
                                            }
                                        }
                                    }
                                }

                                // 1..6: Individual Switches so each has crystal-clear focus highlight
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 1, onFocusTap = { focusedRowIndex = 1 }) {
                                        ToggleRow("读即时档保留电池存档（防止误读冲掉卡带正式存档）", keepSramOnLoad) {
                                            focusedRowIndex = 1; keepSramOnLoad = it; prefs.keepSaveDataOnLoadState = it
                                        }
                                    }
                                }
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 2, onFocusTap = { focusedRowIndex = 2 }) {
                                        ToggleRow("启动 / 读档自动应用已启用金手指（含主码）", autoCheats) {
                                            focusedRowIndex = 2; autoCheats = it; prefs.autoApplyCheats = it
                                        }
                                    }
                                }
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 3, onFocusTap = { focusedRowIndex = 3 }) {
                                        ToggleRow("退出游戏时自动保存至自动存档槽", autoSave) {
                                            focusedRowIndex = 3; autoSave = it; prefs.autoSaveOnExit = it
                                        }
                                    }
                                }
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 4, onFocusTap = { focusedRowIndex = 4 }) {
                                        ToggleRow("跳过 GBA 开机 LOGO 秒进游戏", skipBios) {
                                            focusedRowIndex = 4; skipBios = it; prefs.skipBios = it
                                        }
                                    }
                                }
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 5, onFocusTap = { focusedRowIndex = 5 }) {
                                        ToggleRow("展厅交互与插卡音效", uiSfx) {
                                            focusedRowIndex = 5; uiSfx = it; prefs.uiSfxEnabled = it
                                        }
                                    }
                                }
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 6, onFocusTap = { focusedRowIndex = 6 }) {
                                        ToggleRow("预览短片默认开启声音", previewAudio) {
                                            focusedRowIndex = 6; previewAudio = it; prefs.previewVideoAudioEnabled = it
                                        }
                                    }
                                }

                                // 7: Run-Ahead
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 7, accent = palette.primary, onFocusTap = { focusedRowIndex = 7 }) {
                                        Text("Run-Ahead 降延迟（无爆音音频检查点 · ←→ 切换）", color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(listOf(0 to "关闭", 1 to "1 帧 (推荐)", 2 to "2 帧")) { (f, lbl) ->
                                                SelectChip(lbl, runAhead == f) {
                                                    focusedRowIndex = 7; runAhead = f; prefs.runAheadFrames = f
                                                }
                                            }
                                        }
                                    }
                                }

                                // 8: RTC Offset
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 8, onFocusTap = { focusedRowIndex = 8 }) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val s = if (rtcOffset > 0) "+$rtcOffset" else "$rtcOffset"
                                            Text("卡带 RTC 偏移：${s}h（←→ ±1h · X 归零）", color = palette.textSecondary, fontSize = 11.sp)
                                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                OutlinedButton(onClick = {
                                                    focusedRowIndex = 8; rtcOffset = (rtcOffset - 1).coerceIn(-12, 12); prefs.rtcOffsetHours = rtcOffset
                                                }, modifier = Modifier.height(28.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) { Text("-1h", fontSize = 10.sp, color = palette.textPrimary) }
                                                OutlinedButton(onClick = {
                                                    focusedRowIndex = 8; rtcOffset = 0; prefs.rtcOffsetHours = 0
                                                }, modifier = Modifier.height(28.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) { Text("归零", fontSize = 10.sp, color = palette.textPrimary) }
                                                OutlinedButton(onClick = {
                                                    focusedRowIndex = 8; rtcOffset = (rtcOffset + 1).coerceIn(-12, 12); prefs.rtcOffsetHours = rtcOffset
                                                }, modifier = Modifier.height(28.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) { Text("+1h", fontSize = 10.sp, color = palette.textPrimary) }
                                            }
                                        }
                                    }
                                }

                                // 9: Solar Sensor
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 9, onFocusTap = { focusedRowIndex = 9 }) {
                                        Text("太阳能传感器亮度 (我们的太阳 · ←→ 调节): $solarLevel / 10", color = palette.textSecondary, fontSize = 11.sp)
                                        Slider(
                                            value = solarLevel.toFloat(),
                                            onValueChange = {
                                                focusedRowIndex = 9
                                                solarLevel = it.toInt().coerceIn(0, 10)
                                                prefs.solarSensorLevel = solarLevel
                                            },
                                            valueRange = 0f..10f,
                                            steps = 9
                                        )
                                    }
                                }

                                // 10: Gyro Enable
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 10, onFocusTap = { focusedRowIndex = 10 }) {
                                        ToggleRow("启用陀螺仪与重力体感（转转瓦力欧 / 万有引力耀西）", gyroEnabled) {
                                            focusedRowIndex = 10; gyroEnabled = it; prefs.gyroEnabled = it
                                        }
                                    }
                                }

                                // 11: Rumble Enable
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 11, onFocusTap = { focusedRowIndex = 11 }) {
                                        ToggleRow("启用卡带震动马达反馈（转转瓦力欧 / 钻头小子）", rumbleEnabled) {
                                            focusedRowIndex = 11; rumbleEnabled = it; prefs.rumbleEnabled = it
                                        }
                                    }
                                }

                                // 12: Invert Gyro Z
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 12, onFocusTap = { focusedRowIndex = 12 }) {
                                        ToggleRow("反转转转瓦力欧陀螺仪旋转方向", gyroInvertZ) {
                                            focusedRowIndex = 12; gyroInvertZ = it; prefs.gyroInvertZ = it
                                        }
                                    }
                                }

                                // 13: Gyro Sensitivity
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 13, onFocusTap = { focusedRowIndex = 13 }) {
                                        Text("陀螺仪旋转灵敏度（←→ ±5% · X 重置 100%）: ${(gyroSensitivity * 100).toInt()}%", color = palette.textSecondary, fontSize = 11.sp)
                                        Slider(
                                            value = gyroSensitivity,
                                            onValueChange = {
                                                focusedRowIndex = 13
                                                gyroSensitivity = it.coerceIn(MotionTiltSolver.MIN_GYRO_SENSITIVITY, MotionTiltSolver.MAX_GYRO_SENSITIVITY)
                                                prefs.gyroSensitivity = gyroSensitivity
                                            },
                                            valueRange = MotionTiltSolver.MIN_GYRO_SENSITIVITY..MotionTiltSolver.MAX_GYRO_SENSITIVITY
                                        )
                                    }
                                }

                                // 14: Universal Adaptive HD Haptics Enable
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 14, onFocusTap = { focusedRowIndex = 14 }) {
                                        ToggleRow("全游戏自适应 HD 震动（震屏 / 受击闪白 / 爆炸音合成震动）", adaptiveHapticsEnabled) {
                                            focusedRowIndex = 14; adaptiveHapticsEnabled = it; prefs.adaptiveHapticsEnabled = it
                                        }
                                    }
                                }
                            }

                            SettingsSection.CONTROLS -> {
                                // 0: KPA profile mode
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 0, accent = palette.primary, onFocusTap = { focusedRowIndex = 0 }) {
                                        CardHeader(Icons.Default.Gamepad, "KONKR Pocket Advance (攻氪 KPA · ←→ 切换)", palette.primary)
                                        Text("当前识别设备：${app.deviceProfile.modelSummary}", color = palette.secondaryAccent, fontSize = 11.sp)
                                        LazyRow(state = kpaModeRowState, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(KpaProfileMode.entries) { m ->
                                                SelectChip(m.label, kpaModeId == m.id) {
                                                    focusedRowIndex = 0
                                                    kpaModeId = m.id
                                                    prefs.kpaProfileMode = m.id
                                                    app.refreshDeviceProfile()
                                                    onKpaProfileChanged()
                                                }
                                            }
                                        }
                                    }
                                }

                                // 1: Apply golden config
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 1, accent = palette.ctaBg, onFocusTap = { focusedRowIndex = 1 }) {
                                        Button(
                                            onClick = { focusedRowIndex = 1; applyKpaGolden() },
                                            colors = ButtonDefaults.buttonColors(containerColor = palette.ctaBg),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("一键应用 KPA 黄金配置 (4× 黄金点阵 · 隐触控) (A)", color = palette.onCta, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                // 2: KPA Direct hotkeys
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 2, onFocusTap = { focusedRowIndex = 2 }) {
                                        ToggleRow("启用 L2/R2/LC/RC 单键直达热键", kpaDirectEnabled) {
                                            focusedRowIndex = 2; kpaDirectEnabled = it; prefs.kpaDirectHotkeysEnabled = it
                                        }
                                    }
                                }
                                // 3: Turbo X/Y
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 3, onFocusTap = { focusedRowIndex = 3 }) {
                                        ToggleRow("开启 X / Y 自动连发 A / B (Turbo A/B)", turboXY) {
                                            focusedRowIndex = 3; turboXY = it; prefs.turboXYEnabled = it
                                        }
                                    }
                                }
                                // 4: Swap A/B
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 4, onFocusTap = { focusedRowIndex = 4 }) {
                                        ToggleRow("交换手柄 A / B 映射（任天堂 ↔ Xbox 习惯）", swapAB) {
                                            focusedRowIndex = 4; swapAB = it; prefs.swapConfirmAB = it
                                        }
                                    }
                                }

                                // 5: Touch overlay
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 5, onFocusTap = { focusedRowIndex = 5 }) {
                                        Text("虚拟触屏按键显示策略（←→ 切换）", color = palette.textSecondary, fontSize = 11.sp)
                                        LazyRow(state = touchRowState, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(TouchOverlayMode.entries) { m ->
                                                SelectChip(m.label, touchMode == m.id) {
                                                    focusedRowIndex = 5
                                                    touchMode = m.id
                                                    prefs.touchOverlayMode = m.id
                                                }
                                            }
                                        }
                                    }
                                }

                                // 6..11: Direct hotkeys
                                directActionsList.forEachIndexed { idx, action ->
                                    val rIdx = 6 + idx
                                    item(key = "direct_${action.key}_$refreshKey") {
                                        val cur = prefs.getDirectHotkeyBinding(action.key, HotkeyManager.defaultKpaDirectBindings()[action].orEmpty())
                                        FocusableSettingCard(
                                            focused = focusedRowIndex == rIdx,
                                            accent = palette.primary,
                                            onFocusTap = { focusedRowIndex = rIdx }
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("直达热键 · ${action.label}（A 改绑 · X 清除）", color = palette.textPrimary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    OutlinedButton(
                                                        onClick = { focusedRowIndex = rIdx; capturingDirectAction = action },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                        modifier = Modifier.height(28.dp)
                                                    ) {
                                                        Text(
                                                            if (cur.isBlank()) "未绑" else GamepadMapper.formatTokenDisplay(cur),
                                                            fontSize = 10.sp,
                                                            color = palette.primary
                                                        )
                                                    }
                                                    if (cur.isNotBlank()) {
                                                        OutlinedButton(
                                                            onClick = {
                                                                focusedRowIndex = rIdx
                                                                prefs.setDirectHotkeyBinding(action.key, "")
                                                                refreshKey++
                                                            },
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                            modifier = Modifier.height(28.dp)
                                                        ) { Text("清除", fontSize = 10.sp, color = Color(0xFFEF4444)) }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // 12: Modifier key
                                item {
                                    FocusableSettingCard(focused = focusedRowIndex == 12, onFocusTap = { focusedRowIndex = 12 }) {
                                        Text("组合键修饰键（←→ 切换）", color = palette.textSecondary, fontSize = 11.sp)
                                        LazyRow(state = modKeyRowState, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(modChoices) { mod ->
                                                SelectChip(mod, modifierKey == mod) {
                                                    focusedRowIndex = 12
                                                    modifierKey = mod
                                                    prefs.hotkeyModifier = mod
                                                }
                                            }
                                        }
                                    }
                                }

                                // 13..end: Combo hotkeys
                                HotkeyAction.entries.forEachIndexed { idx, action ->
                                    val rIdx = 13 + idx
                                    item(key = "combo_${action.key}_$refreshKey") {
                                        val cur = prefs.getHotkeyBinding(action.key, action.defaultTrigger)
                                        FocusableSettingCard(focused = focusedRowIndex == rIdx, onFocusTap = { focusedRowIndex = rIdx }) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("组合键 · ${action.label}（A / ←→ 切换）", color = palette.textPrimary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                                OutlinedButton(
                                                    onClick = {
                                                        focusedRowIndex = rIdx
                                                        val next = triggerChoices[(triggerChoices.indexOf(cur) + 1) % triggerChoices.size]
                                                        prefs.setHotkeyBinding(action.key, next)
                                                        refreshKey++
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                    modifier = Modifier.height(28.dp)
                                                ) {
                                                    Text("$modifierKey + $cur", fontSize = 10.sp, color = palette.primary)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Gamepad Keycap Footer
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item { KeycapLegend("L1/R1", "切页") }
                    item { KeycapLegend("↑↓", "选设置") }
                    item { KeycapLegend("←→", "调选项/滑块") }
                    item { KeycapLegend("A", "确认") }
                    item { KeycapLegend("X", "清除/重置") }
                    item { KeycapLegend("B", "返回") }
                }
            }
        }
    }

    // Physical Key Capture Dialog
    capturingDirectAction?.let { targetAction ->
        val focusReq = remember { FocusRequester() }
        LaunchedEffect(targetAction) { focusReq.requestFocus() }
        Dialog(onDismissRequest = { capturingDirectAction = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                    .background(palette.bgDialog)
                    .border(1.5.dp, palette.borderFocus, RoundedCornerShape(palette.cardRadiusDp.dp))
                    .padding(20.dp)
                    .onPreviewKeyEvent { kev ->
                        if (kev.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                            val code = kev.nativeKeyEvent.keyCode
                            val cancelKey = if (swapAB) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B
                            if (code == KeyEvent.KEYCODE_BACK || code == cancelKey) {
                                capturingDirectAction = null
                                return@onPreviewKeyEvent true
                            }
                            val tok = GamepadMapper.keyEventToCaptureToken(code, swapAB)
                            if (tok != null) {
                                prefs.setDirectHotkeyBinding(targetAction.key, tok)
                                capturingDirectAction = null
                                refreshKey++
                                return@onPreviewKeyEvent true
                            }
                        }
                        false
                    }
                    .focusRequester(focusReq)
                    .focusable(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("请按下机身实体按键", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("目标动作：${targetAction.label}\n支持直接按下 LC / RC / L2 / R2 按键", color = palette.textSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("LC", "RC", "L2", "R2").forEach { quickTok ->
                        OutlinedButton(onClick = {
                            prefs.setDirectHotkeyBinding(targetAction.key, quickTok)
                            capturingDirectAction = null
                            refreshKey++
                        }) { Text(quickTok, fontSize = 11.sp, color = palette.primary) }
                    }
                }
                OutlinedButton(onClick = { capturingDirectAction = null }) {
                    Text("取消", color = palette.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun ThemePreviewCard(
    themeId: LauncherThemeId,
    selected: Boolean,
    onClick: () -> Unit
) {
    val hostPalette = LocalLauncherPalette.current
    val preview = remember(themeId) { paletteFor(themeId) }
    val cardShape = RoundedCornerShape(hostPalette.cardRadiusDp.dp)

    Column(
        modifier = Modifier
            .width(142.dp)
            .clip(cardShape)
            .background(if (selected) hostPalette.primary.copy(alpha = 0.16f) else hostPalette.bgSubtle)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) hostPalette.borderFocus else hostPalette.borderSubtle,
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Miniature 3:2 wireframe reflecting each theme's real KPA topology & colors
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(preview.cardRadiusDp.coerceIn(3, 10).dp))
                .background(preview.bgCanvas)
                .border(0.8.dp, preview.borderSubtle, RoundedCornerShape(preview.cardRadiusDp.coerceIn(3, 10).dp))
                .padding(4.dp)
        ) {
            when (themeId) {
                LauncherThemeId.POCKET_STAGE -> {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                        Box(Modifier.fillMaxWidth().height(7.dp).background(preview.primary.copy(alpha = 0.7f), RoundedCornerShape(3.dp)))
                        Row(Modifier.fillMaxWidth().weight(1f).padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.weight(0.45f).fillMaxHeight().background(preview.primary.copy(alpha = 0.28f), RoundedCornerShape(4.dp)))
                            Column(Modifier.weight(0.55f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                                Box(Modifier.fillMaxWidth().height(7.dp).background(preview.textPrimary.copy(alpha = 0.85f), RoundedCornerShape(2.dp)))
                                Spacer(Modifier.height(3.dp))
                                Box(Modifier.fillMaxWidth(0.7f).height(9.dp).background(preview.ctaBg, RoundedCornerShape(4.dp)))
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(5) { idx ->
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(10.dp)
                                        .background(if (idx == 2) preview.borderFocus else preview.bgElevated, RoundedCornerShape(2.dp))
                                )
                            }
                        }
                    }
                }
                LauncherThemeId.KYOTO_GALLERY -> {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(preview.borderSubtle))
                        Row(Modifier.weight(1f).fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.weight(0.46f).fillMaxHeight().background(preview.bgElevated, RoundedCornerShape(2.dp)))
                            Box(Modifier.width(1.dp).fillMaxHeight().background(preview.borderSubtle))
                            Column(Modifier.weight(0.54f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                                Box(Modifier.fillMaxWidth().height(6.dp).background(preview.textPrimary, RoundedCornerShape(1.dp)))
                                Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 2.dp).background(preview.bgElevated, RoundedCornerShape(2.dp)))
                                Box(Modifier.fillMaxWidth(0.65f).height(7.dp).background(preview.ctaBg, RoundedCornerShape(2.dp)))
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(preview.borderSubtle))
                    }
                }
                LauncherThemeId.POCKET_CAROUSEL -> {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                        Row(
                            Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(18.dp).background(preview.bgElevated, RoundedCornerShape(3.dp)))
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .background(preview.bgElevated, RoundedCornerShape(4.dp))
                                    .border(1.5.dp, preview.borderFocus, RoundedCornerShape(4.dp))
                            )
                            Box(Modifier.size(18.dp).background(preview.bgElevated, RoundedCornerShape(3.dp)))
                        }
                        Row(Modifier.fillMaxWidth().height(12.dp).background(preview.bgElevated, RoundedCornerShape(3.dp)).padding(2.dp), horizontalArrangement = Arrangement.End) {
                            Box(Modifier.width(24.dp).fillMaxHeight().background(preview.ctaBg, RoundedCornerShape(4.dp)))
                        }
                    }
                }
                LauncherThemeId.MINI_DECK -> {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Column(Modifier.width(14.dp).fillMaxHeight().background(preview.bgElevated).padding(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Box(Modifier.fillMaxWidth().height(7.dp).background(preview.bgSubtle))
                            Box(Modifier.fillMaxWidth().height(10.dp).background(preview.primary))
                            Box(Modifier.fillMaxWidth().height(7.dp).background(preview.bgSubtle))
                        }
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFF0E1014)).border(0.6.dp, preview.borderSubtle))
                                Box(Modifier.weight(1f).fillMaxHeight().background(preview.bgElevated).border(0.6.dp, preview.borderSubtle))
                            }
                            Box(Modifier.fillMaxWidth().height(9.dp).background(preview.ctaBg))
                        }
                    }
                }
                LauncherThemeId.GBA_OS_LIST -> {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Column(Modifier.weight(0.46f).fillMaxHeight().background(preview.bgElevated).padding(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Box(Modifier.fillMaxWidth().height(5.dp).background(preview.bgSubtle))
                            Box(Modifier.fillMaxWidth().height(7.dp).background(preview.primary))
                            Box(Modifier.fillMaxWidth().height(5.dp).background(preview.bgSubtle))
                            Box(Modifier.fillMaxWidth().height(5.dp).background(preview.bgSubtle))
                        }
                        Column(Modifier.weight(0.54f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(Modifier.weight(1f).fillMaxWidth().background(preview.bgElevated).border(0.8.dp, preview.borderSubtle))
                            Box(Modifier.fillMaxWidth().height(9.dp).background(preview.ctaBg))
                        }
                    }
                }
            }

            Text(
                if (themeId.isLight) "浅色" else "深色",
                color = preview.textPrimary,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(preview.bgElevated.copy(alpha = 0.9f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            )
        }

        Text(
            text = themeId.displayName,
            color = hostPalette.textPrimary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = themeId.tagline,
            color = hostPalette.textMuted,
            fontSize = 9.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FocusableSettingCard(
    focused: Boolean,
    accent: Color = Color.White,
    onFocusTap: () -> Unit,
    content: @Composable () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(palette.cardRadiusDp.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) palette.primary.copy(alpha = 0.14f) else palette.bgElevated)
            .border(
                if (focused) 1.8.dp else 0.8.dp,
                if (focused) palette.borderFocus else palette.borderSubtle,
                shape
            )
            .clickable(onClick = onFocusTap)
            .padding(11.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (focused) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.borderFocus)
                    .align(Alignment.CenterVertically)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun FocusableActionButton(
    text: String,
    primary: Boolean,
    subFocused: Boolean,
    icon: ImageVector? = null,
    textColor: Color? = null,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val borderColor = if (subFocused) palette.borderFocus else palette.borderSubtle
    if (primary) {
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = palette.ctaBg),
            border = if (subFocused) BorderStroke(1.8.dp, palette.borderFocus) else null,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.height(32.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = palette.onCta, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.onCta)
        }
    } else {
        val resolvedTextColor = textColor ?: palette.textPrimary
        OutlinedButton(
            onClick = onClick,
            border = BorderStroke(if (subFocused) 1.8.dp else 0.8.dp, borderColor),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier
                .height(32.dp)
                .then(
                    if (subFocused) Modifier.background(palette.primary.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
                    else Modifier
                )
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = resolvedTextColor)
                Spacer(Modifier.width(4.dp))
            }
            Text(text, fontSize = 11.sp, color = resolvedTextColor)
        }
    }
}

@Composable
private fun CardHeader(icon: ImageVector, title: String, tint: Color) {
    val palette = LocalLauncherPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(title, color = if (tint == MuseumTheme.AccentCyan || tint == MuseumTheme.AccentViolet) palette.primary else tint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MountStatusTile(
    title: String,
    value: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(palette.chipRadiusDp.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (active) Color(0x2210B981) else palette.bgSubtle)
            .border(0.8.dp, if (active) Color(0x8810B981) else palette.borderSubtle, shape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(title, color = palette.textMuted, fontSize = 10.sp)
        Text(
            value,
            color = if (active) palette.primary else palette.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = palette.textPrimary, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
