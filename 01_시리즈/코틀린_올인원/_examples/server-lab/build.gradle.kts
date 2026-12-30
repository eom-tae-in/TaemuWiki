plugins {
    kotlin("jvm") version "2.5.0" apply false
    kotlin("plugin.serialization") version "2.5.0" apply false
    kotlin("plugin.spring") version "2.5.0" apply false
    kotlin("plugin.jpa") version "2.5.0" apply false
    kotlin("kapt") version "2.5.0" apply false
    id("io.ktor.plugin") version "3.6.3" apply false
    id("org.springframework.boot") version "4.2.1" apply false
    id("io.spring.dependency-management") version "1.1.7" apply false
}

subprojects {
    apply(plugin = "org.jetbrains.kotlin.jvm")
    extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension> { jvmToolchain(21) }
    dependencies { "testImplementation"(kotlin("test")) }
    tasks.withType<Test>().configureEach { useJUnitPlatform() }
}
