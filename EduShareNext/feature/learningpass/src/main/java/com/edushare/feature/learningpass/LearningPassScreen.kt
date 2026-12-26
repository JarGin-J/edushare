package com.edushare.feature.learningpass

import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edushare.core.navigation.Routes
import com.edushare.core.ui.components.ErrorBanner
import com.edushare.core.ui.components.LoadingBox
import com.edushare.core.ui.components.SuccessNotice
import com.edushare.domain.model.CourseMatch
import com.edushare.domain.model.ImportResult
import com.edushare.domain.model.ImportedCourse

/** 学习通手机版登录页：用户在此自行登录，App 不接触账号密码。 */
private const val CHAOXING_URL = "https://passport2.chaoxing.com/mlogin"

/** 后端抓取时使用的课程域（与后端 courselistdata 请求域名一致）。 */
private const val COURSE_HOST_URL = "https://mooc1-1.chaoxing.com/"

/** 登录页初始缩放百分比（100=原始大小，数字越小页面越小）。 */
private const val INITIAL_SCALE = 60

/** 强制页面 viewport 按设备宽度显示，避免页面自带 meta 放大。 */
private const val VIEWPORT_JS = """
(function(){
  var meta = document.querySelector('meta[name="viewport"]');
  if (!meta) {
    meta = document.createElement('meta');
    meta.name = 'viewport';
    document.head.appendChild(meta);
  }
  meta.content = 'width=device-width, initial-scale=1.0';
})();
"""

/** 按 INITIAL_SCALE 整体缩放页面（body + html 的 CSS zoom）。 */
private fun zoomScript(): String =
    "(function(){" +
        "document.body.style.zoom='$INITIAL_SCALE%';" +
        "if(document.documentElement)document.documentElement.style.zoom='$INITIAL_SCALE%';" +
        "})()"

/** 移动版 UA：让学习通按手机端渲染，登录表单完整显示。 */
private const val MOBILE_UA = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
    "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

/** 从 WebView 会话中读取学习通域 Cookie（只含会话，不含账号密码）。 */
private fun readChaoxingCookie(): String? {
    val cm = CookieManager.getInstance()
    // 登录发生在 passport2，课程在 mooc1-1，会话 Cookie 的 domain 是 .chaoxing.com。
    // 单域 getCookie 在部分 Android 版本上返回不完整，合并多个域并按名称去重，取最新值。
    val domains = listOf(
        "https://passport2.chaoxing.com/",
        "https://mooc1-1.chaoxing.com/",
        "https://i.chaoxing.com/",
        "https://www.chaoxing.com/"
    )
    val merged = LinkedHashMap<String, String>()
    for (url in domains) {
        val raw = cm.getCookie(url) ?: continue
        for (part in raw.split(";")) {
            val item = part.trim()
            val idx = item.indexOf('=')
            if (idx > 0) {
                val key = item.substring(0, idx).trim()
                val value = item.substring(idx + 1).trim()
                if (key.isNotEmpty()) {
                    merged[key] = value
                }
            }
        }
    }
    if (merged.isEmpty()) return null
    return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
}

/**
 * 添加课程：全新设计。
 * 顶部 Hero 说明用途，中部两种录入方式切换（卡片式），下方分步骤/分组表单。
 * 账号密码永不进入 App/后端，登录仅在 WebView 内完成，只把会话 Cookie 交后端抓取。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearningPassScreen(
    viewModel: LearningPassViewModel = hiltViewModel(),
    // 导航回调：由宿主把 Routes.CERTIFICATION 交给 NavController；默认空实现保证本模块可独立编译。
    onNavigate: (String) -> Unit = {}
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var mode by remember { mutableStateOf(0) } // 0 手动创建 1 学习通导入
    val isCertified = state.isCertified

    Scaffold(
        topBar = { TopAppBar(title = { Text("添加课程") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            HeroCard()

            // 认证门禁提示：课程绑定到认证学校，未认证用户不可导入/创建
            CertNotice(isCertified = isCertified, onNavigate = onNavigate)

            // 方式切换：两张大卡片，选中态描边强调
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeCard(
                    icon = Icons.Default.Edit,
                    title = "手动创建",
                    subtitle = "逐门填写课程信息",
                    selected = mode == 0,
                    modifier = Modifier.weight(1f),
                    onClick = { mode = 0 }
                )
                ModeCard(
                    icon = Icons.Default.CloudDownload,
                    title = "学习通导入",
                    subtitle = "登录后自动抓取",
                    selected = mode == 1,
                    modifier = Modifier.weight(1f),
                    onClick = { mode = 1 }
                )
            }

            if (mode == 0) {
                ManualEntrySection(state, viewModel, isCertified, onNavigate)
            } else {
                LoginFetchSection(state, viewModel, isCertified, onNavigate)
            }
        }
    }
}

/** 顶部说明卡：告诉用户这里能做什么 + 安全承诺。 */
@Composable
private fun HeroCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.School, null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("把课程加入智学汇", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(2.dp))
                Text("手动创建，或登录学习通自动抓取课程。账号密码只在官方页面输入，App 不接触、不上传。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    }
}

/**
 * 认证提示：所有用户可见顶部说明；未认证用户额外显示门禁提示与前往认证入口。
 * 注意：certStatus 为跨模块 nullable 属性，已在 ViewModel 中解析为非空 Boolean，此处不再 smart cast。
 */
@Composable
private fun CertNotice(isCertified: Boolean, onNavigate: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCertified) MaterialTheme.colorScheme.surfaceVariant
                             else MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (isCertified) Icons.Default.Info else Icons.Default.Lock,
                    null,
                    tint = if (isCertified) MaterialTheme.colorScheme.onSurfaceVariant
                           else MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "课程将绑定到你的认证学校；未认证用户请先完成学校认证",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCertified) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onErrorContainer
                )
            }
            if (!isCertified) {
                Text(
                    "请先完成学校认证后再导入课程",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                TextButton(onClick = { onNavigate(Routes.CERTIFICATION) }) {
                    Text("前往认证")
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.ArrowForward, null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/** 方式选择卡：图标 + 标题 + 副标题，选中态主色描边。 */
@Composable
private fun ModeCard(
    icon: ImageVector, title: String, subtitle: String,
    selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val bg = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
             else MaterialTheme.colorScheme.surface
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .border(2.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = bg),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, null, tint = if (selected) MaterialTheme.colorScheme.primary
                 else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(26.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

/** 分组小标题：带图标的分区标题。 */
@Composable
private fun SectionLabel(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

/** 手动创建：必填/选填分组表单 + 草稿列表 + 导入操作。 */
@Composable
private fun ManualEntrySection(
    state: LearningPassState,
    viewModel: LearningPassViewModel,
    isCertified: Boolean,
    onNavigate: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var teacher by remember { mutableStateOf("") }
    var school by remember { mutableStateOf("") }
    var semester by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var classCode by remember { mutableStateOf("") }

    SectionLabel(Icons.Default.Edit, "课程信息")
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text("课程名称 *") }, modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = teacher, onValueChange = { teacher = it },
                    label = { Text("教师") }, modifier = Modifier.weight(1f), singleLine = true
                )
                OutlinedTextField(
                    value = semester, onValueChange = { semester = it },
                    label = { Text("学期") }, modifier = Modifier.weight(1f), singleLine = true
                )
            }
            OutlinedTextField(
                value = school, onValueChange = { school = it },
                label = { Text("学校") }, modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = code, onValueChange = { code = it },
                    label = { Text("课程编号") }, modifier = Modifier.weight(1f), singleLine = true
                )
                OutlinedTextField(
                    value = classCode, onValueChange = { classCode = it },
                    label = { Text("教学班编号") }, modifier = Modifier.weight(1f), singleLine = true
                )
            }
            Text("带 * 为必填，其余可留空。可连续添加多门后一起导入。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!isCertified) {
                Text(
                    "未认证用户不能创建课程，请先完成学校认证。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
                TextButton(onClick = { onNavigate(Routes.CERTIFICATION) }) {
                    Text("前往认证")
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.ArrowForward, null, modifier = Modifier.size(16.dp))
                }
            }
            Button(
                onClick = {
                    if (!isCertified) return@Button
                    if (name.isBlank()) return@Button
                    viewModel.addDraft(
                        ImportedCourse(
                            courseName = name.trim(),
                            teacherName = teacher.trim().ifBlank { null },
                            schoolName = school.trim().ifBlank { null },
                            semester = semester.trim().ifBlank { null },
                            courseCode = code.trim().ifBlank { null },
                            classCode = classCode.trim().ifBlank { null }
                        )
                    )
                    name = ""; teacher = ""; school = ""; semester = ""; code = ""; classCode = ""
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = isCertified
            ) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("添加到列表")
            }
        }
    }

    SectionLabel(Icons.Default.List, "待导入课程（${state.draftCourses.size}）")
    DraftList(state.draftCourses, viewModel, isCertified, onNavigate)

    state.message?.let { SuccessNotice(it) }
    state.error?.let { ErrorBanner(it) }
    if (state.loading) LoadingBox()
    state.result?.let { ImportResultCard(it) }
    if (state.matches.isNotEmpty()) MatchListCard(state.matches)
}

@Composable
private fun DraftList(
    courses: List<ImportedCourse>,
    viewModel: LearningPassViewModel,
    isCertified: Boolean,
    onNavigate: (String) -> Unit
) {
    if (courses.isEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Inbox, null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(30.dp))
                Text("还没有待导入课程", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    } else {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            LazyColumn(
                modifier = Modifier.heightIn(max = 220.dp).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(courses) { index, course ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(32.dp)) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("${index + 1}", fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(course.courseName, fontWeight = FontWeight.Medium)
                            Text(
                                listOfNotNull(course.teacherName, course.semester, course.courseCode).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.removeDraft(index) }) {
                            Icon(Icons.Default.DeleteOutline, "移除", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
        if (!isCertified) {
            Text(
                "请先完成学校认证后再导入课程",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
            TextButton(onClick = { onNavigate(Routes.CERTIFICATION) }) {
                Text("前往认证")
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Default.ArrowForward, null, modifier = Modifier.size(16.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (!isCertified) return@Button
                    viewModel.importCourses()
                },
                modifier = Modifier.weight(1f),
                enabled = isCertified
            ) {
                Icon(Icons.Default.Download, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("导入")
            }
            OutlinedButton(
                onClick = { if (!isCertified) return@OutlinedButton; viewModel.matchCourses() },
                modifier = Modifier.weight(1f),
                enabled = isCertified
            ) { Text("仅匹配") }
            OutlinedButton(onClick = { viewModel.clearDraft() }) { Text("清空") }
        }
    }
}

/**
 * 学习通导入：步骤化说明 + 抓取操作 + Cookie 兜底 + WebView 登录。
 * WebView 只用于登录；登录成功后从会话读取 Cookie 交后端 Jsoup 抓取。
 */
@Composable
private fun LoginFetchSection(
    state: LearningPassState,
    viewModel: LearningPassViewModel,
    isCertified: Boolean,
    onNavigate: (String) -> Unit
) {
    var manualCookie by remember { mutableStateOf("") }
    var loginMode by remember { mutableStateOf(0) } // 0 账号密码 1 会话抓取

    // 方式切换按钮：账号密码 / 会话抓取 二选一
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = loginMode == 0,
            onClick = { loginMode = 0 },
            label = { Text("账号密码登录") },
            leadingIcon = { if (loginMode == 0) Icon(Icons.Default.Check, null, Modifier.size(16.dp)) },
            modifier = Modifier.weight(1f)
        )
        FilterChip(
            selected = loginMode == 1,
            onClick = { loginMode = 1 },
            label = { Text("会话抓取") },
            leadingIcon = { if (loginMode == 1) Icon(Icons.Default.Check, null, Modifier.size(16.dp)) },
            modifier = Modifier.weight(1f)
        )
    }

    SectionLabel(Icons.Default.CloudDownload, "导入步骤")
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (loginMode == 0) {
                StepRow(1, "输入学习通账号密码，点「登录并抓取课程」")
                StepRow(2, "核对抓取到的课程草稿")
                StepRow(3, "在下方核对课程草稿并导入")
                Text("密码经加密后调用官方接口，不落库、不写日志。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                StepRow(1, "在下方官方页面登录学习通")
                StepRow(2, "点「读取会话并抓取」或粘贴 Cookie")
                StepRow(3, "在下方核对课程草稿并导入")
            }
        }
    }

    if (loginMode == 0) {

    SectionLabel(Icons.Default.Login, "账号密码登录")
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            var acc by remember { mutableStateOf("") }
            var pwd by remember { mutableStateOf("") }
            OutlinedTextField(
                value = acc, onValueChange = { acc = it },
                label = { Text("学习通账号（手机号/超星号）") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Default.Person, null) }
            )
            OutlinedTextField(
                value = pwd, onValueChange = { pwd = it },
                label = { Text("学习通密码") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                leadingIcon = { Icon(Icons.Default.Lock, null) }
            )
            if (!isCertified) {
                Text(
                    "请先完成学校认证后再导入课程",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
                TextButton(onClick = { onNavigate(Routes.CERTIFICATION) }) {
                    Text("前往认证")
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.ArrowForward, null, modifier = Modifier.size(16.dp))
                }
            }
            Button(
                onClick = {
                    if (!isCertified) return@Button
                    viewModel.loginWithPasswordAndFetch(acc, pwd)
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.loading && isCertified
            ) {
                Icon(Icons.Default.Login, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("登录并抓取课程")
            }
            Text("密码仅用于本次登录，经加密后调用学习通官方接口；不落库、不写日志。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    } else {

    SectionLabel(Icons.Default.Link, "会话抓取（WebView / 粘贴 Cookie）")
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!isCertified) {
                Text(
                    "请先完成学校认证后再导入课程",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
                TextButton(onClick = { onNavigate(Routes.CERTIFICATION) }) {
                    Text("前往认证")
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.ArrowForward, null, modifier = Modifier.size(16.dp))
                }
            }
            Button(
                onClick = {
                    if (!isCertified) return@Button
                    val cookie = readChaoxingCookie()
                    if (cookie.isNullOrBlank()) {
                        viewModel.log("未读取到学习通 Cookie，请先在下方登录")
                    } else {
                        viewModel.log("已读取会话 Cookie（长度 ${cookie.length}），交后端抓取")
                        viewModel.importSessionAndFetch(cookie, COURSE_HOST_URL)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = isCertified
            ) {
                Icon(Icons.Default.Cookie, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("读取会话并抓取课程")
            }
            OutlinedButton(
                onClick = {
                    if (!isCertified) return@OutlinedButton
                    viewModel.fetchAndImport(false)
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = isCertified
            ) {
                Text("抓取并直接导入")
            }
            OutlinedTextField(
                value = manualCookie, onValueChange = { manualCookie = it },
                label = { Text("或粘贴学习通 Cookie（浏览器 Network 复制）") },
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            OutlinedButton(
                onClick = {
                    if (!isCertified) return@OutlinedButton
                    if (manualCookie.isBlank()) {
                        viewModel.log("请先粘贴 Cookie")
                    } else {
                        viewModel.importSessionAndFetch(manualCookie, COURSE_HOST_URL)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = isCertified
            ) { Text("用粘贴的 Cookie 抓取") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { viewModel.clearSession() }, modifier = Modifier.weight(1f)) {
                    Text("清除会话")
                }
                OutlinedButton(onClick = { viewModel.clearLog() }, modifier = Modifier.weight(1f)) {
                    Text("清空日志")
                }
            }
        }
    }

    } // end else（会话抓取）

    // 状态提示（两种模式共用）
    state.message?.let { SuccessNotice(it) }
    state.error?.let { ErrorBanner(it) }
    if (state.sessionReady) SuccessNotice("会话已就绪")
    if (state.loading) LoadingBox()
    FetchLogPanel(state.captureLog, viewModel)

    if (state.matches.isNotEmpty()) MatchListCard(state.matches)

    // 抓取到的课程草稿：直接在原地显示并导入，无需切回「手动创建」
    if (state.draftCourses.isNotEmpty()) {
        SectionLabel(Icons.Default.List, "已抓取课程（${state.draftCourses.size}）· 核对后导入")
        DraftList(state.draftCourses, viewModel, isCertified, onNavigate)
    }

    // WebView 官方登录页只在会话抓取模式显示（账号密码模式不需要）
    if (loginMode == 1) {
    SectionLabel(Icons.Default.Web, "学习通官方登录页")
    Card(
        modifier = Modifier.fillMaxWidth().height(360.dp),
        shape = RoundedCornerShape(14.dp)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.useWideViewPort = false
                    settings.loadWithOverviewMode = false
                    settings.setSupportZoom(true)
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    settings.userAgentString = MOBILE_UA
                    CookieManager.getInstance().setAcceptCookie(true)
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            view?.evaluateJavascript(VIEWPORT_JS, null)
                            view?.evaluateJavascript(zoomScript(), null)
                        }
                    }
                    loadUrl(CHAOXING_URL)
                }
            },
            update = { webView ->
                if (webView.settings.userAgentString != MOBILE_UA) {
                    webView.settings.userAgentString = MOBILE_UA
                }
            }
        )
    }
    } // end if (loginMode == 1) WebView
}

/** 步骤行：序号圆点 + 文案。 */
@Composable
private fun StepRow(number: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("$number", style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface)
    }
}

/** 抓取日志面板：可折叠，显示会话读取/抓取提示（最多 30 条）。 */
@Composable
private fun FetchLogPanel(log: List<String>, viewModel: LearningPassViewModel) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "收起提示 (${log.size})" else "展开提示 (${log.size})")
            }
        }
        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 120.dp)
                    .verticalScroll(rememberScrollState())
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (log.isEmpty()) {
                    Text("暂无提示。", style = MaterialTheme.typography.bodySmall)
                } else {
                    log.forEach { line ->
                        Text(line, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportResultCard(result: ImportResult) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("导入结果", fontWeight = FontWeight.Bold)
            Text("新增 ${result.added.size} · 已有 ${result.existing.size} · 更新 ${result.updated.size}")
            Text("无法匹配 ${result.unmatched.size} · 已归档 ${result.archived.size}")
            if (result.unmatched.isNotEmpty()) {
                Text("无法匹配课程：", style = MaterialTheme.typography.bodySmall)
                result.unmatched.forEach { Text("· ${it.courseName}", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
private fun MatchListCard(matches: List<CourseMatch>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("匹配候选（${matches.size}）", fontWeight = FontWeight.Bold)
            LazyColumn(modifier = Modifier.heightIn(max = 160.dp)) {
                itemsIndexed(matches) { _, match ->
                    Text(
                        "${match.courseName} → ${match.matchType ?: "-"}（开课实例 ${match.offeringId}）",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
