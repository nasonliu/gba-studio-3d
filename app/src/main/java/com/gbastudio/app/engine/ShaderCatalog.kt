package com.gbastudio.app.engine

data class ShaderPreset(
    val id: Int,
    val key: String,
    val name: String,
    val category: String,
    val description: String
)

data class BezelPreset(
    val id: Int,
    val key: String,
    val name: String,
    val description: String
)

enum class ColorCorrectionMode(val id: Int, val label: String) {
    OFF(0, "关闭 (原始色域)"),
    AGB_001(1, "AGB-001 真实反射屏色彩"),
    AGS_101(2, "AGS-101 鲜艳背光色彩");

    companion object {
        fun fromId(id: Int): ColorCorrectionMode = entries.firstOrNull { it.id == id } ?: AGS_101
    }
}

object ShaderCatalog {
    val shaders = listOf(
        ShaderPreset(11, "lcd4x_kpa", "LCD-4x 攻氪黄金点阵 (960×640)", "LCD / 点阵", "专为攻氪 Pocket Advance 4 倍 960×640 像素对齐的 RGB+暗缝点阵，零摩尔纹"),
        ShaderPreset(1, "lcd_grid_v2", "LCD-Grid v2 点阵", "LCD / 点阵", "经典的亚像素 RGB 排列与细密晶格，专为 GBA 整数点对点优化"),
        ShaderPreset(2, "lcd3x", "LCD3x 晶格", "LCD / 点阵", "高清晰三分立 RGB 亚像素竖条纹与扫描线，3× 及以上惊艳"),
        ShaderPreset(3, "ags101", "AGS-101 高亮液晶", "LCD / 点阵", "还原经典高亮背光版 GBA SP 屏幕的高对比与细腻像素栅格"),
        ShaderPreset(4, "agb001", "AGB-001 复古反射屏", "LCD / 点阵", "忠实模拟初代无背光 GBA 液晶色彩矩阵与点阵颗粒感"),
        ShaderPreset(5, "dot_matrix", "Dot-Matrix 微距点阵", "LCD / 点阵", "独立圆角晶粒质感，每颗原生像素立体感十足"),
        ShaderPreset(6, "crt_lottes", "CRT-Lottes 扫描线", "CRT 电视", "经典街机与电视荫罩孔栅+扫描线光晕效果"),
        ShaderPreset(7, "crt_geom", "CRT-Geom 曲屏电视", "CRT 电视", "带微曲面桶形畸变、荧光暗角与柔和扫描线的复古显像管"),
        ShaderPreset(8, "crt_easymode", "CRT-EasyMode", "CRT 电视", "锐利清晰的水平扫描线，无摩尔纹干扰"),
        ShaderPreset(9, "sharp_bilinear", "Sharp-Bilinear 锐利", "像素增强", "非整数比例下保持像素边缘清晰锐利无模糊"),
        ShaderPreset(10, "xbr_lite", "xBR-Lite 高清平滑", "像素增强", "智能斜边抗锯齿，让像素游戏呈现手绘动漫级顺滑轮廓"),
        ShaderPreset(0, "raw", "原生点对点 (无滤镜)", "原生", "最纯粹的最近邻整数倍原始像素，零叠加纹理")
    )

    val bezels = listOf(
        BezelPreset(10, "kpa_navy", "攻氪 KPA 海军蓝", "适配 3× 带框点对点的攻氪官方海军蓝机身边框"),
        BezelPreset(11, "kpa_coral", "攻氪 KPA 珊瑚橙", "攻氪官方活力珊瑚橙渐变边框与玻璃内框"),
        BezelPreset(12, "kpa_gray", "攻氪 KPA 历史灰", "攻氪经典灰机身边框搭配复古酒红饰条"),
        BezelPreset(13, "kpa_peach", "攻氪 KPA 蜜桃粉", "攻氪温和蜜桃粉掌机壳体与内嵌玻璃视窗"),
        BezelPreset(14, "kpa_clear_black", "攻氪 KPA 透明黑", "深邃透明黑壳体搭配冷光指示灯"),
        BezelPreset(1, "gba_indigo", "GBA 经典紫", "初代紫色机身与内凹屏幕玻璃边框 + 电源绿灯"),
        BezelPreset(2, "gba_glacier", "GBA 透明冰蓝", "标志性半透明冰蓝磨砂质感壳体遮罩"),
        BezelPreset(3, "gba_white", "GBA 极地白", "干净清爽的纯白掌机面板与深色视窗框"),
        BezelPreset(4, "sp_platinum", "GBA SP 铂金银", "拉丝银金属机身与扬声器点阵纹理"),
        BezelPreset(5, "sp_famicom", "GBA SP 红白机纪念版", "复古红白撞色与金属拉丝边框"),
        BezelPreset(6, "gbm_black", "GB Micro 经典黑", "深黑拉丝铝合金超窄微边"),
        BezelPreset(7, "crt_dark", "CRT 暗光电视框", "低调深灰复古显像管外壳"),
        BezelPreset(8, "ambient_glow", "实时流光氛围框", "随游戏画面四角主色实时呼吸渐变的沉浸光晕"),
        BezelPreset(0, "oled_black", "OLED 纯黑无边框", "全黑像素护眼省电，聚焦纯粹游戏视口"),
        BezelPreset(9, "custom_png", "自定义 PNG 边框", "加载您选定的个性化透明边框图片")
    )

    fun getShader(id: Int): ShaderPreset = shaders.firstOrNull { it.id == id } ?: shaders.first()
    fun getBezel(id: Int): BezelPreset = bezels.firstOrNull { it.id == id } ?: bezels.first()
}
