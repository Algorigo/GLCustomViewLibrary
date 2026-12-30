buildscript {
    dependencies {
        // AGP's built-in Kotlin uses the Kotlin Gradle plugin it finds here.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
}
