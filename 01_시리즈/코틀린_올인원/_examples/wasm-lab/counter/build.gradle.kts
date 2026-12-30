plugins { kotlin("multiplatform") }

// region target
kotlin {
    wasmJs {
        nodejs()
        binaries.executable()
        compilerOptions {
            // 읽을 수 있는 글도 함께 만든다
            freeCompilerArgs.add("-Xwasm-generate-wat")
        }
    }
}
// endregion

kotlin {
    sourceSets.wasmJsTest.dependencies { implementation(kotlin("test")) }
}
