plugins { kotlin("multiplatform") }

kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs(); binaries.executable() }
    wasmJs { nodejs(); binaries.executable() }
    sourceSets {
        // region dependencies
        commonMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
        }
        jvmMain.dependencies {
            implementation("com.h2database:h2:2.5.252")
        }
        // endregion
    }
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }
