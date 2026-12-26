package com.edushare.app.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.edushare.core.database.LocalSyncTask
import com.edushare.core.database.SyncTaskDao
import com.edushare.core.network.EduShareApi
import com.edushare.data.remote.RemoteDataSource
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.serialization.json.Json

/**
 * 离线写队列重放 Worker：联网时把 Room 中 WAITING/FAILED 的创建请求逐个重放。
 * 成功则删除任务；失败则累加 retryCount 并标记 FAILED，由下次触发继续重试。
 */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val dao: SyncTaskDao,
    private val remote: RemoteDataSource,
    private val json: Json
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val tasks = dao.pending()
        if (tasks.isEmpty()) return Result.success()
        var anyFailed = false
        for (task in tasks) {
            val ok = when (task.type) {
                "NOTE_CREATE" -> replayNoteCreate(task)
                else -> false
            }
            if (ok) {
                // 成功：标记完成（从待办查询中移除）
                dao.upsert(task.copy(status = "SUCCESS", errorMessage = null))
            } else {
                anyFailed = true
                dao.upsert(
                    task.copy(
                        status = "FAILED",
                        retryCount = task.retryCount + 1,
                        errorMessage = "重放失败，等待下次同步"
                    )
                )
            }
        }
        return if (anyFailed) Result.retry() else Result.success()
    }

    private suspend fun replayNoteCreate(task: LocalSyncTask): Boolean = try {
        val payload = json.decodeFromString(EduShareApi.NoteCreate.serializer(), task.taskKey)
        val resp = remote.createNote(
            payload.offeringId, payload.title, payload.content,
            payload.share, payload.topics, payload.scopeType
        )
        resp.isSuccess
    } catch (e: Exception) {
        false
    }
}
