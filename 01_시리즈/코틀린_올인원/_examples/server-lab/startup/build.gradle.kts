// 노트: 58-20. 켜서 첫 답을 줄 때까지의 시간을 재고, JDK의 AOT 캐시로 줄인다.
plugins {
    kotlin("plugin.serialization")
    id("io.ktor.plugin")
}

application {
    mainClass = "cafe.FirstAnswerKt"
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")   // Netty
}

dependencies {
    implementation("io.ktor:ktor-server-netty")
    implementation("io.ktor:ktor-server-content-negotiation")
    implementation("io.ktor:ktor-serialization-kotlinx-json")
    runtimeOnly("org.slf4j:slf4j-nop:2.0.17")
}
