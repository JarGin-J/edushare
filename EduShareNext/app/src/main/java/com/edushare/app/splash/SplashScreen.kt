package com.edushare.app.splash

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter

/**
 * 启动页：上 2/3 开屏图（未配置/加载失败时用品牌渐变+logo），下 1/3 logo + 项目名。
 * 停留约 3 秒后由外层按登录态跳转。
 */
@Composable
fun SplashScreen(imageUrl: String?) {
    Column(Modifier.fillMaxSize().background(Color.White)) {
        Box(
            Modifier
                .fillMaxWidth()
                .weight(3f)
                .background(Brush.verticalGradient(listOf(Color(0xFFFDE8ED), Color(0xFFFFFFFF)))),
            contentAlignment = Alignment.Center
        ) {
            if (!imageUrl.isNullOrBlank()) {
                Image(
                    painter = rememberAsyncImagePainter(imageUrl),
                    contentDescription = "开屏图",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Image(
                    painter = painterResource(id = com.edushare.app.R.drawable.ic_logo),
                    contentDescription = "智学汇",
                    modifier = Modifier.size(120.dp)
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(id = com.edushare.app.R.drawable.ic_logo),
                    contentDescription = "智学汇",
                    modifier = Modifier.size(72.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text("智学汇", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE0486C))
                Spacer(Modifier.height(4.dp))
                Text("校园知识共同体 · 让每份知识都被沉淀", fontSize = 13.sp, color = Color(0xFF8F959E))
            }
        }
    }
}
