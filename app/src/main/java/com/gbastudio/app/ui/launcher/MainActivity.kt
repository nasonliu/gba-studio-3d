package com.gbastudio.app.ui.launcher

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.foundation.focusable
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.gbastudio.app.GbaStudioApp
import com.gbastudio.app.data.AggregatedGame
import com.gbastudio.app.data.CartridgeShellCatalog
import com.gbastudio.app.data.CartridgeShellSpec
import com.gbastudio.app.data.FamitsuCatalog
import com.gbastudio.app.data.FamitsuTier
import com.gbastudio.app.data.LauncherViewMode
import com.gbastudio.app.data.MuseumTaxonomy
import com.gbastudio.app.data.RomArtworkBundle
import com.gbastudio.app.data.RomEditionKind
import com.gbastudio.app.data.SeriesCatalog
import com.gbastudio.app.data.UserRomEntry
import com.gbastudio.app.engine.DeviceProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.gbastudio.app.ui.components.FamitsuDotBadge
import com.gbastudio.app.ui.components.FamitsuMedalBadge
import com.gbastudio.app.ui.components.FamitsuTierMedalIcon
import com.gbastudio.app.ui.components.GameVideoOrSnapPreview
import com.gbastudio.app.ui.components.GenreIconBadge
import com.gbastudio.app.ui.components.KeycapLegend
import com.gbastudio.app.ui.components.MuseumTheme
import com.gbastudio.app.ui.components.SeriesEmblemCanvas
import com.gbastudio.app.ui.components.StorageBrowseMode
import com.gbastudio.app.ui.components.StorageBrowserDialog
import com.gbastudio.app.ui.components.StudioEmblemBadge
import com.gbastudio.app.ui.components.VisualCategoryCard
import com.gbastudio.app.ui.components.YearEraBadge
import com.gbastudio.app.ui.components.tierPalette
import com.gbastudio.app.ui.emulator.EmulatorActivity
import com.gbastudio.app.ui.showcase3d.Gba3DShowcase
import com.gbastudio.app.ui.theme.LauncherThemeId
import com.gbastudio.app.ui.theme.LocalLauncherPalette
import com.gbastudio.app.ui.theme.LocalLauncherThemeId
import com.gbastudio.app.ui.theme.paletteFor
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    private val vm: LauncherViewModel by viewModels()

    private val detailGroupKeyState = mutableStateOf<String?>(null)
    private val versionPickerGroupKeyState = mutableStateOf<String?>(null)
    private val settingsVisible = mutableStateOf(false)
    private val settingsInitialSection = mutableIntStateOf(0)
    private val browserModeState = mutableStateOf<StorageBrowseMode?>(null)
    private val searchBarVisible = mutableStateOf(false)
    private val rightStickX = mutableFloatStateOf(0f)
    private val rightStickY = mutableFloatStateOf(0f)
    private val selectHeld = mutableStateOf(false)
    private val profileRev = mutableIntStateOf(0)
    private val permissionRev = mutableIntStateOf(0)
    private val isActivityResumed = mutableStateOf(true)
    private var lastDpadMoveMs = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        val app = application as GbaStudioApp

        setContent {
            val rev = profileRev.intValue
            val profile = remember(rev) { app.deviceProfile }
            LauncherScreen(
                vm = vm,
                profile = profile,
                isActivityResumed = isActivityResumed.value,
                detailGroupKey = detailGroupKeyState.value,
                versionPickerGroupKey = versionPickerGroupKeyState.value,
                showSettings = settingsVisible.value,
                settingsInitialSection = settingsInitialSection.intValue,
                browserMode = browserModeState.value,
                permissionRev = permissionRev.intValue,
                showSearch = searchBarVisible.value,
                stickVelX = rightStickX.floatValue,
                stickVelY = rightStickY.floatValue,
                onOpenDetail = { detailGroupKeyState.value = it.groupKey },
                onCloseDetail = { detailGroupKeyState.value = null },
                onOpenVersionPicker = { versionPickerGroupKeyState.value = it.groupKey },
                onCloseVersionPicker = { versionPickerGroupKeyState.value = null },
                onOpenSettings = { sec ->
                    settingsInitialSection.intValue = sec
                    settingsVisible.value = true
                },
                onCloseSettings = { settingsVisible.value = false },
                onOpenBrowser = { browserModeState.value = it },
                onCloseBrowser = { browserModeState.value = null },
                onKpaProfileChanged = { profileRev.intValue++ },
                onToggleSearch = { searchBarVisible.value = !searchBarVisible.value },
                onLaunchGame = { rom, slot -> launchGame(rom, slot) }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        isActivityResumed.value = true
        permissionRev.intValue++
        vm.refreshFromDb()
    }

    override fun onPause() {
        isActivityResumed.value = false
        super.onPause()
    }

    override fun onStop() {
        isActivityResumed.value = false
        super.onStop()
    }

    private fun launchGame(rom: UserRomEntry, loadSlot: Int? = null) {
        isActivityResumed.value = false
        (application as GbaStudioApp).uiSfx.playCartInsert()
        val intent = Intent(this, EmulatorActivity::class.java).apply {
            putExtra(EmulatorActivity.EXTRA_ROM_ID, rom.romId)
            if (loadSlot != null) {
                putExtra(EmulatorActivity.EXTRA_LOAD_SLOT, loadSlot)
            }
        }
        startActivity(intent)
    }

    private fun currentGridCols(): Int {
        val app = application as GbaStudioApp
        val dpW = resources.displayMetrics.widthPixels / resources.displayMetrics.density
        return if (dpW <= 600f || app.deviceProfile.isCompact3To2) 3 else 5
    }

    private fun currentHallGridCols(): Int {
        val app = application as GbaStudioApp
        val dpW = resources.displayMetrics.widthPixels / resources.displayMetrics.density
        return if (dpW <= 600f || app.deviceProfile.isCompact3To2) 2 else 3
    }

    private fun anyModalOpen(): Boolean {
        return detailGroupKeyState.value != null ||
            versionPickerGroupKeyState.value != null ||
            settingsVisible.value ||
            browserModeState.value != null
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BUTTON_SELECT) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                selectHeld.value = true
            } else if (event.action == KeyEvent.ACTION_UP) {
                val wasRotating = (rightStickX.floatValue != 0f || rightStickY.floatValue != 0f)
                selectHeld.value = false
                rightStickX.floatValue = 0f
                rightStickY.floatValue = 0f
                if (!wasRotating && !anyModalOpen()) {
                    searchBarVisible.value = !searchBarVisible.value
                }
            }
            return true
        }

        if (selectHeld.value && !anyModalOpen()) {
            val isDown = event.action == KeyEvent.ACTION_DOWN
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> { rightStickX.floatValue = if (isDown) -1f else 0f; return true }
                KeyEvent.KEYCODE_DPAD_RIGHT -> { rightStickX.floatValue = if (isDown) 1f else 0f; return true }
                KeyEvent.KEYCODE_DPAD_UP -> { rightStickY.floatValue = if (isDown) -1f else 0f; return true }
                KeyEvent.KEYCODE_DPAD_DOWN -> { rightStickY.floatValue = if (isDown) 1f else 0f; return true }
            }
        }

        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val app = application as GbaStudioApp
            val swapAB = app.prefs.swapConfirmAB
            val confirmKey = if (swapAB) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
            val cancelKey = if (swapAB) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B

            if (browserModeState.value != null) {
                if (event.keyCode == cancelKey || event.keyCode == KeyEvent.KEYCODE_BACK) {
                    app.uiSfx.playBack()
                    browserModeState.value = null
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
            if (versionPickerGroupKeyState.value != null) {
                if (event.keyCode == cancelKey || event.keyCode == KeyEvent.KEYCODE_BACK) {
                    app.uiSfx.playBack()
                    versionPickerGroupKeyState.value = null
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
            if (detailGroupKeyState.value != null) {
                if (event.keyCode == cancelKey || event.keyCode == KeyEvent.KEYCODE_BACK) {
                    app.uiSfx.playBack()
                    detailGroupKeyState.value = null
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
            if (settingsVisible.value) {
                if (event.keyCode == cancelKey || event.keyCode == KeyEvent.KEYCODE_BACK) {
                    app.uiSfx.playBack()
                    settingsVisible.value = false
                    return true
                }
                return super.dispatchKeyEvent(event)
            }

            // 全局顶栏切展馆大类 (L1 / R1) & 设置 (START)
            when (event.keyCode) {
                KeyEvent.KEYCODE_BUTTON_L1 -> { vm.cycleTab(-1); app.uiSfx.playFocus(); return true }
                KeyEvent.KEYCODE_BUTTON_R1 -> { vm.cycleTab(1); app.uiSfx.playFocus(); return true }
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU -> {
                    app.uiSfx.playConfirm()
                    settingsInitialSection.intValue = 0
                    settingsVisible.value = true
                    return true
                }
            }

            val curTheme = vm.launcherTheme.value
            // 第一层（分类展馆封面墙）与第二层（聚合藏品台）明确分流
            if (vm.isInHallHub()) {
                val hallCols = currentHallGridCols()
                val vStep = when (curTheme) {
                    LauncherThemeId.GBA_OS_LIST -> 1
                    LauncherThemeId.POCKET_CAROUSEL -> 1
                    else -> hallCols
                }
                val hStep = if (curTheme == LauncherThemeId.GBA_OS_LIST) 6 else 1
                when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> { vm.moveHallSelection(-hStep); app.uiSfx.playFocus(); return true }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> { vm.moveHallSelection(hStep); app.uiSfx.playFocus(); return true }
                    KeyEvent.KEYCODE_DPAD_UP -> { vm.moveHallSelection(-vStep); app.uiSfx.playFocus(); return true }
                    KeyEvent.KEYCODE_DPAD_DOWN -> { vm.moveHallSelection(vStep); app.uiSfx.playFocus(); return true }
                    confirmKey, KeyEvent.KEYCODE_ENTER -> {
                        if (vm.enterSelectedHall()) app.uiSfx.playConfirm()
                        return true
                    }
                    cancelKey, KeyEvent.KEYCODE_BACK -> {
                        if (searchBarVisible.value) {
                            searchBarVisible.value = false
                            app.uiSfx.playBack()
                            return true
                        }
                    }
                }
            } else {
                val games = vm.displayedGames.value
                val cur = games.getOrNull(vm.selectedIndex.value)
                val isListLayout = (curTheme == LauncherThemeId.GBA_OS_LIST && vm.viewMode.value == LauncherViewMode.STAGE_3D)
                val vStep = when {
                    vm.viewMode.value == LauncherViewMode.TILT_GRID -> currentGridCols()
                    else -> 1
                }
                val hStep = if (isListLayout) 6 else 1

                when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> { vm.moveSelection(-hStep); app.uiSfx.playFocus(); return true }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> { vm.moveSelection(hStep); app.uiSfx.playFocus(); return true }
                    KeyEvent.KEYCODE_DPAD_UP -> { vm.moveSelection(-vStep); app.uiSfx.playFocus(); return true }
                    KeyEvent.KEYCODE_DPAD_DOWN -> { vm.moveSelection(vStep); app.uiSfx.playFocus(); return true }
                    KeyEvent.KEYCODE_BUTTON_L2 -> { vm.cycleViewMode(-1); app.uiSfx.playConfirm(); return true }
                    KeyEvent.KEYCODE_BUTTON_R2 -> { vm.cycleViewMode(1); app.uiSfx.playConfirm(); return true }
                    confirmKey, KeyEvent.KEYCODE_ENTER -> {
                        if (cur != null) launchGame(cur.activeRom)
                        return true
                    }
                    cancelKey, KeyEvent.KEYCODE_BACK -> {
                        if (vm.exitHall()) {
                            app.uiSfx.playBack()
                            return true
                        }
                        if (searchBarVisible.value) {
                            searchBarVisible.value = false
                            app.uiSfx.playBack()
                            return true
                        }
                    }
                    KeyEvent.KEYCODE_BUTTON_Y -> {
                        if (cur != null) {
                            app.uiSfx.playConfirm()
                            detailGroupKeyState.value = cur.groupKey
                        }
                        return true
                    }
                    KeyEvent.KEYCODE_BUTTON_X -> {
                        if (cur != null) {
                            if (cur.isMultiVersion) {
                                app.uiSfx.playConfirm()
                                versionPickerGroupKeyState.value = cur.groupKey
                            } else {
                                app.uiSfx.playFavorite()
                                vm.toggleFavorite(cur)
                            }
                        }
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (anyModalOpen()) {
            return super.dispatchGenericMotionEvent(ev)
        }
        if (!selectHeld.value) {
            rightStickX.floatValue = ev.getAxisValue(MotionEvent.AXIS_Z)
            rightStickY.floatValue = ev.getAxisValue(MotionEvent.AXIS_RZ)
        }

        val now = System.currentTimeMillis()
        if (now - lastDpadMoveMs > 180L) {
            val hatX = ev.getAxisValue(MotionEvent.AXIS_HAT_X)
            val hatY = ev.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val lx = ev.getAxisValue(MotionEvent.AXIS_X)
            val ly = ev.getAxisValue(MotionEvent.AXIS_Y)

            if (selectHeld.value) {
                rightStickX.floatValue = if (abs(hatX) > 0.3f) hatX else 0f
                rightStickY.floatValue = if (abs(hatY) > 0.3f) hatY else 0f
                return true
            }

            val curTheme = vm.launcherTheme.value
            if (vm.isInHallHub()) {
                val hallCols = currentHallGridCols()
                val vStep = when (curTheme) {
                    LauncherThemeId.GBA_OS_LIST, LauncherThemeId.POCKET_CAROUSEL -> 1
                    else -> hallCols
                }
                val hStep = if (curTheme == LauncherThemeId.GBA_OS_LIST) 6 else 1
                when {
                    hatX < -0.5f || lx < -0.65f -> { vm.moveHallSelection(-hStep); lastDpadMoveMs = now; return true }
                    hatX > 0.5f || lx > 0.65f -> { vm.moveHallSelection(hStep); lastDpadMoveMs = now; return true }
                    hatY < -0.5f || ly < -0.65f -> { vm.moveHallSelection(-vStep); lastDpadMoveMs = now; return true }
                    hatY > 0.5f || ly > 0.65f -> { vm.moveHallSelection(vStep); lastDpadMoveMs = now; return true }
                }
            } else {
                val isListLayout = (curTheme == LauncherThemeId.GBA_OS_LIST && vm.viewMode.value == LauncherViewMode.STAGE_3D)
                val vStep = if (vm.viewMode.value == LauncherViewMode.TILT_GRID) currentGridCols() else 1
                val hStep = if (isListLayout) 6 else 1
                when {
                    hatX < -0.5f || lx < -0.65f -> { vm.moveSelection(-hStep); lastDpadMoveMs = now; return true }
                    hatX > 0.5f || lx > 0.65f -> { vm.moveSelection(hStep); lastDpadMoveMs = now; return true }
                    hatY < -0.5f || ly < -0.65f -> { vm.moveSelection(-vStep); lastDpadMoveMs = now; return true }
                    hatY > 0.5f || ly > 0.65f -> { vm.moveSelection(vStep); lastDpadMoveMs = now; return true }
                }
            }
        }
        return super.dispatchGenericMotionEvent(ev)
    }
}

internal fun tabIcon(tab: LibraryFilterTab): ImageVector = when (tab) {
    LibraryFilterTab.ALL -> Icons.Default.AccountBalance
    LibraryFilterTab.FAMITSU -> Icons.Default.EmojiEvents
    LibraryFilterTab.SERIES -> Icons.Default.CollectionsBookmark
    LibraryFilterTab.YEAR -> Icons.Default.CalendarMonth
    LibraryFilterTab.GENRE -> Icons.Default.Category
    LibraryFilterTab.STUDIO -> Icons.Default.Apartment
    LibraryFilterTab.FAVORITES -> Icons.Default.Star
    LibraryFilterTab.RECENT -> Icons.Default.History
    LibraryFilterTab.HACKS -> Icons.Default.Build
}

internal fun viewModeIcon(mode: LauncherViewMode): ImageVector = when (mode) {
    LauncherViewMode.STAGE_3D -> Icons.Default.ViewInAr
    LauncherViewMode.COVER_FLOW -> Icons.Default.ViewCarousel
    LauncherViewMode.TILT_GRID -> Icons.Default.GridView
    LauncherViewMode.CINEMA -> Icons.Default.Movie
}

@Composable
internal fun rememberAsyncGameCover(
    game: AggregatedGame,
    packRev: Int,
    vm: LauncherViewModel
): Bitmap? {
    val cached = remember(game.artworkRom.romId, packRev) {
        vm.peekCoverBitmap(game)
    }
    val asyncBmp by produceState<Bitmap?>(
        initialValue = cached,
        key1 = game.artworkRom.romId,
        key2 = packRev
    ) {
        value = cached ?: vm.loadCoverBitmapAsync(game)
    }
    return asyncBmp
}

@Composable
private fun LauncherScreen(
    vm: LauncherViewModel,
    profile: DeviceProfile,
    isActivityResumed: Boolean,
    detailGroupKey: String?,
    versionPickerGroupKey: String?,
    showSettings: Boolean,
    settingsInitialSection: Int,
    browserMode: StorageBrowseMode?,
    permissionRev: Int,
    showSearch: Boolean,
    stickVelX: Float,
    stickVelY: Float,
    onOpenDetail: (AggregatedGame) -> Unit,
    onCloseDetail: () -> Unit,
    onOpenVersionPicker: (AggregatedGame) -> Unit,
    onCloseVersionPicker: () -> Unit,
    onOpenSettings: (Int) -> Unit,
    onCloseSettings: () -> Unit,
    onOpenBrowser: (StorageBrowseMode) -> Unit,
    onCloseBrowser: () -> Unit,
    onKpaProfileChanged: () -> Unit,
    onToggleSearch: () -> Unit,
    onLaunchGame: (UserRomEntry, Int?) -> Unit
) {
    val aggregatedGames by vm.aggregatedGames.collectAsState()
    val games by vm.displayedGames.collectAsState()
    val hallCards by vm.hallCards.collectAsState()
    val enteredHall by vm.enteredHall.collectAsState()
    val hallIdx by vm.hallSelectedIndex.collectAsState()
    val tab by vm.activeTab.collectAsState()
    val mergeVersions by vm.mergeVersions.collectAsState()
    val query by vm.searchQuery.collectAsState()
    val mode by vm.viewMode.collectAsState()
    val activeTheme by vm.launcherTheme.collectAsState()
    val palette = remember(activeTheme) { paletteFor(activeTheme) }
    val selIdx by vm.selectedIndex.collectAsState()
    val scan by vm.scanState.collectAsState()
    val hasFolder by vm.hasRomFolder.collectAsState()
    val toast by vm.statusToast.collectAsState()
    val packRev by vm.packRevision.collectAsState()
    val extStatus by vm.externalPackStatus.collectAsState()

    val inHallHub = tab.isHallHubTab && enteredHall == null
    val context = LocalContext.current
    val app = context.applicationContext as GbaStudioApp
    var previewAudio by remember(showSettings) { mutableStateOf(app.prefs.previewVideoAudioEnabled) }

    val safRomPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) vm.selectFolderAndScan(uri)
    }
    val safVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) vm.selectVideoFolder(uri)
    }
    val safMultiPackPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            vm.mountMultiplePackFiles(uris.map { queryUriDisplayName(context, it) to it })
        }
    }
    val extImagesPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.mountImagesZip(uri)
    }
    val extVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.mountVideoZip(uri)
    }
    val extDbPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.importCatalogApkOrSqlite(uri, queryUriDisplayName(context, uri))
    }

    val safeGameIdx = if (games.isEmpty()) 0 else selIdx.coerceIn(0, games.size - 1)
    val activeGame = games.getOrNull(safeGameIdx)
    val safeHallIdx = if (hallCards.isEmpty()) 0 else hallIdx.coerceIn(0, hallCards.size - 1)
    val focusedHall = hallCards.getOrNull(safeHallIdx)

    val activeBundle by produceState<RomArtworkBundle?>(
        initialValue = activeGame?.let { vm.peekArtworkBundle(it) },
        key1 = activeGame?.artworkRom?.romId,
        key2 = packRev
    ) {
        value = if (activeGame == null) null else vm.peekArtworkBundle(activeGame) ?: vm.loadArtworkBundleAsync(activeGame)
    }
    val focusedHallCover = focusedHall?.previewGames?.firstOrNull()?.let { rememberAsyncGameCover(it, packRev, vm) }
    val activeCover: Bitmap? = if (inHallHub) focusedHallCover else activeBundle?.frontCover
    val activeSnap = activeBundle?.snap
    val activeShell = remember(activeGame?.activeRom?.romId, activeGame?.artworkRom?.shellFrontHex, packRev) {
        activeGame?.let { g ->
            val art = g.artworkRom
            CartridgeShellCatalog.resolve(
                serial = art.serial,
                baseSerial = art.baseSerial,
                isHack = g.activeRom.isHack,
                overrideFrontHex = art.shellFrontHex,
                overrideBackHex = art.shellBackHex,
                overrideMaterial = art.shellMaterial
            )
        }
    }

    val ambientBackdropBmp by produceState<Bitmap?>(
        initialValue = null,
        key1 = activeCover
    ) {
        val src = activeCover
        value = if (src == null || src.isRecycled) null else withContext(Dispatchers.Default) {
            Bitmap.createScaledBitmap(src, 24, 24, true)
        }
    }

    val detailGame = remember(detailGroupKey, aggregatedGames) {
        detailGroupKey?.let { gk -> aggregatedGames.firstOrNull { it.groupKey == gk } }
    }
    val versionPickerGame = remember(versionPickerGroupKey, aggregatedGames) {
        versionPickerGroupKey?.let { gk -> aggregatedGames.firstOrNull { it.groupKey == gk } }
    }

    LaunchedEffect(toast) {
        if (toast != null) {
            kotlinx.coroutines.delay(3600)
            vm.clearToast()
        }
    }

    val dialogOpen = (detailGame != null || versionPickerGame != null || showSettings || browserMode != null)
    val videoPlaybackActive = isActivityResumed && !dialogOpen
    val useFullBleedK1Backdrop = (
        activeTheme == LauncherThemeId.POCKET_STAGE &&
            !inHallHub &&
            mode == LauncherViewMode.STAGE_3D &&
            activeGame != null &&
            activeCover != null
        )

    CompositionLocalProvider(
        LocalLauncherThemeId provides activeTheme,
        LocalLauncherPalette provides palette
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = palette.bgCanvas) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isCompact = maxWidth <= 600.dp || profile.isCompact3To2

                // Backdrop rendering tailored to active theme
                val k1Game = activeGame
                val k1Cover = activeCover
                if (useFullBleedK1Backdrop && k1Game != null && k1Cover != null) {
                    GameVideoOrSnapPreview(
                        videoUri = k1Game.activeRom.videoUri,
                        externalVideoGameId = k1Game.artworkRom.pmGameId,
                        packRevision = packRev,
                        snapBitmap = activeSnap,
                        fallbackCover = k1Cover,
                        audioEnabled = previewAudio,
                        playbackActive = videoPlaybackActive,
                        showBadge = false,
                        showScrim = false,
                        cornerRadius = 0.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xEB101426), Color(0xBD101426), Color(0x6B101426))
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0x55101426), Color.Transparent, Color(0xDC101426))
                                )
                            )
                    )
                } else if (!palette.isLight) {
                    val backdrop = ambientBackdropBmp
                    if (backdrop != null) {
                        Image(
                            bitmap = backdrop.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.Medium,
                            modifier = Modifier.fillMaxSize().alpha(0.20f)
                        )
                    }
                    Box(
                        modifier = Modifier.fillMaxSize().background(
                            Brush.radialGradient(
                                colors = listOf(palette.primary.copy(alpha = 0.14f), palette.bgCanvas.copy(alpha = 0.88f), palette.bgCanvas)
                            )
                        )
                    )
                }

                @Composable
                fun MainStageBody(bodyModifier: Modifier) {
                    Column(
                        modifier = bodyModifier
                            .padding(
                                horizontal = if (isCompact) 9.dp else 18.dp,
                                vertical = if (isCompact) 6.dp else 10.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(if (isCompact) 5.dp else 7.dp)
                    ) {
                        if (activeTheme != LauncherThemeId.MINI_DECK) {
                            ShoulderHallTopBar(
                                tab = tab,
                                mode = mode,
                                inHallHub = inHallHub,
                                itemCountLabel = if (inHallHub) "${hallIdx + 1} / ${hallCards.size.coerceAtLeast(1)}" else "${safeGameIdx + 1} / ${games.size.coerceAtLeast(1)}",
                                profile = profile,
                                isCompact = isCompact,
                                onCycleTab = { d ->
                                    app.uiSfx.playFocus()
                                    vm.cycleTab(d)
                                },
                                onSelectTab = { t ->
                                    app.uiSfx.playFocus()
                                    vm.switchTab(t)
                                },
                                onCycleViewMode = {
                                    app.uiSfx.playConfirm()
                                    vm.cycleViewMode(1)
                                },
                                onSelectViewMode = { m ->
                                    app.uiSfx.playConfirm()
                                    vm.setViewMode(m)
                                },
                                onOpenThemes = {
                                    app.uiSfx.playConfirm()
                                    onOpenSettings(0)
                                },
                                onToggleSearch = {
                                    app.uiSfx.playFocus()
                                    onToggleSearch()
                                },
                                onOpenBrowser = {
                                    app.uiSfx.playConfirm()
                                    onOpenBrowser(StorageBrowseMode.PICK_ROM_FOLDER)
                                },
                                onOpenSettings = {
                                    app.uiSfx.playConfirm()
                                    onOpenSettings(1)
                                }
                            )
                        } else if (inHallHub || mode != LauncherViewMode.STAGE_3D) {
                            MiniDeckTelemetryBar(
                                titleLabel = if (inHallHub) {
                                    "${tab.shortLabel}展厅 · ${hallIdx + 1}/${hallCards.size.coerceAtLeast(1)}"
                                } else {
                                    "${enteredHall?.title ?: tab.shortLabel} · ${safeGameIdx + 1}/${games.size.coerceAtLeast(1)}"
                                },
                                profile = profile,
                                mode = mode,
                                onCycleViewMode = {
                                    app.uiSfx.playConfirm()
                                    vm.cycleViewMode(1)
                                }
                            )
                        }

                        val activeEnteredHall = enteredHall
                        if (!inHallHub && activeEnteredHall != null && (activeTheme != LauncherThemeId.MINI_DECK || mode != LauncherViewMode.STAGE_3D)) {
                            ThemedBreadcrumbBar(
                                tab = tab,
                                enteredHall = activeEnteredHall,
                                gameCount = games.size,
                                isCompact = isCompact,
                                onExitHall = {
                                    app.uiSfx.playBack()
                                    vm.exitHall()
                                }
                            )
                        }

                        AnimatedVisibility(visible = showSearch) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { vm.searchQuery.value = it },
                                placeholder = { Text("输入中文、全拼(bkm)、英文或游戏编号快速检索...", fontSize = 11.sp, color = palette.textMuted) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = palette.textPrimary,
                                    unfocusedTextColor = palette.textPrimary,
                                    focusedBorderColor = palette.borderFocus,
                                    unfocusedBorderColor = palette.borderSubtle
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (!hasFolder) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                                    .background(palette.bgElevated)
                                    .border(1.dp, palette.borderFocus.copy(alpha = 0.6f), RoundedCornerShape(palette.cardRadiusDp.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = palette.primary, modifier = Modifier.size(15.dp))
                                    Text(
                                        if (isCompact) "选取 TF 卡游戏目录，开启 3D 掌机展馆" else "开箱即用 · 支持直读 TF 卡与 Download 目录，自动聚合同名版本并配齐封面与金手指",
                                        color = palette.textPrimary,
                                        fontSize = if (isCompact) 10.sp else 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Button(
                                        onClick = { onOpenBrowser(StorageBrowseMode.PICK_ROM_FOLDER) },
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.ctaBg),
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
                                        modifier = Modifier.height(27.dp)
                                    ) {
                                        Text("选目录", color = palette.onCta, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { vm.autoDetectDownloadPacks() },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
                                        modifier = Modifier.height(27.dp)
                                    ) {
                                        Text("搜媒体包", fontSize = 10.sp, color = palette.primary)
                                    }
                                }
                            }
                        }

                        if (scan.isScanning) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
                                    .background(palette.bgElevated)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = palette.primary)
                                Text("索引中 (${scan.count}) · ${scan.currentFile}", color = palette.textPrimary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                LinearProgressIndicator(modifier = Modifier.weight(1f), color = palette.primary)
                            }
                        }

                        // === MAIN EXHIBITION STAGE ===
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            if (inHallHub) {
                                if (hallCards.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(tabIcon(tab), contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(34.dp))
                                            Text("当前${tab.label}暂无匹配的展馆", color = palette.textSecondary, fontSize = 13.sp)
                                        }
                                    }
                                } else {
                                    ThemedHallHubView(
                                        halls = hallCards,
                                        selectedIndex = safeHallIdx,
                                        focusedHall = focusedHall!!,
                                        packRev = packRev,
                                        isCompact = isCompact,
                                        vm = vm,
                                        onSelectHall = {
                                            app.uiSfx.playFocus()
                                            vm.setHallSelection(it)
                                        },
                                        onEnterHall = {
                                            app.uiSfx.playConfirm()
                                            vm.enterHall(it)
                                        }
                                    )
                                }
                            } else if (games.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(tabIcon(tab), contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(34.dp))
                                        Text("当前展厅暂无匹配的藏品", color = palette.textSecondary, fontSize = 13.sp)
                                    }
                                }
                            } else {
                                when (mode) {
                                    LauncherViewMode.STAGE_3D -> when (activeTheme) {
                                        LauncherThemeId.POCKET_STAGE -> K1PocketStageView(
                                            games = games,
                                            selectedIndex = safeGameIdx,
                                            activeGame = activeGame!!,
                                            artworkBundle = activeBundle,
                                            shellSpec = activeShell!!,
                                            packRev = packRev,
                                            previewAudio = previewAudio,
                                            videoPlaybackActive = videoPlaybackActive,
                                            onTogglePreviewAudio = {
                                                previewAudio = !previewAudio
                                                app.prefs.previewVideoAudioEnabled = previewAudio
                                            },
                                            stickVelX = stickVelX,
                                            stickVelY = stickVelY,
                                            show3DCanvas = !dialogOpen,
                                            isCompact = isCompact,
                                            hasAnalogSticks = profile.hasAnalogSticks,
                                            vm = vm,
                                            onSelect = {
                                                app.uiSfx.playFocus()
                                                vm.selectedIndex.value = it
                                            },
                                            onLaunch = { onLaunchGame(it, null) },
                                            onOpenVersions = {
                                                app.uiSfx.playConfirm()
                                                onOpenVersionPicker(it)
                                            },
                                            onDetail = {
                                                app.uiSfx.playConfirm()
                                                onOpenDetail(it)
                                            }
                                        )
                                        LauncherThemeId.KYOTO_GALLERY -> K2KyotoGalleryView(
                                            games = games,
                                            selectedIndex = safeGameIdx,
                                            activeGame = activeGame!!,
                                            artworkBundle = activeBundle,
                                            shellSpec = activeShell!!,
                                            packRev = packRev,
                                            previewAudio = previewAudio,
                                            videoPlaybackActive = videoPlaybackActive,
                                            onTogglePreviewAudio = {
                                                previewAudio = !previewAudio
                                                app.prefs.previewVideoAudioEnabled = previewAudio
                                            },
                                            stickVelX = stickVelX,
                                            stickVelY = stickVelY,
                                            show3DCanvas = !dialogOpen,
                                            isCompact = isCompact,
                                            hasAnalogSticks = profile.hasAnalogSticks,
                                            vm = vm,
                                            onSelect = {
                                                app.uiSfx.playFocus()
                                                vm.selectedIndex.value = it
                                            },
                                            onLaunch = { onLaunchGame(it, null) },
                                            onOpenVersions = {
                                                app.uiSfx.playConfirm()
                                                onOpenVersionPicker(it)
                                            },
                                            onDetail = {
                                                app.uiSfx.playConfirm()
                                                onOpenDetail(it)
                                            }
                                        )
                                        LauncherThemeId.POCKET_CAROUSEL -> K3PocketCarouselView(
                                            games = games,
                                            selectedIndex = safeGameIdx,
                                            activeGame = activeGame!!,
                                            artworkBundle = activeBundle,
                                            shellSpec = activeShell!!,
                                            packRev = packRev,
                                            previewAudio = previewAudio,
                                            videoPlaybackActive = videoPlaybackActive,
                                            onTogglePreviewAudio = {
                                                previewAudio = !previewAudio
                                                app.prefs.previewVideoAudioEnabled = previewAudio
                                            },
                                            stickVelX = stickVelX,
                                            stickVelY = stickVelY,
                                            show3DCanvas = !dialogOpen,
                                            isCompact = isCompact,
                                            hasAnalogSticks = profile.hasAnalogSticks,
                                            vm = vm,
                                            onSelect = {
                                                app.uiSfx.playFocus()
                                                vm.selectedIndex.value = it
                                            },
                                            onLaunch = { onLaunchGame(it, null) },
                                            onOpenVersions = {
                                                app.uiSfx.playConfirm()
                                                onOpenVersionPicker(it)
                                            },
                                            onDetail = {
                                                app.uiSfx.playConfirm()
                                                onOpenDetail(it)
                                            }
                                        )
                                        LauncherThemeId.MINI_DECK -> K4MiniDeckStageView(
                                            games = games,
                                            selectedIndex = safeGameIdx,
                                            activeGame = activeGame!!,
                                            artworkBundle = activeBundle,
                                            shellSpec = activeShell!!,
                                            packRev = packRev,
                                            previewAudio = previewAudio,
                                            videoPlaybackActive = videoPlaybackActive,
                                            onTogglePreviewAudio = {
                                                previewAudio = !previewAudio
                                                app.prefs.previewVideoAudioEnabled = previewAudio
                                            },
                                            stickVelX = stickVelX,
                                            stickVelY = stickVelY,
                                            show3DCanvas = !dialogOpen,
                                            isCompact = isCompact,
                                            hasAnalogSticks = profile.hasAnalogSticks,
                                            profile = profile,
                                            tab = tab,
                                            enteredHall = activeEnteredHall,
                                            mode = mode,
                                            onCycleViewMode = {
                                                app.uiSfx.playConfirm()
                                                vm.cycleViewMode(1)
                                            },
                                            vm = vm,
                                            onSelect = {
                                                app.uiSfx.playFocus()
                                                vm.selectedIndex.value = it
                                            },
                                            onLaunch = { onLaunchGame(it, null) },
                                            onOpenVersions = {
                                                app.uiSfx.playConfirm()
                                                onOpenVersionPicker(it)
                                            },
                                            onDetail = {
                                                app.uiSfx.playConfirm()
                                                onOpenDetail(it)
                                            }
                                        )
                                        LauncherThemeId.GBA_OS_LIST -> K5GbaOsListStageView(
                                            games = games,
                                            selectedIndex = safeGameIdx,
                                            activeGame = activeGame!!,
                                            artworkBundle = activeBundle,
                                            shellSpec = activeShell!!,
                                            packRev = packRev,
                                            previewAudio = previewAudio,
                                            videoPlaybackActive = videoPlaybackActive,
                                            onTogglePreviewAudio = {
                                                previewAudio = !previewAudio
                                                app.prefs.previewVideoAudioEnabled = previewAudio
                                            },
                                            stickVelX = stickVelX,
                                            stickVelY = stickVelY,
                                            show3DCanvas = !dialogOpen,
                                            isCompact = isCompact,
                                            hasAnalogSticks = profile.hasAnalogSticks,
                                            vm = vm,
                                            onSelect = {
                                                app.uiSfx.playFocus()
                                                vm.selectedIndex.value = it
                                            },
                                            onLaunch = { onLaunchGame(it, null) },
                                            onOpenVersions = {
                                                app.uiSfx.playConfirm()
                                                onOpenVersionPicker(it)
                                            },
                                            onDetail = {
                                                app.uiSfx.playConfirm()
                                                onOpenDetail(it)
                                            }
                                        )
                                    }
                                    LauncherViewMode.COVER_FLOW -> CoverFlow3DView(
                                        games = games,
                                        selectedIndex = safeGameIdx,
                                        activeGame = activeGame!!,
                                        activeCover = activeCover,
                                        activeSnap = activeSnap,
                                        packRev = packRev,
                                        previewAudio = previewAudio,
                                        videoPlaybackActive = videoPlaybackActive,
                                        onTogglePreviewAudio = {
                                            previewAudio = !previewAudio
                                            app.prefs.previewVideoAudioEnabled = previewAudio
                                        },
                                        isCompact = isCompact,
                                        vm = vm,
                                        onSelect = {
                                            app.uiSfx.playFocus()
                                            vm.selectedIndex.value = it
                                        },
                                        onLaunch = { onLaunchGame(it, null) },
                                        onOpenVersions = {
                                            app.uiSfx.playConfirm()
                                            onOpenVersionPicker(it)
                                        },
                                        onDetail = {
                                            app.uiSfx.playConfirm()
                                            onOpenDetail(it)
                                        }
                                    )
                                    LauncherViewMode.TILT_GRID -> TiltGridView(
                                        games = games,
                                        selectedIndex = safeGameIdx,
                                        packRev = packRev,
                                        isCompact = isCompact,
                                        vm = vm,
                                        onSelect = {
                                            app.uiSfx.playFocus()
                                            vm.selectedIndex.value = it
                                        },
                                        onLaunch = { onLaunchGame(it, null) }
                                    )
                                    LauncherViewMode.CINEMA -> CinemaShowcaseView(
                                        games = games,
                                        selectedIndex = safeGameIdx,
                                        activeGame = activeGame!!,
                                        activeCover = activeCover,
                                        activeSnap = activeSnap,
                                        packRev = packRev,
                                        previewAudio = previewAudio,
                                        videoPlaybackActive = videoPlaybackActive,
                                        onTogglePreviewAudio = {
                                            previewAudio = !previewAudio
                                            app.prefs.previewVideoAudioEnabled = previewAudio
                                        },
                                        isCompact = isCompact,
                                        vm = vm,
                                        onSelect = {
                                            app.uiSfx.playFocus()
                                            vm.selectedIndex.value = it
                                        },
                                        onLaunch = { onLaunchGame(it, null) },
                                        onDetail = {
                                            app.uiSfx.playConfirm()
                                            onOpenDetail(it)
                                        }
                                    )
                                }
                            }
                        }

                        ThemedFooterBar(
                            inHallHub = inHallHub,
                            activeGame = activeGame,
                            activeEnteredHall = activeEnteredHall,
                            hallCount = hallCards.size,
                            gameCount = games.size,
                            isCompact = isCompact,
                            hasAnalogSticks = profile.hasAnalogSticks
                        )
                    }
                }

                if (activeTheme == LauncherThemeId.MINI_DECK) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        MiniDeckLeftRail(
                            activeTab = tab,
                            isCompact = isCompact,
                            onSelectTab = { t ->
                                app.uiSfx.playFocus()
                                vm.switchTab(t)
                            },
                            onCycleTab = { d ->
                                app.uiSfx.playFocus()
                                vm.cycleTab(d)
                            },
                            onOpenThemes = {
                                app.uiSfx.playConfirm()
                                onOpenSettings(0)
                            },
                            onOpenSearch = {
                                app.uiSfx.playFocus()
                                onToggleSearch()
                            },
                            onOpenBrowser = {
                                app.uiSfx.playConfirm()
                                onOpenBrowser(StorageBrowseMode.PICK_ROM_FOLDER)
                            },
                            onOpenSettings = {
                                app.uiSfx.playConfirm()
                                onOpenSettings(1)
                            }
                        )
                        Box(Modifier.width(1.dp).fillMaxHeight().background(palette.borderSubtle))
                        MainStageBody(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    MainStageBody(Modifier.fillMaxSize())
                }

                if (toast != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 42.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.bgDialog)
                            .border(1.dp, palette.primary, RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(toast!!, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (versionPickerGame != null) {
                    VersionPickerDialog(
                        game = versionPickerGame,
                        swapAB = app.prefs.swapConfirmAB,
                        coverBitmap = rememberAsyncGameCover(versionPickerGame, packRev, vm),
                        onDismiss = onCloseVersionPicker,
                        onSelectDefault = { selected ->
                            app.uiSfx.playFocus()
                            vm.selectVersionForGroup(versionPickerGame, selected)
                        },
                        onLaunchVersion = { selected ->
                            vm.selectVersionForGroup(versionPickerGame, selected)
                            onCloseVersionPicker()
                            onLaunchGame(selected, null)
                        }
                    )
                }

                if (detailGame != null) {
                    GameDetailDialog(
                        game = detailGame,
                        onDismiss = onCloseDetail,
                        onLaunch = { r, slot ->
                            onCloseDetail()
                            onLaunchGame(r, slot)
                        },
                        onSelectVersion = { selected ->
                            app.uiSfx.playFocus()
                            vm.selectVersionForGroup(detailGame, selected)
                        },
                        onToggleFavorite = { g ->
                            app.uiSfx.playFavorite()
                            vm.toggleFavorite(g)
                        },
                        onRomUpdated = { vm.refreshFromDb() }
                    )
                }

                if (showSettings) {
                    SettingsDialog(
                        initialSectionIndex = settingsInitialSection,
                        activeTheme = activeTheme,
                        onSelectTheme = { vm.setLauncherTheme(it) },
                        activeViewMode = mode,
                        onSelectViewMode = { vm.setViewMode(it) },
                        packStatus = extStatus,
                        permissionRevision = permissionRev,
                        mergeVersions = mergeVersions,
                        onToggleMergeVersions = { vm.setMergeVersions(it) },
                        onPickRomFolder = { onOpenBrowser(StorageBrowseMode.PICK_ROM_FOLDER) },
                        onPickVideoFolder = { safVideoPicker.launch(null) },
                        onRescan = { vm.rescanCurrentFolder() },
                        onAutoDetectDownloadPacks = { vm.autoDetectDownloadPacks() },
                        onPickExtPackFolder = { onOpenBrowser(StorageBrowseMode.PICK_PACK_FOLDER) },
                        onPickExtPackFile = { onOpenBrowser(StorageBrowseMode.PICK_PACK_FILE) },
                        onPickExtMultiSaf = { safMultiPackPicker.launch(arrayOf("*/*")) },
                        onPickExtImagesZip = { extImagesPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                        onPickExtVideoZip = { extVideoPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                        onPickExtCatalogOrCheats = { extDbPicker.launch(arrayOf("*/*")) },
                        onClearExtPacks = { vm.unmountExternalPacks() },
                        onDismiss = onCloseSettings,
                        onKpaProfileChanged = onKpaProfileChanged
                    )
                }

                if (browserMode != null) {
                    StorageBrowserDialog(
                        mode = browserMode,
                        permissionRevision = permissionRev,
                        onSelectDirectory = { dir ->
                            when (browserMode) {
                                StorageBrowseMode.PICK_ROM_FOLDER -> vm.selectRomDirectoryFile(dir)
                                else -> vm.mountExternalPackDirectoryFile(dir)
                            }
                        },
                        onSelectPackFile = { f ->
                            vm.mountSinglePackFile(f)
                        },
                        onOpenSystemSafMultiFile = { safMultiPackPicker.launch(arrayOf("*/*")) },
                        onOpenSystemSafTree = { safRomPicker.launch(null) },
                        onDismiss = onCloseBrowser
                    )
                }
            }
        }
    }
}

internal fun editionBadgeColor(kind: RomEditionKind): Color = when (kind) {
    RomEditionKind.CHINESE -> Color(0xFF34D399)
    RomEditionKind.USA -> Color(0xFF38BDF8)
    RomEditionKind.JAPAN -> Color(0xFFF472B6)
    RomEditionKind.EUROPE -> Color(0xFFA78BFA)
    RomEditionKind.HACK -> Color(0xFFFBBF24)
    RomEditionKind.OTHER -> Color(0xFF94A3B8)
}

@Composable
private fun VersionPickerDialog(
    game: AggregatedGame,
    swapAB: Boolean,
    coverBitmap: Bitmap?,
    onDismiss: () -> Unit,
    onSelectDefault: (UserRomEntry) -> Unit,
    onLaunchVersion: (UserRomEntry) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val activeIdx = remember(game.groupKey, game.activeRom.romId) {
        game.versions.indexOfFirst { it.rom.romId == game.activeRom.romId }.coerceAtLeast(0)
    }
    var focusedIdx by remember(game.groupKey) { mutableIntStateOf(activeIdx) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints {
            val isCompact = maxWidth <= 620.dp
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (isCompact) 0.92f else 0.68f)
                    .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                    .background(palette.bgDialog)
                    .border(1.2.dp, palette.borderFocus, RoundedCornerShape(palette.cardRadiusDp.dp))
                    .padding(if (isCompact) 12.dp else 18.dp)
                    .focusRequester(focusRequester)
                    .focusable()
                    .onPreviewKeyEvent { ke ->
                        val native = ke.nativeKeyEvent
                        if (native.action == KeyEvent.ACTION_DOWN) {
                            val confirmCode = if (swapAB) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
                            val cancelCode = if (swapAB) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B
                            when (native.keyCode) {
                                KeyEvent.KEYCODE_DPAD_UP -> {
                                    if (game.versions.isNotEmpty()) {
                                        focusedIdx = (focusedIdx - 1 + game.versions.size) % game.versions.size
                                    }
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_DOWN -> {
                                    if (game.versions.isNotEmpty()) {
                                        focusedIdx = (focusedIdx + 1) % game.versions.size
                                    }
                                    true
                                }
                                confirmCode, KeyEvent.KEYCODE_ENTER -> {
                                    game.versions.getOrNull(focusedIdx)?.let { onLaunchVersion(it.rom) }
                                    true
                                }
                                cancelCode, KeyEvent.KEYCODE_BACK -> {
                                    onDismiss()
                                    true
                                }
                                else -> false
                            }
                        } else false
                    },
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
                                .background(palette.bgSubtle)
                        ) {
                            if (coverBitmap != null) {
                                Image(
                                    bitmap = coverBitmap.asImageBitmap(),
                                    contentDescription = game.displayTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Column {
                            Text(
                                "${game.displayTitle} · 版本选择",
                                color = palette.textPrimary,
                                fontSize = if (isCompact) 14.sp else 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "共收录 ${game.versionCount} 个版本 · A 直接启动选中版 / B 返回",
                                color = palette.textSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("关闭", color = palette.textPrimary, fontSize = 11.sp)
                    }
                }

                game.versions.forEachIndexed { idx, ver ->
                    val isFocused = idx == focusedIdx
                    val isCurrActive = ver.rom.romId == game.activeRom.romId
                    val edCol = editionBadgeColor(ver.edition)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
                            .background(if (isFocused) palette.primary.copy(alpha = 0.16f) else palette.bgElevated)
                            .border(
                                if (isFocused) 1.5.dp else 0.8.dp,
                                if (isFocused) palette.borderFocus else palette.borderSubtle,
                                RoundedCornerShape(palette.chipRadiusDp.dp)
                            )
                            .clickable {
                                focusedIdx = idx
                                onSelectDefault(ver.rom)
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            ver.edition.badgeLabel,
                            color = Color(0xFF0A0D14),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .background(edCol, RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                ver.rom.fileName,
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${ver.versionTag}${if (isCurrActive) " · 当前默认" else ""}",
                                color = if (isCurrActive) palette.primary else palette.textMuted,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                        Button(
                            onClick = { onLaunchVersion(ver.rom) },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.ctaBg),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("启动", color = palette.onCta, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverFlow3DView(
    games: List<AggregatedGame>,
    selectedIndex: Int,
    activeGame: AggregatedGame,
    activeCover: Bitmap?,
    activeSnap: Bitmap?,
    packRev: Int,
    previewAudio: Boolean,
    videoPlaybackActive: Boolean,
    onTogglePreviewAudio: () -> Unit,
    isCompact: Boolean,
    vm: LauncherViewModel,
    onSelect: (Int) -> Unit,
    onLaunch: (UserRomEntry) -> Unit,
    onOpenVersions: (AggregatedGame) -> Unit,
    onDetail: (AggregatedGame) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        listState.animateScrollToItem((selectedIndex - if (isCompact) 1 else 2).coerceAtLeast(0))
    }

    val cardSize = if (isCompact) 118.dp else 166.dp
    val activeAward = activeGame.famitsuAward

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        LazyRow(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = if (isCompact) 120.dp else 180.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 12.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            itemsIndexed(games, key = { _, g -> g.groupKey }) { idx, item ->
                val dist = idx - selectedIndex
                val isSel = dist == 0
                val rotY by animateFloatAsState(
                    targetValue = (dist * -24f).coerceIn(-48f, 48f),
                    animationSpec = tween(260),
                    label = "rotY"
                )
                val scale by animateFloatAsState(
                    targetValue = if (isSel) 1.15f else maxOf(0.76f, 1.0f - abs(dist) * 0.1f),
                    animationSpec = tween(260),
                    label = "scale"
                )
                val bmp = rememberAsyncGameCover(item, packRev, vm)
                val aw = item.famitsuAward

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(cardSize + 6.dp)
                        .graphicsLayer {
                            rotationY = rotY
                            scaleX = scale
                            scaleY = scale
                            cameraDistance = 14f * density
                        }
                        .clickable { if (isSel) onLaunch(item.activeRom) else onSelect(idx) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(cardSize)
                            .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                            .background(palette.bgElevated)
                            .border(
                                if (isSel) 2.5.dp else 1.dp,
                                if (isSel) palette.borderFocus else palette.borderSubtle,
                                RoundedCornerShape(palette.cardRadiusDp.dp)
                            )
                    ) {
                        if (bmp != null) {
                            Image(bitmap = bmp.asImageBitmap(), contentDescription = item.displayTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                        if (aw != null) {
                            FamitsuDotBadge(
                                award = aw,
                                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp)
                            )
                        }
                        if (item.isMultiVersion) {
                            Text(
                                "${item.versionCount}版本",
                                color = palette.onPrimary,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(5.dp)
                                    .background(palette.primary, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCompact) 66.dp else 86.dp)
                .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                .background(palette.bgElevated)
                .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(palette.cardRadiusDp.dp))
                .padding(if (isCompact) 7.dp else 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activeCover != null) {
                GameVideoOrSnapPreview(
                    videoUri = activeGame.activeRom.videoUri,
                    externalVideoGameId = activeGame.artworkRom.pmGameId,
                    packRevision = packRev,
                    snapBitmap = activeSnap,
                    fallbackCover = activeCover,
                    audioEnabled = previewAudio,
                    playbackActive = videoPlaybackActive,
                    onToggleAudio = onTogglePreviewAudio,
                    showBadge = false,
                    cornerRadius = palette.chipRadiusDp.dp,
                    modifier = Modifier.width(if (isCompact) 80.dp else 112.dp).fillMaxHeight()
                )
            } else {
                Box(
                    modifier = Modifier
                        .width(if (isCompact) 80.dp else 112.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
                        .background(palette.bgSubtle)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        activeGame.displayTitle,
                        color = palette.textPrimary,
                        fontSize = if (isCompact) 13.sp else 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    BadgeTag(activeGame.activeEdition.badgeLabel, editionBadgeColor(activeGame.activeEdition))
                    if (activeAward != null) FamitsuMedalBadge(award = activeAward, compact = true)
                }
                Text(
                    listOfNotNull(
                        activeGame.resolvedSeries.takeIf { it.isNotBlank() },
                        activeGame.resolvedGenre.label,
                        activeGame.releaseYear.takeIf { it.isNotBlank() }
                    ).joinToString(" · "),
                    color = palette.textSecondary, fontSize = if (isCompact) 10.sp else 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (activeGame.isMultiVersion) {
                OutlinedButton(
                    onClick = { onOpenVersions(activeGame) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(if (isCompact) 30.dp else 34.dp)
                ) { Text("${activeGame.versionCount}版(X)", fontSize = 10.sp, color = palette.primary) }
            }
            OutlinedButton(
                onClick = { onDetail(activeGame) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.height(if (isCompact) 30.dp else 34.dp)
            ) { Text("档案", fontSize = 11.sp, color = palette.textPrimary) }
            Button(
                onClick = { onLaunch(activeGame.activeRom) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.ctaBg),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                modifier = Modifier.height(if (isCompact) 30.dp else 34.dp)
            ) { Text("启动", color = palette.onCta, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun TiltGridView(
    games: List<AggregatedGame>,
    selectedIndex: Int,
    packRev: Int,
    isCompact: Boolean,
    vm: LauncherViewModel,
    onSelect: (Int) -> Unit,
    onLaunch: (UserRomEntry) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val gridState = rememberLazyGridState()
    LaunchedEffect(selectedIndex) {
        if (selectedIndex in games.indices) {
            gridState.animateScrollToItem(selectedIndex)
        }
    }
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(if (isCompact) 3 else 5),
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp)
    ) {
        itemsIndexed(games, key = { _, g -> g.groupKey }) { idx, item ->
            val isSel = idx == selectedIndex
            val bmp = rememberAsyncGameCover(item, packRev, vm)
            val aw = item.famitsuAward
            val scale by animateFloatAsState(if (isSel) 1.05f else 1.0f, label = "gridScale")
            Column(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        rotationX = if (isSel) 4f else 0f
                    }
                    .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                    .background(if (isSel) palette.primary.copy(alpha = 0.16f) else palette.bgElevated)
                    .border(
                        if (isSel) 2.dp else 0.8.dp,
                        if (isSel) palette.borderFocus else palette.borderSubtle,
                        RoundedCornerShape(palette.cardRadiusDp.dp)
                    )
                    .clickable { if (isSel) onLaunch(item.activeRom) else onSelect(idx) }
                    .padding(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape((palette.cardRadiusDp - 2).coerceAtLeast(2).dp))
                        .background(palette.bgSubtle)
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = item.displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (item.isMultiVersion) {
                        Text(
                            "${item.versionCount}版",
                            color = palette.onPrimary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(4.dp)
                                .background(palette.primary, RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                    if (aw != null) {
                        FamitsuDotBadge(award = aw, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    item.displayTitle,
                    color = if (isSel) palette.textPrimary else palette.textSecondary,
                    fontSize = if (isCompact) 10.sp else 11.sp,
                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CinemaShowcaseView(
    games: List<AggregatedGame>,
    selectedIndex: Int,
    activeGame: AggregatedGame,
    activeCover: Bitmap?,
    activeSnap: Bitmap?,
    packRev: Int,
    previewAudio: Boolean,
    videoPlaybackActive: Boolean,
    onTogglePreviewAudio: () -> Unit,
    isCompact: Boolean,
    vm: LauncherViewModel,
    onSelect: (Int) -> Unit,
    onLaunch: (UserRomEntry) -> Unit,
    onDetail: (AggregatedGame) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val activeAward = activeGame.famitsuAward
    val genre = activeGame.resolvedGenre
    val activeRom = activeGame.activeRom

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(if (isCompact) 5.dp else 8.dp)) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
                .background(palette.bgElevated)
                .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(palette.cardRadiusDp.dp))
        ) {
            if (activeCover != null) {
                GameVideoOrSnapPreview(
                    videoUri = activeRom.videoUri,
                    externalVideoGameId = activeGame.artworkRom.pmGameId,
                    packRevision = packRev,
                    snapBitmap = activeSnap,
                    fallbackCover = activeCover,
                    audioEnabled = previewAudio,
                    playbackActive = videoPlaybackActive,
                    onToggleAudio = onTogglePreviewAudio,
                    cornerRadius = palette.cardRadiusDp.dp,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(listOf(Color(0xDD060913), Color(0x66060913), Color.Transparent))
                )
            )
            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(if (isCompact) 12.dp else 20.dp).fillMaxWidth(if (isCompact) 0.74f else 0.56f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BadgeTag(activeGame.activeEdition.badgeLabel, editionBadgeColor(activeGame.activeEdition))
                    if (activeAward != null) FamitsuMedalBadge(award = activeAward, compact = true)
                    GenreIconBadge(genre = genre, size = 18.dp)
                    Text(genre.label, color = Color(0xFF7DD3FC), fontSize = 10.sp)
                }
                Text(activeGame.displayTitle, color = Color.White, fontSize = if (isCompact) 17.sp else 23.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (activeRom.description.isNotBlank()) {
                    Text(activeRom.description, color = Color(0xFFE2E8F0), fontSize = if (isCompact) 10.sp else 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 2.dp)) {
                    Button(
                        onClick = { onLaunch(activeRom) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.ctaBg),
                        modifier = Modifier.height(if (isCompact) 32.dp else 36.dp)
                    ) { Text("立即游玩", color = palette.onCta, fontSize = if (isCompact) 11.sp else 12.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = { onDetail(activeGame) },
                        modifier = Modifier.height(if (isCompact) 32.dp else 36.dp)
                    ) { Text("档案与金手指", color = Color.White, fontSize = if (isCompact) 11.sp else 12.sp) }
                }
            }
        }
        BottomCarouselStrip(games, selectedIndex, packRev, isCompact, vm, onSelect, onLaunch)
    }
}

@Composable
private fun BottomCarouselStrip(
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
        rowState.animateScrollToItem((selectedIndex - if (isCompact) 2 else 3).coerceAtLeast(0))
    }
    val h = if (isCompact) 54.dp else 72.dp
    LazyRow(
        state = rowState,
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(palette.cardRadiusDp.dp))
            .background(palette.bgElevated)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .height(h),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(games, key = { _, g -> g.groupKey }) { idx, item ->
            val isSel = idx == selectedIndex
            val bmp = rememberAsyncGameCover(item, packRev, vm)
            val aw = item.famitsuAward
            Box(
                modifier = Modifier
                    .size(if (isSel) h - 2.dp else h - 10.dp)
                    .clip(RoundedCornerShape(palette.chipRadiusDp.dp))
                    .background(palette.bgSubtle)
                    .border(
                        if (isSel) 2.dp else 0.8.dp,
                        if (isSel) palette.borderFocus else palette.borderSubtle,
                        RoundedCornerShape(palette.chipRadiusDp.dp)
                    )
                    .clickable { if (isSel) onLaunch(item.activeRom) else onSelect(idx) }
            ) {
                if (bmp != null) {
                    Image(bitmap = bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                if (item.isMultiVersion) {
                    Text(
                        "${item.versionCount}",
                        color = palette.onPrimary,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(2.dp)
                            .background(palette.primary, RoundedCornerShape(3.dp))
                            .padding(horizontal = 3.dp)
                    )
                }
                if (aw != null) {
                    FamitsuDotBadge(award = aw, modifier = Modifier.align(Alignment.TopEnd).padding(2.dp))
                }
            }
        }
    }
}

@Composable
internal fun BadgeTag(text: String, color: Color) {
    Text(
        text = text,
        color = Color(0xFF0A0D14),
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(color, RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    )
}

private fun queryUriDisplayName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val name = c.getString(0)
                if (!name.isNullOrBlank()) return name
            }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "external_pack.sqlite"
}
