plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.example.cryptoscanner"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.cryptoscanner"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "Test.2"
    }

    buildTypes {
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
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.10"
    }
}

dependencies {
    // پایه اندروید
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")

    // Jetpack Compose (رابط کاربری)
    implementation(platform("androidx.compose:compose-bom:2024.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    // Room (دیتابیس ژورنال و شروط)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // WorkManager (اجرای پس‌زمینه برای آلارم‌ها)
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    // DataStore (ذخیره تنظیمات)
    implementation("androidx.datastore:datastore-preferences:1.0.0")

    // شبکه (OkHttp برای دریافت دیتا از Yahoo و KuCoin)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.10.1") // برای خواندن JSON

    // چارت رسم (MPAndroidChart)
    implementation("com.github.PhilJay:MPAndroidChart:v3.1.0")
}
