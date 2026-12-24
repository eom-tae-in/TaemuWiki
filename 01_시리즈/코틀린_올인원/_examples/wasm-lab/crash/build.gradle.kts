plugins { kotlin("multiplatform") }

kotlin {
    wasmJs {
        nodejs()
        binaries.executable()
    }
}

kotlin {
    sourceSets.wasmJsTest.dependencies { implementation(kotlin("test")) }
}
