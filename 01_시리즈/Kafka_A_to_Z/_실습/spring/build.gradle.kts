plugins {
    java
    kotlin("jvm") version "2.3.21"
    kotlin("plugin.spring") version "2.3.21"          // 스프링이 감쌀 수 있게 코틀린 클래스를 열어 줘요(open)
    id("com.google.protobuf") version "0.10.1"        // .proto 파일에서 자바 클래스를 만들어요
}

repositories { mavenCentral() }

java { toolchain { languageVersion.set(JavaLanguageVersion.of(21)) } }
kotlin { jvmToolchain(21) }

dependencies {
    // 버전은 Boot의 목록(BOM) 하나로 맞춰요. Kafka 4.2.2와 Spring Kafka 4.1.3이 여기서 정해져요
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.3"))
    implementation("org.springframework.boot:spring-boot-starter-kafka")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-reactor")      // suspend 리스너에 필요해요
    implementation("org.apache.kafka:kafka-streams")
    implementation("org.postgresql:postgresql")
    implementation("org.xerial:sqlite-jdbc:3.53.4.0")                       // lab.Ledger가 써요
    implementation("io.micrometer:micrometer-core")                         // 앱의 지표를 모으는 도구(44장)
    implementation("com.fasterxml.jackson.core:jackson-databind")
    implementation("tools.jackson.core:jackson-databind")                   // Spring Kafka 4의 JSON 변환기는 Jackson 3을 써요
    implementation("org.apache.avro:avro:1.12.2")
    implementation("com.google.protobuf:protobuf-java:4.37.1")

    testImplementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.3"))
    testImplementation("org.springframework.boot:spring-boot-starter-kafka-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-kafka")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.apache.kafka:kafka-streams-test-utils")
    testImplementation("org.junit.platform:junit-platform-launcher")
}

// 앞 장의 실습 도구(lab.Lab, lab.Pg, lab.Rewards)를 그대로 함께 써요
sourceSets["main"].java { srcDir("../java/src/main/java"); include("lab/**", "ch28/**", "ch29/**", "ch30/**", "ch31/**", "ch32/**", "ch33/**", "ch34/**", "ch35/**", "ch43/StopInBatch.java", "ch46/StoppedQuietly.java", "moduta/**"); exclude("lab/Flow.java") }

protobuf { protoc { artifact = "com.google.protobuf:protoc:4.37.1" } }

tasks.withType<JavaCompile> { options.encoding = "UTF-8"; options.compilerArgs.addAll(listOf("-parameters", "-Xlint:-options")) }
tasks.test {
    useJUnitPlatform()
    testLogging { events("passed", "failed") }
    environment("TESTCONTAINERS_RYUK_DISABLED", System.getenv("TESTCONTAINERS_RYUK_DISABLED") ?: "true")
}

// ./run이 읽을 실행 경로를 build/run.path에 적어요
tasks.register("classpath") {
    dependsOn("classes")
    val path = sourceSets["main"].runtimeClasspath
    val out = layout.buildDirectory.file("run.path")
    inputs.files(path); outputs.file(out)
    doLast { out.get().asFile.writeText(path.asPath) }
}
tasks.register("testClasspath") {                    // 테스트까지 넣은 경로는 build/test.path에
    dependsOn("testClasses")
    val path = sourceSets["test"].runtimeClasspath
    val out = layout.buildDirectory.file("test.path")
    inputs.files(path); outputs.file(out)
    doLast { out.get().asFile.writeText(path.asPath) }
}
