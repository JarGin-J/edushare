package com.edushare.app.update

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edushare.app.BuildConfig

/**
 * 全局版本更新提醒：
 * 1. 进入 App 自动检查一次服务端当前发布版本，与本机 versionCode 不一致且服务端更新时弹窗提示；
 * 2. 强制更新版本不显示「稍后再说」，也不可点外部关闭；
 * 3. 手动检查无更新/失败时以 Toast 提示结果。
 */
@Composable
fun AppUpdateHost(viewModel: AppUpdateViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) { viewModel.checkAutomatically() }
    LaunchedEffect(state.hint) {
        val hint = state.hint
        if (!hint.isNullOrBlank()) {
            Toast.makeText(context, hint, Toast.LENGTH_SHORT).show()
            viewModel.clearHint()
        }
    }

    val latest = state.available
    if (latest != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismiss() },
            title = { Text("发现新版本 v" + latest.versionName, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("当前版本 v" + BuildConfig.VERSION_NAME + "，最新版本 v" + latest.versionName)
                    val notes = latest.releaseNotes
                    if (!notes.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text("本次更新：\n" + notes)
                    }
                    if (latest.forceUpdate) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "本次为重要版本更新，请升级后继续使用。",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val url = latest.downloadUrl
                    if (url.isNullOrBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
                        Toast.makeText(context, "下载地址暂不可用，请稍后重试", Toast.LENGTH_SHORT).show()
                    } else {
                        try {
                            if (!latest.forceUpdate) viewModel.dismiss()
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        } catch (t: Throwable) {
                            Toast.makeText(context, "无法打开下载页面", Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text("立即更新") }
            },
            dismissButton = {
                if (!latest.forceUpdate) {
                    TextButton(onClick = { viewModel.dismiss() }) { Text("稍后再说") }
                }
            }
        )
    }
}
