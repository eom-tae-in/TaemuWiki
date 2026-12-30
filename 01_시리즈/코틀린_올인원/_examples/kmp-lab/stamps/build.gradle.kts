import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation

plugins {
    kotlin("multiplatform")
    id("maven-publish")
}

// region coordinates
group = "com.example.stamps"
version = "1.0.0"

kotlin {
    jvm()
    js { nodejs() }
    wasmJs { nodejs() }
}

publishing {
    repositories {
        maven(layout.buildDirectory.dir("repo")) { name = "practice" }
    }
}
// endregion

kotlin {
    jvmToolchain(21)
    explicitApi()
    sourceSets.commonTest.dependencies { implementation(kotlin("test")) }
}

// region abi
kotlin {
    @OptIn(ExperimentalAbiValidation::class)
    abiValidation()
}
// endregion

if (providers.gradleProperty("older").isPresent) kotlin {
    compilerOptions {
        languageVersion = KotlinVersion.KOTLIN_2_4
        apiVersion = KotlinVersion.KOTLIN_2_4
    }
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }
