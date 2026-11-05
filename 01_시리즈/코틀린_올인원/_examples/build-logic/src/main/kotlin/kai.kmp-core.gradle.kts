// 언어 보장 예제용 멀티플랫폼 설정.
// commonTest의 테스트는 아래 모든 타깃에서 실행됩니다. "언어가 보장하는 동작"은 여기서 검증합니다.
// macosArm64는 macOS 호스트에서만 빌드됩니다(Linux CI에서는 자동으로 건너뜀, 야간 macOS 작업에서 실행).

plugins {
    id("org.jetbrains.kotlin.multiplatform")
}

kotlin {
    jvmToolchain(21)

    jvm()
    js {
        nodejs()
    }
    wasmJs {
        nodejs()
    }
    linuxX64()
    macosArm64()

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
