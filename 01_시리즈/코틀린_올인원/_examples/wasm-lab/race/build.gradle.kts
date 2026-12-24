plugins { kotlin("multiplatform") }

kotlin {
    jvmToolchain(21)
    jvm()
    js {
        nodejs()
        useEsModules()
        compilerOptions { target = "es2020" }
        binaries.executable()
    }
    wasmJs {
        nodejs()
        binaries.executable()
    }
    sourceSets.commonTest.dependencies { implementation(kotlin("test")) }
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }
