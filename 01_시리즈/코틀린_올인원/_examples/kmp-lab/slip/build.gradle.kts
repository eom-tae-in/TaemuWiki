plugins { kotlin("multiplatform") }

kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs() }
    wasmJs { nodejs() }
    sourceSets.commonTest.dependencies { implementation(kotlin("test")) }
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }
