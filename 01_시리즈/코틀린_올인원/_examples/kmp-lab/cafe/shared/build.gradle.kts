// region shared
plugins { alias(libs.plugins.multiplatform) }

kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs() }
    wasmJs { nodejs() }

    sourceSets {
        commonMain.dependencies { api(project(":core")) }
        commonTest.dependencies { implementation(libs.kotlin.test) }
    }
}
// endregion
