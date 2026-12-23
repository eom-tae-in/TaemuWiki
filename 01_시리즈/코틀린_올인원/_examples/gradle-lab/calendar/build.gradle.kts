import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-library`
}

// region dependencies
dependencies {
    api(libs.kotlinx.datetime)          // 공개 함수의 인자와 결과에 LocalDate가 보인다
    implementation(libs.slf4j.api)      // 함수 안에서만 쓴다
    testImplementation(kotlin("test"))
}
// endregion

// region kotlin
kotlin {
    jvmToolchain(21)
    explicitApi()                                   // public에 이름표를 강제한다
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17                // 만드는 바이트코드의 버전
        allWarningsAsErrors = true
        optIn.add("kotlin.time.ExperimentalTime")
    }
}

java { targetCompatibility = JavaVersion.VERSION_17 }
// endregion

tasks.test { useJUnitPlatform() }
