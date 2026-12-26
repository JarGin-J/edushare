package com.edushare.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {
    @Query("SELECT * FROM local_course_offering ORDER BY updatedAt DESC")
    fun observeCourses(): Flow<List<LocalCourseOffering>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<LocalCourseOffering>)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM local_note WHERE offeringId = :offeringId")
    fun observeNotes(offeringId: Long): Flow<List<LocalNote>>

    /** 读取全部本地笔记缓存，不按 offeringId 过滤（个人笔记 offeringId 用 0 占位，按课程查会漏）。 */
    @Query("SELECT * FROM local_note")
    fun observeAllNotes(): Flow<List<LocalNote>>

    @Query("SELECT * FROM local_note WHERE serverId = :id")
    suspend fun get(id: Long): LocalNote?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<LocalNote>)

    @Query("DELETE FROM local_note WHERE serverId = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SyncTaskDao {
    @Query("SELECT * FROM local_sync_task WHERE status = 'WAITING' OR status = 'FAILED'")
    suspend fun pending(): List<LocalSyncTask>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: LocalSyncTask)
}

/** 通用查询结果缓存 DAO：按 cacheKey 隔离不同查询条件 */
@Dao
interface QueryCacheDao {
    @Query("SELECT * FROM query_cache WHERE cacheKey = :key")
    suspend fun get(key: String): CachedQuery?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(item: CachedQuery)

    @Query("DELETE FROM query_cache WHERE cacheKey = :key")
    suspend fun clear(key: String)

    @Query("DELETE FROM query_cache WHERE cacheKey LIKE :prefix || '%'")
    suspend fun clearPrefix(prefix: String)
}
