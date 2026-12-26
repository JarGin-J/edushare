package com.edushare.app.docviewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.data.remote.RemoteDataSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** 文档预览状态 */
data class DocViewerState(
    val loading: Boolean = true,
    val error: String? = null,
    val doc: DocParser.ParsedDoc? = null,
    val name: String = ""
)

/** 文档查看器：下载字节流 → 解析 → 内嵌展示。 */
@HiltViewModel
class DocViewerViewModel @Inject constructor(
    private val remote: RemoteDataSource
) : ViewModel() {

    private val _state = MutableStateFlow(DocViewerState())
    val state: StateFlow<DocViewerState> = _state.asStateFlow()

    fun load(fileId: Long, name: String, cacheDir: File) {
        _state.value = DocViewerState(loading = true, name = name)
        viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) { remote.previewFile(fileId).bytes() }
                val parsed = withContext(Dispatchers.IO) { DocParser.parse(bytes, name, cacheDir) }
                _state.value = _state.value.copy(loading = false, doc = parsed)
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(e, "文档加载失败"))
            }
        }
    }
}
