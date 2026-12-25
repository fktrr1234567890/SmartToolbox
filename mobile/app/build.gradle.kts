plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.smarttoolbox.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.smarttoolbox.app"
        minSdk = 24
        targetSdk = 34
        // 版本照两边仓库对齐：手机端用 Sound-for-you-Mobile 的 0.1.0，电脑端用 Sound-for-you-PC 的 0.1.0
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    packaging {
        // ffmpeg-kit 里带了一堆 so 与 license，重复的那份不打包
        resources.excludes += setOf("META-INF/LICENSE*", "META-INF/NOTICE*")
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    // 「音为有你」：手机本地音视频处理引擎（音频修复 / 转格式 / 提取 / 分离 / 剪辑）
    implementation("com.arthenica:ffmpeg-kit-full-gpl:6.0-2.LTS")
}
