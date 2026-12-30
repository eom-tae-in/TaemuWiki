plugins {
    kotlin("multiplatform")
}

val apple = providers.gradleProperty("apple").isPresent

kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs() }
    if (apple) macosArm64()

    sourceSets {
        commonTest.dependencies {
            implementation(project(":shared"))
            implementation(kotlin("test"))
            implementation("io.ktor:ktor-client-mock:3.6.3")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
        }
    }
}
