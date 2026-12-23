plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-library`
}

// region dependencies
dependencies {
    implementation(project(":calendar"))    // 바꿔 볼 줄: api(project(":calendar"))
    testImplementation(kotlin("test"))
}
// endregion

kotlin { jvmToolchain(21) }

tasks.test { useJUnitPlatform() }
