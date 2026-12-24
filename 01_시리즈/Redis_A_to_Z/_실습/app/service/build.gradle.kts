// 12부에서 완성한 공공자전거 서비스예요. 지도 조회, 대여 승인, 보상 정산이 한 프로그램에 있어요.
//   켜기: README.md를 따라요.   시험: ../../gradlew test (도커가 필요해요)
plugins {
    java
    kotlin("jvm") version "2.3.21"
    kotlin("plugin.spring") version "2.3.21"
    id("org.springframework.boot") version "4.1.3"
}

repositories { mavenCentral() }
kotlin { jvmToolchain(21) }

dependencies {
    val boot = platform("org.springframework.boot:spring-boot-dependencies:4.1.3")
    implementation(boot); testImplementation(boot)
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-redis")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-jackson")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("com.github.ben-manes.caffeine:caffeine")
    implementation("com.mysql:mysql-connector-j")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.testcontainers:testcontainers-mysql")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

sourceSets["main"].resources.srcDir("../../standalone/scripts")                 // guard.lua는 CLI 실습과 같은 파일이에요
tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8"; options.compilerArgs.add("-parameters") }
tasks.test { useJUnitPlatform(); testLogging { events("passed", "failed"); showStackTraces = true } }

tasks.register("classpath") {                         // run 스크립트가 읽는 실행 경로
    dependsOn("classes")
    val path = sourceSets["main"].runtimeClasspath
    val out = layout.buildDirectory.file("run.path")
    outputs.upToDateWhen { false }
    doLast { out.get().asFile.apply { parentFile.mkdirs() }.writeText(path.files.joinToString(":")) }
}
