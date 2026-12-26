package com.edushare.feature.note

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

/** 相册中的一张图片 */
data class GalleryImage(val id: Long, val uri: Uri, val displayName: String)

/** 从 MediaStore 读取本机图片（按加入时间倒序），无需存储权限以外的额外依赖 */
private fun loadGalleryImages(context: Context): List<GalleryImage> {
    val result = mutableListOf<GalleryImage>()
    val projection = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME)
    val cursor = context.contentResolver.query(
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        projection,
        null,
        null,
        "${MediaStore.Images.Media.DATE_ADDED} DESC"
    )
    cursor?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
        val nameCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
        while (c.moveToNext()) {
            val id = c.getLong(idCol)
            val name = c.getString(nameCol) ?: ""
            val uri = Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id.toString())
            result += GalleryImage(id, uri, name)
        }
    }
    return result
}

/**
 * 写笔记第一步：自定义图库网格选图页（仿小红书）。
 * 顶部标题 + 关闭，网格多选带序号，底部已选缩略条 + 下一步（批量上传后进编辑页）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryPickerScreen(
    state: EditorState,
    onAddUri: (String) -> Unit,
    onRemoveUri: (Int) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var granted by remember {
        mutableStateOf(
            context.checkSelfPermission(permission) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
    }
    LaunchedEffect(Unit) {
        if (!granted) permissionLauncher.launch(permission)
    }
    val images = remember(granted) { if (granted) loadGalleryImages(context) else emptyList() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("选择图片", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.Close, "关闭") } },
                actions = {
                    TextButton(onClick = onNext, enabled = !state.uploading) { Text("下一步") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = {
            if (state.pickedUris.isNotEmpty()) {
                Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.pickedUris.forEachIndexed { idx, uri ->
                                Box {
                                    AsyncImage(
                                        model = Uri.parse(uri),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                    IconButton(
                                        onClick = { onRemoveUri(idx) },
                                        modifier = Modifier.align(Alignment.TopEnd).size(22.dp)
                                    ) {
                                        Icon(Icons.Default.Close, "移除", tint = Color.White)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Button(onClick = onNext, enabled = !state.uploading) {
                            Text(if (state.uploading) "上传中…" else "下一步(${state.pickedUris.size})")
                        }
                    }
                }
            }
        }
    ) { padding ->
        when {
            !granted -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("需要相册权限才能浏览图片")
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { permissionLauncher.launch(permission) }) { Text("授予权限") }
                }
            }
            images.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("相册暂无图片")
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 2.dp),
                contentPadding = PaddingValues(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(images, key = { it.id }) { img ->
                    val key = img.uri.toString()
                    val selectedIdx = state.pickedUris.indexOf(key)
                    val selected = selectedIdx >= 0
                    Box(
                        modifier = Modifier.aspectRatio(1f).clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable {
                                if (selected) onRemoveUri(selectedIdx) else onAddUri(key)
                            }
                    ) {
                        AsyncImage(
                            model = img.uri,
                            contentDescription = img.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (selected) {
                            Box(
                                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp)
                                    .clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${selectedIdx + 1}", color = Color.White, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}
