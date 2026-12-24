// region base
plugins {
    id("org.jetbrains.kotlin.jvm")                // 버전은 적지 않는다
}

kotlin { jvmToolchain(21) }

dependencies { testImplementation(kotlin("test")) }

tasks.withType<Test>().configureEach { useJUnitPlatform() }
// endregion
