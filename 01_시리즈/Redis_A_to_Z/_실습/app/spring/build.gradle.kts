// 8부의 스프링 실험이에요. 자바와 코틀린을 함께 써요. 버전은 스프링 부트 4.1.3이 골라요.
plugins {
    java
    kotlin("jvm") version "2.3.21"
    kotlin("plugin.spring") version "2.3.21"
}

repositories { mavenCentral() }
kotlin { jvmToolchain(21) }

dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.3"))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-redis")
    implementation("org.springframework.boot:spring-boot-starter-cache")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-jackson")
    implementation("com.github.ben-manes.caffeine:caffeine")
    implementation("com.mysql:mysql-connector-j")
    implementation("org.apache.commons:commons-pool2")
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation("io.projectreactor.kotlin:reactor-kotlin-extensions")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-reactor")
}

sourceSets["main"].java.srcDirs("../shared/java", "../service/src/main/java")   // Lab과 Db, 그리고 진짜 서비스 코드
kotlin.sourceSets["main"].kotlin.srcDir("../service/src/main/kotlin")
sourceSets["main"].resources.srcDir("../../standalone/scripts")                 // guard.lua
tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8"; options.compilerArgs.add("-parameters") }

tasks.register("classpath") {                         // run 스크립트가 읽는 실행 경로
    dependsOn("classes")
    val path = sourceSets["main"].runtimeClasspath
    val out = layout.buildDirectory.file("run.path")
    outputs.upToDateWhen { false }
    doLast { out.get().asFile.apply { parentFile.mkdirs() }.writeText(path.files.joinToString(":")) }
}
