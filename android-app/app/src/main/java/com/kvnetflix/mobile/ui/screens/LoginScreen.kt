package com.kvnetflix.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvnetflix.mobile.data.api.ApiClient
import com.kvnetflix.mobile.data.repository.UserDataRepository
import com.kvnetflix.mobile.ui.components.AppleGlassIconButton
import com.kvnetflix.mobile.ui.components.AppleSegmentedControl
import com.kvnetflix.mobile.ui.theme.KvTheme
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

@Composable
fun LoginScreen(
    userRepo: UserDataRepository?,
    language: String = "vi",
    onDismiss: () -> Unit,
    onRegister: () -> Unit,
    onForgotPassword: () -> Unit,
    onDeviceLogin: () -> Unit,
    onLoginSuccess: () -> Unit
) {
    var useCode by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val submit: () -> Unit = {
        scope.launch {
            isLoading = true
            error = null
            try {
                val response = if (useCode) {
                    if (code.length < 6) {
                        error = if (language == "vi") "Vui lòng nhập đủ 6 chữ số" else "Please enter the 6-digit code"
                        isLoading = false
                        return@launch
                    }
                    ApiClient.api.loginWithCode(mapOf("code" to code))
                } else {
                    if (email.isBlank()) {
                        error = if (language == "vi") "Vui lòng nhập email" else "Email is required"
                        isLoading = false
                        return@launch
                    }
                    if (password.isBlank()) {
                        error = if (language == "vi") "Vui lòng nhập mật khẩu" else "Password is required"
                        isLoading = false
                        return@launch
                    }
                    ApiClient.api.login(mapOf("email" to email.trim().lowercase(), "password" to password))
                }
                ApiClient.authToken = response.token
                userRepo?.saveAuthData(response.token, response.user)
                onLoginSuccess()
            } catch (e: Exception) {
                error = when (e) {
                    is HttpException -> {
                        try {
                            e.response()?.errorBody()?.string() ?: "Sign in failed (${e.code()})"
                        } catch (_: Exception) {
                            "Sign in failed (${e.code()})"
                        }
                    }
                    is UnknownHostException -> if (language == "vi") "Không thể kết nối máy chủ" else "Cannot reach server"
                    is SocketTimeoutException -> if (language == "vi") "Hết thời gian kết nối" else "Connection timed out"
                    else -> e.message ?: "Sign in failed"
                }
            } finally {
                isLoading = false
            }
        }
    }

    LoginScreenContent(
        language = language,
        useCode = useCode,
        email = email,
        password = password,
        code = code,
        isLoading = isLoading,
        error = error,
        onUseCodeChange = {
            useCode = it
            error = null
        },
        onEmailChange = { email = it },
        onPasswordChange = { password = it },
        onCodeChange = { if (it.length <= 6) code = it },
        onSubmit = submit,
        onDismiss = onDismiss,
        onRegister = onRegister,
        onForgotPassword = onForgotPassword,
        onDeviceLogin = onDeviceLogin
    )
}

@Composable
fun LoginScreenContent(
    language: String,
    useCode: Boolean,
    email: String,
    password: String,
    code: String,
    isLoading: Boolean,
    error: String?,
    onUseCodeChange: (Boolean) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
    onRegister: () -> Unit,
    onForgotPassword: () -> Unit,
    onDeviceLogin: () -> Unit
) {
    val colors = KvTheme.colors
    var passwordVisible by remember { mutableStateOf(false) }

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
                border = BorderStroke(0.5.dp, colors.borderSubtle),
                tonalElevation = 0.dp
            ) {
                Column(modifier = Modifier.padding(28.dp)) {
                    Text(
                        text = "KV Cinema",
                        color = colors.accentText,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (language == "vi") "Đăng nhập" else "Sign In",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.displaySmall
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    AppleSegmentedControl(
                        options = if (language == "vi") listOf("Email", "Mã ghép nối") else listOf("Email", "Pairing Code"),
                        selectedIndex = if (useCode) 1 else 0,
                        onSelected = { idx -> onUseCodeChange(idx == 1) }
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    if (useCode) {
                        OutlinedTextField(
                            value = code,
                            onValueChange = onCodeChange,
                            label = { Text(if (language == "vi") "Mã gồm 6 chữ số" else "6-digit pairing code") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                            textStyle = MaterialTheme.typography.headlineMedium.copy(
                                textAlign = TextAlign.Center,
                                letterSpacing = 8.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onDeviceLogin)
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = if (language == "vi") "Hoặc mở hướng dẫn ghép nối thiết bị" else "Or open device pairing guide",
                                color = colors.accentText,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = email,
                            onValueChange = onEmailChange,
                            label = { Text("Email") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            )
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = onPasswordChange,
                            label = { Text(if (language == "vi") "Mật khẩu" else "Password") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                        tint = colors.textMuted
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { onSubmit() })
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onForgotPassword)
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = if (language == "vi") "Quên mật khẩu?" else "Forgot password?",
                                color = colors.accentText,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    error?.let { msg ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.semanticRed.copy(alpha = 0.14f))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = msg,
                                color = colors.semanticRed,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = onSubmit,
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = CircleShape
                    ) {
                        Text(
                            text = when {
                                isLoading && language == "vi" -> "Đang đăng nhập..."
                                isLoading -> "Signing in..."
                                language == "vi" -> "Đăng nhập"
                                else -> "Sign In"
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onRegister),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (language == "vi") "Chưa có tài khoản? Đăng ký" else "Don't have an account? Sign Up",
                            color = colors.accentText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        AppleGlassIconButton(
            onClick = onDismiss,
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = if (language == "vi") "Quay lại" else "Back",
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
        )
    }
}
