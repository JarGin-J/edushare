plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.edushare.app"
    compileSdk = 35

    defaultConfig {
        // 新旧并存：包名与源码/namespace 一致不变，仅 applicationId 区分，可在同一设备安装两个版本
        applicationId = "com.edushare.next"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "2.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // 后端地址：优先环境变量 API_BASE_URL / gradle.properties 的 apiBaseUrl，默认 C 端 API 域名；
        // baseUrl 必须以 / 结尾，接口前缀 /api/v1 由 Retrofit 方法相对路径拼接。
        val envBaseUrl = System.getenv("API_BASE_URL")
        val propBaseUrl = project.findProperty("apiBaseUrl") as? String
        val baseUrl = envBaseUrl ?: propBaseUrl ?: "https://api.example.com/api/v1/"
        buildConfigField("String", "API_BASE_URL", "\"${baseUrl}\"")
        // App 分享到 App 外的用户端 Web 地址（用于拼装 /#/share/{type}/{id} 链接）
        val webBaseUrl = System.getenv("WEB_BASE_URL") ?: project.findProperty("webBaseUrl") as? String ?: "https://www.example.com"
        buildConfigField("String", "WEB_BASE_URL", "\"${webBaseUrl}\"")
    }

    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:network"))
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
    implementation(project(":core:ui"))
    implementation(project(":core:navigation"))
    implementation(project(":domain:model"))
    implementation(project(":domain:repository"))
    implementation(project(":domain:usecase"))
    implementation(project(":data:repository"))
    implementation(project(":data:remote"))
    implementation(project(":data:local"))
    implementation(project(":data:mapper"))
    // 全部 feature 模块
    implementation(project(":feature:auth"))
    implementation(project(":feature:home"))
    implementation(project(":feature:course"))
    implementation(project(":feature:learningpass"))
    implementation(project(":feature:note"))
    implementation(project(":feature:discover"))
    implementation(project(":feature:analysis"))
    implementation(project(":feature:knowledge"))
    implementation(project(":feature:profile"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.tabler.icons) // Tabler 极简图标（底部导航等）
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.core.ktx) // 系统通知栏 NotificationCompat / ContextCompat
    implementation("androidx.core:core-google-shortcuts:1.1.0") // 桌面图标角标 ShortcutManagerCompat
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.coil.compose)
    implementation(libs.compose.markdown) // 通用内容查看页 Markdown 渲染

    // DI 在此组装各层实例，需直接依赖具体实现所需的库
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)

    debugImplementation("androidx.compose.ui:ui-tooling")
}
