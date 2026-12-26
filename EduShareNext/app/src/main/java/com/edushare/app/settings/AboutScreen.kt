package com.edushare.app.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edushare.app.BuildConfig

/** 关于 APP 页：logo + 图文介绍 + 版本信息。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("关于智学汇", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(28.dp))
            // 顶部品牌区：渐变背景 + logo
            Box(
                Modifier
                    .size(180.dp)
                    .clip(RoundedCornerShape(40.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFFFDE8ED), Color(0xFFFFE9EF)))),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = com.edushare.app.R.drawable.ic_logo),
                    contentDescription = "智学汇 logo",
                    modifier = Modifier.size(140.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
            Text("智学汇", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE0486C))
            Spacer(Modifier.height(4.dp))
            Text("EduShare", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Text(
                "校园知识共同体 · 让每份知识都被沉淀",
                fontSize = 15.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            // 介绍卡片
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("关于应用", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "智学汇是一款专注课程学习、笔记分享与知识沉淀的校园学习平台。",
                        style = MaterialTheme.typography.bodyMedium, lineHeight = 22.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "在这里你可以管理课程、记录笔记、分享资料、参与校园圈讨论，并借助 AI 学习助手高效学习。",
                        style = MaterialTheme.typography.bodyMedium, lineHeight = 22.sp
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("版本信息", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text("版本号：" + BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("平台：Android", style = MaterialTheme.typography.bodyMedium)
                }

            }
            Spacer(Modifier.height(32.dp))
            Text("© 2026 智学汇 EduShare", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(24.dp))
        }
    }
}
