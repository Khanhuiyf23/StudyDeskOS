package com.studydesk.os.apps.notes

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import com.studydesk.os.data.NoteDocument
import org.json.JSONObject
import java.io.File

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun StudyNotesPcApp(
    notesList: List<NoteDocument>,
    activeNotePath: String?,
    activeNoteContent: String,
    isDarkTheme: Boolean,
    onCreateNote: (String) -> Unit,
    onOpenNote: (File) -> Unit,
    onSaveContent: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var showSidebar by remember { mutableStateOf(true) }
    var isEditorReady by remember { mutableStateOf(false) }
    var lastLoadedNotePath by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newNoteName by remember { mutableStateOf("") }

    val assetLoader = remember(context) {
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .build()
    }

    val notesWebView = remember(context) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = true
            }
            addJavascriptInterface(object {
                @JavascriptInterface
                fun onContentChanged(markdown: String) {
                    post { onSaveContent(markdown) }
                }
            }, "StudyNotesBridge")

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    return request?.url?.let { assetLoader.shouldInterceptRequest(it) }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    isEditorReady = true
                }
            }
            loadUrl("https://appassets.androidplatform.net/assets/notes/editor.html")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            (notesWebView.parent as? ViewGroup)?.removeView(notesWebView)
            notesWebView.destroy()
        }
    }

    LaunchedEffect(isEditorReady, isDarkTheme) {
        if (isEditorReady) {
            notesWebView.evaluateJavascript("window.setAppTheme($isDarkTheme);", null)
        }
    }

    LaunchedEffect(isEditorReady, activeNotePath) {
        if (isEditorReady && activeNotePath != null && activeNotePath != lastLoadedNotePath) {
            lastLoadedNotePath = activeNotePath
            val js = "window.setDocument(${JSONObject.quote(activeNoteContent)});"
            notesWebView.evaluateJavascript(js, null)
        }
    }

    Row(modifier = modifier.fillMaxSize().background(cs.surface)) {
        if (showSidebar) {
            Column(
                modifier = Modifier
                    .width(148.dp)
                    .fillMaxHeight()
                    .background(cs.surfaceVariant.copy(alpha = 0.55f))
                    .padding(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "GHI CHÚ (.MD)",
                        color = cs.onSurfaceVariant,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(cs.primary.copy(alpha = 0.2f))
                            .clickable { showCreateDialog = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, "Tạo ghi chú", tint = cs.primary, modifier = Modifier.size(14.dp))
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    items(notesList, key = { it.path }) { doc ->
                        val selected = doc.path == activeNotePath
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) cs.primary.copy(alpha = 0.2f) else Color.Transparent)
                                .clickable { onOpenNote(File(doc.path)) }
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = if (selected) cs.primary else cs.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = doc.name.removeSuffix(".md"),
                                color = if (selected) cs.primary else cs.onSurface,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (notesList.size > 1) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Xóa",
                                    tint = cs.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .size(13.dp)
                                        .clickable { onDeleteNote(doc.path) }
                                )
                            }
                        }
                    }
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(cs.outline.copy(alpha = 0.4f)))
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            // Compact note header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(cs.surface)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { showSidebar = !showSidebar },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Menu, "Ẩn/Hiện danh sách", tint = cs.onSurfaceVariant, modifier = Modifier.size(14.dp))
                }
                Text(
                    text = activeNotePath?.let { File(it).name } ?: "Chưa chọn ghi chú",
                    color = cs.onSurface,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Tự động lưu",
                    color = Color(0xFF22C55E),
                    fontSize = 10.sp
                )
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(cs.outline.copy(alpha = 0.35f)))

            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { notesWebView }
            )
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Tạo ghi chú học tập mới", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newNoteName,
                    onValueChange = { newNoteName = it },
                    label = { Text("Tên ghi chú (VD: Chuong1_DaoDong)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onCreateNote(newNoteName.ifBlank { "GhiChuMoi" })
                    newNoteName = ""
                    showCreateDialog = false
                }) { Text("Tạo") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Hủy") }
            }
        )
    }
}
