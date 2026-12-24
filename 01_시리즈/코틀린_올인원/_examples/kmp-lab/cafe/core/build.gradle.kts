plugins { alias(libs.plugins.multiplatform) }

kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs() }
    wasmJs { nodejs() }
    sourceSets.commonTest.dependencies { implementation(libs.kotlin.test) }
}
