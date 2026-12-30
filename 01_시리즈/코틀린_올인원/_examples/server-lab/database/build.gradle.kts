plugins { kotlin("plugin.spring") }

// region dependencies
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    implementation("com.zaxxer:HikariCP:7.1.0")   // JDBC 연결 풀
    runtimeOnly("com.h2database:h2:2.5.252")
}
// endregion

// region r2dbc
dependencies {
    implementation("io.r2dbc:r2dbc-spi:1.0.0.RELEASE")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-reactive:1.11.0")
    runtimeOnly("io.r2dbc:r2dbc-h2:1.1.0.RELEASE")
}
// endregion

dependencies {
    runtimeOnly("org.slf4j:slf4j-nop:2.0.17")
    testImplementation("org.jetbrains.exposed:exposed-core:1.6.2")
    testImplementation("org.jetbrains.exposed:exposed-r2dbc:1.6.2")
    testImplementation("org.springframework:spring-r2dbc:7.1.1")
    testImplementation("org.springframework:spring-context:7.1.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-reactor:1.11.0")
    testImplementation(kotlin("reflect"))
}
