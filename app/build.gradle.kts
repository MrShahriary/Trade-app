plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.example.cryptoscanner"
    compileSdk = 36 // پیشنهاد می‌شود برای Compose جدیدتر

    defaultConfig {
        applicationId = "com.example.cryptoscanner"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildFeatures {
        compose = true
    }
    // بخش composeOptions حذف می‌شود، زیرا از Kotlin 2.0 به بعد
    // پلاگین Compose Compiler به صورت خودکار با Kotlin هماهنگ می‌شود.

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // سایر وابستگی‌های فعلی پروژه...
    implementation(platform("androidx.compose:compose-bom:2026.10.00")) // BOM جدید برای Compose 1.10.3
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")

    // وابستگی Table-KMP
    implementation("io.github.mamon-aburawi:table-kmp:1.0.1")
}
