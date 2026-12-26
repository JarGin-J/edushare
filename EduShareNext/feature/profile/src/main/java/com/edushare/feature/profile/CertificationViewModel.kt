package com.edushare.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.domain.model.CertPreview
import com.edushare.domain.model.CertStatus
import com.edushare.domain.model.SchoolCandidate
import com.edushare.domain.repository.CertificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 学校认证页状态 */
data class CertificationUiState(
    val status: CertStatus? = null,
    val preview: CertPreview? = null,
    val loading: Boolean = false,
    val recognizing: Boolean = false,
    val selectedSchoolId: Long? = null,
    val selectedSchoolName: String? = null,
    val allSchools: List<SchoolCandidate> = emptyList(),
    val editedName: String = "",
    val lastImageBase64: String? = null,
    val aiConfirmedNewSchool: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

/**
 * 学校认证：OCR 识别学信网学籍报告 → 预览 → 用户确认姓名/学校 → 提交待审核。
 * 后续 AI 识图能力提升后，后端可切换为自动认证，UI 无需改动。
 */
@HiltViewModel
class CertificationViewModel @Inject constructor(
    private val repository: CertificationRepository
) : ViewModel() {

    private val _state = MutableStateFlow(CertificationUiState())
    val state: StateFlow<CertificationUiState> = _state.asStateFlow()

    init { loadStatus() }

    fun loadStatus() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            repository.status()
                .onSuccess { _state.value = _state.value.copy(status = it, loading = false) }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载认证状态失败")) }
        }
    }

    /** 图片 base64 → OCR 识别（仅预览，不提交） */
    fun recognize(imageBase64: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(recognizing = true, error = null, preview = null, lastImageBase64 = imageBase64)
            repository.recognize(imageBase64)
                .onSuccess { p ->
                    // 唯一命中自动选中；多候选让用户选；未匹配则加载全部学校列表让用户手动选
                    val sid = if (p.matchStatus == "UNIQUE") (p.matchedSchoolId ?: p.newSchoolId) else null
                    val sname = if (p.matchStatus == "UNIQUE") (p.matchedSchoolName ?: p.newSchoolName) else null
                    _state.value = _state.value.copy(
                        recognizing = false, preview = p,
                        selectedSchoolId = sid, selectedSchoolName = sname,
                        aiConfirmedNewSchool = p.newSchoolId != null && !p.needManualReview,
                        editedName = p.realName.orEmpty()
                    )
                    if (p.matchStatus != "UNIQUE") loadSchools()
                }
                .onFailure { _state.value = _state.value.copy(recognizing = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "识别失败")) }
        }
    }

    private fun loadSchools() {
        viewModelScope.launch {
            repository.schools()
                .onSuccess { _state.value = _state.value.copy(allSchools = it) }
                .onFailure { /* 学校列表加载失败不阻断，用户仍可重新识别 */ }
        }
    }

    fun setEditedName(value: String) {
        _state.value = _state.value.copy(editedName = value)
    }

    fun selectSchool(candidate: SchoolCandidate) {
        _state.value = _state.value.copy(
            selectedSchoolId = candidate.id, selectedSchoolName = candidate.schoolName
        )
    }

    /** 提交认证（PENDING，等管理员审核） */
    fun submit() {
        val name = _state.value.editedName.trim()
        val sid = _state.value.selectedSchoolId
        if (name.isEmpty() || sid == null) {
            _state.value = _state.value.copy(error = "请确认姓名并选择学校")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            repository.submit(name, sid, _state.value.lastImageBase64, _state.value.aiConfirmedNewSchool)
                .onSuccess {
                    _state.value = _state.value.copy(loading = false, message =
                        if (_state.value.aiConfirmedNewSchool) "AI 已确认学校真实，认证通过" else "认证已提交，正在人工审核中")
                    loadStatus()
                }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "提交失败")) }
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null, error = null)
    }
}
