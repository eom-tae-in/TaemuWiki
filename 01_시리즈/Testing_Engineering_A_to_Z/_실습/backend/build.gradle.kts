plugins {
    java
    kotlin("jvm") version "2.3.21"                    // 테스트 하나를 Kotlin으로도 써 봐요
    kotlin("plugin.spring") version "2.3.21"
    id("org.springframework.boot") version "4.1.3"
}

kotlin { jvmToolchain(21) }
repositories { mavenCentral() }

dependencies {
    // 버전은 스프링 부트가 정한 묶음(BOM)을 따라가요
    val boot = platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES)
    implementation(boot)
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("io.lettuce:lettuce-core")          // 31장의 Redis 캐시
    runtimeOnly("org.flywaydb:flyway-mysql")
    runtimeOnly("com.mysql:mysql-connector-j")

    testImplementation(boot)
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-flyway-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-mysql")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testRuntimeOnly("org.flywaydb:flyway-database-postgresql")
    testRuntimeOnly("org.postgresql:postgresql")
    testRuntimeOnly("com.h2database:h2")
    testImplementation("org.junit.platform:junit-platform-launcher")
    testImplementation("org.mockito.kotlin:mockito-kotlin:6.4.0")
    testImplementation("tools.jackson.module:jackson-module-kotlin")
    testImplementation("com.fasterxml.jackson.module:jackson-module-kotlin")      // 옛 기본값과 견주려고 Jackson 2도 둬요
    testImplementation("au.com.dius.pact.provider:junit5:4.7.7")      // 소비자의 계약을 이 API로 검증해요
}

// 결과를 짧게 보여주는 실행기는 unit/study-lab의 것을 함께 써요
sourceSets["test"].java.srcDir("../unit/study-lab/tool/src/main/java")

tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8"; options.compilerArgs.add("-parameters") }
tasks.test { useJUnitPlatform() }

tasks.register("showPath") {
    dependsOn("testClasses")
    val path = sourceSets["test"].runtimeClasspath
    val out = layout.buildDirectory.file("show.path")
    outputs.upToDateWhen { false }
    doLast { out.get().asFile.apply { parentFile.mkdirs() }.writeText(path.files.joinToString(":")) }
}
