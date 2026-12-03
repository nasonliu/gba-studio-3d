package com.gbastudio.app

import com.gbastudio.app.data.FamitsuTier
import com.gbastudio.app.data.MuseumGenre
import com.gbastudio.app.data.SeriesCatalog
import com.gbastudio.app.ui.showcase3d.VoxelModelCatalog
import com.gbastudio.app.ui.showcase3d.buildCulledVoxelMesh
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoxelModelCatalogTest {

    @Test
    fun allHallCategoriesProduceValidCulledVoxelMeshes() {
        val keys = buildList {
            FamitsuTier.entries.forEach { add("famitsu:${it.name}") }
            MuseumGenre.entries.forEach { add("genre:${it.id}") }
            listOf("2001", "2002", "2003", "2004", "2005", "2006", "2007+").forEach { add("year:$it") }
            listOf("Nintendo", "Capcom", "Square Enix", "Konami", "Atlus").forEach { add("studio:$it") }
            SeriesCatalog.allSeriesMeta.take(25).forEach { add("series:${it.id}") }
        }

        for (key in keys) {
            val model = VoxelModelCatalog.getModel(key)
            assertTrue("Expected non-empty cells for $key", model.cells.isNotEmpty())
            val mesh = buildCulledVoxelMesh(model)
            assertTrue("Expected non-empty mesh for $key", mesh.isNotEmpty())
            // Each quad = 6 vertices * 11 floats = 66 floats
            assertTrue("Expected valid quad float stride for $key", mesh.size % 66 == 0)
            // Culling should emit fewer triangles than naive 6 faces/voxel
            val emittedVerts = mesh.size / 11
            assertTrue("Expected interior culling for $key", emittedVerts < model.cells.size * 36)
        }
    }

    @Test
    fun warioAndMarioModelsAreDistinct() {
        val wario = VoxelModelCatalog.getModel("series:瓦力欧")
        val mario = VoxelModelCatalog.getModel("series:马力欧")
        assertNotEquals(wario.cells.toSet(), mario.cells.toSet())
    }
}
