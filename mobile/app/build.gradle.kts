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
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    // 「音为有你」：用系统自带编解码器做转码 / 重封装 / 剪辑 / 抽伴奏，不依赖任何二进制
    implementation("androidx.media3:media3-transformer:1.4.1")
    implementation("androidx.media3:media3-common:1.4.1")
}
