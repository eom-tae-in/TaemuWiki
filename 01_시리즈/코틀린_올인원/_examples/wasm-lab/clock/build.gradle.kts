@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

plugins { kotlin("multiplatform") }

// region targets
kotlin {
    wasmJs {
        nodejs()
        binaries.executable()
    }
    wasmWasi {
        nodejs()
        binaries.executable()
    }
}
// endregion

kotlin {
    sourceSets.commonTest.dependencies { implementation(kotlin("test")) }
}
