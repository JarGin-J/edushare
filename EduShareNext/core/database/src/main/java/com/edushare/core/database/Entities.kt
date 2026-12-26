package com.edushare.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room 本地缓存实体（设计文档 2.5）。
 * 所有本地表记录服务端 ID（serverId）与更新时间，以支持增量同步（FR-056~FR-060）。
 */

@Entity(tableName = "local_user")
data class LocalUser(
    @PrimaryKey val id: Long,
    val username: String,
    val nickname: String? = null,
    val avatar: String? = null,
    val updatedAt: Long = 0
)

@Entity(tableName = "local_course_offering")
data class LocalCourseOffering(
    @PrimaryKey val serverId: Long,
    val courseId: Long,
    val courseName: String? = null,
    val semester: String? = null,
    val teacherName: String? = null,
    val classCode: String? = null,
    val status: Int = 1,
    val updatedAt: Long = 0
)

@Entity(tableName = "local_note")
data class LocalNote(
    @PrimaryKey val serverId: Long,
    val offeringId: Long,
    val title: String,
    val content: String? = null,
    val visibility: String = "PRIVATE",
    val currentVersion: Int = 1,
    val updatedAt: Long = 0
)

@Entity(tableName = "local_knowledge_point")
data class LocalKnowledgePoint(
    @PrimaryKey val serverId: Long,
    val courseId: Long? = null,
    val parentId: Long? = null,
    val knowledgeName: String,
    val updatedAt: Long = 0
)

@Entity(tableName = "local_favorite")
data class LocalFavorite(
    @PrimaryKey val noteServerId: Long,
    val title: String? = null
)

/** 待上传 / 同步任务（FR-058/FR-059），记录状态、重试次数、错误信息 */
@Entity(tableName = "local_sync_task")
data class LocalSyncTask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskKey: String,
    val type: String,
    val status: String = "WAITING",
    val retryCount: Int = 0,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val lastRunAt: Long? = null
)

/**
 * 通用查询结果缓存（FR-061 本地缓存快速加载）。
 * cacheKey 由「数据类型 + 查询条件」组成，隔离课程/笔记/知识库/收藏夹的不同查询。
 * dataJson 存放 kotlinx.serialization 序列化后的列表 JSON，updatedAt 为写入时刻。
 */
@Entity(tableName = "query_cache")
data class CachedQuery(
    @PrimaryKey val cacheKey: String,
    val dataJson: String,
    val updatedAt: Long = 0
)
