package com.edushare.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edushare.core.common.AppAgreements
import com.edushare.core.common.KickoutBus

/**
 * 登录/注册页（FR-001~FR-005）：
 * 品牌暖白底 + 顶部柔和渐变光晕 + 登录卡片 + 协议入口；
 * 注册成功后自动登录，支持「记住账号」下次快速登录免重输账号。
 */
@Composable
fun AuthScreen(
    onLoginSuccess: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val rememberEnabled by viewModel.rememberEnabled.collectAsStateWithLifecycle(initialValue = false)
    val rememberedAccount by viewModel.rememberedAccount.collectAsStateWithLifecycle(initialValue = "")

    var isRegister by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var rememberChecked by remember { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) }
    var agreementTab by remember { mutableStateOf<String?>(null) }
    var prefLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(rememberEnabled, rememberedAccount) {
        if (!prefLoaded) {
            rememberChecked = rememberEnabled
            if (rememberEnabled && !isRegister) username = rememberedAccount
            prefLoaded = true
        }
    }

    LaunchedEffect(state.user) {
        if (state.user != null) onLoginSuccess()
    }

    val kickoutMessage = KickoutBus.lastMessage
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // 顶部品牌暖色渐变光晕，弱化空白感
        Box(
            Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFE8EC),
                            Color(0xFFFDF3F0),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(56.dp))

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                shadowElevation = 10.dp,
                modifier = Modifier.size(88.dp)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_logo),
                        contentDescription = "智学汇",
                        modifier = Modifier.size(62.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "智学汇",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1F1D1A)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "校园知识共同体 · 让每份知识都被沉淀",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF7B736B)
            )

            Spacer(Modifier.height(28.dp))
            if (!kickoutMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                ) {
                    Text(
                        kickoutMessage,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AuthModeTab("登录", !isRegister) {
                            isRegister = false
                            if (rememberChecked) username = rememberedAccount
                            viewModel.clearError()
                        }
                        AuthModeTab("注册", isRegister) {
                            isRegister = true
                            viewModel.clearError()
                        }
                    }
                    HorizontalDivider(color = Color(0xFFF0ECE6), thickness = 0.8.dp)
                    Spacer(Modifier.height(20.dp))

                    AuthInput(
                        value = username,
                        onValueChange = { username = it },
                        hint = "用户名（账号）",
                        leadingIcon = Icons.Filled.Person
                    )
                    Spacer(Modifier.height(12.dp))
                    AuthInput(
                        value = password,
                        onValueChange = { password = it },
                        hint = "密码",
                        leadingIcon = Icons.Filled.Lock,
                        visualTransformation = if (passwordVisible) VisualTransformation.None
                        else PasswordVisualTransformation(),
                        trailingIcon = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        onTrailingClick = { passwordVisible = !passwordVisible }
                    )
                    if (isRegister) {
                        Spacer(Modifier.height(12.dp))
                        AuthInput(
                            value = nickname,
                            onValueChange = { nickname = it },
                            hint = "昵称（可选）",
                            leadingIcon = Icons.Filled.Person
                        )
                    }

                    if (!isRegister) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                rememberChecked = !rememberChecked
                                viewModel.rememberAccount(username, rememberChecked)
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = rememberChecked,
                                onCheckedChange = {
                                    rememberChecked = it
                                    viewModel.rememberAccount(username, it)
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("记住账号，下次快速登录", style = MaterialTheme.typography.bodySmall, color = Color(0xFF5C5852))
                        }
                    }

                    state.error?.let { err ->
                        Spacer(Modifier.height(10.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    if (state.registered) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "注册成功，正在自动登录…",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFF2442)
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = {
                            if (!isRegister) viewModel.rememberAccount(username, rememberChecked)
                            if (isRegister) {
                                viewModel.register(username, password, nickname.ifBlank { null })
                            } else {
                                viewModel.login(username, password)
                            }
                        },
                        enabled = !state.loading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF2442))
                    ) {
                        Text(
                            if (state.loading) "请稍候…" else if (isRegister) "注册并自动登录" else "登录",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.Center) {
                Text("登录或注册即表示同意", style = MaterialTheme.typography.labelSmall, color = Color(0xFF8A847C))
                Spacer(Modifier.width(2.dp))
                Text(
                    "《服务协议》",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFF2442),
                    modifier = Modifier.clickable { agreementTab = "terms" }
                )
                Text("与", style = MaterialTheme.typography.labelSmall, color = Color(0xFF8A847C))
                Text(
                    "《隐私保护协议》",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFF2442),
                    modifier = Modifier.clickable { agreementTab = "privacy" }
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "EduShare · 让知识在校园里流动",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFA09A92)
            )
            Spacer(Modifier.height(24.dp))
        }

        agreementTab?.let { tab ->
            AgreementDialog(tab) { agreementTab = null }
        }
    }
}

/** 协议详情弹窗：App 端独立文案，与 Web 端协议内容区分。 */
@Composable
private fun AgreementDialog(tab: String, onDismiss: () -> Unit) {
    val isPrivacy = tab == "privacy"
    val title = if (isPrivacy) AppAgreements.PRIVACY_TITLE else AppAgreements.TERMS_TITLE
    val clauses = if (isPrivacy) AppAgreements.PRIVACY else AppAgreements.TERMS
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                clauses.forEach {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Color(0xFF5C5852), lineHeight = 22.sp)
                    Spacer(Modifier.height(10.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("我已阅读") }
        }
    )
}

/** 登录/注册切换项：选中态加粗 + 品牌红短下划线。 */
@Composable
private fun AuthModeTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            label,
            style = if (selected) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Color(0xFF1F1D1A) else Color(0xFF8A847C),
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Box(
            Modifier.width(if (selected) 20.dp else 0.dp).height(2.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFFFF2442))
        )
    }
}

/** 带图标的轻量输入框：暖灰底 + 提示文字，密码支持可见切换。 */
@Composable
private fun AuthInput(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onTrailingClick: (() -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF6F4F0),
        modifier = Modifier.fillMaxWidth().height(50.dp)
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = Color(0xFFA09A92), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(hint, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFA09A92))
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    visualTransformation = visualTransformation,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFF1F1D1A)),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (trailingIcon != null && onTrailingClick != null) {
                Icon(
                    trailingIcon,
                    contentDescription = "切换密码显示",
                    tint = Color(0xFFA09A92),
                    modifier = Modifier.size(20.dp).clickable(onClick = onTrailingClick)
                )
            }
        }
    }
}
