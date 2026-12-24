// 실습 모듈: src/main의 TODO()를 채우고, 시리즈 폴더에서 _examples/gradlew -p _실습 :<모듈>:test 로 확인해요.
plugins {
    id("kai.jvm")
    id("kai.serialization")   // 한 모듈짜리 프로젝트에서는 kotlin("plugin.serialization")
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
}
