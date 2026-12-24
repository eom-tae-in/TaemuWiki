// region web
plugins { alias(libs.plugins.multiplatform) }

kotlin {
    js {
        nodejs()
        binaries.executable()
    }
    wasmJs {
        nodejs()
        binaries.executable()
    }

    sourceSets.webMain.dependencies { implementation(project(":shared")) }
}
// endregion
