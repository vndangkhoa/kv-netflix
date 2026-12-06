package com.kvnetflix.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvnetflix.mobile.data.model.Device
import com.kvnetflix.mobile.data.model.Movie
import com.kvnetflix.mobile.data.model.UserProfile
import com.kvnetflix.mobile.ui.adaptive.LocalChromePadding
import com.kvnetflix.mobile.ui.adaptive.LocalWindowState
import com.kvnetflix.mobile.ui.adaptive.NavigationChromeMode
import com.kvnetflix.mobile.ui.components.AppleGroupedRow
import com.kvnetflix.mobile.ui.components.AppleGroupedSection
import com.kvnetflix.mobile.ui.components.AppleInsetDivider
import com.kvnetflix.mobile.ui.components.AppleSegmentedControl
import com.kvnetflix.mobile.ui.components.CenteredContent
import com.kvnetflix.mobile.ui.components.MaxGridContentWidthDp
import com.kvnetflix.mobile.ui.components.MaxReadableWidthDp
import com.kvnetflix.mobile.ui.components.MovieCard
import com.kvnetflix.mobile.ui.components.TopUtilityCluster
import com.kvnetflix.mobile.ui.components.contentHorizontalPadding
import com.kvnetflix.mobile.ui.components.gridHorizontalSpacing
import com.kvnetflix.mobile.ui.components.gridVerticalSpacing
import com.kvnetflix.mobile.ui.components.rememberPosterGridCells
import com.kvnetflix.mobile.ui.theme.KvTheme
import com.kvnetflix.mobile.viewmodel.AccountUiState
import com.kvnetflix.mobile.viewmodel.AccountViewModel
import com.kvnetflix.mobile.viewmodel.MyListUiState
import com.kvnetflix.mobile.viewmodel.MyListViewModel
import kotlinx.coroutines.delay

@Composable
fun MyListScreen(
    viewModel: MyListViewModel,
    onMovieClick: (String) -> Unit,
    onLoginClick: () -> Unit,
    onBrowseMoviesClick: () -> Unit = {},
    isAuthenticated: Boolean = false,
    userProfile: UserProfile? = null,
    language: String = "vi",
    onLanguageToggle: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onAuthClick: () -> Unit = {},
    onLogout: () -> Unit = {},
    accountViewModel: AccountViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val accState by accountViewModel.uiState.collectAsState()

    LaunchedEffect(isAuthenticated) {
        if (isAuthenticated) accountViewModel.loadDevices()
    }
    LaunchedEffect(accState.message) {
        if (accState.message != null) {
            delay(2500)
            accountViewModel.clearMessage()
        }
    }

    MyListScreenContent(
        uiState = uiState,
        accountState = accState,
        isAuthenticated = isAuthenticated,
        userProfile = userProfile,
        language = language,
        onMovieClick = onMovieClick,
        onLoginClick = onLoginClick,
        onBrowseMoviesClick = onBrowseMoviesClick,
        onLogout = onLogout,
        onChangePassword = { cur, next -> accountViewModel.changePassword(cur, next) },
        onGenerateRecoveryKey = { accountViewModel.generateRecoveryKey() },
        onClearRecoveryKey = { accountViewModel.clearRecoveryKey() },
        onGenerateLinkCode = { accountViewModel.generateLinkCode() },
        onClearLinkCode = { accountViewModel.clearLinkCode() },
        onRemoveDevice = { id -> accountViewModel.removeDevice(id) },
        onLanguageToggle = onLanguageToggle,
        onSettingsClick = onSettingsClick,
        onAuthClick = onAuthClick
    )
}

@Composable
fun MyListScreenContent(
    uiState: MyListUiState,
    accountState: AccountUiState,
    isAuthenticated: Boolean,
    userProfile: UserProfile?,
    language: String,
    onMovieClick: (String) -> Unit,
    onLoginClick: () -> Unit,
    onBrowseMoviesClick: () -> Unit,
    onLogout: () -> Unit,
    onChangePassword: (String, String) -> Unit,
    onGenerateRecoveryKey: () -> Unit,
    onClearRecoveryKey: () -> Unit,
    onGenerateLinkCode: () -> Unit,
    onClearLinkCode: () -> Unit,
    onRemoveDevice: (Int) -> Unit,
    onLanguageToggle: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onAuthClick: () -> Unit = {},
    initialTab: Int = 0
) {
    val colors = KvTheme.colors
    val windowState = LocalWindowState.current
    val chromePadding = LocalChromePadding.current
    val horizontalPad = contentHorizontalPadding(windowState)
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }

    val tabs = if (language == "vi") {
        listOf("Khám phá", "Lịch sử", "Đã lưu", "Tài khoản")
    } else {
        listOf("Explore", "History", "Saved", "Account")
    }

    val showInlineUtilities = windowState.navigationChromeMode == NavigationChromeMode.FloatingBottomTabBar ||
        windowState.navigationChromeMode == NavigationChromeMode.VerticalRail

    CenteredContent(maxWidth = MaxGridContentWidthDp.dp) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgPrimary)
                .padding(top = chromePadding.top)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (language == "vi") "Thư viện" else "Library",
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.displayMedium,
                    fontSize = if (windowState.isWide) 32.sp else 28.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                )
                if (showInlineUtilities) {
                    TopUtilityCluster(
                        isAuthenticated = isAuthenticated,
                        language = language,
                        clearOverMedia = false,
                        onLanguageToggle = onLanguageToggle,
                        onSettingsClick = onSettingsClick,
                        onAuthClick = onAuthClick
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad)
            ) {
                AppleSegmentedControl(
                    options = tabs,
                    selectedIndex = selectedTab,
                    onSelected = { selectedTab = it },
                    modifier = Modifier.widthIn(max = 520.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (selectedTab) {
                0 -> ExploreTab(
                    movies = uiState.exploreMovies,
                    isLoading = uiState.isLoadingExplore,
                    language = language,
                    onMovieClick = onMovieClick,
                    onBrowseClick = onBrowseMoviesClick
                )
                1 -> MovieGridSection(
                    movies = uiState.watchHistory,
                    onMovieClick = onMovieClick,
                    emptyIcon = Icons.Rounded.History,
                    emptyTitle = if (language == "vi") "Chưa có lịch sử xem" else "No Watch History",
                    emptySubtitle = if (language == "vi") "Phim bạn đã xem sẽ xuất hiện tại đây." else "Movies and series you watch will appear here.",
                    actionLabel = if (language == "vi") "Khám phá phim" else "Browse Movies",
                    onAction = onBrowseMoviesClick,
                    showProgress = true
                )
                2 -> MovieGridSection(
                    movies = uiState.savedMovies,
                    onMovieClick = onMovieClick,
                    emptyIcon = Icons.Rounded.BookmarkBorder,
                    emptyTitle = if (language == "vi") "Chưa có phim đã lưu" else "Your Saved List is Empty",
                    emptySubtitle = if (language == "vi") "Chạm vào nút Lưu phim để thêm vào thư viện." else "Save titles you want to watch later.",
                    actionLabel = if (language == "vi") "Tìm phim hay" else "Explore Movies",
                    onAction = onBrowseMoviesClick
                )
                3 -> AccountTab(
                    accountState = accountState,
                    isAuthenticated = isAuthenticated,
                    userProfile = userProfile,
                    language = language,
                    onLoginClick = onLoginClick,
                    onLogout = onLogout,
                    onChangePassword = onChangePassword,
                    onGenerateRecoveryKey = onGenerateRecoveryKey,
                    onClearRecoveryKey = onClearRecoveryKey,
                    onGenerateLinkCode = onGenerateLinkCode,
                    onClearLinkCode = onClearLinkCode,
                    onRemoveDevice = onRemoveDevice
                )
            }
        }
    }
}

@Composable
private fun ExploreTab(
    movies: List<Movie>,
    isLoading: Boolean,
    language: String,
    onMovieClick: (String) -> Unit,
    onBrowseClick: () -> Unit
) {
    val colors = KvTheme.colors
    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = colors.accent)
        }
    } else {
        MovieGridSection(
            movies = movies,
            onMovieClick = onMovieClick,
            emptyIcon = Icons.Rounded.Explore,
            emptyTitle = if (language == "vi") "Chưa có gợi ý" else "Nothing to Explore Yet",
            emptySubtitle = if (language == "vi") "Kéo để làm mới hoặc quay lại trang chủ." else "Discover featured movies on Home.",
            actionLabel = if (language == "vi") "Về trang chủ" else "Go to Home",
            onAction = onBrowseClick
        )
    }
}

@Composable
private fun MovieGridSection(
    movies: List<Movie>,
    onMovieClick: (String) -> Unit,
    emptyIcon: ImageVector,
    emptyTitle: String,
    emptySubtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
    showProgress: Boolean = false
) {
    val colors = KvTheme.colors
    val windowState = LocalWindowState.current
    val chromePadding = LocalChromePadding.current
    val horizontalPad = contentHorizontalPadding(windowState)

    if (movies.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(colors.bgSecondary)
                        .border(0.5.dp, colors.borderSubtle, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = emptyIcon,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = emptyTitle,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = emptySubtitle,
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    ),
                    shape = CircleShape,
                    modifier = Modifier.height(44.dp)
                ) {
                    Text(text = actionLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    } else {
        LazyVerticalGrid(
            columns = rememberPosterGridCells(),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = horizontalPad,
                top = 4.dp,
                end = horizontalPad,
                bottom = chromePadding.bottom + 24.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(gridHorizontalSpacing()),
            verticalArrangement = Arrangement.spacedBy(gridVerticalSpacing())
        ) {
            items(movies, key = { it.slug }) { movie ->
                MovieCard(
                    movie = movie,
                    onClick = { onMovieClick(movie.slug) },
                    width = null,
                    progress = if (showProgress) movie.progress else null
                )
            }
        }
    }
}

@Composable
private fun AccountTab(
    accountState: AccountUiState,
    isAuthenticated: Boolean,
    userProfile: UserProfile?,
    language: String,
    onLoginClick: () -> Unit,
    onLogout: () -> Unit,
    onChangePassword: (String, String) -> Unit,
    onGenerateRecoveryKey: () -> Unit,
    onClearRecoveryKey: () -> Unit,
    onGenerateLinkCode: () -> Unit,
    onClearLinkCode: () -> Unit,
    onRemoveDevice: (Int) -> Unit
) {
    val colors = KvTheme.colors
    val chromePadding = LocalChromePadding.current
    val horizontalPad = contentHorizontalPadding(LocalWindowState.current)

    var showPw by remember { mutableStateOf(false) }
    var showRecovery by remember { mutableStateOf(false) }
    var showPairing by remember { mutableStateOf(false) }
    var deviceToDelete by remember { mutableStateOf<Device?>(null) }
    var pwCur by remember { mutableStateOf("") }
    var pwNew by remember { mutableStateOf("") }
    var pwCurVis by remember { mutableStateOf(false) }
    var pwNewVis by remember { mutableStateOf(false) }

    CenteredContent(maxWidth = MaxReadableWidthDp.dp) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = horizontalPad)
                .padding(top = 8.dp, bottom = chromePadding.bottom + 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            if (isAuthenticated && userProfile != null) {
                // Profile Card
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    val initials = userProfile.name.trim()
                        .split(Regex("\\s+"))
                        .take(2)
                        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                        .joinToString("")
                        .ifBlank { "KV" }

                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(colors.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            color = colors.onAccent,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = userProfile.name,
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = userProfile.email,
                        color = colors.textMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                accountState.message?.let { msg ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.bgSecondary)
                            .border(0.5.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Text(msg, color = colors.accentText, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                AppleGroupedSection(
                    header = if (language == "vi") "Bảo mật & Thiết bị" else "Account & Security"
                ) {
                    AppleGroupedRow(
                        icon = Icons.Rounded.Lock,
                        iconBg = colors.semanticBlue,
                        title = if (language == "vi") "Đổi mật khẩu" else "Change Password",
                        onClick = { showPw = true }
                    )
                    AppleInsetDivider()
                    AppleGroupedRow(
                        icon = Icons.Rounded.Key,
                        iconBg = colors.semanticOrange,
                        title = if (language == "vi") "Mã khôi phục tài khoản" else "Recovery Key",
                        onClick = {
                            onGenerateRecoveryKey()
                            showRecovery = true
                        }
                    )
                    AppleInsetDivider()
                    AppleGroupedRow(
                        icon = Icons.Rounded.Devices,
                        iconBg = colors.semanticIndigo,
                        title = if (language == "vi") "Ghép nối thiết bị TV" else "Pair TV Device",
                        onClick = {
                            onGenerateLinkCode()
                            showPairing = true
                        }
                    )
                }

                AppleGroupedSection(
                    header = if (language == "vi") "Thiết bị đã kết nối" else "Connected Devices"
                ) {
                    when {
                        accountState.isLoadingDevices -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(26.dp))
                            }
                        }
                        accountState.devices.isEmpty() -> {
                            AppleGroupedRow(
                                title = if (language == "vi") "Chưa có thiết bị nào" else "No connected devices",
                                showChevron = false
                            )
                        }
                        else -> {
                            accountState.devices.forEachIndexed { idx, device ->
                                if (idx > 0) AppleInsetDivider()
                                AppleGroupedRow(
                                    icon = Icons.Rounded.Smartphone,
                                    iconBg = colors.bgTertiary,
                                    iconTint = colors.textPrimary,
                                    title = device.name.ifBlank { "Device #${device.id}" },
                                    subtitle = device.createdAt.takeIf { it.isNotBlank() }?.let {
                                        if (language == "vi") "Đã thêm ${it.take(10)}" else "Added ${it.take(10)}"
                                    },
                                    showChevron = false,
                                    trailingContent = {
                                        IconButton(
                                            onClick = { deviceToDelete = device },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = if (language == "vi") "Xóa thiết bị" else "Remove device",
                                                tint = colors.semanticRed,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                AppleGroupedSection {
                    AppleGroupedRow(
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        title = if (language == "vi") "Đăng xuất" else "Sign Out",
                        destructive = true,
                        showChevron = false,
                        onClick = onLogout
                    )
                }
            } else {
                AppleGroupedSection {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 36.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(colors.bgTertiary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (language == "vi") "Đăng nhập KV Cinema" else "Sign in to KV Cinema",
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (language == "vi") {
                                "Đồng bộ danh sách phim, lịch sử xem và ghép nối TV."
                            } else {
                                "Sync your saved library, watch history, and TV pairing."
                            },
                            color = colors.textMuted,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = onLoginClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.onAccent
                            ),
                            shape = CircleShape,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = if (language == "vi") "Đăng nhập" else "Sign In",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPw) {
        AlertDialog(
            onDismissRequest = { showPw = false },
            containerColor = colors.bgElevated,
            title = {
                Text(
                    if (language == "vi") "Đổi mật khẩu" else "Change Password",
                    color = colors.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pwCur,
                        onValueChange = { pwCur = it },
                        label = { Text(if (language == "vi") "Mật khẩu hiện tại" else "Current Password") },
                        singleLine = true,
                        visualTransformation = if (pwCurVis) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { pwCurVis = !pwCurVis }, modifier = Modifier.size(44.dp)) {
                                Icon(
                                    if (pwCurVis) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (pwCurVis) "Hide password" else "Show password",
                                    tint = colors.textMuted
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pwNew,
                        onValueChange = { pwNew = it },
                        label = { Text(if (language == "vi") "Mật khẩu mới" else "New Password") },
                        singleLine = true,
                        visualTransformation = if (pwNewVis) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { pwNewVis = !pwNewVis }, modifier = Modifier.size(44.dp)) {
                                Icon(
                                    if (pwNewVis) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (pwNewVis) "Hide password" else "Show password",
                                    tint = colors.textMuted
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onChangePassword(pwCur, pwNew)
                        showPw = false
                        pwCur = ""
                        pwNew = ""
                    },
                    enabled = !accountState.isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) {
                    Text(if (language == "vi") "Lưu" else "Save", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPw = false }) {
                    Text(if (language == "vi") "Hủy" else "Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    if (showRecovery) {
        val key = accountState.recoveryKey
        AlertDialog(
            onDismissRequest = {
                showRecovery = false
                onClearRecoveryKey()
            },
            containerColor = colors.bgElevated,
            title = {
                Text(
                    if (language == "vi") "Mã khôi phục tài khoản" else "Account Recovery",
                    color = colors.textPrimary
                )
            },
            text = {
                Column {
                    Text(
                        text = if (language == "vi") {
                            "Lưu khóa này ở nơi an toàn để đặt lại mật khẩu khi cần."
                        } else {
                            "Save this recovery key somewhere safe. You can use it to reset your password if locked out."
                        },
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (key != null) {
                        val clipboard = LocalClipboardManager.current
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.bgTertiary)
                                .clickable { clipboard.setText(AnnotatedString(key)) }
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = key,
                                color = colors.accentText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (language == "vi") "Chạm để sao chép" else "Tap to copy",
                            color = colors.textMuted,
                            style = MaterialTheme.typography.labelMedium
                        )
                    } else {
                        CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(24.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRecovery = false
                        onClearRecoveryKey()
                    }
                ) {
                    Text(if (language == "vi") "Xong" else "Done", color = colors.accentText)
                }
            }
        )
    }

    if (showPairing) {
        val code = accountState.linkCode
        AlertDialog(
            onDismissRequest = {
                showPairing = false
                onClearLinkCode()
            },
            containerColor = colors.bgElevated,
            title = {
                Text(
                    if (language == "vi") "Ghép nối thiết bị" else "Device Pairing",
                    color = colors.textPrimary
                )
            },
            text = {
                Column {
                    Text(
                        text = if (language == "vi") {
                            "Nhập mã này trên Android TV hoặc thiết bị khác. Mã hết hạn sau 5 phút."
                        } else {
                            "Enter this code on another device to pair it with your account. Expires in 5 minutes."
                        },
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (code != null) {
                        val clipboard = LocalClipboardManager.current
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.bgTertiary)
                                .clickable { clipboard.setText(AnnotatedString(code)) }
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = code,
                                color = colors.accentText,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 3.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (language == "vi") "Chạm để sao chép" else "Tap to copy",
                            color = colors.textMuted,
                            style = MaterialTheme.typography.labelMedium
                        )
                    } else {
                        CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(24.dp))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onGenerateLinkCode,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) {
                    Text(
                        if (code != null) (if (language == "vi") "Làm mới" else "Refresh")
                        else (if (language == "vi") "Tạo mã" else "Generate")
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPairing = false
                        onClearLinkCode()
                    }
                ) {
                    Text(if (language == "vi") "Đóng" else "Close", color = colors.textSecondary)
                }
            }
        )
    }

    deviceToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { deviceToDelete = null },
            containerColor = colors.bgElevated,
            title = {
                Text(
                    if (language == "vi") "Xóa thiết bị?" else "Remove Device?",
                    color = colors.textPrimary
                )
            },
            text = {
                Text(
                    text = if (language == "vi") {
                        "\"${target.name.ifBlank { "Device #${target.id}" }}\" sẽ bị đăng xuất khỏi tài khoản này."
                    } else {
                        "\"${target.name.ifBlank { "Device #${target.id}" }}\" will be signed out of your account."
                    },
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveDevice(target.id)
                        deviceToDelete = null
                    }
                ) {
                    Text(
                        if (language == "vi") "Xóa" else "Remove",
                        color = colors.semanticRed,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deviceToDelete = null }) {
                    Text(if (language == "vi") "Hủy" else "Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}
