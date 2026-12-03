package com.gbastudio.app.cheats

data class ParsedCheatEntry(
    val desc: String,
    val code: String,
    val cheatType: String,
    val isMaster: Boolean,
    val enabledByDefault: Boolean
)

/**
 * 金手指格式解析与转换工具：
 * 1. 支持解析标准 libretro .cht 文本
 * 2. 支持 GameShark / Action Replay (8+8)、CodeBreaker (8+4) 规范化为 mGBA 兼容格式
 * 3. 支持国内常用 VBA/EC 格式（如 02024520:03E7）自动转 CodeBreaker
 * 4. 自动检测并联动注入 Master Code (M)
 */
object CheatFormatConverter {
    private val vbaEcRegex = Regex("^([0-9A-Fa-f]{8}):([0-9A-Fa-f]{2}|[0-9A-Fa-f]{4}|[0-9A-Fa-f]{8})$")
    private val cbPairRegex = Regex("^([0-9A-Fa-f]{8})[\\s+:-]+([0-9A-Fa-f]{4})$")
    private val gsPairRegex = Regex("^([0-9A-Fa-f]{8})[\\s+:-]+([0-9A-Fa-f]{8})$")
    private val continuous12Regex = Regex("^([0-9A-Fa-f]{8})([0-9A-Fa-f]{4})$")
    private val continuous16Regex = Regex("^([0-9A-Fa-f]{8})([0-9A-Fa-f]{8})$")

    fun isMasterDescription(desc: String): Boolean {
        val lower = desc.lowercase()
        return lower.contains("(m)") ||
            lower.contains("[m]") ||
            lower.contains("master code") ||
            lower.contains("must be on") ||
            lower.contains("enable code") ||
            lower.contains("主码")
    }

    /**
     * 将任意常见金手指字符串（多行、空格、+、冒号 VBA/EC 格式）转为 mGBA libretro 规范串：
     * - CodeBreaker 段: XXXXXXXX+YYYY (13 chars)
     * - GameShark/AR 段: XXXXXXXX+YYYYYYYY (17 chars)
     * 多段以 '+' 连接。
     */
    fun normalizeForLibretro(rawInput: String): String {
        val cleaned = rawInput
            .replace("\r\n", "\n")
            .replace("+", " ")
            .replace(";", "\n")
            .replace(",", "\n")
            .trim()
        if (cleaned.isEmpty()) return ""

        val tokens = cleaned.split(Regex("\\s+|\\n+")).filter { it.isNotBlank() }
        val segments = mutableListOf<String>()

        var i = 0
        while (i < tokens.size) {
            val tok = tokens[i]

            // Case 1: VBA / EC colon format e.g. 02024520:03E7
            val ecMatch = vbaEcRegex.matchEntire(tok)
            if (ecMatch != null) {
                segments.addAll(convertVbaEcToCodeBreaker(ecMatch.groupValues[1], ecMatch.groupValues[2]))
                i++
                continue
            }

            // Case 2: Paired space/plus-separated tokens: 8-hex followed by 4-hex or 8-hex
            val p1 = tok.uppercase()
            val p2 = if (i + 1 < tokens.size) tokens[i + 1].uppercase() else null
            if (p1.length == 8 && p2 != null && (p2.length == 4 || p2.length == 8) && isHex(p1) && isHex(p2)) {
                segments.add("$p1+$p2")
                i += 2
                continue
            }

            // Case 4: Continuous 12 or 16 hex string
            val c12 = continuous12Regex.matchEntire(tok)
            if (c12 != null) {
                segments.add("${c12.groupValues[1].uppercase()}+${c12.groupValues[2].uppercase()}")
                i++
                continue
            }
            val c16 = continuous16Regex.matchEntire(tok)
            if (c16 != null) {
                segments.add("${c16.groupValues[1].uppercase()}+${c16.groupValues[2].uppercase()}")
                i++
                continue
            }

            // Case 5: Single token with hyphen/colon between 8 and 4/8
            val cb = cbPairRegex.matchEntire(tok)
            if (cb != null) {
                segments.add("${cb.groupValues[1].uppercase()}+${cb.groupValues[2].uppercase()}")
                i++
                continue
            }
            val gs = gsPairRegex.matchEntire(tok)
            if (gs != null) {
                segments.add("${gs.groupValues[1].uppercase()}+${gs.groupValues[2].uppercase()}")
                i++
                continue
            }

            i++
        }

        return segments.joinToString("+")
    }

    private fun convertVbaEcToCodeBreaker(addrHex: String, valHex: String): List<String> {
        val addr = addrHex.toLongOrNull(16) ?: return emptyList()
        val lower24 = addr and 0x0FFFFFFFL
        val value = valHex.toLongOrNull(16) ?: return emptyList()

        return when (valHex.length) {
            2 -> {
                val cbAddr = (0x30000000L or lower24).toString(16).uppercase().padStart(8, '0')
                val cbVal = (value and 0xFFL).toString(16).uppercase().padStart(4, '0')
                listOf("$cbAddr+$cbVal")
            }
            4 -> {
                val cbAddr = (0x80000000L or lower24).toString(16).uppercase().padStart(8, '0')
                val cbVal = (value and 0xFFFFL).toString(16).uppercase().padStart(4, '0')
                listOf("$cbAddr+$cbVal")
            }
            8 -> {
                val loAddr = (0x80000000L or lower24).toString(16).uppercase().padStart(8, '0')
                val hiAddr = (0x80000000L or (lower24 + 2L)).toString(16).uppercase().padStart(8, '0')
                val loVal = (value and 0xFFFFL).toString(16).uppercase().padStart(4, '0')
                val hiVal = ((value ushr 16) and 0xFFFFL).toString(16).uppercase().padStart(4, '0')
                listOf("$loAddr+$loVal", "$hiAddr+$hiVal")
            }
            else -> emptyList()
        }
    }

    fun parseChtText(chtContent: String): List<ParsedCheatEntry> {
        val map = sortedMapOf<Int, MutableMap<String, String>>()
        val regex = Regex("""^cheat(\d+)_(desc|code|enable)\s*=\s*(.+)$""")

        for (rawLine in chtContent.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val m = regex.matchEntire(line) ?: continue
            val idx = m.groupValues[1].toIntOrNull() ?: continue
            val key = m.groupValues[2]
            var v = m.groupValues[3].trim()
            if (v.startsWith("\"") && v.endsWith("\"") && v.length >= 2) {
                v = v.substring(1, v.length - 1)
            }
            map.getOrPut(idx) { mutableMapOf() }[key] = v
        }

        return map.values.mapNotNull { fields ->
            val desc = fields["desc"]?.trim().orEmpty()
            val codeRaw = fields["code"]?.trim().orEmpty()
            val normCode = normalizeForLibretro(codeRaw)
            if (desc.isEmpty() || normCode.isEmpty()) return@mapNotNull null
            val enabled = fields["enable"]?.equals("true", ignoreCase = true) == true
            val firstPartLen = normCode.substringAfter('+').substringBefore('+').length
            val type = if (firstPartLen == 8) "GS/AR" else "CB"
            ParsedCheatEntry(
                desc = desc,
                code = normCode,
                cheatType = type,
                isMaster = isMasterDescription(desc),
                enabledByDefault = enabled
            )
        }
    }

    /**
     * 组合最终需要注入核心的金手指列表：
     * 若任意非主码开启，且所属组内存在 Master Code，自动将 Master Code 置前一起注入。
     */
    fun buildActiveCodesWithMaster(
        groupsWithItems: List<List<CheatToggleItem>>,
        customEnabledCodes: List<String>
    ): List<String> {
        val result = linkedSetOf<String>()
        for (group in groupsWithItems) {
            val anyNormalEnabled = group.any { !it.isMaster && it.enabled }
            val masterExplicit = group.filter { it.isMaster && it.enabled }
            val masterAuto = if (anyNormalEnabled) group.filter { it.isMaster } else emptyList()

            for (m in (masterExplicit + masterAuto).distinctBy { it.key }) {
                val norm = normalizeForLibretro(m.code)
                if (norm.isNotEmpty()) result.add(norm)
            }
            for (item in group) {
                if (!item.isMaster && item.enabled) {
                    val norm = normalizeForLibretro(item.code)
                    if (norm.isNotEmpty()) result.add(norm)
                }
            }
        }
        for (c in customEnabledCodes) {
            val norm = normalizeForLibretro(c)
            if (norm.isNotEmpty()) result.add(norm)
        }
        return result.toList()
    }

    private fun isHex(s: String): Boolean = s.all { it in '0'..'9' || it in 'A'..'F' }
}

data class CheatToggleItem(
    val key: String,
    val groupTitle: String,
    val desc: String,
    val code: String,
    val cheatType: String,
    val isMaster: Boolean,
    val enabled: Boolean,
    val customId: Long? = null
)
