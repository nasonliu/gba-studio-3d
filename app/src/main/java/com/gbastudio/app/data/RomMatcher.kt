package com.gbastudio.app.data

data class CatalogGameRecord(
    val id: Long,
    val title: String,
    val zhTitle: String,
    val normTitle: String,
    val serial: String,
    val crc32: String,
    val region: String,
    val language: String,
    val developer: String,
    val publisher: String,
    val genre: String,
    val releaseYear: String,
    val coverKey: String,
    val snapKey: String,
    val isHack: Boolean,
    val baseSerial: String,
    val description: String
)

data class CatalogHackRecord(
    val id: Long,
    val title: String,
    val zhTitle: String,
    val normTitle: String,
    val crc32: String,
    val baseRomName: String,
    val baseNormTitle: String,
    val baseSerial: String,
    val developer: String,
    val genre: String,
    val releaseYear: String,
    val description: String
)

data class MatchedRomInfo(
    val displayTitle: String,
    val englishTitle: String,
    val zhTitle: String,
    val serial: String,
    val baseSerial: String,
    val crc32: String,
    val region: String,
    val developer: String,
    val publisher: String,
    val genre: String,
    val releaseYear: String,
    val coverKey: String,
    val snapKey: String,
    val isHackOrTranslation: Boolean,
    val matchSource: String,
    val description: String
)

interface CatalogLookup {
    fun findGameByCrc(crc32: String): CatalogGameRecord?
    fun findHackByCrc(crc32: String): CatalogHackRecord?
    fun findBestGameBySerial(serial: String): CatalogGameRecord?
    fun findBestGameByNormTitle(normTitle: String): CatalogGameRecord?
    fun findHackByNormTitle(normTitle: String): CatalogHackRecord?
    fun findZhAlias(normTitle: String): String?
}

object RomMatcher {
    private val parenRegex = Regex("\\s*\\([^)]*\\)")
    private val bracketRegex = Regex("\\s*\\[[^\\]]*\\]")
    private val nonAlnumRegex = Regex("[^a-zA-Z0-9]+")
    private val multiSpaceRegex = Regex("\\s+")

    // 常见中文文件名别名映射，便于纯中文命名的改版/汉化 ROM 直接找到英文原版元数据
    private val chineseKeywordAliases = listOf(
        "绿宝石" to "pokemon emerald version",
        "究极绿宝石" to "pokemon emerald version",
        "红宝石" to "pokemon ruby version",
        "蓝宝石" to "pokemon sapphire version",
        "火红" to "pokemon firered version",
        "叶绿" to "pokemon leafgreen version",
        "宝可梦" to "pokemon",
        "口袋妖怪" to "pokemon",
        "晓月圆舞曲" to "castlevania aria of sorrow",
        "白夜协奏曲" to "castlevania harmony of dissonance",
        "月轮" to "castlevania circle of the moon",
        "恶魔城" to "castlevania",
        "黄金太阳" to "golden sun",
        "烈火之剑" to "fire emblem",
        "封印之剑" to "fire emblem fuuin no tsurugi",
        "圣魔之光石" to "fire emblem the sacred stones",
        "火焰纹章" to "fire emblem",
        "零点任务" to "metroid zero mission",
        "银河战士融合" to "metroid fusion",
        "缩小帽" to "legend of zelda the the minish cap",
        "高级战争" to "advance wars",
        "星之卡比" to "kirby",
        "镜之大迷宫" to "kirby the amazing mirror",
        "梦之泉" to "kirby nightmare in dream land",
        "逆转裁判" to "gyakuten saiban",
        "牧场物语" to "harvest moon friends of mineral town",
        "铸剑物语" to "summon night swordcraft story",
        "节奏天国" to "rhythm tengoku",
        "地球冒险3" to "mother 3",
        "瓦里奥" to "wario",
        "洛克人zero" to "mega man zero",
        "超级机器人大战" to "super robot taisen"
    )

    fun normalizeTitle(raw: String): String {
        var s = parenRegex.replace(raw, "")
        s = bracketRegex.replace(s, "")
        s = nonAlnumRegex.replace(s, " ").trim().lowercase()
        return multiSpaceRegex.replace(s, " ")
    }

    fun looksLikeHackOrTranslation(fileName: String): Boolean {
        val lower = fileName.lowercase()
        return lower.contains("[汉") ||
            lower.contains("[简") ||
            lower.contains("[繁") ||
            lower.contains("[chs") ||
            lower.contains("[cht") ||
            lower.contains("hack") ||
            lower.contains("[t-") ||
            lower.contains("改版") ||
            lower.contains("汉化") ||
            lower.contains("中文") ||
            lower.contains("unbound") ||
            lower.contains("radical red") ||
            lower.contains("kaizo") ||
            lower.contains("emerald rogue")
    }

    fun match(
        fileNameStem: String,
        header: GbaHeaderInfo?,
        catalog: CatalogLookup
    ): MatchedRomInfo {
        val crc = header?.crc32Hex?.uppercase().orEmpty()
        val headerSerial = header?.gameCode?.uppercase().orEmpty()
        val normFile = normalizeTitle(fileNameStem)

        // Level 1: Exact official No-Intro CRC32 match
        if (crc.isNotEmpty()) {
            val exact = catalog.findGameByCrc(crc)
            if (exact != null) {
                val display = exact.zhTitle.ifBlank { exact.title }
                return MatchedRomInfo(
                    displayTitle = display,
                    englishTitle = exact.title,
                    zhTitle = exact.zhTitle,
                    serial = exact.serial,
                    baseSerial = exact.baseSerial.ifBlank { exact.serial },
                    crc32 = crc,
                    region = exact.region,
                    developer = exact.developer,
                    publisher = exact.publisher,
                    genre = exact.genre,
                    releaseYear = exact.releaseYear,
                    coverKey = exact.coverKey,
                    snapKey = exact.snapKey,
                    isHackOrTranslation = exact.isHack,
                    matchSource = "CRC 精确官方匹配",
                    description = exact.description
                )
            }

            // Level 2: Exact ROM Hack CRC32 match
            val hack = catalog.findHackByCrc(crc)
            if (hack != null) {
                val baseGame = hack.baseSerial.takeIf { it.isNotEmpty() }?.let { catalog.findBestGameBySerial(it) }
                    ?: hack.baseNormTitle.takeIf { it.isNotEmpty() }?.let { catalog.findBestGameByNormTitle(it) }
                val zh = hack.zhTitle.ifBlank { baseGame?.zhTitle?.let { "$it [改版]" }.orEmpty() }
                return MatchedRomInfo(
                    displayTitle = zh.ifBlank { hack.title },
                    englishTitle = hack.title,
                    zhTitle = zh,
                    serial = headerSerial.ifBlank { hack.baseSerial },
                    baseSerial = hack.baseSerial.ifBlank { baseGame?.serial.orEmpty() },
                    crc32 = crc,
                    region = baseGame?.region ?: "Hack / 改版",
                    developer = hack.developer.ifBlank { baseGame?.developer.orEmpty() },
                    publisher = baseGame?.publisher ?: "ROM Hack",
                    genre = hack.genre.ifBlank { baseGame?.genre ?: "Rom Hack" },
                    releaseYear = hack.releaseYear.ifBlank { baseGame?.releaseYear.orEmpty() },
                    coverKey = baseGame?.coverKey.orEmpty(),
                    snapKey = baseGame?.snapKey.orEmpty(),
                    isHackOrTranslation = true,
                    matchSource = "CRC 精确改版库匹配",
                    description = hack.description
                )
            }
        }

        // Level 2.5: Popular Community Hack by normalized filename
        if (normFile.isNotEmpty()) {
            val namedHack = catalog.findHackByNormTitle(normFile)
            if (namedHack != null) {
                val baseGame = namedHack.baseSerial.takeIf { it.isNotEmpty() }?.let { catalog.findBestGameBySerial(it) }
                    ?: namedHack.baseNormTitle.takeIf { it.isNotEmpty() }?.let { catalog.findBestGameByNormTitle(it) }
                val zh = namedHack.zhTitle.ifBlank { baseGame?.zhTitle?.let { "$it [改版]" }.orEmpty() }
                return MatchedRomInfo(
                    displayTitle = zh.ifBlank { namedHack.title },
                    englishTitle = namedHack.title,
                    zhTitle = zh,
                    serial = headerSerial.ifBlank { namedHack.baseSerial },
                    baseSerial = namedHack.baseSerial.ifBlank { baseGame?.serial.orEmpty() },
                    crc32 = crc,
                    region = "改版 / Hack",
                    developer = namedHack.developer.ifBlank { baseGame?.developer.orEmpty() },
                    publisher = "ROM Hack",
                    genre = namedHack.genre.ifBlank { baseGame?.genre ?: "Rom Hack" },
                    releaseYear = namedHack.releaseYear.ifBlank { baseGame?.releaseYear.orEmpty() },
                    coverKey = baseGame?.coverKey.orEmpty(),
                    snapKey = baseGame?.snapKey.orEmpty(),
                    isHackOrTranslation = true,
                    matchSource = "社区热门改版匹配",
                    description = namedHack.description
                )
            }
        }

        // Level 3: Header 4-byte Game Code (Serial) fallback -> inherits cover/snaps/cheats for hacks & translations!
        if (headerSerial.length == 4) {
            val serialGame = catalog.findBestGameBySerial(headerSerial)
            if (serialGame != null) {
                val isMod = crc.isNotEmpty() && serialGame.crc32.isNotEmpty() && !crc.equals(serialGame.crc32, true)
                val hackFlag = isMod || looksLikeHackOrTranslation(fileNameStem)
                val cleanDisplay = if (looksLikeHackOrTranslation(fileNameStem) && fileNameStem.any { it.code > 127 }) {
                    fileNameStem
                } else {
                    serialGame.zhTitle.ifBlank { serialGame.title }
                }
                return MatchedRomInfo(
                    displayTitle = cleanDisplay,
                    englishTitle = serialGame.title,
                    zhTitle = serialGame.zhTitle,
                    serial = headerSerial,
                    baseSerial = serialGame.serial,
                    crc32 = crc,
                    region = if (hackFlag) "${serialGame.region} · 改版/汉化" else serialGame.region,
                    developer = serialGame.developer,
                    publisher = serialGame.publisher,
                    genre = serialGame.genre,
                    releaseYear = serialGame.releaseYear,
                    coverKey = serialGame.coverKey,
                    snapKey = serialGame.snapKey,
                    isHackOrTranslation = hackFlag,
                    matchSource = "Header 编号 ($headerSerial) 关联",
                    description = serialGame.description
                )
            }
        }

        // Level 4: Normalized filename or Chinese keyword alias fallback
        val aliasCandidates = buildList {
            if (normFile.isNotEmpty()) add(normFile)
            val lowerStem = fileNameStem.lowercase()
            for ((kw, eng) in chineseKeywordAliases) {
                if (lowerStem.contains(kw)) add(eng)
            }
        }
        for (cand in aliasCandidates) {
            val game = catalog.findBestGameByNormTitle(cand)
            if (game != null) {
                val hackFlag = looksLikeHackOrTranslation(fileNameStem)
                return MatchedRomInfo(
                    displayTitle = if (fileNameStem.any { it.code > 127 }) fileNameStem else game.zhTitle.ifBlank { game.title },
                    englishTitle = game.title,
                    zhTitle = game.zhTitle,
                    serial = headerSerial.ifBlank { game.serial },
                    baseSerial = game.serial,
                    crc32 = crc,
                    region = if (hackFlag) "改版/汉化" else game.region,
                    developer = game.developer,
                    publisher = game.publisher,
                    genre = game.genre,
                    releaseYear = game.releaseYear,
                    coverKey = game.coverKey,
                    snapKey = game.snapKey,
                    isHackOrTranslation = hackFlag,
                    matchSource = "名称智能匹配",
                    description = game.description
                )
            }
        }

        // Level 5: Procedural fallback (still works seamlessly with Header serial & filename)
        val fallbackZh = normFile.takeIf { it.isNotEmpty() }?.let { catalog.findZhAlias(it) }.orEmpty()
        return MatchedRomInfo(
            displayTitle = fallbackZh.ifBlank { fileNameStem },
            englishTitle = header?.internalTitle?.ifBlank { fileNameStem } ?: fileNameStem,
            zhTitle = fallbackZh,
            serial = headerSerial.ifBlank { "HOME" },
            baseSerial = headerSerial,
            crc32 = crc,
            region = if (looksLikeHackOrTranslation(fileNameStem)) "改版 / 自制" else "未知区域",
            developer = "Community / Homebrew",
            publisher = "",
            genre = "GBA ROM",
            releaseYear = "",
            coverKey = "",
            snapKey = "",
            isHackOrTranslation = looksLikeHackOrTranslation(fileNameStem),
            matchSource = "本地卡带特征生成",
            description = ""
        )
    }
}
