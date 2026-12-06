package com.studydesk.os.ui.desktop

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studydesk.os.apps.calculator.ScientificCalculatorWindow
import com.studydesk.os.apps.chromium.ChromiumPcApp
import com.studydesk.os.apps.chromium.ChromiumWebViewManager
import com.studydesk.os.apps.files.FileExplorerPcApp
import com.studydesk.os.apps.notes.StudyNotesPcApp
import com.studydesk.os.apps.pdf.PdfViewerPcApp
import com.studydesk.os.apps.pomodoro.PomodoroPopover
import com.studydesk.os.apps.pomodoro.formatPomodoroClock
import com.studydesk.os.data.DesktopAppId
import com.studydesk.os.data.FocusedPane
import com.studydesk.os.data.PcViewportPreset
import com.studydesk.os.data.WorkspaceMode
import com.studydesk.os.ui.mouse.VirtualMouseOverlay
import com.studydesk.os.ui.theme.MacOsColors
import com.studydesk.os.viewmodel.DesktopUiState
import com.studydesk.os.viewmodel.DesktopViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MacOsDesktopScreen(
    uiState: DesktopUiState,
    viewModel: DesktopViewModel,
    webViewManager: ChromiumWebViewManager,
    onRequestAllFilesPermission: () -> Unit,
    onPickSystemPdf: () -> Unit
) {
    val context = LocalContext.current
    val isDark = uiState.settings.isDarkTheme
    val cs = MaterialTheme.colorScheme

    val wallpaperBrush = remember(isDark) {
        if (isDark) {
            Brush.linearGradient(
                listOf(
                    MacOsColors.DarkWallpaperStart,
                    MacOsColors.DarkWallpaperMid,
                    MacOsColors.DarkWallpaperEnd
                )
            )
        } else {
            Brush.linearGradient(
                listOf(
                    MacOsColors.LightWallpaperStart,
                    MacOsColors.LightWallpaperMid,
                    MacOsColors.LightWallpaperEnd
                )
            )
        }
    }

    var clockText by remember { mutableStateOf("") }
    var batteryPct by remember { mutableIntStateOf(100) }

    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            clockText = fmt.format(Date())
            batteryPct = readBatteryLevel(context)
            delay(15_000)
        }
    }

    val activeAppTitle = when (uiState.workspaceMode) {
        WorkspaceMode.FULL_LEFT -> uiState.leftApp.title
        WorkspaceMode.FULL_RIGHT -> uiState.rightApp.title
        WorkspaceMode.SPLIT -> if (uiState.focusedPane == FocusedPane.LEFT) uiState.leftApp.title else uiState.rightApp.title
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(wallpaperBrush)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // === 1. macOS Slim Top Menu Bar ===
            MacOsTopMenuBar(
                isDark = isDark,
                activeAppTitle = activeAppTitle,
                uiState = uiState,
                clockText = clockText,
                batteryPct = batteryPct,
                onOpenSettings = { viewModel.setSettingsDialogVisible(true) },
                onToggleSplit = {
                    val next = if (uiState.workspaceMode == WorkspaceMode.SPLIT) {
                        if (uiState.focusedPane == FocusedPane.LEFT) WorkspaceMode.FULL_LEFT else WorkspaceMode.FULL_RIGHT
                    } else WorkspaceMode.SPLIT
                    viewModel.setWorkspaceMode(next)
                },
                onSwapPanes = { viewModel.swapPanes() },
                onCycleViewport = {
                    val entries = PcViewportPreset.entries
                    val next = entries[(entries.indexOf(uiState.settings.viewportPreset) + 1) % entries.size]
                    viewModel.setViewportPreset(next)
                },
                onZoomStep = { delta ->
                    viewModel.setBrowserZoom(uiState.settings.browserZoomPercent + delta)
                },
                onToggleFocus = { viewModel.toggleFocusShield() },
                onToggleMouse = { viewModel.toggleVirtualMouse() },
                onTogglePomodoro = { viewModel.togglePomodoroPopover() },
                onToggleDark = { viewModel.toggleDarkTheme() }
            )

            // === 2. Window Manager Workspace (Split / Full-Width PC) ===
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 5.dp, vertical = 4.dp)
            ) {
                val totalWidthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)

                Row(modifier = Modifier.fillMaxSize()) {
                    val showLeft = uiState.workspaceMode != WorkspaceMode.FULL_RIGHT
                    val showRight = uiState.workspaceMode != WorkspaceMode.FULL_LEFT

                    if (showLeft) {
                        val leftWeight = if (showRight) uiState.splitRatio else 1f
                        MacOsWindowFrame(
                            appId = uiState.leftApp,
                            isFocused = uiState.focusedPane == FocusedPane.LEFT,
                            isMaximized = uiState.workspaceMode == WorkspaceMode.FULL_LEFT,
                            isDark = isDark,
                            onFocus = { viewModel.focusPane(FocusedPane.LEFT) },
                            onMinimize = { viewModel.setWorkspaceMode(WorkspaceMode.FULL_RIGHT) },
                            onToggleMaximize = { viewModel.toggleMaximizePane(FocusedPane.LEFT) },
                            onClose = { viewModel.setWorkspaceMode(WorkspaceMode.FULL_RIGHT) },
                            modifier = Modifier
                                .weight(leftWeight)
                                .fillMaxHeight()
                        ) {
                            RenderDesktopApp(
                                appId = uiState.leftApp,
                                uiState = uiState,
                                viewModel = viewModel,
                                webViewManager = webViewManager,
                                onRequestAllFilesPermission = onRequestAllFilesPermission,
                                onPickSystemPdf = onPickSystemPdf
                            )
                        }
                    }

                    if (showLeft && showRight) {
                        // Draggable Resizable Split Divider (double-tap resets 50/50)
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .fillMaxHeight()
                                .pointerInput(totalWidthPx) {
                                    detectTapGestures(
                                        onDoubleTap = { viewModel.updateSplitRatio(0.50f) }
                                    )
                                }
                                .pointerInput(totalWidthPx) {
                                    detectHorizontalDragGestures { change, dragAmount ->
                                        change.consume()
                                        val deltaRatio = dragAmount / totalWidthPx
                                        viewModel.updateSplitRatio(uiState.splitRatio + deltaRatio)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(cs.outline.copy(alpha = 0.85f))
                            )
                        }
                    }

                    if (showRight) {
                        val rightWeight = if (showLeft) (1f - uiState.splitRatio) else 1f
                        MacOsWindowFrame(
                            appId = uiState.rightApp,
                            isFocused = uiState.focusedPane == FocusedPane.RIGHT,
                            isMaximized = uiState.workspaceMode == WorkspaceMode.FULL_RIGHT,
                            isDark = isDark,
                            onFocus = { viewModel.focusPane(FocusedPane.RIGHT) },
                            onMinimize = { viewModel.setWorkspaceMode(WorkspaceMode.FULL_LEFT) },
                            onToggleMaximize = { viewModel.toggleMaximizePane(FocusedPane.RIGHT) },
                            onClose = { viewModel.setWorkspaceMode(WorkspaceMode.FULL_LEFT) },
                            modifier = Modifier
                                .weight(rightWeight)
                                .fillMaxHeight()
                        ) {
                            RenderDesktopApp(
                                appId = uiState.rightApp,
                                uiState = uiState,
                                viewModel = viewModel,
                                webViewManager = webViewManager,
                                onRequestAllFilesPermission = onRequestAllFilesPermission,
                                onPickSystemPdf = onPickSystemPdf
                            )
                        }
                    }
                }
            }
        }

        // === 3. Floating Scientific Calculator Window ===
        if (uiState.showCalculator) {
            ScientificCalculatorWindow(
                onClose = { viewModel.toggleCalculator() },
                onCopiedResult = { msg -> viewModel.showBanner(msg) }
            )
        }

        // === 4. Pomodoro Dropdown Popover ===
        if (uiState.showPomodoroPopover) {
            PomodoroPopover(
                state = uiState.pomodoro,
                onToggleRun = { viewModel.togglePomodoroRun() },
                onReset = { viewModel.resetPomodoro() },
                onSkip = { viewModel.skipPomodoroPhase() },
                onSelectPreset = { f, b -> viewModel.setPomodoroPreset(f, b) },
                onDismiss = { viewModel.dismissPopovers() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 30.dp, end = 52.dp)
            )
        }

        // === 5. Status Notification Banner ===
        AnimatedVisibility(
            visible = uiState.statusBanner != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 30.dp)
        ) {
            uiState.statusBanner?.let { msg ->
                Text(
                    text = msg,
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xE61E293B))
                        .border(1.dp, Color(0xFF3B82F6).copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
        }

        // === 6. Bottom Auto-Hide macOS Dock & Reveal Handle ===
        if (!uiState.isDockVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp)
                    .width(96.dp)
                    .height(10.dp)
                    .clickable { viewModel.showDockTemporarily() },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = if (isDark) 0.4f else 0.7f))
                )
            }
        }

        AnimatedVisibility(
            visible = uiState.isDockVisible,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp)
        ) {
            MacOsDock(
                isDark = isDark,
                uiState = uiState,
                onSelectApp = { viewModel.openAppFromDock(it) },
                onHideDock = { viewModel.hideDock() }
            )
        }

        // === 7. System Settings & Whitelist Dialog ===
        if (uiState.showSettingsDialog) {
            SettingsWhitelistDialog(
                settings = uiState.settings,
                hasAllFilesPermission = uiState.hasAllFilesPermission,
                onDismiss = { viewModel.setSettingsDialogVisible(false) },
                onToggleDarkTheme = { viewModel.toggleDarkTheme() },
                onToggleFocusShield = { viewModel.toggleFocusShield() },
                onSelectViewport = { viewModel.setViewportPreset(it) },
                onZoomChange = { viewModel.setBrowserZoom(it) },
                onAddDomain = { viewModel.addWhitelistDomain(it) },
                onRemoveDomain = { viewModel.removeWhitelistDomain(it) },
                onResetWhitelist = { viewModel.resetWhitelistDefaults() },
                onRequestStoragePermission = onRequestAllFilesPermission
            )
        }

        // === 8. Virtual PC Mouse & Trackpad Overlay ===
        if (uiState.virtualMouseEnabled) {
            VirtualMouseOverlay(onDisable = { viewModel.toggleVirtualMouse() })
        }
    }
}

@Composable
private fun RenderDesktopApp(
    appId: DesktopAppId,
    uiState: DesktopUiState,
    viewModel: DesktopViewModel,
    webViewManager: ChromiumWebViewManager,
    onRequestAllFilesPermission: () -> Unit,
    onPickSystemPdf: () -> Unit
) {
    when (appId) {
        DesktopAppId.CHROMIUM -> ChromiumPcApp(
            tabs = uiState.browserTabs,
            activeTabId = uiState.activeBrowserTabId,
            settings = uiState.settings,
            webViewManager = webViewManager,
            onSelectTab = { viewModel.selectBrowserTab(it) },
            onAddTab = { url, title -> viewModel.addBrowserTab(url, title) },
            onCloseTab = { viewModel.closeBrowserTab(it) },
            onToggleFocusShield = { viewModel.toggleFocusShield() },
            onToggleBookmarksBar = { viewModel.toggleBookmarksBar() },
            onAddBookmark = { t, u -> viewModel.addBookmark(t, u) },
            onRemoveBookmark = { u -> viewModel.removeBookmark(u) }
        )

        DesktopAppId.PDF_VIEWER -> PdfViewerPcApp(
            tabs = uiState.pdfTabs,
            activeTabId = uiState.activePdfTabId,
            isDarkTheme = uiState.settings.isDarkTheme,
            isSnipMode = uiState.isPdfSnipMode,
            onSelectTab = { viewModel.selectPdfTab(it) },
            onCloseTab = { viewModel.closePdfTab(it) },
            onOpenFileExplorer = { viewModel.openAppFromDock(DesktopAppId.FILE_EXPLORER) },
            onPickSystemPdf = onPickSystemPdf,
            onPageChanged = { tabId, page -> viewModel.onPdfPageChanged(tabId, page) },
            onSendTextToGemini = { action, text -> viewModel.sendTextToGemini(action, text) },
            onSetSnipMode = { viewModel.setPdfSnipMode(it) },
            onSnipCaptured = { b64 -> viewModel.sendSnipImageToGemini(b64) }
        )

        DesktopAppId.FILE_EXPLORER -> FileExplorerPcApp(
            hasAllFilesPermission = uiState.hasAllFilesPermission,
            pinnedFolders = uiState.settings.pinnedFolders,
            studyBaseDir = viewModel.getStudyBaseDir(),
            notesDir = viewModel.getNotesDir(),
            onRequestAllFilesPermission = onRequestAllFilesPermission,
            onPickSystemPdf = onPickSystemPdf,
            onTogglePinFolder = { viewModel.togglePinFolder(it) },
            onOpenPdf = { file -> viewModel.openPdfFile(file) },
            onOpenNote = { file -> viewModel.openNoteFile(file) },
            onShowBanner = { msg -> viewModel.showBanner(msg) }
        )

        DesktopAppId.STUDY_NOTES -> StudyNotesPcApp(
            notesList = uiState.notesList,
            activeNotePath = uiState.activeNotePath,
            activeNoteContent = uiState.activeNoteContent,
            isDarkTheme = uiState.settings.isDarkTheme,
            onCreateNote = { name -> viewModel.createNewNote(name) },
            onOpenNote = { file -> viewModel.openNoteFile(file) },
            onSaveContent = { content -> viewModel.saveActiveNoteContent(content) },
            onDeleteNote = { path -> viewModel.deleteNoteFile(path) }
        )

        else -> Unit
    }
}

@Composable
private fun MacOsTopMenuBar(
    isDark: Boolean,
    activeAppTitle: String,
    uiState: DesktopUiState,
    clockText: String,
    batteryPct: Int,
    onOpenSettings: () -> Unit,
    onToggleSplit: () -> Unit,
    onSwapPanes: () -> Unit,
    onCycleViewport: () -> Unit,
    onZoomStep: (Int) -> Unit,
    onToggleFocus: () -> Unit,
    onToggleMouse: () -> Unit,
    onTogglePomodoro: () -> Unit,
    onToggleDark: () -> Unit
) {
    val bg = if (isDark) MacOsColors.DarkMenuBar else MacOsColors.LightMenuBar
    val fg = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val muted = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .background(bg)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Left: StudyDesk Logo + Active App
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .clickable { onOpenSettings() }
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(Icons.Default.LaptopMac, null, tint = Color(0xFF60A5FA), modifier = Modifier.size(14.dp))
            Text("StudyDesk", color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        Text(activeAppTitle, color = muted, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)

        // Layout Controls
        MenuBarChip(
            label = if (uiState.workspaceMode == WorkspaceMode.SPLIT) "Chia đôi" else "Toàn màn",
            icon = Icons.Default.ViewWeek,
            active = uiState.workspaceMode == WorkspaceMode.SPLIT,
            fg = fg,
            onClick = onToggleSplit
        )
        MenuBarChip(
            label = "Đổi",
            icon = Icons.Default.SwapHoriz,
            active = false,
            fg = fg,
            onClick = onSwapPanes
        )

        Spacer(Modifier.weight(1f))

        // PC Widescreen Viewport & Zoom Control
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(fg.copy(alpha = 0.08f))
                .padding(horizontal = 4.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "PC ${uiState.settings.viewportPreset.label}",
                color = Color(0xFF60A5FA),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onCycleViewport() }
            )
            Text("−", color = fg, fontSize = 11.sp, modifier = Modifier.clickable { onZoomStep(-10) }.padding(horizontal = 2.dp))
            Text("${uiState.settings.browserZoomPercent}%", color = fg, fontSize = 10.sp)
            Text("+", color = fg, fontSize = 11.sp, modifier = Modifier.clickable { onZoomStep(10) }.padding(horizontal = 2.dp))
        }

        // Focus Shield Pill
        MenuBarChip(
            label = "Học",
            icon = Icons.Default.Shield,
            active = uiState.settings.focusShieldEnabled,
            fg = fg,
            onClick = onToggleFocus
        )

        // Virtual PC Mouse Toggle
        MenuBarChip(
            label = "Chuột",
            icon = Icons.Default.Mouse,
            active = uiState.virtualMouseEnabled,
            fg = fg,
            onClick = onToggleMouse
        )

        // Pomodoro Pill
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(
                    if (uiState.pomodoro.isRunning) Color(0xFF2563EB).copy(alpha = 0.35f)
                    else fg.copy(alpha = 0.08f)
                )
                .clickable { onTogglePomodoro() }
                .padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(Icons.Default.Timer, null, tint = if (uiState.pomodoro.isBreak) Color(0xFF34D399) else Color(0xFF60A5FA), modifier = Modifier.size(12.dp))
            Text(
                text = formatPomodoroClock(uiState.pomodoro.remainingSeconds),
                color = fg,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )
        }

        // Theme toggle
        Icon(
            imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
            contentDescription = "Sáng/Tối",
            tint = muted,
            modifier = Modifier
                .size(14.dp)
                .clickable { onToggleDark() }
        )

        // Battery & Clock
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(Icons.Default.BatteryStd, null, tint = muted, modifier = Modifier.size(13.dp))
            Text("$batteryPct%", color = muted, fontSize = 10.sp)
        }
        Text(clockText, color = fg, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MenuBarChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    fg: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (active) Color(0xFF3B82F6).copy(alpha = 0.28f) else fg.copy(alpha = 0.07f))
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, null, tint = if (active) Color(0xFF60A5FA) else fg.copy(alpha = 0.8f), modifier = Modifier.size(12.dp))
        Text(label, color = if (active) Color(0xFF93C5FD) else fg, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun MacOsWindowFrame(
    appId: DesktopAppId,
    isFocused: Boolean,
    isMaximized: Boolean,
    isDark: Boolean,
    onFocus: () -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val headerBg = if (isDark) MacOsColors.DarkWindowHeader else MacOsColors.LightWindowHeader
    val windowBg = if (isDark) MacOsColors.DarkWindowBg else MacOsColors.LightWindowBg
    val borderColor = if (isFocused) {
        Color(0xFF3B82F6).copy(alpha = 0.75f)
    } else {
        if (isDark) MacOsColors.DarkWindowBorder else MacOsColors.LightWindowBorder
    }
    val fg = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(windowBg)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
    ) {
        // Slim macOS Window Titlebar with Traffic Lights
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .background(headerBg)
                .clickable { onFocus() }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MacOsColors.TrafficRed)
                        .clickable { onClose() }
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MacOsColors.TrafficYellow)
                        .clickable { onMinimize() }
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MacOsColors.TrafficGreen)
                        .clickable { onToggleMaximize() }
                )
            }

            Spacer(Modifier.width(10.dp))

            Text(
                text = appId.title,
                color = fg,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = if (isMaximized) "Thu về Chia đôi" else "Phóng to PC",
                color = Color(0xFF60A5FA),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onToggleMaximize() }
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun MacOsDock(
    isDark: Boolean,
    uiState: DesktopUiState,
    onSelectApp: (DesktopAppId) -> Unit,
    onHideDock: () -> Unit
) {
    val dockBg = if (isDark) MacOsColors.DarkDockBg else MacOsColors.LightDockBg
    val border = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f)

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(dockBg)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DockAppIcon(
            label = "PDF PC",
            icon = Icons.Default.PictureAsPdf,
            bg = Color(0xFFDC2626),
            isOpen = uiState.leftApp == DesktopAppId.PDF_VIEWER || uiState.rightApp == DesktopAppId.PDF_VIEWER,
            onClick = { onSelectApp(DesktopAppId.PDF_VIEWER) }
        )
        DockAppIcon(
            label = "Gemini PC",
            icon = Icons.Default.Public,
            bg = Color(0xFF2563EB),
            isOpen = uiState.leftApp == DesktopAppId.CHROMIUM || uiState.rightApp == DesktopAppId.CHROMIUM,
            onClick = { onSelectApp(DesktopAppId.CHROMIUM) }
        )
        DockAppIcon(
            label = "Tệp PC",
            icon = Icons.Default.Folder,
            bg = Color(0xFF0284C7),
            isOpen = uiState.leftApp == DesktopAppId.FILE_EXPLORER || uiState.rightApp == DesktopAppId.FILE_EXPLORER,
            onClick = { onSelectApp(DesktopAppId.FILE_EXPLORER) }
        )
        DockAppIcon(
            label = "Ghi chú",
            icon = Icons.Default.EditNote,
            bg = Color(0xFF7C3AED),
            isOpen = uiState.leftApp == DesktopAppId.STUDY_NOTES || uiState.rightApp == DesktopAppId.STUDY_NOTES,
            onClick = { onSelectApp(DesktopAppId.STUDY_NOTES) }
        )
        DockAppIcon(
            label = "Máy tính",
            icon = Icons.Default.Calculate,
            bg = Color(0xFFD97706),
            isOpen = uiState.showCalculator,
            onClick = { onSelectApp(DesktopAppId.CALCULATOR) }
        )

        Box(Modifier.width(1.dp).height(26.dp).background(border))

        DockAppIcon(
            label = "Cài đặt",
            icon = Icons.Default.Settings,
            bg = Color(0xFF475569),
            isOpen = uiState.showSettingsDialog,
            onClick = { onSelectApp(DesktopAppId.SETTINGS) }
        )

        Text(
            text = "▾",
            color = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
            fontSize = 14.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { onHideDock() }
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun DockAppIcon(
    label: String,
    icon: ImageVector,
    bg: Color,
    isOpen: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (isOpen) Color(0xFF60A5FA) else Color.Transparent)
        )
    }
}

private fun readBatteryLevel(context: Context): Int {
    return try {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level >= 0 && scale > 0) (level * 100) / scale else 100
    } catch (_: Exception) {
        100
    }
}
