package com.gbastudio.app.data

data class CartridgeShellSpec(
    val frontRgb: FloatArray,
    val backRgb: FloatArray,
    val translucent: Boolean,
    val name: String
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CartridgeShellSpec) return false
        return frontRgb.contentEquals(other.frontRgb) &&
            backRgb.contentEquals(other.backRgb) &&
            translucent == other.translucent &&
            name == other.name
    }

    override fun hashCode(): Int {
        var result = frontRgb.contentHashCode()
        result = 31 * result + backRgb.contentHashCode()
        result = 31 * result + translucent.hashCode()
        result = 31 * result + name.hashCode()
        return result
    }
}

/**
 * 解析经典 GBA 实体卡带外壳配色与透明/双色材质：
 * 优先采用外置 Pocket Museum 目录中的 shell_region/shell_version 真实数据，
 * 其次内置宝可梦红蓝绿宝石、火红叶绿、我们的太阳透明烟灰、FC Mini 双色卡带等经典壳色。
 */
object CartridgeShellCatalog {
    fun parseHexColorRgb(hex: String, fallback: FloatArray): FloatArray {
        val clean = hex.trim().removePrefix("#")
        if (clean.length != 6 && clean.length != 8) return fallback
        val rgbHex = if (clean.length == 8) clean.substring(2) else clean
        val parsed = rgbHex.toLongOrNull(16) ?: return fallback
        val r = ((parsed ushr 16) and 0xFFL) / 255f
        val g = ((parsed ushr 8) and 0xFFL) / 255f
        val b = (parsed and 0xFFL) / 255f
        return floatArrayOf(r, g, b)
    }

    fun resolve(
        serial: String,
        baseSerial: String = "",
        isHack: Boolean = false,
        overrideFrontHex: String = "",
        overrideBackHex: String = "",
        overrideMaterial: String = ""
    ): CartridgeShellSpec {
        // 1. External curated shell metadata from Pocket Museum DB
        if (overrideFrontHex.isNotBlank()) {
            val front = parseHexColorRgb(overrideFrontHex, floatArrayOf(0.22f, 0.24f, 0.29f))
            val back = if (overrideBackHex.isNotBlank()) parseHexColorRgb(overrideBackHex, front) else front
            val translucent = overrideMaterial.equals("translucent", ignoreCase = true)
            val label = when {
                translucent -> "定制透明卡壳"
                !front.contentEquals(back) -> "双色特别版卡壳"
                else -> "官方实体配色卡壳"
            }
            return CartridgeShellSpec(front, back, translucent, label)
        }

        // 2. Built-in iconic hardware cartridge catalog by 4-char serial or baseSerial
        val candidates = listOf(serial.uppercase().trim(), baseSerial.uppercase().trim()).filter { it.isNotEmpty() }
        for (s in candidates) {
            when {
                s == "AGBS" -> return CartridgeShellSpec(
                    frontRgb = floatArrayOf(0.18f, 0.72f, 0.88f),
                    backRgb = floatArrayOf(0.16f, 0.64f, 0.80f),
                    translucent = true,
                    name = "透明校准蓝"
                )
                // Pokemon Emerald (J/E/U)
                s.startsWith("BPE") -> return CartridgeShellSpec(
                    frontRgb = floatArrayOf(0.08f, 0.56f, 0.31f),
                    backRgb = floatArrayOf(0.07f, 0.48f, 0.27f),
                    translucent = true,
                    name = "透明绿宝石"
                )
                // Pokemon Ruby
                s.startsWith("AXV") -> return CartridgeShellSpec(
                    frontRgb = floatArrayOf(0.70f, 0.10f, 0.16f),
                    backRgb = floatArrayOf(0.62f, 0.08f, 0.14f),
                    translucent = true,
                    name = "透明红宝石"
                )
                // Pokemon Sapphire
                s.startsWith("AXP") -> return CartridgeShellSpec(
                    frontRgb = floatArrayOf(0.10f, 0.30f, 0.68f),
                    backRgb = floatArrayOf(0.08f, 0.25f, 0.60f),
                    translucent = true,
                    name = "透明蓝宝石"
                )
                // Pokemon FireRed
                s.startsWith("BPR") -> return CartridgeShellSpec(
                    frontRgb = floatArrayOf(0.78f, 0.19f, 0.15f),
                    backRgb = floatArrayOf(0.72f, 0.17f, 0.13f),
                    translucent = false,
                    name = "火红限定卡壳"
                )
                // Pokemon LeafGreen
                s.startsWith("BPG") -> return CartridgeShellSpec(
                    frontRgb = floatArrayOf(0.24f, 0.64f, 0.23f),
                    backRgb = floatArrayOf(0.21f, 0.56f, 0.20f),
                    translucent = false,
                    name = "叶绿限定卡壳"
                )
                // Boktai 1 / 2 / 3 (Solar Sensor translucent smoke)
                s.startsWith("U3I") || s.startsWith("U32") || s.startsWith("U33") -> return CartridgeShellSpec(
                    frontRgb = floatArrayOf(0.36f, 0.40f, 0.46f),
                    backRgb = floatArrayOf(0.32f, 0.36f, 0.42f),
                    translucent = true,
                    name = "太阳能光感透明灰"
                )
                // Famicom Mini / Classic NES Series two-tone Famicom cart (burgundy front, cream back)
                s.startsWith("FM") || s.startsWith("FSM") -> return CartridgeShellSpec(
                    frontRgb = floatArrayOf(0.50f, 0.16f, 0.23f),
                    backRgb = floatArrayOf(0.92f, 0.90f, 0.86f),
                    translucent = false,
                    name = "FC Mini 双色复刻壳"
                )
                // Drill Dozer rumble / WarioWare Twisted gyro / Yoshi Topsy-Turvy
                s.startsWith("V49") -> return CartridgeShellSpec(
                    frontRgb = floatArrayOf(0.23f, 0.17f, 0.22f),
                    backRgb = floatArrayOf(0.20f, 0.15f, 0.19f),
                    translucent = false,
                    name = "震动大卡壳"
                )
                s.startsWith("RZW") -> return CartridgeShellSpec(
                    frontRgb = floatArrayOf(0.25f, 0.19f, 0.34f),
                    backRgb = floatArrayOf(0.22f, 0.17f, 0.30f),
                    translucent = false,
                    name = "陀螺仪限定卡壳"
                )
                s.startsWith("KYG") -> return CartridgeShellSpec(
                    frontRgb = floatArrayOf(0.20f, 0.58f, 0.32f),
                    backRgb = floatArrayOf(0.18f, 0.50f, 0.28f),
                    translucent = false,
                    name = "重力感应限定壳"
                )
            }
        }

        // 3. Community hacks vs classic GBA dark gray shell
        return if (isHack) {
            CartridgeShellSpec(
                frontRgb = floatArrayOf(0.80f, 0.60f, 0.15f),
                backRgb = floatArrayOf(0.70f, 0.52f, 0.13f),
                translucent = true,
                name = "黄金改版卡壳"
            )
        } else {
            CartridgeShellSpec(
                frontRgb = floatArrayOf(0.22f, 0.24f, 0.29f),
                backRgb = floatArrayOf(0.20f, 0.22f, 0.27f),
                translucent = false,
                name = "经典深灰卡壳"
            )
        }
    }
}
