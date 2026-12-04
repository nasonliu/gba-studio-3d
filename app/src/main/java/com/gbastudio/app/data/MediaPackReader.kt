package com.gbastudio.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

private data class PakEntry(val offset: Long, val size: Int)

data class RomArtworkBundle(
    val frontCover: Bitmap,
    val backCover: Bitmap,
    val spine: Bitmap,
    val cartLabel: Bitmap,
    val logo: Bitmap?,
    val snap: Bitmap?
)

/**
 * 读取 APK 内未压缩 ZIP_STORED 的 covers.pak 与 snaps.pak，实现毫秒级按 Key 随机读取 WebP 位图；
 * 若已挂载外置 Pocket Museum 图包（images-data*.zip），优先读取真实正/背/侧脊/卡带贴纸/透明 Logo，
 * 若缺失条目则自动通过 ProceduralArtGenerator 动态生成。
 */
class MediaPackReader(
    private val context: Context,
    cacheSizeKb: Int = 48 * 1024
) {
    private val coverIndex = HashMap<String, PakEntry>(2500)
    private val snapIndex = HashMap<String, PakEntry>(2500)
    private var coverPakFd: RandomAccessFile? = null
    private var snapPakFd: RandomAccessFile? = null
    private var coverStartOffset: Long = 0
    private var snapStartOffset: Long = 0
    @Volatile private var externalPacks: ExternalPackManager? = null

    private val bitmapCache = object : LruCache<String, Bitmap>(cacheSizeKb.coerceAtLeast(16 * 1024)) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private val bundleCache = LruCache<String, RomArtworkBundle>(24)

    init {
        runCatching { indexPak("media/covers.pak", coverIndex) { raf, off -> coverPakFd = raf; coverStartOffset = off } }
        runCatching { indexPak("media/snaps.pak", snapIndex) { raf, off -> snapPakFd = raf; snapStartOffset = off } }
    }

    private fun indexPak(
        assetPath: String,
        targetMap: MutableMap<String, PakEntry>,
        assignHandle: (RandomAccessFile, Long) -> Unit
    ) {
        val afd = context.assets.openFd(assetPath)
        val baseOffset = afd.startOffset
        val totalLen = afd.length
        afd.close()

        val apkPath = context.applicationInfo.sourceDir
        val raf = RandomAccessFile(apkPath, "r")
        val ch = raf.channel
        assignHandle(raf, baseOffset)

        // Locate End of Central Directory (EOCD) near end of the nested uncompressed .pak
        val tailSize = minOf(65560L, totalLen).toInt()
        val tailBuf = ByteBuffer.allocate(tailSize).order(ByteOrder.LITTLE_ENDIAN)
        ch.read(tailBuf, baseOffset + totalLen - tailSize)
        val arr = tailBuf.array()

        var eocdPos = -1
        for (i in tailSize - 22 downTo 0) {
            if (arr[i] == 0x50.toByte() && arr[i + 1] == 0x4B.toByte() &&
                arr[i + 2] == 0x05.toByte() && arr[i + 3] == 0x06.toByte()
            ) {
                eocdPos = i
                break
            }
        }
        if (eocdPos < 0) return

        tailBuf.position(eocdPos + 12)
        val cdSize = tailBuf.int.toLong() and 0xFFFFFFFFL
        val cdOffset = tailBuf.int.toLong() and 0xFFFFFFFFL

        val cdBuf = ByteBuffer.allocate(cdSize.toInt()).order(ByteOrder.LITTLE_ENDIAN)
        ch.read(cdBuf, baseOffset + cdOffset)
        cdBuf.flip()

        while (cdBuf.remaining() >= 46) {
            val sig = cdBuf.int
            if (sig != 0x02014B50) break
            cdBuf.position(cdBuf.position() + 16) // skip versions, flags, comp, time, crc
            val compSize = cdBuf.int
            cdBuf.int // uncompSize
            val nameLen = cdBuf.short.toInt() and 0xFFFF
            val extraLen = cdBuf.short.toInt() and 0xFFFF
            val commentLen = cdBuf.short.toInt() and 0xFFFF
            cdBuf.position(cdBuf.position() + 8) // disk, attr
            val localHdrOffset = cdBuf.int.toLong() and 0xFFFFFFFFL

            val nameBytes = ByteArray(nameLen)
            cdBuf.get(nameBytes)
            val name = String(nameBytes, Charsets.UTF_8)
            cdBuf.position(cdBuf.position() + extraLen + commentLen)

            // Read local file header to compute exact data offset (30 + localNameLen + localExtraLen)
            val lfh = ByteBuffer.allocate(30).order(ByteOrder.LITTLE_ENDIAN)
            ch.read(lfh, baseOffset + localHdrOffset)
            lfh.flip()
            lfh.position(26)
            val lNameLen = lfh.short.toInt() and 0xFFFF
            val lExtraLen = lfh.short.toInt() and 0xFFFF
            val dataOffset = baseOffset + localHdrOffset + 30 + lNameLen + lExtraLen

            targetMap[name] = PakEntry(dataOffset, compSize)
        }
    }

    fun setExternalPackManager(manager: ExternalPackManager?) {
        externalPacks = manager
        clearCache()
    }

    fun clearCache() {
        bitmapCache.evictAll()
        bundleCache.evictAll()
    }

    fun peekCoverBitmapForRom(rom: UserRomEntry): Bitmap? {
        if (rom.pmGameId > 0) {
            val extKey = "ext:${rom.pmGameId}:${rom.pmRegion}:box-front"
            bitmapCache.get(extKey)?.let { if (!it.isRecycled) return it }
        }
        val cacheKey = if (rom.coverKey.isNotEmpty()) "c:${rom.coverKey}" else "proc:${rom.serial}:${rom.displayTitle}"
        return bitmapCache.get(cacheKey)?.takeIf { !it.isRecycled }
    }

    fun peekArtworkBundle(rom: UserRomEntry): RomArtworkBundle? {
        val key = "bundle:${rom.romId}:${rom.pmGameId}:${rom.coverKey}"
        return bundleCache.get(key)
    }

    fun peekSnapBitmapForRom(rom: UserRomEntry): Bitmap? {
        if (rom.pmGameId > 0) {
            val extKey = "ext:${rom.pmGameId}:${rom.pmRegion}:snap"
            bitmapCache.get(extKey)?.let { if (!it.isRecycled) return it }
        }
        val k = rom.snapKey
        if (k.isEmpty()) return null
        return bitmapCache.get("s:$k")?.takeIf { !it.isRecycled }
    }

    fun loadCoverBitmap(coverKey: String, fallbackTitle: String, serial: String, isHack: Boolean): Bitmap {
        val cacheKey = if (coverKey.isNotEmpty()) "c:$coverKey" else "proc:$serial:$fallbackTitle"
        bitmapCache.get(cacheKey)?.let { return it }

        if (coverKey.isNotEmpty()) {
            val entry = coverIndex[coverKey]
            val fd = coverPakFd
            if (entry != null && fd != null) {
                val bmp = decodeEntry(fd.channel, entry)
                if (bmp != null) {
                    bitmapCache.put(cacheKey, bmp)
                    return bmp
                }
            }
        }
        val proc = ProceduralArtGenerator.generateCover(fallbackTitle, serial, isHack)
        bitmapCache.put(cacheKey, proc)
        return proc
    }

    fun loadCoverBitmapForRom(rom: UserRomEntry): Bitmap {
        if (rom.pmGameId > 0) {
            val extKey = "ext:${rom.pmGameId}:${rom.pmRegion}:box-front"
            bitmapCache.get(extKey)?.let { return it }
            externalPacks?.loadExternalBitmap(rom.pmGameId, rom.pmRegion, "box-front")?.let { bmp ->
                bitmapCache.put(extKey, bmp)
                return bmp
            }
        }
        return loadCoverBitmap(rom.coverKey, rom.displayTitle, rom.serial, rom.isHack)
    }

    fun loadSnapBitmapForRom(rom: UserRomEntry): Bitmap? {
        if (rom.pmGameId > 0) {
            val extKey = "ext:${rom.pmGameId}:${rom.pmRegion}:snap"
            bitmapCache.get(extKey)?.let { return it }
            val extSnap = externalPacks?.loadExternalBitmap(rom.pmGameId, rom.pmRegion, "screenshot")
                ?: externalPacks?.loadExternalBitmap(rom.pmGameId, rom.pmRegion, "title")
            if (extSnap != null) {
                bitmapCache.put(extKey, extSnap)
                return extSnap
            }
        }
        return loadSnapBitmap(rom.snapKey)
    }

    fun loadArtworkBundle(rom: UserRomEntry): RomArtworkBundle {
        val bundleKey = "bundle:${rom.romId}:${rom.pmGameId}:${rom.coverKey}"
        bundleCache.get(bundleKey)?.let { return it }

        val front = loadCoverBitmapForRom(rom)
        val snap = loadSnapBitmapForRom(rom)

        val ext = externalPacks
        val extBack = loadExtCached(ext, rom, "box-back")
        val extSpine = loadExtCached(ext, rom, "box-spine")
        val extLabel = loadExtCached(ext, rom, "label")
        val extLogo = loadExtCached(ext, rom, "logo")

        val back = extBack ?: run {
            val k = "proc_back:${rom.romId}:${rom.pmGameId}:${rom.coverKey}"
            bitmapCache.get(k) ?: ProceduralArtGenerator.generateRetailBack(
                title = rom.displayTitle,
                englishTitle = rom.englishTitle,
                developer = rom.developer,
                releaseYear = rom.releaseYear,
                genre = rom.genre,
                description = rom.description,
                snapBitmap = snap,
                coverBitmap = front
            ).also { bitmapCache.put(k, it) }
        }

        val spine = extSpine ?: run {
            val k = "proc_spine:${rom.romId}:${rom.coverKey}"
            bitmapCache.get(k) ?: ProceduralArtGenerator.generateBoxSpine(
                title = rom.displayTitle,
                serial = rom.serial,
                isHack = rom.isHack,
                coverBitmap = front
            ).also { bitmapCache.put(k, it) }
        }

        val cartLabel = extLabel ?: run {
            val k = "proc_label:${rom.romId}:${rom.coverKey}"
            bitmapCache.get(k) ?: ProceduralArtGenerator.generateCartridgeLabel(
                frontCover = front,
                snap = snap,
                title = rom.displayTitle,
                serial = rom.serial,
                publisher = rom.publisher,
                isHack = rom.isHack
            ).also { bitmapCache.put(k, it) }
        }

        return RomArtworkBundle(
            frontCover = front,
            backCover = back,
            spine = spine,
            cartLabel = cartLabel,
            logo = extLogo,
            snap = snap
        ).also { bundleCache.put(bundleKey, it) }
    }

    private fun loadExtCached(ext: ExternalPackManager?, rom: UserRomEntry, kind: String): Bitmap? {
        if (ext == null || rom.pmGameId <= 0) return null
        val key = "ext:${rom.pmGameId}:${rom.pmRegion}:$kind"
        bitmapCache.get(key)?.let { return it }
        val bmp = ext.loadExternalBitmap(rom.pmGameId, rom.pmRegion, kind) ?: return null
        bitmapCache.put(key, bmp)
        return bmp
    }

    fun loadSnapBitmap(snapKey: String): Bitmap? {
        if (snapKey.isEmpty()) return null
        val cacheKey = "s:$snapKey"
        bitmapCache.get(cacheKey)?.let { return it }

        val entry = snapIndex[snapKey] ?: return null
        val fd = snapPakFd ?: return null
        val bmp = decodeEntry(fd.channel, entry) ?: return null
        bitmapCache.put(cacheKey, bmp)
        return bmp
    }

    private fun decodeEntry(channel: FileChannel, entry: PakEntry): Bitmap? {
        return runCatching {
            val buf = ByteBuffer.allocate(entry.size)
            synchronized(channel) {
                channel.position(entry.offset)
                while (buf.hasRemaining()) {
                    if (channel.read(buf) <= 0) break
                }
            }
            val bytes = buf.array()
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        }.getOrNull()
    }
}
