plugins { java }

repositories { mavenCentral() }

java { toolchain { languageVersion.set(JavaLanguageVersion.of(21)) } }

dependencies {
    implementation("org.apache.kafka:kafka-clients:4.2.2")
    implementation("org.apache.kafka:kafka-streams:4.2.2")
    implementation("org.apache.kafka:kafka-streams-test-utils:4.2.2")
    implementation("org.xerial:sqlite-jdbc:3.53.4.0")
    implementation("org.postgresql:postgresql:42.7.15")
    implementation("com.zaxxer:HikariCP:7.0.2") { exclude(group = "org.slf4j") }     // DB 연결을 모아 두고 빌려주는 풀. 로그 도구는 Kafka 것을 써요
    implementation("io.lettuce:lettuce-core:7.5.2.RELEASE")                        // 51장에서 Redis Streams와 견줄 때만 써요
    runtimeOnly("org.slf4j:slf4j-simple:1.7.36")
}

tasks.withType<JavaCompile> { options.encoding = "UTF-8"; options.compilerArgs.add("-Xlint:-options") }

// ../run이 읽을 실행 경로를 build/run.path에 적어요
tasks.register("classpath") {
    dependsOn("classes")
    val path = sourceSets["main"].runtimeClasspath
    val out = layout.buildDirectory.file("run.path")
    inputs.files(path); outputs.file(out)
    doLast { out.get().asFile.writeText(path.asPath) }
}
