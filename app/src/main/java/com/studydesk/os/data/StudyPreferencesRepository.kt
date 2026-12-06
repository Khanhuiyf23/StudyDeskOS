package com.studydesk.os.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

private val Context.studyDataStore: DataStore<Preferences> by preferencesDataStore(name = "studydesk_prefs")

class StudyPreferencesRepository(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val FOCUS_SHIELD = booleanPreferencesKey("focus_shield")
        val VIEWPORT_WIDTH = intPreferencesKey("viewport_width")
        val BROWSER_ZOOM = intPreferencesKey("browser_zoom")
        val SHOW_BOOKMARKS = booleanPreferencesKey("show_bookmarks")
        val WHITELIST_JSON = stringPreferencesKey("whitelist_json")
        val BOOKMARKS_JSON = stringPreferencesKey("bookmarks_json")
        val PINNED_FOLDERS_JSON = stringPreferencesKey("pinned_folders_json")
        val PDF_PROGRESS_JSON = stringPreferencesKey("pdf_progress_json")
        val STATS_DATE = stringPreferencesKey("stats_date")
        val TODAY_FOCUS_MINUTES = intPreferencesKey("today_focus_minutes")
        val TODAY_SESSIONS = intPreferencesKey("today_sessions")
    }

    val settingsFlow: Flow<DesktopSettings> = context.studyDataStore.data.map { prefs ->
        val widthPx = prefs[Keys.VIEWPORT_WIDTH] ?: PcViewportPreset.PX_1280.widthPx
        val preset = PcViewportPreset.entries.firstOrNull { it.widthPx == widthPx }
            ?: PcViewportPreset.PX_1280

        DesktopSettings(
            isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
            focusShieldEnabled = prefs[Keys.FOCUS_SHIELD] ?: true,
            viewportPreset = preset,
            browserZoomPercent = prefs[Keys.BROWSER_ZOOM] ?: 100,
            showBookmarksBar = prefs[Keys.SHOW_BOOKMARKS] ?: true,
            whitelistDomains = parseStringList(prefs[Keys.WHITELIST_JSON]) ?: DEFAULT_STUDY_WHITELIST,
            bookmarks = parseBookmarks(prefs[Keys.BOOKMARKS_JSON]) ?: DEFAULT_STUDY_BOOKMARKS,
            pinnedFolders = parseStringList(prefs[Keys.PINNED_FOLDERS_JSON]) ?: emptyList(),
            pdfProgressMap = parseIntMap(prefs[Keys.PDF_PROGRESS_JSON])
        )
    }

    val todayStatsFlow: Flow<Pair<Int, Int>> = context.studyDataStore.data.map { prefs ->
        val today = LocalDate.now().toString()
        if (prefs[Keys.STATS_DATE] == today) {
            (prefs[Keys.TODAY_FOCUS_MINUTES] ?: 0) to (prefs[Keys.TODAY_SESSIONS] ?: 0)
        } else {
            0 to 0
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.studyDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setFocusShield(enabled: Boolean) {
        context.studyDataStore.edit { it[Keys.FOCUS_SHIELD] = enabled }
    }

    suspend fun setViewportPreset(preset: PcViewportPreset) {
        context.studyDataStore.edit { it[Keys.VIEWPORT_WIDTH] = preset.widthPx }
    }

    suspend fun setBrowserZoom(zoomPercent: Int) {
        context.studyDataStore.edit { it[Keys.BROWSER_ZOOM] = zoomPercent.coerceIn(50, 150) }
    }

    suspend fun setShowBookmarksBar(show: Boolean) {
        context.studyDataStore.edit { it[Keys.SHOW_BOOKMARKS] = show }
    }

    suspend fun saveWhitelist(domains: List<String>) {
        val arr = JSONArray()
        domains.distinct().forEach { arr.put(it) }
        context.studyDataStore.edit { it[Keys.WHITELIST_JSON] = arr.toString() }
    }

    suspend fun saveBookmarks(bookmarks: List<StudyBookmark>) {
        val arr = JSONArray()
        bookmarks.forEach { bm ->
            arr.put(JSONObject().apply {
                put("title", bm.title)
                put("url", bm.url)
            })
        }
        context.studyDataStore.edit { it[Keys.BOOKMARKS_JSON] = arr.toString() }
    }

    suspend fun savePinnedFolders(folders: List<String>) {
        val arr = JSONArray()
        folders.distinct().forEach { arr.put(it) }
        context.studyDataStore.edit { it[Keys.PINNED_FOLDERS_JSON] = arr.toString() }
    }

    suspend fun savePdfPage(sourceKey: String, page: Int) {
        context.studyDataStore.edit { prefs ->
            val current = parseIntMap(prefs[Keys.PDF_PROGRESS_JSON]).toMutableMap()
            current[sourceKey] = page
            val obj = JSONObject()
            current.forEach { (k, v) -> obj.put(k, v) }
            prefs[Keys.PDF_PROGRESS_JSON] = obj.toString()
        }
    }

    suspend fun recordCompletedPomodoro(focusMinutes: Int) {
        val today = LocalDate.now().toString()
        context.studyDataStore.edit { prefs ->
            val sameDay = prefs[Keys.STATS_DATE] == today
            val prevMin = if (sameDay) (prefs[Keys.TODAY_FOCUS_MINUTES] ?: 0) else 0
            val prevSess = if (sameDay) (prefs[Keys.TODAY_SESSIONS] ?: 0) else 0
            prefs[Keys.STATS_DATE] = today
            prefs[Keys.TODAY_FOCUS_MINUTES] = prevMin + focusMinutes
            prefs[Keys.TODAY_SESSIONS] = prevSess + 1
        }
    }

    private fun parseStringList(raw: String?): List<String>? {
        if (raw.isNullOrBlank()) return null
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getString(it) }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseBookmarks(raw: String?): List<StudyBookmark>? {
        if (raw.isNullOrBlank()) return null
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                StudyBookmark(obj.getString("title"), obj.getString("url"))
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseIntMap(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optInt(k, 1)
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }
}
