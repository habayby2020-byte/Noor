plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// توقيع الإصدار: إذا وُجد مفتاح في المتغيرات البيئية (CI) يُستخدم، وإلا يُوقَّع بمفتاح debug ليعمل البناء محلياً
val ksPath: String? = System.getenv("NOOR_KS_PATH")

android {
    namespace = "com.noor.camera"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.noor.camera"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        if (ksPath != null) {
            create("ci") {
                storeFile = file(ksPath)
                storePassword = System.getenv("NOOR_KS_PASS")
                keyAlias = System.getenv("NOOR_KS_ALIAS") ?: "noor"
                keyPassword = System.getenv("NOOR_KS_PASS")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (ksPath != null) signingConfigs.getByName("ci") else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.1")
    implementation("androidx.webkit:webkit:1.11.0")
}
