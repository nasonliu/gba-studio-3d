package com.gbastudio.app

import com.gbastudio.app.data.CatalogGameRecord
import com.gbastudio.app.data.CatalogHackRecord
import com.gbastudio.app.data.CatalogLookup
import com.gbastudio.app.data.GbaHeaderInfo
import com.gbastudio.app.data.RomMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RomMatcherTest {
    private val emeraldOfficial = CatalogGameRecord(
        id = 1,
        title = "Pokemon - Emerald Version (USA, Europe)",
        zhTitle = "宝可梦 绿宝石 (美)",
        normTitle = "pokemon emerald version",
        serial = "BPEE",
        crc32 = "1F1C08FB",
        region = "USA / Europe",
        language = "English",
        developer = "Game Freak",
        publisher = "Nintendo",
        genre = "Role-Playing",
        releaseYear = "2005",
        coverKey = "1234.webp",
        snapKey = "1234.webp",
        isHack = false,
        baseSerial = "BPEE",
        description = ""
    )

    private val unboundHack = CatalogHackRecord(
        id = 10,
        title = "Pokemon Unbound",
        zhTitle = "宝可梦 无界 (Unbound)",
        normTitle = "pokemon unbound",
        crc32 = "ABCD1234",
        baseRomName = "Pokemon - FireRed Version (USA)",
        baseNormTitle = "pokemon firered version",
        baseSerial = "BPRE",
        developer = "Skeli",
        genre = "Role-Playing",
        releaseYear = "2022",
        description = "原创地区改版"
    )

    private val fireRedOfficial = CatalogGameRecord(
        id = 2,
        title = "Pokemon - FireRed Version (USA)",
        zhTitle = "宝可梦 火红 (美)",
        normTitle = "pokemon firered version",
        serial = "BPRE",
        crc32 = "DD88761C",
        region = "USA",
        language = "English",
        developer = "Game Freak",
        publisher = "Nintendo",
        genre = "Role-Playing",
        releaseYear = "2004",
        coverKey = "0999.webp",
        snapKey = "0999.webp",
        isHack = false,
        baseSerial = "BPRE",
        description = ""
    )

    private val fakeCatalog = object : CatalogLookup {
        override fun findGameByCrc(crc32: String) =
            listOf(emeraldOfficial, fireRedOfficial).firstOrNull { it.crc32.equals(crc32, true) }

        override fun findHackByCrc(crc32: String) =
            if (crc32.equals(unboundHack.crc32, true)) unboundHack else null

        override fun findBestGameBySerial(serial: String) =
            listOf(emeraldOfficial, fireRedOfficial).firstOrNull { it.serial.equals(serial, true) }

        override fun findBestGameByNormTitle(normTitle: String) =
            listOf(emeraldOfficial, fireRedOfficial).firstOrNull { it.normTitle == normTitle }

        override fun findHackByNormTitle(normTitle: String) =
            if (normTitle == unboundHack.normTitle) unboundHack else null

        override fun findZhAlias(normTitle: String): String? = null
    }

    @Test
    fun exactOfficialCrcMatchesOfficialMetadata() {
        val hdr = GbaHeaderInfo("POKEMON EMER", "BPEE", "01", 0, true, "1F1C08FB", 16777216)
        val matched = RomMatcher.match("Pokemon - Emerald Version (USA, Europe)", hdr, fakeCatalog)
        assertEquals("宝可梦 绿宝石 (美)", matched.displayTitle)
        assertEquals("1234.webp", matched.coverKey)
        assertFalse(matched.isHackOrTranslation)
    }

    @Test
    fun exactHackCrcInheritsBaseCoverAndMarksHack() {
        val hdr = GbaHeaderInfo("UNBOUND", "BPRE", "01", 0, true, "ABCD1234", 33554432)
        val matched = RomMatcher.match("Pokemon Unbound v2.1", hdr, fakeCatalog)
        assertEquals("宝可梦 无界 (Unbound)", matched.displayTitle)
        assertEquals("0999.webp", matched.coverKey)
        assertTrue(matched.isHackOrTranslation)
    }

    @Test
    fun chineseTranslationRomFallsBackToHeaderSerialAndInheritsArt() {
        val hdr = GbaHeaderInfo("POKEMON EMER", "BPEE", "01", 0, true, "99998888", 16777216)
        val matched = RomMatcher.match("口袋妖怪 究极绿宝石5.5 [汉化改版]", hdr, fakeCatalog)
        assertTrue(matched.isHackOrTranslation)
        assertEquals("1234.webp", matched.coverKey)
        assertEquals("BPEE", matched.baseSerial)
        assertTrue(matched.displayTitle.contains("究极绿宝石"))
    }

    @Test
    fun chineseKeywordFilenameAliasMatchesEvenWithoutValidHeader() {
        val matched = RomMatcher.match("火红 802 改版", null, fakeCatalog)
        assertEquals("0999.webp", matched.coverKey)
        assertTrue(matched.isHackOrTranslation)
    }
}
