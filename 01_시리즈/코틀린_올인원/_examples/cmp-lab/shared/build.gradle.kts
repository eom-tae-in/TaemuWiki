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
        }
        commonTest.dependencies { implementation(libs.bundles.ui.test) }
    }
}
// endregion

// region resources
kotlin {
    sourceSets.commonMain.dependencies { implementation(libs.resources) }
}

compose.resources {
    packageOfResClass = "cafe.res"
}
// endregion

// region navigation
kotlin {
    sourceSets.commonMain.dependencies { implementation(libs.bundles.navigation) }
    sourceSets.jvmMain.dependencies { implementation(libs.coroutines.swing) }
}
// endregion

// region preview
kotlin {
    sourceSets.commonMain.dependencies { implementation(libs.preview) }
}
// endregion
