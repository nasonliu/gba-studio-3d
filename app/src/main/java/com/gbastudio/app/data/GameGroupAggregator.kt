package com.gbastudio.app.data

import java.util.Locale

enum class RomEditionKind(
    val priority: Int,
    val badgeLabel: String,
    val fullLabel: String
) {
    CHINESE(0, "汉化", "中文汉化版"),
    USA(1, "美版", "北美版 (USA)"),
    JAPAN(2, "日版", "日本版 (JPN)"),
    EUROPE(3, "欧版", "欧洲版 (EUR)"),
    HACK(4, "改版", "黑客改版 / 同人"),
    OTHER(5, "其他", "其他版本")
}

data class GameVersionItem(
    val rom: UserRomEntry,
    val edition: RomEditionKind,
    val versionTag: String
)

data class AggregatedGame(
    val groupKey: String,
    val activeRom: UserRomEntry,
    val artworkRom: UserRomEntry,
    val displayTitle: String,
    val versions: List<GameVersionItem>,
    val activeEdition: RomEditionKind,
    val famitsuAward: FamitsuAward?,
    val resolvedSeries: String,
    val resolvedGenre: MuseumGenre,
    val resolvedStudio: StudioInfo,
    val releaseYear: String,
    val isFavorite: Boolean,
    val lastPlayedMs: Long,
    val totalPlayTimeSeconds: Long,
    val hasHackVersion: Boolean,
    val hasChineseVersion: Boolean
) {
    val versionCount: Int get() = versions.size
    val isMultiVersion: Boolean get() = versions.size > 1
}

/**
 * 多版本游戏聚合器：
 * 将同一款游戏的不同区域/语言/修改版本（日版、美版、欧版、汉化版、黑客改版）
 * 合并为单张博物馆藏品卡片，按默认优先级（汉化 > 美版 > 日版 > 欧版 > 改版 > 其他）
 * 或用户为该作品指定的首选版本展示，并共享单一高清/像素封面 (`artworkRom`)。
 */
object GameGroupAggregator {

    private val GENERIC_SERIAL_PREFIXES = setOf(
        "AGB", "000", "GBA", "HOM", "TES", "XXX", "UNK", "NUL", "DEV", "TMP",
        "PRO", "SAM", "AMA", "BLP"
    )

    private val HACK_EN_REGEX = Regex("""\b(hack|kaizo|randomizer|redux|demake|modded|romhack)\b""", RegexOption.IGNORE_CASE)
    private val HACK_CN_REGEX = Regex("""(改版|修改版|同人|加强版|魔改|究极版|白金光|漆黑的魅影|永恒之沫|釉色|萌娘)""")
    private val CHINESE_TAG_REGEX = Regex("""(\(c\)|\[c\]|\(cn\)|\[cn\]|\(chs\)|\[chs\]|\(cht\)|\[cht\]|\(zh\)|\[zh\]|\(简\)|\[简\]|\(繁\)|\[繁\]|汉化|中文|简体|繁体|神游|ique|china|taiwan|hong kong)""", RegexOption.IGNORE_CASE)
    private val USA_TAG_REGEX = Regex("""(\(u\)|\[u\]|\(usa\b|\busa\b|\(us\)|美版)""", RegexOption.IGNORE_CASE)
    private val JAPAN_TAG_REGEX = Regex("""(\(j\)|\[j\]|\(japan\b|\bjpn\b|\bjapan\b|\(jp\)|日版)""", RegexOption.IGNORE_CASE)
    private val EUROPE_TAG_REGEX = Regex("""(\(e\)|\[e\]|\(europe\b|\beur\b|\beurope\b|\bpal\b|\bfra\b|\bger\b|\bspa\b|\bita\b|欧版)""", RegexOption.IGNORE_CASE)
    private val CJK_CHAR_REGEX = Regex("""[\u4e00-\u9fff]""")

    private val STRIP_BRACKETS_REGEX = Regex("""(\[[^\]]*\]|\([^)]*\)|【[^】]*】)""")
    private val STRIP_SUFFIX_REGEX = Regex("""(?i)\b(v\d+(\.\d+)*|rev\s*\d+|beta\s*\d*|proto\s*\d*|sample|demo|hack|kaizo|redux|version)\b""")
    private val STRIP_CN_SUFFIX_REGEX = Regex("""(汉化版?|中文版?|简体版?|繁体版?|日版|美版|欧版|完整版|修正版|最终版|改版|修改版)""")

    fun classifyEdition(rom: UserRomEntry): RomEditionKind {
        val fn = rom.fileName
        val title = rom.displayTitle
        val reg = "${rom.region} ${rom.pmRegion}"
        val combinedNameAndTitle = "$fn $title"

        if (rom.isHack || HACK_EN_REGEX.containsMatchIn(combinedNameAndTitle) || HACK_CN_REGEX.containsMatchIn(combinedNameAndTitle)) {
            return RomEditionKind.HACK
        }

        val cnSource = "$reg $fn"
        if (CHINESE_TAG_REGEX.containsMatchIn(cnSource) || CHINESE_TAG_REGEX.containsMatchIn(title)) {
            return RomEditionKind.CHINESE
        }

        val regionAndFile = "$reg $fn"
        if (USA_TAG_REGEX.containsMatchIn(regionAndFile)) {
            return RomEditionKind.USA
        }
        if (JAPAN_TAG_REGEX.containsMatchIn(regionAndFile)) {
            return RomEditionKind.JAPAN
        }
        if (EUROPE_TAG_REGEX.containsMatchIn(regionAndFile)) {
            return RomEditionKind.EUROPE
        }

        // 若文件名本身为中文命名且不含上述美/日/欧标记，视作中文汉化 ROM
        if (CJK_CHAR_REGEX.containsMatchIn(fn)) {
            return RomEditionKind.CHINESE
        }

        // 用 4 位产品号末位作最终保底（如 BPEE=美, BPEJ=日, BPEP=欧, BPEC=中）
        val s = rom.baseSerial.ifBlank { rom.serial }.trim().uppercase(Locale.US)
        if (s.length >= 4 && s.substring(0, 3) !in setOf("AGB", "000")) {
            when (s[3]) {
                'C' -> return RomEditionKind.CHINESE
                'E' -> return RomEditionKind.USA
                'J' -> return RomEditionKind.JAPAN
                'P', 'F', 'D', 'S', 'I', 'H', 'X' -> return RomEditionKind.EUROPE
            }
        }

        return RomEditionKind.OTHER
    }

    fun buildVersionTag(rom: UserRomEntry, edition: RomEditionKind): String {
        val raw = rom.fileName.substringBeforeLast('.')
        val matches = Regex("""(?:\(([^)]+)\)|\[([^\]]+)\]|【([^】]+)】)""")
            .findAll(raw)
            .mapNotNull { m -> m.groupValues.drop(1).firstOrNull { it.isNotBlank() }?.trim() }
            .filter { tag ->
                val low = tag.lowercase(Locale.US)
                low !in setOf("!", "u", "j", "e", "usa", "japan", "europe", "c", "cn") &&
                    tag.length <= 18
            }
            .distinct()
            .take(2)
            .toList()
        return if (matches.isNotEmpty()) {
            "${edition.badgeLabel} · ${matches.joinToString(" ")}"
        } else if (rom.serial.isNotBlank()) {
            "${edition.badgeLabel} · ${rom.serial}"
        } else {
            edition.badgeLabel
        }
    }

    fun cleanBaseTitle(raw: String): String {
        var text = raw.substringBeforeLast(".gba").substringBeforeLast(".GBA")
            .substringBeforeLast(".zip").substringBeforeLast(".ZIP")
        text = STRIP_BRACKETS_REGEX.replace(text, " ")
        text = STRIP_CN_SUFFIX_REGEX.replace(text, " ")
        text = STRIP_SUFFIX_REGEX.replace(text, " ")
        text = text.replace(Regex("""[-_:：·]+$"""), "").replace(Regex("""\s+"""), " ").trim()
        return text
    }

    fun validSerialPrefix(rom: UserRomEntry): String? {
        val candidates = listOf(rom.baseSerial, rom.serial)
        for (raw in candidates) {
            val clean = raw.trim().uppercase(Locale.US).filter { it.isLetterOrDigit() }
            if (clean.length >= 3) {
                val p3 = clean.substring(0, 3)
                if (p3 !in GENERIC_SERIAL_PREFIXES && (p3[0].isLetter())) {
                    return p3
                }
            }
        }
        return null
    }

    fun computeNormalizedTitleKey(rom: UserRomEntry): String? {
        val enClean = cleanBaseTitle(rom.englishTitle)
        if (enClean.isNotBlank()) {
            val norm = enClean.lowercase(Locale.US).replace(Regex("""[^a-z0-9]"""), "")
            if (norm.length >= 4) return "en:$norm"
        }
        val zhClean = cleanBaseTitle(rom.zhTitle.ifBlank { rom.displayTitle })
        if (zhClean.isNotBlank()) {
            val normCjk = zhClean.lowercase(Locale.US).replace(Regex("""[^a-z0-9\u4e00-\u9fff]"""), "")
            val hasCjk = CJK_CHAR_REGEX.containsMatchIn(normCjk)
            if ((hasCjk && normCjk.length >= 2) || (!hasCjk && normCjk.length >= 4)) {
                return "title:$normCjk"
            }
        }
        return null
    }

    fun computeGroupKey(rom: UserRomEntry): String {
        if (rom.isBuiltInCalibration) return "cal:${rom.romId}"
        if (rom.pmGameId > 0) return "pm:${rom.pmGameId}"
        validSerialPrefix(rom)?.let { return "ser:$it" }
        computeNormalizedTitleKey(rom)?.let { return it }
        return "rom:${rom.romId}"
    }

    fun aggregate(
        roms: List<UserRomEntry>,
        mergeEnabled: Boolean = true,
        preferredRomByGroup: Map<String, String> = emptyMap(),
        preferHackEdition: Boolean = false
    ): List<AggregatedGame> {
        if (roms.isEmpty()) return emptyList()

        if (!mergeEnabled) {
            return roms.map { rom ->
                buildAggregatedGame(
                    groupKey = "rom:${rom.romId}",
                    groupRoms = listOf(rom),
                    preferredRomId = null,
                    preferHackEdition = preferHackEdition
                )
            }
        }

        // Union-Find 合并共享 pmGameId、有效 3 位 serial 前缀或归一化标题的 ROM
        val n = roms.size
        val parent = IntArray(n) { it }
        fun find(x: Int): Int {
            var root = x
            while (parent[root] != root) root = parent[root]
            var curr = x
            while (curr != root) {
                val next = parent[curr]
                parent[curr] = root
                curr = next
            }
            return root
        }
        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[rb] = ra
        }

        val tokenOwner = HashMap<String, Int>(n * 3)
        roms.forEachIndexed { idx, rom ->
            if (rom.isBuiltInCalibration) return@forEachIndexed
            val keys = buildList {
                if (rom.pmGameId > 0) add("pm:${rom.pmGameId}")
                validSerialPrefix(rom)?.let { add("ser:$it") }
                computeNormalizedTitleKey(rom)?.let { add(it) }
            }
            for (k in keys) {
                val existing = tokenOwner[k]
                if (existing == null) {
                    tokenOwner[k] = idx
                } else {
                    union(existing, idx)
                }
            }
        }

        val clusters = LinkedHashMap<Int, MutableList<UserRomEntry>>()
        roms.forEachIndexed { idx, rom ->
            clusters.getOrPut(find(idx)) { mutableListOf() }.add(rom)
        }

        return clusters.values.map { cluster ->
            // 稳定 groupKey：优先选取 pmGameId -> validSerialPrefix -> normTitle -> romId
            val stableKey = cluster.asSequence()
                .map { computeGroupKey(it) }
                .sortedBy {
                    when {
                        it.startsWith("cal:") -> 0
                        it.startsWith("pm:") -> 1
                        it.startsWith("ser:") -> 2
                        it.startsWith("en:") -> 3
                        it.startsWith("title:") -> 4
                        else -> 5
                    }
                }
                .first()
            buildAggregatedGame(
                groupKey = stableKey,
                groupRoms = cluster,
                preferredRomId = preferredRomByGroup[stableKey],
                preferHackEdition = preferHackEdition
            )
        }
    }

    private fun buildAggregatedGame(
        groupKey: String,
        groupRoms: List<UserRomEntry>,
        preferredRomId: String?,
        preferHackEdition: Boolean
    ): AggregatedGame {
        val versionItems = groupRoms
            .map { rom ->
                val ed = classifyEdition(rom)
                GameVersionItem(
                    rom = rom,
                    edition = ed,
                    versionTag = buildVersionTag(rom, ed)
                )
            }
            .sortedWith(
                compareBy<GameVersionItem> { item ->
                    if (preferHackEdition && item.edition == RomEditionKind.HACK) -1 else item.edition.priority
                }.thenByDescending { it.rom.pmGameId > 0 || it.rom.coverKey.isNotBlank() }
                    .thenBy { it.rom.fileName.lowercase(Locale.US) }
            )

        val activeItem = preferredRomId?.let { id ->
            versionItems.firstOrNull { it.rom.romId == id }
        } ?: versionItems.first()

        // 单一封面源：优先非改版 + 带官方封面键/PM ID 的版本
        val artworkRom = versionItems.firstOrNull {
            it.edition != RomEditionKind.HACK && (it.rom.pmGameId > 0 || it.rom.coverKey.isNotBlank())
        }?.rom ?: versionItems.firstOrNull { it.edition != RomEditionKind.HACK }?.rom
            ?: activeItem.rom

        // 完整元数据来源（防止纯汉化/改版缺年份、厂商、法米通评分）
        val metaRom = versionItems.firstOrNull {
            it.edition != RomEditionKind.HACK && it.rom.releaseYear.isNotBlank()
        }?.rom ?: artworkRom

        val cleanTitle = pickCleanDisplayTitle(activeItem, artworkRom, versionItems)

        val famitsuAward = sequenceOf(activeItem.rom, metaRom, artworkRom)
            .plus(versionItems.asSequence().map { it.rom })
            .mapNotNull { r -> FamitsuCatalog.resolve(r.serial, r.baseSerial, r.englishTitle, r.displayTitle) }
            .firstOrNull()

        val resolvedSeries = sequenceOf(activeItem.rom, metaRom, artworkRom)
            .plus(versionItems.asSequence().map { it.rom })
            .map { r ->
                SeriesCatalog.detectSeries(
                    displayTitle = r.displayTitle,
                    englishTitle = r.englishTitle,
                    existingSeries = r.seriesName,
                    serial = r.baseSerial.ifBlank { r.serial }
                )
            }
            .firstOrNull { it.isNotBlank() } ?: ""

        val resolvedGenre = MuseumTaxonomy.classifyGenre(
            rawGenre = metaRom.genre.ifBlank { activeItem.rom.genre },
            title = "${metaRom.displayTitle} ${metaRom.englishTitle}"
        )

        val resolvedStudio = MuseumTaxonomy.normalizeStudio(
            publisher = metaRom.publisher.ifBlank { activeItem.rom.publisher },
            developer = metaRom.developer.ifBlank { activeItem.rom.developer }
        )

        val releaseYear = versionItems
            .mapNotNull { item ->
                val y = item.rom.releaseYear.trim()
                val num = y.take(4).toIntOrNull()
                if (num != null && num in 1995..2030) num to y else null
            }
            .minByOrNull { it.first }
            ?.second
            ?: metaRom.releaseYear

        return AggregatedGame(
            groupKey = groupKey,
            activeRom = activeItem.rom,
            artworkRom = artworkRom,
            displayTitle = cleanTitle,
            versions = versionItems,
            activeEdition = activeItem.edition,
            famitsuAward = famitsuAward,
            resolvedSeries = resolvedSeries,
            resolvedGenre = resolvedGenre,
            resolvedStudio = resolvedStudio,
            releaseYear = releaseYear,
            isFavorite = versionItems.any { it.rom.isFavorite },
            lastPlayedMs = versionItems.maxOfOrNull { it.rom.lastPlayedMs } ?: 0L,
            totalPlayTimeSeconds = versionItems.sumOf { it.rom.playTimeSeconds },
            hasHackVersion = versionItems.any { it.edition == RomEditionKind.HACK },
            hasChineseVersion = versionItems.any { it.edition == RomEditionKind.CHINESE }
        )
    }

    private fun pickCleanDisplayTitle(
        activeItem: GameVersionItem,
        artworkRom: UserRomEntry,
        versions: List<GameVersionItem>
    ): String {
        val candidates = listOfNotNull(
            activeItem.rom.zhTitle.takeIf { it.isNotBlank() },
            versions.firstOrNull { it.edition != RomEditionKind.HACK && it.rom.zhTitle.isNotBlank() }?.rom?.zhTitle,
            cleanBaseTitle(activeItem.rom.displayTitle).takeIf { CJK_CHAR_REGEX.containsMatchIn(it) },
            artworkRom.zhTitle.takeIf { it.isNotBlank() },
            cleanBaseTitle(artworkRom.displayTitle).takeIf { it.isNotBlank() },
            cleanBaseTitle(activeItem.rom.displayTitle).takeIf { it.isNotBlank() },
            activeItem.rom.displayTitle
        )
        return candidates.firstOrNull()?.let { cleanBaseTitle(it).ifBlank { it } } ?: activeItem.rom.displayTitle
    }
}
