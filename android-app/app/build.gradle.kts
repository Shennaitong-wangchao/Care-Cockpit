import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.shennaitong.carecockpit"
    // compileSdk 36：androidx.health.connect:connect-client 1.1.0 要求编译期 SDK ≥ 36（Wave 1 A1 睡眠导入）。
    compileSdk = 36

    defaultConfig {
        applicationId = "com.shennaitong.carecockpit"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.3.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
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
        // minSdk 24 下通过 desugaring 启用 java.time（对应 iOS 的 Date/Calendar）。
        isCoreLibraryDesugaringEnabled = true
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

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    // Compose BOM 统一管理 Compose 各库版本。
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    implementation(libs.androidx.navigation.compose)

    // Hilt 依赖注入。
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    // Room 本地数据库（对应 SwiftData）。
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // DataStore（对应 UserDefaults）。
    implementation(libs.androidx.datastore.preferences)

    // Health Connect 客户端（A1 睡眠自动填充）。仅读睡眠，绝不写健康库（R1/R2）。
    implementation(libs.androidx.health.connect.client)

    // Glance App Widget（WS-4.3：A4 快记 Widget / D2 危机 Widget）。
    // Widget 是主 App 内的可选组件，未添加 Widget 时不影响主流程；能力缺失优雅降级（R12）。
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    // kotlinx.serialization（对应 Codable）。
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    // 生物识别隐私锁（对应 LocalAuthentication）。
    implementation(libs.androidx.biometric)
    // BiometricPrompt 需要 FragmentActivity 宿主。
    implementation("androidx.fragment:fragment-ktx:1.8.5")

    // 启动屏。
    implementation(libs.androidx.core.splashscreen)

    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // 单元测试。
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.room.runtime)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.junit)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
}
