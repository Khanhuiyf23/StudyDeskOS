package com.studydesk.os.apps.files

import android.os.Environment
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Note
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FileExplorerPcApp(
    hasAllFilesPermission: Boolean,
    pinnedFolders: List<String>,
    studyBaseDir: File,
    notesDir: File,
    onRequestAllFilesPermission: () -> Unit,
    onPickSystemPdf: () -> Unit,
    onTogglePinFolder: (String) -> Unit,
    onOpenPdf: (File) -> Unit,
    onOpenNote: (File) -> Unit,
    onShowBanner: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val docsDir = remember { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS) }
    val downloadDir = remember { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) }

    var currentDir by remember { mutableStateOf(if (docsDir.exists()) docsDir else studyBaseDir) }
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, PDF, NOTES
    var refreshTick by remember { mutableIntStateOf(0) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    val entries = remember(currentDir, searchQuery, filterMode, refreshTick, hasAllFilesPermission) {
        val list = currentDir.listFiles()?.toList().orEmpty()
        list.filter { f ->
            if (f.name.startsWith(".")) return@filter false
            val matchesSearch = searchQuery.isBlank() || f.name.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (filterMode) {
                "PDF" -> f.isDirectory || f.extension.equals("pdf", true)
                "NOTES" -> f.isDirectory || f.extension.equals("md", true) || f.extension.equals("txt", true)
                else -> true
            }
            matchesSearch && matchesFilter
        }.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
    }

    Row(modifier = modifier.fillMaxSize().background(cs.surface)) {
        // Left Finder-style Sidebar
        Column(
            modifier = Modifier
                .width(142.dp)
                .fillMaxHeight()
                .background(cs.surfaceVariant.copy(alpha = 0.55f))
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "THƯ MỤC HỌC TẬP",
                color = cs.onSurfaceVariant,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            )
            SidebarPlaceItem("Tài liệu (Docs)", Icons.Default.Folder, currentDir == docsDir) {
                currentDir = docsDir
            }
            SidebarPlaceItem("Tải xuống", Icons.Default.Download, currentDir == downloadDir) {
                currentDir = downloadDir
            }
            SidebarPlaceItem("StudyDesk", Icons.Default.Folder, currentDir == studyBaseDir) {
                currentDir = studyBaseDir
            }
            SidebarPlaceItem("Ghi chú (.md)", Icons.AutoMirrored.Filled.Note, currentDir == notesDir) {
                currentDir = notesDir
            }

            if (pinnedFolders.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "MÔN HỌC ĐÃ GHIM",
                    color = cs.onSurfaceVariant,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
                pinnedFolders.forEach { folderPath ->
                    val f = File(folderPath)
                    if (f.exists()) {
                        SidebarPlaceItem(f.name, Icons.Default.PushPin, currentDir.absolutePath == folderPath) {
                            currentDir = f
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            OutlinedButton(
                onClick = onPickSystemPdf,
                modifier = Modifier.fillMaxWidth().height(30.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp)
            ) {
                Text("Chọn PDF hệ thống", fontSize = 10.sp, maxLines = 1)
            }
        }

        Box(Modifier.width(1.dp).fillMaxHeight().background(cs.outline.copy(alpha = 0.4f)))

        // Right File List Pane
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (!hasAllFilesPermission) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1D4ED8).copy(alpha = 0.2f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Cấp quyền truy cập bộ nhớ 1 lần để duyệt toàn bộ tài liệu học tập.",
                        color = cs.onSurface,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onRequestAllFilesPermission,
                        modifier = Modifier.height(26.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                    ) {
                        Text("Cấp quyền", fontSize = 11.sp)
                    }
                }
            }

            // Top Path & Controls Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .background(cs.surface)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .clickable {
                            currentDir.parentFile?.takeIf { it.canRead() }?.let { currentDir = it }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Lên thư mục cha",
                        tint = cs.onSurface,
                        modifier = Modifier.size(15.dp)
                    )
                }

                Text(
                    text = currentDir.name.ifBlank { currentDir.absolutePath },
                    color = cs.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                // Search field
                Row(
                    modifier = Modifier
                        .width(120.dp)
                        .height(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(cs.surfaceVariant.copy(alpha = 0.7f))
                        .border(0.5.dp, cs.outline.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = cs.onSurface, fontSize = 11.sp),
                        cursorBrush = SolidColor(cs.primary),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Filter pills
                FilterPill("Tất cả", filterMode == "ALL") { filterMode = "ALL" }
                FilterPill("PDF", filterMode == "PDF") { filterMode = "PDF" }
                FilterPill("Notes", filterMode == "NOTES") { filterMode = "NOTES" }

                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .clickable { showNewFolderDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CreateNewFolder,
                        contentDescription = "Tạo thư mục môn học",
                        tint = cs.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Box(Modifier.fillMaxWidth().height(1.dp).background(cs.outline.copy(alpha = 0.35f)))

            if (entries.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Thư mục trống hoặc không có tệp phù hợp.",
                        color = cs.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(entries, key = { it.absolutePath }) { file ->
                        val isPinned = pinnedFolders.contains(file.absolutePath)
                        FileRowItem(
                            file = file,
                            isPinned = isPinned,
                            onClick = {
                                when {
                                    file.isDirectory -> currentDir = file
                                    file.extension.equals("pdf", true) -> onOpenPdf(file)
                                    file.extension.equals("md", true) || file.extension.equals("txt", true) -> onOpenNote(file)
                                    else -> onShowBanner("StudyDesk hỗ trợ mở trực tiếp tệp PDF và Ghi chú (.md/.txt)")
                                }
                            },
                            onPinToggle = if (file.isDirectory) {
                                { onTogglePinFolder(file.absolutePath) }
                            } else null,
                            onDelete = {
                                val deleted = if (file.isDirectory) file.deleteRecursively() else file.delete()
                                if (deleted) {
                                    refreshTick++
                                    onShowBanner("Đã xóa ${file.name}")
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Tạo thư mục môn học mới", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Tên thư mục (VD: Toán 12, Vật Lý)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val clean = newFolderName.trim()
                    if (clean.isNotEmpty()) {
                        val created = File(currentDir, clean).mkdirs()
                        if (created) {
                            refreshTick++
                            onShowBanner("Đã tạo thư mục $clean")
                        }
                    }
                    newFolderName = ""
                    showNewFolderDialog = false
                }) {
                    Text("Tạo")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun SidebarPlaceItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) cs.primary.copy(alpha = 0.2f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) cs.primary else cs.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            color = if (selected) cs.primary else cs.onSurface,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Text(
        text = label,
        color = if (selected) cs.onPrimary else cs.onSurfaceVariant,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (selected) cs.primary else cs.surfaceVariant.copy(alpha = 0.6f))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
private fun FileRowItem(
    file: File,
    isPinned: Boolean,
    onClick: () -> Unit,
    onPinToggle: (() -> Unit)?,
    onDelete: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val (icon, tint) = when {
        file.isDirectory -> Icons.Default.Folder to Color(0xFF38BDF8)
        file.extension.equals("pdf", true) -> Icons.Default.PictureAsPdf to Color(0xFFEF4444)
        file.extension.equals("md", true) || file.extension.equals("txt", true) -> Icons.Default.Description to Color(0xFFA78BFA)
        file.extension.lowercase() in listOf("png", "jpg", "jpeg", "webp") -> Icons.Default.Image to Color(0xFF34D399)
        else -> Icons.Default.Description to cs.onSurfaceVariant
    }
    val dateStr = remember(file.lastModified()) {
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(file.lastModified()))
    }
    val sizeStr = remember(file.length(), file.isDirectory) {
        if (file.isDirectory) "Thư mục"
        else when {
            file.length() >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", file.length() / (1024f * 1024f))
            file.length() >= 1024 -> "${file.length() / 1024} KB"
            else -> "${file.length()} B"
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file.name,
                color = cs.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$sizeStr  •  $dateStr",
                color = cs.onSurfaceVariant,
                fontSize = 10.sp
            )
        }
        if (onPinToggle != null) {
            Icon(
                imageVector = Icons.Default.PushPin,
                contentDescription = "Ghim thư mục môn học",
                tint = if (isPinned) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .size(15.dp)
                    .clickable(onClick = onPinToggle)
            )
        }
        Icon(
            imageVector = Icons.Default.Delete,
            contentDescription = "Xóa",
            tint = cs.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier
                .size(15.dp)
                .clickable(onClick = onDelete)
        )
    }
}
