// 벤치마크 모듈 설정 (40-08). JMH가 벤치마크 클래스를 상속할 수 있게 all-open 플러그인도 함께 켠다.
plugins {
    id("kai.jvm")
    id("org.jetbrains.kotlin.plugin.allopen")
    id("org.jetbrains.kotlinx.benchmark")
}
