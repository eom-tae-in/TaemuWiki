plugins { kotlin("multiplatform") }

// region library
kotlin {
    js {
        nodejs()
        useEsModules()
        compilerOptions { target = "es2020" }
        generateTypeScriptDefinitions()
        binaries.library()
    }
}
// endregion

kotlin {
    sourceSets {
        jsMain.dependencies { implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0") }
        jsTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
        }
    }
}
