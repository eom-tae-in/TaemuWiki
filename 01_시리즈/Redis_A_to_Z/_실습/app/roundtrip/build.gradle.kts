plugins {
    application
}

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.3"))
    implementation("org.springframework.data:spring-data-redis")
    implementation("io.lettuce:lettuce-core")
}

application {
    mainClass.set("RedisRoundTrip")
}
