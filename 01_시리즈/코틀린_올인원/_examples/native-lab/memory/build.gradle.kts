import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType.RELEASE

plugins {
    kotlin("multiplatform")
}

kotlin {
    macosArm64 {
        // region gc
        for (gc in listOf("cms", "pmcs", "stwms", "noop")) {
            binaries.executable(gc, listOf(RELEASE)) {
                entryPoint = "main"
                binaryOption("gc", gc)
            }
        }
        // endregion
        // region log
        binaries.executable("log", listOf(RELEASE)) {
            entryPoint = "main"
            freeCompilerArgs += "-Xruntime-logs=gc=info"
        }
        // endregion
    }
    sourceSets.nativeTest.dependencies { implementation(kotlin("test")) }
}
