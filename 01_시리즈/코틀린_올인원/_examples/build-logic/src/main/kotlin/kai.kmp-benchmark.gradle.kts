// 같은 벤치마크를 여러 플랫폼에서 재는 모듈 설정 (38-05). 대상은 모듈의 build.gradle.kts에서 고른다.
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.allopen")
    id("org.jetbrains.kotlinx.benchmark")
}

kotlin {
    jvmToolchain(21)
}
