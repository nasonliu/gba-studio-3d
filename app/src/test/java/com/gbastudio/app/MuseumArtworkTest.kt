package com.gbastudio.app

import com.gbastudio.app.data.MuseumTaxonomy
import com.gbastudio.app.ui.showcase3d.buildCartridgeInternalPcbMesh
import com.gbastudio.app.ui.showcase3d.buildCartridgeMesh
import com.gbastudio.app.ui.showcase3d.buildContactShadowMesh
import com.gbastudio.app.ui.showcase3d.buildRetailBoxMesh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.sqrt

class MuseumArtworkTest {

    private fun resolveAssetsMuseumDir(): File {
        val candidates = listOf(
            File("src/main/assets/museum"),
            File("app/src/main/assets/museum"),
            File("/Volumes/新加卷/gba/app/src/main/assets/museum")
        )
        return candidates.firstOrNull { it.isDirectory } ?: candidates.first()
    }

    @Test
    fun bundledFamitsuTrophyWebpAssetsExistAndHaveValidHeaders() {
        val dir = resolveAssetsMuseumDir()
        assertTrue("Missing museum asset dir at ${dir.absolutePath}", dir.isDirectory)

        listOf("trophy_platinum.webp", "trophy_gold.webp", "trophy_silver.webp").forEach { name ->
            val file = File(dir, name)
            assertTrue("Missing $name at ${file.absolutePath}", file.isFile)
            val bytes = file.readBytes()
            assertTrue("$name unexpectedly small (${bytes.size} bytes)", bytes.size >= 8192)
            val riff = String(bytes, 0, 4, Charsets.US_ASCII)
            val webp = String(bytes, 8, 4, Charsets.US_ASCII)
            assertEquals("Expected RIFF header in $name", "RIFF", riff)
            assertEquals("Expected WEBP signature in $name", "WEBP", webp)
        }
    }

    @Test
    fun chamferedBoxAndCartridgeMeshesAreValidAndFrontFacing() {
        val box = buildRetailBoxMesh()
        val cart = buildCartridgeMesh()
        val pcb = buildCartridgeInternalPcbMesh()
        val shadow = buildContactShadowMesh()

        fun assertValidMesh(name: String, data: FloatArray, minVerts: Int) {
            assertTrue("$name empty", data.isNotEmpty())
            assertEquals("$name stride must be multiple of 9", 0, data.size % 9)
            assertEquals("$name must form triangles (27 floats)", 0, data.size % 27)
            val verts = data.size / 9
            assertTrue("$name vertex count $verts < $minVerts", verts >= minVerts)
            for (i in 0 until verts) {
                val base = i * 9
                for (k in 0 until 9) {
                    assertTrue("$name[$i:$k] non-finite", data[base + k].isFinite())
                }
                val nx = data[base + 3]
                val ny = data[base + 4]
                val nz = data[base + 5]
                val nLen = sqrt(nx * nx + ny * ny + nz * nz)
                assertTrue("$name vertex $i normal len=$nLen", nLen in 0.94f..1.06f)
            }
        }

        assertValidMesh("retailBox", box, 120)
        assertValidMesh("cartridge", cart, 240)
        assertValidMesh("cartridgePcb", pcb, 120)
        assertValidMesh("contactShadow", shadow, 6)

        // Confirm cartridge front vinyl label faces +Z upright
        var labelVerts = 0
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (i in 0 until (cart.size / 9)) {
            val base = i * 9
            if (cart[base + 8] in 4.9f..5.1f) {
                labelVerts++
                val y = cart[base + 1]
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                assertTrue("Cartridge label normal nz must face +Z", cart[base + 5] > 0.99f)
            }
        }
        assertEquals("Cartridge label quad must emit 6 vertices", 6, labelVerts)
        assertTrue("Cartridge label must sit upright (maxY > minY)", maxY > minY)
    }

    @Test
    fun expandedPublishersNormalizeCleanlyWithoutRegressingCoreRules() {
        assertEquals("nintendo", MuseumTaxonomy.normalizeStudio("Nintendo", "").id)
        assertEquals("midway", MuseumTaxonomy.normalizeStudio("Midway", "").id)
        assertEquals("kemco", MuseumTaxonomy.normalizeStudio("Kemco", "").id)
        assertEquals("majesco", MuseumTaxonomy.normalizeStudio("Majesco", "").id)
        assertEquals("marvelous", MuseumTaxonomy.normalizeStudio("Marvelous Entertainment", "").id)
        assertEquals("zoo_digital", MuseumTaxonomy.normalizeStudio("Zoo Digital Publishing", "").id)
        assertEquals("bam", MuseumTaxonomy.normalizeStudio("Bam Entertainment", "").id)
    }
}
