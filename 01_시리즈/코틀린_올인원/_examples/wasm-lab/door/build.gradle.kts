plugins { kotlin("multiplatform") }

kotlin {
    wasmJs {
        nodejs()
        generateTypeScriptDefinitions()
        binaries.executable()
    }
}

kotlin {
    sourceSets {
        wasmJsMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            npm("receipt-printer", file("receipt-printer"))
        }
        wasmJsTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
        }
    }
}
