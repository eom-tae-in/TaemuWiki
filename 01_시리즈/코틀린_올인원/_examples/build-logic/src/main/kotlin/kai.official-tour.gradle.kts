// DataFrame과 kotlinx.rpc 맛보기용 설정 (38-06). 둘 다 컴파일러 플러그인이 있어서 코틀린 버전에 맞춰야 한다.
plugins {
    id("kai.jvm")
    id("kai.serialization")
    id("org.jetbrains.kotlin.plugin.dataframe")
    id("org.jetbrains.kotlinx.rpc.plugin")
}
