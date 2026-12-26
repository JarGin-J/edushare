package com.edushare.app.diagnostic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 接口联通测试模组页面（隐藏入口：连点 5 次"我的"）。
 * 按任务分组展示每项接口的通过/失败、HTTP 状态、业务 code、耗时、数据摘要和报错。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticScreen(
    onBack: () -> Unit,
    viewModel: DiagnosticViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val grouped = state.results.groupBy { it.group }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("接口联通测试") },
                navigationIcon = { TextButton(onClick = onBack) { Text("返回") } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {

            // 顶部：目标地址 + 汇总 + 操作按钮
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "目标：${state.baseUrl}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { viewModel.runAll() }, enabled = !state.running) {
                        Text(if (state.running) "测试中…" else if (state.finished) "重新测试" else "开始测试")
                    }
                    Spacer(Modifier.width(12.dp))
                    if (state.finished) {
                        Text(
                            text = "通过 ${state.passCount} / ${state.results.size}，失败 ${state.failCount}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (state.failCount == 0) OkGreen else ErrorRed
                        )
                    } else if (!state.running) {
                        Text(
                            text = "共 ${viewModel.totalChecks} 项（${state.results.size} 项待测）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (state.running) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            HorizontalDivider()

            // 结果列表：按任务组显示
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                grouped.forEach { (task, results) ->
                    item(key = "header_$task") {
                        val groupPass = results.count { it.ok }
                        Text(
                            text = "$task  （$groupPass/${results.size} 通过）",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (results.all { it.ok }) OkGreen else ErrorRed,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(results, key = { "${it.group}_${it.name}_${it.path}" }) { result ->
                        ResultCard(result)
                    }
                }
                if (state.results.isEmpty() && !state.running) {
                    item {
                        Text(
                            text = "点击「开始测试」检测后端接口联通情况。\n按任务分组逐项验证，只读 GET 请求，不修改任何数据。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultCard(result: TestResult) {
    val bg = if (result.ok) OkBg else ErrorBg
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg, MaterialTheme.shapes.small)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (result.ok) "✓" else "✗",
                color = if (result.ok) OkGreen else ErrorRed,
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.width(8.dp))
            Text(text = result.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                text = "${result.elapsedMs}ms",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = result.path,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "HTTP ${result.httpCode} · code=${result.bizCode ?: "-"} · ${result.message}",
            style = MaterialTheme.typography.bodySmall
        )
        if (result.dataPreview.isNotBlank()) {
            Text(
                text = result.dataPreview,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        result.error?.let { err ->
            Spacer(Modifier.height(4.dp))
            Text(text = "报错：$err", style = MaterialTheme.typography.bodySmall, color = ErrorRed)
        }
    }
}

private val OkGreen = Color(0xFF2E7D32)
private val ErrorRed = Color(0xFFC62828)
private val OkBg = Color(0xFFE8F5E9)
private val ErrorBg = Color(0xFFFFEBEE)
