package com.studydesk.os.apps.pdf

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.util.Base64
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import com.studydesk.os.data.PdfTab
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.ConcurrentHashMap

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PdfViewerPcApp(
    tabs: List<PdfTab>,
    activeTabId: String,
    isDarkTheme: Boolean,
    isSnipMode: Boolean,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onOpenFileExplorer: () -> Unit,
    onPickSystemPdf: () -> Unit,
    onPageChanged: (String, Int) -> Unit,
    onSendTextToGemini: (String, String) -> Unit,
    onSetSnipMode: (Boolean) -> Unit,
    onSnipCaptured: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val activeTab = tabs.firstOrNull { it.id == activeTabId }
    val pdfRegistry = remember { ConcurrentHashMap<String, PdfTab>() }
    var isViewerReady by remember { mutableStateOf(false) }
    var lastLoadedTabKey by remember { mutableStateOf("") }

    // Keep registry updated with all open PDF tabs for the WebViewAssetLoader PathHandler
    LaunchedEffect(tabs) {
        pdfRegistry.clear()
        tabs.forEach { pdfRegistry[it.id] = it }
    }

    val assetLoader = remember(context) {
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .addPathHandler("/localpdf/", WebViewAssetLoader.PathHandler { path ->
                val tabId = path.removeSuffix(".pdf")
                val tab = pdfRegistry[tabId] ?: return@PathHandler null
                try {
                    val stream = if (tab.isContentUri) {
                        context.contentResolver.openInputStream(Uri.parse(tab.sourceUri))
                    } else {
                        FileInputStream(File(tab.sourceUri))
                    } ?: return@PathHandler null

                    WebResourceResponse(
                        "application/pdf",
                        null,
                        200,
                        "OK",
                        mapOf(
                            "Access-Control-Allow-Origin" to "*",
                            "Cache-Control" to "no-store"
                        ),
                        stream
                    )
                } catch (_: Exception) {
                    null
                }
            })
            .build()
    }

    val pdfWebView = remember(context) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = true
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(true)
                builtInZoomControls = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            addJavascriptInterface(object {
                @JavascriptInterface
                fun onPageChanged(tabId: String, page: Int) {
                    post { onPageChanged(tabId, page) }
                }

                @JavascriptInterface
                fun sendTextToGemini(action: String, text: String) {
                    post { onSendTextToGemini(action, text) }
                }

                @JavascriptInterface
                fun startSnipMode() {
                    post { onSetSnipMode(true) }
                }
            }, "StudyPdfBridge")

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val uri = request?.url ?: return null
                    return assetLoader.shouldInterceptRequest(uri)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    isViewerReady = true
                }
            }
            loadUrl("https://appassets.androidplatform.net/assets/pdfjs/viewer.html")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            (pdfWebView.parent as? ViewGroup)?.removeView(pdfWebView)
            pdfWebView.destroy()
        }
    }

    // Sync Dark/Light UI theme
    LaunchedEffect(isViewerReady, isDarkTheme) {
        if (isViewerReady) {
            pdfWebView.evaluateJavascript("window.setAppTheme($isDarkTheme);", null)
        }
    }

    // Load active PDF tab into PDF.js viewer
    LaunchedEffect(isViewerReady, activeTab?.id, activeTab?.sourceUri) {
        if (isViewerReady && activeTab != null) {
            val key = "${activeTab.id}:${activeTab.sourceUri}"
            if (key != lastLoadedTabKey) {
                lastLoadedTabKey = key
                val url = "https://appassets.androidplatform.net/localpdf/${activeTab.id}.pdf"
                val js = "window.loadPdf(${JSONObject.quote(url)}, ${activeTab.currentPage}, ${JSONObject.quote(activeTab.id)});"
                pdfWebView.evaluateJavascript(js, null)
            }
        }
    }

    Column(modifier = modifier.fillMaxSize().background(cs.surface)) {
        // PC Multi-Tab PDF Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .background(cs.surfaceVariant)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = tab.id == activeTab?.id
                    Row(
                        modifier = Modifier
                            .height(24.dp)
                            .widthIn(min = 95.dp, max = 180.dp)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(if (selected) cs.surface else Color.Transparent)
                            .clickable { onSelectTab(tab.id) }
                            .padding(horizontal = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = tab.title,
                            color = if (selected) cs.onSurface else cs.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Đóng PDF",
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier
                                .size(13.dp)
                                .clickable { onCloseTab(tab.id) }
                        )
                    }
                }
            }

            // Quick open PDF button
            Row(
                modifier = Modifier
                    .height(22.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(cs.primary.copy(alpha = 0.16f))
                    .clickable { onPickSystemPdf() }
                    .padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = "Mở PDF",
                    tint = cs.primary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "Mở PDF",
                    color = cs.primary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Main PDF Content or Empty State
        Box(modifier = Modifier.fillMaxSize()) {
            if (activeTab == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cs.surface)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Trình xem PDF chuẩn PC",
                        color = cs.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Hỗ trợ đa tab, mục lục, xem 2 trang song song, chế độ Đêm và chụp công thức gửi thẳng sang Gemini PC.",
                        color = cs.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onOpenFileExplorer) {
                            Text("Duyệt File Explorer PC", fontSize = 12.sp)
                        }
                        OutlinedButton(onClick = onPickSystemPdf) {
                            Text("Chọn file PDF từ máy", fontSize = 12.sp)
                        }
                    }
                }
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { pdfWebView }
                )

                if (isSnipMode) {
                    FormulaSnipOverlay(
                        onConfirmCrop = { cropRect: Rect ->
                            val base64 = captureAndCropWebView(pdfWebView, cropRect)
                            if (base64 != null) {
                                onSnipCaptured(base64)
                            } else {
                                onSetSnipMode(false)
                            }
                        },
                        onCancel = { onSetSnipMode(false) }
                    )
                }
            }
        }
    }
}

private fun captureAndCropWebView(webView: WebView, cropRect: Rect): String? {
    return try {
        val w = webView.width
        val h = webView.height
        if (w <= 0 || h <= 0) return null
        val fullBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(fullBitmap)
        webView.draw(canvas)

        val left = cropRect.left.toInt().coerceIn(0, w - 1)
        val top = cropRect.top.toInt().coerceIn(0, h - 1)
        val width = cropRect.width.toInt().coerceIn(1, w - left)
        val height = cropRect.height.toInt().coerceIn(1, h - top)

        val cropped = Bitmap.createBitmap(fullBitmap, left, top, width, height)
        fullBitmap.recycle()

        val baos = ByteArrayOutputStream()
        cropped.compress(Bitmap.CompressFormat.PNG, 95, baos)
        cropped.recycle()
        Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}
