package com.gbastudio.app.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.io.File

data class StorageVolumeRoot(
    val label: String,
    val path: String,
    val isRemovable: Boolean,
    val freeBytes: Long,
    val totalBytes: Long
)

/**
 * 统一处理 Android 11+ 所有文件访问权限 (MANAGE_EXTERNAL_STORAGE)、
 * TF/SD 卡挂载点自动探测与内置/外置 Download 目录识别，绕过系统 SAF 对“隐私/Download 文件夹”的屏蔽限制。
 */
object StorageAccessHelper {
    fun hasAllFilesPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun buildAllFilesSettingsIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val specific = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            if (specific.resolveActivity(context.packageManager) != null) {
                return specific
            }
            return Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        }
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
    }

    fun discoverStorageRoots(context: Context): List<StorageVolumeRoot> {
        val seenPaths = LinkedHashSet<String>()
        val result = mutableListOf<StorageVolumeRoot>()

        fun addDir(dir: File?, labelHint: String, removable: Boolean) {
            if (dir == null || !dir.exists() || !dir.isDirectory) return
            val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            if (!seenPaths.add(canonical)) return
            val (free, total) = readStat(dir)
            result.add(
                StorageVolumeRoot(
                    label = labelHint,
                    path = canonical,
                    isRemovable = removable,
                    freeBytes = free,
                    totalBytes = total
                )
            )
        }

        val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        if (sm != null) {
            var tfIndex = 1
            for (vol in sm.storageVolumes) {
                val volDir: File? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    vol.directory
                } else {
                    runCatching {
                        val m = vol.javaClass.getMethod("getPathFile")
                        m.invoke(vol) as? File
                    }.getOrNull()
                }
                val removable = vol.isRemovable
                val desc = vol.getDescription(context).orEmpty().trim()
                val label = when {
                    !removable -> "内部存储"
                    desc.isNotEmpty() -> "TF 卡 ($desc)"
                    else -> "TF / SD 卡 ${if (tfIndex > 1) tfIndex else ""}".trim()
                }
                if (removable) tfIndex++
                addDir(volDir, label, removable)
            }
        }

        // Primary external storage fallback
        @Suppress("DEPRECATION")
        addDir(Environment.getExternalStorageDirectory(), "内部存储", false)

        // Probe /storage/* directly for removable TF / USB volumes on handhelds
        val storageDir = File("/storage")
        storageDir.listFiles()?.forEach { child ->
            val n = child.name
            if (n != "emulated" && n != "self" && n != "enc_emulated" && child.isDirectory && child.canRead()) {
                addDir(child, "TF / 外置卡 ($n)", true)
            }
        }

        return result
    }

    fun findCandidateDownloadFolders(context: Context): List<File> {
        val roots = discoverStorageRoots(context)
        val out = mutableListOf<File>()
        val seen = LinkedHashSet<String>()
        val subNames = listOf("Download", "Downloads", "PocketMuseum", "GBA", "ROMs/GBA", "Roms/GBA")

        for (r in roots) {
            val rootFile = File(r.path)
            for (sub in subNames) {
                val candidate = File(rootFile, sub)
                if (candidate.exists() && candidate.isDirectory && candidate.canRead()) {
                    val cPath = runCatching { candidate.canonicalPath }.getOrDefault(candidate.absolutePath)
                    if (seen.add(cPath)) {
                        out.add(candidate)
                    }
                }
            }
        }
        return out
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format("%.1f GB", bytes / gb)
            bytes >= mb -> String.format("%.1f MB", bytes / mb)
            bytes >= kb -> String.format("%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    private fun readStat(dir: File): Pair<Long, Long> {
        return runCatching {
            val sf = StatFs(dir.absolutePath)
            sf.availableBytes to sf.totalBytes
        }.getOrDefault(0L to 0L)
    }
}
