import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.pedrohmartini.trremote"
    // 37.2: as bibliotecas do Compose exigem pelo menos o SDK 37.1.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.pedrohmartini.trremote"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "0.2.0"
    }

    // Chave de assinatura do release: fica fora do repositório. Sem o arquivo, o release
    // é gerado sem assinatura (e o Android não instala).
    val keystoreDir = File(System.getProperty("user.home"), "Chaves/trremote-android")
    val keystoreFile = File(keystoreDir, "keystore.properties")
    val releaseSigning = if (keystoreFile.exists()) {
        val properties = Properties().apply { keystoreFile.inputStream().use { load(it) } }
        signingConfigs.create("release") {
            storeFile = File(keystoreDir, properties.getProperty("storeFile"))
            storePassword = properties.getProperty("password")
            keyAlias = properties.getProperty("keyAlias")
            keyPassword = properties.getProperty("password")
        }
    } else {
        null
    }

    buildTypes {
        debug {
            // ID próprio: o app de depuração não substitui o release instalado no celular.
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = releaseSigning
            // R8 remove código não usado e reduz o APK.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore)

    implementation(libs.okhttp)
    implementation(libs.okhttp.coroutines)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}
