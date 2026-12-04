package com.gbastudio.app.data

import kotlin.math.abs

enum class MuseumGenre(
    val id: String,
    val label: String,
    val accentArgb: Long
) {
    RPG("rpg", "角色扮演", 0xFF8B5CF6),
    SRPG("srpg", "策略战棋", 0xFF14B8A6),
    ACTION("action", "动作平台", 0xFFF97316),
    ADVENTURE("adventure", "冒险解谜", 0xFF0EA5E9),
    RACING_SPORTS("racing", "竞速体育", 0xFF10B981),
    FIGHTING_SHOOTER("combat", "格斗射击", 0xFFEF4444),
    SIM_CARD("sim", "模拟卡牌", 0xFFEC4899),
    MUSIC_PUZZLE("puzzle", "音乐益智", 0xFFEAB308)
}

data class StudioInfo(
    val id: String,
    val displayName: String,
    val monogram: String,
    val accentArgb: Long
)

data class EraInfo(
    val yearKey: String,
    val label: String,
    val subtitle: String,
    val accentArgb: Long
)

/**
 * 博物馆多维度策展分类引擎（类型 / 出品厂商 / 年代里程碑）：
 * 将英/中双语元数据规整为清晰的视觉展厅标识。
 */
object MuseumTaxonomy {
    fun classifyGenre(rawGenre: String, title: String = ""): MuseumGenre {
        val g = "${rawGenre.lowercase()} ${title.lowercase()}"
        return when {
            g.contains("strategy") || g.contains("tactics") || g.contains("策略") || g.contains("战棋") ||
                g.contains("fire emblem") || g.contains("advance wars") || g.contains("robot taisen") ->
                MuseumGenre.SRPG

            g.contains("role") || g.contains("rpg") || g.contains("角色") || g.contains("pokemon") ||
                g.contains("final fantasy") || g.contains("golden sun") || g.contains("mother") ->
                MuseumGenre.RPG

            g.contains("racing") || g.contains("sports") || g.contains("竞速") || g.contains("体育") ||
                g.contains("赛车") || g.contains("golf") || g.contains("tennis") || g.contains("kart") ->
                MuseumGenre.RACING_SPORTS

            g.contains("fighting") || g.contains("shooter") || g.contains("shoot'em") || g.contains("格斗") ||
                g.contains("射击") || g.contains("contra") || g.contains("metal slug") || g.contains("gradius") ->
                MuseumGenre.FIGHTING_SHOOTER

            g.contains("simulation") || g.contains("card") || g.contains("board") || g.contains("模拟") ||
                g.contains("卡牌") || g.contains("桌面") || g.contains("养成") || g.contains("harvest moon") || g.contains("yu-gi-oh") ->
                MuseumGenre.SIM_CARD

            g.contains("music") || g.contains("puzzle") || g.contains("pinball") || g.contains("音乐") ||
                g.contains("益智") || g.contains("节奏") || g.contains("消除") || g.contains("rhythm") ->
                MuseumGenre.MUSIC_PUZZLE

            g.contains("adventure") || g.contains("visual novel") || g.contains("冒险") || g.contains("文字") ||
                g.contains("推理") || g.contains("gyakuten") || g.contains("ace attorney") ->
                MuseumGenre.ADVENTURE

            else -> MuseumGenre.ACTION
        }
    }

    private data class StudioRule(
        val id: String,
        val displayName: String,
        val monogram: String,
        val accentArgb: Long,
        val keywords: List<String>
    )

    private val studioRules = listOf(
        StudioRule("nintendo", "任天堂 Nintendo", "N", 0xFFE60012, listOf("nintendo", "任天堂", "pokemon company", "宝可梦")),
        StudioRule("capcom", "Capcom 卡普空", "CAP", 0xFF0055B8, listOf("capcom", "卡普空")),
        StudioRule("konami", "Konami 科乐美", "KON", 0xFFD9232E, listOf("konami", "科乐美")),
        StudioRule("square_enix", "Square Enix", "SE", 0xFF7C3AED, listOf("square", "enix", "史克威尔")),
        StudioRule("sega", "SEGA 世嘉", "SEG", 0xFF0089CF, listOf("sega", "世嘉", "sonic team")),
        StudioRule("atlus", "Atlus 阿特拉斯", "ATL", 0xFF2563EB, listOf("atlus", "阿特拉斯")),
        StudioRule("bandai_namco", "Bandai Namco", "BN", 0xFFF97316, listOf("bandai", "namco", "banpresto", "万代", "南梦宫", "眼镜厂")),
        StudioRule("intelligent_systems", "Intelligent Systems", "IS", 0xFF14B8A6, listOf("intelligent systems")),
        StudioRule("game_freak", "Game Freak", "GF", 0xFF10B981, listOf("game freak")),
        StudioRule("hal_lab", "HAL Laboratory", "HAL", 0xFFF43F5E, listOf("hal laboratory", "hal lab")),
        StudioRule("camelot", "Camelot 黄金太阳组", "CAM", 0xFFF59E0B, listOf("camelot")),
        StudioRule("treasure", "Treasure 财宝社", "TRS", 0xFFA855F7, listOf("treasure")),
        StudioRule("natsume", "Natsume 夏目", "NAT", 0xFF22C55E, listOf("natsume", "夏目")),
        StudioRule("marvelous", "Marvelous", "MRV", 0xFF10B981, listOf("marvelous")),
        StudioRule("thq", "THQ", "THQ", 0xFF38BDF8, listOf("thq")),
        StudioRule("ubisoft", "Ubisoft 育碧", "UBI", 0xFF6366F1, listOf("ubisoft", "育碧")),
        StudioRule("ea", "EA Games", "EA", 0xFFEC4899, listOf("ea games", "electronic arts")),
        StudioRule("activision", "Activision 动视", "ACT", 0xFF94A3B8, listOf("activision")),
        StudioRule("atari", "Atari / Infogrames", "ATR", 0xFFEF4444, listOf("atari", "infogrames")),
        StudioRule("snk", "SNK", "SNK", 0xFF0284C7, listOf("snk")),
        StudioRule("midway", "Midway", "MID", 0xFFF43F5E, listOf("midway")),
        StudioRule("kemco", "Kemco", "KEM", 0xFF3B82F6, listOf("kemco")),
        StudioRule("majesco", "Majesco", "MAJ", 0xFFF97316, listOf("majesco")),
        StudioRule("acclaim", "Acclaim", "ACL", 0xFF06B6D4, listOf("acclaim")),
        StudioRule("hudson", "Hudson Soft", "HUD", 0xFF22C55E, listOf("hudson")),
        StudioRule("taito", "Taito 太东", "TAI", 0xFF0EA5E9, listOf("taito")),
        StudioRule("disney", "Disney Interactive", "DIS", 0xFF8B5CF6, listOf("disney")),
        StudioRule("zoo_digital", "Zoo Digital", "ZOO", 0xFF84CC16, listOf("zoo digital")),
        StudioRule("bam", "BAM Entertainment", "BAM", 0xFFEA580C, listOf("bam entertainment"))
    )

    private val fallbackColors = longArrayOf(
        0xFF38BDF8, 0xFF8B5CF6, 0xFF10B981, 0xFFF59E0B, 0xFFEC4899, 0xFF06B6D4
    )

    fun normalizeStudio(publisher: String, developer: String): StudioInfo {
        val combined = "${publisher.trim()} ${developer.trim()}".lowercase()
        if (combined.isBlank()) {
            return StudioInfo("indie", "自制 / 社区作品", "GBA", 0xFF64748B)
        }
        for (rule in studioRules) {
            if (rule.keywords.any { combined.contains(it) }) {
                return StudioInfo(rule.id, rule.displayName, rule.monogram, rule.accentArgb)
            }
        }
        val cleanName = publisher.trim().ifBlank { developer.trim() }
            .replace(Regex("""\?+"""), "")
            .trim()
            .ifBlank { "GBA Studio" }
        val letters = cleanName.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }
        val mono = when {
            letters.length >= 2 -> letters.take(3)
            cleanName.length >= 2 -> cleanName.take(2)
            else -> cleanName.take(1).ifBlank { "G" }
        }
        val color = fallbackColors[abs(cleanName.hashCode()) % fallbackColors.size]
        return StudioInfo(
            id = "studio_${cleanName.lowercase()}",
            displayName = cleanName,
            monogram = mono,
            accentArgb = color
        )
    }

    fun classifyYear(releaseYear: String): EraInfo? {
        val digits = releaseYear.trim().take(4).toIntOrNull() ?: return null
        if (digits < 2000 || digits > 2030) return null
        return when {
            digits == 2001 -> EraInfo("2001", "2001年", "初代首发潮", 0xFF6366F1)
            digits == 2002 -> EraInfo("2002", "2002年", "黄金爆发年", 0xFF38BDF8)
            digits == 2003 -> EraInfo("2003", "2003年", "GBA SP 背光年", 0xFF10B981)
            digits == 2004 -> EraInfo("2004", "2004年", "大作井喷期", 0xFFF59E0B)
            digits == 2005 -> EraInfo("2005", "2005年", "Micro 精致年", 0xFFEC4899)
            digits == 2006 -> EraInfo("2006", "2006年", "经典绝唱期", 0xFF8B5CF6)
            else -> EraInfo("2007+", "2007年+", "后期 & 自制", 0xFF14B8A6)
        }
    }
}
