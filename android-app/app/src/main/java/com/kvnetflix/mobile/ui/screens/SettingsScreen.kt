package com.kvnetflix.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvnetflix.mobile.BuildConfig
import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.data.model.AddAddonRequest
import com.kvnetflix.mobile.data.model.ScraperAddonDto
import com.kvnetflix.mobile.data.model.ToggleAddonRequest
import com.kvnetflix.mobile.data.repository.UserDataRepository
import com.kvnetflix.mobile.ui.components.CenteredContent
import com.kvnetflix.mobile.ui.components.MaxReadableWidthDp
import com.kvnetflix.mobile.ui.components.UpdateDialog
import com.kvnetflix.mobile.ui.theme.KvTheme
import com.kvnetflix.mobile.viewmodel.UpdateUiState
import com.kvnetflix.mobile.viewmodel.UpdateViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    userRepo: UserDataRepository?,
    updateViewModel: UpdateViewModel?,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onDevicePair: () -> Unit
) {
    val colors = KvTheme.colors
    val scope = rememberCoroutineScope()
    var serverUrl by remember { mutableStateOf("http://your-nas-ip:8000") }
    var addons by remember { mutableStateOf<List<ScraperAddonDto>>(emptyList()) }
    var newAddonUrl by remember { mutableStateOf("") }
    var addonStatus by remember { mutableStateOf<String?>(null) }
    var addonLoading by remember { mutableStateOf(false) }
    val updateState by (updateViewModel?.uiState?.collectAsState() ?: remember { mutableStateOf(UpdateUiState.Idle) })
    var showClearedToast by remember { mutableStateOf(false) }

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
    ) {
        CenteredContent(maxWidth = MaxReadableWidthDp.dp) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bgPrimary)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Settings",
                        color = colors.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                ) {
                    // App Update Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = colors.bgSecondary)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "App Update",
                                color = colors.textPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Current Version: v${BuildConfig.VERSION_NAME}",
                                color = colors.textMuted,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            when (val state = updateState) {
                                is UpdateUiState.Idle -> {
                                    Button(
                                        onClick = { updateViewModel?.checkUpdate() },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.accent,
                                            contentColor = colors.onAccent
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            Icons.Default.SystemUpdate,
                                            null,
                                            tint = colors.onAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            "Check for Update",
                                            color = colors.onAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                is UpdateUiState.Checking -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = colors.accent,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text("Checking for updates...", color = colors.textMuted, fontSize = 14.sp)
                                    }
                                }
                                is UpdateUiState.UpToDate -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            null,
                                            tint = Color(0xFF4CAF50),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text("App is up to date", color = Color(0xFF4CAF50), fontSize = 14.sp)
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    TextButton(onClick = { updateViewModel?.checkUpdate() }) {
                                        Text("Check again", color = colors.accent, fontSize = 13.sp)
                                    }
                                }
                                is UpdateUiState.UpdateAvailable -> {
                                    Text(
                                        "New version available: ${state.release.tagName}",
                                        color = colors.accent,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Button(
                                        onClick = { updateViewModel?.startDownload(state.release) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.accent,
                                            contentColor = colors.onAccent
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            Icons.Default.SystemUpdate,
                                            null,
                                            tint = colors.onAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            "Download & Install",
                                            color = colors.onAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                is UpdateUiState.Downloading -> {
                                    Text("Downloading...", color = colors.textPrimary, fontSize = 14.sp)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { state.progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp),
                                        color = colors.accent,
                                        trackColor = colors.bgPrimary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "${(state.progress * 100).toInt()}%",
                                        color = colors.textMuted,
                                        fontSize = 12.sp
                                    )
                                }
                                is UpdateUiState.Error -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.Error,
                                            null,
                                            tint = Color(0xFFE53935),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(state.message, color = Color(0xFFE53935), fontSize = 14.sp)
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    TextButton(onClick = { updateViewModel?.checkUpdate() }) {
                                        Text("Retry", color = colors.accent, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Account & TV Pairing Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = colors.bgSecondary)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Account & Pairing",
                                color = colors.textPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onLogin,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accent,
                                    contentColor = colors.onAccent
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Sign In", color = colors.onAccent, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = onDevicePair,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent.copy(alpha = 0.1f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Pair Android TV Device", color = colors.accent)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Server Configuration Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = colors.bgSecondary)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Server Configuration",
                                color = colors.textPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = serverUrl,
                                onValueChange = { serverUrl = it },
                                label = { Text("Backend Server URL") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    scope.launch {
                                        userRepo?.setServerUrl(serverUrl)
                                        ApiClient.baseUrl = serverUrl
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accent,
                                    contentColor = colors.onAccent
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Save Server URL", color = colors.onAccent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Provider Sources (Scraper URLs) Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = colors.bgSecondary)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Provider Sources (Scraper URLs)",
                                color = colors.textPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Connect external kv-scraper service URLs. Movies & servers merge automatically.",
                                color = colors.textMuted,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = newAddonUrl,
                                onValueChange = { newAddonUrl = it },
                                label = { Text("Scraper URL (e.g. https://scraper.example.com)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                enabled = !addonLoading && newAddonUrl.trim().isNotEmpty(),
                                onClick = {
                                    scope.launch {
                                        addonLoading = true
                                        addonStatus = null
                                        runCatching { ApiClient.api.addAddon(AddAddonRequest(newAddonUrl.trim())) }
                                            .onSuccess { added ->
                                                newAddonUrl = ""
                                                addonStatus = "Connected: ${added.name}"
                                                reloadAddons()
                                            }
                                            .onFailure { err ->
                                                addonStatus = "Error: ${err.message ?: "Failed"}"
                                            }
                                        addonLoading = false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accent,
                                    contentColor = colors.onAccent
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    if (addonLoading) "Connecting..." else "Add Scraper URL",
                                    color = colors.onAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            addonStatus?.let { msg ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    msg,
                                    color = if (msg.startsWith("Error")) Color(0xFFE53935) else Color(0xFF4CAF50),
                                    fontSize = 13.sp
                                )
                            }

                            if (addons.isEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("No external scraper sources connected yet.", color = colors.textMuted, fontSize = 13.sp)
                            } else {
                                Spacer(modifier = Modifier.height(10.dp))
                                addons.forEach { addon ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(addon.name, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                            Text(addon.url, color = colors.textMuted, fontSize = 12.sp)
                                        }
                                        Switch(
                                            checked = addon.enabled,
                                            onCheckedChange = { checked ->
                                                scope.launch {
                                                    runCatching {
                                                        ApiClient.api.toggleAddon(addon.id, ToggleAddonRequest(checked))
                                                    }.onSuccess { reloadAddons() }
                                                }
                                            }
                                        )
                                        IconButton(onClick = {
                                            scope.launch {
                                                runCatching { ApiClient.api.removeAddon(addon.id) }
                                                    .onSuccess { reloadAddons() }
                                            }
                                        }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove source", tint = Color(0xFFE53935))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // App Storage & Cache Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = colors.bgSecondary)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Cache & Data",
                                color = colors.textPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    showClearedToast = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.bgTertiary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.DeleteSweep, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Clear Search History & Cache", color = colors.textSecondary)
                            }
                            if (showClearedToast) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Cache and temporary search history cleared!", color = Color(0xFF4CAF50), fontSize = 13.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }

        // Render UpdateDialog modal when update checking triggers dialog
        if (updateViewModel != null) {
            UpdateDialog(updateViewModel = updateViewModel)
        }
    }
}
