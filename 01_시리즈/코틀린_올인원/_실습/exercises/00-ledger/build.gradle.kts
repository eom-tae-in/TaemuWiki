// 실습 모듈: src/main의 TODO()를 채우고, 시리즈 폴더에서 _examples/gradlew -p _실습 :00-ledger:test 로 확인해요.
// 직접 써 보기: _examples/gradlew -p _실습 :00-ledger:run --console=plain -q
plugins {
    id("kai.jvm")
    application
}

application {
    mainClass = "exercise.ledger.MainKt"
}

tasks.named<JavaExec>("run") {
    standardInput = System.`in`
}
