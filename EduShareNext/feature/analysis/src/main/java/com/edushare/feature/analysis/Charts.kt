package com.edushare.feature.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edushare.domain.model.KnowledgePoint
import com.edushare.domain.model.StatPoint
import com.edushare.domain.model.AiDiagnosis
import com.edushare.domain.model.AiContentSummary
import kotlin.math.max

/**
 * 学习分析可视化组件（纯 Compose 自绘，无图表库依赖）。
 * 数据驱动、只读展示，不推断、不编造；空数据由调用方门控不显示。
 */

/** 知识点覆盖率横向条形图：每行 = 知识点名 + 覆盖率条 + 百分比。 */
@Composable
fun KnowledgeCoverageBars(points: List<KnowledgePoint>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        points.forEach { kp ->
            val pct = (kp.coverage ?: 0).coerceIn(0, 100)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        kp.name,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "$pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = coverageColor(pct)
                    )
                }
                Box(
                    Modifier.fillMaxWidth().height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (pct > 0) {
                        Box(
                            Modifier.fillMaxWidth(pct / 100f).fillMaxHeight()
                                .clip(RoundedCornerShape(50))
                                .background(coverageColor(pct))
                        )
                    }
                }
            }
        }
    }
}

/** 覆盖率配色：≥80 良好(绿) / ≥60 中等(橙) / <60 薄弱(红)。 */
@Composable
private fun coverageColor(pct: Int): Color = when {
    pct >= 80 -> com.edushare.core.ui.theme.StatusSuccess
    pct >= 60 -> com.edushare.core.ui.theme.StatusWarning
    else -> MaterialTheme.colorScheme.error
}

/** 三评分横向条：完整度/准确性/逻辑，0-100。 */
@Composable
fun ScoreBars(completeness: Double?, accuracy: Double?, logic: Double?) {
    val items = listOf(
        "内容完整度" to completeness,
        "分析准确性" to accuracy,
        "逻辑结构性" to logic
    ).filter { it.second != null }
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { (label, value) ->
            val v = (value ?: 0.0).coerceIn(0.0, 100.0).toInt()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    Text("$v", style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                Box(
                    Modifier.fillMaxWidth().height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (v > 0) {
                        Box(
                            Modifier.fillMaxWidth(v / 100f).fillMaxHeight()
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }
    }
}

/** 近8周趋势柱状图：每根柱按 value/max 归一，底部显示周标签。 */
@Composable
fun TrendBars(points: List<StatPoint>, title: String) {
    if (points.isEmpty()) return
    val peak = max(1, points.maxOf { it.value })
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            Modifier.fillMaxWidth().height(96.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            points.forEach { p ->
                val ratio = p.value.toFloat() / peak
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        if (p.value > 0) "${p.value}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        Modifier.fillMaxWidth(0.8f)
                            .height((72 * ratio).dp.coerceAtLeast(2.dp))
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        p.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** AI 学习诊断卡片：展示叙述性诊断 + 薄弱点专项建议，附模型留痕。 */
@Composable
fun AiDiagnosisCard(d: AiDiagnosis) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("✦", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text("AI 学习诊断", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            if (d.diagnosis.isNotBlank()) {
                Text(d.diagnosis, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface)
            }
            if (d.advice.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("专项建议", style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    d.advice.lines().filter { it.isNotBlank() }.forEach { line ->
                        Row {
                            Text("•", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Text(line.trimStart('-', ' ', '·'), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            val meta = buildString {
                d.modelName?.let { append("模型：$it") }
                if (d.cached) {
                    if (isNotEmpty()) append(" · ")
                    append("缓存结果")
                }
            }
            if (meta.isNotBlank()) {
                Text(meta, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** scene 英文 → 中文展示名 */
private fun sceneLabel(scene: String): String = when (scene) {
    "NOTE_ANALYZE" -> "笔记分析"
    "AI_CHAT" -> "AI 问答"
    "REPORT_DIAGNOSIS" -> "学习诊断"
    "COURSE_NOTE_SUMMARY" -> "课程总结"
    else -> scene
}

/**
 * AI 生成内容归纳卡：顶部计数条（各 scene 次数）+ 可折叠的最近记录列表。
 * 数据来自后端 v9 用户维度记录表，只读展示。
 */
@Composable
fun AiContentSummaryCard(summary: AiContentSummary, expanded: Boolean, onToggle: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("我的 AI 内容", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("累计 ${summary.total} 次 AI 生成", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    "展开", tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // 各 scene 计数条
            if (summary.counts.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    summary.counts.filter { it.value > 0 }.forEach { (scene, count) ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text("${sceneLabel(scene)} $count", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                }
            }
            // 展开后显示最近记录
            if (expanded) {
                if (summary.recent.isEmpty()) {
                    Text("暂无记录", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        summary.recent.forEach { rec ->
                            Row(verticalAlignment = Alignment.Top) {
                                Surface(shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                                    Text(sceneLabel(rec.scene), style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    rec.title?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium, maxLines = 1)
                                    }
                                    rec.contentSummary?.let {
                                        Text(it, style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                    }
                                    rec.createdAt?.let {
                                        Text(it, style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
