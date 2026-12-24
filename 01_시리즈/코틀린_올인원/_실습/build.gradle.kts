// CI 집계 태스크: _examples/gradlew -p _실습 verifyExercises
// 실습 모듈의 테스트는 일부러 실패해요(TODO). 그래서 실습은 "테스트 컴파일"까지만, 정답은 "테스트 실행"까지 확인해요.

// 코틀린 플러그인은 여기서 한 번만 불러요. 모듈마다 따로 부르면 "loaded multiple times" 오류가 나요.
plugins {
    id("kai.jvm") apply false
    kotlin("plugin.compose") version "2.5.0" apply false
    id("com.google.devtools.ksp") version "2.3.16" apply false
}

val exerciseNames = rootDir.resolve("exercises").listFiles().orEmpty()
    .filter { it.resolve("src/main/kotlin").isDirectory }
    .map { it.name }
    .sorted()

tasks.register("verifyExercises") {
    group = "verification"
    description = "실습 스텁이 테스트와 함께 컴파일되고, 정답이 같은 테스트를 통과하는지 확인한다"
    dependsOn(exerciseNames.map { ":$it:compileTestKotlin" })
    dependsOn(exerciseNames.map { ":solutions:$it:test" })
}
