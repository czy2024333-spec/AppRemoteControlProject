import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Android Studio在本机继续编译时也必须沿用v0.7签名；路径仅放在不交付的local.properties。
val localSigning = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.vrxfusion.remote"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.vrxfusion.remote"
        minSdk = 29            // NFR-003: Android 10 及以上
        targetSdk = 34
        versionCode = 903
        versionName = "0.9.3"
    }

    buildTypes {
        debug {
            // 沿用用户已安装v0.7的包名及调试签名，本次覆盖升级，不能再换应用身份。
            applicationIdSuffix = ".optimized"
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    signingConfigs.getByName("debug") {
        localSigning.getProperty("vrx.debug.keystore")?.let { storeFile = rootProject.file(it) }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // isReturnDefaultValues: 单测中 android.util.Log 等未 mock 的 android API 返回默认值而非抛异常。
    // P95 指令耗时统计在 /api/input 路径调用 android.util.Log.i，若不放开会在 JVM 单测中把成功指令误判为失败。
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.isReturnDefaultValues = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/DEPENDENCIES"
            excludes += "META-INF/LICENSE*"
            excludes += "META-INF/NOTICE*"
        }
    }
}

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    maxHeapSize = "2048m"
    maxParallelForks = 1
    systemProperty("robolectric.dependency.repo.url", "https://maven.aliyun.com/repository/public")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    // WebSocket 客户端（协议 v0.1：APP ⇄ 统一控制服务，W1 计划 FastAPI+WebSocket）
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // CameraX固定到兼容当前compileSdk34的版本；TextureView模式支持HUD叠加。
    implementation("androidx.camera:camera-camera2:1.3.4")
    implementation("androidx.camera:camera-lifecycle:1.3.4")
    implementation("androidx.camera:camera-view:1.3.4")
    debugImplementation(libs.androidx.ui.tooling)
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
