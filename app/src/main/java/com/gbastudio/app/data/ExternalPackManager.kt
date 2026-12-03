package com.gbastudio.app.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class ExternalPackStatus(
    val imagesMounted: Boolean = false,
    val imageGamesCount: Int = 0,
    val imageFilesCount: Int = 0,
    val videoMounted: Boolean = false,
    val videoGamesCount: Int = 0,
    val catalogGamesCount: Int = 0,
    val cheatsCount: Int = 0,
    val bridgeGamesCount: Int = 0
)

data class PackMountSummary(
    val mountedImages: Boolean = false,
    val mountedVideo: Boolean = false,
    val importedCatalog: Boolean = false,
    val importedCheats: Boolean = false,
    val imagesGames: Int = 0,
    val videoGames: Int = 0,
    val catalogGames: Int = 0,
    val cheatsCount: Int = 0,
    val message: String = ""
)

/**
 * 统一挂载用户本地的 Pocket Museum 媒体与数据包：
 * - images-data*.zip（零复制随机寻址读取 20,000+ 张盒装正/背/脊/Logo/卡带贴纸 WebP）
 * - video-data*.zip（按需提取 240x160 实机视频短片至 <=24MB LRU 缓存）
 * - catalog.sqlite / cheats.sqlite（直接从用户选择的 APK 或独立 SQLite 导入）
 */
class ExternalPackManager(
    private val context: Context,
    private val prefs: AppPreferences
) {
    val dbBridge = PocketMuseumDbBridge(context)

    private var imagesZip: SeekableZipIndex? = null
    private var videoZip: SeekableZipIndex? = null

    // gameId -> region -> kind -> entryPath
    private var imageIndex: Map<Int, Map<String, Map<String, String>>> = emptyMap()
    // gameId -> entryPath
    private var videoIndex: Map<Int, String> = emptyMap()

    private val videoCacheDir = File(context.cacheDir, "pm_video_cache").apply { mkdirs() }
    private val videoCacheMaxBytes = 24L * 1024L * 1024L

    private val imagePathRegex = Regex("""^(\d+)/([^/]+)/([^/]+)\.webp$""", RegexOption.IGNORE_CASE)
    private val videoPathRegex = Regex("""^(\d+)/([^/]+)\.mp4$""", RegexOption.IGNORE_CASE)

    @Synchronized
    fun restorePersistedPacks() {
        prefs.pmImagesZipUri?.let { uriStr ->
            runCatching { openImagesZipInternal(Uri.parse(uriStr), buildBridgeIfNeeded = !dbBridge.hasCatalog() && !dbBridge.hasManifestBridge()) }
        }
        prefs.pmVideoZipUri?.let { uriStr ->
            runCatching { openVideoZipInternal(Uri.parse(uriStr)) }
        }
    }

    @Synchronized
    fun mountImagesZip(uri: Uri): Int {
        takePersistReadPermission(uri)
        val count = openImagesZipInternal(uri, buildBridgeIfNeeded = !dbBridge.hasCatalog())
        prefs.pmImagesZipUri = uri.toString()
        return count
    }

    @Synchronized
    fun mountVideoZip(uri: Uri): Int {
        takePersistReadPermission(uri)
        val count = openVideoZipInternal(uri)
        prefs.pmVideoZipUri = uri.toString()
        return count
    }

    @Synchronized
    fun importCatalogOrCheats(uri: Uri, nameHint: String): PmImportSummary {
        takePersistReadPermission(uri)
        return dbBridge.importFromUri(uri, nameHint)
    }

    @Synchronized
    fun autoMountFromFolder(treeUri: Uri): PackMountSummary {
        takePersistReadPermission(treeUri)
        val files = if (treeUri.scheme == "file") {
            val dir = File(treeUri.path ?: "")
            listLocalDirectoryFiles(dir)
        } else {
            listFolderFiles(treeUri)
        }
        return mountPackFileList(files)
    }

    @Synchronized
    fun autoMountFromDirectoryFile(dir: File): PackMountSummary {
        if (!dir.exists() || !dir.isDirectory || !dir.canRead()) {
            return PackMountSummary(message = "无法读取目录：${dir.absolutePath}")
        }
        return mountPackFileList(listLocalDirectoryFiles(dir))
    }

    /**
     * 一键扫描内部存储与 TF 卡常见 Download / Downloads / PocketMuseum 目录并自动挂载全部数据包。
     */
    @Synchronized
    fun autoDetectDownloadPacks(): PackMountSummary {
        val dirs = StorageAccessHelper.findCandidateDownloadFolders(context)
        if (dirs.isEmpty()) {
            return PackMountSummary(message = "未找到可读的 Download 目录，请先授予“所有文件访问权限”")
        }
        val combined = mutableListOf<Pair<String, Uri>>()
        for (d in dirs) {
            combined.addAll(listLocalDirectoryFiles(d))
        }
        return mountPackFileList(combined)
    }

    @Synchronized
    fun mountSingleExternalFile(uri: Uri, nameHint: String): PackMountSummary {
        return mountPackFileList(listOf(nameHint to uri))
    }

    @Synchronized
    fun mountMultiplePackFiles(items: List<Pair<String, Uri>>): PackMountSummary {
        return mountPackFileList(items)
    }

    private fun mountPackFileList(files: List<Pair<String, Uri>>): PackMountSummary {
        if (files.isEmpty()) {
            return PackMountSummary(message = "所选位置未发现可读文件（若选的是隐私受限目录，请开启全部文件权限）")
        }

        var mountedImg = false
        var mountedVid = false
        var gotCat = false
        var gotCheat = false

        val sorted = files.sortedBy { it.first.lowercase() }
        for ((name, uri) in sorted) {
            val lower = name.lowercase()
            when {
                lower.endsWith(".zip") && (lower.contains("image") || lower.contains("img")) -> {
                    if (runCatching { mountImagesZip(uri) > 0 }.getOrDefault(false)) mountedImg = true
                }
                lower.endsWith(".zip") && lower.contains("video") -> {
                    if (runCatching { mountVideoZip(uri) > 0 }.getOrDefault(false)) mountedVid = true
                }
                lower.endsWith(".apk") || lower.endsWith(".sqlite") || lower.endsWith(".db") -> {
                    val res = runCatching { importCatalogOrCheats(uri, name) }.getOrNull()
                    if (res?.importedCatalog == true) gotCat = true
                    if (res?.importedCheats == true) gotCheat = true
                }
            }
        }

        val st = statusSummary()
        val parts = buildList {
            if (st.imagesMounted) add("图包 ${st.imageGamesCount} 款")
            if (st.videoMounted) add("视频 ${st.videoGamesCount} 部")
            if (st.catalogGamesCount > 0) add("目录 ${st.catalogGamesCount} 款")
            if (st.cheatsCount > 0) add("中文金手指 ${st.cheatsCount} 条")
        }
        val msg = if (parts.isEmpty()) {
            "未识别到 Pocket Museum 数据包 (apk / sqlite / images-data*.zip / video-data*.zip)"
        } else {
            "已挂载：${parts.joinToString(" · ")}"
        }
        return PackMountSummary(
            mountedImages = mountedImg,
            mountedVideo = mountedVid,
            importedCatalog = gotCat,
            importedCheats = gotCheat,
            imagesGames = st.imageGamesCount,
            videoGames = st.videoGamesCount,
            catalogGames = st.catalogGamesCount,
            cheatsCount = st.cheatsCount,
            message = msg
        )
    }

    private fun listLocalDirectoryFiles(dir: File, maxDepth: Int = 2): List<Pair<String, Uri>> {
        val out = mutableListOf<Pair<String, Uri>>()
        fun walk(cur: File, depth: Int) {
            if (!cur.exists() || !cur.isDirectory || !cur.canRead()) return
            cur.listFiles()?.forEach { f ->
                val name = f.name
                if (name.startsWith(".")) return@forEach
                if (f.isDirectory) {
                    if (depth < maxDepth) walk(f, depth + 1)
                } else if (f.canRead()) {
                    out.add(name to Uri.fromFile(f))
                }
            }
        }
        walk(dir, 0)
        return out
    }

    @Synchronized
    fun clearAllExternalPacks() {
        runCatching { imagesZip?.close() }
        runCatching { videoZip?.close() }
        imagesZip = null
        videoZip = null
        imageIndex = emptyMap()
        videoIndex = emptyMap()
        prefs.pmImagesZipUri = null
        prefs.pmVideoZipUri = null
        dbBridge.clearAll()
        videoCacheDir.listFiles()?.forEach { it.delete() }
    }

    fun statusSummary(): ExternalPackStatus {
        val imgFileTotal = imageIndex.values.sumOf { regMap -> regMap.values.sumOf { it.size } }
        return ExternalPackStatus(
            imagesMounted = imagesZip != null && imageIndex.isNotEmpty(),
            imageGamesCount = imageIndex.size,
            imageFilesCount = imgFileTotal,
            videoMounted = videoZip != null && videoIndex.isNotEmpty(),
            videoGamesCount = videoIndex.size,
            catalogGamesCount = dbBridge.catalogGamesCount,
            cheatsCount = dbBridge.cheatsCount,
            bridgeGamesCount = dbBridge.bridgeEntriesCount
        )
    }

    fun resolveCatalogMatch(
        crc32Hex: String,
        serial: String,
        baseSerial: String,
        englishTitle: String,
        fileNameStem: String
    ): PmCatalogMatch? {
        return dbBridge.resolveGame(crc32Hex, serial, baseSerial, englishTitle, fileNameStem)
    }

    fun findExternalCheats(
        pmGameId: Int,
        pmVersionId: Int,
        crc32Hex: String,
        serial: String,
        baseSerial: String
    ): List<PmCheatGroup> {
        return dbBridge.findExternalCheats(pmGameId, pmVersionId, crc32Hex, serial, baseSerial)
    }

    fun hasExternalImagePack(): Boolean = imagesZip != null && imageIndex.isNotEmpty()
    fun hasExternalVideo(gameId: Int): Boolean = gameId > 0 && videoZip != null && videoIndex.containsKey(gameId)

    fun loadExternalBitmap(gameId: Int, preferredRegion: String, kind: String): Bitmap? {
        if (gameId <= 0) return null
        val zip = imagesZip ?: return null
        val regMap = imageIndex[gameId] ?: return null

        val regOrder = buildList {
            if (preferredRegion.isNotBlank()) add(preferredRegion.lowercase())
            add("cn"); add("tw"); add("us"); add("jp"); add("eu"); add("wor")
            addAll(regMap.keys)
        }.distinct()

        val kindOrder = when (kind) {
            "box-back" -> listOf("box-back", "box-back-zh", "box-back-en")
            else -> listOf(kind)
        }

        var chosenPath: String? = null
        outer@ for (reg in regOrder) {
            val kinds = regMap[reg] ?: continue
            for (k in kindOrder) {
                val p = kinds[k]
                if (p != null) {
                    chosenPath = p
                    break@outer
                }
            }
        }
        chosenPath ?: return null

        val bytes = runCatching { zip.readEntryBytes(chosenPath) }.getOrNull() ?: return null
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = if (kind == "logo") Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
        }
        return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) }.getOrNull()
    }

    fun resolveExternalVideoFileUri(gameId: Int): String? {
        if (gameId <= 0) return null
        val zip = videoZip ?: return null
        val entryPath = videoIndex[gameId] ?: return null

        val target = File(videoCacheDir, "${gameId}.mp4")
        if (target.exists() && target.length() > 1024L) {
            target.setLastModified(System.currentTimeMillis())
            return Uri.fromFile(target).toString()
        }

        pruneVideoCache(keepRoomBytes = 2 * 1024 * 1024)
        val ok = runCatching { zip.extractEntryToFile(entryPath, target) }.getOrDefault(false)
        return if (ok && target.exists() && target.length() > 0L) {
            Uri.fromFile(target).toString()
        } else {
            target.delete()
            null
        }
    }

    private fun openImagesZipInternal(uri: Uri, buildBridgeIfNeeded: Boolean): Int {
        val opened = openSeekableZipFromUri(uri)
        runCatching { imagesZip?.close() }
        imagesZip = opened

        val map = HashMap<Int, MutableMap<String, MutableMap<String, String>>>(2048)
        for (entryName in opened.allEntryNames()) {
            val m = imagePathRegex.matchEntire(entryName) ?: continue
            val gid = m.groupValues[1].toIntOrNull() ?: continue
            val region = m.groupValues[2].lowercase()
            val kind = m.groupValues[3].lowercase()
            map.getOrPut(gid) { LinkedHashMap() }
                .getOrPut(region) { HashMap() }[kind] = entryName
        }
        imageIndex = map

        if (buildBridgeIfNeeded && opened.contains("manifest.json")) {
            runCatching {
                opened.readEntryBytes("manifest.json")?.let { bytes ->
                    dbBridge.buildBridgeFromManifestJson(bytes)
                }
            }
        }
        return map.size
    }

    private fun openVideoZipInternal(uri: Uri): Int {
        val opened = openSeekableZipFromUri(uri)
        runCatching { videoZip?.close() }
        videoZip = opened

        val map = HashMap<Int, String>(1600)
        for (entryName in opened.allEntryNames()) {
            val m = videoPathRegex.matchEntire(entryName) ?: continue
            val gid = m.groupValues[1].toIntOrNull() ?: continue
            map.putIfAbsent(gid, entryName)
        }
        videoIndex = map
        return map.size
    }

    private fun openSeekableZipFromUri(uri: Uri): SeekableZipIndex {
        if (uri.scheme == "file") {
            val f = File(requireNotNull(uri.path))
            return SeekableZipIndex.openFile(f)
        }
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("无法打开文件句柄: $uri")
        val fis = FileInputStream(pfd.fileDescriptor)
        val owner = Closeable {
            runCatching { fis.close() }
            runCatching { pfd.close() }
        }
        return try {
            SeekableZipIndex(fis.channel, owner)
        } catch (t: Throwable) {
            owner.close()
            throw t
        }
    }

    private fun pruneVideoCache(keepRoomBytes: Long) {
        val files = videoCacheDir.listFiles()?.toList().orEmpty()
        var total = files.sumOf { it.length() }
        val limit = (videoCacheMaxBytes - keepRoomBytes).coerceAtLeast(4L * 1024L * 1024L)
        if (total <= limit) return
        val sorted = files.sortedBy { it.lastModified() }
        for (f in sorted) {
            val len = f.length()
            if (f.delete()) {
                total -= len
            }
            if (total <= limit) break
        }
    }

    private fun takePersistReadPermission(uri: Uri) {
        if (uri.scheme != "content") return
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    private fun listFolderFiles(treeUri: Uri): List<Pair<String, Uri>> {
        val out = mutableListOf<Pair<String, Uri>>()
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val queue = ArrayDeque<String>().apply { add(rootDocId) }
        val proj = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        var depth = 0
        while (queue.isNotEmpty() && depth < 3) {
            depth++
            val levelCount = queue.size
            repeat(levelCount) {
                val parentId = queue.removeFirst()
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
                runCatching {
                    context.contentResolver.query(childrenUri, proj, null, null, null)?.use { c ->
                        while (c.moveToNext()) {
                            val docId = c.getString(0) ?: continue
                            val name = c.getString(1) ?: continue
                            if (name.startsWith(".")) continue
                            val mime = c.getString(2).orEmpty()
                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                queue.add(docId)
                            } else {
                                out.add(name to DocumentsContract.buildDocumentUriUsingTree(treeUri, docId))
                            }
                        }
                    }
                }
            }
        }
        if (out.isEmpty()) {
            DocumentFile.fromTreeUri(context, treeUri)?.listFiles()?.forEach { child ->
                val name = child.name ?: return@forEach
                if (!child.isDirectory && !name.startsWith(".")) {
                    out.add(name to child.uri)
                }
            }
        }
        return out
    }
}
