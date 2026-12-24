plugins {
    kotlin("jvm") version "2.5.0" apply false
    kotlin("plugin.power-assert") version "2.5.0" apply false
    id("org.jetbrains.kotlinx.kover") version "0.9.11" apply false
}

subprojects {
    apply(plugin = "org.jetbrains.kotlin.jvm")
    extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension> { jvmToolchain(21) }
}
