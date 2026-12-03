package com.gbastudio.app

import com.gbastudio.app.data.MuseumGenre
import com.gbastudio.app.data.MuseumTaxonomy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MuseumTaxonomyTest {
    @Test
    fun classifiesEnglishAndChineseGenresCleanly() {
        assertEquals(MuseumGenre.RPG, MuseumTaxonomy.classifyGenre("Role-playing (RPG)"))
        assertEquals(MuseumGenre.SRPG, MuseumTaxonomy.classifyGenre("策略", "Fire Emblem"))
        assertEquals(MuseumGenre.RACING_SPORTS, MuseumTaxonomy.classifyGenre("Racing", "Mario Kart"))
        assertEquals(MuseumGenre.MUSIC_PUZZLE, MuseumTaxonomy.classifyGenre("音乐 / 节奏", "Rhythm Tengoku"))
        assertEquals(MuseumGenre.SIM_CARD, MuseumTaxonomy.classifyGenre("Card", "Yu-Gi-Oh!"))
    }

    @Test
    fun normalizesStudiosAndReleaseYears() {
        val n = MuseumTaxonomy.normalizeStudio("Nintendo", "Intelligent Systems")
        assertEquals("nintendo", n.id)
        assertEquals("N", n.monogram)

        val cap = MuseumTaxonomy.normalizeStudio("Capcom", "Flagship")
        assertEquals("capcom", cap.id)
        assertEquals("CAP", cap.monogram)

        val custom = MuseumTaxonomy.normalizeStudio("Homebrew Team", "")
        assertEquals("HOM", custom.monogram)

        val y2003 = MuseumTaxonomy.classifyYear("2003")
        assertNotNull(y2003)
        assertEquals("2003", y2003!!.yearKey)

        val y2008 = MuseumTaxonomy.classifyYear("2008")
        assertNotNull(y2008)
        assertEquals("2007+", y2008!!.yearKey)

        assertNull(MuseumTaxonomy.classifyYear(""))
    }
}
