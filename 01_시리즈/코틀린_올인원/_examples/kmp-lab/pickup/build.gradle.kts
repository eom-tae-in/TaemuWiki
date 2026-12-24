plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
}

kotlin {
    jvmToolchain(21)
    jvm { mainRun { mainClass = "Main_jvmKt" } }
    js { nodejs(); binaries.executable() }
    wasmJs { nodejs(); binaries.executable() }
    sourceSets {
        // region dependencies
        commonMain.dependencies {
            implementation("io.ktor:ktor-client-core:3.6.3")
            implementation("io.ktor:ktor-client-content-negotiation:3.6.3")
            implementation("io.ktor:ktor-serialization-kotlinx-json:3.6.3")
            implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.9.1")
        }
        jvmMain.dependencies {
            implementation("io.ktor:ktor-client-cio:3.6.3")
        }
        webMain.dependencies {
            implementation("io.ktor:ktor-client-js:3.6.3")
        }
        // endregion
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("io.ktor:ktor-client-mock:3.6.3")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
        }
    }
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }
