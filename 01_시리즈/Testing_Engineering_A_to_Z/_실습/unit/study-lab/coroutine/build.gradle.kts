import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

plugins { kotlin("jvm") version "2.3.21" }

extensions.configure<KotlinJvmProjectExtension> { jvmToolchain(21) }

dependencies {
    testImplementation("org.mockito.kotlin:mockito-kotlin:6.4.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}
