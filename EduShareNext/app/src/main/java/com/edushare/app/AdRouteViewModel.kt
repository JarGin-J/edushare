package com.edushare.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.domain.model.Advertisement
import com.edushare.domain.repository.AdvertisementRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 广告详情：自加载启用广告列表，供全屏浏览器按 id 查找，失败静默不阻断。 */
@HiltViewModel
class AdRouteViewModel @Inject constructor(
    private val repository: AdvertisementRepository
) : ViewModel() {
    private val _ads = MutableStateFlow<List<Advertisement>>(emptyList())
    val ads: StateFlow<List<Advertisement>> = _ads.asStateFlow()

    init {
        viewModelScope.launch {
            _ads.value = repository.activeAds().getOrNull().orEmpty()
        }
    }

    fun reportClick(id: Long) {
        viewModelScope.launch { repository.reportClick(id) }
    }
}
