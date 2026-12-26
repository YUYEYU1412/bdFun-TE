plugins {
    alias(libs.plugins.androidLibrary)
}

android {
    namespace = "com.aritxonly.bdfun.infra.bili"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    buildToolsVersion = "37.0.0"
    defaultConfig { minSdk = 33 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

kotlin { jvmToolchain(21) }

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:model"))
    implementation(project(":core:domain"))
    implementation(project(":danmaku-engine"))
    testImplementation(libs.junit)
    testImplementation(libs.json.jvm)
    // 解析分段弹幕 protobuf / XML 需要 android.util.Log 与 XmlPullParser，个别用例走 Robolectric（与 danmaku-engine 相同做法）。
    testImplementation(libs.robolectric)
    implementation(libs.okhttp)
    implementation(libs.brotli.dec)
    implementation(libs.coroutines.android)
}

apply(from = rootProject.file("gradle/robolectric-tests.gradle.kts"))
