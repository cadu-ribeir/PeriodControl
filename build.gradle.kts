buildscript {
    dependencies {
        // O AGP 9 já traz o Kotlin embutido; isto define a versão usada por ele.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
