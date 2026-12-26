package com.edushare.app.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.edushare.core.common.ErrorMessages
import com.edushare.domain.model.OperationLog
import com.edushare.domain.repository.OperationLogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 操作记录页状态 */
data class OperationLogState(
    val logs: List<OperationLog> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val loading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class OperationLogViewModel @Inject constructor(
    private val repository: OperationLogRepository
) : ViewModel() {
    private val _state = MutableStateFlow(OperationLogState())
    val state: StateFlow<OperationLogState> = _state.asStateFlow()

    init { load(1) }

    fun load(page: Int = 1) {
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            repository.listMine(page, 20)
                .onSuccess { (logs, total) ->
                    _state.value = OperationLogState(
                        logs = logs, total = total, page = page, loading = false
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        loading = false, error = ErrorMessages.userMessage(e, "加载操作记录失败")
                    )
                }
        }
    }
}

/** 设置与账号 → 操作记录：本人登录/改密/发帖等操作留痕 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OperationLogScreen(
    onBack: () -> Unit,
    viewModel: OperationLogViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("操作记录", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                Text("共 ${state.total} 条记录", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (state.loading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            if (state.error != null) {
                item {
                    Text(state.error ?: "", color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (!state.loading && state.logs.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("暂无操作记录", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            items(state.logs, key = { it.id }) { log ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${log.module} · ${log.operation}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            val ok = log.success
                            Surface(
                                color = if (ok) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(if (ok) "成功" else "失败",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ok) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("时间：${log.createdAt ?: "-"}    IP：${log.ip ?: "-"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val detail = log.detail
                        if (!detail.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(detail, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (state.page * 20 < state.total) {
                item {
                    OutlinedButton(
                        onClick = { viewModel.load(state.page + 1) },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) { Text("加载更多") }
                }
            }
        }
    }
}
