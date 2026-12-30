plugins {
    kotlin("multiplatform")
}

kotlin {
    macosArm64 {
        // region cinterop
        compilations.getByName("main").cinterops.create("scale") {
            includeDirs("src/nativeInterop/cinterop")
        }
        // endregion
        binaries.executable { entryPoint = "main" }
    }
    sourceSets.nativeTest.dependencies { implementation(kotlin("test")) }
}
