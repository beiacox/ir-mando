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

    // La clave de firma oficial NO está en el repositorio (es público). Si existe android/keystore/mando-ir.jks
    // se usa (contraseña en MANDO_IR_CLAVE); si no, se firma con la clave de depuración de cada PC, que sirve
    // para instalar pero no para actualizar una instalación firmada con la clave oficial.
    val claveOficial = rootProject.file("keystore/mando-ir.jks")
    signingConfigs {
        if (claveOficial.exists()) create("propia") {
            storeFile = claveOficial
            storePassword = System.getenv("MANDO_IR_CLAVE") ?: "mando-ir"
            keyAlias = "mando-ir"
            keyPassword = System.getenv("MANDO_IR_CLAVE") ?: "mando-ir"
        }
    }
    val firma = if (claveOficial.exists()) signingConfigs.getByName("propia") else signingConfigs.getByName("debug")
    buildTypes {
        getByName("debug") { signingConfig = firma }
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = firma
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
