package com.gbastudio.app.data

import java.io.InputStream
import java.util.zip.CRC32
import java.util.zip.ZipInputStream

data class GbaHeaderInfo(
    val internalTitle: String,
    val gameCode: String,
    val makerCode: String,
    val version: Int,
    val headerValid: Boolean,
    val crc32Hex: String,
    val sizeBytes: Long,
    val innerEntryName: String? = null
)

object GbaHeaderParser {
    private const val HEADER_SIZE = 192

    fun parseFromGbaStream(stream: InputStream, innerEntryName: String? = null): GbaHeaderInfo? {
        val header = ByteArray(HEADER_SIZE)
        var readHeader = 0
        while (readHeader < HEADER_SIZE) {
            val n = stream.read(header, readHeader, HEADER_SIZE - readHeader)
            if (n <= 0) break
            readHeader += n
        }
        if (readHeader < HEADER_SIZE) return null

        val crc = CRC32()
        crc.update(header, 0, readHeader)
        var totalSize = readHeader.toLong()

        val buf = ByteArray(65536)
        while (true) {
            val n = stream.read(buf)
            if (n <= 0) break
            crc.update(buf, 0, n)
            totalSize += n
        }

        return decodeHeaderBytes(header, crc.value, totalSize, innerEntryName)
    }

    fun parseFromZipStream(stream: InputStream): GbaHeaderInfo? {
        val zis = ZipInputStream(stream)
        while (true) {
            val entry = zis.nextEntry ?: break
            if (!entry.isDirectory && (entry.name.endsWith(".gba", ignoreCase = true) || entry.name.endsWith(".bin", ignoreCase = true))) {
                return parseFromGbaStream(zis, entry.name)
            }
        }
        return null
    }

    fun decodeHeaderBytes(
        header: ByteArray,
        crc32Value: Long,
        sizeBytes: Long,
        innerEntryName: String? = null
    ): GbaHeaderInfo {
        val title = String(header, 0xA0, 12, Charsets.US_ASCII)
            .replace("\u0000", "")
            .trim()
        val gameCode = String(header, 0xAC, 4, Charsets.US_ASCII)
            .replace("\u0000", "")
            .trim()
        val makerCode = String(header, 0xB0, 2, Charsets.US_ASCII)
            .replace("\u0000", "")
            .trim()
        val version = header[0xBC].toInt() and 0xFF
        val fixedVal = header[0xB2].toInt() and 0xFF

        var chk = 0
        for (i in 0xA0..0xBC) {
            chk = (chk + (header[i].toInt() and 0xFF)) and 0xFF
        }
        val expectedComplement = (-(chk + 0x19)) and 0xFF
        val actualComplement = header[0xBD].toInt() and 0xFF
        val valid = fixedVal == 0x96 && expectedComplement == actualComplement

        val crcHex = crc32Value.toString(16).uppercase().padStart(8, '0')
        return GbaHeaderInfo(
            internalTitle = title,
            gameCode = gameCode,
            makerCode = makerCode,
            version = version,
            headerValid = valid,
            crc32Hex = crcHex,
            sizeBytes = sizeBytes,
            innerEntryName = innerEntryName
        )
    }
}
