package com.gbastudio.app

import com.gbastudio.app.data.CartridgeShellCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CartridgeShellCatalogTest {
    @Test
    fun resolvesClassicTranslucentTwoToneAndExternalOverrideShells() {
        val emerald = CartridgeShellCatalog.resolve(serial = "BPEE")
        assertTrue(emerald.translucent)
        assertEquals("透明绿宝石", emerald.name)

        val famicom = CartridgeShellCatalog.resolve(serial = "FMKJ")
        assertFalse(famicom.translucent)
        assertEquals("FC Mini 双色复刻壳", famicom.name)
        assertTrue(famicom.frontRgb[0] > 0.45f)
        assertTrue(famicom.backRgb[2] > 0.80f) // cream white back

        val boktai = CartridgeShellCatalog.resolve(serial = "U3IJ")
        assertTrue(boktai.translucent)

        val custom = CartridgeShellCatalog.resolve(
            serial = "BPEE",
            overrideFrontHex = "#7E293B",
            overrideBackHex = "#F0EEE7",
            overrideMaterial = "opaque"
        )
        assertFalse(custom.translucent)
        assertEquals(0x7E / 255f, custom.frontRgb[0], 0.01f)
        assertEquals(0xF0 / 255f, custom.backRgb[0], 0.01f)
    }
}
