plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.smarttoolbox.app"
    compileSdk = 34
    ndkVersion = "26.3.11579264"

    defaultConfig {
        applicationId = "com.smarttoolbox.app"
        minSdk = 24
        targetSdk = 34
        // 版本照两边仓库对齐：手机端用 Sound-for-you-Mobile 的 0.1.0，电脑端用 Sound-for-you-PC 的 0.1.0
        versionCode = 1
        versionName = "0.1.0"
        externalNativeBuild {
            cmake {
                // prefab 里的 libmp3lame 是 c++_shared 编的，必须用共享 STL
                arguments += listOf("-DANDROID_STL=c++_shared")
            }
        }
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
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
    buildFeatures {
        prefab = true
    }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    // 「音为有你」：系统自带编解码器做转码 / 重封装 / 剪辑 / 抽伴奏
    implementation("androidx.media3:media3-transformer:1.4.1")
    implementation("androidx.media3:media3-common:1.4.1")
    // 真正的 MP3 编码：LAME 3.100 静态库（prefab，编进 so）
    implementation("com.fpliu.ndk.pkg.prefab.android.21:lame:3.100")
}
