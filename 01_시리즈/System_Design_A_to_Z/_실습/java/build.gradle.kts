// 스프링 없이 돌리는 실험이에요. 버전은 스프링 부트 4.1.3이 고른 것을 따라가요.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    java
    kotlin("jvm") version "2.3.21"
}

repositories { mavenCentral() }
java { toolchain { languageVersion.set(JavaLanguageVersion.of(21)) } }
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_21) } }

dependencies {
    implementation("io.micrometer:micrometer-registry-prometheus:1.17.3")
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.3"))
    implementation("org.postgresql:postgresql")
    implementation("com.zaxxer:HikariCP")
    implementation("io.lettuce:lettuce-core")
    implementation("org.apache.kafka:kafka-clients")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core")
    implementation("io.grpc:grpc-netty-shaded:1.86.0"); implementation("io.grpc:grpc-stub:1.86.0")
    implementation("org.apache.httpcomponents.client5:httpclient5")
    implementation("io.github.resilience4j:resilience4j-circuitbreaker:2.4.0")
    implementation("software.amazon.awssdk:s3:2.61.6") { exclude(module = "netty-nio-client"); exclude(module = "apache-client") }
    implementation("software.amazon.awssdk:url-connection-client:2.61.6")
    runtimeOnly("org.slf4j:slf4j-nop")
}

tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }

// ../run이 읽을 실행 경로를 build/run.path에 적어요
tasks.register("classpath") {
    dependsOn("classes")
    val path = sourceSets["main"].runtimeClasspath
    val out = layout.buildDirectory.file("run.path")
    inputs.files(path); outputs.file(out)
    doLast { out.get().asFile.writeText(path.asPath) }
}
