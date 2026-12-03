package com.gbastudio.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.util.JsonReader
import com.gbastudio.app.cheats.CheatFormatConverter
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.net.URLDecoder
import java.util.zip.ZipInputStream

data class PmCatalogMatch(
    val gameId: Int,
    val versionId: Int,
    val preferredRegion: String,
    val displayNameZh: String,
    val displayNameEn: String,
    val summaryZh: String,
    val summaryEn: String,
    val seriesNameZh: String,
    val publisherName: String,
    val developerName: String,
    val genreName: String,
    val releaseYear: String,
    val shellFrontHex: String,
    val shellBackHex: String,
    val shellMaterial: String
)

data class PmCheatGroup(
    val title: String,
    val items: List<CatalogCheatItem>
)

data class PmImportSummary(
    val importedCatalog: Boolean = false,
    val importedCheats: Boolean = false,
    val catalogGamesCount: Int = 0,
    val cheatsCount: Int = 0
)

/**
 * 兼容挂载用户本地导入的 Pocket Museum 数据库与元数据桥接文件（仅存于私有目录，绝不随 APK 分发第三方版权内容）：
 * - ext_packs/pm_catalog.sqlite
 * - ext_packs/pm_cheats.sqlite
 * - ext_packs/pm_manifest_bridge.tsv（仅挂载图片包而未导入 catalog.sqlite 时的标题->gameId 索引）
 */
class PocketMuseumDbBridge(private val context: Context) {
    private val packDir = File(context.filesDir, "ext_packs").apply { mkdirs() }
    private val catalogFile = File(packDir, "pm_catalog.sqlite")
    private val cheatsFile = File(packDir, "pm_cheats.sqlite")
    private val bridgeFile = File(packDir, "pm_manifest_bridge.tsv")

    private var catalogDb: SQLiteDatabase? = null
    private var cheatsDb: SQLiteDatabase? = null
    private var manifestBridgeMap: Map<String, Pair<Int, String>> = emptyMap()

    @Volatile var catalogGamesCount: Int = 0
        private set
    @Volatile var catalogVersionsCount: Int = 0
        private set
    @Volatile var cheatsCount: Int = 0
        private set
    @Volatile var bridgeEntriesCount: Int = 0
        private set

    init {
        reopenDatabases()
    }

    @Synchronized
    fun reopenDatabases() {
        runCatching { catalogDb?.close() }
        runCatching { cheatsDb?.close() }
        catalogDb = null
        cheatsDb = null
        catalogGamesCount = 0
        catalogVersionsCount = 0
        cheatsCount = 0

        if (catalogFile.exists() && catalogFile.length() > 4096) {
            runCatching {
                val db = SQLiteDatabase.openDatabase(catalogFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
                db.rawQuery("SELECT COUNT(*) FROM game", null).use { c ->
                    if (c.moveToFirst()) catalogGamesCount = c.getInt(0)
                }
                db.rawQuery("SELECT COUNT(*) FROM game_version", null).use { c ->
                    if (c.moveToFirst()) catalogVersionsCount = c.getInt(0)
                }
                catalogDb = db
            }.onFailure {
                catalogFile.delete()
            }
        }

        if (cheatsFile.exists() && cheatsFile.length() > 4096) {
            runCatching {
                val db = SQLiteDatabase.openDatabase(cheatsFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
                db.rawQuery("SELECT COUNT(*) FROM catalog_cheat", null).use { c ->
                    if (c.moveToFirst()) cheatsCount = c.getInt(0)
                }
                cheatsDb = db
            }.onFailure {
                cheatsFile.delete()
            }
        }

        loadBridgeFile()
    }

    fun hasCatalog(): Boolean = catalogDb != null
    fun hasCheats(): Boolean = cheatsDb != null
    fun hasManifestBridge(): Boolean = manifestBridgeMap.isNotEmpty()

    @Synchronized
    fun importFromUri(uri: Uri, fileNameHint: String): PmImportSummary {
        val lower = fileNameHint.lowercase()
        var gotCat = false
        var gotCheats = false

        when {
            lower.endsWith(".apk") || lower.endsWith(".zip") -> {
                val seekUsed = runCatching {
                    openSeekableZip(uri)?.use { zip ->
                        val catEntry = listOf("assets/catalog.sqlite", "catalog.sqlite").firstOrNull { zip.contains(it) }
                        val cheatEntry = listOf("assets/cheats.sqlite", "cheats.sqlite").firstOrNull { zip.contains(it) }
                        if (catEntry != null) {
                            gotCat = zip.extractEntryToFile(catEntry, catalogFile) && verifySqliteTable(catalogFile, "game")
                        }
                        if (cheatEntry != null) {
                            gotCheats = zip.extractEntryToFile(cheatEntry, cheatsFile) && verifySqliteTable(cheatsFile, "catalog_cheat")
                        }
                        true
                    } ?: false
                }.getOrDefault(false)

                if (!seekUsed || (!gotCat && !gotCheats)) {
                    openInputStreamCompat(uri)?.use { stream ->
                        ZipInputStream(stream).use { zis ->
                            while (true) {
                                val ze = zis.nextEntry ?: break
                                val n = ze.name
                                when {
                                    n == "assets/catalog.sqlite" || n == "catalog.sqlite" -> {
                                        copyStreamToFileAtomic(zis, catalogFile)
                                        gotCat = verifySqliteTable(catalogFile, "game")
                                    }
                                    n == "assets/cheats.sqlite" || n == "cheats.sqlite" -> {
                                        copyStreamToFileAtomic(zis, cheatsFile)
                                        gotCheats = verifySqliteTable(cheatsFile, "catalog_cheat")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            lower.endsWith(".sqlite") || lower.endsWith(".db") -> {
                val tmp = File(packDir, "probe_import.sqlite")
                openInputStreamCompat(uri)?.use { inp ->
                    copyStreamToFileAtomic(inp, tmp)
                }
                when {
                    verifySqliteTable(tmp, "catalog_cheat") -> {
                        if (cheatsFile.exists()) cheatsFile.delete()
                        gotCheats = tmp.renameTo(cheatsFile)
                    }
                    verifySqliteTable(tmp, "game") && verifySqliteTable(tmp, "game_version") -> {
                        if (catalogFile.exists()) catalogFile.delete()
                        gotCat = tmp.renameTo(catalogFile)
                    }
                    else -> tmp.delete()
                }
            }
        }

        reopenDatabases()
        return PmImportSummary(
            importedCatalog = gotCat,
            importedCheats = gotCheats,
            catalogGamesCount = catalogGamesCount,
            cheatsCount = cheatsCount
        )
    }

    /**
     * When images-data*.zip is mounted without catalog.sqlite, stream-parse its manifest.json
     * to index libretro-thumbnails game titles -> (gameId, region).
     */
    @Synchronized
    fun buildBridgeFromManifestJson(manifestBytes: ByteArray): Int {
        val map = LinkedHashMap<String, Pair<Int, String>>(2048)
        runCatching {
            JsonReader(InputStreamReader(ByteArrayInputStream(manifestBytes), Charsets.UTF_8)).use { reader ->
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "sets" -> {
                            reader.beginArray()
                            while (reader.hasNext()) {
                                var gid = 0
                                var region = ""
                                var matchedNorm = ""
                                reader.beginObject()
                                while (reader.hasNext()) {
                                    when (reader.nextName()) {
                                        "game_id" -> gid = reader.nextInt()
                                        "region" -> region = reader.nextString()
                                        "files" -> {
                                            reader.beginArray()
                                            while (reader.hasNext()) {
                                                reader.beginObject()
                                                var src = ""
                                                var prov = ""
                                                while (reader.hasNext()) {
                                                    when (reader.nextName()) {
                                                        "source" -> src = reader.nextString()
                                                        "provenance" -> prov = reader.nextString()
                                                        else -> reader.skipValue()
                                                    }
                                                }
                                                reader.endObject()
                                                if (src == "libretro-thumbnails" && matchedNorm.isEmpty() && prov.isNotEmpty()) {
                                                    matchedNorm = extractLibretroNormTitle(prov)
                                                }
                                            }
                                            reader.endArray()
                                        }
                                        else -> reader.skipValue()
                                    }
                                }
                                reader.endObject()
                                if (gid > 0 && matchedNorm.isNotEmpty()) {
                                    // Prefer us > jp > eu > wor when multiple sets map to same normalized title
                                    val prev = map[matchedNorm]
                                    if (prev == null || regionRank(region) < regionRank(prev.second)) {
                                        map[matchedNorm] = gid to region
                                    }
                                }
                            }
                            reader.endArray()
                        }
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
            }
        }

        if (map.isNotEmpty()) {
            val tmp = File(packDir, "pm_manifest_bridge.tsv.tmp")
            tmp.bufferedWriter(Charsets.UTF_8).use { w ->
                for ((norm, pair) in map) {
                    w.write("$norm\t${pair.first}\t${pair.second}\n")
                }
            }
            if (bridgeFile.exists()) bridgeFile.delete()
            tmp.renameTo(bridgeFile)
            manifestBridgeMap = map
            bridgeEntriesCount = map.size
        }
        return map.size
    }

    @Synchronized
    fun clearAll() {
        runCatching { catalogDb?.close() }
        runCatching { cheatsDb?.close() }
        catalogDb = null
        cheatsDb = null
        catalogFile.delete()
        cheatsFile.delete()
        bridgeFile.delete()
        manifestBridgeMap = emptyMap()
        catalogGamesCount = 0
        catalogVersionsCount = 0
        cheatsCount = 0
        bridgeEntriesCount = 0
    }

    fun resolveGame(
        crc32Hex: String,
        serial: String,
        baseSerial: String,
        englishTitle: String,
        fileNameStem: String
    ): PmCatalogMatch? {
        val db = catalogDb
        if (db != null) {
            resolveFromCatalogDb(db, crc32Hex, serial, baseSerial, englishTitle, fileNameStem)?.let { return it }
        }

        // Manifest bridge fallback (works when user mounted images-data*.zip without importing APK)
        if (manifestBridgeMap.isNotEmpty()) {
            val candidates = listOf(englishTitle, fileNameStem)
                .map { RomMatcher.normalizeTitle(it) }
                .filter { it.isNotEmpty() }
            for (cand in candidates) {
                val hit = manifestBridgeMap[cand]
                if (hit != null) {
                    return PmCatalogMatch(
                        gameId = hit.first,
                        versionId = 0,
                        preferredRegion = hit.second,
                        displayNameZh = "",
                        displayNameEn = "",
                        summaryZh = "",
                        summaryEn = "",
                        seriesNameZh = "",
                        publisherName = "",
                        developerName = "",
                        genreName = "",
                        releaseYear = "",
                        shellFrontHex = "",
                        shellBackHex = "",
                        shellMaterial = ""
                    )
                }
            }
        }
        return null
    }

    fun findExternalCheats(
        pmGameId: Int,
        pmVersionId: Int,
        crc32Hex: String,
        serial: String,
        baseSerial: String
    ): List<PmCheatGroup> {
        val cdb = cheatsDb ?: return emptyList()

        val candidateVersionIds = LinkedHashSet<Int>()
        if (pmVersionId > 0) candidateVersionIds.add(pmVersionId)

        val catDb = catalogDb
        var effectiveGameId = pmGameId
        if (catDb != null) {
            val crcLong = crc32Hex.trim().toLongOrNull(16)
            if (crcLong != null) {
                runCatching {
                    catDb.rawQuery(
                        "SELECT version_id, game_id FROM game_version WHERE crc32 = ? LIMIT 4",
                        arrayOf(crcLong.toString())
                    ).use { c ->
                        while (c.moveToNext()) {
                            candidateVersionIds.add(c.getInt(0))
                            if (effectiveGameId <= 0) effectiveGameId = c.getInt(1)
                        }
                    }
                }
            }
            if (effectiveGameId <= 0) {
                val codes = listOf(serial, baseSerial).map { it.trim().uppercase() }.filter { it.length == 4 }.distinct()
                for (code in codes) {
                    runCatching {
                        catDb.rawQuery("SELECT game_id FROM game_code WHERE code = ? LIMIT 1", arrayOf(code)).use { c ->
                            if (c.moveToFirst()) effectiveGameId = c.getInt(0)
                        }
                    }
                    if (effectiveGameId > 0) break
                }
            }
            if (effectiveGameId > 0) {
                runCatching {
                    catDb.rawQuery(
                        "SELECT version_id FROM game_version WHERE game_id = ? ORDER BY CASE region WHEN 'cn' THEN 0 WHEN 'tw' THEN 1 WHEN 'us' THEN 2 WHEN 'jp' THEN 3 WHEN 'eu' THEN 4 ELSE 5 END LIMIT 8",
                        arrayOf(effectiveGameId.toString())
                    ).use { c ->
                        while (c.moveToNext()) candidateVersionIds.add(c.getInt(0))
                    }
                }
            }
        }

        if (candidateVersionIds.isEmpty()) return emptyList()

        // Try exact / prioritized version_ids until we get populated cheats
        for (vid in candidateVersionIds) {
            val groups = queryCheatsForVersion(cdb, vid)
            if (groups.isNotEmpty()) return groups
        }
        return emptyList()
    }

    private fun queryCheatsForVersion(cdb: SQLiteDatabase, versionId: Int): List<PmCheatGroup> {
        val groupTitles = LinkedHashMap<Long, String>()
        runCatching {
            cdb.rawQuery(
                "SELECT group_id, COALESCE(NULLIF(title_zh,''), NULLIF(title_original,''), '中文金手指') FROM cheat_group WHERE version_id = ? ORDER BY sort_order ASC, group_id ASC",
                arrayOf(versionId.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    groupTitles[c.getLong(0)] = c.getString(1) ?: "中文金手指"
                }
            }
        }

        val grouped = LinkedHashMap<Long, MutableList<CatalogCheatItem>>()
        runCatching {
            cdb.rawQuery(
                "SELECT cheat_id, group_id, COALESCE(NULLIF(description_zh,''), NULLIF(description_original,''), '未命名金手指'), codebreaker FROM catalog_cheat WHERE version_id = ? ORDER BY sort_order ASC, cheat_id ASC LIMIT 400",
                arrayOf(versionId.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    val cid = c.getLong(0)
                    val gid = c.getLong(1)
                    val desc = c.getString(2) ?: continue
                    val rawCode = c.getString(3) ?: continue
                    val normCode = CheatFormatConverter.normalizeForLibretro(rawCode)
                    if (normCode.isEmpty()) continue
                    val isMaster = CheatFormatConverter.isMasterDescription(desc)
                    grouped.getOrPut(gid) { mutableListOf() }.add(
                        CatalogCheatItem(
                            id = cid,
                            groupId = gid,
                            desc = desc,
                            code = normCode,
                            cheatType = "CB",
                            isMaster = isMaster
                        )
                    )
                }
            }
        }

        if (grouped.isEmpty()) return emptyList()
        return grouped.entries.map { (gid, list) ->
            val title = groupTitles[gid]?.takeIf { it.isNotBlank() } ?: "Pocket Museum 中文金手指"
            PmCheatGroup(title = title, items = list)
        }
    }

    private fun resolveFromCatalogDb(
        db: SQLiteDatabase,
        crc32Hex: String,
        serial: String,
        baseSerial: String,
        englishTitle: String,
        fileNameStem: String
    ): PmCatalogMatch? {
        var gameId = 0
        var versionId = 0
        var versionRegion = ""

        // 1. Exact unsigned CRC32 match in game_version
        val crcLong = crc32Hex.trim().toLongOrNull(16)
        if (crcLong != null) {
            runCatching {
                db.rawQuery(
                    "SELECT version_id, game_id, COALESCE(region,'') FROM game_version WHERE crc32 = ? LIMIT 1",
                    arrayOf(crcLong.toString())
                ).use { c ->
                    if (c.moveToFirst()) {
                        versionId = c.getInt(0)
                        gameId = c.getInt(1)
                        versionRegion = c.getString(2).orEmpty()
                    }
                }
            }
        }

        // 2. 4-char Game Code lookup via game_code -> best game_version
        if (gameId <= 0) {
            val codes = listOf(serial, baseSerial).map { it.trim().uppercase() }.filter { it.length == 4 }.distinct()
            for (code in codes) {
                runCatching {
                    db.rawQuery(
                        "SELECT game_id FROM game_code WHERE code = ? LIMIT 1",
                        arrayOf(code)
                    ).use { c ->
                        if (c.moveToFirst()) gameId = c.getInt(0)
                    }
                }
                if (gameId > 0) {
                    runCatching {
                        db.rawQuery(
                            "SELECT version_id, COALESCE(region,'') FROM game_version WHERE game_id = ? AND UPPER(COALESCE(game_code,'')) = ? LIMIT 1",
                            arrayOf(gameId.toString(), code)
                        ).use { c ->
                            if (c.moveToFirst()) {
                                versionId = c.getInt(0)
                                versionRegion = c.getString(1).orEmpty()
                            }
                        }
                    }
                    break
                }
            }
        }

        // 3. Alias normalized_key lookup
        if (gameId <= 0) {
            val rawCandidates = listOf(englishTitle, fileNameStem).filter { it.isNotBlank() }
            val normKeys = LinkedHashSet<String>()
            for (raw in rawCandidates) {
                val n1 = RomMatcher.normalizeTitle(raw)
                if (n1.isNotEmpty()) {
                    normKeys.add(n1.replace(" ", ""))
                    normKeys.add(n1)
                }
                val lowerTrim = raw.lowercase().replace(Regex("[\\s\\p{Punct}]+"), "")
                if (lowerTrim.isNotEmpty()) normKeys.add(lowerTrim)
            }
            for (nk in normKeys) {
                runCatching {
                    db.rawQuery(
                        "SELECT game_id FROM alias WHERE normalized_key = ? ORDER BY exact_match DESC, preferred DESC LIMIT 1",
                        arrayOf(nk)
                    ).use { c ->
                        if (c.moveToFirst()) gameId = c.getInt(0)
                    }
                }
                if (gameId > 0) break
            }
        }

        if (gameId <= 0) return null

        // Fetch full game row
        var displayNameZh = ""
        var displayNameEn = ""
        var summaryZh = ""
        var summaryEn = ""
        var seriesId = 0
        var publisherId = 0
        var primaryGenreId = 0
        var releaseYear = ""
        var preferredRegion = versionRegion

        runCatching {
            db.rawQuery(
                """
                SELECT COALESCE(display_name_zh, display_name, ''),
                       COALESCE(display_name_en, original_name, ''),
                       COALESCE(summary_zh, summary, ''),
                       COALESCE(summary_en, ''),
                       COALESCE(series_id, 0),
                       COALESCE(publisher_id, 0),
                       COALESCE(primary_genre_id, 0),
                       COALESCE(release_year, ''),
                       COALESCE(preferred_region, '')
                FROM game WHERE game_id = ? LIMIT 1
                """.trimIndent(),
                arrayOf(gameId.toString())
            ).use { c ->
                if (c.moveToFirst()) {
                    displayNameZh = c.getString(0).orEmpty()
                    displayNameEn = c.getString(1).orEmpty()
                    summaryZh = c.getString(2).orEmpty()
                    summaryEn = c.getString(3).orEmpty()
                    seriesId = c.getInt(4)
                    publisherId = c.getInt(5)
                    primaryGenreId = c.getInt(6)
                    releaseYear = c.getString(7).orEmpty()
                    if (preferredRegion.isBlank()) preferredRegion = c.getString(8).orEmpty()
                }
            }
        }

        if (versionId <= 0) {
            runCatching {
                db.rawQuery(
                    "SELECT version_id, COALESCE(region,'') FROM game_version WHERE game_id = ? ORDER BY CASE WHEN region = ? THEN 0 ELSE 1 END LIMIT 1",
                    arrayOf(gameId.toString(), preferredRegion)
                ).use { c ->
                    if (c.moveToFirst()) {
                        versionId = c.getInt(0)
                        if (preferredRegion.isBlank()) preferredRegion = c.getString(1).orEmpty()
                    }
                }
            }
        }

        val seriesNameZh = if (seriesId > 0) {
            querySingleString(db, "SELECT COALESCE(NULLIF(name_zh,''), name_original, '') FROM series WHERE series_id = ? LIMIT 1", seriesId.toString())
        } else ""

        val publisherName = if (publisherId > 0) {
            querySingleString(db, "SELECT COALESCE(NULLIF(name_zh,''), name_original, '') FROM company WHERE company_id = ? LIMIT 1", publisherId.toString())
        } else ""

        val developerName = querySingleString(
            db,
            """
            SELECT COALESCE(NULLIF(c.name_zh,''), c.name_original, '')
            FROM game_developer gd JOIN company c ON c.company_id = gd.company_id
            WHERE gd.game_id = ? LIMIT 1
            """.trimIndent(),
            gameId.toString()
        )

        val genreName = if (primaryGenreId > 0) {
            querySingleString(db, "SELECT name FROM genre WHERE genre_id = ? LIMIT 1", primaryGenreId.toString())
        } else ""

        // Cartridge plastic shell styling (version override first, then shell_region)
        var shellFrontHex = ""
        var shellBackHex = ""
        var shellMaterial = ""

        if (versionId > 0) {
            runCatching {
                db.rawQuery(
                    "SELECT COALESCE(shell_front,''), COALESCE(shell_back,''), COALESCE(shell_material,'') FROM shell_version WHERE version_id = ? LIMIT 1",
                    arrayOf(versionId.toString())
                ).use { c ->
                    if (c.moveToFirst()) {
                        shellFrontHex = c.getString(0).orEmpty()
                        shellBackHex = c.getString(1).orEmpty()
                        shellMaterial = c.getString(2).orEmpty()
                    }
                }
            }
        }
        if (shellFrontHex.isBlank()) {
            runCatching {
                db.rawQuery(
                    "SELECT COALESCE(shell_front,''), COALESCE(shell_back,''), COALESCE(shell_material,'') FROM shell_region WHERE game_id = ? ORDER BY CASE WHEN region = ? THEN 0 ELSE 1 END LIMIT 1",
                    arrayOf(gameId.toString(), preferredRegion)
                ).use { c ->
                    if (c.moveToFirst()) {
                        shellFrontHex = c.getString(0).orEmpty()
                        shellBackHex = c.getString(1).orEmpty()
                        shellMaterial = c.getString(2).orEmpty()
                    }
                }
            }
        }

        return PmCatalogMatch(
            gameId = gameId,
            versionId = versionId,
            preferredRegion = preferredRegion,
            displayNameZh = displayNameZh,
            displayNameEn = displayNameEn,
            summaryZh = summaryZh,
            summaryEn = summaryEn,
            seriesNameZh = seriesNameZh,
            publisherName = publisherName,
            developerName = developerName,
            genreName = genreName,
            releaseYear = releaseYear,
            shellFrontHex = shellFrontHex,
            shellBackHex = shellBackHex,
            shellMaterial = shellMaterial
        )
    }

    private fun querySingleString(db: SQLiteDatabase, sql: String, arg: String): String {
        return runCatching {
            db.rawQuery(sql, arrayOf(arg)).use { c ->
                if (c.moveToFirst()) c.getString(0).orEmpty() else ""
            }
        }.getOrDefault("")
    }

    private fun loadBridgeFile() {
        bridgeEntriesCount = 0
        manifestBridgeMap = emptyMap()
        if (!bridgeFile.exists()) return
        val map = LinkedHashMap<String, Pair<Int, String>>(2048)
        runCatching {
            bridgeFile.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { ln ->
                    val parts = ln.split('\t')
                    if (parts.size >= 3) {
                        val gid = parts[1].toIntOrNull()
                        if (gid != null && gid > 0) {
                            map[parts[0]] = gid to parts[2]
                        }
                    }
                }
            }
        }
        manifestBridgeMap = map
        bridgeEntriesCount = map.size
    }

    private fun extractLibretroNormTitle(provenance: String): String {
        val urlPart = provenance.substringAfter("http", "").substringBefore("，").substringBefore(",")
        if (urlPart.isBlank()) return ""
        val rawFile = urlPart.substringAfterLast('/').substringBeforeLast('.')
        val decoded = runCatching { URLDecoder.decode(rawFile, "UTF-8") }.getOrDefault(rawFile)
        return RomMatcher.normalizeTitle(decoded)
    }

    private fun regionRank(reg: String): Int = when (reg.lowercase()) {
        "us" -> 0
        "cn" -> 1
        "tw" -> 2
        "jp" -> 3
        "eu" -> 4
        "wor" -> 5
        else -> 6
    }

    private fun verifySqliteTable(file: File, requiredTable: String): Boolean {
        if (!file.exists() || file.length() < 4096) return false
        return runCatching {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name=?", arrayOf(requiredTable)).use { c ->
                    c.moveToFirst()
                }
            }
        }.getOrDefault(false)
    }

    private fun openSeekableZip(uri: Uri): SeekableZipIndex? {
        if (uri.scheme == "file") {
            val f = File(uri.path ?: return null)
            return if (f.exists() && f.canRead()) SeekableZipIndex.openFile(f) else null
        }
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
        val fis = FileInputStream(pfd.fileDescriptor)
        val owner = java.io.Closeable {
            runCatching { fis.close() }
            runCatching { pfd.close() }
        }
        return try {
            SeekableZipIndex(fis.channel, owner)
        } catch (t: Throwable) {
            owner.close()
            null
        }
    }

    private fun openInputStreamCompat(uri: Uri): InputStream? {
        if (uri.scheme == "file") {
            val f = File(uri.path ?: return null)
            return if (f.exists() && f.canRead()) FileInputStream(f) else null
        }
        return context.contentResolver.openInputStream(uri)
    }

    private fun copyStreamToFileAtomic(input: java.io.InputStream, dest: File) {
        dest.parentFile?.mkdirs()
        val tmp = File(dest.parentFile, "${dest.name}.tmp")
        FileOutputStream(tmp).use { fos ->
            val buf = ByteArray(65536)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                fos.write(buf, 0, n)
            }
        }
        if (dest.exists()) dest.delete()
        tmp.renameTo(dest)
    }
}
