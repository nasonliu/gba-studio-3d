package com.gbastudio.app.data

import android.content.Context
import java.io.InputStream

/**
 * 离线中文拼音与首字母检索引擎（基于 assets/db/pinyin_cjk.txt，支持全拼、首字母与中英混搜）。
 */
class PinyinSearchHelper {
    private val table = arrayOfNulls<String>(CJK_RANGE)
    @Volatile private var loaded = false

    constructor(context: Context) {
        runCatching {
            context.assets.open("db/pinyin_cjk.txt").use { loadFromStream(it) }
        }
    }

    constructor(testMap: Map<Char, String>) {
        for ((ch, py) in testMap) {
            val code = ch.code
            if (code in CJK_START..CJK_END) {
                table[code - CJK_START] = py.lowercase()
            }
        }
        loaded = true
    }

    private fun loadFromStream(stream: InputStream) {
        stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { raw ->
                val tab = raw.indexOf('\t')
                if (tab > 0 && tab < raw.length - 1) {
                    val cp = raw.substring(0, tab).toIntOrNull(16) ?: return@forEach
                    if (cp in CJK_START..CJK_END) {
                        table[cp - CJK_START] = raw.substring(tab + 1).trim().lowercase()
                    }
                }
            }
        }
        loaded = true
    }

    fun toPinyinAndInitials(text: String): Pair<String, String> {
        if (text.isBlank()) return "" to ""
        val full = StringBuilder(text.length * 3)
        val initials = StringBuilder(text.length)
        var inAsciiWord = false

        for (ch in text) {
            val code = ch.code
            if (code in CJK_START..CJK_END) {
                inAsciiWord = false
                val py = table[code - CJK_START]
                if (!py.isNullOrEmpty()) {
                    full.append(py)
                    initials.append(py[0])
                }
            } else if (ch in 'a'..'z' || ch in 'A'..'Z') {
                val low = ch.lowercaseChar()
                full.append(low)
                if (!inAsciiWord) {
                    initials.append(low)
                    inAsciiWord = true
                }
            } else if (ch in '0'..'9') {
                full.append(ch)
                initials.append(ch)
                inAsciiWord = false
            } else {
                inAsciiWord = false
            }
        }
        return full.toString() to initials.toString()
    }

    fun matchesQuery(query: String, vararg fields: String): Boolean {
        val rawQ = query.trim().lowercase()
        if (rawQ.isEmpty()) return true
        val normQ = rawQ.replace(Regex("[^a-z0-9\\u4e00-\\u9fff]+"), "")

        for (field in fields) {
            if (field.isBlank()) continue
            val lowField = field.lowercase()
            if (lowField.contains(rawQ)) return true
            if (normQ.isEmpty()) continue
            val lowNoSpace = lowField.replace(Regex("[^a-z0-9\\u4e00-\\u9fff]+"), "")
            if (lowNoSpace.contains(normQ)) return true

            if (loaded && normQ.all { it in 'a'..'z' || it in '0'..'9' }) {
                val (full, initials) = toPinyinAndInitials(field)
                if (full.contains(normQ) || initials.contains(normQ)) return true
            }
        }
        return false
    }

    companion object {
        private const val CJK_START = 0x4E00
        private const val CJK_END = 0x9FFF
        private const val CJK_RANGE = CJK_END - CJK_START + 1
    }
}
