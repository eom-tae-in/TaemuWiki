// 노트: 60-02.
// region build
plugins {
    alias(libs.plugins.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose)
}

kotlin {
    jvm()
    wasmJs { browser() }
    sourceSets {
        commonMain.dependencies {
            api(libs.runtime)
            implementation(libs.foundation)
            implementation(libs.resources)
        }
        commonTest.dependencies { implementation(libs.bundles.ui.test) }
    }
}
// endregion

// region resources
compose.resources {
    packageOfResClass = "cafe.res"
}
// endregion
