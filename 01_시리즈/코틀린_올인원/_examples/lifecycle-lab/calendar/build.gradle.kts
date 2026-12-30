// region calendar
println("② 구성: calendar")

tasks.register("compile") {
    println("② 구성: calendar의 compile을 준비")
    doLast { println("③ 실행: 달력을 컴파일") }
}
// endregion
