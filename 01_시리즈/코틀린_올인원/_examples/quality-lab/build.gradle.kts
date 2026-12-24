plugins {
    kotlin("jvm") version "2.5.0" apply false
    id("dev.detekt") version "2.0.0-alpha.8" apply false
    id("com.diffplug.spotless") version "8.12.0" apply false
    id("org.jetbrains.dokka") version "2.3.1" apply false
}

subprojects {
    apply(plugin = "org.jetbrains.kotlin.jvm")
    extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension> { jvmToolchain(21) }
    tasks.withType<Test>().configureEach { useJUnitPlatform() }
}
