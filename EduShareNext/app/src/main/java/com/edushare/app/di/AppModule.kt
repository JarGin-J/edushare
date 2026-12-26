package com.edushare.app.di

import android.content.Context
import androidx.room.Room
import androidx.work.WorkManager
import com.edushare.app.BuildConfig
import com.edushare.app.diagnostic.DiagnosticApi
import com.edushare.core.database.CourseDao
import com.edushare.core.database.EduShareDatabase
import com.edushare.core.database.NoteDao
import com.edushare.core.database.QueryCacheDao
import com.edushare.core.database.SyncTaskDao
import com.edushare.core.datastore.TokenDataStore
import com.edushare.core.network.AuthInterceptor
import com.edushare.core.network.EduShareApi
import com.edushare.core.network.TokenProvider
import com.edushare.core.network.TokenAuthenticator
import com.edushare.data.repository.AnalysisRepositoryImpl
import com.edushare.data.repository.AuthRepositoryImpl
import com.edushare.data.repository.CertificationRepositoryImpl
import com.edushare.data.repository.CourseRepositoryImpl
import com.edushare.data.repository.UploadRepositoryImpl
import com.edushare.data.repository.FavoriteRepositoryImpl
import com.edushare.data.repository.KnowledgeRepositoryImpl
import com.edushare.data.repository.LearningPassRepositoryImpl
import com.edushare.data.repository.NoteRepositoryImpl
import com.edushare.data.repository.NotificationRepositoryImpl
import com.edushare.data.repository.OperationLogRepositoryImpl
import com.edushare.data.repository.UserSocialRepositoryImpl
import com.edushare.domain.repository.AnalysisRepository
import com.edushare.domain.repository.AuthRepository
import com.edushare.domain.repository.CertificationRepository
import com.edushare.domain.repository.CourseRepository
import com.edushare.domain.repository.UploadRepository
import com.edushare.domain.repository.FavoriteRepository
import com.edushare.domain.repository.KnowledgeRepository
import com.edushare.domain.repository.LearningPassRepository
import com.edushare.domain.repository.NoteRepository
import com.edushare.domain.repository.NotificationRepository
import com.edushare.domain.repository.OperationLogRepository
import com.edushare.domain.repository.UserSocialRepository
import com.edushare.domain.usecase.LoginUseCase
import com.edushare.domain.usecase.LogoutUseCase
import com.edushare.domain.usecase.RegisterUseCase
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import javax.inject.Singleton

/**
 * 依赖注入根模块：组装网络、数据库、DataStore 等基础设施。
 * API Base URL 由 BuildConfig.API_BASE_URL 配置；敏感信息不写入客户端（密钥只在服务端）。
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Provides @Singleton
    fun provideTokenDataStore(@ApplicationContext context: Context): TokenDataStore =
        TokenDataStore(context)

    @Provides @Singleton
    fun provideTokenProvider(ds: TokenDataStore): TokenProvider = ds

    @Provides @Singleton
    fun provideOkHttp(tokenProvider: TokenProvider, json: Json,
                      kickoutBus: com.edushare.core.common.KickoutBus): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            // 复用连接，降低多次并发请求的 TCP/TLS 握手开销
            .connectionPool(okhttp3.ConnectionPool(8, 5, java.util.concurrent.TimeUnit.MINUTES))
            .addInterceptor(AuthInterceptor(tokenProvider, kickoutBus))
            // 401 自动刷新：用 refresh token 换发 access token 后重试原请求
            .authenticator(TokenAuthenticator(BuildConfig.API_BASE_URL, tokenProvider, json, kickoutBus))
        // 安全修复：仅 debug 构建记录网络日志；BASIC 级别不记录请求/响应体；
        // 对 Authorization / Cookie 等敏感头脱敏，避免 JWT 写进 Logcat。
        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor { line ->
                var safe = line
                // 脱敏常见敏感头（值替换为 <redacted>），大小写不敏感
                for (name in listOf("Authorization", "Cookie", "Set-Cookie", "X-Session")) {
                    safe = safe.replace(
                        Regex("$name:\\s*[^,\\s]+", RegexOption.IGNORE_CASE),
                        "$name: <redacted>"
                    )
                }
                android.util.Log.d("EduShareHttp", safe)
            }.apply {
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader("Authorization")
                redactHeader("Cookie")
                redactHeader("Set-Cookie")
            }
            builder.addInterceptor(logging)
        }
        return builder.build()
    }

    @Provides @Singleton
    fun provideRetrofit(client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides @Singleton
    fun provideApi(retrofit: Retrofit): EduShareApi = retrofit.create(EduShareApi::class.java)

    @Provides @Singleton
    fun provideDiagnosticApi(retrofit: Retrofit): DiagnosticApi = retrofit.create(DiagnosticApi::class.java)

    @Provides @Singleton
    fun provideDatabase(@ApplicationContext context: Context): EduShareDatabase =
        Room.databaseBuilder(context, EduShareDatabase::class.java, "edushare.db")
            // 有意的迁移策略：本地 DB 只是服务端数据的可重建缓存，不是权威数据源。
            // schema 升级时宁可清库重建（下次联网刷新即可恢复），也不引入未经充分验证的 Migration
            // 代码，避免破坏性迁移 bug 导致启动崩溃；缓存丢失是可接受的代价。
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideCourseDao(db: EduShareDatabase): CourseDao = db.courseDao()

    @Provides
    fun provideNoteDao(db: EduShareDatabase): NoteDao = db.noteDao()

    @Provides
    fun provideQueryCacheDao(db: EduShareDatabase): QueryCacheDao = db.queryCacheDao()

    @Provides
    fun provideSyncTaskDao(db: EduShareDatabase): SyncTaskDao = db.syncTaskDao()

    @Provides @Singleton
    fun provideWorkManager(@ApplicationContext context: Context): WorkManager =
        WorkManager.getInstance(context)

    // ---------------- 领域层绑定 ----------------

    @Provides @Singleton
    fun provideAuthRepository(impl: AuthRepositoryImpl): AuthRepository = impl

    @Provides @Singleton
    fun provideCertificationRepository(impl: CertificationRepositoryImpl): CertificationRepository = impl

    @Provides @Singleton
    fun provideCourseRepository(impl: CourseRepositoryImpl): CourseRepository = impl

    @Provides @Singleton
    fun provideNoteRepository(impl: NoteRepositoryImpl): NoteRepository = impl

    @Provides @Singleton
    fun provideKnowledgeRepository(impl: KnowledgeRepositoryImpl): KnowledgeRepository = impl

    @Provides @Singleton
    fun provideFavoriteRepository(impl: FavoriteRepositoryImpl): FavoriteRepository = impl

    @Provides @Singleton
    fun provideAnalysisRepository(impl: AnalysisRepositoryImpl): AnalysisRepository = impl

    @Provides @Singleton
    fun provideChatRepository(impl: com.edushare.data.repository.ChatRepositoryImpl): com.edushare.domain.repository.ChatRepository = impl

    @Provides @Singleton
    fun provideCampusRepository(impl: com.edushare.data.repository.CampusRepositoryImpl): com.edushare.domain.repository.CampusRepository = impl

    @Provides @Singleton
    fun provideLearningPassRepository(impl: LearningPassRepositoryImpl): LearningPassRepository = impl

    @Provides @Singleton
    fun provideUploadRepository(impl: UploadRepositoryImpl): UploadRepository = impl

    @Provides @Singleton
    fun provideUserSocialRepository(impl: UserSocialRepositoryImpl): UserSocialRepository = impl

    @Provides @Singleton
    fun provideNotificationRepository(impl: NotificationRepositoryImpl): NotificationRepository = impl

    @Provides @Singleton
    fun provideOperationLogRepository(impl: OperationLogRepositoryImpl): OperationLogRepository = impl

    @Provides @Singleton
    fun provideAdvertisementRepository(impl: com.edushare.data.repository.AdvertisementRepositoryImpl): com.edushare.domain.repository.AdvertisementRepository = impl

    @Provides
    fun provideLoginUseCase(auth: AuthRepository): LoginUseCase = LoginUseCase(auth)

    @Provides
    fun provideLogoutUseCase(auth: AuthRepository): LogoutUseCase = LogoutUseCase(auth)

    @Provides
    fun provideRegisterUseCase(auth: AuthRepository): RegisterUseCase = RegisterUseCase(auth)
}
