// region junit
dependencies {
    testImplementation(kotlin("test"))
    testImplementation(platform("org.junit:junit-bom:6.0.3"))
    testImplementation("org.junit.jupiter:junit-jupiter-params")
}

tasks.test { useJUnitPlatform() }
// endregion

// region tags
tasks.test {
    val fast = providers.gradleProperty("fast").isPresent
    useJUnitPlatform { if (fast) excludeTags("slow") }
}
// endregion

dependencies {
    testImplementation("org.junit.platform:junit-platform-testkit")
    // region suspend
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    testRuntimeOnly(kotlin("reflect"))
    // endregion
}
