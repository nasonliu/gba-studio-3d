package com.gbastudio.app

import com.gbastudio.app.data.SeekableZipIndex
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SeekableZipIndexTest {
    @Test
    fun readsBothStoredAndDeflatedEntriesRandomlyAndExtractsToFile() {
        val tmpZip = File.createTempFile("seek_test_", ".zip")
        val tmpOut = File.createTempFile("seek_extract_", ".bin")
        try {
            val storedPayload = ByteArray(16384) { (it * 31 + 7).toByte() }
            val deflatedPayload = ("Hello Pocket Museum 3D GBA!\n".repeat(120)).toByteArray(Charsets.UTF_8)

            ZipOutputStream(FileOutputStream(tmpZip)).use { zos ->
                // Stored entry
                val crc = CRC32().apply { update(storedPayload) }.value
                val e1 = ZipEntry("1/sample.mp4").apply {
                    method = ZipEntry.STORED
                    size = storedPayload.size.toLong()
                    compressedSize = storedPayload.size.toLong()
                    this.crc = crc
                }
                zos.putNextEntry(e1)
                zos.write(storedPayload)
                zos.closeEntry()

                // Deflated entry
                val e2 = ZipEntry("1/jp/box-front.webp").apply {
                    method = ZipEntry.DEFLATED
                }
                zos.putNextEntry(e2)
                zos.write(deflatedPayload)
                zos.closeEntry()
            }

            SeekableZipIndex.openFile(tmpZip).use { idx ->
                assertEquals(2, idx.entryCount)
                assertTrue(idx.contains("1/sample.mp4"))
                assertTrue(idx.contains("1/jp/box-front.webp"))
                assertNull(idx.readEntryBytes("missing/file.bin"))

                assertArrayEquals(storedPayload, idx.readEntryBytes("1/sample.mp4"))
                assertArrayEquals(deflatedPayload, idx.readEntryBytes("1/jp/box-front.webp"))

                assertTrue(idx.extractEntryToFile("1/sample.mp4", tmpOut))
                assertArrayEquals(storedPayload, tmpOut.readBytes())

                assertTrue(idx.extractEntryToFile("1/jp/box-front.webp", tmpOut))
                assertArrayEquals(deflatedPayload, tmpOut.readBytes())
            }
        } finally {
            tmpZip.delete()
            tmpOut.delete()
        }
    }
}
