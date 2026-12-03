package com.gbastudio.app.cheats

import com.gbastudio.app.data.CatalogDatabase
import com.gbastudio.app.data.ExternalPackManager
import com.gbastudio.app.data.UserLibraryDatabase
import com.gbastudio.app.data.UserRomEntry
import com.gbastudio.app.engine.NativeEngine

class CheatManager(
    private val catalog: CatalogDatabase,
    private val userDb: UserLibraryDatabase,
    private val externalPacks: ExternalPackManager? = null
) {
    data class RomCheatDeck(
        val builtInGroups: List<Pair<String, List<CheatToggleItem>>>,
        val customCheats: List<CheatToggleItem>
    ) {
        val totalCount: Int
            get() = builtInGroups.sumOf { it.second.size } + customCheats.size
        val enabledCount: Int
            get() = builtInGroups.sumOf { g -> g.second.count { it.enabled } } + customCheats.count { it.enabled }
    }

    fun loadCheatDeck(rom: UserRomEntry): RomCheatDeck {
        val savedStates = userDb.getCheatEnabledMap(rom.romId)
        val rawGroups = catalog.findCheatGroupsForRom(rom.serial, rom.baseSerial, rom.englishTitle)

        val extGroups = externalPacks
            ?.findExternalCheats(rom.pmGameId, rom.pmVersionId, rom.crc32, rom.serial, rom.baseSerial)
            .orEmpty()
            .map { grp ->
                val items = grp.items.map { item ->
                    val key = "pm_${item.id}"
                    CheatToggleItem(
                        key = key,
                        groupTitle = grp.title,
                        desc = item.desc,
                        code = item.code,
                        cheatType = item.cheatType,
                        isMaster = item.isMaster,
                        enabled = savedStates[key] ?: false
                    )
                }
                "[外置中文库] ${grp.title}" to items
            }

        val builtIn = rawGroups.map { grp ->
            val items = grp.items.map { item ->
                val key = "cat_${item.id}"
                CheatToggleItem(
                    key = key,
                    groupTitle = grp.fileTitle,
                    desc = item.desc,
                    code = item.code,
                    cheatType = item.cheatType,
                    isMaster = item.isMaster,
                    enabled = savedStates[key] ?: false
                )
            }
            grp.fileTitle to items
        }

        val custom = userDb.getCustomCheats(rom.romId).map { c ->
            CheatToggleItem(
                key = "custom_${c.id}",
                groupTitle = "自定义金手指",
                desc = c.desc,
                code = c.code,
                cheatType = "CUSTOM",
                isMaster = CheatFormatConverter.isMasterDescription(c.desc),
                enabled = c.enabled,
                customId = c.id
            )
        }

        return RomCheatDeck(builtInGroups = extGroups + builtIn, customCheats = custom)
    }

    fun setCheatEnabled(romId: String, item: CheatToggleItem, enabled: Boolean) {
        if (item.customId != null) {
            userDb.setCustomCheatEnabled(item.customId, enabled)
        } else {
            userDb.setCheatEnabled(romId, item.key, enabled)
        }
    }

    fun addManualCheat(romId: String, desc: String, rawCode: String): Boolean {
        val norm = CheatFormatConverter.normalizeForLibretro(rawCode)
        if (norm.isEmpty()) return false
        userDb.addCustomCheat(romId, desc.ifBlank { "自定义修改" }, norm, true)
        return true
    }

    fun importChtContent(romId: String, chtText: String): Int {
        val parsed = CheatFormatConverter.parseChtText(chtText)
        for (p in parsed) {
            userDb.addCustomCheat(romId, p.desc, p.code, p.enabledByDefault)
        }
        return parsed.size
    }

    fun deleteCustomCheat(customId: Long) {
        userDb.deleteCustomCheat(customId)
    }

    /**
     * 向已运行的 Libretro 核心注入当前所有启用的金手指（自动带 Master Code），
     * 返回实际生效的金手指数量。
     */
    fun applyActiveCheatsToEngine(rom: UserRomEntry, autoApplyEnabled: Boolean): Int {
        if (!autoApplyEnabled) {
            NativeEngine.nativeApplyCheats(emptyArray())
            return 0
        }
        val deck = loadCheatDeck(rom)
        val groupLists = deck.builtInGroups.map { it.second }
        val customEnabled = deck.customCheats.filter { it.enabled }.map { it.code }
        val activeCodes = CheatFormatConverter.buildActiveCodesWithMaster(groupLists, customEnabled)
        NativeEngine.nativeApplyCheats(activeCodes.toTypedArray())
        return activeCodes.size
    }
}
