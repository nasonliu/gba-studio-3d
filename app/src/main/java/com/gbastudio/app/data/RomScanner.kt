package com.gbastudio.app.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

data class ScannedRomResult(
    val entries: List<UserRomEntry>,
    val matchedVideoCount: Int
)

class RomScanner(
    private val context: Context,
    private val catalog: CatalogDatabase,
    private val externalPacks: ExternalPackManager? = null
) {
    private val resolver = context.contentResolver

    suspend fun scanDirectory(
        treeUri: Uri,
        videoFolderUri: Uri?,
        onProgress: (scanned: Int, currentName: String) -> Unit
    ): ScannedRomResult = withContext(Dispatchers.IO) {
        val romFiles = mutableListOf<DiscoveredDoc>()
        val videoFiles = mutableMapOf<String, Uri>() // lowercase stem -> uri
        val patchFiles = mutableMapOf<String, Uri>() // lowercase stem -> uri

        // Traverse primary ROM directory (supports both file:// direct TF/Download access and content:// SAF trees)
        if (treeUri.scheme == "file") {
            walkFileSystem(File(requireNotNull(treeUri.path)), romFiles, videoFiles, patchFiles)
        } else {
            traverseTree(treeUri, romFiles, videoFiles, patchFiles)
        }

        // Traverse optional dedicated video directory
        if (videoFolderUri != null && videoFolderUri != treeUri) {
            val dummyRoms = mutableListOf<DiscoveredDoc>()
            val dummyPatches = mutableMapOf<String, Uri>()
            if (videoFolderUri.scheme == "file") {
                walkFileSystem(File(requireNotNull(videoFolderUri.path)), dummyRoms, videoFiles, dummyPatches)
            } else {
                traverseTree(videoFolderUri, dummyRoms, videoFiles, dummyPatches)
            }
        }

        val results = mutableListOf<UserRomEntry>()
        var videoMatched = 0

        romFiles.forEachIndexed { idx, doc ->
            onProgress(idx + 1, doc.name)
            val stem = doc.name.substringBeforeLast('.')
            val stemLower = stem.lowercase()
            val normStem = RomMatcher.normalizeTitle(stem)

            val header = runCatching {
                openInputStreamCompat(doc.uri)?.use { stream ->
                    if (doc.name.endsWith(".zip", ignoreCase = true)) {
                        GbaHeaderParser.parseFromZipStream(stream)
                    } else {
                        GbaHeaderParser.parseFromGbaStream(stream)
                    }
                }
            }.getOrNull()

            val matched = RomMatcher.match(stem, header, catalog)
            val pmMatch = externalPacks?.resolveCatalogMatch(
                matched.crc32,
                matched.serial,
                matched.baseSerial,
                matched.englishTitle,
                stem
            )

            // Match local preview video by exact filename stem, normalized title, or 4-byte game code
            val videoUri = videoFiles[stemLower]
                ?: videoFiles[normStem]
                ?: matched.serial.takeIf { it.length == 4 }?.lowercase()?.let { videoFiles[it] }
                ?: matched.baseSerial.takeIf { it.length == 4 }?.lowercase()?.let { videoFiles[it] }

            val hasExtVideo = pmMatch != null && externalPacks?.hasExternalVideo(pmMatch.gameId) == true
            if (videoUri != null || hasExtVideo) videoMatched++

            val patchUri = patchFiles[stemLower]
            val finalZhTitle = when {
                matched.zhTitle.isNotBlank() -> matched.zhTitle
                pmMatch != null && pmMatch.displayNameZh.isNotBlank() -> pmMatch.displayNameZh
                else -> ""
            }
            val finalDisplayTitle = when {
                !matched.isHackOrTranslation && pmMatch != null && matched.zhTitle.isBlank() && pmMatch.displayNameZh.isNotBlank() ->
                    pmMatch.displayNameZh
                else -> matched.displayTitle
            }
            val finalEnglishTitle = matched.englishTitle.ifBlank { pmMatch?.displayNameEn.orEmpty() }
            val finalDesc = pmMatch?.summaryZh?.takeIf { it.isNotBlank() } ?: matched.description
            val finalDev = matched.developer.takeIf { it.isNotBlank() && it != "Community / Homebrew" }
                ?: pmMatch?.developerName?.ifBlank { null }
                ?: matched.developer
            val finalPub = matched.publisher.ifBlank { pmMatch?.publisherName.orEmpty() }
            val finalGenre = matched.genre.takeIf { it.isNotBlank() && it != "GBA ROM" }
                ?: pmMatch?.genreName?.ifBlank { null }
                ?: matched.genre
            val finalYear = matched.releaseYear.ifBlank { pmMatch?.releaseYear.orEmpty() }
            val finalSeries = SeriesCatalog.detectSeries(
                finalDisplayTitle,
                finalEnglishTitle,
                pmMatch?.seriesNameZh.orEmpty()
            )

            results.add(
                UserRomEntry(
                    romId = buildRomId(matched.crc32, doc.uri.toString()),
                    fileName = doc.name,
                    fileUri = doc.uri.toString(),
                    displayTitle = finalDisplayTitle,
                    englishTitle = finalEnglishTitle,
                    zhTitle = finalZhTitle,
                    serial = matched.serial,
                    baseSerial = matched.baseSerial,
                    crc32 = matched.crc32,
                    region = matched.region,
                    developer = finalDev,
                    publisher = finalPub,
                    genre = finalGenre,
                    releaseYear = finalYear,
                    coverKey = matched.coverKey,
                    snapKey = matched.snapKey,
                    isHack = matched.isHackOrTranslation,
                    matchSource = matched.matchSource,
                    description = finalDesc,
                    videoUri = videoUri?.toString().orEmpty(),
                    patchUri = patchUri?.toString().orEmpty(),
                    isBuiltInCalibration = false,
                    seriesName = finalSeries,
                    pmGameId = pmMatch?.gameId ?: 0,
                    pmVersionId = pmMatch?.versionId ?: 0,
                    pmRegion = pmMatch?.preferredRegion.orEmpty(),
                    shellFrontHex = pmMatch?.shellFrontHex.orEmpty(),
                    shellBackHex = pmMatch?.shellBackHex.orEmpty(),
                    shellMaterial = pmMatch?.shellMaterial.orEmpty()
                )
            )
        }

        // Always include built-in calibration card at the end for instant testing
        results.add(buildCalibrationEntry())

        ScannedRomResult(entries = results, matchedVideoCount = videoMatched)
    }

    fun buildCalibrationEntry(): UserRomEntry {
        return UserRomEntry(
            romId = "CALIBRATION_AGBS",
            fileName = "calibration_test.gba",
            fileUri = "asset://roms/calibration_test.gba",
            displayTitle = "GBA 点对点校准测试卡",
            englishTitle = "GBA Studio 3D Pixel Calibration Card",
            zhTitle = "GBA Studio 点对点校准测试卡",
            serial = "AGBS",
            baseSerial = "AGBS",
            crc32 = "0000AGBS",
            region = "内置测试卡",
            developer = "GBA Studio",
            publisher = "Open Source",
            genre = "工具 / 屏幕校准",
            releaseYear = "2026",
            coverKey = "",
            snapKey = "",
            isHack = false,
            matchSource = "内置开源测试卡",
            description = "内置 240×160 像素级校准卡：1px 红边零裁切检验、1px 棋盘格对比点对点与 LCD/CRT 滤镜，支持方向键、存读档、倒带及测试金手指。",
            videoUri = "",
            patchUri = "",
            isBuiltInCalibration = true
        )
    }

    /**
     * 将 SAF URI / .zip / 内置资产 ROM 与可选 IPS/UPS/BPS 补丁准备为本地原生可读文件路径。
     */
    fun preparePlayableRomFile(entry: UserRomEntry, customPatchUri: String? = null): File {
        val cacheDir = File(context.cacheDir, "active_roms").apply { mkdirs() }
        // Clean old temp ROMs except current
        cacheDir.listFiles()?.forEach { f ->
            if (!f.name.startsWith(entry.romId)) f.delete()
        }

        val targetGba = File(cacheDir, "${entry.romId}.gba")

        if (entry.isBuiltInCalibration) {
            context.assets.open("roms/calibration_test.gba").use { input ->
                FileOutputStream(targetGba).use { output -> input.copyTo(output) }
            }
            return targetGba
        }

        val uri = Uri.parse(entry.fileUri)
        var rawBytes = openInputStreamCompat(uri)?.use { stream ->
            if (entry.fileName.endsWith(".zip", ignoreCase = true)) {
                val zis = ZipInputStream(stream)
                var found: ByteArray? = null
                while (true) {
                    val ze = zis.nextEntry ?: break
                    if (!ze.isDirectory && (ze.name.endsWith(".gba", true) || ze.name.endsWith(".bin", true))) {
                        found = zis.readBytes()
                        break
                    }
                }
                found ?: throw IllegalStateException("ZIP 压缩包内未找到 .gba 文件")
            } else {
                stream.readBytes()
            }
        } ?: throw IllegalStateException("无法读取 ROM 文件：${entry.fileName}")

        val activePatchUri = customPatchUri?.takeIf { it.isNotBlank() } ?: entry.patchUri.takeIf { it.isNotBlank() }
        if (activePatchUri != null) {
            val patchBytes = openInputStreamCompat(Uri.parse(activePatchUri))?.use { it.readBytes() }
            if (patchBytes != null) {
                rawBytes = RomPatcher.applyPatch(rawBytes, patchBytes)
            }
        }

        targetGba.writeBytes(rawBytes)
        return targetGba
    }

    private data class DiscoveredDoc(val name: String, val uri: Uri)

    private fun traverseTree(
        treeUri: Uri,
        outRoms: MutableList<DiscoveredDoc>,
        outVideos: MutableMap<String, Uri>,
        outPatches: MutableMap<String, Uri>
    ) {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val queue = ArrayDeque<String>()
        queue.add(rootDocId)

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )

        while (queue.isNotEmpty()) {
            val parentId = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
            runCatching {
                resolver.query(childrenUri, projection, null, null, null)?.use { c ->
                    while (c.moveToNext()) {
                        val docId = c.getString(0) ?: continue
                        val name = c.getString(1) ?: continue
                        if (name.startsWith("._") || name.startsWith(".")) continue
                        val mime = c.getString(2) ?: ""
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            queue.add(docId)
                        } else {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            val lower = name.lowercase()
                            when {
                                lower.endsWith(".gba") || lower.endsWith(".zip") -> {
                                    outRoms.add(DiscoveredDoc(name, docUri))
                                }
                                lower.endsWith(".mp4") || lower.endsWith(".webm") || lower.endsWith(".mkv") -> {
                                    val stem = lower.substringBeforeLast('.')
                                    outVideos[stem] = docUri
                                    outVideos[RomMatcher.normalizeTitle(stem)] = docUri
                                }
                                lower.endsWith(".ips") || lower.endsWith(".ups") || lower.endsWith(".bps") -> {
                                    val stem = lower.substringBeforeLast('.')
                                    outPatches[stem] = docUri
                                }
                            }
                        }
                    }
                }
            }
        }

        // DocumentFile fallback if query returned nothing on exotic providers
        if (outRoms.isEmpty()) {
            DocumentFile.fromTreeUri(context, treeUri)?.let { root ->
                walkDocFile(root, outRoms, outVideos, outPatches)
            }
        }
    }

    private fun walkDocFile(
        dir: DocumentFile,
        outRoms: MutableList<DiscoveredDoc>,
        outVideos: MutableMap<String, Uri>,
        outPatches: MutableMap<String, Uri>
    ) {
        for (child in dir.listFiles()) {
            val name = child.name ?: continue
            if (name.startsWith(".")) continue
            if (child.isDirectory) {
                walkDocFile(child, outRoms, outVideos, outPatches)
            } else {
                val lower = name.lowercase()
                when {
                    lower.endsWith(".gba") || lower.endsWith(".zip") -> outRoms.add(DiscoveredDoc(name, child.uri))
                    lower.endsWith(".mp4") || lower.endsWith(".webm") -> {
                        val stem = lower.substringBeforeLast('.')
                        outVideos[stem] = child.uri
                        outVideos[RomMatcher.normalizeTitle(stem)] = child.uri
                    }
                    lower.endsWith(".ips") || lower.endsWith(".ups") || lower.endsWith(".bps") -> {
                        outPatches[lower.substringBeforeLast('.')] = child.uri
                    }
                }
            }
        }
    }

    private fun openInputStreamCompat(uri: Uri): InputStream? {
        if (uri.scheme == "file") {
            val f = File(uri.path ?: return null)
            return if (f.exists() && f.canRead()) FileInputStream(f) else null
        }
        return resolver.openInputStream(uri)
    }

    private fun walkFileSystem(
        dir: File,
        outRoms: MutableList<DiscoveredDoc>,
        outVideos: MutableMap<String, Uri>,
        outPatches: MutableMap<String, Uri>
    ) {
        if (!dir.exists() || !dir.isDirectory || !dir.canRead()) return
        dir.listFiles()?.forEach { child ->
            val name = child.name
            if (name.startsWith(".")) return@forEach
            if (child.isDirectory) {
                walkFileSystem(child, outRoms, outVideos, outPatches)
            } else if (child.canRead()) {
                val uri = Uri.fromFile(child)
                val lower = name.lowercase()
                when {
                    lower.endsWith(".gba") || lower.endsWith(".zip") -> {
                        outRoms.add(DiscoveredDoc(name, uri))
                    }
                    lower.endsWith(".mp4") || lower.endsWith(".webm") || lower.endsWith(".mkv") -> {
                        val stem = lower.substringBeforeLast('.')
                        outVideos[stem] = uri
                        outVideos[RomMatcher.normalizeTitle(stem)] = uri
                    }
                    lower.endsWith(".ips") || lower.endsWith(".ups") || lower.endsWith(".bps") -> {
                        outPatches[lower.substringBeforeLast('.')] = uri
                    }
                }
            }
        }
    }

    private fun buildRomId(crc: String, uriStr: String): String {
        val tail = uriStr.hashCode().toUInt().toString(16)
        return if (crc.isNotEmpty()) "${crc}_$tail" else "LOCAL_$tail"
    }
}
