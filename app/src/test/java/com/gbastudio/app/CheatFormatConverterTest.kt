package com.gbastudio.app

import com.gbastudio.app.cheats.CheatFormatConverter
import com.gbastudio.app.cheats.CheatToggleItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CheatFormatConverterTest {
    @Test
    fun parsesChtAndDetectsMasterCode() {
        val sample = """
            cheats = 2
            cheat0_desc = "Enable Code (Must Be On)"
            cheat0_code = "0000317D+000A+1006C9E4+0007"
            cheat0_enable = false
            cheat1_desc = "Infinite Money"
            cheat1_code = "8201227C FFFF"
            cheat1_enable = true
        """.trimIndent()
        val parsed = CheatFormatConverter.parseChtText(sample)
        assertEquals(2, parsed.size)
        assertTrue(parsed[0].isMaster)
        assertEquals("0000317D+000A+1006C9E4+0007", parsed[0].code)
        assertEquals("8201227C+FFFF", parsed[1].code)
        assertTrue(parsed[1].enabledByDefault)
    }

    @Test
    fun convertsVbaEcFormatToCodeBreaker() {
        assertEquals("32024520+0063", CheatFormatConverter.normalizeForLibretro("02024520:63"))
        assertEquals("82024520+03E7", CheatFormatConverter.normalizeForLibretro("02024520:03E7"))
        assertEquals("82024520+FFFF+82024522+0001", CheatFormatConverter.normalizeForLibretro("02024520:0001FFFF"))
    }

    @Test
    fun normalizesPocketMuseumSpaceAndPlusCodeBreakerStrings() {
        assertEquals(
            "B5F3E5A2+82C9+3200B0E8+0003",
            CheatFormatConverter.normalizeForLibretro("B5F3E5A2 82C9+3200B0E8 0003")
        )
        assertEquals(
            "83005010+0001+82024480+03E7",
            CheatFormatConverter.normalizeForLibretro("83005010+0001+82024480 03E7")
        )
    }

    @Test
    fun injectsMasterCodeAutomaticallyWhenNormalCheatEnabled() {
        val master = CheatToggleItem("m1", "G", "(M) Must Be On", "0000317D 000A", "CB", isMaster = true, enabled = false)
        val infHp = CheatToggleItem("c1", "G", "Infinite HP", "8201227C+03E7", "CB", isMaster = false, enabled = true)
        val out = CheatFormatConverter.buildActiveCodesWithMaster(
            groupsWithItems = listOf(listOf(master, infHp)),
            customEnabledCodes = listOf("03000008:7FE0")
        )
        assertEquals(3, out.size)
        assertEquals("0000317D+000A", out[0])
        assertEquals("8201227C+03E7", out[1])
        assertEquals("83000008+7FE0", out[2])
    }
}
