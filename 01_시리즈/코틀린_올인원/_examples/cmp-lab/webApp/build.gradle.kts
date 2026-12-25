// 노트: 60-02, 60-06.
// region build
plugins {
    alias(libs.plugins.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose)
}

kotlin {
    wasmJs {
        outputModuleName = "webApp"
        browser()
        binaries.executable()
    }

    sourceSets {
        wasmJsMain.dependencies {
            implementation(project(":shared"))
            implementation(libs.ui)
        }
    }
}
// endregion
