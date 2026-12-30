plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
}

val apple = providers.gradleProperty("apple").isPresent // 맥에서 -Papple을 붙이면 네이티브도 만든다

kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs() }
    if (apple) {
        macosArm64()
        iosArm64()
        iosSimulatorArm64()
    }
    applyDefaultHierarchyTemplate()

    sourceSets {
        commonMain.dependencies {
            api("io.ktor:ktor-client-core:3.6.3")
            api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
        }
        jvmMain.dependencies { implementation("io.ktor:ktor-client-cio:3.6.3") }
        jsMain.dependencies { implementation("io.ktor:ktor-client-js:3.6.3") }
        if (apple) {
            appleMain.dependencies { implementation("io.ktor:ktor-client-darwin:3.6.3") }
        }
    }
}
