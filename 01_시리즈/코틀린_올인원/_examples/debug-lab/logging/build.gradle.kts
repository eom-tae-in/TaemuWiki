dependencies {
    implementation("io.github.oshai:kotlin-logging-jvm:8.0.7")          // 코드에서 부르는 창구
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-slf4j:1.11.0")
    runtimeOnly("ch.qos.logback:logback-classic:1.6.10")                // 실제로 적는 쪽
    testImplementation(kotlin("test"))
    testImplementation("ch.qos.logback:logback-classic:1.6.10")
}

tasks.register<JavaExec>("demo") {
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "shop.OrdersKt"
    systemProperty("kotlin-logging.logStartupMessage", "false")
    if (providers.gradleProperty("json").isPresent) {
        systemProperty("logback.configurationFile", "logback-json.xml")
    }
}
