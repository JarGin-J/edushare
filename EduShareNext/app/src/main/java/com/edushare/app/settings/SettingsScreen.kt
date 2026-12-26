package com.edushare.app.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edushare.core.datastore.ThemeMode
import com.edushare.core.navigation.Routes

/**
 * 设置与账号页：显示模式（跟随系统/浅色/深色）+ 退出登录。
 * 以 lambda 注入，避免 app 之外的 feature 模块依赖本页导致循环依赖。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentMode: ThemeMode,
    onModeChange: (ThemeMode) -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit = {},
    onCheckUpdate: () -> Unit = {}
) {
    var showLogout by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置与账号", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MenuGroupTitle("外观")
            Text("显示模式", style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeMode.values().forEach { mode ->
                    FilterChip(
                        selected = currentMode == mode,
                        onClick = { onModeChange(mode) },
                        label = { Text(mode.label()) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            MenuGroupTitle("账号")
            MenuRow(Icons.Default.Lock, "修改密码", "校验原密码后设置新密码") { onNavigate(Routes.CHANGE_PASSWORD) }
            MenuRow(Icons.Default.History, "操作记录", "查看本人登录、发帖等操作日志") { onNavigate(Routes.OPERATION_LOG) }
            MenuRow(Icons.Default.Logout, "退出登录", "清除本机登录状态") { showLogout = true }

            MenuGroupTitle("关于")
            MenuRow(Icons.Default.Update, "版本更新", "当前版本 v" + com.edushare.app.BuildConfig.VERSION_NAME + "，点击检查更新") { onCheckUpdate() }
            MenuRow(Icons.Default.Info, "关于 APP", "版本信息与应用介绍") { onNavigate(Routes.ABOUT) }
        }
    }


    if (showLogout) {
        AlertDialog(
            onDismissRequest = { showLogout = false },
            title = { Text("退出登录") },
            text = { Text("确定要退出当前账号吗？") },
            confirmButton = {
                TextButton(onClick = { showLogout = false; onLogout() }) {
                    Text("退出", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { showLogout = false }) { Text("取消") } }
        )
    }
}

private fun ThemeMode.label() = when (this) {
    ThemeMode.AUTO -> "跟随系统"
    ThemeMode.LIGHT -> "浅色"
    ThemeMode.DARK -> "深色"
}

@Composable
private fun MenuGroupTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 14.dp, top = 18.dp, bottom = 8.dp)
    )
}

@Composable
private fun MenuRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(36.dp)
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
