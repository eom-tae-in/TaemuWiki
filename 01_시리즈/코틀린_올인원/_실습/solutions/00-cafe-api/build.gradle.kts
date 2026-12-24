// 정답 모듈: 같은 이름의 실습 폴더에 있는 테스트를 정답 코드로 실행해요 (kai.exercise-solution).
// 완성된 서버 켜 보기: _examples/gradlew -p _실습 :solutions:00-cafe-api:run --console=plain -q
plugins {
    id("kai.exercise-solution")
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
