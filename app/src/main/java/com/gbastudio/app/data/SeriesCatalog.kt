package com.gbastudio.app.data

/**
 * 博物馆“系列展厅”分组识别器：
 * 1. 若已从外部 Pocket Museum / 手动覆盖获取官方 series 名称，优先规范化为统一中文展厅名；
 * 2. 否则先按 GBA 3 位权威产品前缀识别，再按中英文经典作品关键字匹配；
 * 3. “瓦力欧”严格置于“马力欧”之前，避免瓦力欧制造/大陆系列误归入马力欧。
 */
object SeriesCatalog {

    data class SeriesMeta(
        val id: String,
        val englishSubtitle: String,
        val serialPrefixes: Set<String> = emptySet(),
        val keywords: List<String> = emptyList()
    )

    val allSeriesMeta: List<SeriesMeta> = listOf(
        SeriesMeta(
            id = "宝可梦",
            englishSubtitle = "POKÉMON",
            serialPrefixes = setOf("AXV", "AXP", "BPR", "BPG", "BPE", "BPN", "B24", "BPM", "BPJ"),
            keywords = listOf("宝可梦", "口袋妖怪", "神奇宝贝", "宠物小精灵", "pokemon", "pokémon", "pocket monsters", "pinball ruby", "mystery dungeon")
        ),
        SeriesMeta(
            id = "瓦力欧",
            englishSubtitle = "WARIO",
            serialPrefixes = setOf("AWA", "AZW", "RZW"),
            keywords = listOf("瓦力欧", "瓦里奥", "waliou", "wario", "warioware", "made in wario")
        ),
        SeriesMeta(
            id = "马力欧",
            englishSubtitle = "SUPER MARIO",
            serialPrefixes = setOf("AMA", "AA2", "A3M", "BMJ", "BTM", "BMG", "B88", "B3M", "BZP", "AYO", "KYG", "FSM"),
            keywords = listOf("马力欧", "马里奥", "maliou", "mario", "yoshi", "耀西", "路易吉", "luigi", "paper mario")
        ),
        SeriesMeta(
            id = "火焰纹章",
            englishSubtitle = "FIRE EMBLEM",
            serialPrefixes = setOf("AFE", "AE7", "BE8"),
            keywords = listOf("火焰纹章", "火焰之纹章", "圣火降魔录", "fire emblem", "封印之剑", "烈火之剑", "圣魔之光石", "fuuin no tsurugi", "rekka no ken")
        ),
        SeriesMeta(
            id = "塞尔达传说",
            englishSubtitle = "THE LEGEND OF ZELDA",
            serialPrefixes = setOf("AZL", "BZM", "FZL"),
            keywords = listOf("塞尔达", "zelda", "minish cap", "缩小帽", "众神的三角力量", "四支剑", "four swords", "triforce")
        ),
        SeriesMeta(
            id = "恶魔城",
            englishSubtitle = "CASTLEVANIA",
            serialPrefixes = setOf("AAM", "ACH", "A2C", "FAD"),
            keywords = listOf("恶魔城", "castlevania", "晓月圆舞曲", "白夜协奏曲", "月轮", "akumajou", "aria of sorrow", "harmony of dissonance", "circle of the moon")
        ),
        SeriesMeta(
            id = "银河战士",
            englishSubtitle = "METROID",
            serialPrefixes = setOf("AMT", "BMX", "FMR"),
            keywords = listOf("银河战士", "密特罗德", "metroid")
        ),
        SeriesMeta(
            id = "洛克人",
            englishSubtitle = "MEGA MAN",
            serialPrefixes = setOf("ARE", "AE2", "A3X", "A6B", "B4B", "BRK", "BRB", "BR5", "AZ3", "BZ3", "B6Z", "B4Z"),
            keywords = listOf("洛克人", "mega man", "megaman", "rockman")
        ),
        SeriesMeta(
            id = "星之卡比",
            englishSubtitle = "KIRBY",
            serialPrefixes = setOf("A7K", "B8K"),
            keywords = listOf("星之卡比", "卡比", "kirby", "梦之泉", "镜之大迷宫", "amazing mirror", "nightmare in dream land")
        ),
        SeriesMeta(
            id = "最终幻想",
            englishSubtitle = "FINAL FANTASY",
            serialPrefixes = setOf("AFX", "BFF", "BF4", "BF5", "BF6"),
            keywords = listOf("最终幻想", "太空战士", "final fantasy", "ffta", "dawn of souls")
        ),
        SeriesMeta(
            id = "黄金太阳",
            englishSubtitle = "GOLDEN SUN",
            serialPrefixes = setOf("AGS", "AGF"),
            keywords = listOf("黄金太阳", "golden sun", "ougon no taiyou")
        ),
        SeriesMeta(
            id = "逆转裁判",
            englishSubtitle = "ACE ATTORNEY",
            serialPrefixes = setOf("AGY", "A3G", "BG3"),
            keywords = listOf("逆转裁判", "gyakuten saiban", "ace attorney", "phoenix wright")
        ),
        SeriesMeta(
            id = "高级战争",
            englishSubtitle = "ADVANCE WARS",
            serialPrefixes = setOf("AWR", "AW2", "BFR"),
            keywords = listOf("高级战争", "advance wars", "famicom wars", "game boy wars")
        ),
        SeriesMeta(
            id = "牧场物语",
            englishSubtitle = "HARVEST MOON",
            serialPrefixes = setOf("A4N", "BFG"),
            keywords = listOf("牧场物语", "harvest moon", "矿石镇", "friends of mineral town")
        ),
        SeriesMeta(
            id = "超级机器人大战",
            englishSubtitle = "SUPER ROBOT WARS",
            serialPrefixes = setOf("ASR", "AS2", "BSR", "BJ2", "BAJ"),
            keywords = listOf("机器人大战", "机战", "super robot", "taisen", "og2", "original generation")
        ),
        SeriesMeta(
            id = "游戏王",
            englishSubtitle = "YU-GI-OH!",
            serialPrefixes = setOf("AYD", "AY5", "AY6", "AY7", "BY4", "BY6", "BYG"),
            keywords = listOf("游戏王", "yu-gi-oh", "yugioh", "duel monsters")
        ),
        SeriesMeta(
            id = "索尼克",
            englishSubtitle = "SONIC THE HEDGEHOG",
            serialPrefixes = setOf("ASO", "A2N", "B3N", "BSO"),
            keywords = listOf("索尼克", "音速小子", "sonic", "chao")
        ),
        SeriesMeta(
            id = "龙珠",
            englishSubtitle = "DRAGON BALL",
            serialPrefixes = setOf("ALG", "ALF", "BGZ", "BDV"),
            keywords = listOf("龙珠", "七龙珠", "dragon ball", "dragonball", "goku", "悟空")
        ),
        SeriesMeta(
            id = "地球冒险",
            englishSubtitle = "MOTHER",
            serialPrefixes = setOf("A2M", "B3J"),
            keywords = listOf("地球冒险", "mother 1", "mother 2", "mother 3", "mother1+2", "earthbound")
        ),
        SeriesMeta(
            id = "铸剑物语",
            englishSubtitle = "SUMMON NIGHT",
            serialPrefixes = setOf("ASN", "BSN", "BS3"),
            keywords = listOf("铸剑物语", "summon night", "召唤之夜", "craftsword", "swordcraft")
        ),
        SeriesMeta(
            id = "节奏天国",
            englishSubtitle = "RHYTHM HEAVEN",
            serialPrefixes = setOf("BRI"),
            keywords = listOf("节奏天国", "rhythm tengoku", "rhythm heaven")
        ),
        SeriesMeta(
            id = "王国之心",
            englishSubtitle = "KINGDOM HEARTS",
            serialPrefixes = setOf("BKH"),
            keywords = listOf("王国之心", "kingdom hearts", "记忆之链", "chain of memories")
        ),
        SeriesMeta(
            id = "合金弹头",
            englishSubtitle = "METAL SLUG",
            serialPrefixes = setOf("BSL"),
            keywords = listOf("合金弹头", "越战", "metal slug")
        ),
        SeriesMeta(
            id = "我们的太阳",
            englishSubtitle = "BOKTAI",
            serialPrefixes = setOf("U3I", "U32", "U33"),
            keywords = listOf("我们的太阳", "boktai", "taiyou")
        ),
        SeriesMeta(
            id = "光明之魂",
            englishSubtitle = "SHINING SERIES",
            serialPrefixes = setOf("ASH", "BSH", "BSF"),
            keywords = listOf("光明之魂", "光明力量", "shining soul", "shining force")
        ),
        SeriesMeta(
            id = "圣剑传说",
            englishSubtitle = "MANA SERIES",
            serialPrefixes = setOf("AVS"),
            keywords = listOf("圣剑传说", "新约圣剑", "sword of mana", "seiken densetsu")
        ),
        SeriesMeta(
            id = "传说系列",
            englishSubtitle = "TALES OF",
            serialPrefixes = setOf("ANP", "BTX"),
            keywords = listOf("幻想传说", "换装迷宫", "世界传说", "tales of phantasia", "tales of the world")
        ),
        SeriesMeta(
            id = "勇者斗恶龙",
            englishSubtitle = "DRAGON QUEST",
            serialPrefixes = setOf("ADQ", "BQM", "BSM"),
            keywords = listOf("勇者斗恶龙", "特鲁尼克", "史莱姆", "dragon quest", "torneko", "slime mori")
        ),
        SeriesMeta(
            id = "F-ZERO",
            englishSubtitle = "F-ZERO",
            serialPrefixes = setOf("AFZ", "BFZ", "BFC"),
            keywords = listOf("f-zero", "fzero", "极速F零")
        ),
        SeriesMeta(
            id = "大金刚",
            englishSubtitle = "DONKEY KONG",
            serialPrefixes = setOf("ADK", "BD2", "BD3", "BDK"),
            keywords = listOf("大金刚", "森喜刚", "donkey kong", "dk king of swing")
        ),
        SeriesMeta(
            id = "古惑狼",
            englishSubtitle = "CRASH BANDICOOT",
            serialPrefixes = setOf("ACQ", "AC8", "BC2", "BCN"),
            keywords = listOf("古惑狼", "crash bandicoot", "crash purple", "crash nitro")
        ),
        SeriesMeta(
            id = "小龙斯派罗",
            englishSubtitle = "SPYRO",
            serialPrefixes = setOf("ASP", "AS8", "BSY"),
            keywords = listOf("小龙斯派罗", "斯派罗", "spyro")
        ),
        SeriesMeta(
            id = "拳皇",
            englishSubtitle = "THE KING OF FIGHTERS",
            serialPrefixes = setOf("AKF", "BKF"),
            keywords = listOf("拳皇", "格斗之王", "king of fighters", "kof ex")
        ),
        SeriesMeta(
            id = "街头霸王",
            englishSubtitle = "STREET FIGHTER",
            serialPrefixes = setOf("ASF", "BS2"),
            keywords = listOf("街头霸王", "街霸", "street fighter")
        ),
        SeriesMeta(
            id = "海贼王",
            englishSubtitle = "ONE PIECE",
            serialPrefixes = setOf("AOP", "BOP"),
            keywords = listOf("海贼王", "航海王", "one piece")
        ),
        SeriesMeta(
            id = "火影忍者",
            englishSubtitle = "NARUTO",
            serialPrefixes = setOf("ANR", "BNR", "BN2"),
            keywords = listOf("火影忍者", "火影", "naruto")
        ),
        SeriesMeta(
            id = "实况足球",
            englishSubtitle = "WINNING ELEVEN",
            serialPrefixes = setOf("AWE", "BWE"),
            keywords = listOf("实况足球", "winning eleven", "pro evolution")
        ),
        SeriesMeta(
            id = "真女神转生",
            englishSubtitle = "SHIN MEGAMI TENSEI",
            serialPrefixes = setOf("AMD", "BMD"),
            keywords = listOf("女神转生", "恶魔之子", "megami tensei", "demikids", "devil children")
        ),
        SeriesMeta(
            id = "炸弹人",
            englishSubtitle = "BOMBERMAN",
            serialPrefixes = setOf("ABM", "BBM", "FBM"),
            keywords = listOf("炸弹人", "bomberman")
        ),
        SeriesMeta(
            id = "忍者神龟",
            englishSubtitle = "TMNT",
            serialPrefixes = setOf("ATM", "BTE", "BTJ"),
            keywords = listOf("忍者神龟", "teenage mutant ninja", "tmnt")
        ),
        SeriesMeta(
            id = "合金装备",
            englishSubtitle = "CLASSIC ACTION",
            serialPrefixes = emptySet(),
            keywords = listOf("双截龙", "double dragon", "魂斗罗", "contra", "忍者龙剑传", "忍龙")
        ),
        SeriesMeta(
            id = "SD高达",
            englishSubtitle = "SD GUNDAM",
            serialPrefixes = setOf("AGD", "BGD"),
            keywords = listOf("高达", "gundam")
        ),
        SeriesMeta(
            id = "钢之炼金术师",
            englishSubtitle = "FULLMETAL ALCHEMIST",
            serialPrefixes = setOf("BFA", "BF2"),
            keywords = listOf("钢之炼金术师", "钢炼", "fullmetal alchemist")
        )
    )

    private val metaById: Map<String, SeriesMeta> = allSeriesMeta.associateBy { it.id }

    private val prefixToSeries: Map<String, String> = buildMap {
        allSeriesMeta.forEach { meta ->
            meta.serialPrefixes.forEach { prefix ->
                if (prefix !in this) put(prefix, meta.id)
            }
        }
    }

    private val externalAliases: Map<String, String> = mapOf(
        "pokemon" to "宝可梦",
        "pokémon" to "宝可梦",
        "pocket monsters" to "宝可梦",
        "wario" to "瓦力欧",
        "warioware" to "瓦力欧",
        "mario" to "马力欧",
        "super mario" to "马力欧",
        "yoshi" to "马力欧",
        "fire emblem" to "火焰纹章",
        "zelda" to "塞尔达传说",
        "legend of zelda" to "塞尔达传说",
        "castlevania" to "恶魔城",
        "metroid" to "银河战士",
        "mega man" to "洛克人",
        "megaman" to "洛克人",
        "rockman" to "洛克人",
        "kirby" to "星之卡比",
        "final fantasy" to "最终幻想",
        "golden sun" to "黄金太阳",
        "ace attorney" to "逆转裁判",
        "gyakuten saiban" to "逆转裁判",
        "advance wars" to "高级战争",
        "harvest moon" to "牧场物语",
        "super robot wars" to "超级机器人大战",
        "yu-gi-oh" to "游戏王",
        "sonic" to "索尼克",
        "dragon ball" to "龙珠",
        "mother" to "地球冒险",
        "earthbound" to "地球冒险",
        "summon night" to "铸剑物语",
        "rhythm heaven" to "节奏天国",
        "rhythm tengoku" to "节奏天国",
        "kingdom hearts" to "王国之心",
        "metal slug" to "合金弹头",
        "boktai" to "我们的太阳",
        "shining" to "光明之魂",
        "mana" to "圣剑传说",
        "tales" to "传说系列",
        "dragon quest" to "勇者斗恶龙",
        "f-zero" to "F-ZERO",
        "donkey kong" to "大金刚",
        "crash bandicoot" to "古惑狼",
        "spyro" to "小龙斯派罗",
        "king of fighters" to "拳皇",
        "street fighter" to "街头霸王",
        "one piece" to "海贼王",
        "naruto" to "火影忍者",
        "winning eleven" to "实况足球",
        "megami tensei" to "真女神转生",
        "bomberman" to "炸弹人",
        "gundam" to "SD高达",
        "fullmetal alchemist" to "钢之炼金术师"
    )

    fun seriesSubtitle(series: String): String {
        val trimmed = series.trim()
        metaById[trimmed]?.let { return it.englishSubtitle }
        return if (trimmed.isEmpty()) "CLASSIC ARCHIVE" else trimmed.uppercase()
    }

    fun detectSeries(
        displayTitle: String,
        englishTitle: String,
        existingSeries: String = "",
        serial: String = ""
    ): String {
        val trimmed = existingSeries.trim()
        if (trimmed.isNotEmpty()) {
            val lower = trimmed.lowercase()
            if (metaById.containsKey(trimmed)) return trimmed
            for ((alias, canonical) in externalAliases) {
                if (lower.contains(alias)) return canonical
            }
            return trimmed
        }

        val cleanSerial = serial.trim().uppercase()
        if (cleanSerial.length >= 3) {
            val p3 = cleanSerial.substring(0, 3)
            // Note: AMA can overlap with rare media players; still confirm Mario keywords if AMA
            if (p3 == "AMA") {
                val hay = "${displayTitle.lowercase()} ${englishTitle.lowercase()}"
                if (hay.contains("mario") || hay.contains("马力欧") || hay.contains("马里奥") || hay.contains("maliou")) {
                    return "马力欧"
                }
            } else {
                prefixToSeries[p3]?.let { return it }
            }
        }

        val haystack = "${displayTitle.lowercase()} ${englishTitle.lowercase()}"
        for (meta in allSeriesMeta) {
            if (meta.keywords.any { haystack.contains(it) }) {
                return meta.id
            }
        }
        return ""
    }
}
