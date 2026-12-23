// 노트: 12-05_람다_표현식
package core.functions

// region shortening
fun shortening(): List<List<Int>> {
    val numbers = listOf(3, 8, 12)
    return listOf(
        numbers.filter({ number: Int -> number > 5 }),    // 다 적은 모양
        numbers.filter({ number -> number > 5 }),         // 타입은 자리에서 알 수 있다
        numbers.filter() { number -> number > 5 },        // 마지막 인자면 괄호 밖으로
        numbers.filter { number -> number > 5 },          // 빈 괄호는 뺀다
        numbers.filter { it > 5 },                        // 매개변수가 하나면 it
    )
}
// endregion

// region last-expression
fun lastExpression(): List<String> = listOf(70, 95).map { score ->
    val passed = score >= 80
    if (passed) "$score 합격" else "$score 불합격"        // 마지막 식이 결과다. return을 쓰지 않는다
}
// endregion

// region parameters
fun parameterShapes(): List<Any> {
    val prices = mapOf("라테" to 4_500, "모카" to 5_000)
    return listOf(
        prices.map { (menu, price) -> "$menu $price" },   // 꺼내서 받기
        prices.mapValues { (_, price) -> price / 100 },   // 안 쓰는 것은 _
        listOf("가", "나").mapIndexed { index, text -> "${index + 1}. $text" },
    )
}
// endregion

// region label-return
fun labelReturn(): List<String> = listOf("3", "x", "5").map { text ->
    val number = text.toIntOrNull() ?: return@map "숫자 아님"   // 이 람다만 끝낸다
    "두 배 ${number * 2}"
}
// endregion

// region anonymous-function
fun anonymousFunction(): List<String> = listOf("3", "x", "5").map(fun(text): String {
    val number = text.toIntOrNull() ?: return "숫자 아님"        // return이 이 함수만 끝낸다
    return "두 배 ${number * 2}"
})
// endregion

// region braces-trap
fun hello(log: MutableList<String>) { log += "안녕" }

fun helloLambda(log: MutableList<String>) = { log += "안녕" }    // 람다를 돌려줄 뿐, 실행하지 않는다

fun bracesTrap(): List<Int> {
    val log = mutableListOf<String>()
    hello(log)
    val afterFunction = log.size
    helloLambda(log)
    val afterLambda = log.size
    helloLambda(log)()
    return listOf(afterFunction, afterLambda, log.size)
}
// endregion

// region nested-it
class Team(val name: String, val members: List<String>)

fun nestedNames(teams: List<Team>): List<String> = teams.flatMap { team ->
    team.members.map { member -> "${team.name}/$member" }        // 안팎을 다른 이름으로
}
// endregion
