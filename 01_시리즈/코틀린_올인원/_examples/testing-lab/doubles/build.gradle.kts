dependencies {
    testImplementation(kotlin("test"))
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    // region mockk
    testImplementation("io.mockk:mockk:1.14.13")
    // endregion
}

tasks.test {
    useJUnitPlatform()
    // region agent
    jvmArgs("-XX:+EnableDynamicAgentLoading") // MockK이 실행 중에 클래스를 바꾸도록 허락한다
    // endregion
}
