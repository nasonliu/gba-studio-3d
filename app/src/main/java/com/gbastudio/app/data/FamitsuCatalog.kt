package com.gbastudio.app.data

enum class FamitsuTier(
    val id: String,
    val label: String,
    val shortLabel: String,
    val minScore: Int
) {
    PLATINUM("platinum", "白金殿堂 (35-40)", "白金", 35),
    GOLD("gold", "金殿堂 (32-34)", "金殿堂", 32),
    SILVER("silver", "银殿堂 (30-31)", "银殿堂", 30)
}

data class FamitsuAward(
    val tier: FamitsuTier,
    val score: Int,
    val note: String
)

/**
 * ファミ通（Famitsu）GBA 殿堂级名作策展档案：
 * - 白金殿堂（Platinum Hall of Fame）：35–40 分
 * - 金殿堂（Gold Hall of Fame）：32–34 分
 * - 银殿堂（Silver Hall of Fame）：30–31 分
 * 同时通过 3 位 GBA 产品前缀（支持日/美/欧版与汉化改版继承）与标题关键字匹配。
 */
object FamitsuCatalog {
    private fun award(score: Int, note: String): FamitsuAward {
        val tier = when {
            score >= 35 -> FamitsuTier.PLATINUM
            score >= 32 -> FamitsuTier.GOLD
            else -> FamitsuTier.SILVER
        }
        return FamitsuAward(tier = tier, score = score, note = note)
    }

    // Keyed by 3-character GBA header game code prefix (e.g., BPEE -> BPE)
    private val prefixMap: Map<String, FamitsuAward> = mapOf(
        // === PLATINUM (35-40) ===
        "A88" to award(37, "GBA 最巅峰创意 RPG · 双人协同机制惊艳满分口碑"),
        "AFE" to award(36, "GBA 战棋开山白金名作 · 严谨关卡与角色塑造典范"),
        "BZM" to award(36, "Capcom × 任天堂共创 · 缩小帽匠心机关获白金评价"),
        "AXV" to award(36, "第三世代宝可梦丰缘起点 · 双打与特性系统革新作"),
        "AXP" to award(36, "第三世代宝可梦丰缘起点 · 双打与特性系统革新作"),
        "B8C" to award(36, "实时卡牌与动作完美交融 · GBA 演出巅峰之一"),
        "B8K" to award(36, "高自由度非线形迷宫探索 · 4 人同屏冒险神作"),
        "AT2" to award(36, "耐玩度极高的不可思议迷宫 · 白金殿堂重制典范"),
        "A3U" to award(35, "感人至深的叙事绝唱 · 音乐节奏连击战斗白金佳作"),
        "AE7" to award(35, "烈火之剑多主角双线剧情 · GBA 战略 RPG 标杆"),
        "RZW" to award(35, "内置陀螺仪体感名作 · 百种创意微游戏集大成者"),
        "AZL" to award(35, "众神的三角力量 + 四人之剑 · 掌机塞尔达常青树"),
        "B24" to award(35, "宝可梦迷宫赤之救助队 · 极高水准的剧情与收集深度"),
        "A3A" to award(35, "蜡笔手绘质感与关卡通关乐趣兼备的动作巅峰"),

        // === GOLD (32-34) ===
        "AMT" to award(34, "密特罗德融合 · 压迫感极强的科幻探索动作经典"),
        "BMX" to award(34, "零点任务 · 初代银河战士现代手感化黄金重制"),
        "AFX" to award(34, "最终幻想战略版 Advance · 丰富职业与法律系统神作"),
        "AGS" to award(34, "黄金太阳开启的封印 · 突破 GBA 机能的 3D 召唤特效"),
        "AGF" to award(34, "黄金太阳失落的时代 · 宏大世界探索与精神力解谜"),
        "AMK" to award(34, "马力欧卡丁车 Advance · 赛道数量与联机体验极佳"),
        "AA2" to award(34, "超马 World 完全移植版 · 全 96 出口极佳手感"),
        "AX4" to award(34, "超马 3 + 丰富关卡拓展 · 2D 平台动作百科全书"),
        "BE8" to award(34, "圣魔之光石 · 分支转职与自由练级最友好一作"),
        "BPE" to award(33, "宝可梦绿宝石完全体 · 对战开拓区耐玩数百小时"),
        "BPR" to award(33, "关都初代高清再临 · 无线适配器联机代表作"),
        "BPG" to award(33, "关都初代高清再临 · 无线适配器联机代表作"),
        "A2C" to award(33, "晓月圆舞曲 · 魂系统打造恶魔城系列最佳收集循环"),
        "ATO" to award(33, "皇家骑士团外传 · 深沉宿命剧情与硬核战棋玩法"),
        "AWA" to award(33, "瓦力欧寻宝记 · 变身机制与关卡设计鬼才典范"),
        "AZW" to award(33, "瓦力欧制造初代 · 5 秒一局开创全新品类先河"),
        "U3I" to award(33, "我们的太阳 · 小岛秀夫操刀真阳光传感器互动奇作"),
        "A3I" to award(33, "我们的太阳 · 真阳光传感器互动动作 RPG"),
        "U32" to award(33, "续·我们的太阳 · 武器锻造与地牢规模全面进化"),
        "A3J" to award(33, "逆转裁判 3 · 法庭推理剧本神级收官之作"),
        "A7K" to award(33, "梦之泉蒂拉克丝 · 最适合入门的高水准星之卡比"),
        "BTA" to award(33, "Treasure 打造手冢治虫名作 · 高速爽快清版天花板"),
        "A3X" to award(33, "洛克人 EXE3 · 系列剧情与系统口碑巅峰一作"),
        "A6B" to award(33, "洛克人 EXE3 · 系列剧情与系统口碑巅峰一作"),
        "B2R" to award(33, "超级机器人大战 OG2 · 原创剧情与战斗动画天花板"),
        "BD3" to award(33, "特鲁尼克大冒险 3 · 极高挑战性的 Roguelike 名作"),
        "BRI" to award(32, "节奏天国 · 任天堂 GBA 晚期极具魔性的音乐节拍杰作"),
        "ASB" to award(32, "逆转裁判初代 · 开创“异议あり”文字冒险先河"),
        "ACH" to award(32, "白夜协奏曲 · 双表里城堡设计鲜艳华丽的探索之作"),
        "AAM" to award(32, "月轮 · 卡片组合与挑战斗技场硬派 GBA 首发名作"),
        "BMG" to award(32, "马力欧高尔夫 RPG · 养成型体育模拟黄金代表作"),
        "BTM" to award(32, "马力欧网球 RPG · Camelot 打造极佳打击感与养成"),
        "BPP" to award(32, "宝可梦弹珠台红蓝宝石 · 完美手感与全图鉴收集乐趣"),
        "AE2" to award(32, "洛克人 EXE2 · 风格变换与晶片搭配大幅进化"),
        "BR5" to award(32, "洛克人 EXE6 · 兽化系统令联机战术达到系列顶点"),
        "BR6" to award(32, "洛克人 EXE6 · 兽化系统令联机战术达到系列顶点"),
        "BZ4" to award(32, "最终幻想 IV Advance · 追加角色与额外试炼迷宫"),
        "BZ5" to award(32, "最终幻想 V Advance · 新增四大隐藏职业黄金完全版"),
        "A62" to award(32, "洛克人 Zero 2 · 形态切换与 EX 技能手感全面飞跃"),
        "BZ3" to award(32, "洛克人 Zero 3 · 公认 Zero 四部曲剧情与手感最高点"),
        "V49" to award(32, "螺旋破坏者 · Game Freak 打造的硬核震动钻头动作"),
        "ASO" to award(32, "索尼克 Advance · 原汁原味 MD 时代高速卷轴正统回归"),
        "A2N" to award(32, "索尼克 Advance 2 · 极速冲刺手感与隐藏关设计极佳"),
        "B3S" to award(32, "索尼克 Advance 3 · 双角色搭档变换丰富路线"),
        "BM5" to award(32, "马力欧对森喜刚 · 益智动作巧思令人拍案叫绝"),
        "BHG" to award(32, "火枪英雄 Super Heroes · 财宝社爽快爆破动作名作"),
        "BGX" to award(32, "火枪英雄 Super Heroes · 财宝社爽快爆破动作名作"),
        "AMA" to award(32, "超级马力欧 Advance · 经久不衰的首发经典合集"),
        "BFF" to award(32, "最终幻想 1+2 黎明之魂 · 全面重绘像素与追加迷宫"),
        "AOG" to award(32, "机战 OG1 · 纯正掌机原创机体热血战略史诗"),
        "AVS" to award(32, "新约圣剑传说 · 水彩风格与武器成长系统黄金重制"),
        "AKR" to award(32, "滚滚棒 · 简单却令人欲罢不能的精确操作益智名作"),
        "U33" to award(32, "新我们的太阳 · 机车战与双主角系统扩展的诚意续作"),

        // === SILVER (30-31) ===
        "BZ6" to award(31, "最终幻想 VI Advance · 经典像素史诗最终掌机完全版"),
        "AWR" to award(31, "高级战争 · 回合制现代军事战棋教科书级神作"),
        "AW2" to award(31, "高级战争 2 · 兵种平衡与指挥官技能战术升级"),
        "ARE" to award(31, "洛克人 EXE 初代 · 动作与卡牌构筑融合的开山作"),
        "B4B" to award(31, "洛克人 EXE4 · 灵魂共鸣系统带来多样连招体验"),
        "B4W" to award(31, "洛克人 EXE4 · 灵魂共鸣系统带来多样连招体验"),
        "BRB" to award(31, "洛克人 EXE5 · 首创解放战旗模式耳目一新"),
        "BRK" to award(31, "洛克人 EXE5 · 首创解放战旗模式耳目一新"),
        "AFZ" to award(31, "F-Zero 极速竞赛 · 60fps 极速 Mode-7 飙车体验"),
        "BFZ" to award(31, "F-Zero GP 传说 · 动画联动故事模式与丰富赛道"),
        "BFT" to award(31, "F-Zero 高潮 · 自制赛道编辑器成就最高自由度"),
        "AB4" to award(31, "召唤之夜铸剑物语 · 亲手锻造武器的高人气 ARPG"),
        "BSK" to award(31, "召唤之夜铸剑物语 2 · 动作性与武器特性更胜初代"),
        "B3C" to award(31, "召唤之夜铸剑物语 3 · 弓箭手枪令战斗节奏更丰富"),
        "AF5" to award(31, "光明力量黑龙复活 · MD 经典战棋精良汉化友好重制"),
        "AU2" to award(31, "光明之魂 2 · GBA 暗黑刷宝向 ARPG 最强代表作"),
        "AKL" to award(31, "风之克罗诺亚 · 巧妙抓抛机关的清新解谜动作名作"),
        "AN6" to award(31, "风之克罗诺亚 G2 · 难度梯度与机关设计更进一步"),
        "AMV" to award(31, "魔法假期 · 天堂手绘梦幻画风的 16 人属性冒险"),
        "BRE" to award(31, "约束之地 · 独特指令探索与美术口碑出众的 RPG"),
        "BDV" to award(31, "龙珠大冒险 · 公认掌机最爽快还原度最高的漫改动作"),
        "AZC" to award(30, "洛克人 Zero · Z 光剑劈砍爽感开启硬派新篇章"),
        "B4Z" to award(30, "洛克人 Zero 4 · 零号机壮烈完结篇与夺取武器系统"),
        "A3G" to award(30, "逆转裁判 2 · 心灵枷锁新系统深化法庭心理博弈"),
        "A4N" to award(30, "牧场物语矿石镇的伙伴们 · 一代人心中种田恋爱神作"),
        "BFG" to award(30, "牧场物语矿石镇女生版 · 温情慢节奏养成经典"),
        "BSM" to award(30, "合金弹头 Advance · 卡片收集强化系统的街机正统作"),
        "A5N" to award(30, "大金刚国度 Advance · 精良预渲染画面与收集乐趣"),
        "B2D" to award(30, "大金刚国度 2 · 系列最高赞关卡与配乐掌机再临"),
        "ABF" to award(30, "龙战士 · Capcom 经典龙变身 RPG 的轻快复刻"),
        "AB2" to award(30, "龙战士 II · 共同体建设与宏大剧本诚意移植"),
        "BDD" to award(30, "双截龙 Advance · 公认系列手感与连招系统巅峰"),
        "AGA" to award(30, "宇宙巡航机 Advance · Konami 原创掌机横版飞行名作"),
        "AZ8" to award(30, "超级方块战士 II · Capcom 全明星爽快对战消除"),
        "ACR" to award(30, "啾啾火箭 · Sonic Team 烧脑千关解谜小品杰作"),
        "APY" to award(30, "魔法气泡 · 随时掏出就能来一局的爽快连锁消除"),
        "A6O" to award(30, "鬼武者战略版 · 吸收灵魂化作鬼武者形态的奇谋战棋"),
        "AZE" to award(30, "Z.O.E 2173 遗嘱 · Hideo Kojima 监制高质感机甲战棋"),
        "ALN" to award(30, "露娜传说 · 王道动人青春冒险 RPG 的清爽重制")
    )

    private val titleKeywordFallback: List<Pair<List<String>, FamitsuAward>> = listOf(
        listOf("mario & luigi", "马里奥与路易", "马力欧与路易") to prefixMap.getValue("A88"),
        listOf("minish cap", "缩小帽") to prefixMap.getValue("BZM"),
        listOf("fuuin no tsurugi", "封印之剑") to prefixMap.getValue("AFE"),
        listOf("blazing blade", "烈火之剑") to prefixMap.getValue("AE7"),
        listOf("sacred stones", "圣魔之光石") to prefixMap.getValue("BE8"),
        listOf("mother 3", "地球冒险3", "妈妈3") to prefixMap.getValue("A3U"),
        listOf("chain of memories", "记忆之链") to prefixMap.getValue("B8C"),
        listOf("amazing mirror", "镜之大迷宫") to prefixMap.getValue("B8K"),
        listOf("ruby", "红宝石") to prefixMap.getValue("AXV"),
        listOf("sapphire", "蓝宝石") to prefixMap.getValue("AXP"),
        listOf("emerald", "绿宝石") to prefixMap.getValue("BPE"),
        listOf("firered", "火红") to prefixMap.getValue("BPR"),
        listOf("leafgreen", "叶绿") to prefixMap.getValue("BPG"),
        listOf("aria of sorrow", "晓月") to prefixMap.getValue("A2C"),
        listOf("harmony of dissonance", "白夜") to prefixMap.getValue("ACH"),
        listOf("circle of the moon", "月轮") to prefixMap.getValue("AAM"),
        listOf("golden sun", "黄金太阳") to prefixMap.getValue("AGS"),
        listOf("metroid fusion", "银河战士融合", "密特罗德融合") to prefixMap.getValue("AMT"),
        listOf("zero mission", "零点任务") to prefixMap.getValue("BMX"),
        listOf("final fantasy tactics", "最终幻想战略版") to prefixMap.getValue("AFX"),
        listOf("rhythm tengoku", "节奏天国") to prefixMap.getValue("BRI"),
        listOf("mineral town", "矿石镇", "牧场物语") to prefixMap.getValue("A4N"),
        listOf("gyakuten saiban 3", "逆转裁判3", "逆转裁判 3") to prefixMap.getValue("A3J"),
        listOf("gyakuten saiban", "逆转裁判") to prefixMap.getValue("ASB"),
        listOf("swordcraft story 2", "铸剑物语2", "铸剑物语 2") to prefixMap.getValue("BSK"),
        listOf("swordcraft story", "铸剑物语") to prefixMap.getValue("AB4"),
        listOf("advance wars", "高级战争") to prefixMap.getValue("AWR"),
        listOf("wario land 4", "瓦力欧寻宝", "瓦里奥寻宝") to prefixMap.getValue("AWA"),
        listOf("metal slug", "合金弹头") to prefixMap.getValue("BSM"),
        listOf("boktai", "我们的太阳") to prefixMap.getValue("U3I")
    )

    fun resolve(
        serial: String,
        baseSerial: String = "",
        englishTitle: String = "",
        displayTitle: String = ""
    ): FamitsuAward? {
        val codeCandidates = listOf(serial, baseSerial)
            .map { it.trim().uppercase() }
            .filter { it.length >= 3 }
            .map { it.substring(0, 3) }
            .distinct()

        for (prefix in codeCandidates) {
            prefixMap[prefix]?.let { return it }
        }

        val hay = "${englishTitle.lowercase()} ${displayTitle.lowercase()}"
        if (hay.isNotBlank()) {
            for ((keywords, aw) in titleKeywordFallback) {
                if (keywords.any { hay.contains(it) }) {
                    return aw
                }
            }
        }
        return null
    }
}
