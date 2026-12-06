package com.studydesk.os.apps.chromium

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.util.Base64
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class ChromiumWebViewManager(
    private val context: Context,
    private val onTabMetaUpdate: (
        tabId: String,
        title: String?,
        url: String?,
        isLoading: Boolean?,
        progress: Int?,
        canGoBack: Boolean?,
        canGoForward: Boolean?
    ) -> Unit,
    private val isFocusShieldEnabled: () -> Boolean,
    private val getWhitelistDomains: () -> List<String>,
    private val getViewportWidthPx: () -> Int,
    private val getZoomPercent: () -> Int,
    private val onAllowDomainRequested: (String) -> Unit,
    private val onPdfDownloaded: (File) -> Unit,
    private val getDownloadsDir: () -> File,
    private val onStatusMessage: (String) -> Unit
) {

    companion object {
        // Pure Desktop Linux Chrome UA (no "; wv" token so Google OAuth & Gemini Desktop work seamlessly)
        const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val MAX_LIVE_WEBVIEWS = 4
    }

    private val webViews = LinkedHashMap<String, WebView>(8, 0.75f, true)

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(tabId: String, initialUrl: String): WebView {
        webViews[tabId]?.let { existing ->
            (existing.parent as? ViewGroup)?.removeView(existing)
            return existing
        }

        evictOldestIfNeeded()

        val webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                userAgentString = DESKTOP_USER_AGENT
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = true
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                cacheMode = WebSettings.LOAD_DEFAULT
                allowFileAccess = true
                allowContentAccess = true
            }

            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(this@apply, true)
            }

            addJavascriptInterface(object {
                @JavascriptInterface
                fun allowDomain(host: String) {
                    post {
                        onAllowDomainRequested(host)
                        loadUrl("https://$host")
                    }
                }
            }, "StudyFocusBridge")

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return false
                    val urlStr = uri.toString()
                    val scheme = uri.scheme?.lowercase() ?: ""
                    if (scheme != "http" && scheme != "https") {
                        return true
                    }
                    if (isFocusShieldEnabled() && !isUrlAllowed(uri, getWhitelistDomains())) {
                        val host = uri.host ?: urlStr
                        view?.loadDataWithBaseURL(
                            null,
                            buildBlockedHtml(host, urlStr),
                            "text/html",
                            "UTF-8",
                            null
                        )
                        return true
                    }
                    return false
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    onTabMetaUpdate(
                        tabId,
                        view?.title?.takeIf { it.isNotBlank() },
                        url,
                        true,
                        15,
                        view?.canGoBack() ?: false,
                        view?.canGoForward() ?: false
                    )
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    view?.let { applyDesktopViewport(it) }
                    CookieManager.getInstance().flush()
                    onTabMetaUpdate(
                        tabId,
                        view?.title?.takeIf { it.isNotBlank() },
                        url,
                        false,
                        100,
                        view?.canGoBack() ?: false,
                        view?.canGoForward() ?: false
                    )
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    onTabMetaUpdate(
                        tabId,
                        null,
                        null,
                        newProgress < 100,
                        newProgress,
                        view?.canGoBack() ?: false,
                        view?.canGoForward() ?: false
                    )
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) {
                        onTabMetaUpdate(tabId, title, null, null, null, null, null)
                    }
                }

                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?
                ): Boolean {
                    // Handle OAuth & target="_blank" links cleanly inside the same desktop tab
                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                    val tempWebView = WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.userAgentString = DESKTOP_USER_AGENT
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                v: WebView?,
                                req: WebResourceRequest?
                            ): Boolean {
                                val targetUrl = req?.url?.toString()
                                if (!targetUrl.isNullOrBlank()) {
                                    view?.loadUrl(targetUrl)
                                }
                                v?.destroy()
                                return true
                            }
                        }
                    }
                    transport.webView = tempWebView
                    resultMsg.sendToTarget()
                    return true
                }
            }

            setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                if (mimetype.equals("application/pdf", ignoreCase = true) ||
                    url.lowercase().substringBefore("?").endsWith(".pdf")
                ) {
                    downloadPdfAndOpen(url, userAgent, contentDisposition, mimetype)
                } else {
                    onStatusMessage("StudyDesk hỗ trợ tải trực tiếp tài liệu PDF")
                }
            }
        }

        webViews[tabId] = webView
        webView.loadUrl(initialUrl)
        return webView
    }

    fun navigate(tabId: String, rawInput: String) {
        val wv = webViews[tabId] ?: return
        val trimmed = rawInput.trim()
        val finalUrl = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${Uri.encode(trimmed)}"
        }
        val uri = Uri.parse(finalUrl)
        if (isFocusShieldEnabled() && !isUrlAllowed(uri, getWhitelistDomains())) {
            val host = uri.host ?: finalUrl
            wv.loadDataWithBaseURL(null, buildBlockedHtml(host, finalUrl), "text/html", "UTF-8", null)
            return
        }
        wv.loadUrl(finalUrl)
    }

    fun goBack(tabId: String): Boolean {
        val wv = webViews[tabId] ?: return false
        if (wv.canGoBack()) {
            wv.goBack()
            return true
        }
        return false
    }

    fun goForward(tabId: String) {
        webViews[tabId]?.takeIf { it.canGoForward() }?.goForward()
    }

    fun reload(tabId: String) {
        webViews[tabId]?.reload()
    }

    fun applyDesktopViewportToAll() {
        webViews.values.forEach { applyDesktopViewport(it) }
    }

    fun applyDesktopViewport(webView: WebView) {
        val targetWidth = getViewportWidthPx()
        val zoomPercent = getZoomPercent()
        val viewWidthPx = webView.width.takeIf { it > 100 } ?: 960
        // Scale desktop viewport to fit current window pane cleanly, adjusted by user zoom
        val baseScale = (viewWidthPx.toFloat() / targetWidth.toFloat()) * 100f
        val finalScale = (baseScale * (zoomPercent / 100f)).toInt().coerceIn(30, 220)
        webView.setInitialScale(finalScale)

        val scaleStr = String.format(java.util.Locale.US, "%.3f", finalScale / 100f)
        val js = """
            (function() {
              try {
                var meta = document.querySelector('meta[name="viewport"]');
                if (!meta) {
                  meta = document.createElement('meta');
                  meta.name = 'viewport';
                  document.head.appendChild(meta);
                }
                meta.setAttribute('content', 'width=$targetWidth, initial-scale=$scaleStr, maximum-scale=3.0, user-scalable=yes');
              } catch(e) {}
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    fun injectTextPrompt(tabId: String, prompt: String) {
        val wv = webViews[tabId] ?: return
        val escaped = JSONObject.quote(prompt)
        val js = """
            (function() {
              var text = $escaped;
              var selectors = [
                'rich-textarea .ql-editor',
                'div.ql-editor[contenteditable="true"]',
                'div[contenteditable="true"][role="textbox"]',
                'textarea[aria-label]',
                'textarea'
              ];
              var el = null;
              for (var i = 0; i < selectors.length; i++) {
                el = document.querySelector(selectors[i]);
                if (el) break;
              }
              if (!el) return 'NOT_FOUND';
              el.focus();
              if (el.tagName === 'TEXTAREA' || el.tagName === 'INPUT') {
                el.value = text;
                el.dispatchEvent(new Event('input', { bubbles: true }));
              } else {
                try {
                  document.execCommand('selectAll', false, null);
                  document.execCommand('insertText', false, text);
                } catch(e) {
                  el.innerText = text;
                  el.dispatchEvent(new InputEvent('input', { bubbles: true, data: text }));
                }
              }
              return 'OK';
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
    }

    fun injectImageSnip(tabId: String, base64Png: String, caption: String) {
        // Also copy PNG image to Android Clipboard via FileProvider as reliable 1-tap paste fallback
        runCatching {
            val bytes = Base64.decode(base64Png, Base64.DEFAULT)
            val snipDir = File(context.cacheDir, "snips").apply { mkdirs() }
            val imgFile = File(snipDir, "formula_snip_${System.currentTimeMillis()}.png")
            imgFile.writeBytes(bytes)
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                imgFile
            )
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newUri(context.contentResolver, "StudyDesk Formula", contentUri))
        }

        val wv = webViews[tabId] ?: return
        val escapedB64 = JSONObject.quote(base64Png)
        val escapedCaption = JSONObject.quote(caption)
        val js = """
            (function() {
              try {
                var b64 = $escapedB64;
                var byteChars = atob(b64);
                var byteNums = new Array(byteChars.length);
                for (var i = 0; i < byteChars.length; i++) byteNums[i] = byteChars.charCodeAt(i);
                var blob = new Blob([new Uint8Array(byteNums)], { type: 'image/png' });
                var file = new File([blob], 'formula_snip.png', { type: 'image/png' });
                var dt = new DataTransfer();
                dt.items.add(file);

                var selectors = [
                  'rich-textarea .ql-editor',
                  'div.ql-editor[contenteditable="true"]',
                  'div[contenteditable="true"][role="textbox"]',
                  'textarea'
                ];
                var el = null;
                for (var j = 0; j < selectors.length; j++) {
                  el = document.querySelector(selectors[j]);
                  if (el) break;
                }
                if (!el) return 'NO_EDITOR';
                el.focus();
                var pasteEvent = new ClipboardEvent('paste', {
                  bubbles: true,
                  cancelable: true,
                  clipboardData: dt
                });
                el.dispatchEvent(pasteEvent);

                setTimeout(function() {
                  try {
                    document.execCommand('insertText', false, $escapedCaption);
                  } catch(_) {}
                }, 250);
                return 'OK';
              } catch(err) {
                return 'ERR:' + err.message;
              }
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
    }

    fun destroyTab(tabId: String) {
        webViews.remove(tabId)?.let { wv ->
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
    }

    fun destroyAll() {
        webViews.values.forEach { wv ->
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
        webViews.clear()
    }

    private fun evictOldestIfNeeded() {
        while (webViews.size >= MAX_LIVE_WEBVIEWS) {
            val oldestKey = webViews.keys.firstOrNull() ?: break
            destroyTab(oldestKey)
        }
    }

    private fun isUrlAllowed(uri: Uri, whitelist: List<String>): Boolean {
        val host = uri.host?.lowercase() ?: return true
        // Essential auth / CDN infrastructure so Gemini & study sites render cleanly
        val infraDomains = listOf(
            "accounts.google.com",
            "accounts.youtube.com",
            "gstatic.com",
            "googleapis.com",
            "googleusercontent.com",
            "cdn.jsdelivr.net",
            "cdnjs.cloudflare.com"
        )
        val combined = whitelist + infraDomains
        return combined.any { allowed ->
            val clean = allowed.lowercase().trim()
            clean.isNotEmpty() && (host == clean || host.endsWith(".$clean"))
        }
    }

    private fun downloadPdfAndOpen(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimetype: String?
    ) {
        onStatusMessage("Đang tải tài liệu PDF...")
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val fileName = URLUtil.guessFileName(url, contentDisposition, mimetype)
                    .let { if (it.endsWith(".pdf", true)) it else "$it.pdf" }
                val destFile = File(getDownloadsDir(), fileName)
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", userAgent ?: DESKTOP_USER_AGENT)
                    CookieManager.getInstance().getCookie(url)?.let {
                        setRequestProperty("Cookie", it)
                    }
                    connectTimeout = 15000
                    readTimeout = 30000
                }
                conn.inputStream.use { input ->
                    destFile.outputStream().use { output -> input.copyTo(output) }
                }
                withContext(Dispatchers.Main) {
                    onStatusMessage("Đã tải: $fileName")
                    onPdfDownloaded(destFile)
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) {
                    onStatusMessage("Không thể tải PDF: ${err.message}")
                }
            }
        }
    }

    private fun buildBlockedHtml(host: String, fullUrl: String): String {
        val safeHost = host.replace("<", "").replace(">", "")
        val safeUrl = fullUrl.replace("<", "").replace(">", "")
        return """
            <!DOCTYPE html>
            <html lang="vi">
            <head>
            <meta charset="UTF-8"/>
            <style>
              body {
                margin: 0; height: 100vh; display: flex; align-items: center; justify-content: center;
                background: #0f172a; color: #e2e8f0;
                font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
              }
              .card {
                background: #1e293b; border: 1px solid #334155; border-radius: 14px;
                padding: 28px 34px; max-width: 480px; text-align: center;
                box-shadow: 0 12px 32px rgba(0,0,0,0.4);
              }
              h2 { margin: 0 0 8px; color: #60a5fa; font-size: 20px; }
              p { color: #94a3b8; font-size: 13.5px; line-height: 1.5; margin: 8px 0; }
              .host { color: #f8fafc; font-weight: 700; background: #0f172a; padding: 4px 10px; border-radius: 6px; display: inline-block; margin: 6px 0; }
              .btns { margin-top: 18px; display: flex; gap: 10px; justify-content: center; }
              button {
                border: none; border-radius: 8px; padding: 9px 16px; font-size: 13px;
                font-weight: 600; cursor: pointer;
              }
              .btn-primary { background: #3b82f6; color: #fff; }
              .btn-ghost { background: #334155; color: #e2e8f0; }
            </style>
            </head>
            <body>
              <div class="card">
                <h2>🛡️ Chế độ Tập trung Học tập</h2>
                <p>Trang web này không nằm trong danh sách học tập (Whitelist):</p>
                <div class="host">$safeHost</div>
                <p style="font-size:11.5px;word-break:break-all;">$safeUrl</p>
                <div class="btns">
                  <button class="btn-primary" onclick="location.href='https://gemini.google.com/app'">Quay về Gemini PC</button>
                  <button class="btn-ghost" onclick="StudyFocusBridge.allowDomain('$safeHost')">Thêm vào web học tập</button>
                </div>
              </div>
            </body>
            </html>
        """.trimIndent()
    }
}
