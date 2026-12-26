package com.edushare.feature.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edushare.core.ui.components.EmptyState
import com.edushare.core.ui.components.LoadingBox
import dev.jeziellago.compose.markdowntext.MarkdownText

/** AI 学习问答界面（阶段七）：基于笔记/课程上下文的对话式问答。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    contextType: String = "PERSONAL",
    contextId: Long = 0L,
    onBack: () -> Unit,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    LaunchedEffect(contextType, contextId) {
        viewModel.open(contextType, contextId)
    }
    // 新消息出现时滚动到底部
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.size - 1)
        }
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(state.session?.title ?: "AI 学习问答")
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") }
                },
                actions = {
                    IconButton(onClick = { viewModel.toggleHistory() }) {
                        Icon(Icons.Default.History, "历史对话")
                    }
                    IconButton(onClick = { viewModel.loadContentSummary() }) {
                        Icon(Icons.Default.Refresh, "刷新归纳")
                    }
                }
            )
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.draft,
                    onValueChange = { viewModel.setDraft(it) },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("问一个学习问题…") },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                FloatingActionButton(
                    onClick = { viewModel.send() },
                    modifier = Modifier.size(52.dp),
                    containerColor = if (state.draft.isNotBlank()) MaterialTheme.colorScheme.primary
                                     else MaterialTheme.colorScheme.surfaceVariant,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 0.dp)
                ) {
                    if (state.sending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            Icons.Default.Send, "发送",
                            tint = if (state.draft.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                                   else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            state.error?.let { err ->
                com.edushare.core.ui.components.ErrorBanner(
                    message = err,
                    onRetry = { viewModel.clearError() },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            // 历史对话面板：从右上角时钟图标展开，点击会话切换并加载其消息
            if (state.showHistory) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("历史对话", style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        if (state.sessions.isEmpty()) {
                            Text("暂无历史对话", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            state.sessions.take(8).forEach { session ->
                                val active = session.id == state.session?.id
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (active) MaterialTheme.colorScheme.primaryContainer
                                            else Color.Transparent
                                        )
                                        .clickable { viewModel.openSessionById(session.id) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.AutoAwesome, null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        session.title.takeIf { it.isNotBlank() } ?: "问答会话 #${session.id}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                                else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.loading && state.messages.isEmpty()) {
                LoadingBox()
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().weight(1f),
                    state = listState,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // AI 生成内容归纳卡（点标题展开/收起最近记录）
                    state.contentSummary?.let { summary ->
                        item {
                            AiContentSummaryCard(
                                summary = summary,
                                expanded = state.summaryExpanded,
                                onToggle = { viewModel.toggleSummary() }
                            )
                        }
                    }
                    if (state.messages.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        Icons.Default.AutoAwesome, null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    val scope = when (state.session?.contextType) {
                                        "NOTE" -> "当前笔记"
                                        "KNOWLEDGE" -> "知识库"
                                        "COURSE" -> "课程内容"
                                        else -> "你的笔记与知识"
                                    }
                                    Text(
                                        "向 AI 提问，基于${scope}获得解答。\n回答仅供参考，不代表确定结论。",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Spacer(Modifier.height(20.dp))
                                    // 快捷提问：点击直接发送
                                    Text("试试这样问", style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(8.dp))
                                    val quickQuestions = listOf(
                                        "总结这部分的核心知识点",
                                        "我不太理解哪里？",
                                        "给我出几道相关练习题"
                                    )
                                    quickQuestions.forEach { q ->
                                        OutlinedButton(
                                            onClick = { viewModel.askQuick(q) },
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier.padding(vertical = 3.dp)
                                        ) {
                                            Text(q, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    items(state.messages) { msg ->
                        ChatBubble(msg)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(msg: com.edushare.domain.model.ChatMessage) {
    val isUser = msg.role == "USER"
    val createdAt = msg.createdAt // 跨模块属性不可 smart cast，提取局部变量
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        // AI 消息左侧头像；用户消息头像放右侧，形成对话双方识别
        if (!isUser) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(30.dp)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.AutoAwesome, null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
        }
        Column(
            Modifier.widthIn(max = 300.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp, topEnd = 16.dp,
                        bottomStart = if (isUser) 16.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 16.dp
                    )
                )
                .background(
                    if (isUser) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                if (isUser) "我" else "AI 助手",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (isUser) Color.White else MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(4.dp))
            if (isUser) {
                Text(
                    msg.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
            } else {
                // AI 回答支持 Markdown：标题/加粗/列表/代码块/链接等
                MarkdownText(
                    markdown = msg.content,
                    modifier = Modifier.fillMaxWidth(),
                    style = TextStyle(
                        fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                        lineHeight = MaterialTheme.typography.bodyMedium.lineHeight,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    linkColor = MaterialTheme.colorScheme.primary
                )
            }
            // AI 消息脚注：客观标注"仅供参考" + 复制按钮
            if (!isUser) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (createdAt != null) "仅供参考 · ${shortTime(createdAt)}" else "仅供参考",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.weight(1f)
                    )
                    val clipboard = LocalClipboardManager.current
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(msg.content)) },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, "复制回答",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        if (isUser) {
            Spacer(Modifier.width(6.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("我", style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

/** 把 "yyyy-MM-dd HH:mm:ss" 压缩为 "HH:mm"；解析失败则原样返回，绝不编造时间。 */
private fun shortTime(createdAt: String): String =
    if (createdAt.length >= 19) createdAt.substring(11, 16) else createdAt
