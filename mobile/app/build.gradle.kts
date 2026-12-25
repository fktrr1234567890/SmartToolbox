plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.smarttoolbox.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.smarttoolbox.app"
        minSdk = 23
        targetSdk = 34
        versionCode = 2
        versionName = "1.0.2"
    }

    signingConfigs {
        // CI 里如果有签名密钥就用真的，没有就退回 debug 签名（也能装，方便先出包）
        val storePath = System.getenv("ANDROID_KEYSTORE_PATH")
        if (storePath != null) {
            create("release") {
                storeFile = file(storePath)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    lint {
        // MANAGE_EXTERNAL_STORAGE 这类会报 ScopedStorage 警告，不拦构建
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    // 目前全部用系统原生控件（android.app.Activity + 原生 View），没有第三方依赖
}
