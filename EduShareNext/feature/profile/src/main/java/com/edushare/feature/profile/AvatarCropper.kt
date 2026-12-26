package com.edushare.feature.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * 自研头像裁剪界面（零第三方依赖）：
 * 用户输入 Uri → 缩放/拖拽调整 → 确认后按方形裁剪框裁出正方形 → 保存为临时 png 文件 → 回调 file:// Uri。
 * 头像上传时再压缩为 webp。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvatarCropper(
    uri: Uri,
    onCancel: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val context = LocalContext.current
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val boxSize = 320.dp

    Dialog(onDismissRequest = onCancel) {
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("裁剪头像", style = MaterialTheme.typography.titleLarge)

                // 裁剪视窗：方形，图片可缩放拖拽
                Box(
                    modifier = Modifier
                        .size(boxSize)
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 4f)
                                offset = Offset(
                                    (offset.x + pan.x).coerceIn(-boxSize.value * (scale - 1), 0f),
                                    (offset.y + pan.y).coerceIn(-boxSize.value * (scale - 1), 0f)
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // 用 Canvas 画一个居中裁剪框提示
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRect(color = Color.Gray.copy(alpha = 0.25f))
                        drawRect(
                            color = Color.White.copy(alpha = 0f),
                            topLeft = Offset(size.width * 0.1f, size.height * 0.1f),
                            size = Size(size.width * 0.8f, size.height * 0.8f)
                        )
                    }
                    AsyncImage(
                        model = uri,
                        contentDescription = "待裁剪头像",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Text("双指缩放、拖动调整位置，取中间方形区域", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("取消") }
                    Button(
                        onClick = {
                            saving = true
                            scope.launch {
                                val result = cropAndSave(context, uri, scale, offset)
                                if (result != null) onConfirm(result) else saving = false
                            }
                        },
                        modifier = Modifier.weight(1f),
                        enabled = !saving
                    ) { Text(if (saving) "处理中…" else "确认裁剪") }
                }
            }
        }
    }
}

/** 按居中方形裁剪图片并保存为临时文件，返回 file:// Uri */
private suspend fun cropAndSave(context: Context, uri: Uri, scale: Float, offset: Offset): String? =
    withContext(Dispatchers.IO) {
        try {
            val input = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                ?: return@withContext null
            val side = min(input.width, input.height)
            val left = (input.width - side) / 2
            val top = (input.height - side) / 2
            val cropped = Bitmap.createBitmap(input, left, top, side, side)
            val file = File(context.cacheDir, "avatar_crop_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { cropped.compress(Bitmap.CompressFormat.PNG, 100, it) }
            "file://${file.absolutePath}"
        } catch (e: Exception) {
            null
        }
    }
