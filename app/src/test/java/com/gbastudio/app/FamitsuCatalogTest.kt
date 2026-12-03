package com.gbastudio.app

import com.gbastudio.app.data.FamitsuCatalog
import com.gbastudio.app.data.FamitsuTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FamitsuCatalogTest {
    @Test
    fun resolvesPlatinumGoldAndSilverAcrossRegionsAndHacks() {
        val ml = FamitsuCatalog.resolve(serial = "A88J")
        assertNotNull(ml)
        assertEquals(FamitsuTier.PLATINUM, ml!!.tier)
        assertEquals(37, ml.score)

        val minish = FamitsuCatalog.resolve(serial = "BZME")
        assertNotNull(minish)
        assertEquals(FamitsuTier.PLATINUM, minish!!.tier)
        assertEquals(36, minish.score)

        val emeraldHack = FamitsuCatalog.resolve(
            serial = "XXXX",
            baseSerial = "BPEE",
            englishTitle = "Pokemon Emerald Rogue EX",
            displayTitle = "宝可梦 究极绿宝石"
        )
        assertNotNull(emeraldHack)
        assertEquals(FamitsuTier.GOLD, emeraldHack!!.tier)
        assertEquals(33, emeraldHack.score)

        val harvest = FamitsuCatalog.resolve(serial = "A4NJ")
        assertNotNull(harvest)
        assertEquals(FamitsuTier.SILVER, harvest!!.tier)
        assertEquals(30, harvest.score)
    }

    @Test
    fun fallsBackToTitleKeywordsAndReturnsNullForUnrated() {
        val mf = FamitsuCatalog.resolve(serial = "HOME", englishTitle = "Metroid Fusion (Hack)", displayTitle = "银河战士融合")
        assertNotNull(mf)
        assertEquals(FamitsuTier.GOLD, mf!!.tier)
        assertTrue(mf.score >= 32)

        assertNull(FamitsuCatalog.resolve(serial = "TEST", englishTitle = "Calibration Card", displayTitle = "点对点测试卡"))
    }
}
