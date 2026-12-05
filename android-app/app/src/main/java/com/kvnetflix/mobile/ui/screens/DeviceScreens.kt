package com.kvnetflix.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.ui.components.AppleGlassIconButton
import com.kvnetflix.mobile.ui.theme.KvTheme
import com.kvnetflix.mobile.viewmodel.AccountViewModel
import com.kvnetflix.mobile.viewmodel.PairingUiState
import com.kvnetflix.mobile.viewmodel.PairingViewModel
import kotlinx.coroutines.launch

@Composable
fun DevicePairScreen(
    accountViewModel: AccountViewModel,
    isAuthenticated: Boolean,
    language: String = "vi",
    onBack: () -> Unit,
    onLogin: () -> Unit
) {
    val colors = KvTheme.colors
    val acc by accountViewModel.uiState.collectAsState()
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(isAuthenticated) {
        if (isAuthenticated && acc.linkCode == null) {
            accountViewModel.generateLinkCode()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = colors.bgSecondary,
                border = BorderStroke(0.5.dp, colors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(colors.accentBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Devices,
                            contentDescription = null,
                            tint = colors.accentText,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = if (language == "vi") "Ghép nối Android TV" else "Pair Android TV",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (language == "vi") {
                            "Nhập mã này trên ứng dụng TV để đăng nhập tức thì. Mã có hiệu lực trong 5 phút."
                        } else {
                            "Enter this code on your TV app to sign in instantly. Expires in 5 minutes."
                        },
                        color = colors.textMuted,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    if (!isAuthenticated) {
                        Button(
                            onClick = onLogin,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.onAccent
                            ),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(
                                text = if (language == "vi") "Đăng nhập để tạo mã" else "Sign In to Generate Code",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (acc.linkCode != null) {
                        val code = acc.linkCode!!
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.bgTertiary)
                                .clickable { clipboard.setText(AnnotatedString(code)) }
                                .padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = code,
                                color = colors.accentText,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 4.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (language == "vi") "Chạm để sao chép" else "Tap to copy",
                            color = colors.textMuted,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = { accountViewModel.generateLinkCode() },
                            enabled = !acc.isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.onAccent
                            ),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(
                                text = if (language == "vi") "Tạo mã mới" else "Refresh Code",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (acc.isBusy) {
                        CircularProgressIndicator(color = colors.accent)
                    } else {
                        Button(
                            onClick = { accountViewModel.generateLinkCode() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.onAccent
                            ),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(
                                text = if (language == "vi") "Tạo mã ghép nối" else "Generate Pairing Code",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        AppleGlassIconButton(
            onClick = onBack,
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = if (language == "vi") "Quay lại" else "Back",
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
        )
    }
}

@Composable
fun DeviceLoginScreen(
    pairingViewModel: PairingViewModel,
    language: String = "vi",
    onBack: () -> Unit,
    onSuccess: () -> Unit
) {
    val colors = KvTheme.colors
    val state by pairingViewModel.uiState.collectAsState()
    var code by remember { mutableStateOf("") }

    LaunchedEffect(state) {
        if (state is PairingUiState.Success) {
            pairingViewModel.resetState()
            onSuccess()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = colors.bgSecondary,
                border = BorderStroke(0.5.dp, colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(28.dp)) {
                    Text(
                        text = if (language == "vi") "Đăng nhập bằng mã" else "Device Code Login",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (language == "vi") {
                            "Nhập mã 6 chữ số được tạo từ thiết bị đã đăng nhập."
                        } else {
                            "Enter the 6-digit code generated on a signed-in device."
                        },
                        color = colors.textMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(20.dp))

                    OutlinedTextField(
                        value = code,
                        onValueChange = { if (it.length <= 6) code = it },
                        label = { Text(if (language == "vi") "Mã 6 chữ số" else "6-digit code") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        textStyle = MaterialTheme.typography.headlineMedium.copy(
                            textAlign = TextAlign.Center,
                            letterSpacing = 8.sp
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (state is PairingUiState.Error) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = (state as PairingUiState.Error).message,
                            color = colors.semanticRed,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = { pairingViewModel.loginWithCode(code) },
                        enabled = code.length == 6 && state !is PairingUiState.Loading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(
                            text = if (state is PairingUiState.Loading) {
                                if (language == "vi") "Đang kết nối..." else "Connecting..."
                            } else {
                                if (language == "vi") "Xác nhận" else "Pair Device"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        AppleGlassIconButton(
            onClick = onBack,
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = if (language == "vi") "Quay lại" else "Back",
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
        )
    }
}

@Composable
fun ResetPasswordScreen(
    language: String = "vi",
    onBack: () -> Unit,
    onResetSuccess: () -> Unit
) {
    val colors = KvTheme.colors
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var recoveryKey by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = colors.bgSecondary,
                border = BorderStroke(0.5.dp, colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.LockReset,
                        contentDescription = null,
                        tint = colors.accentText,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (language == "vi") "Đặt lại mật khẩu" else "Reset Password",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (language == "vi") {
                            "Dùng mã khôi phục đã lưu trong phần Tài khoản để tạo mật khẩu mới."
                        } else {
                            "Use your saved recovery key to set a new password."
                        },
                        color = colors.textMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(18.dp))

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = recoveryKey,
                        onValueChange = { recoveryKey = it },
                        label = { Text(if (language == "vi") "Mã khôi phục" else "Recovery Key") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = { Text(if (language == "vi") "Mật khẩu mới" else "New Password") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    error?.let { msg ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(text = msg, color = colors.semanticRed, style = MaterialTheme.typography.bodySmall)
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            scope.launch {
                                if (email.isBlank() || recoveryKey.isBlank() || newPassword.length < 6) {
                                    error = if (language == "vi") {
                                        "Vui lòng nhập đầy đủ và mật khẩu >= 6 ký tự"
                                    } else {
                                        "Fill all fields; password must be at least 6 characters"
                                    }
                                    return@launch
                                }
                                isLoading = true
                                error = null
                                try {
                                    ApiClient.api.resetPassword(
                                        mapOf(
                                            "email" to email.trim().lowercase(),
                                            "recovery_key" to recoveryKey.trim(),
                                            "new_password" to newPassword
                                        )
                                    )
                                    onResetSuccess()
                                } catch (e: Exception) {
                                    error = e.message ?: "Reset failed"
                                } finally {
                                    isLoading = false
                                }
                            }
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(
                            text = if (isLoading) {
                                if (language == "vi") "Đang xử lý..." else "Updating..."
                            } else {
                                if (language == "vi") "Đặt lại mật khẩu" else "Update Password"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        AppleGlassIconButton(
            onClick = onBack,
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = if (language == "vi") "Quay lại" else "Back",
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
        )
    }
}
