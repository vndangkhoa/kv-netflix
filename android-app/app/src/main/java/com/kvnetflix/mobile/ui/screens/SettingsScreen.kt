package com.kvnetflix.mobile.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.kvnetflix.mobile.BuildConfig
import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.data.api.ReleaseInfo
import com.kvnetflix.mobile.data.model.AddAddonRequest
import com.kvnetflix.mobile.data.model.ScraperAddonDto
import com.kvnetflix.mobile.data.model.ToggleAddonRequest
import com.kvnetflix.mobile.data.model.UserProfile
import com.kvnetflix.mobile.data.repository.UserDataRepository
import com.kvnetflix.mobile.ui.adaptive.LocalChromePadding
import com.kvnetflix.mobile.ui.adaptive.LocalWindowState
import com.kvnetflix.mobile.ui.adaptive.NavigationChromeMode
import com.kvnetflix.mobile.ui.components.AppleGlassIconButton
import com.kvnetflix.mobile.ui.components.AppleGroupedRow
import com.kvnetflix.mobile.ui.components.AppleGroupedSection
import com.kvnetflix.mobile.ui.components.AppleInsetDivider
import com.kvnetflix.mobile.ui.components.AppleSegmentedControl
import com.kvnetflix.mobile.ui.components.CenteredContent
import com.kvnetflix.mobile.ui.components.MaxReadableWidthDp
import com.kvnetflix.mobile.ui.components.UpdateDialog
import com.kvnetflix.mobile.ui.components.contentHorizontalPadding
import com.kvnetflix.mobile.ui.theme.KvTheme
import com.kvnetflix.mobile.ui.theme.tabular
import com.kvnetflix.mobile.viewmodel.SearchViewModel
import com.kvnetflix.mobile.viewmodel.UpdateUiState
import com.kvnetflix.mobile.viewmodel.UpdateViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(
    userRepo: UserDataRepository?,
    updateViewModel: UpdateViewModel?,
    searchViewModel: SearchViewModel? = null,
    isAuthenticated: Boolean = false,
    userProfile: UserProfile? = null,
    language: String = "vi",
    onLanguageChange: (String) -> Unit = {},
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onDevicePair: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var serverUrl by remember { mutableStateOf("http://your-nas-ip:8000") }
    var addons by remember { mutableStateOf<List<ScraperAddonDto>>(emptyList()) }
    var newAddonUrl by remember { mutableStateOf("") }
    var addonStatus by remember { mutableStateOf<String?>(null) }
    var addonLoading by remember { mutableStateOf(false) }
    val updateState by (updateViewModel?.uiState?.collectAsState()
        ?: remember { mutableStateOf(UpdateUiState.Idle) })
    var serverSavedFeedback by remember { mutableStateOf(false) }
    var cacheClearedFeedback by remember { mutableStateOf(false) }

    fun reloadAddons() {
        scope.launch {
            runCatching { ApiClient.api.listAddons().addons }
                .onSuccess { addons = it }
        }
    }

    LaunchedEffect(Unit) {
        reloadAddons()
        userRepo?.serverUrl?.collect {
            serverUrl = it
            reloadAddons()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        SettingsScreenContent(
            serverUrl = serverUrl,
            onServerUrlChange = {
                serverUrl = it
                serverSavedFeedback = false
            },
            onSaveServerUrl = {
                val cleaned = serverUrl.trim()
                if (cleaned.isNotBlank()) {
                    scope.launch {
                        userRepo?.setServerUrl(cleaned)
                        ApiClient.baseUrl = cleaned
                        serverSavedFeedback = true
                        reloadAddons()
                    }
                }
            },
            serverSavedFeedback = serverSavedFeedback,
            updateState = updateState,
            onCheckUpdate = { updateViewModel?.checkUpdate() },
            onDownloadUpdate = { rel: ReleaseInfo -> updateViewModel?.startDownload(rel) },
            isAuthenticated = isAuthenticated,
            userProfile = userProfile,
            language = language,
            onLanguageChange = onLanguageChange,
            onBack = onBack,
            onLogin = onLogin,
            onLogout = onLogout,
            onDevicePair = onDevicePair,
            onClearCache = {
                searchViewModel?.clearSearch()
                runCatching {
                    context.imageLoader.memoryCache?.clear()
                    context.imageLoader.diskCache?.clear()
                }
                cacheClearedFeedback = true
            },
            cacheClearedFeedback = cacheClearedFeedback,
            addons = addons,
            newAddonUrl = newAddonUrl,
            addonStatus = addonStatus,
            addonLoading = addonLoading,
            onNewAddonUrlChange = { newAddonUrl = it },
            onAddAddon = {
                val url = newAddonUrl.trim()
                if (url.isNotEmpty()) {
                    scope.launch {
                        addonLoading = true
                        addonStatus = null
                        runCatching { ApiClient.api.addAddon(AddAddonRequest(url)) }
                            .onSuccess { added ->
                                newAddonUrl = ""
                                addonStatus = if (language == "vi") {
                                    "Đã kết nối: ${added.name}"
                                } else {
                                    "Connected: ${added.name}"
                                }
                                reloadAddons()
                            }
                            .onFailure { err ->
                                addonStatus = "Error: ${err.message ?: "Failed"}"
                            }
                        addonLoading = false
                    }
                }
            },
            onToggleAddon = { id, checked ->
                scope.launch {
                    runCatching {
                        ApiClient.api.toggleAddon(id, ToggleAddonRequest(checked))
                    }.onSuccess { reloadAddons() }
                }
            },
            onRemoveAddon = { id ->
                scope.launch {
                    runCatching { ApiClient.api.removeAddon(id) }
                        .onSuccess { reloadAddons() }
                }
            }
        )

        if (updateViewModel != null) {
            UpdateDialog(updateViewModel = updateViewModel)
        }
    }
}

@Composable
fun SettingsScreenContent(
    serverUrl: String,
    onServerUrlChange: (String) -> Unit,
    onSaveServerUrl: () -> Unit,
    serverSavedFeedback: Boolean,
    updateState: UpdateUiState,
    onCheckUpdate: () -> Unit,
    onDownloadUpdate: (ReleaseInfo) -> Unit,
    isAuthenticated: Boolean,
    userProfile: UserProfile?,
    language: String,
    onLanguageChange: (String) -> Unit,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onDevicePair: () -> Unit,
    onClearCache: () -> Unit,
    cacheClearedFeedback: Boolean,
    addons: List<ScraperAddonDto> = emptyList(),
    newAddonUrl: String = "",
    addonStatus: String? = null,
    addonLoading: Boolean = false,
    onNewAddonUrlChange: (String) -> Unit = {},
    onAddAddon: () -> Unit = {},
    onToggleAddon: (Int, Boolean) -> Unit = { _, _ -> },
    onRemoveAddon: (Int) -> Unit = {}
) {
    val colors = KvTheme.colors
    val windowState = LocalWindowState.current
    val chromePadding = LocalChromePadding.current
    val horizontalPad = contentHorizontalPadding(windowState)
    val showBackButton = windowState.navigationChromeMode == NavigationChromeMode.FloatingBottomTabBar ||
        windowState.navigationChromeMode == NavigationChromeMode.VerticalRail

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
    ) {
        CenteredContent(maxWidth = MaxReadableWidthDp.dp) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = chromePadding.top)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBackButton) {
                        AppleGlassIconButton(
                            onClick = onBack,
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (language == "vi") "Quay lại" else "Back"
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    Text(
                        text = if (language == "vi") "Cài đặt" else "Settings",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.displayMedium,
                        fontSize = if (windowState.isWide) 32.sp else 28.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = horizontalPad)
                        .padding(top = 4.dp, bottom = chromePadding.bottom + 28.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    // Account & TV Pairing
                    AppleGroupedSection(
                        header = if (language == "vi") "Tài khoản & TV" else "Account & Pairing"
                    ) {
                        if (isAuthenticated && userProfile != null) {
                            AppleGroupedRow(
                                icon = Icons.Rounded.Person,
                                iconBg = colors.semanticBlue,
                                title = userProfile.name,
                                subtitle = userProfile.email,
                                showChevron = false
                            )
                            AppleInsetDivider()
                            AppleGroupedRow(
                                icon = Icons.Rounded.Devices,
                                iconBg = colors.semanticIndigo,
                                title = if (language == "vi") "Ghép nối Android TV" else "Pair Android TV Device",
                                onClick = onDevicePair
                            )
                            AppleInsetDivider()
                            AppleGroupedRow(
                                icon = Icons.AutoMirrored.Rounded.Logout,
                                title = if (language == "vi") "Đăng xuất" else "Sign Out",
                                destructive = true,
                                showChevron = false,
                                onClick = onLogout
                            )
                        } else {
                            AppleGroupedRow(
                                icon = Icons.Rounded.Person,
                                iconBg = colors.semanticBlue,
                                title = if (language == "vi") "Đăng nhập" else "Sign In",
                                subtitle = if (language == "vi") "Đồng bộ phim đã lưu & lịch sử xem" else "Sync saved library & watch history",
                                onClick = onLogin
                            )
                            AppleInsetDivider()
                            AppleGroupedRow(
                                icon = Icons.Rounded.Devices,
                                iconBg = colors.semanticIndigo,
                                title = if (language == "vi") "Ghép nối Android TV" else "Pair Android TV Device",
                                onClick = onDevicePair
                            )
                        }
                    }

                    // Language
                    AppleGroupedSection(
                        header = if (language == "vi") "Ngôn ngữ" else "Language",
                        footer = if (language == "vi") {
                            "Giao diện tự động theo chế độ Sáng/Tối của hệ thống."
                        } else {
                            "Appearance automatically follows your system Light or Dark mode."
                        }
                    ) {
                        Box(modifier = Modifier.padding(12.dp)) {
                            AppleSegmentedControl(
                                options = listOf("Tiếng Việt", "English"),
                                selectedIndex = if (language == "vi") 0 else 1,
                                onSelected = { idx -> onLanguageChange(if (idx == 0) "vi" else "en") }
                            )
                        }
                    }

                    // Software Update
                    AppleGroupedSection(
                        header = if (language == "vi") "Cập nhật phần mềm" else "Software Update"
                    ) {
                        AppleGroupedRow(
                            icon = Icons.Rounded.Info,
                            iconBg = colors.bgTertiary,
                            iconTint = colors.textPrimary,
                            title = if (language == "vi") "Phiên bản hiện tại" else "Current Version",
                            trailingContent = {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    color = colors.textMuted,
                                    style = MaterialTheme.typography.bodyMedium.tabular()
                                )
                            },
                            showChevron = false
                        )
                        AppleInsetDivider()

                        when (updateState) {
                            is UpdateUiState.Idle -> {
                                AppleGroupedRow(
                                    icon = Icons.Rounded.SystemUpdate,
                                    iconBg = colors.semanticGreen,
                                    title = if (language == "vi") "Kiểm tra cập nhật" else "Check for Updates",
                                    onClick = onCheckUpdate
                                )
                            }
                            is UpdateUiState.Checking -> {
                                AppleGroupedRow(
                                    icon = Icons.Rounded.SystemUpdate,
                                    iconBg = colors.semanticGreen,
                                    title = if (language == "vi") "Đang kiểm tra..." else "Checking for updates...",
                                    showChevron = false,
                                    trailingContent = {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = colors.accent,
                                            strokeWidth = 2.dp
                                        )
                                    }
                                )
                            }
                            is UpdateUiState.UpToDate -> {
                                AppleGroupedRow(
                                    icon = Icons.Rounded.CheckCircle,
                                    iconBg = colors.semanticGreen,
                                    title = if (language == "vi") "Đã là phiên bản mới nhất" else "App is up to date",
                                    trailingText = if (language == "vi") "Kiểm tra lại" else "Recheck",
                                    onClick = onCheckUpdate
                                )
                            }
                            is UpdateUiState.UpdateAvailable -> {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = if (language == "vi") {
                                            "Có bản cập nhật mới: ${updateState.release.tagName}"
                                        } else {
                                            "New version available: ${updateState.release.tagName}"
                                        },
                                        color = colors.accentText,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = { onDownloadUpdate(updateState.release) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.accent,
                                            contentColor = colors.onAccent
                                        ),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                    ) {
                                        Text(
                                            text = if (language == "vi") "Tải & Cài đặt" else "Download & Install",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            is UpdateUiState.Downloading -> {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (language == "vi") "Đang tải..." else "Downloading...",
                                            color = colors.textPrimary,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = "${(updateState.progress * 100).toInt()}%",
                                            color = colors.accentText,
                                            style = MaterialTheme.typography.labelLarge.tabular()
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { updateState.progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                        color = colors.accent,
                                        trackColor = colors.bgTertiary
                                    )
                                }
                            }
                            is UpdateUiState.Error -> {
                                AppleGroupedRow(
                                    icon = Icons.Rounded.ErrorOutline,
                                    iconBg = colors.semanticRed,
                                    title = updateState.message,
                                    trailingText = if (language == "vi") "Thử lại" else "Retry",
                                    onClick = onCheckUpdate
                                )
                            }
                        }
                    }

                    // Server Configuration
                    AppleGroupedSection(
                        header = if (language == "vi") "Máy chủ" else "Server"
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Dns,
                                    contentDescription = null,
                                    tint = colors.accentText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (language == "vi") "Địa chỉ máy chủ" else "Backend Server URL",
                                    color = colors.textPrimary,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = serverUrl,
                                onValueChange = onServerUrlChange,
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (serverSavedFeedback) {
                                    Text(
                                        text = if (language == "vi") "Đã lưu địa chỉ" else "Saved",
                                        color = colors.semanticGreen,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                } else {
                                    Spacer(modifier = Modifier.width(1.dp))
                                }
                                Button(
                                    onClick = onSaveServerUrl,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.bgTertiary,
                                        contentColor = colors.textPrimary
                                    ),
                                    shape = CircleShape,
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Text(
                                        text = if (language == "vi") "Lưu" else "Save",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    // External Scraper Provider Sources
                    AppleGroupedSection(
                        header = if (language == "vi") "Nguồn phim ngoài" else "Provider Sources",
                        footer = if (language == "vi") {
                            "Kết nối các dịch vụ kv-scraper bên ngoài để tự động gộp phim và máy chủ phát."
                        } else {
                            "Connect external kv-scraper service URLs. Movies & servers merge automatically."
                        }
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Extension,
                                    contentDescription = null,
                                    tint = colors.accentText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (language == "vi") "Thêm URL nguồn Scraper" else "External Scraper URLs",
                                    color = colors.textPrimary,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = newAddonUrl,
                                onValueChange = onNewAddonUrlChange,
                                placeholder = { Text("https://scraper.example.com") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                addonStatus?.let { msg ->
                                    Text(
                                        text = msg,
                                        color = if (msg.startsWith("Error")) colors.semanticRed else colors.semanticGreen,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 8.dp)
                                    )
                                } ?: Spacer(modifier = Modifier.weight(1f))

                                Button(
                                    enabled = !addonLoading && newAddonUrl.trim().isNotEmpty(),
                                    onClick = onAddAddon,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accent,
                                        contentColor = colors.onAccent
                                    ),
                                    shape = CircleShape,
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Text(
                                        text = when {
                                            addonLoading && language == "vi" -> "Đang kết nối..."
                                            addonLoading -> "Connecting..."
                                            language == "vi" -> "Thêm nguồn"
                                            else -> "Add Scraper URL"
                                        },
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        if (addons.isEmpty()) {
                            AppleInsetDivider()
                            Text(
                                text = if (language == "vi") {
                                    "Chưa có nguồn scraper nào được kết nối."
                                } else {
                                    "No external scraper sources connected yet."
                                },
                                color = colors.textMuted,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                            )
                        } else {
                            addons.forEach { addon ->
                                AppleInsetDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = addon.name,
                                            color = colors.textPrimary,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = addon.url,
                                            color = colors.textMuted,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = addon.enabled,
                                        onCheckedChange = { checked -> onToggleAddon(addon.id, checked) }
                                    )
                                    IconButton(onClick = { onRemoveAddon(addon.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = if (language == "vi") "Xóa nguồn" else "Remove source",
                                            tint = colors.semanticRed
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Storage & Cache
                    AppleGroupedSection(
                        header = if (language == "vi") "Bộ nhớ & Dữ liệu" else "Storage & Cache"
                    ) {
                        AppleGroupedRow(
                            icon = Icons.Rounded.DeleteSweep,
                            iconBg = colors.semanticOrange,
                            title = if (language == "vi") "Xóa bộ nhớ đệm & tìm kiếm" else "Clear Image Cache & Search",
                            subtitle = if (cacheClearedFeedback) {
                                if (language == "vi") "Đã dọn sạch bộ nhớ tạm" else "Cache and search history cleared"
                            } else null,
                            showChevron = false,
                            onClick = onClearCache
                        )
                    }
                }
            }
        }
    }
}
