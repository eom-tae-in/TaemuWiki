plugins {
    kotlin("multiplatform") version "2.5.0" apply false
}

subprojects {
    apply(plugin = "org.jetbrains.kotlin.multiplatform")
    extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension> {
        jvmToolchain(21)
        jvm()
        js { nodejs() }
        if (name == "io-in-common") {
            sourceSets.commonMain.dependencies {
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            }
        }
    }
}
