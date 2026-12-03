package com.gbastudio.app

import com.gbastudio.app.data.PinyinSearchHelper
import com.gbastudio.app.data.SeriesCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinyinSearchHelperTest {
    private val helper = PinyinSearchHelper(
        mapOf(
            '宝' to "bao",
            '可' to "ke",
            '梦' to "meng",
            '绿' to "lv",
            '火' to "huo",
            '焰' to "yan",
            '纹' to "wen",
            '章' to "zhang",
            '最' to "zui",
            '终' to "zhong",
            '幻' to "huan",
            '想' to "xiang"
        )
    )

    @Test
    fun matchesFullPinyinInitialsAndMixedEnglishDigits() {
        val (full, initials) = helper.toPinyinAndInitials("最终幻想6 Final Fantasy")
        assertEquals("zuizhonghuanxiang6finalfantasy", full)
        assertEquals("zzhx6ff", initials)

        assertTrue(helper.matchesQuery("bkm", "宝可梦 绿宝石"))
        assertTrue(helper.matchesQuery("baokemeng", "宝可梦 绿宝石"))
        assertTrue(helper.matchesQuery("hywz", "火焰纹章：烈火之剑"))
        assertTrue(helper.matchesQuery("zzhx6", "最终幻想6 Advance"))
        assertTrue(helper.matchesQuery("ff", "最终幻想6 Final Fantasy"))
        assertFalse(helper.matchesQuery("zelda", "火焰纹章：烈火之剑"))
    }

    @Test
    fun detectsSeriesConsistentlyWithAndWithoutExternalSeries() {
        assertEquals("宝可梦", SeriesCatalog.detectSeries("Pokemon Emerald", "Pokemon - Emerald Version", ""))
        assertEquals("超级马力欧", SeriesCatalog.detectSeries("马力欧卡丁车", "Mario Kart", "超级马力欧"))
        assertEquals("恶魔城", SeriesCatalog.detectSeries("恶魔城 晓月圆舞曲", "Castlevania: Aria of Sorrow", ""))
    }
}
