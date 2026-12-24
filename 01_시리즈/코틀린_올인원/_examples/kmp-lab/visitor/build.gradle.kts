plugins { kotlin("multiplatform") }

kotlin {
    jvmToolchain(21)
    jvm { mainRun { mainClass = "MainKt" } }
    js { nodejs(); binaries.executable() }
    wasmJs { nodejs(); binaries.executable() }
    if (providers.gradleProperty("extra").isPresent) wasmWasi { nodejs() }

    // region dependency
    sourceSets.commonMain.dependencies {
        implementation("com.example.stamps:stamps:1.0.0")
    }
    // endregion
}
