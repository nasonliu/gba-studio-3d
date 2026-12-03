package com.gbastudio.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class UserRomEntry(
    val romId: String,
    val fileName: String,
    val fileUri: String,
    val displayTitle: String,
    val englishTitle: String,
    val zhTitle: String,
    val serial: String,
    val baseSerial: String,
    val crc32: String,
    val region: String,
    val developer: String,
    val publisher: String,
    val genre: String,
    val releaseYear: String,
    val coverKey: String,
    val snapKey: String,
    val isHack: Boolean,
    val matchSource: String,
    val description: String,
    val videoUri: String,
    val patchUri: String,
    val isBuiltInCalibration: Boolean,
    val isFavorite: Boolean = false,
    val lastPlayedMs: Long = 0L,
    val playTimeSeconds: Long = 0L,
    val coreOverride: String? = null,
    val shaderOverride: Int? = null,
    val bezelOverride: Int? = null,
    val seriesName: String = "",
    val pmGameId: Int = 0,
    val pmVersionId: Int = 0,
    val pmRegion: String = "",
    val shellFrontHex: String = "",
    val shellBackHex: String = "",
    val shellMaterial: String = ""
)

class UserLibraryDatabase(context: Context) : SQLiteOpenHelper(context, "user_library.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE roms (
                rom_id TEXT PRIMARY KEY,
                file_name TEXT NOT NULL,
                file_uri TEXT NOT NULL,
                display_title TEXT NOT NULL,
                english_title TEXT NOT NULL,
                zh_title TEXT NOT NULL,
                serial TEXT NOT NULL,
                base_serial TEXT NOT NULL,
                crc32 TEXT NOT NULL,
                region TEXT NOT NULL,
                developer TEXT NOT NULL,
                publisher TEXT NOT NULL,
                genre TEXT NOT NULL,
                release_year TEXT NOT NULL,
                cover_key TEXT NOT NULL,
                snap_key TEXT NOT NULL,
                is_hack INTEGER NOT NULL DEFAULT 0,
                match_source TEXT NOT NULL,
                description TEXT NOT NULL,
                video_uri TEXT NOT NULL DEFAULT '',
                patch_uri TEXT NOT NULL DEFAULT '',
                is_calibration INTEGER NOT NULL DEFAULT 0,
                is_favorite INTEGER NOT NULL DEFAULT 0,
                last_played_ms INTEGER NOT NULL DEFAULT 0,
                play_time_sec INTEGER NOT NULL DEFAULT 0,
                core_override TEXT,
                shader_override INTEGER,
                bezel_override INTEGER,
                series_name TEXT NOT NULL DEFAULT '',
                pm_game_id INTEGER NOT NULL DEFAULT 0,
                pm_version_id INTEGER NOT NULL DEFAULT 0,
                pm_region TEXT NOT NULL DEFAULT '',
                shell_front_hex TEXT NOT NULL DEFAULT '',
                shell_back_hex TEXT NOT NULL DEFAULT '',
                shell_material TEXT NOT NULL DEFAULT ''
            )
        """)

        db.execSQL("""
            CREATE TABLE rom_cheat_states (
                rom_id TEXT NOT NULL,
                cheat_key TEXT NOT NULL,
                enabled INTEGER NOT NULL,
                PRIMARY KEY(rom_id, cheat_key)
            )
        """)

        db.execSQL("""
            CREATE TABLE custom_cheats (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                rom_id TEXT NOT NULL,
                desc TEXT NOT NULL,
                code TEXT NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 1
            )
        """)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        val existingCols = HashSet<String>()
        db.rawQuery("PRAGMA table_info(roms)", null).use { c ->
            val nameIdx = c.getColumnIndex("name")
            while (c.moveToNext()) {
                if (nameIdx >= 0) existingCols.add(c.getString(nameIdx))
            }
        }
        val migrations = listOf(
            "series_name" to "TEXT NOT NULL DEFAULT ''",
            "pm_game_id" to "INTEGER NOT NULL DEFAULT 0",
            "pm_version_id" to "INTEGER NOT NULL DEFAULT 0",
            "pm_region" to "TEXT NOT NULL DEFAULT ''",
            "shell_front_hex" to "TEXT NOT NULL DEFAULT ''",
            "shell_back_hex" to "TEXT NOT NULL DEFAULT ''",
            "shell_material" to "TEXT NOT NULL DEFAULT ''"
        )
        for ((col, ddl) in migrations) {
            if (!existingCols.contains(col)) {
                db.execSQL("ALTER TABLE roms ADD COLUMN $col $ddl")
            }
        }
    }

    fun replaceScannedRoms(scanned: List<UserRomEntry>) {
        val existingMeta = getAllRoms().associateBy { it.romId }
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("roms", null, null)
            for (r in scanned) {
                val prev = existingMeta[r.romId]
                val cv = ContentValues().apply {
                    put("rom_id", r.romId)
                    put("file_name", r.fileName)
                    put("file_uri", r.fileUri)
                    put("display_title", r.displayTitle)
                    put("english_title", r.englishTitle)
                    put("zh_title", r.zhTitle)
                    put("serial", r.serial)
                    put("base_serial", r.baseSerial)
                    put("crc32", r.crc32)
                    put("region", r.region)
                    put("developer", r.developer)
                    put("publisher", r.publisher)
                    put("genre", r.genre)
                    put("release_year", r.releaseYear)
                    put("cover_key", r.coverKey)
                    put("snap_key", r.snapKey)
                    put("is_hack", if (r.isHack) 1 else 0)
                    put("match_source", r.matchSource)
                    put("description", r.description)
                    put("video_uri", r.videoUri)
                    put("patch_uri", r.patchUri)
                    put("is_calibration", if (r.isBuiltInCalibration) 1 else 0)
                    put("is_favorite", if (prev?.isFavorite == true) 1 else 0)
                    put("last_played_ms", prev?.lastPlayedMs ?: 0L)
                    put("play_time_sec", prev?.playTimeSeconds ?: 0L)
                    put("core_override", prev?.coreOverride)
                    if (prev?.shaderOverride != null) put("shader_override", prev.shaderOverride)
                    if (prev?.bezelOverride != null) put("bezel_override", prev.bezelOverride)
                    put("series_name", r.seriesName)
                    put("pm_game_id", r.pmGameId)
                    put("pm_version_id", r.pmVersionId)
                    put("pm_region", r.pmRegion)
                    put("shell_front_hex", r.shellFrontHex)
                    put("shell_back_hex", r.shellBackHex)
                    put("shell_material", r.shellMaterial)
                }
                db.insert("roms", null, cv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getAllRoms(): List<UserRomEntry> {
        val list = mutableListOf<UserRomEntry>()
        readableDatabase.rawQuery(
            "SELECT * FROM roms ORDER BY is_calibration ASC, last_played_ms DESC, display_title ASC",
            null
        ).use { c ->
            while (c.moveToNext()) list.add(readRom(c))
        }
        return list
    }

    fun enrichRomsWithExternalPacks(packs: ExternalPackManager): Int {
        val current = getAllRoms()
        var enrichedCount = 0
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (r in current) {
                if (r.isBuiltInCalibration) continue
                val stem = r.fileName.substringBeforeLast('.')
                val pm = packs.resolveCatalogMatch(r.crc32, r.serial, r.baseSerial, r.englishTitle, stem)
                val nextSeries = SeriesCatalog.detectSeries(
                    pm?.displayNameZh?.takeIf { it.isNotBlank() } ?: r.displayTitle,
                    pm?.displayNameEn?.takeIf { it.isNotBlank() } ?: r.englishTitle,
                    pm?.seriesNameZh.orEmpty()
                )
                val cv = ContentValues().apply {
                    put("series_name", nextSeries)
                    put("pm_game_id", pm?.gameId ?: 0)
                    put("pm_version_id", pm?.versionId ?: 0)
                    put("pm_region", pm?.preferredRegion.orEmpty())
                    put("shell_front_hex", pm?.shellFrontHex.orEmpty())
                    put("shell_back_hex", pm?.shellBackHex.orEmpty())
                    put("shell_material", pm?.shellMaterial.orEmpty())
                    if (pm != null) {
                        if (!r.isHack && r.zhTitle.isBlank() && pm.displayNameZh.isNotBlank()) {
                            put("display_title", pm.displayNameZh)
                            put("zh_title", pm.displayNameZh)
                        }
                        if (pm.summaryZh.isNotBlank()) {
                            put("description", pm.summaryZh)
                        }
                        if (r.developer.isBlank() || r.developer == "Community / Homebrew") {
                            if (pm.developerName.isNotBlank()) put("developer", pm.developerName)
                        }
                        if (r.publisher.isBlank() && pm.publisherName.isNotBlank()) {
                            put("publisher", pm.publisherName)
                        }
                        if (r.releaseYear.isBlank() && pm.releaseYear.isNotBlank()) {
                            put("release_year", pm.releaseYear)
                        }
                    }
                }
                db.update("roms", cv, "rom_id = ?", arrayOf(r.romId))
                if (pm != null && pm.gameId > 0) enrichedCount++
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return enrichedCount
    }

    fun getRom(romId: String): UserRomEntry? {
        readableDatabase.rawQuery("SELECT * FROM roms WHERE rom_id = ? LIMIT 1", arrayOf(romId)).use { c ->
            return if (c.moveToFirst()) readRom(c) else null
        }
    }

    fun toggleFavorite(romId: String): Boolean {
        val curr = getRom(romId)?.isFavorite ?: false
        val next = !curr
        val cv = ContentValues().apply { put("is_favorite", if (next) 1 else 0) }
        writableDatabase.update("roms", cv, "rom_id = ?", arrayOf(romId))
        return next
    }

    fun setFavoriteForRomIds(romIds: Collection<String>, favorite: Boolean) {
        if (romIds.isEmpty()) return
        val db = writableDatabase
        val cv = ContentValues().apply { put("is_favorite", if (favorite) 1 else 0) }
        db.beginTransaction()
        try {
            for (id in romIds) {
                db.update("roms", cv, "rom_id = ?", arrayOf(id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun recordPlaySession(romId: String, addedSeconds: Long) {
        val prev = getRom(romId) ?: return
        val cv = ContentValues().apply {
            put("last_played_ms", System.currentTimeMillis())
            put("play_time_sec", prev.playTimeSeconds + addedSeconds)
        }
        writableDatabase.update("roms", cv, "rom_id = ?", arrayOf(romId))
    }

    fun updateOverrides(romId: String, core: String?, shaderId: Int?, bezelId: Int?, patchUri: String?) {
        val cv = ContentValues().apply {
            put("core_override", core)
            if (shaderId != null) put("shader_override", shaderId) else putNull("shader_override")
            if (bezelId != null) put("bezel_override", bezelId) else putNull("bezel_override")
            if (patchUri != null) put("patch_uri", patchUri)
        }
        writableDatabase.update("roms", cv, "rom_id = ?", arrayOf(romId))
    }

    fun getCheatEnabledMap(romId: String): Map<String, Boolean> {
        val map = mutableMapOf<String, Boolean>()
        readableDatabase.rawQuery(
            "SELECT cheat_key, enabled FROM rom_cheat_states WHERE rom_id = ?",
            arrayOf(romId)
        ).use { c ->
            while (c.moveToNext()) {
                map[c.getString(0)] = c.getInt(1) == 1
            }
        }
        return map
    }

    fun setCheatEnabled(romId: String, cheatKey: String, enabled: Boolean) {
        val cv = ContentValues().apply {
            put("rom_id", romId)
            put("cheat_key", cheatKey)
            put("enabled", if (enabled) 1 else 0)
        }
        writableDatabase.insertWithOnConflict("rom_cheat_states", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getCustomCheats(romId: String): List<CustomCheatRecord> {
        val list = mutableListOf<CustomCheatRecord>()
        readableDatabase.rawQuery(
            "SELECT id, rom_id, desc, code, enabled FROM custom_cheats WHERE rom_id = ? ORDER BY id DESC",
            arrayOf(romId)
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    CustomCheatRecord(
                        id = c.getLong(0),
                        romId = c.getString(1),
                        desc = c.getString(2),
                        code = c.getString(3),
                        enabled = c.getInt(4) == 1
                    )
                )
            }
        }
        return list
    }

    fun addCustomCheat(romId: String, desc: String, code: String, enabled: Boolean = true): Long {
        val cv = ContentValues().apply {
            put("rom_id", romId)
            put("desc", desc)
            put("code", code)
            put("enabled", if (enabled) 1 else 0)
        }
        return writableDatabase.insert("custom_cheats", null, cv)
    }

    fun setCustomCheatEnabled(id: Long, enabled: Boolean) {
        val cv = ContentValues().apply { put("enabled", if (enabled) 1 else 0) }
        writableDatabase.update("custom_cheats", cv, "id = ?", arrayOf(id.toString()))
    }

    fun deleteCustomCheat(id: Long) {
        writableDatabase.delete("custom_cheats", "id = ?", arrayOf(id.toString()))
    }

    private fun readRom(c: Cursor): UserRomEntry {
        val shaderIdx = c.getColumnIndexOrThrow("shader_override")
        val bezelIdx = c.getColumnIndexOrThrow("bezel_override")
        return UserRomEntry(
            romId = c.getString(c.getColumnIndexOrThrow("rom_id")),
            fileName = c.getString(c.getColumnIndexOrThrow("file_name")),
            fileUri = c.getString(c.getColumnIndexOrThrow("file_uri")),
            displayTitle = c.getString(c.getColumnIndexOrThrow("display_title")),
            englishTitle = c.getString(c.getColumnIndexOrThrow("english_title")),
            zhTitle = c.getString(c.getColumnIndexOrThrow("zh_title")),
            serial = c.getString(c.getColumnIndexOrThrow("serial")),
            baseSerial = c.getString(c.getColumnIndexOrThrow("base_serial")),
            crc32 = c.getString(c.getColumnIndexOrThrow("crc32")),
            region = c.getString(c.getColumnIndexOrThrow("region")),
            developer = c.getString(c.getColumnIndexOrThrow("developer")),
            publisher = c.getString(c.getColumnIndexOrThrow("publisher")),
            genre = c.getString(c.getColumnIndexOrThrow("genre")),
            releaseYear = c.getString(c.getColumnIndexOrThrow("release_year")),
            coverKey = c.getString(c.getColumnIndexOrThrow("cover_key")),
            snapKey = c.getString(c.getColumnIndexOrThrow("snap_key")),
            isHack = c.getInt(c.getColumnIndexOrThrow("is_hack")) == 1,
            matchSource = c.getString(c.getColumnIndexOrThrow("match_source")),
            description = c.getString(c.getColumnIndexOrThrow("description")),
            videoUri = c.getString(c.getColumnIndexOrThrow("video_uri")),
            patchUri = c.getString(c.getColumnIndexOrThrow("patch_uri")),
            isBuiltInCalibration = c.getInt(c.getColumnIndexOrThrow("is_calibration")) == 1,
            isFavorite = c.getInt(c.getColumnIndexOrThrow("is_favorite")) == 1,
            lastPlayedMs = c.getLong(c.getColumnIndexOrThrow("last_played_ms")),
            playTimeSeconds = c.getLong(c.getColumnIndexOrThrow("play_time_sec")),
            coreOverride = c.getString(c.getColumnIndexOrThrow("core_override")),
            shaderOverride = if (c.isNull(shaderIdx)) null else c.getInt(shaderIdx),
            bezelOverride = if (c.isNull(bezelIdx)) null else c.getInt(bezelIdx),
            seriesName = c.getColumnIndex("series_name").let { if (it >= 0) c.getString(it).orEmpty() else "" },
            pmGameId = c.getColumnIndex("pm_game_id").let { if (it >= 0) c.getInt(it) else 0 },
            pmVersionId = c.getColumnIndex("pm_version_id").let { if (it >= 0) c.getInt(it) else 0 },
            pmRegion = c.getColumnIndex("pm_region").let { if (it >= 0) c.getString(it).orEmpty() else "" },
            shellFrontHex = c.getColumnIndex("shell_front_hex").let { if (it >= 0) c.getString(it).orEmpty() else "" },
            shellBackHex = c.getColumnIndex("shell_back_hex").let { if (it >= 0) c.getString(it).orEmpty() else "" },
            shellMaterial = c.getColumnIndex("shell_material").let { if (it >= 0) c.getString(it).orEmpty() else "" }
        )
    }
}

data class CustomCheatRecord(
    val id: Long,
    val romId: String,
    val desc: String,
    val code: String,
    val enabled: Boolean
)
