// 노트: 58-18. 어노테이션을 빌드 때 읽는 Micronaut과 함수로만 된 http4k를 나란히 둔다.
plugins {
    kotlin("kapt")
}

// Micronaut 5는 JDK 25부터 돈다.
// KSP는 Gradle과 같은 JDK에서 돌아서, Gradle이 JDK 21인 이 저장소에서는 kapt를 쓴다.
kotlin { jvmToolchain(25) }

// region micronaut
val micronaut = "5.3.3"

dependencies {
    kapt("io.micronaut:micronaut-inject-java:$micronaut")
    kapt("io.micronaut:micronaut-http-validation:$micronaut")
    implementation("io.micronaut:micronaut-http-server-netty:$micronaut")
    implementation("io.micronaut:micronaut-jackson-databind:$micronaut")
}
// endregion

dependencies {
    implementation("org.http4k:http4k-core:6.61.0.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-reactive:1.11.0")
    runtimeOnly("org.slf4j:slf4j-nop:2.0.17")

    testImplementation("io.micronaut:micronaut-http-client:$micronaut")
}
