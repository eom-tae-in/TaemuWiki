// region app
println("② 구성: app")

val compile = tasks.register("compile") {
    dependsOn(":calendar:compile")
    println("② 구성: app의 compile을 준비")
    doLast { println("③ 실행: 앱을 컴파일") }
}

tasks.register("pack") {
    dependsOn(compile)
    doLast { println("③ 실행: 앱을 묶기") }
}

tasks.register("report") {
    println("② 구성: app의 report를 준비")
    doLast { println("③ 실행: 보고서 쓰기") }
}
// endregion

// 노트: 46-06. badInfo는 --configuration-cache로 실행하면 멈춘다
// region project-at-execution
tasks.register("badInfo") {
    doLast { println("이름=" + project.name) }        // 실행할 때 project를 찾는다
}

tasks.register("goodInfo") {
    val moduleName = project.name                      // 구성할 때 값만 꺼내 둔다
    doLast { println("이름=$moduleName") }
}
// endregion
