plugins { kotlin("multiplatform") }

kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs(); binaries.executable() }
    wasmJs { nodejs(); binaries.executable() }
    // region projects
    sourceSets {
        commonMain.dependencies {
            implementation(project(":coupon"))
            implementation(project(":printer"))
        }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
    // endregion
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }
