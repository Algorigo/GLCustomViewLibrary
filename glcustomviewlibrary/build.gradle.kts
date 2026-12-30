import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.android.library)
    `maven-publish`
    signing
}

val releaseVersion = "2.0.0"

// Release version only on the branch named exactly "master"; a per-user snapshot everywhere else.
val gitBranch = providers.exec {
    commandLine("git", "rev-parse", "--abbrev-ref", "HEAD")
    workingDir = projectDir
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim() }
// Without git, e.g. in a source archive, this is a snapshot too.
val isRelease = runCatching { gitBranch.get() }.getOrNull() == "master"

group = "com.algorigo.ui"
version = if (isRelease) {
    releaseVersion
} else {
    "$releaseVersion-${providers.systemProperty("user.name").get()}-SNAPSHOT"
}
base.archivesName = "glcustomview"

android {
    namespace = "com.algorigo.glcustomviewlibrary"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        aarMetadata {
            // AGP 9 would otherwise require apps to compile with this library's compileSdk.
            minCompileSdk = libs.versions.minSdk.get().toInt()
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

kotlin {
    // Lets apps with an older compiler than this project, from Kotlin 2.2, use the published AAR.
    coreLibrariesVersion = "2.3.21"
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
        languageVersion = KotlinVersion.KOTLIN_2_3
        apiVersion = KotlinVersion.KOTLIN_2_3
    }
}

dependencies {
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
}

val repositoryUrlProperty = if (isRelease) "NEXUS_REPOSITORY_URL" else "NEXUS_SNAPSHOT_REPOSITORY_URL"
val repositoryUrl = providers.gradleProperty(repositoryUrlProperty).orNull

publishing {
    publications {
        register<MavenPublication>("release") {
            artifactId = "glcustomview"
            afterEvaluate { from(components["release"]) }
            pom {
                name = "GLCustomViewLibrary"
                description = "Pressure sensor heat map views for Android"
                url = "https://github.com/Algorigo/GLCustomViewLibrary"
                licenses {
                    license {
                        name = "The Apache Software License, Version 2.0"
                        url = "http://www.apache.org/licenses/LICENSE-2.0.txt"
                    }
                }
                developers {
                    developer {
                        id = "rouddy"
                        name = "Rouddy"
                        email = "rouddy@naver.com"
                    }
                }
                scm {
                    connection = "scm:https://github.com/Algorigo/GLCustomViewLibrary.git"
                    developerConnection = "scm:git:https://github.com/Algorigo/GLCustomViewLibrary.git"
                    url = "https://github.com/Algorigo/GLCustomViewLibrary"
                }
            }
        }
    }
    if (repositoryUrl != null) {
        repositories {
            maven {
                name = "nexus"
                url = uri(repositoryUrl)
                credentials {
                    username = providers.gradleProperty("nexusUsername").orNull
                    password = providers.gradleProperty("nexusPassword").orNull
                }
            }
        }
    }
}

if (repositoryUrl == null) {
    // Without a repository "publish" would succeed without uploading anything.
    tasks.named("publish") {
        val message = "Set $repositoryUrlProperty in ~/.gradle/gradle.properties to publish."
        doFirst { throw GradleException(message) }
    }
}

signing {
    isRequired = isRelease
    sign(publishing.publications["release"])
}
