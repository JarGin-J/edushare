package com.edushare.feature.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edushare.core.ui.components.ErrorBanner
import com.edushare.core.ui.lifecycle.OnResume

/**
 * 学习分析：个人报告 + 课程群体分析。
 * 报告均附免责声明；群体样本不足时展示提示而非细分数据。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AnalysisScreen(
    onNavigate: (String) -> Unit = {},
    viewModel: AnalysisViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    OnResume { viewModel.loadPersonal(); viewModel.loadCourseInsight() }

    Scaffold(topBar = { TopAppBar(title = { Text("学习分析") }) }) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = state.tab) {
                Tab(selected = state.tab == 0, onClick = { viewModel.setTab(0); viewModel.loadPersonal() }) {
                    Text("个人分析", modifier = Modifier.padding(12.dp))
                }
                Tab(selected = state.tab == 1, onClick = { viewModel.setTab(1) }) {
                    Text("课程分析", modifier = Modifier.padding(12.dp))
                }
            }

            if (state.loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            state.error?.let { err ->
                ErrorBanner(err, onRetry = { viewModel.loadPersonal(); viewModel.loadCourseInsight() })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.tab == 0) {
                    item {
                        Button(
                            onClick = { viewModel.loadPersonal() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text("↻", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(8.dp))
                            Text("刷新个人报告")
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { viewModel.generateDiagnosis("PERSONAL") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(50),
                            enabled = !state.diagnosisGenerating
                        ) {
                            if (state.diagnosisGenerating) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("AI 正在分析…")
                            } else {
                                Text("✦ 生成 AI 学习诊断")
                            }
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { onNavigate(com.edushare.core.navigation.Routes.aiChat("PERSONAL", 0L)) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text("💬 就报告追问 AI · 基于你的笔记")
                        }
                    }
                    val report = state.personalReport
                    if (report == null) {
                        item { Text("暂无个人分析数据。", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        item { ReportCard(report) }
                    }
                    state.personalDiagnosis?.let { item { AiDiagnosisCard(it) } }
                } else {
                    item {
                        Text("选择课程", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        // FlowRow 自动换行，避免长课名被压成竖排
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.courses.take(4).forEach { c ->
                                FilterChip(
                                    selected = c.id == state.selectedCourseId,
                                    onClick = { viewModel.selectCourse(c.id) },
                                    label = { Text(c.name, maxLines = 1) }
                                )
                            }
                        }
                    }
                    val report = state.courseReport
                    if (report == null) {
                        item { Text("暂无课程分析数据。", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        val courseName = state.courses.firstOrNull { it.id == state.selectedCourseId }?.name
                        item { ReportCard(report, courseName = courseName) }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { viewModel.generateDiagnosis("COURSE") },
                                    modifier = Modifier.weight(1f),
                                    enabled = !state.diagnosisGenerating
                                ) {
                                    Text(if (state.diagnosisGenerating) "分析中…" else "✦ 生成诊断")
                                }
                                OutlinedButton(
                                    onClick = {
                                        state.selectedCourseId?.let { onNavigate(com.edushare.core.navigation.Routes.aiChat("COURSE", it)) }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("💬 问 AI")
                                }
                            }
                        }
                        state.courseDiagnosis?.let { item { AiDiagnosisCard(it) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportCard(
    report: com.edushare.domain.model.LearningReport,
    courseName: String? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            // 顶部品牌色条：给报告一个视觉焦点
            Spacer(
                Modifier.fillMaxWidth().height(5.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // 课程报告：真实课程名做主标题；summary 作为副标题（个人报告无课程名，直接显示 summary）
                if (courseName != null) {
                    Text(courseName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                report.summary?.let {
                    Text(
                        it,
                        style = if (courseName != null) MaterialTheme.typography.bodySmall
                                else MaterialTheme.typography.titleMedium,
                        fontWeight = if (courseName != null) FontWeight.Normal else FontWeight.Bold,
                        color = if (courseName != null) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurface
                    )
                }
                // 关键指标 Chip 行（FlowRow 自动换行，避免过多指标挤压）
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (report.totalNotes > 0) {
                        ReportStat("笔记总数", "${report.totalNotes}")
                    }
                    if (report.analyzedCount > 0) {
                        ReportStat("有效分析", "${report.analyzedCount}篇")
                    }
                    report.participantCount?.let {
                        ReportStat("参与人数", "$it")
                    }
                    if (report.feedbackCount > 0) {
                        ReportStat("教学反馈", "${report.feedbackCount}人")
                    }
                    if (report.viewCount > 0) {
                        ReportStat("浏览笔记", "${report.viewCount}次")
                    }
                }
                // 三评分条：完整度/准确性/逻辑（后端有值才显示，纯图表不堆数字）
                if (report.avgCompleteness != null || report.avgAccuracy != null || report.avgLogic != null) {
                    ReportSection("分析质量评分") {
                        ScoreBars(report.avgCompleteness, report.avgAccuracy, report.avgLogic)
                    }
                }
                // 掌握三态统计（仅个人报告；三态均为 0 时不显示，避免课程报告出现无意义 0）
                if (report.masteredCount + report.unmasteredCount + report.unstudiedCount > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReportStat("已掌握", "${report.masteredCount}")
                        ReportStat("未掌握", "${report.unmasteredCount}")
                        ReportStat("未学习", "${report.unstudiedCount}")
                    }
                    // 三态占比条：一眼看出掌握结构，而非只堆数字
                    MasteryDistributionBar(report.masteredCount, report.unmasteredCount, report.unstudiedCount)
                }
                if (report.insufficientSample) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            "样本量不足，暂不展示知识点细分。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
                // 知识点覆盖率条形图（替代原纯文字 bullets，数据来自打通后的 knowledgePoints）
                if (!report.insufficientSample && report.knowledgePoints.isNotEmpty()) {
                    ReportSection("知识点掌握") {
                        KnowledgeCoverageBars(report.knowledgePoints.take(12))
                    }
                }
                // 近8周学习行为趋势（个人：行为+笔记产出；课程：课程笔记上的行为）
                if (report.behaviorTrend.isNotEmpty()) {
                    ReportSection("学习活跃趋势") {
                        TrendBars(report.behaviorTrend, "每周学习行为次数")
                    }
                }
                if (report.noteTrend.isNotEmpty()) {
                    ReportSection("笔记产出趋势") {
                        TrendBars(report.noteTrend, "每周新增笔记")
                    }
                }
                if (!report.insufficientSample && report.weakPoints.isNotEmpty()) {
                    ReportSection("薄弱知识点") {
                        report.weakPoints.forEach { w -> ReportBullet(w) }
                    }
                }
                if (report.suggestions.isNotEmpty()) {
                    ReportSection("复习建议") {
                        report.suggestions.forEach { s -> ReportBullet(s) }
                    }
                }
                // 学习趋势（后端已计算的客观描述，直接展示不二次推断）
                if (report.trend.isNotEmpty()) {
                    ReportSection("学习趋势") {
                        report.trend.forEach { t -> ReportBullet(t) }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    report.disclaimer,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * 掌握三态占比条：用三段宽度反映已掌握/未掌握/未学习的相对占比（纯 UI 呈现，不改变统计口径）。
 * 全 0 时不绘制；用主题色区分，避免引入新颜色常量。
 */
@Composable
private fun MasteryDistributionBar(mastered: Int, unmastered: Int, unstudied: Int) {
    val total = mastered + unmastered + unstudied
    if (total <= 0) return
    val masteredW = mastered.toFloat() / total
    val unmasteredW = unmastered.toFloat() / total
    val unstudiedW = unstudied.toFloat() / total
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth().height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (mastered > 0) {
                Spacer(Modifier.weight(masteredW).fillMaxHeight().background(com.edushare.core.ui.theme.StatusSuccess))
            }
            if (unmastered > 0) {
                Spacer(Modifier.weight(unmasteredW).fillMaxHeight().background(com.edushare.core.ui.theme.StatusWarning))
            }
            if (unstudied > 0) {
                Spacer(Modifier.weight(unstudiedW).fillMaxHeight()
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // 只显示有值的图例，避免"已掌握 0% / 未掌握 0%"这类噪音
            if (mastered > 0) {
                LegendDot(com.edushare.core.ui.theme.StatusSuccess, "已掌握 ${(masteredW * 100).toInt()}%")
            }
            if (unmastered > 0) {
                LegendDot(com.edushare.core.ui.theme.StatusWarning, "未掌握 ${(unmasteredW * 100).toInt()}%")
            }
            if (unstudied > 0) {
                LegendDot(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), "未学习 ${(unstudiedW * 100).toInt()}%")
            }
        }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Spacer(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ReportStat(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun ReportSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Spacer(
                Modifier.size(width = 3.dp, height = 16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        content()
    }
}

@Composable
private fun ReportBullet(text: String) {
    Row(Modifier.fillMaxWidth()) {
        Text("•", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
    }
}
