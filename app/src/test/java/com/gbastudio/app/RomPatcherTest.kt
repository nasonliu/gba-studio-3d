package com.gbastudio.app

import com.gbastudio.app.data.RomPatcher
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32

class RomPatcherTest {
    @Test
    fun appliesIpsPatchCorrectly() {
        val src = byteArrayOf(0x10, 0x20, 0x30, 0x40, 0x50, 0x60)
        // IPS: PATCH | offset=1, len=2, [0xAA, 0xBB] | offset=4, RLE len=3, val=0xFF | EOF
        val patch = byteArrayOf(
            'P'.code.toByte(), 'A'.code.toByte(), 'T'.code.toByte(), 'C'.code.toByte(), 'H'.code.toByte(),
            0x00, 0x00, 0x01, 0x00, 0x02, 0xAA.toByte(), 0xBB.toByte(),
            0x00, 0x00, 0x04, 0x00, 0x00, 0x00, 0x03, 0xFF.toByte(),
            'E'.code.toByte(), 'O'.code.toByte(), 'F'.code.toByte()
        )
        assertEquals(RomPatcher.PatchFormat.IPS, RomPatcher.detectFormat(patch))
        val out = RomPatcher.applyPatch(src, patch)
        assertArrayEquals(
            byteArrayOf(0x10, 0xAA.toByte(), 0xBB.toByte(), 0x40, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()),
            out
        )
    }

    @Test
    fun appliesBpsPatchCorrectly() {
        val src = "HELLO_GBA".toByteArray()
        val dst = "HELLO_3D!".toByteArray()

        fun writeVarInt(out: ByteArrayOutputStream, value: Long) {
            var v = value
            while (true) {
                val x = (v and 0x7FL).toInt()
                v = v ushr 7
                if (v == 0L) {
                    out.write(0x80 or x)
                    break
                }
                out.write(x)
                v -= 1L
            }
        }

        fun writeU32LE(out: ByteArrayOutputStream, v: Long) {
            out.write((v and 0xFF).toInt())
            out.write(((v ushr 8) and 0xFF).toInt())
            out.write(((v ushr 16) and 0xFF).toInt())
            out.write(((v ushr 24) and 0xFF).toInt())
        }

        fun crc32(bytes: ByteArray): Long {
            val c = CRC32()
            c.update(bytes)
            return c.value
        }

        val bos = ByteArrayOutputStream()
        bos.write("BPS1".toByteArray())
        writeVarInt(bos, src.size.toLong())
        writeVarInt(bos, dst.size.toLong())
        writeVarInt(bos, 0) // meta
        // Action 1: SourceRead len=6 -> ((6-1)<<2)|0 = 20
        writeVarInt(bos, ((6L - 1L) shl 2) or 0L)
        // Action 2: TargetRead len=3 -> ((3-1)<<2)|1 = 9, bytes "3D!"
        writeVarInt(bos, ((3L - 1L) shl 2) or 1L)
        bos.write("3D!".toByteArray())
        writeU32LE(bos, crc32(src))
        writeU32LE(bos, crc32(dst))
        val bodyWithoutOwnCrc = bos.toByteArray()
        writeU32LE(bos, crc32(bodyWithoutOwnCrc))

        val out = RomPatcher.applyPatch(src, bos.toByteArray())
        assertArrayEquals(dst, out)
    }
}
