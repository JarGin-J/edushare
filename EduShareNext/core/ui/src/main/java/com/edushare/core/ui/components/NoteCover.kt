package com.edushare.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.absoluteValue

/**
 * EduShare 内容封面系统（编辑风文字封面）：
 * 纯 Compose 自绘、客户端即时生成，不依赖网络/服务端。
 *
 * 设计目标：让封面真正体现笔记「讲了什么」，而不是靠几条横线和符号做占位。
 * - 左上：学科英文标识 + 稳定序号（同一内容永远同一张封面）
 * - 中部：从标题提炼的大号主题词（视觉主体）
 * - 底部：学科标签 + 具体知识主题 chip
 *
 * [SubjectCover] 由「标题 + 摘要」推断学科与主题；[CourseCover] 由课程名推断。
 * 配色为低饱和自包含色，深浅主题一致；只用基础组件，无新依赖。
 */
@Composable
fun SubjectCover(title: String, modifier: Modifier = Modifier, excerpt: String = "") {
    val style = remember(title, excerpt) { coverStyleOf(title, excerpt) }
    CoverFrame(style, modifier)
}

/** 课程封面：由课程名推断学科，与笔记封面共用同一套视觉语言。 */
@Composable
fun CourseCover(name: String, modifier: Modifier = Modifier) {
    val style = remember(name) { coverStyleOf(name, "", forCourse = true) }
    CoverFrame(style, modifier)
}

/** 统一封面骨架：低饱和渐变底 + 装饰水印 + 四种稳定构图（A/B/C/D）。 */
@Composable
private fun CoverFrame(style: CoverStyle, modifier: Modifier) {
    Box(
        modifier.fillMaxSize().background(Brush.linearGradient(style.palette)),
        contentAlignment = Alignment.Center
    ) {
        // 柔和光斑水印：用 offset 做溢出（padding 不能为负），位置随构图变化
        Box(
            Modifier.align(if (style.variant == 1) Alignment.TopStart else Alignment.TopEnd)
                .offset(x = if (style.variant == 1) (-24).dp else 24.dp, y = (-28).dp)
                .size(120.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
        )
        Box(
            Modifier.align(Alignment.BottomStart)
                .offset(x = (-30).dp, y = 34.dp)
                .size(96.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.06f))
        )

        when (style.variant % 4) {
            1 -> CoverLayoutB(style)
            2 -> CoverLayoutC(style)
            3 -> CoverLayoutD(style)
            else -> CoverLayoutA(style)
        }
    }
}

/** 构图 A：学科标识左上 + 居中大标题 + 底部标签（经典编辑风）。 */
@Composable
private fun CoverLayoutA(style: CoverStyle) {
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.Start
    ) {
        CoverIdentity(style)
        Text(
            style.hero, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White,
            lineHeight = 36.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().align(Alignment.CenterHorizontally)
        )
        CoverBottom(style)
    }
}

/** 构图 B：大标题靠左 + 右侧抽象几何装饰，顶部学科标识。 */
@Composable
private fun CoverLayoutB(style: CoverStyle) {
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        CoverIdentity(style)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
            Text(
                style.hero, fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Color.White,
                lineHeight = 40.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(0.78f)
            )
            // 右侧几何装饰：三条高低错落的浅色横条
            Column(
                Modifier.align(Alignment.CenterEnd),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.width(28.dp).height(6.dp).clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.35f)))
                Box(Modifier.width(18.dp).height(6.dp).clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.25f)))
                Box(Modifier.width(24.dp).height(6.dp).clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.18f)))
            }
        }
        CoverBottom(style)
    }
}

/** 构图 C：学科标识置顶，知识主题大字沉底，形成上下对比。 */
@Composable
private fun CoverLayoutC(style: CoverStyle) {
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(style.english, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.9f), letterSpacing = 2.sp)
            Spacer(Modifier.width(8.dp))
            Text(style.index, fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                style.hero, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White,
                lineHeight = 32.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            if (style.topic.isNotBlank() && style.topic != style.hero) {
                Text(style.topic, fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.18f))
                        .padding(horizontal = 10.dp, vertical = 4.dp))
            }
            Text(style.subjectLabel, fontSize = 11.sp, color = Color.White.copy(alpha = 0.75f),
                letterSpacing = 1.sp)
        }
    }
}

/** 构图 D：大号英文标识作背景，中文主题覆盖其上（强学科识别）。 */
@Composable
private fun CoverLayoutD(style: CoverStyle) {
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        Text(
            style.english, fontSize = 52.sp, fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.16f), letterSpacing = 3.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.TopStart).padding(top = 8.dp)
        )
        Text(
            style.hero, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White,
            lineHeight = 34.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
        Column(
            Modifier.align(Alignment.BottomStart),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(style.subjectLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.85f), letterSpacing = 1.sp)
            if (style.topic.isNotBlank() && style.topic != style.hero) {
                Text(style.topic, fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** 顶部学科标识：英文 + 分隔线 + 序号。 */
@Composable
private fun CoverIdentity(style: CoverStyle) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(style.english, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.85f), letterSpacing = 1.5.sp)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.width(20.dp).height(1.dp).background(Color.White.copy(alpha = 0.5f)))
        Spacer(Modifier.width(8.dp))
        Text(style.index, fontSize = 10.sp, color = Color.White.copy(alpha = 0.6f))
    }
}

/** 底部学科标签 + 知识主题 chip。 */
@Composable
private fun CoverBottom(style: CoverStyle) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(style.subjectLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.92f), letterSpacing = 1.sp)
        if (style.topic.isNotBlank() && style.topic != style.hero) {
            Text(style.topic, fontSize = 11.sp, color = Color.White.copy(alpha = 0.82f),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.18f))
                    .padding(horizontal = 9.dp, vertical = 3.dp))
        }
    }
}

/** 封面分类结果：配色 + 学科英文/标签 + 大号主题词 + 具体知识点 + 稳定序号 + 构图变体(0..3)。 */
private data class CoverStyle(
    val palette: List<Color>,
    val english: String,
    val subjectLabel: String,
    val hero: String,
    val topic: String,
    val index: String,
    val variant: Int
)

// 低饱和配色：与暖白页面 / 白色卡片协调
private val DatabasePalette = listOf(Color(0xFF5F7E99), Color(0xFF93AFC3))
private val CodePalette = listOf(Color(0xFF6D6689), Color(0xFFA39CB8))
private val MathPalette = listOf(Color(0xFF8E705B), Color(0xFFC0A58F))
private val LanguagePalette = listOf(Color(0xFF72847A), Color(0xFFA6BAAE))
private val SciencePalette = listOf(Color(0xFF637F8C), Color(0xFF98B4BE))
private val NotesPalette = listOf(Color(0xFF7E7464), Color(0xFFB8AB94))
private val GeneralPalette = listOf(Color(0xFF7C747C), Color(0xFFAFA6AD))

/**
 * 由「标题 + 摘要」推断学科与主题。学科判定顺序即优先级（最具体的先判）。
 * 主题词优先取标题命中的具体知识点，其次从标题清洗出一个短词；始终确定性，不闪烁。
 */
private fun coverStyleOf(title: String, excerpt: String, forCourse: Boolean = false): CoverStyle {
    val text = "$title $excerpt"
    val keyword: (List<String>) -> Boolean = { words -> words.any { text.contains(it, true) } }
    val index = ((title.hashCode().absoluteValue % 24) + 1).toString().padStart(2, '0')
    // 构图变体：标题 hash 稳定选 0..3，同一笔记每次打开构图一致，不随机
    val variant = title.hashCode().absoluteValue % 4
    val specific = detectTopic(text)

    fun styleOf(
        english: String,
        label: String,
        palette: List<Color>,
        heroHint: String
    ): CoverStyle {
        val hero = if (specific.isNotBlank()) specific else pickHero(title, heroHint)
        return CoverStyle(palette, english, label, hero, specific, index, variant)
    }

    return when {
        keyword(listOf("数据库", "SQL", "索引", "存储过程", "视图", "锁", "事务", "范式",
            "MySQL", "Redis", "Oracle", "NoSQL", "查询优化", "分库分表", "主从", "表设计", "ER图")) ->
            styleOf("DATABASE", "数据库 · 数据", DatabasePalette, "数据库")

        keyword(listOf("代码", "编程", "程序", "软件", "算法", "数据结构", "网络", "Java", "Python",
            "C语言", "Kotlin", "Android", "Spring", "接口", "API", "函数", "递归", "排序",
            "链表", "栈", "队列", "二叉树", "设计模式", "编译", "前端", "后端", "框架")) ->
            styleOf("CODE", "编程 · 代码", CodePalette, "编程")

        keyword(listOf("数学", "高数", "线代", "概率", "统计", "公式", "微积分", "矩阵", "积分",
            "导数", "极限", "离散", "集合", "向量", "傅里叶", "几何", "方程")) ->
            styleOf("MATHEMATICS", "数学 · 公式", MathPalette, "数学")

        keyword(listOf("英语", "日语", "外语", "翻译", "写作", "文学", "词汇", "语法", "听说", "阅读")) ->
            styleOf("LANGUAGE", "语言 · 人文", LanguagePalette, "语言")

        keyword(listOf("物理", "化学", "生物", "实验", "电路", "机械", "电子", "材料", "工程")) ->
            styleOf("SCIENCE", "理工 · 实验", SciencePalette, "理工")

        keyword(listOf("笔记", "复习", "总结", "课件", "知识点", "考研", "期末", "学习",
            "课堂", "讲义", "重点", "大纲", "速记", "背诵", "整理", "心得", "教程")) ->
            styleOf("NOTES", "学习笔记", NotesPalette, "学习笔记")

        else -> if (forCourse) {
            styleOf("COURSE", "通识课程", NotesPalette, "通识课程")
        } else {
            styleOf("KNOWLEDGE", "知识笔记", GeneralPalette, "知识笔记")
        }
    }
}

/** 从标题中提炼一个短主题词：去掉常见前缀、按标点截断，最多 8 字。 */
private fun pickHero(title: String, fallback: String): String {
    var s = title.trim()
    if (s.isBlank()) return fallback
    for (prefix in listOf("学习笔记", "笔记", "总结", "复习", "整理", "关于", "第")) {
        if (s.startsWith(prefix)) s = s.removePrefix(prefix).trim()
    }
    s = s.split(Regex("[，。：:；;、,．.\\s\\[\\]（）()《》]"))
        .firstOrNull { it.isNotBlank() }?.trim().orEmpty()
    return if (s.isBlank()) fallback else if (s.length > 8) s.take(8) else s
}

/** 细粒度知识点识别：命中具体知识点时作为封面主题词，让封面体现"讲的是什么"。 */
private fun detectTopic(text: String): String {
    val topics = listOf(
        "索引", "事务", "锁", "范式", "分库分表", "查询优化",
        "递归", "排序", "链表", "二叉树", "设计模式", "数据结构",
        "微积分", "矩阵", "概率", "极限", "傅里叶", "线性代数",
        "词汇", "语法", "翻译", "写作",
        "电路", "机械", "实验", "材料",
        "期末", "考研", "复习", "大纲"
    )
    return topics.firstOrNull { text.contains(it, true) }.orEmpty()
}
