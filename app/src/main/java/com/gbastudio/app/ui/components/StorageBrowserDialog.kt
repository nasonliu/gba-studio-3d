package com.gbastudio.app.ui.components

import android.net.Uri
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gbastudio.app.data.StorageAccessHelper
import java.io.File

enum class StorageBrowseMode(val title: String) {
    PICK_ROM_FOLDER("选择 GBA 游戏目录（支持 TF 卡）"),
    PICK_PACK_FOLDER("选择媒体/数据包目录（支持 TF 卡 Download）"),
    PICK_PACK_FILE("选择媒体包 ZIP / APK / SQLite 文件")
}

/**
 * 掌机原生文件与 TF 卡浏览器：
 * 直接访问内部存储与外置 TF 卡的 Download/ROMs 等目录，彻底绕过 Android 系统选择器禁止选取 Download 文件夹的限制。
 */
@Composable
fun StorageBrowserDialog(
    mode: StorageBrowseMode,
    permissionRevision: Int,
    onSelectDirectory: (File) -> Unit,
    onSelectPackFile: (File) -> Unit,
    onOpenSystemSafMultiFile: () -> Unit,
    onOpenSystemSafTree: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val hasAllFiles = remember(permissionRevision) { StorageAccessHelper.hasAllFilesPermission(context) }
    val roots = remember(permissionRevision) { StorageAccessHelper.discoverStorageRoots(context) }
    val downloadDirs = remember(permissionRevision) { StorageAccessHelper.findCandidateDownloadFolders(context) }

    val initialDir = remember(permissionRevision) {
        downloadDirs.firstOrNull { dir ->
            roots.any { it.isRemovable && dir.absolutePath.startsWith(it.path) }
        } ?: downloadDirs.firstOrNull()
            ?: roots.firstOrNull()?.let { File(it.path) }
            ?: File("/storage/emulated/0")
    }

    var currentDir by remember(mode, initialDir.absolutePath) { mutableStateOf(initialDir) }

    val entries = remember(currentDir.absolutePath, permissionRevision, mode) {
        val raw = runCatching { currentDir.listFiles()?.toList().orEmpty() }.getOrDefault(emptyList())
        val filtered = raw.filter { !it.name.startsWith(".") }
        val dirs = filtered.filter { it.isDirectory }.sortedBy { it.name.lowercase() }
        val files = filtered.filter { !it.isDirectory }.filter { f ->
            val lower = f.name.lowercase()
            when (mode) {
                StorageBrowseMode.PICK_ROM_FOLDER -> lower.endsWith(".gba") || lower.endsWith(".zip")
                StorageBrowseMode.PICK_PACK_FOLDER, StorageBrowseMode.PICK_PACK_FILE ->
                    lower.endsWith(".zip") || lower.endsWith(".apk") || lower.endsWith(".sqlite") || lower.endsWith(".db")
            }
        }.sortedBy { it.name.lowercase() }
        dirs + files
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints {
            val isCompact = maxWidth <= 620.dp
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (isCompact) 0.96f else 0.86f)
                    .fillMaxHeight(if (isCompact) 0.94f else 0.86f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xF50B101D))
                    .border(1.dp, Color(0x4438BDF8), RoundedCornerShape(18.dp))
                    .padding(if (isCompact) 12.dp else 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.SdStorage, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
                        Text(mode.title, color = Color.White, fontSize = if (isCompact) 14.sp else 17.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "关闭", tint = Color.White)
                    }
                }

                // All Files Permission Prompt Banner when not granted
                if (!hasAllFiles) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x33F59E0B))
                            .border(1.dp, Color(0x77FBBF24), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Android 隐私限制说明：系统自带选框会禁止直接选 Download 文件夹；开启“全部文件权限”即可直读内部存储与 TF 卡 Download！",
                            color = Color(0xFFFEF3C7),
                            fontSize = 11.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    runCatching { context.startActivity(StorageAccessHelper.buildAllFilesSettingsIntent(context)) }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Icon(Icons.Default.LockOpen, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("开启全部文件权限", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            if (mode != StorageBrowseMode.PICK_ROM_FOLDER) {
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenSystemSafMultiFile()
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text("免权限系统多选文件", color = Color(0xFF7DD3FC), fontSize = 11.sp)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenSystemSafTree()
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text("系统目录选择", color = Color(0xFF7DD3FC), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                // Quick Volume & Download Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(roots) { vol ->
                        val isActiveRoot = currentDir.absolutePath.startsWith(vol.path)
                        VolumeChip(
                            icon = if (vol.isRemovable) Icons.Default.SdStorage else Icons.Default.PhoneAndroid,
                            label = vol.label,
                            selected = isActiveRoot,
                            onClick = { currentDir = File(vol.path) }
                        )
                    }
                    items(downloadDirs.take(4)) { dDir ->
                        val isTf = roots.any { it.isRemovable && dDir.absolutePath.startsWith(it.path) }
                        val tag = "${if (isTf) "TF " else ""}${dDir.name}"
                        VolumeChip(
                            icon = Icons.Default.Storage,
                            label = tag,
                            selected = currentDir.absolutePath == dDir.absolutePath,
                            onClick = { currentDir = dDir }
                        )
                    }
                }

                // Current path + Parent Up button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF141C2E))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val parent = currentDir.parentFile
                    val canGoUp = parent != null && parent.canRead() && currentDir.absolutePath != "/storage"
                    OutlinedButton(
                        onClick = { if (canGoUp && parent != null) currentDir = parent },
                        enabled = canGoUp,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(26.dp)
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "上一级", modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("上级", fontSize = 10.sp)
                    }
                    Text(
                        text = currentDir.absolutePath,
                        color = Color(0xFF7DD3FC),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Directory / File listing
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x880D1322))
                        .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(10.dp))
                ) {
                    if (entries.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (hasAllFiles) "该目录下暂无子文件夹或目标文件" else "无权限读取该目录内容，请点击上方开启全部文件权限",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(entries, key = { it.absolutePath }) { f ->
                                val lower = f.name.lowercase()
                                val isSelectablePack = !f.isDirectory && mode == StorageBrowseMode.PICK_PACK_FILE
                                val icon = when {
                                    f.isDirectory -> Icons.Default.Folder
                                    lower.endsWith(".gba") -> Icons.Default.VideogameAsset
                                    lower.endsWith(".zip") -> Icons.Default.FolderZip
                                    lower.endsWith(".apk") -> Icons.Default.Android
                                    lower.endsWith(".sqlite") || lower.endsWith(".db") -> Icons.Default.Archive
                                    else -> Icons.AutoMirrored.Filled.InsertDriveFile
                                }
                                val tint = when {
                                    f.isDirectory -> Color(0xFFFBBF24)
                                    lower.endsWith(".gba") || lower.endsWith(".zip") -> Color(0xFF38BDF8)
                                    lower.endsWith(".apk") -> Color(0xFF34D399)
                                    else -> Color(0xFFA78BFA)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0x44162036))
                                        .clickable {
                                            if (f.isDirectory) {
                                                currentDir = f
                                            } else if (isSelectablePack) {
                                                onSelectPackFile(f)
                                                onDismiss()
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = f.name,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!f.isDirectory) {
                                        Text(
                                            text = StorageAccessHelper.formatSize(f.length()),
                                            color = Color(0xFF94A3B8),
                                            fontSize = 10.sp
                                        )
                                    } else {
                                        Text("进入 ›", color = Color(0xFF64748B), fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Action Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (mode != StorageBrowseMode.PICK_ROM_FOLDER) {
                        OutlinedButton(onClick = {
                            onDismiss()
                            onOpenSystemSafMultiFile()
                        }) {
                            Text("系统多选文件", fontSize = 11.sp, color = Color(0xFF7DD3FC))
                        }
                    } else {
                        OutlinedButton(onClick = {
                            onDismiss()
                            onOpenSystemSafTree()
                        }) {
                            Text("系统选择目录", fontSize = 11.sp, color = Color(0xFF7DD3FC))
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDismiss) {
                            Text("取消", fontSize = 12.sp, color = Color.White)
                        }
                        if (mode != StorageBrowseMode.PICK_PACK_FILE) {
                            Button(
                                onClick = {
                                    onSelectDirectory(currentDir)
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C4DFF))
                            ) {
                                Text("选定当前文件夹", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VolumeChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color(0xFF38BDF8) else Color(0x28FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color(0xFF04141D) else Color(0xFF7DD3FC),
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            color = if (selected) Color(0xFF04141D) else Color.White,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
