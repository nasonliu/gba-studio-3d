package com.gbastudio.app.data

import java.util.zip.CRC32

/**
 * 纯 Kotlin 运行时 ROM 软打补丁引擎，支持标准 IPS / UPS / BPS 三大改版补丁格式。
 */
object RomPatcher {
    enum class PatchFormat { IPS, UPS, BPS, UNKNOWN }

    fun detectFormat(patchBytes: ByteArray): PatchFormat {
        if (patchBytes.size >= 5 &&
            patchBytes[0] == 'P'.code.toByte() &&
            patchBytes[1] == 'A'.code.toByte() &&
            patchBytes[2] == 'T'.code.toByte() &&
            patchBytes[3] == 'C'.code.toByte() &&
            patchBytes[4] == 'H'.code.toByte()
        ) {
            return PatchFormat.IPS
        }
        if (patchBytes.size >= 4 &&
            patchBytes[0] == 'U'.code.toByte() &&
            patchBytes[1] == 'P'.code.toByte() &&
            patchBytes[2] == 'S'.code.toByte() &&
            patchBytes[3] == '1'.code.toByte()
        ) {
            return PatchFormat.UPS
        }
        if (patchBytes.size >= 4 &&
            patchBytes[0] == 'B'.code.toByte() &&
            patchBytes[1] == 'P'.code.toByte() &&
            patchBytes[2] == 'S'.code.toByte() &&
            patchBytes[3] == '1'.code.toByte()
        ) {
            return PatchFormat.BPS
        }
        return PatchFormat.UNKNOWN
    }

    fun applyPatch(source: ByteArray, patch: ByteArray): ByteArray {
        return when (detectFormat(patch)) {
            PatchFormat.IPS -> applyIps(source, patch)
            PatchFormat.UPS -> applyUps(source, patch)
            PatchFormat.BPS -> applyBps(source, patch)
            PatchFormat.UNKNOWN -> throw IllegalArgumentException("不支持的补丁格式（仅支持 IPS / UPS / BPS）")
        }
    }

    fun applyIps(source: ByteArray, patch: ByteArray): ByteArray {
        require(detectFormat(patch) == PatchFormat.IPS) { "Invalid IPS header" }
        var out = source.copyOf()
        var pos = 5
        while (pos + 3 <= patch.size) {
            if (patch[pos] == 'E'.code.toByte() &&
                patch[pos + 1] == 'O'.code.toByte() &&
                patch[pos + 2] == 'F'.code.toByte()
            ) {
                pos += 3
                if (pos + 3 == patch.size) {
                    val truncSize = ((patch[pos].toInt() and 0xFF) shl 16) or
                        ((patch[pos + 1].toInt() and 0xFF) shl 8) or
                        (patch[pos + 2].toInt() and 0xFF)
                    if (truncSize < out.size) {
                        out = out.copyOf(truncSize)
                    }
                }
                return out
            }
            val offset = ((patch[pos].toInt() and 0xFF) shl 16) or
                ((patch[pos + 1].toInt() and 0xFF) shl 8) or
                (patch[pos + 2].toInt() and 0xFF)
            pos += 3
            require(pos + 2 <= patch.size) { "Truncated IPS record size" }
            val size = ((patch[pos].toInt() and 0xFF) shl 8) or (patch[pos + 1].toInt() and 0xFF)
            pos += 2

            if (size == 0) {
                require(pos + 3 <= patch.size) { "Truncated IPS RLE record" }
                val rleSize = ((patch[pos].toInt() and 0xFF) shl 8) or (patch[pos + 1].toInt() and 0xFF)
                val value = patch[pos + 2]
                pos += 3
                if (offset + rleSize > out.size) {
                    out = out.copyOf(offset + rleSize)
                }
                for (i in 0 until rleSize) {
                    out[offset + i] = value
                }
            } else {
                require(pos + size <= patch.size) { "Truncated IPS data record" }
                if (offset + size > out.size) {
                    out = out.copyOf(offset + size)
                }
                System.arraycopy(patch, pos, out, offset, size)
                pos += size
            }
        }
        return out
    }

    private fun readVarInt(data: ByteArray, indexRef: IntArray): Long {
        var result = 0L
        var shift = 0
        while (true) {
            val idx = indexRef[0]++
            require(idx < data.size) { "Unexpected end of patch stream" }
            val x = data[idx].toInt() and 0xFF
            result += ((x and 0x7F).toLong()) shl shift
            if ((x and 0x80) != 0) break
            shift += 7
            result += 1L shl shift
        }
        return result
    }

    private fun readU32LE(data: ByteArray, offset: Int): Long {
        return (data[offset].toLong() and 0xFFL) or
            ((data[offset + 1].toLong() and 0xFFL) shl 8) or
            ((data[offset + 2].toLong() and 0xFFL) shl 16) or
            ((data[offset + 3].toLong() and 0xFFL) shl 24)
    }

    private fun crc32(data: ByteArray, len: Int = data.size): Long {
        val c = CRC32()
        c.update(data, 0, len)
        return c.value
    }

    fun applyUps(source: ByteArray, patch: ByteArray): ByteArray {
        require(detectFormat(patch) == PatchFormat.UPS && patch.size >= 16) { "Invalid UPS file" }
        val patchPayloadEnd = patch.size - 12
        val expectedPatchCrc = readU32LE(patch, patch.size - 4)
        require(crc32(patch, patch.size - 4) == expectedPatchCrc) { "UPS 补丁自身校验失败" }

        val idx = intArrayOf(4)
        val srcSize = readVarInt(patch, idx).toInt()
        val dstSize = readVarInt(patch, idx).toInt()
        val out = ByteArray(dstSize)
        val copyLen = minOf(source.size, dstSize)
        System.arraycopy(source, 0, out, 0, copyLen)

        var outPos = 0
        while (idx[0] < patchPayloadEnd) {
            val skip = readVarInt(patch, idx).toInt()
            outPos += skip
            while (idx[0] < patchPayloadEnd) {
                val b = patch[idx[0]++].toInt() and 0xFF
                if (b == 0) {
                    outPos++
                    break
                }
                val orig = if (outPos < source.size) (source[outPos].toInt() and 0xFF) else 0
                if (outPos < out.size) {
                    out[outPos] = (orig xor b).toByte()
                }
                outPos++
            }
        }
        val expectedTargetCrc = readU32LE(patch, patch.size - 8)
        require(crc32(out) == expectedTargetCrc) { "UPS 目标 ROM 校验失败（补丁与原版可能不匹配）" }
        return out
    }

    fun applyBps(source: ByteArray, patch: ByteArray): ByteArray {
        require(detectFormat(patch) == PatchFormat.BPS && patch.size >= 16) { "Invalid BPS file" }
        val expectedPatchCrc = readU32LE(patch, patch.size - 4)
        require(crc32(patch, patch.size - 4) == expectedPatchCrc) { "BPS 补丁自身校验失败" }

        val idx = intArrayOf(4)
        readVarInt(patch, idx) // source size
        val targetSize = readVarInt(patch, idx).toInt()
        val metaSize = readVarInt(patch, idx).toInt()
        idx[0] += metaSize

        val out = ByteArray(targetSize)
        var outOffset = 0
        var srcRelOffset = 0
        var dstRelOffset = 0
        val payloadEnd = patch.size - 12

        while (idx[0] < payloadEnd) {
            val data = readVarInt(patch, idx)
            val command = (data and 3L).toInt()
            val length = ((data ushr 2) + 1L).toInt()
            when (command) {
                0 -> { // SourceRead
                    System.arraycopy(source, outOffset, out, outOffset, length)
                    outOffset += length
                }
                1 -> { // TargetRead
                    System.arraycopy(patch, idx[0], out, outOffset, length)
                    idx[0] += length
                    outOffset += length
                }
                2 -> { // SourceCopy
                    val offRaw = readVarInt(patch, idx)
                    val delta = (offRaw ushr 1).toInt() * if ((offRaw and 1L) != 0L) -1 else 1
                    srcRelOffset += delta
                    System.arraycopy(source, srcRelOffset, out, outOffset, length)
                    srcRelOffset += length
                    outOffset += length
                }
                3 -> { // TargetCopy
                    val offRaw = readVarInt(patch, idx)
                    val delta = (offRaw ushr 1).toInt() * if ((offRaw and 1L) != 0L) -1 else 1
                    dstRelOffset += delta
                    for (i in 0 until length) {
                        out[outOffset++] = out[dstRelOffset++]
                    }
                }
            }
        }
        val expectedTargetCrc = readU32LE(patch, patch.size - 8)
        require(crc32(out) == expectedTargetCrc) { "BPS 目标 ROM 校验失败（补丁与原版可能不匹配）" }
        return out
    }
}
