import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// 发布签名：在项目根目录放 keystore.properties（不要提交到仓库），格式：
//   storeFile=release.jks
//   storePassword=...
//   keyAlias=...
//   keyPassword=...
// 没有该文件时 release 产物仍是 unsigned，方便本地/CI 手动签名。
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        // 用 UTF-8 读取并去掉可能的 BOM（Windows 记事本/旧版 PowerShell 写入时常见）
        val text = keystorePropertiesFile.readText(Charsets.UTF_8).removePrefix("\uFEFF")
        load(text.reader())
    }
}

android {
    namespace = "com.yihang.branchlens"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.yihang.branchlens"
        minSdk = 28
        targetSdk = 37
        versionCode = 1
        versionName = "0.0.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystoreProperties.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // 默认保持可调试（AGP 走 debug 快速构建路径，速度最快）。
            // 需要测真实性能时再加属性构建：
            //   ./gradlew :app:installDebug -Pperf
            // 该标志只在配置阶段读取，不影响默认构建。
            isDebuggable = !providers.gradleProperty("perf").isPresent
        }
        release {
            if (keystoreProperties.isNotEmpty()) {
                signingConfig = signingConfigs.getByName("release")
            }
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    packaging {
        jniLibs {
            // 该 so 没有可剥离的调试符号，显式保留以免 stripDebugSymbols 反复告警
            keepDebugSymbols += "**/libandroidx.graphics.path.so"
        }
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        // miuix-nav 以 JVM 21 编译，Kotlin 的 jvmTarget 必须一致，否则无法内联其 inline 函数
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.miuix.ui.android)
    implementation(libs.miuix.preference.android)
    implementation(libs.miuix.icons.symbol.android)
    implementation(libs.miuix.nav.android)
    // BiuBackground 的 AGSL 着色器（RuntimeShader / asBrush）来自 miuix-material
    implementation(libs.miuix.material.android)
    // 关于页的渐变文字：textureBlur + LayerBackdrop
    implementation(libs.miuix.blur.android)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
