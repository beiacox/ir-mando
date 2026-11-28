plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.irmando"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.irmando"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        // Clave propia del proyecto incluida en el repo para poder compilar e instalar en cualquier PC.
        create("propia") {
            storeFile = rootProject.file("keystore/mando-ir.jks")
            storePassword = "mando-ir"
            keyAlias = "mando-ir"
            keyPassword = "mando-ir"
        }
    }
    buildTypes {
        getByName("debug") { signingConfig = signingConfigs.getByName("propia") }
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("propia")
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    }
    testOptions { unitTests.isReturnDefaultValues = true }
    androidResources { noCompress += "txt" }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.06.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.documentfile:documentfile:1.1.0") // fija la versión que hay en la caché offline
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation("junit:junit:4.13.2")
}

// Copia el APK firmado a android/dist/mando-ir-<versión>.apk
val copiarApk by tasks.registering(Copy::class) {
    from(layout.buildDirectory.dir("outputs/apk/release")) { include("*.apk") }
    into(rootProject.layout.projectDirectory.dir("dist"))
    rename { "mando-ir-" + android.defaultConfig.versionName + ".apk" }
}
tasks.matching { it.name == "assembleRelease" }.configureEach { finalizedBy(copiarApk) }
