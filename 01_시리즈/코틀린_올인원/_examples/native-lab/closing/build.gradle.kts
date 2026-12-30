plugins {
    kotlin("multiplatform")
}

kotlin {
    // region targets
    listOf(macosArm64(), linuxArm64()).forEach {
        it.binaries.executable {
            entryPoint = "main"
            binaryOption("smallBinary", "true")
        }
    }
    // endregion
    sourceSets {
        nativeMain.dependencies { implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0") }
        nativeTest.dependencies { implementation(kotlin("test")) }
    }
}
