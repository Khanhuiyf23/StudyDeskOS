package com.studydesk.os.data

import java.util.UUID

enum class DesktopAppId(val title: String) {
    PDF_VIEWER("PDF Viewer PC"),
    CHROMIUM("Chromium PC"),
    FILE_EXPLORER("File Explorer"),
    STUDY_NOTES("Study Notes"),
    CALCULATOR("Máy tính khoa học"),
    SETTINGS("Cài đặt")
}

enum class WorkspaceMode {
    SPLIT,
    FULL_LEFT,
    FULL_RIGHT
}

enum class FocusedPane {
    LEFT,
    RIGHT
}

enum class PcViewportPreset(val widthPx: Int, val label: String) {
    PX_1024(1024, "1024px"),
    PX_1280(1280, "1280px"),
    PX_1440(1440, "1440px")
}

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Gemini PC",
    val url: String = "https://gemini.google.com/app",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false
)

data class PdfTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val sourceUri: String, // absolute file path or content:// URI
    val isContentUri: Boolean = false,
    val currentPage: Int = 1
)

data class StudyBookmark(
    val title: String,
    val url: String
)

data class NoteDocument(
    val name: String,
    val path: String,
    val lastModified: Long
)

data class PomodoroState(
    val isRunning: Boolean = false,
    val isBreak: Boolean = false,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val remainingSeconds: Int = 25 * 60,
    val todayFocusMinutes: Int = 0,
    val completedSessionsToday: Int = 0
)

data class DesktopSettings(
    val isDarkTheme: Boolean = true,
    val focusShieldEnabled: Boolean = true,
    val viewportPreset: PcViewportPreset = PcViewportPreset.PX_1280,
    val browserZoomPercent: Int = 100,
    val showBookmarksBar: Boolean = true,
    val whitelistDomains: List<String> = DEFAULT_STUDY_WHITELIST,
    val bookmarks: List<StudyBookmark> = DEFAULT_STUDY_BOOKMARKS,
    val pinnedFolders: List<String> = emptyList(),
    val pdfProgressMap: Map<String, Int> = emptyMap()
)

sealed class GeminiInjectionEvent {
    data class TextPrompt(val prompt: String) : GeminiInjectionEvent()
    data class ImageSnip(val base64Png: String, val caption: String = "Hãy xem công thức/hình ảnh này và giải thích chi tiết:") : GeminiInjectionEvent()
}

val DEFAULT_STUDY_WHITELIST = listOf(
    "gemini.google.com",
    "aistudio.google.com",
    "accounts.google.com",
    "myaccount.google.com",
    "gstatic.com",
    "googleusercontent.com",
    "googleapis.com",
    "google.com",
    "scholar.google.com",
    "docs.google.com",
    "drive.google.com",
    "classroom.google.com",
    "wikipedia.org",
    "wikimedia.org",
    "wolframalpha.com",
    "desmos.com",
    "geogebra.org",
    "khanacademy.org",
    "overleaf.com",
    "github.com",
    "stackoverflow.com",
    "stackexchange.com",
    "math.stackexchange.com",
    "physics.stackexchange.com",
    "vietjack.com",
    "loigiaihay.com",
    "hocmai.vn",
    "olm.vn",
    "quizlet.com",
    "ankiweb.net",
    "coursera.org",
    "edx.org",
    "mit.edu",
    "arxiv.org"
)

val DEFAULT_STUDY_BOOKMARKS = listOf(
    StudyBookmark("Gemini PC", "https://gemini.google.com/app"),
    StudyBookmark("Google Scholar", "https://scholar.google.com"),
    StudyBookmark("Desmos Đồ thị", "https://www.desmos.com/calculator"),
    StudyBookmark("WolframAlpha", "https://www.wolframalpha.com"),
    StudyBookmark("Wikipedia VI", "https://vi.wikipedia.org"),
    StudyBookmark("Overleaf LaTeX", "https://www.overleaf.com"),
    StudyBookmark("Google Drive", "https://drive.google.com")
)
