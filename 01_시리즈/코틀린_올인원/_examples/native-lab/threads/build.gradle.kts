plugins {
    kotlin("multiplatform")
}

kotlin {
    macosArm64 {
        binaries.executable { entryPoint = "main" }
    }
    sourceSets {
        nativeMain.dependencies { implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0") }
        nativeTest.dependencies { implementation(kotlin("test")) }
    }
}
