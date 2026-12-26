package com.edushare.core.common

import kotlinx.serialization.Serializable

/** 统一响应结构，对应后端 Result：{"code":200,"message":"success","data":{},"timestamp":...} */
@Serializable
data class ApiResult<T>(
    val code: Int,
    val message: String,
    val data: T? = null,
    val timestamp: Long = 0
) {
    val isSuccess: Boolean get() = code == 200
}
