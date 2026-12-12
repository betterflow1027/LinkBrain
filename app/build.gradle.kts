import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

/**
 * 릴리스 서명 정보는 저장소 밖(/workspace/android-apps/.keys)에 두고 읽는다.
 * - 우선순위: keystore.properties → 환경변수(LINKDECK_STORE_FILE 등)
 * - 파일이 없으면 release 서명을 건너뛰고 unsigned APK 를 만든다. (CI·클린 체크아웃 대비)
 */
val keystorePropertiesFile = rootProject.file("../.keys/keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

fun secret(key: String, env: String): String? =
    keystoreProperties.getProperty(key)?.takeIf { it.isNotBlank() }
        ?: System.getenv(env)?.takeIf { it.isNotBlank() }

val releaseStoreFile: File? = run {
    val raw = secret("storeFile", "LINKDECK_STORE_FILE") ?: return@run null
    val file = File(raw)
    if (file.isAbsolute) file else rootProject.file(raw)
}

val hasReleaseKeystore = releaseStoreFile?.exists() == true

android {
    namespace = "com.linkdeck.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.linkdeck.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 18
        versionName = "1.8.7"
        vectorDrawables { useSupportLibrary = true }
    }

    /**
     * 디버그 빌드는 안드로이드 기본 디버그 키를 쓰고,
     * 배포용 릴리스만 전용 키(.keys/linkdeck-release.jks)로 서명한다.
     * 같은 키로 계속 서명해야 앱 안에서 받은 새 APK 가 기존 설치 위에 업데이트로 올라간다.
     */
    signingConfigs {
        create("release") {
            if (hasReleaseKeystore) {
                storeFile = releaseStoreFile
                storePassword = secret("storePassword", "LINKDECK_STORE_PASSWORD")
                keyAlias = secret("keyAlias", "LINKDECK_KEY_ALIAS") ?: "linkdeck"
                keyPassword = secret("keyPassword", "LINKDECK_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseKeystore) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/DEPENDENCIES"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")

    val composeBom = platform("androidx.compose:compose-bom:2024.09.02")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.browser:browser:1.8.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.18.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    testImplementation("junit:junit:4.13.2")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
