// 컨벤션 플러그인: 예제·실습 모듈이 같은 설정을 쓰도록 한 곳에 모은다.
plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.kotlin.allopen.plugin)
    implementation(libs.kotlin.serialization.plugin)
    implementation(libs.kotlinx.benchmark.plugin)
    implementation(libs.atomicfu.plugin)
    implementation(libs.kotlin.dataframe.plugin)
    implementation(libs.kotlinx.rpc.plugin)
}
