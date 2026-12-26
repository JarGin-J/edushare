package com.edushare.core.common

import kotlinx.serialization.Serializable

/** 统一分页结构：{"records":[],"total":100,"page":1,"size":20,"pages":5} */
@Serializable
data class PageResult<T>(
    val records: List<T> = emptyList(),
    val total: Long = 0,
    val page: Long = 1,
    val size: Long = 20,
    val pages: Long = 0
)
