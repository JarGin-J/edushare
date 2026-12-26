package com.edushare.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

/** Room 数据库：仅缓存客户端需要的本地数据，不作为服务端数据库。 */
@Database(
    entities = [
        LocalUser::class, LocalCourseOffering::class, LocalNote::class,
        LocalKnowledgePoint::class, LocalFavorite::class, LocalSyncTask::class,
        CachedQuery::class
    ],
    // schema 版本号：仅本地缓存结构变更时递增；升级走 fallbackToDestructiveMigration 清库重建（见 AppModule.provideDatabase）
    version = 2,
    exportSchema = false
)
abstract class EduShareDatabase : RoomDatabase() {
    abstract fun courseDao(): CourseDao
    abstract fun noteDao(): NoteDao
    abstract fun syncTaskDao(): SyncTaskDao
    abstract fun queryCacheDao(): QueryCacheDao
}
