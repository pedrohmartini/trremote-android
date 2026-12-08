// Configuração comum: os plugins são declarados aqui e aplicados em cada módulo.
buildscript {
    dependencies {
        // O Android Gradle Plugin já traz o Kotlin; esta linha troca pela versão do catálogo.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
