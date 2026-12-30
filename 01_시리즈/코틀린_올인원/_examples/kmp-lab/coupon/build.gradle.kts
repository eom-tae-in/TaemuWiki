plugins { kotlin("multiplatform") }

// region targets
kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs(); binaries.executable() }
    wasmJs { nodejs(); binaries.executable() }
    sourceSets.commonTest.dependencies { implementation(kotlin("test")) }
}
// endregion

tasks.withType<Test>().configureEach { useJUnitPlatform() }
