package com.gbastudio.app.saves

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.gbastudio.app.engine.NativeEngine
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SaveSlotInfo(
    val slot: Int, // -1 = Auto Save, 0..9 = Manual Slots
    val label: String,
    val exists: Boolean,
    val updatedAtMs: Long,
    val formattedTime: String,
    val thumbnail: Bitmap?
)

class SaveStateManager(private val context: Context) {
    private val statesRoot = File(context.filesDir, "savestates").apply { mkdirs() }
    private val srmRoot = File(context.filesDir, "sram").apply { mkdirs() }
    val systemDir = File(context.filesDir, "system").apply { mkdirs() }

    fun getSrmPath(romId: String): String = File(srmRoot, "$romId.srm").absolutePath

    fun getSlotFile(romId: String, slot: Int): File {
        val dir = File(statesRoot, romId).apply { mkdirs() }
        val name = if (slot < 0) "auto.state" else "slot_$slot.state"
        return File(dir, name)
    }

    fun getThumbFile(romId: String, slot: Int): File {
        val dir = File(statesRoot, romId).apply { mkdirs() }
        val name = if (slot < 0) "auto.png" else "slot_$slot.png"
        return File(dir, name)
    }

    fun saveSlot(romId: String, slot: Int): Boolean {
        val stateFile = getSlotFile(romId, slot)
        val ok = NativeEngine.nativeSaveState(stateFile.absolutePath)
        if (ok) {
            captureCurrentThumb(getThumbFile(romId, slot))
        }
        return ok
    }

    fun loadSlot(romId: String, slot: Int): Boolean {
        val stateFile = getSlotFile(romId, slot)
        if (!stateFile.exists()) return false
        return NativeEngine.nativeLoadState(stateFile.absolutePath)
    }

    fun hasAnySave(romId: String): Boolean {
        if (getSlotFile(romId, -1).exists()) return true
        return (0..9).any { getSlotFile(romId, it).exists() }
    }

    fun listSlots(romId: String, includeAuto: Boolean = true): List<SaveSlotInfo> {
        val sdf = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())
        val indices = if (includeAuto) listOf(-1) + (0..9).toList() else (0..9).toList()
        return indices.map { idx ->
            val st = getSlotFile(romId, idx)
            val th = getThumbFile(romId, idx)
            val exists = st.exists()
            val mtime = if (exists) st.lastModified() else 0L
            val bmp = if (exists && th.exists()) runCatching { BitmapFactory.decodeFile(th.absolutePath) }.getOrNull() else null
            SaveSlotInfo(
                slot = idx,
                label = if (idx < 0) "自动存档" else "槽位 ${idx + 1}",
                exists = exists,
                updatedAtMs = mtime,
                formattedTime = if (exists) sdf.format(Date(mtime)) else "空闲槽位",
                thumbnail = bmp
            )
        }
    }

    private fun captureCurrentThumb(outFile: File) {
        val rgba = NativeEngine.nativeCaptureFrameRgba() ?: return
        if (rgba.size < 240 * 160 * 4) return
        runCatching {
            val bmp = Bitmap.createBitmap(240, 160, Bitmap.Config.ARGB_8888)
            bmp.copyPixelsFromBuffer(ByteBuffer.wrap(rgba, 0, 240 * 160 * 4))
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 90, fos)
            }
            bmp.recycle()
        }
    }
}
