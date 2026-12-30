plugins { kotlin("multiplatform") }

// region target
kotlin {
    js {
        nodejs()
        useEsModules()
        compilerOptions { target = "es2015" }
        binaries.executable()
    }
}
// endregion

// region dependencies
kotlin {
    sourceSets {
        jsMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            npm("receipt-printer", file("receipt-printer"))
        }
        jsTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
        }
    }
}
// endregion
