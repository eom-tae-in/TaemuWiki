// CI 집계 태스크: _examples/gradlew -p _실습 verifyExercises
// 실습 모듈의 테스트는 일부러 실패해요(TODO). 그래서 실습은 "테스트 컴파일"까지만, 정답은 "테스트 실행"까지 확인해요.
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
