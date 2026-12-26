package com.edushare.core.common

/** 客户端统一业务异常：code 对齐后端 ErrorCode */
class AppException(
    val code: Int,
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)
