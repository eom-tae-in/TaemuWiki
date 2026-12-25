// 노트: 60-02.
// region build
plugins {
    alias(libs.plugins.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose)
    alias(libs.plugins.serialization)
}

kotlin {
    jvm()
    wasmJs { browser() }
    sourceSets {
        commonMain.dependencies {
            api(libs.runtime)
            implementation(libs.foundation)
            implementation(libs.resources)
            implementation(libs.bundles.navigation)
        }
        jvmMain.dependencies { implementation(libs.coroutines.swing) }
        commonTest.dependencies { implementation(libs.bundles.ui.test) }
    }
}
// endregion

// region resources
compose.resources {
    packageOfResClass = "cafe.res"
}
// endregion
