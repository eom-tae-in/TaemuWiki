// 구독, Streams 소비자, 지급 원장, 대사를 Lettuce와 JDBC로 만들어요. 버전은 스프링 부트 4.1.3이 고른 것을 따라가요.
plugins { java }

repositories { mavenCentral() }
java { toolchain { languageVersion.set(JavaLanguageVersion.of(21)) } }

dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.3"))
    implementation("io.lettuce:lettuce-core")
    implementation("com.zaxxer:HikariCP")
    implementation("com.mysql:mysql-connector-j")
    runtimeOnly("org.slf4j:slf4j-nop")
}

sourceSets["main"].java.srcDir("../app/shared/java")      // Lab과 Db는 다른 실습과 함께 써요
tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }

tasks.register("classpath") {                         // run 스크립트가 읽는 실행 경로
    dependsOn("classes")
    val path = sourceSets["main"].runtimeClasspath
    val out = layout.buildDirectory.file("run.path")
    outputs.upToDateWhen { false }
    doLast { out.get().asFile.apply { parentFile.mkdirs() }.writeText(path.files.joinToString(":")) }
}
