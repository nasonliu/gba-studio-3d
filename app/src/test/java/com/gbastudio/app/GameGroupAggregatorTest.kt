package com.gbastudio.app

import com.gbastudio.app.data.GameGroupAggregator
import com.gbastudio.app.data.RomEditionKind
import com.gbastudio.app.data.SeriesCatalog
import com.gbastudio.app.data.UserRomEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameGroupAggregatorTest {

    private fun makeRom(
        romId: String,
        fileName: String,
        displayTitle: String,
        englishTitle: String = "",
        zhTitle: String = "",
        serial: String = "",
        baseSerial: String = "",
        region: String = "",
        coverKey: String = "",
        isHack: Boolean = false,
        releaseYear: String = "2004",
        pmGameId: Int = 0
    ): UserRomEntry {
        return UserRomEntry(
            romId = romId,
            fileName = fileName,
            fileUri = "file:///roms/$fileName",
            displayTitle = displayTitle,
            englishTitle = englishTitle,
            zhTitle = zhTitle,
            serial = serial,
            baseSerial = baseSerial,
            crc32 = romId,
            region = region,
            developer = "Game Freak",
            publisher = "Nintendo",
            genre = "RPG",
            releaseYear = releaseYear,
            coverKey = coverKey,
            snapKey = "",
            isHack = isHack,
            matchSource = "test",
            description = "",
            videoUri = "",
            patchUri = "",
            isBuiltInCalibration = false,
            pmGameId = pmGameId
        )
    }

    @Test
    fun warioClassifiedBeforeMario() {
        assertEquals("瓦力欧", SeriesCatalog.detectSeries("瓦力欧制造", "WarioWare, Inc. (USA)", "", "AZWE"))
        assertEquals("瓦力欧", SeriesCatalog.detectSeries("瓦里奥大陆4", "Wario Land 4 (Japan)", "", "AWAJ"))
        assertEquals("瓦力欧", SeriesCatalog.detectSeries("Waliou Zhizao", "Waliou Zhizao (China)", "", "AZWC"))
        assertEquals("马力欧", SeriesCatalog.detectSeries("超级马力欧A2", "Super Mario Advance 2 (USA)", "", "AA2E"))
        assertEquals("马力欧", SeriesCatalog.detectSeries("Dr. Mario & Puzzle League", "Dr. Mario (USA)", "", "BZPE"))
    }

    @Test
    fun mergesMultiRegionChineseAndHackEditionsWithPriorityAndPreferredOverride() {
        val usa = makeRom(
            romId = "r_usa",
            fileName = "Pokemon - Emerald Version (USA, Europe).gba",
            displayTitle = "宝可梦 绿宝石",
            englishTitle = "Pokemon - Emerald Version",
            zhTitle = "宝可梦 绿宝石",
            serial = "BPEE",
            baseSerial = "BPEE",
            region = "USA, Europe",
            coverKey = "bpee_box"
        )
        val jpn = makeRom(
            romId = "r_jpn",
            fileName = "Pocket Monsters - Emerald (Japan).gba",
            displayTitle = "ポケットモンスター エメラルド",
            englishTitle = "Pocket Monsters - Emerald",
            zhTitle = "宝可梦 绿宝石",
            serial = "BPEJ",
            baseSerial = "BPEJ",
            region = "Japan"
        )
        val eur = makeRom(
            romId = "r_eur",
            fileName = "Pokemon - Emerald (France).gba",
            displayTitle = "Pokemon Emerald (France)",
            englishTitle = "Pokemon - Emerald Version",
            serial = "BPEF",
            baseSerial = "BPEE",
            region = "Europe"
        )
        val chs = makeRom(
            romId = "r_chs",
            fileName = "口袋妖怪 绿宝石 (简)[CHS].gba",
            displayTitle = "口袋妖怪 绿宝石 (简)[CHS]",
            zhTitle = "宝可梦 绿宝石",
            serial = "BPEE",
            region = "CHN"
        )
        val hack = makeRom(
            romId = "r_hack",
            fileName = "究极绿宝石5.5 [改版].gba",
            displayTitle = "究极绿宝石 5.5",
            serial = "BPEE",
            baseSerial = "BPEE",
            isHack = true
        )

        val groups = GameGroupAggregator.aggregate(
            roms = listOf(eur, jpn, hack, usa, chs),
            mergeEnabled = true
        )
        assertEquals(1, groups.size)
        val g = groups.single()
        assertEquals(5, g.versionCount)
        assertTrue(g.isMultiVersion)
        assertTrue(g.hasChineseVersion)
        assertTrue(g.hasHackVersion)
        assertEquals(RomEditionKind.CHINESE, g.activeEdition)
        assertEquals("r_chs", g.activeRom.romId)
        assertEquals("r_usa", g.artworkRom.romId)
        assertEquals("宝可梦 绿宝石", g.displayTitle)
        assertEquals("宝可梦", g.resolvedSeries)
        assertEquals(
            listOf(
                RomEditionKind.CHINESE,
                RomEditionKind.USA,
                RomEditionKind.JAPAN,
                RomEditionKind.EUROPE,
                RomEditionKind.HACK
            ),
            g.versions.map { it.edition }
        )

        val overridden = GameGroupAggregator.aggregate(
            roms = listOf(eur, jpn, hack, usa, chs),
            mergeEnabled = true,
            preferredRomByGroup = mapOf(g.groupKey to "r_jpn")
        ).single()
        assertEquals("r_jpn", overridden.activeRom.romId)
        assertEquals(RomEditionKind.JAPAN, overridden.activeEdition)
        assertEquals("r_usa", overridden.artworkRom.romId)

        val hackFirst = GameGroupAggregator.aggregate(
            roms = listOf(eur, jpn, hack, usa, chs),
            mergeEnabled = true,
            preferHackEdition = true
        ).single()
        assertEquals("r_hack", hackFirst.activeRom.romId)
        assertEquals(RomEditionKind.HACK, hackFirst.activeEdition)
    }

    @Test
    fun genericSerialPrefixesDoNotMergeUnrelatedGames() {
        val g1 = makeRom(
            romId = "g1",
            fileName = "Animaniacs (USA).gba",
            displayTitle = "Animaniacs",
            englishTitle = "Animaniacs",
            serial = "AGBE",
            region = "USA"
        )
        val g2 = makeRom(
            romId = "g2",
            fileName = "GetBackers (Japan).gba",
            displayTitle = "GetBackers Dakkanya",
            englishTitle = "GetBackers Dakkanya",
            serial = "AGBJ",
            region = "Japan"
        )
        val groups = GameGroupAggregator.aggregate(listOf(g1, g2), mergeEnabled = true)
        assertEquals(2, groups.size)
        assertNotEquals(groups[0].groupKey, groups[1].groupKey)
    }

    @Test
    fun mergeDisabledExpandsAllEditionsIndependently() {
        val usa = makeRom("u", "Metroid Zero Mission (USA).gba", "Metroid Zero Mission", serial = "BMXE", region = "USA")
        val jpn = makeRom("j", "Metroid Zero Mission (Japan).gba", "Metroid Zero Mission", serial = "BMXJ", region = "Japan")
        val expanded = GameGroupAggregator.aggregate(listOf(usa, jpn), mergeEnabled = false)
        assertEquals(2, expanded.size)
        assertFalse(expanded[0].isMultiVersion)
        assertFalse(expanded[1].isMultiVersion)
    }
}
