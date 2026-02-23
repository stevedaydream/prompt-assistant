plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    // 加入 KSP 插件。版本號前半部需對應你的 Kotlin 版本 (此處以 Kotlin 2.0.0 為例)
    id("com.google.devtools.ksp") version "2.0.21-1.0.28"
}

android {
    namespace = "com.stevedaydream.promptassistant"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        applicationId = "com.stevedaydream.promptassistant"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "META-INF/DEPENDENCIES"
            excludes += "META-INF/LICENSE"
            excludes += "META-INF/LICENSE.txt"
            excludes += "META-INF/license.txt"
            excludes += "META-INF/NOTICE"
            excludes += "META-INF/NOTICE.txt"
            excludes += "META-INF/notice.txt"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    // Compose & Navigation
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // Room Database
    val room_version = "2.6.1"
    implementation("androidx.room:room-runtime:$room_version")
    implementation("androidx.room:room-ktx:$room_version")
    ksp("androidx.room:room-compiler:$room_version") // 確保你有套用 KSP plugin

    // Gemini AI SDK
    implementation("com.google.ai.client.generativeai:generativeai:0.2.2")

    // Retrofit & OkHttp (for YouTube API)
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")

    // DataStore (用於儲存 API Keys 等設定)
    implementation("androidx.datastore:datastore-preferences:1.0.0")
    // Google Play Services Auth (用於 Google 帳號登入)
    implementation("com.google.android.gms:play-services-auth:20.7.0")
    // Coil (用於非同步載入 YouTube 縮圖)
    implementation("io.coil-kt:coil-compose:2.5.0")
    // Google Drive API & Http Client
    implementation("com.google.api-client:google-api-client-android:1.33.0")
    implementation("com.google.apis:google-api-services-drive:v3-rev20220815-2.0.0") {
        exclude(group = "org.apache.httpcomponents") // 避免與 Android 內建的 HttpClient 衝突
    }
    implementation("com.google.http-client:google-http-client-gson:1.42.3")
    // 加入 Compose 擴充圖標庫 (包含 AutoAwesome 等數千個完整 Material 圖標)
    implementation("androidx.compose.material:material-icons-extended")
    implementation(files("libs/ffmpeg-kit-full-6.0-2.aar"))
    // 👇 請補上這行，手動補齊 FFmpeg 缺少的例外處理套件
    implementation("com.arthenica:smart-exception-java:0.2.1")

}