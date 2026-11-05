// 노트: [[12-06_클로저]] (01_시리즈/코틀린_올인원/12_함수와_람다/)
//       12-10_람다와_클로저의_JVM_컴파일(심화)
// 이 파일은 :platform-jvm에서 -Xlambdas=class로도 컴파일되어 바이트코드를 비교한다.
package core.functions

// region counter
fun makeCounter(): () -> Int {
    var count = 0                // makeCounter의 지역 변수
    return {                     // 이 람다가 count를 캡처한다
        count += 1
        count
    }
}
// endregion

// region counter-usage
fun counterDemo(): List<Int> {
    val first = makeCounter()
    val second = makeCounter()
    return listOf(
        first(),    // 1
        first(),    // 2
        second(),   // 1  ← makeCounter를 부를 때마다 새 count
    )
}
// endregion

// region sees-later-changes
fun captureSeesLaterChanges(): List<String> {
    val log = mutableListOf<String>()
    var name = "코틀린"
    val greet = { log += "안녕, $name" }   // name의 "값"이 아니라 "변수"를 캡처
    greet()                                 // 안녕, 코틀린
    name = "자바"
    greet()                                 // 안녕, 자바
    return log
}
// endregion

// region modify-outer
fun sumOfPositives(numbers: List<Int>): Int {
    var sum = 0
    numbers.filter { it > 0 }.forEach { sum += it }   // 람다 안에서 바깥 var를 바꾼다
    return sum
}
// endregion

// region for-loop
fun forLoopCaptures(): List<Int> {
    val actions = mutableListOf<() -> Int>()
    for (i in 0..2) {
        actions += { i }          // 반복마다 새로 생기는 val i를 캡처
    }
    return actions.map { it() }   // [0, 1, 2]
}
// endregion

// region while-loop
fun whileLoopCaptures(): List<Int> {
    val actions = mutableListOf<() -> Int>()
    var i = 0
    while (i <= 2) {
        actions += { i }          // 세 람다가 모두 같은 var i를 캡처
        i++
    }
    return actions.map { it() }   // [3, 3, 3]
}
// endregion

// region val-capture
fun makeGreeter(greeting: String): (String) -> String {
    val prefix = "$greeting, "    // val: 바뀌지 않는 값을 캡처
    return { name -> prefix + name }
}
// endregion

// region no-capture
fun makeAnswer(): () -> Int = { 42 }   // 아무것도 캡처하지 않는 람다
// endregion
