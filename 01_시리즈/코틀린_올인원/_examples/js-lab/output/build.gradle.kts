plugins { kotlin("multiplatform") }

kotlin {
    js {
        nodejs()
        useEsModules()
        compilerOptions { target = "es2015" }
        binaries.executable()
    }
}

kotlin {
    sourceSets.jsTest.dependencies { implementation(kotlin("test")) }
}
