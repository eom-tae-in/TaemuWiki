// 정답 모듈 설정: 테스트를 복사하지 않고, 같은 이름의 실습 폴더(_실습/exercises/<이름>/src/test)를 그대로 쓴다.
// 그래서 실습 테스트를 고치면 정답 검증도 함께 바뀐다.
plugins {
    id("kai.jvm")
}

kotlin {
    sourceSets.named("test") {
        kotlin.srcDir(rootDir.resolve("exercises/${project.name}/src/test/kotlin"))
    }
}
