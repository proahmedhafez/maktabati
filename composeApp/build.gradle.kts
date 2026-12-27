@file:OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)

import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.application")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    androidTarget {
        compilations.all {
            kotlinOptions { jvmTarget = "17" }
        }
    }
    jvm("desktop")

    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.materialIconsExtended)
                implementation(compose.ui)
                implementation(compose.components.resources)
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
                implementation("com.squareup.okio:okio:3.9.1")
            }
        }
        val androidMain by getting {
            dependencies {
                implementation("androidx.activity:activity-compose:1.9.3")
                implementation("androidx.core:core-ktx:1.13.1")
                implementation("com.tom-roush:pdfbox-android:2.0.27.0")
            }
        }
        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation("org.apache.pdfbox:pdfbox:2.0.27")
            }
        }
        val desktopTest by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(compose.uiTest)
                implementation(kotlin("test"))
            }
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.hafez.maktabati.res"
}

android {
    namespace = "com.hafez.maktabati"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.hafez.maktabati"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0-m1"
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}")
    }
}

compose.desktop {
    application {
        mainClass = "com.hafez.maktabati.MainKt"
    }
}

tasks.register<JavaExec>("verifyOnline") {
    dependsOn("desktopMainClasses")
    mainClass.set("com.hafez.maktabati.OnlineCheckKt")
    val desktopCompilation2 = kotlin.jvm("desktop").compilations.getByName("main")
    classpath(desktopCompilation2.output.allOutputs, desktopCompilation2.configurations.runtimeDependencyConfiguration)
    jvmArgs("-Xmx700m")
}

tasks.register<JavaExec>("verifyCore") {
    dependsOn("desktopMainClasses")
    mainClass.set("com.hafez.maktabati.VerifyKt")
    val desktopCompilation = kotlin.jvm("desktop").compilations.getByName("main")
    classpath(desktopCompilation.output.allOutputs, desktopCompilation.configurations.runtimeDependencyConfiguration)
    jvmArgs("-Xmx700m")
}

tasks.register<JavaExec>("screenshots") {
    dependsOn("desktopMainClasses")
    mainClass.set("com.hafez.maktabati.ShotsKt")
    val desktopCompilation = kotlin.jvm("desktop").compilations.getByName("main")
    classpath(desktopCompilation.output.allOutputs, desktopCompilation.configurations.runtimeDependencyConfiguration)
    jvmArgs("-Xmx900m", "-Djava.awt.headless=true", "-Dskiko.renderApi=SOFTWARE")
}
