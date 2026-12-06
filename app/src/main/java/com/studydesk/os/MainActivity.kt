package com.studydesk.os

import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.studydesk.os.apps.chromium.ChromiumWebViewManager
import com.studydesk.os.data.GeminiInjectionEvent
import com.studydesk.os.ui.desktop.MacOsDesktopScreen
import com.studydesk.os.ui.theme.StudyDeskTheme
import com.studydesk.os.viewmodel.DesktopViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: DesktopViewModel by viewModels()
    private lateinit var webViewManager: ChromiumWebViewManager

    private val allFilesPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshStoragePermission()
    }

    private val pdfPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val name = queryDisplayName(uri) ?: "TaiLieu.pdf"
            viewModel.openPdfContentUri(uri, name)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Enforce landscape PC widescreen mode + full immersive desktop canvas
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableImmersiveDesktopBars()

        webViewManager = ChromiumWebViewManager(
            context = this,
            onTabMetaUpdate = { tabId, title, url, loading, progress, back, forward ->
                viewModel.updateBrowserTabMeta(tabId, title, url, loading, progress, back, forward)
            },
            isFocusShieldEnabled = { viewModel.uiState.value.settings.focusShieldEnabled },
            getWhitelistDomains = { viewModel.uiState.value.settings.whitelistDomains },
            getViewportWidthPx = { viewModel.uiState.value.settings.viewportPreset.widthPx },
            getZoomPercent = { viewModel.uiState.value.settings.browserZoomPercent },
            onAllowDomainRequested = { host -> viewModel.addWhitelistDomain(host) },
            onPdfDownloaded = { file -> viewModel.openPdfFile(file) },
            getDownloadsDir = { viewModel.getDownloadsDir() },
            onStatusMessage = { msg -> viewModel.showBanner(msg) }
        )

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val state = viewModel.uiState.value
                when {
                    state.isPdfSnipMode -> viewModel.setPdfSnipMode(false)
                    state.showSettingsDialog -> viewModel.setSettingsDialogVisible(false)
                    state.showPomodoroPopover -> viewModel.dismissPopovers()
                    webViewManager.goBack(state.activeBrowserTabId) -> Unit
                    else -> {
                        viewModel.showDockTemporarily()
                    }
                }
            }
        })

        handleIncomingPdfIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                viewModel.geminiEvents.collect { event ->
                    val targetTabId = viewModel.uiState.value.activeBrowserTabId
                    when (event) {
                        is GeminiInjectionEvent.TextPrompt -> {
                            webViewManager.injectTextPrompt(targetTabId, event.prompt)
                        }
                        is GeminiInjectionEvent.ImageSnip -> {
                            webViewManager.injectImageSnip(targetTabId, event.base64Png, event.caption)
                        }
                    }
                }
            }

            StudyDeskTheme(darkTheme = uiState.settings.isDarkTheme) {
                MacOsDesktopScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    webViewManager = webViewManager,
                    onRequestAllFilesPermission = { requestAllFilesAccess() },
                    onPickSystemPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingPdfIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveDesktopBars()
        viewModel.refreshStoragePermission()
    }

    override fun onDestroy() {
        if (::webViewManager.isInitialized) {
            webViewManager.destroyAll()
        }
        super.onDestroy()
    }

    private fun enableImmersiveDesktopBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:$packageName")
                }
                allFilesPermissionLauncher.launch(intent)
            }.onFailure {
                val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                allFilesPermissionLauncher.launch(fallback)
            }
        }
    }

    private fun handleIncomingPdfIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            val name = queryDisplayName(uri) ?: "TaiLieu.pdf"
            viewModel.openPdfContentUri(uri, name)
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }
}
