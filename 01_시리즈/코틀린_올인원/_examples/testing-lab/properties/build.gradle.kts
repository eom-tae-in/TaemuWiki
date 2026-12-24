dependencies {
    testImplementation(kotlin("test"))
    // region kotest
    testImplementation("io.kotest:kotest-property:6.3.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    // endregion
}

// region update
tasks.test {
    useJUnitPlatform()
    val update = providers.gradleProperty("updateSnapshots").isPresent
    systemProperty("updateSnapshots", update)
    inputs.dir("src/test/snapshots")
}
// endregion
