plugins {
    kotlin("jvm") version "2.5.0" apply false
    kotlin("plugin.serialization") version "2.5.0" apply false
    id("io.ktor.plugin") version "3.6.3" apply false
}

subprojects {
    apply(plugin = "org.jetbrains.kotlin.jvm")
    extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension> { jvmToolchain(21) }
    dependencies { "testImplementation"(kotlin("test")) }
    tasks.withType<Test>().configureEach { useJUnitPlatform() }
}
