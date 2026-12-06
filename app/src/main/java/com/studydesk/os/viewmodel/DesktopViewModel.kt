package com.studydesk.os.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.studydesk.os.data.BrowserTab
import com.studydesk.os.data.DEFAULT_STUDY_WHITELIST
import com.studydesk.os.data.DesktopAppId
import com.studydesk.os.data.DesktopSettings
import com.studydesk.os.data.FocusedPane
import com.studydesk.os.data.GeminiInjectionEvent
import com.studydesk.os.data.NoteDocument
import com.studydesk.os.data.PcViewportPreset
import com.studydesk.os.data.PdfTab
import com.studydesk.os.data.PomodoroState
import com.studydesk.os.data.StudyBookmark
import com.studydesk.os.data.StudyPreferencesRepository
import com.studydesk.os.data.WorkspaceMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DesktopUiState(
    val leftApp: DesktopAppId = DesktopAppId.PDF_VIEWER,
    val rightApp: DesktopAppId = DesktopAppId.CHROMIUM,
    val workspaceMode: WorkspaceMode = WorkspaceMode.SPLIT,
    val focusedPane: FocusedPane = FocusedPane.RIGHT,
    val splitRatio: Float = 0.50f,
    val isDockVisible: Boolean = true,
    val showCalculator: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val showPomodoroPopover: Boolean = false,
    val virtualMouseEnabled: Boolean = false,
    val isPdfSnipMode: Boolean = false,
    val hasAllFilesPermission: Boolean = false,
    val statusBanner: String? = null,

    // Chromium PC state
    val browserTabs: List<BrowserTab> = listOf(
        BrowserTab(title = "Gemini PC", url = "https://gemini.google.com/app")
    ),
    val activeBrowserTabId: String = "",

    // PDF PC state
    val pdfTabs: List<PdfTab> = emptyList(),
    val activePdfTabId: String = "",

    // Study Notes state
    val notesList: List<NoteDocument> = emptyList(),
    val activeNotePath: String? = null,
    val activeNoteContent: String = "",

    // Settings & Pomodoro
    val settings: DesktopSettings = DesktopSettings(),
    val pomodoro: PomodoroState = PomodoroState()
)

class DesktopViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = StudyPreferencesRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(
        DesktopUiState().let { initial ->
            initial.copy(activeBrowserTabId = initial.browserTabs.first().id)
        }
    )
    val uiState: StateFlow<DesktopUiState> = _uiState.asStateFlow()

    private val _geminiEvents = MutableSharedFlow<GeminiInjectionEvent>(extraBufferCapacity = 4)
    val geminiEvents: SharedFlow<GeminiInjectionEvent> = _geminiEvents.asSharedFlow()

    private var pomodoroJob: Job? = null
    private var dockAutoHideJob: Job? = null
    private var bannerJob: Job? = null

    init {
        refreshStoragePermission()
        observePreferences()
        refreshNotesList()
        scheduleDockAutoHide()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            repo.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            repo.todayStatsFlow.collect { (minutes, sessions) ->
                _uiState.update {
                    it.copy(
                        pomodoro = it.pomodoro.copy(
                            todayFocusMinutes = minutes,
                            completedSessionsToday = sessions
                        )
                    )
                }
            }
        }
    }

    fun refreshStoragePermission() {
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
        _uiState.update { it.copy(hasAllFilesPermission = granted) }
        if (granted) {
            ensureStudyFoldersExist()
            refreshNotesList()
        }
    }

    fun getStudyBaseDir(): File {
        val docs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        val studyDir = File(docs, "StudyDesk")
        return if (studyDir.exists() || studyDir.mkdirs()) {
            studyDir
        } else {
            File(getApplication<Application>().filesDir, "StudyDesk").apply { mkdirs() }
        }
    }

    fun getNotesDir(): File = File(getStudyBaseDir(), "Notes").apply { mkdirs() }

    fun getDownloadsDir(): File = File(getStudyBaseDir(), "Downloads").apply { mkdirs() }

    private fun ensureStudyFoldersExist() {
        runCatching {
            getStudyBaseDir().mkdirs()
            getNotesDir().mkdirs()
            getDownloadsDir().mkdirs()
        }
    }

    fun showBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
        bannerJob?.cancel()
        bannerJob = viewModelScope.launch {
            delay(3200)
            _uiState.update { it.copy(statusBanner = null) }
        }
    }

    // === Workspace & macOS Dock Controls ===

    fun setWorkspaceMode(mode: WorkspaceMode) {
        _uiState.update { it.copy(workspaceMode = mode) }
    }

    fun toggleMaximizePane(pane: FocusedPane) {
        _uiState.update { state ->
            val nextMode = when (pane) {
                FocusedPane.LEFT -> if (state.workspaceMode == WorkspaceMode.FULL_LEFT) WorkspaceMode.SPLIT else WorkspaceMode.FULL_LEFT
                FocusedPane.RIGHT -> if (state.workspaceMode == WorkspaceMode.FULL_RIGHT) WorkspaceMode.SPLIT else WorkspaceMode.FULL_RIGHT
            }
            state.copy(workspaceMode = nextMode, focusedPane = pane)
        }
    }

    fun swapPanes() {
        _uiState.update { state ->
            state.copy(
                leftApp = state.rightApp,
                rightApp = state.leftApp,
                splitRatio = 1f - state.splitRatio
            )
        }
    }

    fun updateSplitRatio(ratio: Float) {
        _uiState.update { it.copy(splitRatio = ratio.coerceIn(0.25f, 0.75f)) }
    }

    fun focusPane(pane: FocusedPane) {
        _uiState.update { it.copy(focusedPane = pane) }
    }

    fun openAppFromDock(appId: DesktopAppId) {
        when (appId) {
            DesktopAppId.CALCULATOR -> {
                _uiState.update { it.copy(showCalculator = !it.showCalculator) }
                return
            }
            DesktopAppId.SETTINGS -> {
                _uiState.update { it.copy(showSettingsDialog = true) }
                return
            }
            else -> Unit
        }

        _uiState.update { state ->
            when {
                state.leftApp == appId -> {
                    val mode = if (state.workspaceMode == WorkspaceMode.FULL_RIGHT) WorkspaceMode.SPLIT else state.workspaceMode
                    state.copy(focusedPane = FocusedPane.LEFT, workspaceMode = mode)
                }
                state.rightApp == appId -> {
                    val mode = if (state.workspaceMode == WorkspaceMode.FULL_LEFT) WorkspaceMode.SPLIT else state.workspaceMode
                    state.copy(focusedPane = FocusedPane.RIGHT, workspaceMode = mode)
                }
                else -> {
                    // Place into the focused pane (or left pane for PDF/Files, right pane for Chromium/Notes)
                    val targetLeft = appId == DesktopAppId.PDF_VIEWER || appId == DesktopAppId.FILE_EXPLORER
                    if (targetLeft) {
                        state.copy(
                            leftApp = appId,
                            focusedPane = FocusedPane.LEFT,
                            workspaceMode = if (state.workspaceMode == WorkspaceMode.FULL_RIGHT) WorkspaceMode.SPLIT else state.workspaceMode
                        )
                    } else {
                        state.copy(
                            rightApp = appId,
                            focusedPane = FocusedPane.RIGHT,
                            workspaceMode = if (state.workspaceMode == WorkspaceMode.FULL_LEFT) WorkspaceMode.SPLIT else state.workspaceMode
                        )
                    }
                }
            }
        }
        scheduleDockAutoHide()
    }

    fun showDockTemporarily() {
        _uiState.update { it.copy(isDockVisible = true) }
        scheduleDockAutoHide()
    }

    fun hideDock() {
        dockAutoHideJob?.cancel()
        _uiState.update { it.copy(isDockVisible = false) }
    }

    private fun scheduleDockAutoHide() {
        dockAutoHideJob?.cancel()
        dockAutoHideJob = viewModelScope.launch {
            delay(5000)
            _uiState.update { it.copy(isDockVisible = false) }
        }
    }

    fun toggleVirtualMouse() {
        _uiState.update { it.copy(virtualMouseEnabled = !it.virtualMouseEnabled) }
    }

    fun toggleCalculator() {
        _uiState.update { it.copy(showCalculator = !it.showCalculator) }
    }

    fun setSettingsDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showSettingsDialog = visible) }
    }

    fun togglePomodoroPopover() {
        _uiState.update { it.copy(showPomodoroPopover = !it.showPomodoroPopover) }
    }

    fun dismissPopovers() {
        _uiState.update { it.copy(showPomodoroPopover = false) }
    }

    // === Desktop Settings ===

    fun toggleDarkTheme() {
        val next = !_uiState.value.settings.isDarkTheme
        viewModelScope.launch { repo.setDarkTheme(next) }
    }

    fun toggleFocusShield() {
        val next = !_uiState.value.settings.focusShieldEnabled
        viewModelScope.launch { repo.setFocusShield(next) }
        showBanner(if (next) "Đã bật Chế độ Tập trung học tập" else "Đã tắt bộ lọc Whitelist")
    }

    fun setViewportPreset(preset: PcViewportPreset) {
        viewModelScope.launch { repo.setViewportPreset(preset) }
        showBanner("Bản rộng PC: ${preset.label}")
    }

    fun setBrowserZoom(zoom: Int) {
        viewModelScope.launch { repo.setBrowserZoom(zoom) }
    }

    fun toggleBookmarksBar() {
        val next = !_uiState.value.settings.showBookmarksBar
        viewModelScope.launch { repo.setShowBookmarksBar(next) }
    }

    fun addWhitelistDomain(rawDomain: String) {
        val cleaned = rawDomain.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .lowercase()
        if (cleaned.isBlank() || !cleaned.contains(".")) return
        val updated = (_uiState.value.settings.whitelistDomains + cleaned).distinct()
        viewModelScope.launch { repo.saveWhitelist(updated) }
        showBanner("Đã thêm $cleaned vào Whitelist học tập")
    }

    fun removeWhitelistDomain(domain: String) {
        val updated = _uiState.value.settings.whitelistDomains.filterNot { it == domain }
        viewModelScope.launch { repo.saveWhitelist(updated) }
    }

    fun resetWhitelistDefaults() {
        viewModelScope.launch { repo.saveWhitelist(DEFAULT_STUDY_WHITELIST) }
        showBanner("Đã khôi phục Whitelist học tập mặc định")
    }

    fun addBookmark(title: String, url: String) {
        if (url.isBlank()) return
        val cleanTitle = title.ifBlank { url.removePrefix("https://").substringBefore("/") }
        val current = _uiState.value.settings.bookmarks
        if (current.any { it.url == url }) return
        viewModelScope.launch { repo.saveBookmarks(current + StudyBookmark(cleanTitle, url)) }
        showBanner("Đã lưu dấu trang: $cleanTitle")
    }

    fun removeBookmark(url: String) {
        val updated = _uiState.value.settings.bookmarks.filterNot { it.url == url }
        viewModelScope.launch { repo.saveBookmarks(updated) }
    }

    fun togglePinFolder(path: String) {
        val current = _uiState.value.settings.pinnedFolders
        val updated = if (current.contains(path)) current - path else current + path
        viewModelScope.launch { repo.savePinnedFolders(updated) }
    }

    // === Chromium PC Tab Management ===

    fun addBrowserTab(url: String = "https://gemini.google.com/app", title: String = "Tab mới") {
        val newTab = BrowserTab(title = title, url = url)
        _uiState.update { state ->
            state.copy(
                browserTabs = state.browserTabs + newTab,
                activeBrowserTabId = newTab.id
            )
        }
    }

    fun selectBrowserTab(tabId: String) {
        _uiState.update { it.copy(activeBrowserTabId = tabId) }
    }

    fun closeBrowserTab(tabId: String) {
        _uiState.update { state ->
            val remaining = state.browserTabs.filterNot { it.id == tabId }
            if (remaining.isEmpty()) {
                val fresh = BrowserTab(title = "Gemini PC", url = "https://gemini.google.com/app")
                state.copy(browserTabs = listOf(fresh), activeBrowserTabId = fresh.id)
            } else {
                val nextActive = if (state.activeBrowserTabId == tabId) remaining.last().id else state.activeBrowserTabId
                state.copy(browserTabs = remaining, activeBrowserTabId = nextActive)
            }
        }
    }

    fun updateBrowserTabMeta(
        tabId: String,
        title: String? = null,
        url: String? = null,
        isLoading: Boolean? = null,
        progress: Int? = null,
        canGoBack: Boolean? = null,
        canGoForward: Boolean? = null
    ) {
        _uiState.update { state ->
            state.copy(
                browserTabs = state.browserTabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            title = title ?: tab.title,
                            url = url ?: tab.url,
                            isLoading = isLoading ?: tab.isLoading,
                            progress = progress ?: tab.progress,
                            canGoBack = canGoBack ?: tab.canGoBack,
                            canGoForward = canGoForward ?: tab.canGoForward
                        )
                    } else tab
                }
            )
        }
    }

    // === PDF Viewer PC & Gemini Bridge ===

    fun openPdfFile(file: File) {
        if (!file.exists()) {
            showBanner("Không tìm thấy tệp PDF")
            return
        }
        val path = file.absolutePath
        val existing = _uiState.value.pdfTabs.firstOrNull { it.sourceUri == path }
        if (existing != null) {
            _uiState.update { state ->
                state.copy(
                    activePdfTabId = existing.id,
                    leftApp = DesktopAppId.PDF_VIEWER,
                    focusedPane = FocusedPane.LEFT,
                    workspaceMode = if (state.workspaceMode == WorkspaceMode.FULL_RIGHT) WorkspaceMode.SPLIT else state.workspaceMode
                )
            }
            return
        }
        val savedPage = _uiState.value.settings.pdfProgressMap[path] ?: 1
        val tab = PdfTab(
            title = file.name,
            sourceUri = path,
            isContentUri = false,
            currentPage = savedPage
        )
        _uiState.update { state ->
            state.copy(
                pdfTabs = state.pdfTabs + tab,
                activePdfTabId = tab.id,
                leftApp = DesktopAppId.PDF_VIEWER,
                focusedPane = FocusedPane.LEFT,
                workspaceMode = if (state.workspaceMode == WorkspaceMode.FULL_RIGHT) WorkspaceMode.SPLIT else state.workspaceMode
            )
        }
    }

    fun openPdfContentUri(uri: Uri, displayName: String) {
        val uriStr = uri.toString()
        val existing = _uiState.value.pdfTabs.firstOrNull { it.sourceUri == uriStr }
        if (existing != null) {
            _uiState.update { state ->
                state.copy(
                    activePdfTabId = existing.id,
                    leftApp = DesktopAppId.PDF_VIEWER,
                    focusedPane = FocusedPane.LEFT,
                    workspaceMode = if (state.workspaceMode == WorkspaceMode.FULL_RIGHT) WorkspaceMode.SPLIT else state.workspaceMode
                )
            }
            return
        }
        val savedPage = _uiState.value.settings.pdfProgressMap[uriStr] ?: 1
        val tab = PdfTab(
            title = displayName,
            sourceUri = uriStr,
            isContentUri = true,
            currentPage = savedPage
        )
        _uiState.update { state ->
            state.copy(
                pdfTabs = state.pdfTabs + tab,
                activePdfTabId = tab.id,
                leftApp = DesktopAppId.PDF_VIEWER,
                focusedPane = FocusedPane.LEFT,
                workspaceMode = if (state.workspaceMode == WorkspaceMode.FULL_RIGHT) WorkspaceMode.SPLIT else state.workspaceMode
            )
        }
    }

    fun selectPdfTab(tabId: String) {
        _uiState.update { it.copy(activePdfTabId = tabId) }
    }

    fun closePdfTab(tabId: String) {
        _uiState.update { state ->
            val remaining = state.pdfTabs.filterNot { it.id == tabId }
            val nextActive = if (state.activePdfTabId == tabId) remaining.lastOrNull()?.id ?: "" else state.activePdfTabId
            state.copy(pdfTabs = remaining, activePdfTabId = nextActive)
        }
    }

    fun onPdfPageChanged(tabId: String, page: Int) {
        val tab = _uiState.value.pdfTabs.firstOrNull { it.id == tabId } ?: return
        _uiState.update { state ->
            state.copy(
                pdfTabs = state.pdfTabs.map { if (it.id == tabId) it.copy(currentPage = page) else it }
            )
        }
        viewModelScope.launch { repo.savePdfPage(tab.sourceUri, page) }
    }

    fun setPdfSnipMode(enabled: Boolean) {
        _uiState.update { it.copy(isPdfSnipMode = enabled) }
    }

    fun sendTextToGemini(actionLabel: String, selectedText: String) {
        val formattedPrompt = "$actionLabel:\n\n\"$selectedText\""
        copyTextToClipboard(formattedPrompt)
        ensureGeminiPaneVisible()
        viewModelScope.launch {
            delay(180)
            _geminiEvents.emit(GeminiInjectionEvent.TextPrompt(formattedPrompt))
        }
        showBanner("Đã gửi sang Gemini PC (và sao chép vào Clipboard)")
    }

    fun sendSnipImageToGemini(base64Png: String) {
        _uiState.update { it.copy(isPdfSnipMode = false) }
        ensureGeminiPaneVisible()
        viewModelScope.launch {
            delay(220)
            _geminiEvents.emit(GeminiInjectionEvent.ImageSnip(base64Png))
        }
        showBanner("Đã gửi ảnh công thức sang Gemini PC (đã lưu sẵn Clipboard dự phòng)")
    }

    private fun ensureGeminiPaneVisible() {
        _uiState.update { state ->
            val geminiTab = state.browserTabs.firstOrNull { it.url.contains("gemini.google.com") }
            val tabs = if (geminiTab != null) state.browserTabs else state.browserTabs + BrowserTab(
                title = "Gemini PC",
                url = "https://gemini.google.com/app"
            )
            val targetTabId = geminiTab?.id ?: tabs.last().id
            val nextRight = if (state.leftApp == DesktopAppId.CHROMIUM) state.rightApp else DesktopAppId.CHROMIUM
            state.copy(
                rightApp = nextRight,
                workspaceMode = WorkspaceMode.SPLIT,
                focusedPane = if (state.leftApp == DesktopAppId.CHROMIUM) FocusedPane.LEFT else FocusedPane.RIGHT,
                browserTabs = tabs,
                activeBrowserTabId = targetTabId
            )
        }
    }

    private fun copyTextToClipboard(text: String) {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("StudyDesk Prompt", text))
    }

    // === Study Notes (Markdown + LaTeX) ===

    fun refreshNotesList() {
        val dir = getNotesDir()
        val files = dir.listFiles { f ->
            f.isFile && (f.extension.equals("md", true) || f.extension.equals("txt", true))
        }?.sortedByDescending { it.lastModified() } ?: emptyList()

        val docs = files.map { NoteDocument(it.name, it.absolutePath, it.lastModified()) }
        _uiState.update { state ->
            val activePath = state.activeNotePath?.takeIf { p -> docs.any { it.path == p } }
                ?: docs.firstOrNull()?.path
            val content = activePath?.let { runCatching { File(it).readText() }.getOrDefault("") }
                ?: state.activeNoteContent
            state.copy(
                notesList = docs,
                activeNotePath = activePath,
                activeNoteContent = content
            )
        }
        if (docs.isEmpty()) {
            createNewNote("Ghi chú học tập.md", DEFAULT_WELCOME_NOTE)
        }
    }

    fun createNewNote(fileNameInput: String? = null, initialContent: String = "# Ghi chú mới\n\n") {
        val dir = getNotesDir()
        val stamp = SimpleDateFormat("ddMM_HHmm", Locale.getDefault()).format(Date())
        val rawName = fileNameInput?.trim()?.ifBlank { "GhiChu_$stamp.md" } ?: "GhiChu_$stamp.md"
        val finalName = if (rawName.endsWith(".md") || rawName.endsWith(".txt")) rawName else "$rawName.md"
        val file = File(dir, finalName)
        runCatching {
            file.writeText(initialContent)
            openNoteFile(file)
            refreshNotesList()
        }.onFailure {
            showBanner("Lỗi tạo ghi chú: ${it.message}")
        }
    }

    fun openNoteFile(file: File) {
        if (!file.exists()) return
        val content = runCatching { file.readText() }.getOrDefault("")
        _uiState.update { state ->
            state.copy(
                activeNotePath = file.absolutePath,
                activeNoteContent = content,
                rightApp = if (state.leftApp == DesktopAppId.STUDY_NOTES) state.rightApp else DesktopAppId.STUDY_NOTES,
                focusedPane = if (state.leftApp == DesktopAppId.STUDY_NOTES) FocusedPane.LEFT else FocusedPane.RIGHT,
                workspaceMode = if (state.workspaceMode == WorkspaceMode.FULL_LEFT && state.leftApp != DesktopAppId.STUDY_NOTES) WorkspaceMode.SPLIT else state.workspaceMode
            )
        }
    }

    fun saveActiveNoteContent(content: String) {
        val path = _uiState.value.activeNotePath ?: return
        _uiState.update { it.copy(activeNoteContent = content) }
        viewModelScope.launch {
            runCatching { File(path).writeText(content) }
        }
    }

    fun deleteNoteFile(path: String) {
        runCatching { File(path).delete() }
        if (_uiState.value.activeNotePath == path) {
            _uiState.update { it.copy(activeNotePath = null, activeNoteContent = "") }
        }
        refreshNotesList()
    }

    // === Pomodoro Timer ===

    fun togglePomodoroRun() {
        val running = _uiState.value.pomodoro.isRunning
        if (running) {
            pomodoroJob?.cancel()
            _uiState.update { it.copy(pomodoro = it.pomodoro.copy(isRunning = false)) }
        } else {
            _uiState.update { it.copy(pomodoro = it.pomodoro.copy(isRunning = true)) }
            startPomodoroTicker()
        }
    }

    fun setPomodoroPreset(focusMin: Int, breakMin: Int) {
        pomodoroJob?.cancel()
        _uiState.update {
            it.copy(
                pomodoro = it.pomodoro.copy(
                    isRunning = false,
                    isBreak = false,
                    focusMinutes = focusMin,
                    breakMinutes = breakMin,
                    remainingSeconds = focusMin * 60
                )
            )
        }
    }

    fun resetPomodoro() {
        pomodoroJob?.cancel()
        _uiState.update { state ->
            val mins = if (state.pomodoro.isBreak) state.pomodoro.breakMinutes else state.pomodoro.focusMinutes
            state.copy(
                pomodoro = state.pomodoro.copy(
                    isRunning = false,
                    remainingSeconds = mins * 60
                )
            )
        }
    }

    fun skipPomodoroPhase() {
        pomodoroJob?.cancel()
        _uiState.update { state ->
            val nextBreak = !state.pomodoro.isBreak
            val mins = if (nextBreak) state.pomodoro.breakMinutes else state.pomodoro.focusMinutes
            state.copy(
                pomodoro = state.pomodoro.copy(
                    isRunning = false,
                    isBreak = nextBreak,
                    remainingSeconds = mins * 60
                )
            )
        }
    }

    private fun startPomodoroTicker() {
        pomodoroJob?.cancel()
        pomodoroJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                val p = _uiState.value.pomodoro
                if (!p.isRunning) break
                if (p.remainingSeconds > 1) {
                    _uiState.update { it.copy(pomodoro = it.pomodoro.copy(remainingSeconds = p.remainingSeconds - 1)) }
                } else {
                    vibrateAlert()
                    if (!p.isBreak) {
                        repo.recordCompletedPomodoro(p.focusMinutes)
                        showBanner("Hoàn thành phiên học ${p.focusMinutes} phút! Nghỉ ngơi ${p.breakMinutes} phút.")
                        _uiState.update {
                            it.copy(
                                pomodoro = it.pomodoro.copy(
                                    isRunning = false,
                                    isBreak = true,
                                    remainingSeconds = p.breakMinutes * 60
                                )
                            )
                        }
                    } else {
                        showBanner("Hết giờ nghỉ! Sẵn sàng cho phiên học mới.")
                        _uiState.update {
                            it.copy(
                                pomodoro = it.pomodoro.copy(
                                    isRunning = false,
                                    isBreak = false,
                                    remainingSeconds = p.focusMinutes * 60
                                )
                            )
                        }
                    }
                    break
                }
            }
        }
    }

    private fun vibrateAlert() {
        runCatching {
            val app = getApplication<Application>()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(350, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                v?.vibrate(VibrationEffect.createOneShot(350, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    companion object {
        private val DEFAULT_WELCOME_NOTE = """
# Ghi chú học tập — StudyDesk OS

Chào mừng bạn đến với không gian học tập bản rộng PC!

## Công thức Toán / Vật Lý (LaTeX)
- Định luật II Newton: ${'$'}\vec{F} = m\vec{a}${'$'}
- Phương trình bậc hai:

${'$'}${'$'}
x = \frac{-b \pm \sqrt{b^2 - 4ac}}{2a}
${'$'}${'$'}

## Mẹo sử dụng nhanh
- [ ] Mở tài liệu PDF ở cửa sổ trái, **Gemini PC** ở cửa sổ phải
- [ ] Bôi đen chữ hoặc bấm **Chụp hỏi Gemini** ngay trên PDF để gửi công thức sang Gemini
- [ ] Bật **Chuột ảo** trên thanh Menu khi cần bấm nút nhỏ hoặc di chuột hover
        """.trimIndent()
    }
}
