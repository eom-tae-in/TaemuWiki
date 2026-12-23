// 실습 모듈: src/main의 TODO()를 채우고, 시리즈 폴더에서 _examples/gradlew -p _실습 :<모듈>:test 로 확인해요.
// 이번에는 답이 테스트 코드라서 테스트 라이브러리를 src/main에서 써요. 실제 프로젝트에서는 테스트 소스셋에만 넣어요.
plugins {
    id("kai.jvm")
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.reactor)
    implementation(libs.reactor.core)
}
