package com.gbastudio.app.ui.showcase3d

import com.gbastudio.app.data.FamitsuTier
import com.gbastudio.app.data.MuseumGenre
import com.gbastudio.app.data.MuseumTaxonomy
import com.gbastudio.app.data.SeriesCatalog
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

data class VoxelCell(
    val x: Int,
    val y: Int,
    val z: Int,
    val colorArgb: Int
)

data class VoxelModel(
    val key: String,
    val cells: List<VoxelCell>,
    val width: Int,
    val height: Int,
    val depth: Int
)

/**
 * 博物馆 3D 体素雕塑模型目录：
 * 为法米通殿堂、各经典游戏系列、8大游戏类型、年份硬件时代与开发厂商
 * 程序化雕刻多层倒角三维体素图腾（零第三方版权素材）。
 */
object VoxelModelCatalog {

    private val cache = ConcurrentHashMap<String, VoxelModel>()

    fun clearCache() {
        cache.clear()
    }

    fun getModel(key: String): VoxelModel {
        return cache.getOrPut(key) { buildModel(key) }
    }

    private fun buildModel(key: String): VoxelModel {
        return when {
            key.startsWith("famitsu:") -> {
                val tierName = key.removePrefix("famitsu:")
                val tier = FamitsuTier.entries.firstOrNull { it.name == tierName } ?: FamitsuTier.SILVER
                buildFamitsuTrophy(key, tier)
            }
            key.startsWith("genre:") -> {
                val gId = key.removePrefix("genre:")
                val genre = MuseumGenre.entries.firstOrNull { it.id == gId } ?: MuseumGenre.ACTION
                buildGenreModel(key, genre)
            }
            key.startsWith("year:") -> {
                val yearKey = key.removePrefix("year:")
                buildEraHardwareModel(key, yearKey)
            }
            key.startsWith("studio:") -> {
                val studioName = key.removePrefix("studio:")
                val info = MuseumTaxonomy.normalizeStudio(studioName, "")
                buildStudioCartridgeModel(key, info.displayName, info.accentArgb.toInt())
            }
            key.startsWith("series:") -> {
                val series = key.removePrefix("series:")
                buildSeriesModel(key, series)
            }
            else -> buildDefaultCartridgeModel(key, key, 0xFF38BDF8.toInt())
        }
    }

    private class VoxelCanvas(val w: Int = 16, val h: Int = 16) {
        private val map = HashMap<Long, Int>()

        private fun pack(x: Int, y: Int, z: Int): Long {
            return ((x + 32).toLong() shl 16) or ((y + 32).toLong() shl 8) or (z + 32).toLong()
        }

        fun set(x: Int, y: Int, z: Int, argb: Int) {
            map[pack(x, y, z)] = argb
        }

        fun fillExtruded(
            rows: List<String>,
            palette: Map<Char, Int>,
            zMin: Int = -1,
            zMax: Int = 1,
            frontReliefChars: Set<Char> = emptySet(),
            backReliefChars: Set<Char> = emptySet()
        ) {
            val totalRows = rows.size
            for (r in 0 until totalRows) {
                val row = rows[r]
                val vy = totalRows - 1 - r
                for (c in row.indices) {
                    val ch = row[c]
                    val col = palette[ch] ?: continue
                    val dzMin = if (ch in backReliefChars) zMin - 1 else zMin
                    val dzMax = if (ch in frontReliefChars) zMax + 1 else zMax
                    for (z in dzMin..dzMax) {
                        val shaded = shadeByDepth(col, z, dzMin, dzMax)
                        set(c, vy, z, shaded)
                    }
                }
            }
        }

        fun build(key: String): VoxelModel {
            if (map.isEmpty()) {
                set(0, 0, 0, 0xFF38BDF8.toInt())
            }
            var minX = Int.MAX_VALUE; var maxX = Int.MIN_VALUE
            var minY = Int.MAX_VALUE; var maxY = Int.MIN_VALUE
            var minZ = Int.MAX_VALUE; var maxZ = Int.MIN_VALUE
            for (k in map.keys) {
                val x = ((k shr 16) and 0xFF).toInt() - 32
                val y = ((k shr 8) and 0xFF).toInt() - 32
                val z = (k and 0xFF).toInt() - 32
                if (x < minX) minX = x; if (x > maxX) maxX = x
                if (y < minY) minY = y; if (y > maxY) maxY = y
                if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
            }
            val cx = (minX + maxX) / 2
            val cy = (minY + maxY) / 2
            val cz = (minZ + maxZ) / 2
            val cells = ArrayList<VoxelCell>(map.size)
            for ((k, argb) in map) {
                val x = (((k shr 16) and 0xFF).toInt() - 32) - cx
                val y = (((k shr 8) and 0xFF).toInt() - 32) - cy
                val z = ((k and 0xFF).toInt() - 32) - cz
                cells.add(VoxelCell(x, y, z, argb))
            }
            return VoxelModel(
                key = key,
                cells = cells,
                width = (maxX - minX + 1).coerceAtLeast(1),
                height = (maxY - minY + 1).coerceAtLeast(1),
                depth = (maxZ - minZ + 1).coerceAtLeast(1)
            )
        }
    }

    private fun shadeByDepth(argb: Int, z: Int, zMin: Int, zMax: Int): Int {
        if (zMax == zMin) return argb
        val factor = if (z >= zMax) 1.04f else if (z <= zMin) 0.82f else 0.96f
        val r = (((argb shr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = (((argb shr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((argb and 0xFF) * factor).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun tintColor(argb: Int, mul: Float): Int {
        val r = (((argb shr 16) and 0xFF) * mul).toInt().coerceIn(0, 255)
        val g = (((argb shr 8) and 0xFF) * mul).toInt().coerceIn(0, 255)
        val b = ((argb and 0xFF) * mul).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun buildFamitsuTrophy(key: String, tier: FamitsuTier): VoxelModel {
        val vc = VoxelCanvas()
        when (tier) {
            FamitsuTier.PLATINUM -> {
                val pal = mapOf(
                    'P' to 0xFFE2F1FF.toInt(),
                    'C' to 0xFF7DD3FC.toInt(),
                    'G' to 0xFFFDE047.toInt(),
                    'D' to 0xFF1E293B.toInt(),
                    'B' to 0xFF38BDF8.toInt()
                )
                val rows = listOf(
                    "......P..P......",
                    ".....PCCCCP.....",
                    "...GGPCCCCPGG...",
                    "..G..PPPPPP..G..",
                    "..G..PCBBCP..G..",
                    "...G.PCCCCP.G...",
                    "....GPPPPPPG....",
                    "......PPPP......",
                    ".......PP.......",
                    ".......GG.......",
                    "......GGGG......",
                    ".....GDDDDG.....",
                    "....DDDDDDDD...."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('B', 'G'))
            }
            FamitsuTier.GOLD -> {
                val pal = mapOf(
                    'Y' to 0xFFFACC15.toInt(),
                    'O' to 0xFFD97706.toInt(),
                    'R' to 0xFFEF4444.toInt(),
                    'W' to 0xFFFEF08A.toInt(),
                    'D' to 0xFF292524.toInt()
                )
                val rows = listOf(
                    "....Y..YY..Y....",
                    "...YY.YYYY.YY...",
                    "..YYY.YWRY.YYY..",
                    "..YYYYYYYYYYYY..",
                    "...YYYYYYYYYY...",
                    "....OYYYYYYO....",
                    ".....OYYYYO.....",
                    ".......YY.......",
                    "......YYYY......",
                    ".....ODDDDO.....",
                    "....DDDDDDDD...."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('W', 'R'))
            }
            FamitsuTier.SILVER -> {
                val pal = mapOf(
                    'S' to 0xFFE2E8F0.toInt(),
                    'L' to 0xFF94A3B8.toInt(),
                    'B' to 0xFF38BDF8.toInt(),
                    'W' to 0xFFFFFFFF.toInt(),
                    'D' to 0xFF334155.toInt()
                )
                val rows = listOf(
                    ".....SSSSSS.....",
                    "...SSWWWWWWSS...",
                    "..SSWWBBBBWWSS..",
                    "..SSWBBBBBBWSS..",
                    "..SSWBBBBBBWSS..",
                    "...SSWWBBWWSS...",
                    "....SSWWWWSS....",
                    ".....LLSSLL.....",
                    "......LLLL......",
                    ".....SDDDDS....."
                )
                vc.fillExtruded(rows, pal, zMin = -1, zMax = 2, frontReliefChars = setOf('W', 'B'))
            }
        }
        return vc.build(key)
    }

    private fun buildSeriesModel(key: String, series: String): VoxelModel {
        val vc = VoxelCanvas()
        when (series) {
            "宝可梦" -> {
                val pal = mapOf(
                    'R' to 0xFFEF4444.toInt(),
                    'H' to 0xFFFCA5A5.toInt(),
                    'W' to 0xFFF8FAFC.toInt(),
                    'K' to 0xFF111827.toInt(),
                    'C' to 0xFF38BDF8.toInt()
                )
                val rows = listOf(
                    ".....RRRRRR.....",
                    "...RRRHHHHRRR...",
                    "..RRRRRRRRRRRR..",
                    ".RRRRRRRRRRRRRR.",
                    ".RRRRRRKKRRRRRR.",
                    ".KKKKKKCCKKKKKK.",
                    ".WWWWWWKKWWWWWW.",
                    ".WWWWWWWWWWWWWW.",
                    "..WWWWWWWWWWWW..",
                    "...WWWWWWWWWW...",
                    ".....WWWWWW....."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('C', 'K'))
                // Extra deep globe rounding on inner disk
                vc.fillExtruded(
                    listOf(
                        "................",
                        ".....RRRRRR.....",
                        "....RRRRRRRR....",
                        "....RRRKKRRR....",
                        "....KKKCCKKK....",
                        "....WWWKKWWW....",
                        "....WWWWWWWW....",
                        ".....WWWWWW....."
                    ),
                    pal, zMin = -3, zMax = 3, frontReliefChars = setOf('C')
                )
            }
            "瓦力欧" -> {
                val pal = mapOf(
                    'Y' to 0xFFFACC15.toInt(),
                    'P' to 0xFF9333EA.toInt(),
                    'S' to 0xFFFDBA74.toInt(),
                    'R' to 0xFFFB7185.toInt(),
                    'K' to 0xFF1E1B4B.toInt()
                )
                val rows = listOf(
                    "....YYYYYYYY....",
                    "..YYYYYYYYYYYY..",
                    ".YYYPPYYYYPPYYY.",
                    ".YYYPPPPPPPPYYY.",
                    ".YYYYYYYYYYYYYY.",
                    "..PPPPPPPPPPPP..",
                    "..SSSSSSSSSSSS..",
                    "..SSKSSSSSSKSS..",
                    "...SSSRRRRSSS...",
                    ".KKSSSSSSSSSSKK.",
                    "KKK..KKKKKK..KKK"
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('P', 'R'))
            }
            "马力欧" -> {
                val pal = mapOf(
                    'R' to 0xFFDC2626.toInt(),
                    'W' to 0xFFFFFFFF.toInt(),
                    'B' to 0xFF2563EB.toInt(),
                    'Y' to 0xFFFACC15.toInt(),
                    'S' to 0xFFFDBA74.toInt(),
                    'K' to 0xFF451A03.toInt()
                )
                val rows = listOf(
                    "....RRRRRRRR....",
                    "..RRRRWWWWWRRR..",
                    ".RRRRWWRRRWWRRR.",
                    ".RRRRRWWWWWRRRR.",
                    "..KKKKKKKKKKKK..",
                    "..SSSSKSSKSSSS..",
                    "...SSSSSSSSSS...",
                    "....KKKKKKKK....",
                    "...BBYBBBBYBB...",
                    "..BBBBBBBBBBBB.."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('W', 'Y'))
            }
            "火焰纹章" -> {
                val pal = mapOf(
                    'C' to 0xFFBAE6FD.toInt(),
                    'B' to 0xFF38BDF8.toInt(),
                    'G' to 0xFFFACC15.toInt(),
                    'R' to 0xFFEF4444.toInt(),
                    'N' to 0xFF1E3A8A.toInt()
                )
                val rows = listOf(
                    ".......CC.......",
                    "......CCCC......",
                    "......CGGC......",
                    "......CBBC......",
                    "......CBBC......",
                    ".....CCBBCC.....",
                    "..GGGGGGGGGGGG..",
                    "...GGGRRRRGGG...",
                    "......GGGG......",
                    "......NNNN......",
                    "......GGGG......"
                )
                vc.fillExtruded(rows, pal, zMin = -1, zMax = 2, frontReliefChars = setOf('G', 'R'))
            }
            "塞尔达传说" -> {
                val pal = mapOf(
                    'G' to 0xFFFACC15.toInt(),
                    'H' to 0xFFFEF08A.toInt(),
                    'E' to 0xFF10B981.toInt(),
                    'D' to 0xFF92400E.toInt()
                )
                val rows = listOf(
                    ".......GG.......",
                    "......GHHG......",
                    ".....GHHHHG.....",
                    "....GGGGGGGG....",
                    "...GG......GG...",
                    "..GHHG....GHHG..",
                    ".GHHHHG..GHHHHG.",
                    "GGGGGGGGGGGGGGGG",
                    "...EEEEEEEEEE...",
                    ".....DDDDDD....."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('H', 'E'))
            }
            "恶魔城" -> {
                val pal = mapOf(
                    'R' to 0xFFEF4444.toInt(),
                    'D' to 0xFF7F1D1D.toInt(),
                    'S' to 0xFFE2E8F0.toInt(),
                    'G' to 0xFFFACC15.toInt(),
                    'K' to 0xFF1E1B4B.toInt()
                )
                val rows = listOf(
                    "..SS...RR...SS..",
                    ".SS...RRRR...SS.",
                    ".....RRDDRR.....",
                    "..GGGGGGGGGGGG..",
                    ".....SSRRSS.....",
                    ".....SSRRSS.....",
                    ".....SSSSSS.....",
                    "......SSSS......",
                    ".....KKKKKK.....",
                    "....GGGGGGGG...."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('G', 'R'))
            }
            "银河战士" -> {
                val pal = mapOf(
                    'O' to 0xFFF97316.toInt(),
                    'R' to 0xFFDC2626.toInt(),
                    'E' to 0xFF34D399.toInt(),
                    'Y' to 0xFFFACC15.toInt()
                )
                val rows = listOf(
                    "....OOOOOOOO....",
                    "..OOOOOOOOOOOO..",
                    ".OOOOORRRROOOOO.",
                    ".OOOREEEEEEEORO.",
                    ".OOREEEEEEEEERO.",
                    ".OOOREEEEEEEROO.",
                    "..RRRRRRRRRRRR..",
                    "...YYOORROOYY...",
                    "..YYYYOOOOYYYY.."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('E', 'Y'))
            }
            "洛克人" -> {
                val pal = mapOf(
                    'B' to 0xFF2563EB.toInt(),
                    'C' to 0xFF38BDF8.toInt(),
                    'S' to 0xFFFDBA74.toInt(),
                    'W' to 0xFFFFFFFF.toInt(),
                    'K' to 0xFF0F172A.toInt()
                )
                val rows = listOf(
                    "....CCCCCCCC....",
                    "..BBBBCCCCBBBB..",
                    ".BBBBBCCCCBBBBB.",
                    ".CCBBBSSSSBBBCC.",
                    ".CCBBWSSSSWBBCC.",
                    "..BBBSKSSKSBBB..",
                    "...SSSSSSSSSS...",
                    "..BBBBBBBBBBBB..",
                    ".CCCCBBBBBBCCCC."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('C', 'W'))
            }
            "星之卡比" -> {
                val pal = mapOf(
                    'P' to 0xFFF472B6.toInt(),
                    'H' to 0xFFFBCFE8.toInt(),
                    'R' to 0xFFE11D48.toInt(),
                    'Y' to 0xFFFACC15.toInt(),
                    'K' to 0xFF1E293B.toInt(),
                    'B' to 0xFF38BDF8.toInt()
                )
                val rows = listOf(
                    "....PPPPPPPP....",
                    "..PPHHHHHHPPPP..",
                    ".PPPPPPKPPKPPPP.",
                    ".PPPRPPKPPKPRPP.",
                    ".PPPPPPPPPPPPPP.",
                    "..PPPPPPPPPPPP..",
                    "..RRRRYYYYRRRR..",
                    "..YYYYYYYYYYYY..",
                    "....YY....YY...."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('K', 'Y'))
            }
            "最终幻想" -> {
                val pal = mapOf(
                    'W' to 0xFFE0F2FE.toInt(),
                    'C' to 0xFF38BDF8.toInt(),
                    'B' to 0xFF2563EB.toInt(),
                    'G' to 0xFFFACC15.toInt()
                )
                val rows = listOf(
                    ".......WW.......",
                    "......WCCW......",
                    ".....WCCCCW.....",
                    "....WCCBBCCW....",
                    "...WCCCBBCCCW...",
                    "....CCBBBBCC....",
                    ".....CBBBBC.....",
                    "......BBBB......",
                    ".......BB.......",
                    "...GGGGGGGGGG..."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 3, frontReliefChars = setOf('W', 'G'))
            }
            "黄金太阳" -> {
                val pal = mapOf(
                    'Y' to 0xFFFDE047.toInt(),
                    'O' to 0xFFF59E0B.toInt(),
                    'R' to 0xFFEA580C.toInt(),
                    'W' to 0xFFFFFFFF.toInt()
                )
                val rows = listOf(
                    "..Y....YY....Y..",
                    "...Y..YYYY..Y...",
                    "....OOYYYYOO....",
                    "..OOYYWWWWYYOO..",
                    ".YYYWWWWWWWWYYY.",
                    "..OOYYWWWWYYOO..",
                    "....OOYYYYOO....",
                    "...R..OOOO..R...",
                    "..R....OO....R.."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('W', 'Y'))
            }
            "逆转裁判" -> {
                val pal = mapOf(
                    'M' to 0xFF92400E.toInt(),
                    'W' to 0xFFF59E0B.toInt(),
                    'G' to 0xFFFACC15.toInt(),
                    'B' to 0xFF1D4ED8.toInt()
                )
                val rows = listOf(
                    "....MMMMMMMM....",
                    "...MMMWWWWMMM...",
                    "...MMMMMMMMMM...",
                    "......GGGG......",
                    "......GGGG......",
                    "......MMMM......",
                    "......MMMM......",
                    "..BBBBBBBBBBBB..",
                    ".GGGGGGGGGGGGGG."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('G', 'W'))
            }
            "高级战争" -> {
                val pal = mapOf(
                    'O' to 0xFF65A30D.toInt(),
                    'L' to 0xFF84CC16.toInt(),
                    'R' to 0xFFEF4444.toInt(),
                    'S' to 0xFF94A3B8.toInt(),
                    'K' to 0xFF1F2937.toInt()
                )
                val rows = listOf(
                    ".....OOOOO......",
                    "....OOLLLSSSSSS.",
                    "....OOOOOO......",
                    "..OOOOOOOOOO....",
                    ".OOORROOOOOOO...",
                    ".KKKKKKKKKKKK...",
                    ".KSSKSSKSSKSS...",
                    "..KKKKKKKKKK...."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('R', 'S'))
            }
            "牧场物语" -> {
                val pal = mapOf(
                    'R' to 0xFFEF4444.toInt(),
                    'W' to 0xFFF8FAFC.toInt(),
                    'G' to 0xFF22C55E.toInt(),
                    'Y' to 0xFFFACC15.toInt(),
                    'B' to 0xFF92400E.toInt()
                )
                val rows = listOf(
                    "......G..G......",
                    ".....GGGGGG.....",
                    "....RRRRRRRR....",
                    "...RRRRWWRRRR...",
                    "..RRRRRRRRRRRR..",
                    "...WWWWWWWWWW...",
                    "...WWWBBBBWWW...",
                    "...YYYYYYYYYY..."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('W', 'G'))
            }
            "超级机器人大战" -> {
                val pal = mapOf(
                    'Y' to 0xFFFACC15.toInt(),
                    'W' to 0xFFF8FAFC.toInt(),
                    'B' to 0xFF2563EB.toInt(),
                    'R' to 0xFFEF4444.toInt(),
                    'E' to 0xFF22C55E.toInt()
                )
                val rows = listOf(
                    ".Y....RRRR....Y.",
                    "..YY..WWWW..YY..",
                    "...YYYWWWWYYY...",
                    "...BBBWWWWBBB...",
                    "...BBEWWWWBEB...",
                    "....WWWWWWWW....",
                    ".....WWRRWW.....",
                    "....BBBBBBBB...."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('Y', 'E'))
            }
            "游戏王" -> {
                val pal = mapOf(
                    'G' to 0xFFFACC15.toInt(),
                    'O' to 0xFFD97706.toInt(),
                    'P' to 0xFFA855F7.toInt(),
                    'W' to 0xFFFEF08A.toInt()
                )
                val rows = listOf(
                    "......GGGG......",
                    "..GGGGGGGGGGGG..",
                    "...GGWGGGGWGG...",
                    "...GGGGPPGGGG...",
                    "....GGGGGGGG....",
                    ".....GGWWGG.....",
                    "......GGGG......",
                    ".......OO......."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('W', 'P'))
            }
            "索尼克" -> {
                val pal = mapOf(
                    'B' to 0xFF2563EB.toInt(),
                    'C' to 0xFF60A5FA.toInt(),
                    'Y' to 0xFFFACC15.toInt(),
                    'S' to 0xFFFDBA74.toInt(),
                    'W' to 0xFFFFFFFF.toInt()
                )
                val rows = listOf(
                    "....YYYYYYYY....",
                    "..YYY......YYY..",
                    ".YY..BBBBBB..YY.",
                    ".YY.BBBBBBBB.YY.",
                    ".YY.BBWSSWBB.YY.",
                    "..YYYSSSSSSYYY..",
                    "....YYYYYYYY...."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('Y', 'W'))
            }
            "龙珠" -> {
                val pal = mapOf(
                    'O' to 0xFFF97316.toInt(),
                    'Y' to 0xFFFBBF24.toInt(),
                    'R' to 0xFFDC2626.toInt(),
                    'W' to 0xFFFEF3C7.toInt()
                )
                val rows = listOf(
                    "....OOOOOOOO....",
                    "..OOOWWOOOOOOO..",
                    ".OOOWWOOOROOOOO.",
                    ".OOROOOOOOROOOO.",
                    ".OOOOOROOOOOROO.",
                    "..OOOOOOOOOOOO..",
                    "....OOOOOOOO...."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 3, frontReliefChars = setOf('R', 'W'))
            }
            "地球冒险" -> {
                val pal = mapOf(
                    'B' to 0xFF38BDF8.toInt(),
                    'G' to 0xFF22C55E.toInt(),
                    'R' to 0xFFEF4444.toInt(),
                    'W' to 0xFFF8FAFC.toInt()
                )
                val rows = listOf(
                    "....BBBBBBBB....",
                    "..BBGGGGGBBBBB..",
                    ".BGGGGBBBGGBBBB.",
                    ".RRRRRRRRRRRRRR.",
                    ".WWWWWWWWWWWWWW.",
                    "..BBGGGBBBGGGB..",
                    "....BBBBBBBB...."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('R', 'W'))
            }
            else -> {
                val accent = hashAccentColor(series)
                return buildSeriesCartridgeModel(key, series, accent)
            }
        }
        return vc.build(key)
    }

    private fun buildGenreModel(key: String, genre: MuseumGenre): VoxelModel {
        val vc = VoxelCanvas()
        when (genre) {
            MuseumGenre.ACTION -> {
                val pal = mapOf(
                    'R' to 0xFFFB7185.toInt(),
                    'Y' to 0xFFFACC15.toInt(),
                    'W' to 0xFFFFFFFF.toInt()
                )
                val rows = listOf(
                    ".......WWWW.....",
                    "......YYYY......",
                    ".....RRRR.......",
                    "....RRRRRRRR....",
                    ".......RRRR.....",
                    "......YYYY......",
                    ".....WWWW.......",
                    "....WW.........."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('W', 'Y'))
            }
            MuseumGenre.RPG -> {
                val pal = mapOf(
                    'P' to 0xFFC084FC.toInt(),
                    'D' to 0xFF7E22CE.toInt(),
                    'W' to 0xFFF3E8FF.toInt(),
                    'G' to 0xFFFACC15.toInt()
                )
                val rows = listOf(
                    "......PPPP......",
                    "....PPWWWWPP....",
                    "..PPPWWGGWWPPP..",
                    "..PPPDWWWWDPPP..",
                    "..DDDDDDDDDDDD..",
                    "....DDDDDDDD....",
                    "......GGGG......"
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 3, frontReliefChars = setOf('G', 'W'))
            }
            MuseumGenre.SRPG -> {
                val pal = mapOf(
                    'G' to 0xFFFACC15.toInt(),
                    'O' to 0xFFD97706.toInt(),
                    'S' to 0xFF334155.toInt(),
                    'W' to 0xFFE2E8F0.toInt()
                )
                val rows = listOf(
                    "......GGGG......",
                    "....GGGGGGGG....",
                    "...GGWGGGGGGG...",
                    "....GGGGGG......",
                    ".....GGGG.......",
                    "....OOOOOO......",
                    "..SSSSSSSSSSSS..",
                    "..WWSSWWSSWWSS.."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('G', 'W'))
            }
            MuseumGenre.ADVENTURE -> {
                val pal = mapOf(
                    'G' to 0xFFFBBF24.toInt(),
                    'C' to 0xFF22D3EE.toInt(),
                    'W' to 0xFFFFFFFF.toInt(),
                    'R' to 0xFFEF4444.toInt()
                )
                val rows = listOf(
                    ".....GGGGGG.....",
                    "...GGCCCCCCGG...",
                    "..GCCWWRRWWCCG..",
                    "..GCCCRRRRCCCGG.",
                    "...GGCCCCCCGG...",
                    ".....GGGGGG.....",
                    "........GGG....."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('R', 'W'))
            }
            MuseumGenre.RACING_SPORTS -> {
                val pal = mapOf(
                    'R' to 0xFFEF4444.toInt(),
                    'W' to 0xFFF8FAFC.toInt(),
                    'K' to 0xFF1E293B.toInt(),
                    'Y' to 0xFFFACC15.toInt()
                )
                val rows = listOf(
                    "..WW..KKKK..WW..",
                    "..KKRRRRRRRRKK..",
                    "....RRRRRRRR....",
                    "...RRYYYYYYRR...",
                    "..KKRRRRRRRRKK..",
                    "..WW..RRRR..WW..",
                    "......WWWW......"
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('Y', 'W'))
            }
            MuseumGenre.FIGHTING_SHOOTER -> {
                val pal = mapOf(
                    'R' to 0xFFEF4444.toInt(),
                    'O' to 0xFFF97316.toInt(),
                    'Y' to 0xFFFACC15.toInt(),
                    'W' to 0xFFFFFFFF.toInt()
                )
                val rows = listOf(
                    "......RRRR......",
                    "....RRROORRR....",
                    "..RRR..YY..RRR..",
                    ".RR...YWWY...RR.",
                    "..RRR..YY..RRR..",
                    "....RRROORRR....",
                    "......RRRR......"
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('W', 'Y'))
            }
            MuseumGenre.SIM_CARD -> {
                val pal = mapOf(
                    'M' to 0xFFEC4899.toInt(),
                    'C' to 0xFF38BDF8.toInt(),
                    'Y' to 0xFFFACC15.toInt(),
                    'D' to 0xFF1E293B.toInt(),
                    'W' to 0xFFF8FAFC.toInt()
                )
                val rows = listOf(
                    "...MMMMMMMMMM...",
                    "...MWWWWWWWWM...",
                    "...MWCCYYCCWM...",
                    "...MWCYYYYCWM...",
                    "...MWCCYYCCWM...",
                    "...MWDDDDDDWM...",
                    "...MMMMMMMMMM..."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('Y', 'C'))
            }
            MuseumGenre.MUSIC_PUZZLE -> {
                val pal = mapOf(
                    'C' to 0xFF22D3EE.toInt(),
                    'M' to 0xFFF472B6.toInt(),
                    'Y' to 0xFFFACC15.toInt(),
                    'G' to 0xFF4ADE80.toInt()
                )
                val rows = listOf(
                    "....CCCC........",
                    "....CCCC........",
                    "..MMMMGGGG......",
                    "..MMMMGGGG......",
                    "..YYYYGGGGCCCC..",
                    "..YYYYYYYYCCCC.."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('C', 'Y'))
            }
        }
        return vc.build(key)
    }

    private fun buildEraHardwareModel(key: String, yearKey: String): VoxelModel {
        val vc = VoxelCanvas()
        when (yearKey) {
            "2003", "2004" -> {
                // GBA SP Clamshell style
                val body = if (yearKey == "2004") 0xFFEF4444.toInt() else 0xFFCBD5E1.toInt()
                val pal = mapOf(
                    'S' to body,
                    'D' to 0xFF1E293B.toInt(),
                    'L' to 0xFF38BDF8.toInt(),
                    'W' to 0xFFE0F2FE.toInt(),
                    'B' to 0xFF334155.toInt(),
                    'K' to 0xFF0F172A.toInt()
                )
                val rows = listOf(
                    "...SSSSSSSSSS...",
                    "...SDDDDDDDDS...",
                    "...SDLWWWWLDS...",
                    "...SDLLLLLLDS...",
                    "...SDDDDDDDDS...",
                    "....BBBBBBBB....",
                    "...SSSSSSSSSS...",
                    "...SKKSSSSBBS...",
                    "...SSSSSSSSSS..."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('W', 'L', 'K'))
            }
            "2005" -> {
                // Game Boy Micro Famicom style
                val pal = mapOf(
                    'G' to 0xFFFACC15.toInt(),
                    'R' to 0xFF991B1B.toInt(),
                    'D' to 0xFF111827.toInt(),
                    'L' to 0xFF38BDF8.toInt(),
                    'W' to 0xFFFFFFFF.toInt(),
                    'K' to 0xFF1F2937.toInt(),
                    'A' to 0xFFEF4444.toInt()
                )
                val rows = listOf(
                    "................",
                    ".RRRRRRRRRRRRRR.",
                    ".RGGGGGGGGGGGGR.",
                    ".RGKGDLLLLDGAGR.",
                    ".RGKKDLLLLDGAGR.",
                    ".RGGGGGGGGGGGGR.",
                    ".RRRRRRRRRRRRRR."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('G', 'W', 'A'))
            }
            else -> {
                // Classic Original Indigo / Cobalt GBA AGB-001
                val body = when (yearKey) {
                    "2001" -> 0xFF6366F1.toInt()
                    "2002" -> 0xFF38BDF8.toInt()
                    else -> 0xFF8B5CF6.toInt()
                }
                val pal = mapOf(
                    'P' to body,
                    'D' to 0xFF0F172A.toInt(),
                    'L' to 0xFF22D3EE.toInt(),
                    'G' to 0xFFCBD5E1.toInt(),
                    'R' to 0xFFFB7185.toInt()
                )
                val rows = listOf(
                    "...GG......GG...",
                    "..PPPPPPPPPPPP..",
                    ".PPDDDDDDDDDDPP.",
                    ".PGPDDLLLLDDPRP.",
                    ".GGPDDLLLLDDPRP.",
                    ".PGPDDDDDDDDPPP.",
                    "..PPPPPPPPPPPP..",
                    "....PPPPPPPP...."
                )
                vc.fillExtruded(rows, pal, zMin = -2, zMax = 2, frontReliefChars = setOf('G', 'R', 'L'))
            }
        }
        return vc.build(key)
    }

    private fun buildStudioCartridgeModel(key: String, studioName: String, accentArgb: Int): VoxelModel {
        return buildCartridgeWithPattern(key, studioName, accentArgb)
    }

    private fun buildSeriesCartridgeModel(key: String, seriesName: String, accentArgb: Int): VoxelModel {
        return buildCartridgeWithPattern(key, seriesName, accentArgb)
    }

    private fun buildDefaultCartridgeModel(key: String, title: String, accentArgb: Int): VoxelModel {
        return buildCartridgeWithPattern(key, title, accentArgb)
    }

    private fun buildCartridgeWithPattern(key: String, seedName: String, accentArgb: Int): VoxelModel {
        val vc = VoxelCanvas()
        val body = accentArgb
        val darkBody = tintColor(accentArgb, 0.58f)
        val lightRim = tintColor(accentArgb, 1.32f)
        val labelBg = 0xFF0F172A.toInt()
        val gold = 0xFFFACC15.toInt()
        val hash = abs(seedName.hashCode())
        val glyphColor = when (hash % 4) {
            0 -> 0xFF38BDF8.toInt()
            1 -> 0xFFFACC15.toInt()
            2 -> 0xFFFB7185.toInt()
            else -> 0xFF34D399.toInt()
        }

        // Top grip ridge
        for (x in 1..14) {
            for (y in 12..13) {
                for (z in -2..2) vc.set(x, y, z, if (y == 13) lightRim else body)
            }
        }
        // Main shell
        for (x in 2..13) {
            for (y in 2..11) {
                for (z in -1..1) {
                    val col = if (x == 2 || x == 13) darkBody else body
                    vc.set(x, y, z, col)
                }
            }
        }
        // Label inset
        for (x in 4..11) {
            for (y in 4..10) {
                vc.set(x, y, 2, labelBg)
            }
        }
        // Deterministic symmetric 6x5 pixel emblem on label (+Z = 3 relief!)
        for (row in 0..4) {
            for (col in 0..2) {
                val bit = ((hash shr ((row * 3 + col) % 24)) and 1) == 1 || (row == 2 && col == 2)
                if (bit) {
                    vc.set(5 + col, 5 + row, 2, glyphColor)
                    vc.set(10 - col, 5 + row, 2, glyphColor)
                }
            }
        }
        // Gold pins along bottom
        for (x in 3..12 step 2) {
            vc.set(x, 2, 0, gold)
            vc.set(x, 2, 1, gold)
        }
        return vc.build(key)
    }

    private fun hashAccentColor(seed: String): Int {
        val accents = intArrayOf(
            0xFF38BDF8.toInt(),
            0xFFF59E0B.toInt(),
            0xFFEC4899.toInt(),
            0xFF8B5CF6.toInt(),
            0xFF10B981.toInt(),
            0xFFEF4444.toInt(),
            0xFF6366F1.toInt()
        )
        return accents[abs(seed.hashCode()) % accents.size]
    }
}
