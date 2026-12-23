// 정답 모듈: 같은 이름의 실습 폴더에 있는 테스트를 정답 코드로 실행해요 (kai.exercise-solution).
// 완성된 관리자 써 보기: _examples/gradlew -p _실습 :solutions:00-downloader:run --console=plain -q
plugins {
    id("kai.exercise-solution")
    application
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
}

application {
    mainClass = "exercise.downloader.MainKt"
}
