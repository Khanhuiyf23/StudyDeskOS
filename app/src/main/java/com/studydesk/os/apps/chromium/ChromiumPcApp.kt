package com.studydesk.os.apps.chromium

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.studydesk.os.data.BrowserTab
import com.studydesk.os.data.DesktopSettings
import com.studydesk.os.data.StudyBookmark

@Composable
fun ChromiumPcApp(
    tabs: List<BrowserTab>,
    activeTabId: String,
    settings: DesktopSettings,
    webViewManager: ChromiumWebViewManager,
    onSelectTab: (String) -> Unit,
    onAddTab: (String, String) -> Unit,
    onCloseTab: (String) -> Unit,
    onToggleFocusShield: () -> Unit,
    onToggleBookmarksBar: () -> Unit,
    onAddBookmark: (String, String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    var urlInput by remember(activeTab.id, activeTab.url) { mutableStateOf(activeTab.url) }
    val focusManager = LocalFocusManager.current
    val cs = MaterialTheme.colorScheme
    val isBookmarked = settings.bookmarks.any { it.url == activeTab.url }

    LaunchedEffect(settings.viewportPreset, settings.browserZoomPercent) {
        webViewManager.applyDesktopViewportToAll()
    }

    Column(modifier = modifier.fillMaxSize().background(cs.surface)) {
        // 1. Chromium PC Tab Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .background(cs.surfaceVariant)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            tabs.forEach { tab ->
                val selected = tab.id == activeTab.id
                Row(
                    modifier = Modifier
                        .height(24.dp)
                        .widthIn(min = 90.dp, max = 165.dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(if (selected) cs.surface else Color.Transparent)
                        .clickable { onSelectTab(tab.id) }
                        .padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                        contentDescription = "Đóng tab",
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier
                            .size(13.dp)
                            .clickable {
                                webViewManager.destroyTab(tab.id)
                                onCloseTab(tab.id)
                            }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .clickable { onAddTab("https://gemini.google.com/app", "Gemini PC") },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Tab mới",
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        // 2. Chromium PC Address Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .background(cs.surface)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            NavIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                enabled = activeTab.canGoBack,
                onClick = { webViewManager.goBack(activeTab.id) }
            )
            NavIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                enabled = activeTab.canGoForward,
                onClick = { webViewManager.goForward(activeTab.id) }
            )
            NavIconButton(
                icon = Icons.Default.Refresh,
                enabled = true,
                onClick = { webViewManager.reload(activeTab.id) }
            )

            // Omnibox URL Field
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(cs.surfaceVariant.copy(alpha = 0.7f))
                    .border(0.5.dp, cs.outline.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = Color(0xFF22C55E),
                    modifier = Modifier.size(11.dp)
                )
                Spacer(Modifier.width(5.dp))
                BasicTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = cs.onSurface,
                        fontSize = 11.5.sp
                    ),
                    cursorBrush = SolidColor(cs.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            focusManager.clearFocus()
                            webViewManager.navigate(activeTab.id, urlInput)
                        }
                    ),
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (isBookmarked) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Dấu trang",
                    tint = if (isBookmarked) Color(0xFFFACC15) else cs.onSurfaceVariant,
                    modifier = Modifier
                        .size(14.dp)
                        .clickable {
                            if (isBookmarked) onRemoveBookmark(activeTab.url)
                            else onAddBookmark(activeTab.title, activeTab.url)
                        }
                )
            }

            // Focus Shield indicator
            Box(
                modifier = Modifier
                    .height(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (settings.focusShieldEnabled) Color(0xFF1D4ED8).copy(alpha = 0.25f)
                        else Color.Transparent
                    )
                    .clickable { onToggleFocusShield() }
                    .padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = "Chế độ Tập trung",
                    tint = if (settings.focusShieldEnabled) Color(0xFF60A5FA) else cs.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }

            // Toggle Bookmarks Bar
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onToggleBookmarksBar() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (settings.showBookmarksBar) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = "Thanh dấu trang",
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        // 3. Optional Study Bookmarks Bar (PC Style)
        if (settings.showBookmarksBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .background(cs.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                settings.bookmarks.forEach { bm: StudyBookmark ->
                    Text(
                        text = bm.title,
                        color = cs.onSurfaceVariant,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(cs.surfaceVariant.copy(alpha = 0.55f))
                            .clickable { webViewManager.navigate(activeTab.id, bm.url) }
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }

        if (activeTab.isLoading && activeTab.progress in 1..99) {
            LinearProgressIndicator(
                progress = { activeTab.progress / 100f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = cs.primary
            )
        } else {
            Box(Modifier.fillMaxWidth().height(1.dp).background(cs.outline.copy(alpha = 0.4f)))
        }

        // 4. Chromium Desktop WebView Container
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { container ->
                val targetWebView = webViewManager.getOrCreateWebView(activeTab.id, activeTab.url)
                if (container.childCount != 1 || container.getChildAt(0) !== targetWebView) {
                    container.removeAllViews()
                    (targetWebView.parent as? ViewGroup)?.removeView(targetWebView)
                    container.addView(targetWebView)
                    targetWebView.post { webViewManager.applyDesktopViewport(targetWebView) }
                }
            }
        )
    }
}

@Composable
private fun NavIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(5.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier.size(14.dp)
        )
    }
}
