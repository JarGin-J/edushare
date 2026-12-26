package com.edushare.feature.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.domain.model.Course
import com.edushare.domain.model.LearningReport
import com.edushare.domain.model.AiDiagnosis
import com.edushare.domain.repository.AnalysisRepository
import com.edushare.domain.repository.CourseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 学习分析状态：个人报告 + 课程群体分析。 */
data class AnalysisState(
    val tab: Int = 0,                       // 0 个人分析 1 课程分析
    val personalReport: LearningReport? = null,
    val courses: List<Course> = emptyList(),
    val selectedCourseId: Long? = null,
    val courseReport: LearningReport? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val personalDiagnosis: AiDiagnosis? = null,   // 个人报告 AI 诊断
    val courseDiagnosis: AiDiagnosis? = null,     // 课程报告 AI 诊断
    val diagnosisGenerating: Boolean = false      // 诊断生成中
)

/**
 * 学习分析模块 ViewModel（FR-037~FR-047）：个人统计 + 课程群体分析。
 * 所有报告都带免责声明；群体分析样本不足时不下发可识别个人的细分。
 */
@HiltViewModel
class AnalysisViewModel @Inject constructor(
    private val analysisRepository: AnalysisRepository,
    private val courseRepository: CourseRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AnalysisState())
    val state: StateFlow<AnalysisState> = _state.asStateFlow()

    init {
        // 单一协程串行加载，避免多个 launch 并发写 loading/error 导致状态抖动
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            // 个人报告与课程列表并发请求
            coroutineScope {
                val reportDeferred = async { analysisRepository.personalReport() }
                val coursesDeferred = async { courseRepository.refreshCourses() }
                reportDeferred.await()
                    .onSuccess { _state.value = _state.value.copy(personalReport = it) }
                    .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载个人报告失败")) }
                coursesDeferred.await()
                    .onSuccess { courses ->
                        _state.value = _state.value.copy(courses = courses)
                        courses.firstOrNull()?.id?.let { id ->
                            _state.value = _state.value.copy(selectedCourseId = id)
                            analysisRepository.courseInsight(id)
                                .onSuccess { report -> _state.value = _state.value.copy(courseReport = report) }
                                .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载课程分析失败")) }
                        }
                    }
                    .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载课程失败")) }
            }
            _state.value = _state.value.copy(loading = false)
        }
    }

    fun setTab(tab: Int) {
        _state.value = _state.value.copy(tab = tab, error = null)
    }

    fun loadPersonal() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null, personalDiagnosis = null)
            analysisRepository.personalReport()
                .onSuccess { _state.value = _state.value.copy(personalReport = it, loading = false) }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载个人报告失败")) }
        }
    }

    /** 按需生成 AI 诊断（用户点击触发，省 token）；type=PERSONAL/COURSE。 */
    fun generateDiagnosis(type: String) {
        if (_state.value.diagnosisGenerating) return
        val courseId = if (type == "COURSE") _state.value.selectedCourseId else null
        if (type == "COURSE" && courseId == null) return
        viewModelScope.launch {
            _state.value = _state.value.copy(diagnosisGenerating = true, error = null)
            analysisRepository.aiDiagnosis(type, courseId)
                .onSuccess { d ->
                    _state.value = if (type == "COURSE")
                        _state.value.copy(courseDiagnosis = d, diagnosisGenerating = false)
                    else
                        _state.value.copy(personalDiagnosis = d, diagnosisGenerating = false)
                }
                .onFailure {
                    _state.value = _state.value.copy(
                        diagnosisGenerating = false,
                        error = com.edushare.core.common.ErrorMessages.userMessage(it, "AI 诊断生成失败")
                    )
                }
        }
    }

    fun selectCourse(id: Long) {
        _state.value = _state.value.copy(selectedCourseId = id, courseDiagnosis = null)
        loadCourseInsight(id)
    }

    fun loadCourseInsight(id: Long? = null) {
        val targetId = id ?: _state.value.selectedCourseId ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null, courseDiagnosis = null)
            analysisRepository.courseInsight(targetId)
                .onSuccess { _state.value = _state.value.copy(courseReport = it, loading = false) }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载课程分析失败")) }
        }
    }
}
