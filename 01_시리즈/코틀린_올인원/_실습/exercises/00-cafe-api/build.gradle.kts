// 실습 모듈: src/main의 TODO()를 채우고, 시리즈 폴더에서 _examples/gradlew -p _실습 :00-cafe-api:test 로 확인해요.
// 직접 켜 보기: _examples/gradlew -p _실습 :00-cafe-api:run --console=plain -q
plugins {
    id("kai.jvm")
    id("kai.serialization")
    application
}

dependencies {
    implementation(platform("io.ktor:ktor-bom:3.6.3"))
    implementation("io.ktor:ktor-server-netty")
    implementation("io.ktor:ktor-server-content-negotiation")
    implementation("io.ktor:ktor-serialization-kotlinx-json")
    implementation("io.ktor:ktor-server-status-pages")
    implementation("io.ktor:ktor-server-call-id")
    implementation("io.ktor:ktor-server-call-logging")
    implementation("io.ktor:ktor-server-metrics-micrometer")
    implementation("io.micrometer:micrometer-registry-prometheus:1.18.1")
    implementation("ch.qos.logback:logback-classic:1.6.10")
    implementation("org.jetbrains.exposed:exposed-core:1.6.2")
    implementation("org.jetbrains.exposed:exposed-jdbc:1.6.2")
    implementation("com.zaxxer:HikariCP:7.1.0")
    runtimeOnly("com.h2database:h2:2.5.252")
    testImplementation("io.ktor:ktor-server-test-host")
    testImplementation(libs.kotlinx.coroutines.test)
}

application {
    mainClass = "exercise.cafe.MainKt"
}
