package com.gbastudio.app.ui.launcher

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gbastudio.app.GbaStudioApp
import com.gbastudio.app.cheats.CheatManager
import com.gbastudio.app.data.AggregatedGame
import com.gbastudio.app.data.EraInfo
import com.gbastudio.app.data.ExternalPackStatus
import com.gbastudio.app.data.FamitsuCatalog
import com.gbastudio.app.data.FamitsuTier
import com.gbastudio.app.data.GameGroupAggregator
import com.gbastudio.app.data.LauncherViewMode
import com.gbastudio.app.data.MuseumGenre
import com.gbastudio.app.data.MuseumTaxonomy
import com.gbastudio.app.data.RomArtworkBundle
import com.gbastudio.app.data.SeriesCatalog
import com.gbastudio.app.data.StudioInfo
import com.gbastudio.app.data.UserRomEntry
import com.gbastudio.app.ui.theme.LauncherThemeId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

enum class LibraryFilterTab(val label: String, val shortLabel: String, val isHallHubTab: Boolean = false) {
    ALL("藏品大厅", "大厅", false),
    FAMITSU("法米通殿堂", "殿堂", true),
    SERIES("系列展厅", "系列", true),
    YEAR("年代走廊", "年代", true),
    GENRE("类型陈列", "类型", true),
    STUDIO("厂商名录", "厂商", true),
    FAVORITES("珍藏馆", "珍藏", false),
    RECENT("最近游玩", "最近", false),
    HACKS("改版 / 汉化", "改版", false)
}

data class MuseumSubFilter(
    val famitsuTier: FamitsuTier? = null,
    val series: String? = null,
    val yearKey: String? = null,
    val genre: MuseumGenre? = null,
    val studioId: String? = null
)

data class MuseumHallCard(
    val id: String,
    val tab: LibraryFilterTab,
    val title: String,
    val subtitle: String,
    val badgeLabel: String,
    val count: Int,
    val accentArgb: Long,
    val voxelKey: String,
    val pixelSubtitle: String,
    val previewGames: List<AggregatedGame> = emptyList(),
    val famitsuTier: FamitsuTier? = null,
    val seriesName: String? = null,
    val yearKey: String? = null,
    val genre: MuseumGenre? = null,
    val studioId: String? = null
)

data class ScanProgressState(
    val isScanning: Boolean = false,
    val count: Int = 0,
    val currentFile: String = ""
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as GbaStudioApp

    val allRoms = MutableStateFlow<List<UserRomEntry>>(emptyList())
    val activeTab = MutableStateFlow(LibraryFilterTab.ALL)
    val subFilter = MutableStateFlow(MuseumSubFilter())
    val enteredHall = MutableStateFlow<MuseumHallCard?>(null)
    val hallSelectedIndex = MutableStateFlow(0)
    val searchQuery = MutableStateFlow("")
    val viewMode = MutableStateFlow(LauncherViewMode.fromId(app.prefs.launcherViewMode))
    val launcherTheme = MutableStateFlow(LauncherThemeId.fromId(app.prefs.launcherThemeId))
    val selectedIndex = MutableStateFlow(0)
    val scanState = MutableStateFlow(ScanProgressState())
    val statusToast = MutableStateFlow<String?>(null)
    val packRevision = MutableStateFlow(0)
    val externalPackStatus = MutableStateFlow(app.externalPacks.statusSummary())
    val mergeVersions = MutableStateFlow(app.prefs.mergeGameVersions)
    val preferredVersions = MutableStateFlow(app.prefs.getAllPreferredGroupVersions())

    val hasRomFolder = MutableStateFlow(app.prefs.romFolderUri != null)
    private val cheatCountCache = ConcurrentHashMap<String, Int>()

    private val preferHackMode: Flow<Boolean> = activeTab
        .map { it == LibraryFilterTab.HACKS }
        .distinctUntilChanged()

    val aggregatedGames: StateFlow<List<AggregatedGame>> = combine(
        allRoms, mergeVersions, preferredVersions, preferHackMode
    ) { list, merge, prefMap, hackMode ->
        GameGroupAggregator.aggregate(
            roms = list,
            mergeEnabled = merge,
            preferredRomByGroup = prefMap,
            preferHackEdition = hackMode
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val famitsuTierCounts: StateFlow<Map<FamitsuTier, Int>> = aggregatedGames.map { games ->
        val counts = linkedMapOf(
            FamitsuTier.PLATINUM to 0,
            FamitsuTier.GOLD to 0,
            FamitsuTier.SILVER to 0
        )
        for (g in games) {
            val aw = g.famitsuAward
            if (aw != null) counts[aw.tier] = (counts[aw.tier] ?: 0) + 1
        }
        counts
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val availableSeries: StateFlow<List<Pair<String, Int>>> = aggregatedGames.map { games ->
        val counts = LinkedHashMap<String, Int>()
        for (g in games) {
            val s = g.resolvedSeries
            if (s.isNotEmpty()) {
                counts[s] = (counts[s] ?: 0) + 1
            }
        }
        counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val availableYears: StateFlow<List<Pair<EraInfo, Int>>> = aggregatedGames.map { games ->
        val eras = LinkedHashMap<String, Pair<EraInfo, Int>>()
        for (g in games) {
            if (g.activeRom.isBuiltInCalibration) continue
            val era = MuseumTaxonomy.classifyYear(g.releaseYear) ?: continue
            val prev = eras[era.yearKey]
            eras[era.yearKey] = era to ((prev?.second ?: 0) + 1)
        }
        eras.values.sortedBy { it.first.yearKey }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val availableGenres: StateFlow<List<Pair<MuseumGenre, Int>>> = aggregatedGames.map { games ->
        val counts = LinkedHashMap<MuseumGenre, Int>()
        for (g in games) {
            if (g.activeRom.isBuiltInCalibration) continue
            val genre = g.resolvedGenre
            counts[genre] = (counts[genre] ?: 0) + 1
        }
        counts.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val availableStudios: StateFlow<List<Pair<StudioInfo, Int>>> = aggregatedGames.map { games ->
        val studios = LinkedHashMap<String, Pair<StudioInfo, Int>>()
        for (g in games) {
            if (g.activeRom.isBuiltInCalibration) continue
            val st = g.resolvedStudio
            val prev = studios[st.id]
            studios[st.id] = st to ((prev?.second ?: 0) + 1)
        }
        studios.values.sortedByDescending { it.second }.take(28)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val hallCardsByTab: StateFlow<Map<LibraryFilterTab, List<MuseumHallCard>>> = aggregatedGames.map { games ->
        val famitsuCards = FamitsuTier.entries.map { tier ->
            val matching = games
                .filter { it.famitsuAward?.tier == tier }
                .sortedByDescending { it.famitsuAward?.score ?: 0 }
            val voxelKey = "famitsu:${tier.name}"
            val accent = when (tier) {
                FamitsuTier.PLATINUM -> 0xFF7DD3FC
                FamitsuTier.GOLD -> 0xFFFACC15
                FamitsuTier.SILVER -> 0xFFE2E8F0
            }
            MuseumHallCard(
                id = voxelKey,
                tab = LibraryFilterTab.FAMITSU,
                title = tier.label,
                subtitle = when (tier) {
                    FamitsuTier.PLATINUM -> "35-40分 · 白金传世名作"
                    FamitsuTier.GOLD -> "32-34分 · 黄金口碑必玩"
                    FamitsuTier.SILVER -> "30-31分 · 银殿堂精选"
                },
                badgeLabel = when (tier) {
                    FamitsuTier.PLATINUM -> "35-40分"
                    FamitsuTier.GOLD -> "32-34分"
                    FamitsuTier.SILVER -> "30-31分"
                },
                count = matching.size,
                accentArgb = accent,
                voxelKey = voxelKey,
                pixelSubtitle = tier.name,
                previewGames = matching.take(3),
                famitsuTier = tier
            )
        }

        val seriesCards = games.filter { it.resolvedSeries.isNotEmpty() }
            .groupBy { it.resolvedSeries }
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, List<AggregatedGame>>> { it.value.size }.thenBy { it.key })
            .map { (series, list) ->
                val voxelKey = "series:$series"
                val accent = seriesAccentArgb(series)
                val sub = SeriesCatalog.seriesSubtitle(series)
                MuseumHallCard(
                    id = voxelKey,
                    tab = LibraryFilterTab.SERIES,
                    title = series,
                    subtitle = sub,
                    badgeLabel = "系列特展",
                    count = list.size,
                    accentArgb = accent,
                    voxelKey = voxelKey,
                    pixelSubtitle = sub,
                    previewGames = list.sortedByDescending { hallPreviewScore(it, series) }.take(4),
                    seriesName = series
                )
            }

        val erasMap = LinkedHashMap<String, Pair<EraInfo, MutableList<AggregatedGame>>>()
        for (g in games) {
            if (g.activeRom.isBuiltInCalibration) continue
            val era = MuseumTaxonomy.classifyYear(g.releaseYear) ?: continue
            erasMap.getOrPut(era.yearKey) { era to mutableListOf() }.second.add(g)
        }
        val yearCards = erasMap.values.sortedBy { it.first.yearKey }.map { (era, list) ->
            val voxelKey = "year:${era.yearKey}"
            MuseumHallCard(
                id = voxelKey,
                tab = LibraryFilterTab.YEAR,
                title = era.label,
                subtitle = era.subtitle,
                badgeLabel = era.yearKey,
                count = list.size,
                accentArgb = era.accentArgb,
                voxelKey = voxelKey,
                pixelSubtitle = era.yearKey,
                previewGames = list.sortedByDescending { hallPreviewScore(it) }.take(4),
                yearKey = era.yearKey
            )
        }

        val genreGrouped = games.filter { !it.activeRom.isBuiltInCalibration }.groupBy { it.resolvedGenre }
        val genreCards = MuseumGenre.entries.mapNotNull { genre ->
            val list = genreGrouped[genre] ?: return@mapNotNull null
            val voxelKey = "genre:${genre.id}"
            MuseumHallCard(
                id = voxelKey,
                tab = LibraryFilterTab.GENRE,
                title = genre.label,
                subtitle = genre.id.uppercase(),
                badgeLabel = genre.id.uppercase(),
                count = list.size,
                accentArgb = genre.accentArgb,
                voxelKey = voxelKey,
                pixelSubtitle = genre.id.uppercase(),
                previewGames = list.sortedByDescending { hallPreviewScore(it) }.take(4),
                genre = genre
            )
        }

        val studioGrouped = LinkedHashMap<String, Pair<StudioInfo, MutableList<AggregatedGame>>>()
        for (g in games) {
            if (g.activeRom.isBuiltInCalibration) continue
            val st = g.resolvedStudio
            studioGrouped.getOrPut(st.id) { st to mutableListOf() }.second.add(g)
        }
        val studioCards = studioGrouped.values.sortedByDescending { it.second.size }.take(28).map { (st, list) ->
            val voxelKey = "studio:${st.displayName}"
            MuseumHallCard(
                id = "studio:${st.id}",
                tab = LibraryFilterTab.STUDIO,
                title = st.displayName,
                subtitle = "${st.monogram} ARCHIVE",
                badgeLabel = st.monogram,
                count = list.size,
                accentArgb = st.accentArgb,
                voxelKey = voxelKey,
                pixelSubtitle = st.monogram,
                previewGames = list.sortedByDescending { hallPreviewScore(it) }.take(4),
                studioId = st.id
            )
        }

        mapOf(
            LibraryFilterTab.FAMITSU to famitsuCards,
            LibraryFilterTab.SERIES to seriesCards,
            LibraryFilterTab.YEAR to yearCards,
            LibraryFilterTab.GENRE to genreCards,
            LibraryFilterTab.STUDIO to studioCards
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val hallCards: StateFlow<List<MuseumHallCard>> = combine(
        hallCardsByTab, activeTab, searchQuery
    ) { byTabMap, tab, query ->
        if (!tab.isHallHubTab) return@combine emptyList()
        val cards = byTabMap[tab].orEmpty()
        val q = query.trim()
        if (q.isEmpty()) cards else cards.filter { card ->
            app.pinyinHelper.matchesQuery(q, card.title, card.subtitle, card.badgeLabel) ||
                card.previewGames.any { g ->
                    app.pinyinHelper.matchesQuery(q, g.displayTitle, g.activeRom.englishTitle)
                }
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val displayedGames: StateFlow<List<AggregatedGame>> = combine(
        aggregatedGames, activeTab, enteredHall, subFilter, searchQuery
    ) { games, tab, hall, sf, query ->
        val byTab = when (tab) {
            LibraryFilterTab.ALL -> games
            LibraryFilterTab.FAMITSU -> {
                val targetTier = hall?.famitsuTier ?: sf.famitsuTier
                games.mapNotNull { g ->
                    val aw = g.famitsuAward
                    if (aw != null && (targetTier == null || aw.tier == targetTier)) {
                        g to aw.score
                    } else null
                }.sortedWith(
                    compareByDescending<Pair<AggregatedGame, Int>> { it.second }
                        .thenBy { it.first.displayTitle }
                ).map { it.first }
            }
            LibraryFilterTab.SERIES -> {
                val targetSeries = hall?.seriesName ?: sf.series
                if (targetSeries.isNullOrBlank()) {
                    games.filter { it.resolvedSeries.isNotEmpty() }.sortedBy { it.resolvedSeries }
                } else {
                    games.filter { it.resolvedSeries == targetSeries }
                }
            }
            LibraryFilterTab.YEAR -> {
                val targetYear = hall?.yearKey ?: sf.yearKey
                if (targetYear.isNullOrBlank()) {
                    games.filter { MuseumTaxonomy.classifyYear(it.releaseYear) != null }
                        .sortedBy { it.releaseYear }
                } else {
                    games.filter { MuseumTaxonomy.classifyYear(it.releaseYear)?.yearKey == targetYear }
                }
            }
            LibraryFilterTab.GENRE -> {
                val targetGenre = hall?.genre ?: sf.genre
                if (targetGenre == null) {
                    games.filter { !it.activeRom.isBuiltInCalibration }
                } else {
                    games.filter { !it.activeRom.isBuiltInCalibration && it.resolvedGenre == targetGenre }
                }
            }
            LibraryFilterTab.STUDIO -> {
                val targetStudio = hall?.studioId ?: sf.studioId
                if (targetStudio.isNullOrBlank()) {
                    games.filter { !it.activeRom.isBuiltInCalibration }
                } else {
                    games.filter { !it.activeRom.isBuiltInCalibration && it.resolvedStudio.id == targetStudio }
                }
            }
            LibraryFilterTab.FAVORITES -> games.filter { it.isFavorite }
            LibraryFilterTab.RECENT -> games.filter { it.lastPlayedMs > 0L }.sortedByDescending { it.lastPlayedMs }
            LibraryFilterTab.HACKS -> games.filter { it.hasHackVersion || it.hasChineseVersion }
        }
        val q = query.trim()
        if (q.isEmpty()) byTab else byTab.filter { game ->
            val fields = buildList {
                add(game.displayTitle)
                add(game.resolvedSeries)
                add(game.resolvedStudio.displayName)
                game.versions.forEach { v ->
                    add(v.rom.displayTitle)
                    add(v.rom.englishTitle)
                    add(v.rom.zhTitle)
                    add(v.rom.fileName)
                    add(v.rom.serial)
                    add(v.rom.developer)
                    add(v.rom.publisher)
                }
            }.toTypedArray()
            app.pinyinHelper.matchesQuery(q, *fields)
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val filteredRoms: StateFlow<List<UserRomEntry>> = displayedGames.map { list ->
        list.map { it.activeRom }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val flagshipPrefixesForSeries: Map<String, Set<String>> = mapOf(
        "宝可梦" to setOf("BPE", "BPR", "AXV", "AXP", "BPG"),
        "塞尔达传说" to setOf("BZM", "AZL"),
        "火焰纹章" to setOf("AE7", "BE8", "AFE"),
        "恶魔城" to setOf("A2C", "ACH", "AAM"),
        "银河战士" to setOf("AMT", "BMX"),
        "星之卡比" to setOf("B8K", "A7K"),
        "马力欧" to setOf("A3M", "BMJ", "AA2", "AMA"),
        "黄金太阳" to setOf("AGS", "AGF"),
        "逆转裁判" to setOf("AGY", "A3G", "BG3"),
        "高级战争" to setOf("AW2", "AWR"),
        "最终幻想" to setOf("BFF", "AFX", "BF6"),
        "洛克人" to setOf("AZ3", "BZ3", "ARE"),
        "索尼克" to setOf("ASO", "B3N", "BSO"),
        "牧场物语" to setOf("A4N", "BFG"),
        "瓦力欧" to setOf("RZW", "AWA", "AZW"),
        "超级机器人大战" to setOf("AS2", "BSR", "ASR"),
        "合金弹头" to setOf("BSL"),
        "圣剑传说" to setOf("AVS"),
        "我们的太阳" to setOf("U3I", "U32"),
        "节奏天国" to setOf("BRI"),
        "王国之心" to setOf("BKH"),
        "地球冒险" to setOf("B3J", "A2M")
    )

    private fun hallPreviewScore(game: AggregatedGame, seriesId: String = ""): Int {
        val art = game.artworkRom
        var score = (game.famitsuAward?.score ?: 0) * 35
        if (!game.activeRom.isHack) score += 5000
        if (art.coverKey.isNotBlank() || art.pmGameId > 0) score += 2000
        if (art.snapKey.isNotBlank() || art.pmGameId > 0) score += 1000
        val p3 = art.serial.uppercase().take(3)
        val flagshipPrefixes = flagshipPrefixesForSeries[seriesId]
        if (flagshipPrefixes != null && p3 in flagshipPrefixes) {
            score += 3200
        }
        return score
    }

    private fun seriesAccentArgb(series: String): Long {
        return when (series) {
            "宝可梦" -> 0xFFEF4444
            "瓦力欧" -> 0xFFFACC15
            "马力欧" -> 0xFFDC2626
            "火焰纹章" -> 0xFF38BDF8
            "塞尔达传说" -> 0xFF22C55E
            "恶魔城" -> 0xFFFB7185
            "银河战士" -> 0xFFF97316
            "洛克人" -> 0xFF2563EB
            "星之卡比" -> 0xFFF472B6
            "最终幻想" -> 0xFF60A5FA
            "黄金太阳" -> 0xFFF59E0B
            "逆转裁判" -> 0xFF1D4ED8
            "高级战争" -> 0xFF84CC16
            else -> {
                val palette = longArrayOf(0xFF38BDF8, 0xFFF59E0B, 0xFFEC4899, 0xFF8B5CF6, 0xFF10B981, 0xFFEF4444)
                palette[abs(series.hashCode()) % palette.size]
            }
        }
    }

    init {
        refreshFromDb()
        viewModelScope.launch(Dispatchers.IO) {
            // Re-sync after startup background restore of external ZIP handles settles
            kotlinx.coroutines.delay(500)
            externalPackStatus.value = app.externalPacks.statusSummary()
            if (externalPackStatus.value.imagesMounted || externalPackStatus.value.catalogGamesCount > 0) {
                app.mediaPack.clearCache()
                packRevision.value++
            }
        }
    }

    fun refreshFromDb() {
        viewModelScope.launch(Dispatchers.IO) {
            cheatCountCache.clear()
            val loaded = app.userDb.getAllRoms()
            allRoms.value = loaded
            hasRomFolder.value = app.prefs.romFolderUri != null
            externalPackStatus.value = app.externalPacks.statusSummary()
            if (selectedIndex.value >= loaded.size) {
                selectedIndex.value = maxOf(0, loaded.size - 1)
            }
        }
    }

    fun selectFolderAndScan(uri: Uri) {
        if (uri.scheme == "content") {
            runCatching {
                app.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }.onFailure {
                runCatching {
                    app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }
        app.prefs.romFolderUri = uri.toString()
        hasRomFolder.value = true
        rescanCurrentFolder()
    }

    fun selectRomDirectoryFile(dir: File) {
        selectFolderAndScan(Uri.fromFile(dir))
    }

    fun selectVideoFolder(uri: Uri) {
        runCatching {
            app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        app.prefs.videoFolderUri = uri.toString()
        rescanCurrentFolder()
    }

    fun rescanCurrentFolder() {
        val romUriStr = app.prefs.romFolderUri ?: return
        val videoUri = app.prefs.videoFolderUri?.let { Uri.parse(it) }
        viewModelScope.launch {
            scanState.value = ScanProgressState(isScanning = true, count = 0, currentFile = "正在检索目录...")
            val result = runCatching {
                app.romScanner.scanDirectory(Uri.parse(romUriStr), videoUri) { count, name ->
                    scanState.value = ScanProgressState(isScanning = true, count = count, currentFile = name)
                }
            }
            result.onSuccess { res ->
                withContext(Dispatchers.IO) {
                    app.userDb.replaceScannedRoms(res.entries)
                }
                allRoms.value = withContext(Dispatchers.IO) { app.userDb.getAllRoms() }
                selectedIndex.value = 0
                val romCount = (res.entries.size - 1).coerceAtLeast(0)
                statusToast.value = "扫描完成：共发现 $romCount 款 GBA 游戏，匹配 ${res.matchedVideoCount} 个本地视频"
            }.onFailure { err ->
                statusToast.value = "扫描失败：${err.message ?: "请检查目录权限"}"
            }
            scanState.value = ScanProgressState(isScanning = false)
        }
    }

    fun cycleViewMode(delta: Int) {
        val modes = LauncherViewMode.entries
        val curr = modes.indexOf(viewMode.value).coerceAtLeast(0)
        val next = modes[(curr + delta + modes.size) % modes.size]
        viewMode.value = next
        app.prefs.launcherViewMode = next.id
    }

    fun setViewMode(mode: LauncherViewMode) {
        viewMode.value = mode
        app.prefs.launcherViewMode = mode.id
    }

    fun setLauncherTheme(theme: LauncherThemeId) {
        launcherTheme.value = theme
        app.prefs.launcherThemeId = theme.id
        statusToast.value = "已切换主题：${theme.displayName}"
    }

    fun cycleLauncherTheme(delta: Int) {
        val themes = LauncherThemeId.entries
        val curr = themes.indexOf(launcherTheme.value).coerceAtLeast(0)
        val next = themes[(curr + delta + themes.size) % themes.size]
        setLauncherTheme(next)
    }

    fun isInHallHub(): Boolean = activeTab.value.isHallHubTab && enteredHall.value == null

    fun switchTab(tab: LibraryFilterTab) {
        activeTab.value = tab
        enteredHall.value = null
        subFilter.value = MuseumSubFilter()
        hallSelectedIndex.value = 0
        selectedIndex.value = 0
    }

    fun cycleTab(delta: Int) {
        val tabs = LibraryFilterTab.entries
        val curr = tabs.indexOf(activeTab.value).coerceAtLeast(0)
        switchTab(tabs[(curr + delta + tabs.size) % tabs.size])
    }

    fun enterHall(hall: MuseumHallCard) {
        if (hall.count == 0) {
            statusToast.value = "《${hall.title}》暂无藏品"
            return
        }
        enteredHall.value = hall
        subFilter.value = MuseumSubFilter(
            famitsuTier = hall.famitsuTier,
            series = hall.seriesName,
            yearKey = hall.yearKey,
            genre = hall.genre,
            studioId = hall.studioId
        )
        selectedIndex.value = 0
    }

    fun enterSelectedHall(): Boolean {
        val hall = hallCards.value.getOrNull(hallSelectedIndex.value) ?: return false
        enterHall(hall)
        return true
    }

    fun exitHall(): Boolean {
        if (enteredHall.value == null) return false
        enteredHall.value = null
        subFilter.value = MuseumSubFilter()
        selectedIndex.value = 0
        return true
    }

    fun moveHallSelection(delta: Int) {
        val count = hallCards.value.size
        if (count <= 0) return
        hallSelectedIndex.value = (hallSelectedIndex.value + delta + count) % count
    }

    fun setHallSelection(index: Int) {
        val count = hallCards.value.size
        if (count <= 0) {
            hallSelectedIndex.value = 0
        } else {
            hallSelectedIndex.value = index.coerceIn(0, count - 1)
        }
    }

    fun moveSelection(delta: Int) {
        val count = displayedGames.value.size
        if (count <= 0) return
        selectedIndex.value = (selectedIndex.value + delta + count) % count
    }

    fun selectVersionForGroup(game: AggregatedGame, rom: UserRomEntry) {
        app.prefs.setPreferredGroupVersion(game.groupKey, rom.romId)
        preferredVersions.value = app.prefs.getAllPreferredGroupVersions()
        val ed = GameGroupAggregator.classifyEdition(rom).badgeLabel
        statusToast.value = "已设为默认运行版本 [$ed]：${rom.fileName}"
    }

    fun setMergeVersions(enabled: Boolean) {
        app.prefs.mergeGameVersions = enabled
        mergeVersions.value = enabled
        enteredHall.value = null
        hallSelectedIndex.value = 0
        selectedIndex.value = 0
        statusToast.value = if (enabled) "已开启同名多版本聚合" else "已展开显示全部独立 ROM 文件"
    }

    fun toggleFavorite(rom: UserRomEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            val fav = app.userDb.toggleFavorite(rom.romId)
            allRoms.value = app.userDb.getAllRoms()
            statusToast.value = if (fav) "已收藏《${rom.displayTitle}》" else "已取消收藏"
        }
    }

    fun toggleFavorite(game: AggregatedGame) {
        viewModelScope.launch(Dispatchers.IO) {
            val next = !game.isFavorite
            app.userDb.setFavoriteForRomIds(game.versions.map { it.rom.romId }, next)
            allRoms.value = app.userDb.getAllRoms()
            statusToast.value = if (next) "已收藏《${game.displayTitle}》" else "已取消收藏"
        }
    }

    fun peekCoverBitmap(game: AggregatedGame): Bitmap? {
        return app.mediaPack.peekCoverBitmapForRom(game.artworkRom)
    }

    suspend fun loadCoverBitmapAsync(game: AggregatedGame): Bitmap = withContext(Dispatchers.IO) {
        app.mediaPack.loadCoverBitmapForRom(game.artworkRom)
    }

    fun peekSnapBitmap(game: AggregatedGame): Bitmap? {
        return app.mediaPack.peekSnapBitmapForRom(game.artworkRom)
    }

    suspend fun loadSnapBitmapAsync(game: AggregatedGame): Bitmap? = withContext(Dispatchers.IO) {
        app.mediaPack.loadSnapBitmapForRom(game.artworkRom)
    }

    fun getCoverBitmap(rom: UserRomEntry): Bitmap {
        return app.mediaPack.loadCoverBitmapForRom(rom)
    }

    fun getCoverBitmap(game: AggregatedGame): Bitmap {
        return app.mediaPack.loadCoverBitmapForRom(game.artworkRom)
    }

    fun getSnapBitmap(rom: UserRomEntry): Bitmap? {
        return app.mediaPack.loadSnapBitmapForRom(rom)
    }

    fun peekArtworkBundle(game: AggregatedGame): RomArtworkBundle? {
        return app.mediaPack.peekArtworkBundle(game.artworkRom)
    }

    suspend fun loadArtworkBundleAsync(game: AggregatedGame): RomArtworkBundle = withContext(Dispatchers.IO) {
        app.mediaPack.loadArtworkBundle(game.artworkRom)
    }

    fun getArtworkBundle(rom: UserRomEntry): RomArtworkBundle {
        return app.mediaPack.loadArtworkBundle(rom)
    }

    fun getArtworkBundle(game: AggregatedGame): RomArtworkBundle {
        return app.mediaPack.loadArtworkBundle(game.artworkRom)
    }

    suspend fun loadCheatCountAsync(rom: UserRomEntry): Int {
        cheatCountCache[rom.romId]?.let { return it }
        return withContext(Dispatchers.IO) {
            app.cheatManager.loadCheatDeck(rom).totalCount.also { cheatCountCache[rom.romId] = it }
        }
    }

    fun selectFamitsuTier(tier: FamitsuTier?) {
        subFilter.value = subFilter.value.copy(famitsuTier = tier)
        selectedIndex.value = 0
    }

    fun selectSeries(series: String?) {
        subFilter.value = subFilter.value.copy(series = series)
        selectedIndex.value = 0
    }

    fun selectYear(yearKey: String?) {
        subFilter.value = subFilter.value.copy(yearKey = yearKey)
        selectedIndex.value = 0
    }

    fun selectGenre(genre: MuseumGenre?) {
        subFilter.value = subFilter.value.copy(genre = genre)
        selectedIndex.value = 0
    }

    fun selectStudio(studioId: String?) {
        subFilter.value = subFilter.value.copy(studioId = studioId)
        selectedIndex.value = 0
    }

    fun mountExternalPackFolder(uri: Uri) = runPackAction("正在识别外置博物馆包...") {
        val summary = app.externalPacks.autoMountFromFolder(uri)
        val matched = app.userDb.enrichRomsWithExternalPacks(app.externalPacks)
        "${summary.message}${if (matched > 0) " · 已更新 $matched 款游戏资源" else ""}"
    }

    fun mountExternalPackDirectoryFile(dir: File) = runPackAction("正在读取 ${dir.name} ...") {
        val summary = app.externalPacks.autoMountFromDirectoryFile(dir)
        val matched = app.userDb.enrichRomsWithExternalPacks(app.externalPacks)
        "${summary.message}${if (matched > 0) " · 已更新 $matched 款游戏资源" else ""}"
    }

    fun autoDetectDownloadPacks() = runPackAction("正在自动检测内置与 TF 卡 Download...") {
        val summary = app.externalPacks.autoDetectDownloadPacks()
        val matched = app.userDb.enrichRomsWithExternalPacks(app.externalPacks)
        "${summary.message}${if (matched > 0) " · 已更新 $matched 款游戏资源" else ""}"
    }

    fun mountSinglePackFile(file: File) = runPackAction("正在挂载 ${file.name} ...") {
        val summary = app.externalPacks.mountSingleExternalFile(Uri.fromFile(file), file.name)
        val matched = app.userDb.enrichRomsWithExternalPacks(app.externalPacks)
        "${summary.message}${if (matched > 0) " · 已更新 $matched 款游戏资源" else ""}"
    }

    fun mountMultiplePackFiles(items: List<Pair<String, Uri>>) = runPackAction("正在挂载选中的 ${items.size} 个文件...") {
        val summary = app.externalPacks.mountMultiplePackFiles(items)
        val matched = app.userDb.enrichRomsWithExternalPacks(app.externalPacks)
        "${summary.message}${if (matched > 0) " · 已更新 $matched 款游戏资源" else ""}"
    }

    fun mountImagesZip(uri: Uri) = runPackAction("正在索引高清图片包...") {
        val games = app.externalPacks.mountImagesZip(uri)
        val matched = app.userDb.enrichRomsWithExternalPacks(app.externalPacks)
        "已挂载图包：覆盖 $games 款游戏，匹配本地 $matched 款"
    }

    fun mountVideoZip(uri: Uri) = runPackAction("正在索引 240×160 视频包...") {
        val vids = app.externalPacks.mountVideoZip(uri)
        val matched = app.userDb.enrichRomsWithExternalPacks(app.externalPacks)
        "已挂载视频包：收录 $vids 部短片，匹配本地 $matched 款"
    }

    fun importCatalogApkOrSqlite(uri: Uri, nameHint: String) = runPackAction("正在导入中文目录与金手指库...") {
        val res = app.externalPacks.importCatalogOrCheats(uri, nameHint)
        val matched = app.userDb.enrichRomsWithExternalPacks(app.externalPacks)
        val parts = buildList {
            if (res.importedCatalog) add("目录 ${res.catalogGamesCount} 款")
            if (res.importedCheats) add("中文金手指 ${res.cheatsCount} 条")
        }
        if (parts.isEmpty()) {
            "未在该文件中发现 catalog.sqlite 或 cheats.sqlite"
        } else {
            "导入成功：${parts.joinToString(" · ")}（匹配 $matched 款游戏）"
        }
    }

    private fun runPackAction(progressMsg: String, block: suspend () -> String) {
        viewModelScope.launch {
            scanState.value = ScanProgressState(isScanning = true, count = 0, currentFile = progressMsg)
            val msg = withContext(Dispatchers.IO) {
                runCatching { block() }.getOrElse { "操作失败：${it.message ?: "请检查权限或文件"}" }
            }
            finishPackMutation(msg)
        }
    }

    fun unmountExternalPacks() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                app.externalPacks.clearAllExternalPacks()
                app.userDb.enrichRomsWithExternalPacks(app.externalPacks)
            }
            finishPackMutation("已清除外置博物馆媒体与金手指挂载")
        }
    }

    private suspend fun finishPackMutation(toastMsg: String) {
        withContext(Dispatchers.IO) {
            app.mediaPack.clearCache()
            cheatCountCache.clear()
            allRoms.value = app.userDb.getAllRoms()
            externalPackStatus.value = app.externalPacks.statusSummary()
        }
        packRevision.value++
        scanState.value = ScanProgressState(isScanning = false)
        statusToast.value = toastMsg
    }

    fun loadCheatDeck(rom: UserRomEntry): CheatManager.RomCheatDeck {
        return app.cheatManager.loadCheatDeck(rom)
    }

    fun clearToast() {
        statusToast.value = null
    }
}
