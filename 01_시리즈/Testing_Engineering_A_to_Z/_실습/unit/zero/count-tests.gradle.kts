// #region guard
// 결과 파일에 적힌 사례를 세요. 10건보다 적으면 초록색으로 끝내지 않아요.
val countTests = tasks.register("countTests") {
    dependsOn("test")
    val results = fileTree(layout.buildDirectory.dir("test-results/test"))
    doLast {
        val cases = results.matching { include("*.xml") }
            .sumOf { Regex("<testcase ").findAll(it.readText()).count() }
        check(cases >= 10) { "테스트 사례가 ${cases}건뿐이에요. 10건이어야 해요" }
    }
}
tasks.named("check") { dependsOn(countTests) }
// #endregion
