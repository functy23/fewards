@file:Suppress("UnstableApiUsage")

import java.security.KeyStore
import java.security.MessageDigest

plugins {
    alias(libs.plugins.agp.app)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    id("kotlin-parcelize")
}

val androidMinSdkVersion = rootProject.extra["androidMinSdkVersion"] as Int
val androidTargetSdkVersion = rootProject.extra["androidTargetSdkVersion"] as Int
val androidSourceCompatibility = rootProject.extra["androidSourceCompatibility"] as JavaVersion
val androidTargetCompatibility = rootProject.extra["androidTargetCompatibility"] as JavaVersion

// Keep the certificate used by build 5000001. Never fall back to a regenerated debug key.
val signingDir = file(System.getProperty("user.home") + "/.android/fewards")
val releaseKey = signingDir.resolve("release.p12")
val releasePassword = signingDir.resolve("password").takeIf { it.isFile }?.readText()?.trim()
val verifyReleaseKey = tasks.register("verifyReleaseKey") {
    val password = releasePassword
    val keyFile = releaseKey
    doLast {
        check(keyFile.isFile && !password.isNullOrBlank()) { "请恢复 ~/.android/fewards 下的 release.p12 和 password" }
        val store = KeyStore.getInstance("PKCS12")
        keyFile.inputStream().use { store.load(it, password.toCharArray()) }
        val cert = checkNotNull(store.getCertificate("fewards"))
        val sha256 = MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString("") { "%02x".format(it) }
        check(sha256 == "581550221c687a0d6f853c4bc4a9121c3fee693c13516073c2bb2b50b163d903") {
            "Fewards 发布证书不匹配，已停止打包"
        }
    }
}
tasks.matching { it.name == "validateSigningRelease" }.configureEach { dependsOn(verifyReleaseKey) }

android {
    namespace = "com.functy.fewards"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "com.functy.fewards"
        minSdk = androidMinSdkVersion
        targetSdk = androidTargetSdkVersion
        versionCode = rootProject.extra["fewardsVersionCode"] as Int
        versionName = rootProject.extra["fewardsVersionName"] as String
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    signingConfigs {
        create("fewards") {
            storeFile = releaseKey
            storePassword = releasePassword
            keyAlias = "fewards"
            keyPassword = releasePassword
            storeType = "PKCS12"
        }
    }

    buildTypes {
        release {
            optimization.enable = true
            signingConfig = signingConfigs.getByName("fewards")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
            optimization.enable = false
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    compileOptions {
        sourceCompatibility = androidSourceCompatibility
        targetCompatibility = androidTargetCompatibility
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
        )
    }
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.hiddenapibypass)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)

    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigationevent.compose)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.coui)
    implementation(libs.couiIcons)
    implementation(libs.miuix.ui)
    implementation(libs.miuix.icons)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.blur)
    implementation(libs.miuix.nav)
    implementation(libs.miuix.squircle)

    implementation(platform(libs.okhttp.bom))
    implementation(libs.okhttp)
    implementation(libs.okhttp.coroutines)

    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)

    implementation(libs.material.kolor)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
