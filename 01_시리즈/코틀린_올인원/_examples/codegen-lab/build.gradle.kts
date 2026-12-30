// 플러그인 판은 여기서 한 번만 적는다.
plugins {
    kotlin("plugin.allopen") version "2.5.0" apply false
    kotlin("plugin.noarg") version "2.5.0" apply false
    kotlin("plugin.sam.with.receiver") version "2.5.0" apply false
    kotlin("plugin.power-assert") version "2.5.0" apply false
    kotlin("plugin.lombok") version "2.5.0" apply false
    // region plugins
    kotlin("jvm") version "2.5.0" apply false
    kotlin("kapt") version "2.5.0" apply false
    id("com.google.devtools.ksp") version "2.3.16" apply false
    // endregion
}

subprojects {
    apply(plugin = "org.jetbrains.kotlin.jvm")
    extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension> { jvmToolchain(21) }
    dependencies { "testImplementation"(kotlin("test")) }
    tasks.withType<Test>().configureEach { useJUnitPlatform() }
}
