package com.edushare.app

import android.app.Application
import androidx.work.Configuration
import androidx.hilt.work.HiltWorkerFactory
import javax.inject.Inject

/**
 * WorkManager 配置基类：把 Configuration.Provider 接口实现放在基类，
 * 让 @HiltAndroidApp 子类只继承、不直接实现接口，规避 Hilt KSP 对
 * 「@HiltAndroidApp 类实现接口」误判基类为 kotlin.Any 的历史 bug。
 */
abstract class BaseApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var hiltWorkerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(hiltWorkerFactory)
            .build()
}
