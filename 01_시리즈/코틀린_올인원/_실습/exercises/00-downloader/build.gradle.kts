// 실습 모듈: src/main의 TODO()를 채우고, 시리즈 폴더에서 _examples/gradlew -p _실습 :00-downloader:test 로 확인해요.
// 직접 써 보기: _examples/gradlew -p _실습 :00-downloader:run --console=plain -q
plugins {
    id("kai.jvm")
    application
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
}

application {
    mainClass = "exercise.downloader.MainKt"
}
