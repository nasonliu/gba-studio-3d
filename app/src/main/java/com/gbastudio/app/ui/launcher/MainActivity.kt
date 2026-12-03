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
import com.gbastudio.app.data.PixelCoverGenerator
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
import com.gbastudio.app.ui.showcase3d.Voxel3DShowcase
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    private val vm: LauncherViewModel by viewModels()

    private val detailGroupKeyState = mutableStateOf<String?>(null)
    private val versionPickerGroupKeyState = mutableStateOf<String?>(null)
    private val settingsVisible = mutableStateOf(false)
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
                browserMode = browserModeState.value,
                permissionRev = permissionRev.intValue,
                showSearch = searchBarVisible.value,
                stickVelX = rightStickX.floatValue,
                stickVelY = rightStickY.floatValue,
                onOpenDetail = { detailGroupKeyState.value = it.groupKey },
                onCloseDetail = { detailGroupKeyState.value = null },
                onOpenVersionPicker = { versionPickerGroupKeyState.value = it.groupKey },
                onCloseVersionPicker = { versionPickerGroupKeyState.value = null },
                onOpenSettings = { settingsVisible.value = true },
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
                    settingsVisible.value = true
                    return true
                }
            }

            // 第一层（分类展馆封面墙）与第二层（聚合藏品台）明确分流
            if (vm.isInHallHub()) {
                val hallCols = currentHallGridCols()
                when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> { vm.moveHallSelection(-1); app.uiSfx.playFocus(); return true }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> { vm.moveHallSelection(1); app.uiSfx.playFocus(); return true }
                    KeyEvent.KEYCODE_DPAD_UP -> { vm.moveHallSelection(-hallCols); app.uiSfx.playFocus(); return true }
                    KeyEvent.KEYCODE_DPAD_DOWN -> { vm.moveHallSelection(hallCols); app.uiSfx.playFocus(); return true }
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
                val cols = if (vm.viewMode.value == LauncherViewMode.TILT_GRID) currentGridCols() else 1

                when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> { vm.moveSelection(-1); app.uiSfx.playFocus(); return true }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> { vm.moveSelection(1); app.uiSfx.playFocus(); return true }
                    KeyEvent.KEYCODE_DPAD_UP -> { vm.moveSelection(-cols); app.uiSfx.playFocus(); return true }
                    KeyEvent.KEYCODE_DPAD_DOWN -> { vm.moveSelection(cols); app.uiSfx.playFocus(); return true }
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

            if (vm.isInHallHub()) {
                val hallCols = currentHallGridCols()
                when {
                    hatX < -0.5f || lx < -0.65f -> { vm.moveHallSelection(-1); lastDpadMoveMs = now; return true }
                    hatX > 0.5f || lx > 0.65f -> { vm.moveHallSelection(1); lastDpadMoveMs = now; return true }
                    hatY < -0.5f || ly < -0.65f -> { vm.moveHallSelection(-hallCols); lastDpadMoveMs = now; return true }
                    hatY > 0.5f || ly > 0.65f -> { vm.moveHallSelection(hallCols); lastDpadMoveMs = now; return true }
                }
            } else {
                val cols = if (vm.viewMode.value == LauncherViewMode.TILT_GRID) currentGridCols() else 1
                when {
                    hatX < -0.5f || lx < -0.65f -> { vm.moveSelection(-1); lastDpadMoveMs = now; return true }
                    hatX > 0.5f || lx > 0.65f -> { vm.moveSelection(1); lastDpadMoveMs = now; return true }
                    hatY < -0.5f || ly < -0.65f -> { vm.moveSelection(-cols); lastDpadMoveMs = now; return true }
                    hatY > 0.5f || ly > 0.65f -> { vm.moveSelection(cols); lastDpadMoveMs = now; return true }
                }
            }
        }
        return super.dispatchGenericMotionEvent(ev)
    }
}

private fun tabIcon(tab: LibraryFilterTab): ImageVector = when (tab) {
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

private fun viewModeIcon(mode: LauncherViewMode): ImageVector = when (mode) {
    LauncherViewMode.STAGE_3D -> Icons.Default.ViewInAr
    LauncherViewMode.COVER_FLOW -> Icons.Default.ViewCarousel
    LauncherViewMode.TILT_GRID -> Icons.Default.GridView
    LauncherViewMode.CINEMA -> Icons.Default.Movie
}

@Composable
private fun rememberAsyncGameCover(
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
private fun rememberAsyncHallPixelCover(hall: MuseumHallCard): Bitmap? {
    val cached = remember(hall.id, hall.pixelSubtitle, hall.accentArgb) {
        PixelCoverGenerator.peekHallPixelCover(
            voxelKey = hall.voxelKey,
            title = hall.title,
            subtitle = hall.pixelSubtitle,
            accentArgb = hall.accentArgb.toInt()
        )
    }
    val asyncBmp by produceState<Bitmap?>(
        initialValue = cached,
        key1 = hall.id,
        key2 = hall.pixelSubtitle
    ) {
        value = cached ?: withContext(Dispatchers.Default) {
            PixelCoverGenerator.getHallPixelCover(
                voxelKey = hall.voxelKey,
                title = hall.title,
                subtitle = hall.pixelSubtitle,
                accentArgb = hall.accentArgb.toInt()
            )
        }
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
    browserMode: StorageBrowseMode?,
    permissionRev: Int,
    showSearch: Boolean,
    stickVelX: Float,
    stickVelY: Float,
    onOpenDetail: (AggregatedGame) -> Unit,
    onCloseDetail: () -> Unit,
    onOpenVersionPicker: (AggregatedGame) -> Unit,
    onCloseVersionPicker: () -> Unit,
    onOpenSettings: () -> Unit,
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
    val focusedHallCover = focusedHall?.let { rememberAsyncHallPixelCover(it) }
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

    Surface(modifier = Modifier.fillMaxSize(), color = MuseumTheme.ObsidianBg) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isCompact = maxWidth <= 600.dp || profile.isCompact3To2
            val tabRowState = rememberLazyListState()
            LaunchedEffect(tab) {
                tabRowState.animateScrollToItem(LibraryFilterTab.entries.indexOf(tab).coerceAtLeast(0))
            }

            // Ultra-lightweight 24x24 bilinear spotlight (eliminates 56dp blur GPU stall during transitions)
            val backdrop = ambientBackdropBmp
            if (backdrop != null) {
                Image(
                    bitmap = backdrop.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier.fillMaxSize().alpha(0.28f)
                )
            }
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x55121C36), Color(0xD6060911), Color(0xF805070D))
                    )
                )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (isCompact) 10.dp else 20.dp, vertical = if (isCompact) 7.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (isCompact) 5.dp else 7.dp)
            ) {
                // === SINGLE-ROW CONSOLE TOP HUD ===
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Brand Emblem + KPA Indicator
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(if (isCompact) 26.dp else 30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Brush.linearGradient(listOf(MuseumTheme.AccentViolet, MuseumTheme.AccentCyan)))
                        ) {
                            Text("GBA", color = Color.White, fontWeight = FontWeight.Black, fontSize = 9.sp)
                        }
                        if (profile.isKonkrPocketAdvance) {
                            Text(
                                "4×",
                                color = MuseumTheme.AccentCyan,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color(0x2838BDF8))
                                    .border(0.8.dp, Color(0x6638BDF8), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }

                    // Scrollable Icon-Led Hall Rail
                    LazyRow(
                        state = tabRowState,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(LibraryFilterTab.entries) { t ->
                            val isSel = t == tab
                            val tintCol = when {
                                t == LibraryFilterTab.FAMITSU && isSel -> Color(0xFFFBBF24)
                                isSel -> Color(0xFF38BDF8)
                                else -> Color(0xFF94A3B8)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSel) Brush.horizontalGradient(
                                            if (t == LibraryFilterTab.FAMITSU) {
                                                listOf(Color(0xFFF59E0B), Color(0xFFD97706))
                                            } else {
                                                listOf(MuseumTheme.AccentViolet, Color(0xFF0284C7))
                                            }
                                        ) else Brush.horizontalGradient(listOf(Color(0x20FFFFFF), Color(0x14FFFFFF)))
                                    )
                                    .border(
                                        0.8.dp,
                                        if (isSel) Color.White.copy(alpha = 0.45f) else MuseumTheme.GlassBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        app.uiSfx.playFocus()
                                        vm.switchTab(t)
                                    }
                                    .padding(horizontal = if (isCompact) 8.dp else 10.dp, vertical = if (isCompact) 4.dp else 5.dp)
                            ) {
                                Icon(
                                    imageVector = tabIcon(t),
                                    contentDescription = null,
                                    tint = if (isSel) Color.White else tintCol,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (isCompact) t.shortLabel else t.label,
                                    color = if (isSel) Color.White else Color(0xFFCBD5E1),
                                    fontSize = if (isCompact) 10.sp else 11.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // View Switcher (in Layer 2) + 3 Clean Circular HUD Buttons
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (!inHallHub) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x22FFFFFF))
                                    .border(0.8.dp, MuseumTheme.GlassBorder, RoundedCornerShape(14.dp))
                                    .padding(2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                LauncherViewMode.entries.forEach { vmItem ->
                                    val isActiveMode = vmItem == mode
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(if (isCompact) 22.dp else 26.dp)
                                            .clip(CircleShape)
                                            .background(if (isActiveMode) MuseumTheme.AccentCyan else Color.Transparent)
                                            .clickable {
                                                app.uiSfx.playConfirm()
                                                vm.setViewMode(vmItem)
                                            }
                                    ) {
                                        Icon(
                                            imageVector = viewModeIcon(vmItem),
                                            contentDescription = vmItem.label,
                                            tint = if (isActiveMode) Color(0xFF04141D) else Color(0xFFCBD5E1),
                                            modifier = Modifier.size(if (isCompact) 13.dp else 15.dp)
                                        )
                                    }
                                }
                            }
                        }

                        HudCircleButton(Icons.Default.Search, "搜索", Color.White, isCompact) {
                            app.uiSfx.playFocus()
                            onToggleSearch()
                        }
                        HudCircleButton(Icons.Default.SdStorage, "TF 卡/目录", Color(0xFFFBBF24), isCompact) {
                            app.uiSfx.playConfirm()
                            onOpenBrowser(StorageBrowseMode.PICK_ROM_FOLDER)
                        }
                        HudCircleButton(Icons.Default.Settings, "设置", Color(0xFF7DD3FC), isCompact) {
                            app.uiSfx.playConfirm()
                            onOpenSettings()
                        }
                    }
                }

                // === LAYER 2 BREADCRUMB WHEN INSIDE AN ENTERED HALL ===
                val activeEnteredHall = enteredHall
                if (!inHallHub && activeEnteredHall != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MuseumTheme.ObsidianPanel)
                            .border(0.8.dp, Color(activeEnteredHall.accentArgb).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "‹ 返回${tab.shortLabel}展厅 (B)",
                                color = Color.White,
                                fontSize = if (isCompact) 10.sp else 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x3338BDF8))
                                    .border(0.8.dp, MuseumTheme.AccentCyan.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                    .clickable {
                                        app.uiSfx.playBack()
                                        vm.exitHall()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                            Text(
                                activeEnteredHall.title,
                                color = Color(activeEnteredHall.accentArgb),
                                fontSize = if (isCompact) 12.sp else 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!isCompact) {
                                Text(
                                    activeEnteredHall.subtitle,
                                    color = Color(0xFF94A3B8),
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )
                            }
                        }
                        Text(
                            "共 ${games.size} 款藏品",
                            color = Color(0xFFCBD5E1),
                            fontSize = if (isCompact) 10.sp else 11.sp
                        )
                    }
                }

                AnimatedVisibility(visible = showSearch) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { vm.searchQuery.value = it },
                        placeholder = { Text("输入中文、全拼(bkm)、英文或游戏编号快速检索...", fontSize = 11.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = MuseumTheme.AccentCyan,
                            unfocusedBorderColor = MuseumTheme.GlassBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // === SLEEK ONBOARDING CARD (when no ROM folder selected yet) ===
                if (!hasFolder) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0x447C4DFF), Color(0x330284C7))))
                            .border(1.dp, Color(0x5538BDF8), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(16.dp))
                            Text(
                                if (isCompact) "选取 TF 卡游戏目录，即刻唤醒 3D 掌机博物馆" else "开箱即用 · 支持直读 TF 卡与 Download 目录，自动聚合同名版本并配齐封面与金手指",
                                color = Color.White,
                                fontSize = if (isCompact) 10.sp else 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { onOpenBrowser(StorageBrowseMode.PICK_ROM_FOLDER) },
                                colors = ButtonDefaults.buttonColors(containerColor = MuseumTheme.AccentViolet),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 3.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("选游戏目录", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { vm.autoDetectDownloadPacks() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("搜媒体包", fontSize = 10.sp, color = Color(0xFF7DD3FC))
                            }
                        }
                    }
                }

                if (scan.isScanning) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MuseumTheme.ObsidianPanel)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = MuseumTheme.AccentCyan)
                        Text("索引中 (${scan.count}) · ${scan.currentFile}", color = Color(0xFF7DD3FC), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        LinearProgressIndicator(modifier = Modifier.weight(1f), color = MuseumTheme.AccentViolet)
                    }
                }

                // === MAIN EXHIBITION STAGE (LAYER 1 HALL HUB vs LAYER 2 GAME STAGE) ===
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (inHallHub) {
                        if (hallCards.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(tabIcon(tab), contentDescription = null, tint = Color(0xFF475569), modifier = Modifier.size(34.dp))
                                    Text("当前${tab.label}暂无匹配的展馆", color = Color(0xFF94A3B8), fontSize = 13.sp)
                                }
                            }
                        } else {
                            HallHubView(
                                halls = hallCards,
                                selectedIndex = safeHallIdx,
                                focusedHall = focusedHall!!,
                                show3DCanvas = !dialogOpen,
                                stickVelX = stickVelX,
                                stickVelY = stickVelY,
                                isCompact = isCompact,
                                hasAnalogSticks = profile.hasAnalogSticks,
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
                                Icon(tabIcon(tab), contentDescription = null, tint = Color(0xFF475569), modifier = Modifier.size(34.dp))
                                Text("当前展厅暂无匹配的藏品", color = Color(0xFF94A3B8), fontSize = 13.sp)
                            }
                        }
                    } else {
                        when (mode) {
                            LauncherViewMode.STAGE_3D -> Stage3DView(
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

                // === CONSOLE KEYCAP FOOTER BAR ===
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (inHallHub) {
                            item { KeycapLegend("A", "进入展馆") }
                            item { KeycapLegend("方向", "选展馆") }
                            item { KeycapLegend("L1/R1", "切分类") }
                            if (!isCompact && !profile.hasAnalogSticks) {
                                item { KeycapLegend("SEL+方向", "转体素") }
                            }
                            item { KeycapLegend("START", "设置") }
                        } else {
                            item { KeycapLegend("A", "启动") }
                            if (activeGame?.isMultiVersion == true) {
                                item { KeycapLegend("X", "换版本(${activeGame.versionCount})") }
                            } else {
                                item { KeycapLegend("X", "收藏") }
                            }
                            item { KeycapLegend("Y", "档案") }
                            if (activeEnteredHall != null) {
                                item { KeycapLegend("B", "返回展馆") }
                            }
                            item { KeycapLegend("L1/R1", "展馆") }
                            item { KeycapLegend("L2/R2", "视图") }
                            if (!isCompact && !profile.hasAnalogSticks) {
                                item { KeycapLegend("SEL+方向", "转3D") }
                            }
                            item { KeycapLegend("START", "设置") }
                        }
                    }
                    Text(
                        if (inHallHub) "${hallCards.size} 个展馆" else "${games.size} 款藏品",
                        color = Color(0xFF7DD3FC),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (toast != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 42.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xEE0B101D))
                        .border(1.dp, MuseumTheme.AccentCyan, RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(toast!!, color = Color.White, fontSize = 11.sp)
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

@Composable
private fun HudCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    isCompact: Boolean,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(if (isCompact) 26.dp else 30.dp)
            .clip(CircleShape)
            .background(Color(0x24FFFFFF))
            .border(0.8.dp, MuseumTheme.GlassBorder, CircleShape)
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

private fun editionBadgeColor(kind: RomEditionKind): Color = when (kind) {
    RomEditionKind.CHINESE -> Color(0xFF34D399)
    RomEditionKind.USA -> Color(0xFF38BDF8)
    RomEditionKind.JAPAN -> Color(0xFFF472B6)
    RomEditionKind.EUROPE -> Color(0xFFA78BFA)
    RomEditionKind.HACK -> Color(0xFFFBBF24)
    RomEditionKind.OTHER -> Color(0xFF94A3B8)
}

@Composable
private fun HallHubView(
    halls: List<MuseumHallCard>,
    selectedIndex: Int,
    focusedHall: MuseumHallCard,
    show3DCanvas: Boolean,
    stickVelX: Float,
    stickVelY: Float,
    isCompact: Boolean,
    hasAnalogSticks: Boolean,
    vm: LauncherViewModel,
    onSelectHall: (Int) -> Unit,
    onEnterHall: (MuseumHallCard) -> Unit
) {
    val gridState = rememberLazyGridState()
    LaunchedEffect(selectedIndex) {
        if (selectedIndex in halls.indices) {
            gridState.animateScrollToItem(selectedIndex)
        }
    }
    val accentCol = Color(focusedHall.accentArgb)
    val cols = if (isCompact) 2 else 3

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 16.dp)
    ) {
        // Left: Rotating 3D Voxel Pedestal + Hall Spotlight Card
        Column(
            modifier = Modifier
                .weight(if (isCompact) 0.44f else 0.40f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.radialGradient(listOf(accentCol.copy(alpha = 0.28f), MuseumTheme.ObsidianPanel)))
                    .border(0.8.dp, accentCol.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            ) {
                if (show3DCanvas) {
                    Voxel3DShowcase(
                        voxelKey = focusedHall.voxelKey,
                        stickVelX = stickVelX,
                        stickVelY = stickVelY,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Text(
                    focusedHall.badgeLabel,
                    color = Color(0xFF0A0D14),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(accentCol, RoundedCornerShape(5.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                Text(
                    if (hasAnalogSticks) "右摇杆 / 触屏旋转 3D 体素" else "拖拽 / SEL+方向 旋转体素",
                    color = Color(0x99CBD5E1),
                    fontSize = 9.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MuseumTheme.ObsidianPanel)
                    .border(0.8.dp, MuseumTheme.GlassBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = if (isCompact) 10.dp else 12.dp, vertical = if (isCompact) 8.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            focusedHall.title,
                            color = Color.White,
                            fontSize = if (isCompact) 15.sp else 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            focusedHall.subtitle,
                            color = accentCol,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        "${focusedHall.count} 作",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(Color(0x28FFFFFF), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                if (focusedHall.previewGames.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        focusedHall.previewGames.take(3).forEach { pg ->
                            val bmp = rememberAsyncGameCover(pg, 0, vm)
                            Box(
                                modifier = Modifier
                                    .size(if (isCompact) 28.dp else 34.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF101727))
                                    .border(0.6.dp, MuseumTheme.GlassBorder, RoundedCornerShape(6.dp))
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = pg.displayTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isCompact) 32.dp else 38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Brush.horizontalGradient(listOf(MuseumTheme.AccentViolet, accentCol)))
                        .clickable { onEnterHall(focusedHall) }
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (focusedHall.count > 0) "进入展馆 (A)" else "暂无藏品",
                        color = Color.White,
                        fontSize = if (isCompact) 11.sp else 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Right: Crisp 16-bit Pixel-Art Hall Cover Grid
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(cols),
            modifier = Modifier.weight(if (isCompact) 0.56f else 0.60f).fillMaxHeight(),
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 11.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 11.dp)
        ) {
            itemsIndexed(halls, key = { _, h -> h.id }) { idx, hall ->
                val isSel = idx == selectedIndex
                val hAccent = Color(hall.accentArgb)
                val scale by animateFloatAsState(if (isSel) 1.04f else 1.0f, label = "hallScale")
                Column(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSel) hAccent.copy(alpha = 0.20f) else MuseumTheme.ObsidianCard)
                        .border(
                            if (isSel) 2.dp else 0.8.dp,
                            if (isSel) hAccent else MuseumTheme.GlassBorder,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            if (isSel) onEnterHall(hall) else onSelectHall(idx)
                        }
                        .padding(if (isCompact) 5.dp else 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0B101D))
                    ) {
                        val hallBmp = rememberAsyncHallPixelCover(hall)
                        if (hallBmp != null) {
                            Image(
                                bitmap = hallBmp.asImageBitmap(),
                                contentDescription = hall.title,
                                contentScale = ContentScale.Crop,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Text(
                            hall.badgeLabel,
                            color = Color(0xFF0A0D14),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(4.dp)
                                .background(hAccent, RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                        Text(
                            "${hall.count}",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .background(Color(0xCC0B101D), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        hall.title,
                        color = Color.White,
                        fontSize = if (isCompact) 10.sp else 12.sp,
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
private fun VersionPickerDialog(
    game: AggregatedGame,
    swapAB: Boolean,
    coverBitmap: Bitmap?,
    onDismiss: () -> Unit,
    onSelectDefault: (UserRomEntry) -> Unit,
    onLaunchVersion: (UserRomEntry) -> Unit
) {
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
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xF7090E1B))
                    .border(1.dp, MuseumTheme.AccentCyan.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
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
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF101727))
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
                                color = Color.White,
                                fontSize = if (isCompact) 14.sp else 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "共收录 ${game.versionCount} 个版本 · A 直接启动选中版 / B 返回",
                                color = Color(0xFF7DD3FC),
                                fontSize = 10.sp
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("关闭", color = Color.White, fontSize = 11.sp)
                    }
                }

                game.versions.forEachIndexed { idx, ver ->
                    val isFocused = idx == focusedIdx
                    val isCurrActive = ver.rom.romId == game.activeRom.romId
                    val edCol = editionBadgeColor(ver.edition)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (isFocused) Color(0x3338BDF8) else Color(0x16FFFFFF))
                            .border(
                                if (isFocused) 1.5.dp else 0.8.dp,
                                if (isFocused) MuseumTheme.AccentCyan else MuseumTheme.GlassBorder,
                                RoundedCornerShape(11.dp)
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
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${ver.versionTag}${if (isCurrActive) " · 当前默认" else ""}",
                                color = if (isCurrActive) Color(0xFF38BDF8) else Color(0xFF94A3B8),
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                        Button(
                            onClick = { onLaunchVersion(ver.rom) },
                            colors = ButtonDefaults.buttonColors(containerColor = MuseumTheme.AccentViolet),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("启动", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Stage3DView(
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
    val activeRom = activeGame.activeRom
    val context = LocalContext.current
    val app = context.applicationContext as GbaStudioApp
    val cheatCount by produceState(
        initialValue = 0,
        key1 = activeRom.romId,
        key2 = packRev
    ) {
        value = vm.loadCheatCountAsync(activeRom)
    }
    val award = activeGame.famitsuAward
    val genre = activeGame.resolvedGenre
    val studio = activeGame.resolvedStudio
    val era = remember(activeGame.groupKey, activeGame.releaseYear) {
        MuseumTaxonomy.classifyYear(activeGame.releaseYear)
    }
    val series = activeGame.resolvedSeries

    val stageGlow = when (award?.tier) {
        FamitsuTier.PLATINUM -> Color(0x4438BDF8)
        FamitsuTier.GOLD -> Color(0x44F59E0B)
        FamitsuTier.SILVER -> Color(0x3394A3B8)
        else -> Color(0x337C4DFF)
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(if (isCompact) 5.dp else 8.dp)) {
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Radial Halo + 3D OpenGL Box & Cartridge Stage
            Box(
                modifier = Modifier
                    .weight(if (isCompact) 0.44f else 0.47f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.radialGradient(listOf(stageGlow, Color.Transparent)))
            ) {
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
                    if (hasAnalogSticks) "右摇杆 / 触屏 360° 赏玩" else "拖拽 / Select+方向键 赏玩 3D 盒装",
                    color = Color(0x88CBD5E1),
                    fontSize = 9.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
                )
            }

            // Right: Obsidian Glass Gallery Dossier + Cinema Preview + Focused Action Bar
            Column(
                modifier = Modifier
                    .weight(if (isCompact) 0.56f else 0.53f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(if (isCompact) 5.dp else 8.dp)
            ) {
                // Header Dossier Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MuseumTheme.ObsidianPanel)
                        .border(0.8.dp, MuseumTheme.GlassBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = if (isCompact) 10.dp else 12.dp, vertical = if (isCompact) 7.dp else 9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            val logoBmp = artworkBundle?.logo
                            if (logoBmp != null) {
                                Image(
                                    bitmap = logoBmp.asImageBitmap(),
                                    contentDescription = activeGame.displayTitle,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .heightIn(max = if (isCompact) 26.dp else 34.dp)
                                        .widthIn(max = if (isCompact) 96.dp else 135.dp)
                                )
                            }
                            Text(
                                text = activeGame.displayTitle,
                                color = Color.White,
                                fontSize = if (isCompact) 15.sp else 19.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (award != null) {
                            FamitsuMedalBadge(award = award, compact = isCompact)
                        }
                    }

                    // Visual Icon Meta Strip
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item { BadgeTag(activeGame.activeEdition.badgeLabel, editionBadgeColor(activeGame.activeEdition)) }
                        item {
                            MetaIconPill(text = studio.displayName) {
                                StudioEmblemBadge(studio = studio, size = 16.dp)
                            }
                        }
                        item {
                            MetaIconPill(text = genre.label) {
                                GenreIconBadge(genre = genre, size = 16.dp)
                            }
                        }
                        if (era != null) {
                            item {
                                MetaIconPill(text = era.label) {
                                    YearEraBadge(era = era, size = 16.dp)
                                }
                            }
                        }
                        if (series.isNotEmpty()) {
                            item {
                                MetaIconPill(text = series) {
                                    SeriesEmblemCanvas(seriesName = series, size = 16.dp)
                                }
                            }
                        }
                        if (cheatCount > 0) {
                            item { BadgeTag("作弊 $cheatCount", Color(0xFF10B981)) }
                        }
                    }

                    // Inline Multi-Version Quick Bar
                    if (activeGame.isMultiVersion) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(activeGame.versions.take(4)) { ver ->
                                val isCurr = ver.rom.romId == activeRom.romId
                                val edCol = editionBadgeColor(ver.edition)
                                Text(
                                    text = if (isCurr) "● ${ver.edition.badgeLabel}" else ver.edition.badgeLabel,
                                    color = if (isCurr) Color(0xFF0A0D14) else Color(0xFFE2E8F0),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isCurr) edCol else Color(0x22FFFFFF))
                                        .border(0.7.dp, edCol.copy(alpha = if (isCurr) 1f else 0.5f), RoundedCornerShape(6.dp))
                                        .clickable {
                                            app.uiSfx.playFocus()
                                            vm.selectVersionForGroup(activeGame, ver.rom)
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (activeGame.versions.size > 4) {
                                item {
                                    Text(
                                        "+${activeGame.versions.size - 4} 全部(X)",
                                        color = Color(0xFF7DD3FC),
                                        fontSize = 9.sp,
                                        modifier = Modifier
                                            .clickable { onOpenVersions(activeGame) }
                                            .padding(horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Video / Dynamic Snap Showcase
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .border(0.8.dp, MuseumTheme.GlassBorder, RoundedCornerShape(14.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0E121B))
                            .border(0.8.dp, MuseumTheme.GlassBorder, RoundedCornerShape(14.dp))
                    )
                }

                // Focused Console Action Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(if (isCompact) 34.dp else 40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.horizontalGradient(listOf(MuseumTheme.AccentViolet, Color(0xFF0EA5E9))))
                            .clickable { onLaunch(activeRom) }
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("启动(${activeGame.activeEdition.badgeLabel})", color = Color.White, fontSize = if (isCompact) 11.sp else 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    if (activeGame.isMultiVersion) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .height(if (isCompact) 34.dp else 40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MuseumTheme.ObsidianCard)
                                .border(1.dp, MuseumTheme.AccentCyan.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                .clickable { onOpenVersions(activeGame) }
                                .padding(horizontal = if (isCompact) 9.dp else 12.dp)
                        ) {
                            Text("${activeGame.versionCount}版本(X)", color = Color(0xFF7DD3FC), fontSize = if (isCompact) 10.sp else 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .height(if (isCompact) 34.dp else 40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MuseumTheme.ObsidianCard)
                            .border(1.dp, MuseumTheme.GlassBorder, RoundedCornerShape(12.dp))
                            .clickable { onDetail(activeGame) }
                            .padding(horizontal = if (isCompact) 9.dp else 12.dp)
                    ) {
                        Icon(Icons.Default.MenuBook, contentDescription = null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(14.dp))
                        Text(if (isCompact) "档案" else "档案 · 金手指", color = Color.White, fontSize = if (isCompact) 10.sp else 12.sp)
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(if (isCompact) 34.dp else 40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MuseumTheme.ObsidianCard)
                            .border(
                                1.dp,
                                if (activeGame.isFavorite) Color(0x88FF4D6D) else MuseumTheme.GlassBorder,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                app.uiSfx.playFavorite()
                                vm.toggleFavorite(activeGame)
                            }
                    ) {
                        Icon(
                            imageVector = if (activeGame.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "收藏",
                            tint = if (activeGame.isFavorite) Color(0xFFFF4D6D) else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        BottomCarouselStrip(games, selectedIndex, packRev, isCompact, vm, onSelect, onLaunch)
    }
}

@Composable
private fun MetaIconPill(
    text: String,
    icon: @Composable () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x20FFFFFF))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        icon()
        Text(text, color = Color(0xFFE2E8F0), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0E1320))
                            .border(
                                if (isSel) 2.5.dp else 1.dp,
                                if (isSel) MuseumTheme.AccentCyan else MuseumTheme.GlassBorder,
                                RoundedCornerShape(14.dp)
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
                                color = Color(0xFF0A0D14),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(5.dp)
                                    .background(Color(0xFF38BDF8), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        } else if (item.activeRom.isHack) {
                            Text(
                                "改版",
                                color = Color.Black,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(5.dp)
                                    .background(Color(0xFFFBBF24), RoundedCornerShape(4.dp))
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
                .height(if (isCompact) 68.dp else 90.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MuseumTheme.ObsidianPanel)
                .border(0.8.dp, MuseumTheme.GlassBorder, RoundedCornerShape(14.dp))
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
                    modifier = Modifier.width(if (isCompact) 84.dp else 116.dp).fillMaxHeight()
                )
            } else {
                Box(
                    modifier = Modifier
                        .width(if (isCompact) 84.dp else 116.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0E1320))
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        activeGame.displayTitle,
                        color = Color.White,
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
                    color = Color(0xFF94A3B8), fontSize = if (isCompact) 10.sp else 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (activeGame.isMultiVersion) {
                OutlinedButton(
                    onClick = { onOpenVersions(activeGame) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(if (isCompact) 30.dp else 34.dp)
                ) { Text("${activeGame.versionCount}版(X)", fontSize = 10.sp, color = Color(0xFF7DD3FC)) }
            }
            OutlinedButton(
                onClick = { onDetail(activeGame) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.height(if (isCompact) 30.dp else 34.dp)
            ) { Text("档案", fontSize = 11.sp, color = Color.White) }
            Button(
                onClick = { onLaunch(activeGame.activeRom) },
                colors = ButtonDefaults.buttonColors(containerColor = MuseumTheme.AccentViolet),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                modifier = Modifier.height(if (isCompact) 30.dp else 34.dp)
            ) { Text("启动", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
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
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSel) Color(0x447C4DFF) else MuseumTheme.ObsidianCard)
                    .border(if (isSel) 2.dp else 0.8.dp, if (isSel) MuseumTheme.AccentCyan else MuseumTheme.GlassBorder, RoundedCornerShape(12.dp))
                    .clickable { if (isSel) onLaunch(item.activeRom) else onSelect(idx) }
                    .padding(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0E1320))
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
                            color = Color(0xFF0A0D14),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(4.dp)
                                .background(Color(0xFF38BDF8), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                    if (aw != null) {
                        FamitsuDotBadge(award = aw, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(item.displayTitle, color = Color.White, fontSize = if (isCompact) 10.sp else 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    val activeAward = activeGame.famitsuAward
    val genre = activeGame.resolvedGenre
    val activeRom = activeGame.activeRom

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(if (isCompact) 5.dp else 8.dp)) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0E121B))
                .border(0.8.dp, MuseumTheme.GlassBorder, RoundedCornerShape(16.dp))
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
                        colors = ButtonDefaults.buttonColors(containerColor = MuseumTheme.AccentViolet),
                        modifier = Modifier.height(if (isCompact) 32.dp else 36.dp)
                    ) { Text("立即游玩", fontSize = if (isCompact) 11.sp else 12.sp, fontWeight = FontWeight.Bold) }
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
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x660A0F1D))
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
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xFF0E1320))
                    .border(
                        if (isSel) 2.dp else 0.8.dp,
                        if (isSel) MuseumTheme.AccentCyan else MuseumTheme.GlassBorder,
                        RoundedCornerShape(9.dp)
                    )
                    .clickable { if (isSel) onLaunch(item.activeRom) else onSelect(idx) }
            ) {
                if (bmp != null) {
                    Image(bitmap = bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                if (item.isMultiVersion) {
                    Text(
                        "${item.versionCount}",
                        color = Color(0xFF0A0D14),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(2.dp)
                            .background(Color(0xFF38BDF8), RoundedCornerShape(3.dp))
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
private fun BadgeTag(text: String, color: Color) {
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
