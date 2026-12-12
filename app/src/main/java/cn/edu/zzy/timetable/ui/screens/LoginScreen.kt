package cn.edu.zzy.timetable.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cn.edu.zzy.timetable.BuildConfig
import cn.edu.zzy.timetable.MainUiState

@Composable
fun LoginScreen(
    state: MainUiState,
    onLogin: (baseUrl: String, username: String, password: String, captcha: String?) -> Unit,
    onRefreshCaptcha: () -> Unit,
    onSkip: () -> Unit = {},
    onBackToLocal: () -> Unit = {},
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var baseUrl by rememberSaveable { mutableStateOf(BuildConfig.DEFAULT_SCHOOL_URL) }
    var showAdvanced by rememberSaveable { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var captcha by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val colorScheme = MaterialTheme.colorScheme

    androidx.compose.runtime.LaunchedEffect(state.captchaImage) {
        captcha = ""
    }
    val captchaBitmap = remember(state.captchaImage) {
        state.captchaImage?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }
    val showCaptcha = state.captchaImage != null || state.loginError?.contains("验证码") == true
    val canSubmit = !state.loginBusy && baseUrl.isNotBlank() && username.isNotBlank() &&
        password.isNotEmpty() && (!showCaptcha || captcha.isNotBlank())

    fun submit() {
        if (!canSubmit) return
        focusManager.clearFocus()
        showPassword = false
        onLogin(baseUrl.trim(), username, password, captcha.takeIf { it.isNotBlank() })
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colorScheme.primaryContainer.copy(alpha = 0.65f),
                        colorScheme.background,
                        colorScheme.background,
                    ),
                ),
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = colorScheme.primary.copy(alpha = 0.06f),
                radius = size.width * 0.55f,
                center = Offset(size.width * 1.02f, -size.width * 0.1f),
            )
            drawCircle(
                color = colorScheme.tertiary.copy(alpha = 0.05f),
                radius = size.width * 0.32f,
                center = Offset(-size.width * 0.05f, size.height * 0.72f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(18.dp))
            Surface(
                modifier = Modifier.size(68.dp),
                shape = RoundedCornerShape(22.dp),
                color = colorScheme.primary,
                shadowElevation = 6.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = colorScheme.onPrimary,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "郑职课表",
                style = MaterialTheme.typography.headlineMedium,
                color = colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (state.binding) {
                    "登录后自动同步教务课表，手动课程会保留"
                } else {
                    "郑州职业技术学院 · 直连正方教务"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(26.dp))

            Column(
                Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(
                        Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "登录教务系统",
                            style = MaterialTheme.typography.titleLarge,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = "使用学校正方教务系统的学号与密码",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(2.dp))

                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it.trim() },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("学号 / 工号") },
                            placeholder = { Text("如 2026xxxxxxxx") },
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Rounded.Person, contentDescription = null)
                            },
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next,
                            ),
                            enabled = !state.loginBusy,
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("密码") },
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Rounded.Lock, contentDescription = null)
                            },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        if (showPassword) Icons.Rounded.VisibilityOff
                                        else Icons.Rounded.Visibility,
                                        contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None
                            else PasswordVisualTransformation(),
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = if (showCaptcha) ImeAction.Next else ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            enabled = !state.loginBusy,
                        )

                        if (showCaptcha) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = captcha,
                                    onValueChange = { captcha = it.filter { ch -> ch.isLetterOrDigit() }.take(8) },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("验证码") },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { submit() }),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    enabled = !state.loginBusy,
                                )
                                Box(
                                    Modifier
                                        .width(112.dp)
                                        .height(56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colorScheme.surfaceContainerHigh)
                                        .clickable(enabled = !state.loginBusy, onClickLabel = "刷新验证码") {
                                            captcha = ""
                                            onRefreshCaptcha()
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (captchaBitmap != null) {
                                        Image(
                                            bitmap = captchaBitmap,
                                            contentDescription = "验证码，点击刷新",
                                            contentScale = ContentScale.Fit,
                                        )
                                    } else if (state.captchaImage != null) {
                                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text(
                                            "点击刷新",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colorScheme.primary,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "验证码仅发送给学校教务系统",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }

                        TextButton(
                            onClick = { showAdvanced = !showAdvanced },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        ) {
                            Icon(
                                if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("教务系统地址（高级）")
                        }

                        AnimatedVisibility(visible = showAdvanced) {
                            OutlinedTextField(
                                value = baseUrl,
                                onValueChange = { baseUrl = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("系统地址") },
                                supportingText = {
                                    Text("支持正方教务系统部署；默认已填写本校地址。")
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Done,
                                ),
                                enabled = !state.loginBusy,
                            )
                        }

                        AnimatedVisibility(visible = state.loginError != null) {
                            Surface(
                                color = colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = state.loginError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(2.dp))
                        Button(
                            onClick = { submit() },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            shape = RoundedCornerShape(14.dp),
                            enabled = canSubmit,
                        ) {
                            if (state.loginBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("正在登录…")
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Login,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("登录并同步")
                            }
                        }

                        TextButton(
                            onClick = if (state.binding) onBackToLocal else onSkip,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.loginBusy,
                        ) {
                            Text(
                                text = if (state.binding) "返回本地课表" else "跳过登录，先手动排课",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }

                Surface(
                    color = colorScheme.surface.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(17.dp).padding(top = 1.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "纯本地课表：密码与课表用系统密钥加密后保存在本机，" +
                                "登录与同步只直连学校服务器，不上传任何第三方。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Text(
                    text = "v${BuildConfig.VERSION_NAME} · 数据仅保存在这台设备",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}