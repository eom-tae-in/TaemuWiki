// 노트: 58-19. 요청 번호, 메트릭, 추적을 코루틴과 함께 쓰기.
plugins {
    id("io.ktor.plugin")
}

application { mainClass = "cafe.ObservedCafeKt" }

// region dependencies
dependencies {
    implementation("io.ktor:ktor-server-netty")
    implementation("io.ktor:ktor-server-call-id")
    implementation("io.ktor:ktor-server-call-logging")
    implementation("io.ktor:ktor-server-metrics-micrometer")
    implementation("io.micrometer:micrometer-registry-prometheus:1.18.1")
    implementation("io.opentelemetry:opentelemetry-extension-kotlin:1.69.1")
}
// endregion

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-slf4j:1.11.0")
    implementation("ch.qos.logback:logback-classic:1.6.10")
    testImplementation("io.ktor:ktor-server-test-host")
    testImplementation("io.opentelemetry:opentelemetry-sdk-testing:1.69.1")
    testImplementation("com.zaxxer:HikariCP:7.1.0")
    testImplementation("com.h2database:h2:2.5.252")
}
