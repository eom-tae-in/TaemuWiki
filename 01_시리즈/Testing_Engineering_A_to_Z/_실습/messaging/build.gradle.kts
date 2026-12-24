plugins {
    java
    id("org.springframework.boot") version "4.1.3"
}

repositories { mavenCentral() }
java { toolchain { languageVersion.set(JavaLanguageVersion.of(21)) } }

// 보상 코드와 표는 backend의 것을, 실행기는 unit/study-lab의 것을 함께 써요
sourceSets["main"].java { srcDir("../backend/src/main/java"); include("bike/reward/**", "message/**") }
tasks.processResources { from("../backend/src/main/resources") { include("db/migration/**") } }
sourceSets["test"].java.srcDir("../unit/study-lab/tool/src/main/java")

dependencies {
    val boot = platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES)
    implementation(boot)
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-kafka")
    implementation("org.springframework.boot:spring-boot-starter-jackson")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    runtimeOnly("org.flywaydb:flyway-mysql")
    runtimeOnly("com.mysql:mysql-connector-j")

    testImplementation(boot)
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-mysql")
    testImplementation("org.testcontainers:testcontainers-kafka")
    testImplementation("org.awaitility:awaitility")
    testImplementation("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8"; options.compilerArgs.add("-parameters") }
tasks.test { useJUnitPlatform() }

tasks.register("showPath") {
    dependsOn("testClasses")
    val path = sourceSets["test"].runtimeClasspath
    val out = layout.buildDirectory.file("show.path")
    outputs.upToDateWhen { false }
    doLast { out.get().asFile.apply { parentFile.mkdirs() }.writeText(path.files.joinToString(":")) }
}
