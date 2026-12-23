// 정답 모듈: 같은 이름의 실습 폴더에 있는 테스트를 정답 코드로 실행해요 (kai.exercise-solution).
plugins {
    id("kai.exercise-solution")
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.reactor)
    implementation(libs.reactor.core)
}
