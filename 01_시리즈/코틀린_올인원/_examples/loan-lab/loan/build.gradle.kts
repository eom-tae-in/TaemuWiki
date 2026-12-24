// region pure
plugins { `java-test-fixtures` }                 // 가짜 저장소를 다른 모듈의 테스트와 나눠 쓴다

val checkPure = tasks.register("checkPure") {
    val names = configurations.runtimeClasspath.map { classpath -> classpath.map { it.name } }
    doLast {
        val strangers = names.get().filterNot { it.startsWith("kotlin-stdlib") || it.startsWith("annotations") }
        check(strangers.isEmpty()) { "loan 모듈에 바깥 기술이 들어왔어요: $strangers" }
    }
}
tasks.check { dependsOn(checkPure) }
// endregion
