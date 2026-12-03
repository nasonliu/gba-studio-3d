package com.gbastudio.app.data

import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.zip.Inflater

/**
 * Pure-JVM random-access ZIP index operating directly over a seekable [FileChannel].
 * Avoids copying large external ZIP packs (e.g. 600MB-1.3GB Pocket Museum packs) into app storage
 * and supports both STORED (0) and DEFLATED (8) entries.
 */
class SeekableZipIndex(
    private val channel: FileChannel,
    private val owner: Closeable? = null
) : Closeable {

    data class ZipEntryMeta(
        val name: String,
        val method: Int,
        val compSize: Long,
        val uncompSize: Long,
        val localHeaderOffset: Long,
        @Volatile var dataOffset: Long = -1L
    )

    private val entries = LinkedHashMap<String, ZipEntryMeta>(2048)

    val entryCount: Int
        get() = entries.size

    init {
        parseCentralDirectory()
    }

    private fun readFully(pos: Long, len: Int): ByteBuffer {
        val buf = ByteBuffer.allocate(len).order(ByteOrder.LITTLE_ENDIAN)
        var curPos = pos
        synchronized(channel) {
            while (buf.hasRemaining()) {
                val n = channel.read(buf, curPos)
                if (n <= 0) break
                curPos += n
            }
        }
        buf.flip()
        return buf
    }

    private fun parseCentralDirectory() {
        val totalLen = synchronized(channel) { channel.size() }
        if (totalLen < 22L) return

        val tailSize = minOf(65560L, totalLen).toInt()
        val tailStart = totalLen - tailSize
        val tailBuf = readFully(tailStart, tailSize)
        val arr = tailBuf.array()
        val actualTail = tailBuf.remaining()

        var eocdPos = -1
        for (i in actualTail - 22 downTo 0) {
            if (arr[i] == 0x50.toByte() && arr[i + 1] == 0x4B.toByte() &&
                arr[i + 2] == 0x05.toByte() && arr[i + 3] == 0x06.toByte()
            ) {
                eocdPos = i
                break
            }
        }
        if (eocdPos < 0) {
            throw IllegalArgumentException("Not a valid ZIP archive (EOCD not found)")
        }

        tailBuf.position(eocdPos + 12)
        var cdSize = tailBuf.int.toLong() and 0xFFFFFFFFL
        var cdOffset = tailBuf.int.toLong() and 0xFFFFFFFFL

        // Optional ZIP64 EOCD Locator check right before EOCD
        if ((cdSize == 0xFFFFFFFFL || cdOffset == 0xFFFFFFFFL) && eocdPos >= 20) {
            tailBuf.position(eocdPos - 20)
            if (tailBuf.int == 0x07064B50) {
                tailBuf.int // disk with ZIP64 EOCD
                val zip64EocdOffset = tailBuf.long
                val z64 = readFully(zip64EocdOffset, 56)
                if (z64.remaining() >= 56 && z64.int == 0x06064B50) {
                    z64.position(40)
                    cdSize = z64.long
                    cdOffset = z64.long
                }
            }
        }

        if (cdSize <= 0L || cdSize > 256L * 1024L * 1024L || cdOffset + cdSize > totalLen) {
            throw IllegalArgumentException("Invalid ZIP central directory bounds: offset=$cdOffset size=$cdSize")
        }

        val cdBuf = readFully(cdOffset, cdSize.toInt())
        while (cdBuf.remaining() >= 46) {
            val sig = cdBuf.int
            if (sig != 0x02014B50) break

            cdBuf.position(cdBuf.position() + 6) // verMade, verNeeded, flags
            val method = cdBuf.short.toInt() and 0xFFFF
            cdBuf.position(cdBuf.position() + 8) // time, date, crc32
            var compSize = cdBuf.int.toLong() and 0xFFFFFFFFL
            var uncompSize = cdBuf.int.toLong() and 0xFFFFFFFFL
            val nameLen = cdBuf.short.toInt() and 0xFFFF
            val extraLen = cdBuf.short.toInt() and 0xFFFF
            val commentLen = cdBuf.short.toInt() and 0xFFFF
            cdBuf.position(cdBuf.position() + 8) // diskStart, intAttr, extAttr
            var localHdrOffset = cdBuf.int.toLong() and 0xFFFFFFFFL

            if (cdBuf.remaining() < nameLen + extraLen + commentLen) break

            val nameBytes = ByteArray(nameLen)
            cdBuf.get(nameBytes)
            val name = String(nameBytes, Charsets.UTF_8)

            if (extraLen > 0 && (compSize == 0xFFFFFFFFL || uncompSize == 0xFFFFFFFFL || localHdrOffset == 0xFFFFFFFFL)) {
                val extraBytes = ByteArray(extraLen)
                cdBuf.get(extraBytes)
                val ex = ByteBuffer.wrap(extraBytes).order(ByteOrder.LITTLE_ENDIAN)
                while (ex.remaining() >= 4) {
                    val hid = ex.short.toInt() and 0xFFFF
                    val hsz = ex.short.toInt() and 0xFFFF
                    if (ex.remaining() < hsz) break
                    if (hid == 0x0001) {
                        if (uncompSize == 0xFFFFFFFFL && ex.remaining() >= 8) uncompSize = ex.long
                        if (compSize == 0xFFFFFFFFL && ex.remaining() >= 8) compSize = ex.long
                        if (localHdrOffset == 0xFFFFFFFFL && ex.remaining() >= 8) localHdrOffset = ex.long
                        break
                    } else {
                        ex.position(ex.position() + hsz)
                    }
                }
            } else {
                cdBuf.position(cdBuf.position() + extraLen)
            }
            cdBuf.position(cdBuf.position() + commentLen)

            if (!name.endsWith("/")) {
                entries[name] = ZipEntryMeta(
                    name = name,
                    method = method,
                    compSize = compSize,
                    uncompSize = uncompSize,
                    localHeaderOffset = localHdrOffset
                )
            }
        }
    }

    fun contains(name: String): Boolean = entries.containsKey(name)

    fun allEntryNames(): Set<String> = entries.keys

    fun listEntriesWithPrefix(prefix: String): List<String> {
        return entries.keys.filter { it.startsWith(prefix) }
    }

    private fun resolveDataOffset(meta: ZipEntryMeta): Long {
        val cached = meta.dataOffset
        if (cached >= 0L) return cached
        val lfh = readFully(meta.localHeaderOffset, 30)
        if (lfh.remaining() < 30 || lfh.int != 0x04034B50) {
            throw IllegalStateException("Corrupt local file header for ${meta.name}")
        }
        lfh.position(26)
        val lNameLen = lfh.short.toInt() and 0xFFFF
        val lExtraLen = lfh.short.toInt() and 0xFFFF
        val off = meta.localHeaderOffset + 30L + lNameLen + lExtraLen
        meta.dataOffset = off
        return off
    }

    fun readEntryBytes(name: String): ByteArray? {
        val meta = entries[name] ?: return null
        if (meta.compSize > 64L * 1024L * 1024L || meta.uncompSize > 64L * 1024L * 1024L) {
            return null
        }
        val dataOff = resolveDataOffset(meta)
        val compBuf = readFully(dataOff, meta.compSize.toInt())
        val compBytes = ByteArray(compBuf.remaining())
        compBuf.get(compBytes)

        return when (meta.method) {
            0 -> compBytes // STORED
            8 -> { // DEFLATED
                val inflater = Inflater(true)
                try {
                    inflater.setInput(compBytes)
                    val est = meta.uncompSize.toInt().coerceAtLeast(1024)
                    val baos = ByteArrayOutputStream(est)
                    val chunk = ByteArray(8192)
                    while (!inflater.finished()) {
                        val count = inflater.inflate(chunk)
                        if (count > 0) {
                            baos.write(chunk, 0, count)
                        } else if (inflater.needsInput() || inflater.needsDictionary()) {
                            break
                        }
                    }
                    baos.toByteArray()
                } finally {
                    inflater.end()
                }
            }
            else -> null
        }
    }

    fun extractEntryToFile(name: String, destFile: File): Boolean {
        val meta = entries[name] ?: return false
        destFile.parentFile?.mkdirs()
        val tmpFile = File(destFile.parentFile, "${destFile.name}.tmp")
        val dataOff = resolveDataOffset(meta)

        val ok = runCatching {
            when (meta.method) {
                0 -> {
                    FileOutputStream(tmpFile).use { fos ->
                        val buf = ByteArray(65536)
                        val bb = ByteBuffer.wrap(buf)
                        var remaining = meta.compSize
                        var curPos = dataOff
                        while (remaining > 0L) {
                            bb.clear()
                            bb.limit(minOf(buf.size.toLong(), remaining).toInt())
                            val read = synchronized(channel) { channel.read(bb, curPos) }
                            if (read <= 0) break
                            fos.write(buf, 0, read)
                            curPos += read
                            remaining -= read
                        }
                        remaining == 0L
                    }
                }
                8 -> {
                    val inflater = Inflater(true)
                    try {
                        FileOutputStream(tmpFile).use { fos ->
                            val inBuf = ByteArray(32768)
                            val inBb = ByteBuffer.wrap(inBuf)
                            val outBuf = ByteArray(65536)
                            var remaining = meta.compSize
                            var curPos = dataOff
                            while (!inflater.finished()) {
                                if (inflater.needsInput()) {
                                    if (remaining <= 0L) break
                                    inBb.clear()
                                    inBb.limit(minOf(inBuf.size.toLong(), remaining).toInt())
                                    val read = synchronized(channel) { channel.read(inBb, curPos) }
                                    if (read <= 0) break
                                    curPos += read
                                    remaining -= read
                                    inflater.setInput(inBuf, 0, read)
                                }
                                val outCount = inflater.inflate(outBuf)
                                if (outCount > 0) {
                                    fos.write(outBuf, 0, outCount)
                                } else if (inflater.needsDictionary()) {
                                    break
                                }
                            }
                            inflater.finished() || remaining == 0L
                        }
                    } finally {
                        inflater.end()
                    }
                }
                else -> false
            }
        }.getOrDefault(false)

        if (ok) {
            if (destFile.exists()) destFile.delete()
            return tmpFile.renameTo(destFile)
        } else {
            tmpFile.delete()
            return false
        }
    }

    override fun close() {
        runCatching { channel.close() }
        runCatching { owner?.close() }
    }

    companion object {
        fun openFile(file: File): SeekableZipIndex {
            val raf = RandomAccessFile(file, "r")
            return SeekableZipIndex(raf.channel, raf)
        }
    }
}
