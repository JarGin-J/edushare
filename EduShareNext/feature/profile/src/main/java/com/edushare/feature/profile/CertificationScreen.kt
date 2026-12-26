package com.edushare.feature.profile

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edushare.core.ui.components.ErrorBanner
import com.edushare.domain.model.SchoolCandidate
import java.io.ByteArrayOutputStream

/**
 * 学校认证页：上传学信网学籍在线报告图片 → OCR 识别 → 核对姓名/学校 → 提交待审核。
 * 识别结果仅预览，用户确认后才提交；审核通过后"我的"页显示已认证小标。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CertificationScreen(
    onBack: () -> Unit = {},
    viewModel: CertificationViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // 选图：从相册挑一张学籍报告图片
    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val base64 = uriToBase64(context, uri)
            if (base64 != null) viewModel.recognize(base64)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("学校认证") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        state.message?.let { msg ->
            Snackbar(modifier = Modifier.padding(16.dp), action = {
                TextButton(onClick = { viewModel.clearMessage() }) { Text("知道了") }
            }) { Text(msg) }
        }

        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 当前认证状态
            StatusBanner(state.status?.certStatus, state.status?.certSchoolName)

            // 说明
            Text(
                "上传学信网《学籍在线验证报告》截图，AI 先识别报告页面并核验学校真实性：" +
                    "系统已收录的学校或 AI 确认真实的新学校可直接通过，AI 不确定时转人工审核（附姓名、学校与截图），" +
                    "审核进度与结果会通过站内消息通知你。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // 选择图片按钮
            Button(
                onClick = { pickImage.launch("image/*") },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.recognizing
            ) {
                Text(if (state.recognizing) "识别中…" else "选择学籍报告图片")
            }
            if (state.recognizing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            state.error?.let { err ->
                ErrorBanner(err)
            }

            // OCR 预览（识别成功且非已认证时显示）
            state.preview?.let { preview ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("识别结果（请核对）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = state.editedName,
                            onValueChange = { viewModel.setEditedName(it) },
                            label = { Text("真实姓名") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        when (preview.matchStatus) {
                            "UNIQUE" -> {
                                Text("学校：${state.selectedSchoolName ?: preview.matchedSchoolName ?: "-"}",
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                            "UNIQUE" -> {
                                if (state.aiConfirmedNewSchool) {
                                    Text("AI 已确认该学校真实存在，提交后将直接认证通过",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            "CANDIDATES" -> {
                                Text("识别到多个可能的学校，请选择：", style = MaterialTheme.typography.bodySmall)
                                SchoolSelector(
                                    candidates = preview.candidates,
                                    selectedId = state.selectedSchoolId,
                                    onSelect = { viewModel.selectSchool(it) }
                                )
                            }
                            else -> {
                                Text("系统未匹配到该学校（识别为：${preview.schoolNameRaw ?: "-"}），AI 核验结果：${preview.aiVerification ?: "未知"}，请从列表选择学校，提交后转人工审核：",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (state.allSchools.isNotEmpty()) {
                                    SchoolSelector(
                                        candidates = state.allSchools,
                                        selectedId = state.selectedSchoolId,
                                        onSelect = { viewModel.selectSchool(it) }
                                    )
                                } else {
                                    Text("学校列表加载中或暂无学校数据，请联系管理员添加学校。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        Button(
                            onClick = { viewModel.submit() },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.loading && state.editedName.isNotBlank() && state.selectedSchoolId != null
                        ) {
                            Text(if (state.loading) "提交中…" else if (state.aiConfirmedNewSchool) "确认并提交（AI 直接通过）" else "确认并提交认证")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBanner(status: String?, schoolName: String?) {
    val (text, color) = when (status) {
        "CERTIFIED" -> "✓ 已认证（${schoolName ?: "学校已验证"}）" to MaterialTheme.colorScheme.primary
        "PENDING" -> "认证审核中，请等待管理员审核" to MaterialTheme.colorScheme.tertiary
        "REJECTED" -> "认证未通过，请重新上传并提交" to MaterialTheme.colorScheme.error
        else -> "未认证" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = color.copy(alpha = 0.12f), shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Text(text, modifier = Modifier.padding(14.dp), color = color, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SchoolSelector(
    candidates: List<SchoolCandidate>,
    selectedId: Long?,
    onSelect: (SchoolCandidate) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = candidates.find { it.id == selectedId }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected?.schoolName ?: "请选择学校",
            onValueChange = {},
            readOnly = true,
            modifier = Modifier.menuAnchor().fillMaxWidth(),
            label = { Text("学校") }
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            candidates.forEach { c ->
                DropdownMenuItem(text = { Text(c.schoolName) }, onClick = {
                    onSelect(c); expanded = false
                })
            }
        }
    }
}

/** Uri 图片压缩为 base64（长边限制 1600px、JPEG 质量 85，控制上传体积） */
private fun uriToBase64(context: android.content.Context, uri: Uri): String? {
    return try {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        val original = BitmapFactory.decodeStream(stream)
        stream.close()
        if (original == null) return null
        val maxSide = 1600
    val scale = if (original.width > maxSide || original.height > maxSide) {
        (maxSide.toFloat() / maxOf(original.width, original.height)).coerceAtMost(1f)
    } else 1f
    val bitmap = if (scale < 1f) {
        Bitmap.createScaledBitmap(original, (original.width * scale).toInt(), (original.height * scale).toInt(), true)
    } else original
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    } catch (e: Exception) {
        null
    }
}
