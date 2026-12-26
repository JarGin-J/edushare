plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.edushare.core.ui"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.material3)
    // 单页吸附轮播的 LazyListState / FlingBehavior（版本由 compose BOM 管理）
    implementation("androidx.compose.foundation:foundation")
    // 骨架屏微光动画（版本由 compose BOM 管理，无新增版本）
    implementation("androidx.compose.animation:animation")
    implementation(libs.androidx.material.icons.extended)
    // 社区卡片封面图加载
    implementation(libs.coil.compose)
    // OnResume 生命周期刷新辅助（LocalLifecycleOwner / LifecycleEventObserver）
    implementation(libs.androidx.lifecycle.runtime.compose)
    // Tabler 极简图标集（替换默认 Material 图标，提升精致度）
    implementation(libs.tabler.icons)
    // Lottie 空状态/加载动画（视觉升级）
    implementation(libs.lottie.compose)
}
