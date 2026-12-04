package com.gbastudio.app

import com.gbastudio.app.ui.theme.LauncherThemeId
import com.gbastudio.app.ui.theme.contrastRatio
import com.gbastudio.app.ui.theme.paletteFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherThemeTest {
    @Test
    fun allFiveThemesHaveUniqueMetadataAndRoundTrip() {
        val all = LauncherThemeId.entries
        assertEquals(5, all.size)
        assertEquals(5, all.map { it.id }.toSet().size)
        all.forEach { t ->
            assertTrue("id blank for $t", t.id.isNotBlank())
            assertTrue("displayName blank for $t", t.displayName.isNotBlank())
            assertTrue("shortName blank for $t", t.shortName.isNotBlank())
            assertTrue("tagline blank for $t", t.tagline.isNotBlank())
            assertEquals(t, LauncherThemeId.fromId(t.id))
        }
        assertEquals(LauncherThemeId.POCKET_STAGE, LauncherThemeId.fromId(null))
        assertEquals(LauncherThemeId.POCKET_STAGE, LauncherThemeId.fromId("unknown_theme"))
    }

    @Test
    fun lightAndDarkModeFlagsMatchExpectedDesign() {
        assertTrue(LauncherThemeId.KYOTO_GALLERY.isLight)
        assertFalse(LauncherThemeId.POCKET_STAGE.isLight)
        assertFalse(LauncherThemeId.POCKET_CAROUSEL.isLight)
        assertFalse(LauncherThemeId.MINI_DECK.isLight)
        assertFalse(LauncherThemeId.GBA_OS_LIST.isLight)

        LauncherThemeId.entries.forEach { t ->
            assertEquals(t.isLight, paletteFor(t).isLight)
        }
    }

    @Test
    fun everyThemePassesWcagContrastFloors() {
        LauncherThemeId.entries.forEach { t ->
            val p = paletteFor(t)
            assertTrue(
                "${t.id} textPrimary vs bgCanvas failed (${contrastRatio(p.textPrimary, p.bgCanvas)})",
                contrastRatio(p.textPrimary, p.bgCanvas) >= 4.5
            )
            assertTrue(
                "${t.id} textPrimary vs bgElevated failed (${contrastRatio(p.textPrimary, p.bgElevated)})",
                contrastRatio(p.textPrimary, p.bgElevated) >= 4.5
            )
            assertTrue(
                "${t.id} textPrimary vs bgDialog failed (${contrastRatio(p.textPrimary, p.bgDialog)})",
                contrastRatio(p.textPrimary, p.bgDialog) >= 4.5
            )
            assertTrue(
                "${t.id} onCta vs ctaBg failed (${contrastRatio(p.onCta, p.ctaBg)})",
                contrastRatio(p.onCta, p.ctaBg) >= 4.5
            )
            assertTrue(
                "${t.id} onPrimary vs primary failed (${contrastRatio(p.onPrimary, p.primary)})",
                contrastRatio(p.onPrimary, p.primary) >= 4.5
            )
            assertTrue(
                "${t.id} textSecondary vs bgCanvas failed (${contrastRatio(p.textSecondary, p.bgCanvas)})",
                contrastRatio(p.textSecondary, p.bgCanvas) >= 3.8
            )
        }
    }
}
