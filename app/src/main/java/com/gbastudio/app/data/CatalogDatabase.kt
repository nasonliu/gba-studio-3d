package com.gbastudio.app.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.FileOutputStream

data class CatalogCheatGroup(
    val id: Long,
    val fileTitle: String,
    val serial: String,
    val items: List<CatalogCheatItem>
)

data class CatalogCheatItem(
    val id: Long,
    val groupId: Long,
    val desc: String,
    val code: String,
    val cheatType: String,
    val isMaster: Boolean
)

class CatalogDatabase(context: Context) : CatalogLookup {
    private val db: SQLiteDatabase

    init {
        val dbFile = File(context.filesDir, "gba_catalog.db")
        val markerFile = File(context.filesDir, "gba_catalog.ver")
        val assetMeta = "1_${context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode}"

        if (!dbFile.exists() || !markerFile.exists() || markerFile.readText() != assetMeta) {
            context.assets.open("db/gba_catalog.db").use { input ->
                FileOutputStream(dbFile).use { output ->
                    input.copyTo(output, 65536)
                }
            }
            markerFile.writeText(assetMeta)
        }
        db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
    }

    override fun findGameByCrc(crc32: String): CatalogGameRecord? {
        db.rawQuery(
            "SELECT id,title,zh_title,norm_title,serial,crc32,region,language,developer,publisher,genre,release_year,cover_key,snap_key,is_hack,base_serial,description FROM games WHERE crc32 = ? LIMIT 1",
            arrayOf(crc32.uppercase())
        ).use { c ->
            return if (c.moveToFirst()) readGame(c) else null
        }
    }

    override fun findHackByCrc(crc32: String): CatalogHackRecord? {
        db.rawQuery(
            "SELECT id,title,zh_title,norm_title,crc32,base_rom_name,base_norm_title,base_serial,developer,genre,release_year,description FROM hacks WHERE crc32 = ? LIMIT 1",
            arrayOf(crc32.uppercase())
        ).use { c ->
            return if (c.moveToFirst()) readHack(c) else null
        }
    }

    override fun findBestGameBySerial(serial: String): CatalogGameRecord? {
        db.rawQuery(
            "SELECT id,title,zh_title,norm_title,serial,crc32,region,language,developer,publisher,genre,release_year,cover_key,snap_key,is_hack,base_serial,description FROM games WHERE serial = ? ORDER BY length(cover_key) DESC, length(zh_title) DESC LIMIT 1",
            arrayOf(serial.uppercase())
        ).use { c ->
            return if (c.moveToFirst()) readGame(c) else null
        }
    }

    override fun findBestGameByNormTitle(normTitle: String): CatalogGameRecord? {
        db.rawQuery(
            "SELECT id,title,zh_title,norm_title,serial,crc32,region,language,developer,publisher,genre,release_year,cover_key,snap_key,is_hack,base_serial,description FROM games WHERE norm_title = ? ORDER BY length(cover_key) DESC, CASE WHEN region LIKE '%USA%' THEN 0 ELSE 1 END LIMIT 1",
            arrayOf(normTitle)
        ).use { c ->
            if (c.moveToFirst()) return readGame(c)
        }
        db.rawQuery(
            "SELECT id,title,zh_title,norm_title,serial,crc32,region,language,developer,publisher,genre,release_year,cover_key,snap_key,is_hack,base_serial,description FROM games WHERE norm_title LIKE ? ORDER BY length(cover_key) DESC, length(norm_title) ASC LIMIT 1",
            arrayOf("%$normTitle%")
        ).use { c ->
            return if (c.moveToFirst()) readGame(c) else null
        }
    }

    override fun findHackByNormTitle(normTitle: String): CatalogHackRecord? {
        db.rawQuery(
            "SELECT id,title,zh_title,norm_title,crc32,base_rom_name,base_norm_title,base_serial,developer,genre,release_year,description FROM hacks WHERE norm_title = ? OR norm_title LIKE ? LIMIT 1",
            arrayOf(normTitle, "%$normTitle%")
        ).use { c ->
            return if (c.moveToFirst()) readHack(c) else null
        }
    }

    override fun findZhAlias(normTitle: String): String? {
        db.rawQuery("SELECT zh_title FROM zh_aliases WHERE norm_title = ? LIMIT 1", arrayOf(normTitle)).use { c ->
            return if (c.moveToFirst()) c.getString(0) else null
        }
    }

    fun findCheatGroupsForRom(serial: String, baseSerial: String, englishTitle: String): List<CatalogCheatGroup> {
        val groupIds = linkedMapOf<Long, Pair<String, String>>() // id -> (fileTitle, serial)

        val candidateSerials = listOf(serial, baseSerial).filter { it.length == 4 }.distinct()
        for (s in candidateSerials) {
            db.rawQuery("SELECT id, file_title, serial FROM cheat_groups WHERE serial = ?", arrayOf(s)).use { c ->
                while (c.moveToNext()) {
                    groupIds[c.getLong(0)] = c.getString(1) to c.getString(2)
                }
            }
        }

        val norm = RomMatcher.normalizeTitle(englishTitle)
        if (norm.isNotEmpty()) {
            db.rawQuery(
                "SELECT id, file_title, serial FROM cheat_groups WHERE norm_title = ? OR norm_title LIKE ?",
                arrayOf(norm, "$norm%")
            ).use { c ->
                while (c.moveToNext()) {
                    groupIds.putIfAbsent(c.getLong(0), c.getString(1) to c.getString(2))
                }
            }
        }

        if (groupIds.isEmpty()) return emptyList()

        return groupIds.entries.take(6).map { (gid, meta) ->
            val items = mutableListOf<CatalogCheatItem>()
            db.rawQuery(
                "SELECT id, group_id, desc, code, cheat_type, is_master FROM cheats WHERE group_id = ? ORDER BY is_master DESC, id ASC",
                arrayOf(gid.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    items.add(
                        CatalogCheatItem(
                            id = c.getLong(0),
                            groupId = c.getLong(1),
                            desc = c.getString(2),
                            code = c.getString(3),
                            cheatType = c.getString(4),
                            isMaster = c.getInt(5) == 1
                        )
                    )
                }
            }
            CatalogCheatGroup(id = gid, fileTitle = meta.first, serial = meta.second, items = items)
        }
    }

    private fun readGame(c: Cursor) = CatalogGameRecord(
        id = c.getLong(0),
        title = c.getString(1),
        zhTitle = c.getString(2),
        normTitle = c.getString(3),
        serial = c.getString(4),
        crc32 = c.getString(5),
        region = c.getString(6),
        language = c.getString(7),
        developer = c.getString(8),
        publisher = c.getString(9),
        genre = c.getString(10),
        releaseYear = c.getString(11),
        coverKey = c.getString(12),
        snapKey = c.getString(13),
        isHack = c.getInt(14) == 1,
        baseSerial = c.getString(15),
        description = c.getString(16)
    )

    private fun readHack(c: Cursor) = CatalogHackRecord(
        id = c.getLong(0),
        title = c.getString(1),
        zhTitle = c.getString(2),
        normTitle = c.getString(3),
        crc32 = c.getString(4),
        baseRomName = c.getString(5),
        baseNormTitle = c.getString(6),
        baseSerial = c.getString(7),
        developer = c.getString(8),
        genre = c.getString(9),
        releaseYear = c.getString(10),
        description = c.getString(11)
    )
}
