// region plugins
plugins {
    kotlin("plugin.spring")   // 스프링이 상속할 클래스를 연다
    kotlin("plugin.jpa")      // 엔티티를 열고 빈 생성자를 만든다
    id("org.springframework.boot")
    id("io.spring.dependency-management")
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("tools.jackson.module:jackson-module-kotlin")
    runtimeOnly("com.h2database:h2")
}
// endregion

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webclient")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-reactor")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-slf4j")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("com.ninja-squad:springmockk:5.0.1")
    testImplementation("io.mockk:mockk:1.14.13")
    testImplementation("io.micrometer:context-propagation")
}

// region compiler
kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-Xjsr305=strict",               // 스프링 밖의 옛 null 표시도 엄격하게
            "-Xemit-jvm-type-annotations",   // List<@NotBlank String>의 표시를 남긴다
        )
    }
}
// endregion

// 노트: 58-20. ../gradlew -p . :spring:processAot -Paot 로 스프링이 미리 만든 코드를 본다.
if (providers.gradleProperty("aot").isPresent) {
    apply(plugin = "org.springframework.boot.aot")
}
