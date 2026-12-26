package com.edushare.app.docviewer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.edushare.core.ui.components.FullScreenError
import com.edushare.core.ui.components.FullScreenLoading

/**
 * 统一文档查看器：PDF / 图片 / docx / pptx / md / txt 一体。
 * 交互：双指缩放 + 拖拽、手势/按钮翻页、目录页码跳转、字号调节、夜间模式。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocViewerScreen(
    fileId: Long,
    name: String,
    onBack: () -> Unit,
    viewModel: DocViewerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    LaunchedEffect(fileId) { viewModel.load(fileId, name, context.cacheDir) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    var fontSize by remember { mutableStateOf(16f) }
    var nightMode by remember { mutableStateOf(false) }

    val bg = if (nightMode) Color(0xFF121212) else MaterialTheme.colorScheme.background
    val fg = if (nightMode) Color(0xFFECECEC) else MaterialTheme.colorScheme.onBackground

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(name, maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    IconButton(onClick = { nightMode = !nightMode }) {
                        Icon(if (nightMode) Icons.Default.Brightness7 else Icons.Default.Brightness4, "夜间模式")
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize().background(bg)) {
            when {
                state.loading -> FullScreenLoading(text = "正在加载文档…", textColor = fg)
                state.error != null -> FullScreenError(
                    message = state.error.orEmpty(),
                    onRetry = { viewModel.load(fileId, name, context.cacheDir) },
                    contentColor = fg
                )
                state.doc != null -> DocContent(
                    doc = state.doc!!, fg = fg, fontSize = fontSize,
                    onFontSize = { fontSize = it }
                )
            }
        }
    }
}

@Composable
private fun DocContent(
    doc: DocParser.ParsedDoc,
    fg: Color,
    fontSize: Float,
    onFontSize: (Float) -> Unit
) {
    when (doc.kind) {
        DocParser.Kind.PDF -> PdfViewer(doc, fg)
        DocParser.Kind.IMAGE -> ZoomableBox { Image(rememberAsyncImagePainter(doc.imageFile), contentDescription = "图片预览", modifier = Modifier.fillMaxWidth()) }
        DocParser.Kind.TEXT -> {
            // pptx 提取内容含“——— 第N页 ———”分隔，按幻灯片翻页展示；其余长文滚动展示
            val slides = splitSlides(doc.text.orEmpty())
            if (slides.size > 1) SlideTextViewer(slides, fg, fontSize, onFontSize)
            else ScrollTextViewer(doc.text.orEmpty(), fg, fontSize, onFontSize)
        }
        DocParser.Kind.UNSUPPORTED -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(doc.text ?: "不支持预览", color = fg, textAlign = TextAlign.Center)
        }
    }
}

/** 双指缩放 + 拖拽容器。 */
@Composable
private fun ZoomableBox(content: @Composable () -> Unit) {
    var scale by remember { mutableStateOf(1f) }
    var offsetX by remember { mutableStateOf(0f) }
    var offsetY by remember { mutableStateOf(0f) }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 5f)
                    if (scale > 1f) {
                        offsetX += pan.x
                        offsetY += pan.y
                    } else {
                        offsetX = 0f; offsetY = 0f
                    }
                }
            }
            .graphicsLayer(
                scaleX = scale, scaleY = scale,
                translationX = offsetX, translationY = offsetY
            ),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** PDF：单页展示，左右滑动翻页 + 双指缩放，顶部页码下拉跳转。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfViewer(doc: DocParser.ParsedDoc, fg: Color) {
    if (doc.pdfPages.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("PDF 无页面", color = fg) }
        return
    }
    var page by remember { mutableIntStateOf(0) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var showPages by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (page > 0) page-- }, enabled = page > 0) { Icon(Icons.Default.ArrowBack, "上一页") }
            Box(Modifier.weight(1f)) {
                TextButton(onClick = { showPages = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("第 ${page + 1} / ${doc.pdfPages.size} 页", color = fg)
                }
                DropdownMenu(expanded = showPages, onDismissRequest = { showPages = false }) {
                    doc.pdfPages.indices.forEach { i ->
                        DropdownMenuItem(text = { Text("第 ${i + 1} 页") }, onClick = { page = i; showPages = false })
                    }
                }
            }
            IconButton(onClick = { if (page < doc.pdfPages.size - 1) page++ }, enabled = page < doc.pdfPages.size - 1) { Icon(Icons.Default.ArrowForward, "下一页") }
        }
        Box(
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragX < -60 && page < doc.pdfPages.size - 1) page++
                            else if (dragX > 60 && page > 0) page--
                            dragX = 0f
                        }
                    ) { _, delta -> dragX += delta }
                }
        ) {
            ZoomableBox {
                Card(shape = RoundedCornerShape(8.dp)) {
                    Image(doc.pdfPages[page].asImageBitmap(), contentDescription = "第${page + 1}页", modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
    if (doc.pageCount > doc.pdfPages.size) {
        // 底部提示（懒加载未覆盖的页）
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Text("仅预览前 ${doc.pdfPages.size} 页（共 ${doc.pageCount} 页）", color = fg, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** pptx 幻灯片文本：按页翻页 + 目录跳转。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SlideTextViewer(slides: List<String>, fg: Color, fontSize: Float, onFontSize: (Float) -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    var showPages by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        FontSizeBar(fontSize, onFontSize, fg)
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (page > 0) page-- }, enabled = page > 0) { Icon(Icons.Default.ArrowBack, "上一页") }
            Box(Modifier.weight(1f)) {
                TextButton(onClick = { showPages = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("幻灯片 ${page + 1}/${slides.size}", color = fg)
                }
                DropdownMenu(expanded = showPages, onDismissRequest = { showPages = false }) {
                    slides.indices.forEach { i ->
                        DropdownMenuItem(text = { Text("第 ${i + 1} 页") }, onClick = { page = i; showPages = false })
                    }
                }
            }
            IconButton(onClick = { if (page < slides.size - 1) page++ }, enabled = page < slides.size - 1) { Icon(Icons.Default.ArrowForward, "下一页") }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Card(Modifier.fillMaxWidth()) {
                Text(slides[page], modifier = Modifier.padding(16.dp), color = fg, style = MaterialTheme.typography.bodyMedium.copy(fontSize = fontSize.sp, lineHeight = (fontSize * 1.5f).sp))
            }
        }
    }
}

/** md/txt/docx 长文：滚动 + 字号。 */
@Composable
private fun ScrollTextViewer(text: String, fg: Color, fontSize: Float, onFontSize: (Float) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        FontSizeBar(fontSize, onFontSize, fg)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text(text, color = fg, style = MaterialTheme.typography.bodyMedium.copy(fontSize = fontSize.sp, lineHeight = (fontSize * 1.5f).sp))
        }
    }
}

@Composable
private fun FontSizeBar(fontSize: Float, onFontSize: (Float) -> Unit, fg: Color) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.TextFields, null, tint = fg)
        Text("字号", color = fg, style = MaterialTheme.typography.labelSmall)
        IconButton(onClick = { onFontSize((fontSize - 2f).coerceIn(10f, 30f)) }) { Text("−", color = fg, fontSize = 18.sp) }
        Text("${fontSize.toInt()}", color = fg, style = MaterialTheme.typography.labelMedium)
        IconButton(onClick = { onFontSize((fontSize + 2f).coerceIn(10f, 30f)) }) { Text("+", color = fg, fontSize = 18.sp) }
    }
}

/** 把 pptx 提取文本按“——— 第N页 ———”分隔为幻灯片列表。 */
private fun splitSlides(text: String): List<String> {
    val parts = text.split(Regex("———\\s*第\\d+页\\s*———")).map { it.trim() }.filter { it.isNotEmpty() }
    return parts
}
