plugins { kotlin("multiplatform") }

kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs(); binaries.executable() }
    wasmJs { nodejs(); binaries.executable() }
    // region beta
    compilerOptions { freeCompilerArgs.add("-Xexpect-actual-classes") }
    // endregion
    sourceSets.commonTest.dependencies { implementation(kotlin("test")) }
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }
