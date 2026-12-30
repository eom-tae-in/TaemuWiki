// 실습: 고차 함수와 재귀 (노트 12-99_함수와_람다_복습, 안내 실습_12_함수와_람다)
package exercise.functions

/** 5. matches가 참인 원소의 수. 표준 라이브러리의 count와 filter를 쓰지 않는다 */
fun <T> countWhere(items: List<T>, matches: (T) -> Boolean): Int = TODO("5번 문제")

/** 6. 받은 함수를 앞에서부터 차례로 적용하는 함수 하나를 만든다. 하나도 없으면 받은 글자를 그대로 돌려준다 */
fun pipeline(vararg steps: (String) -> String): (String) -> String = TODO("6번 문제")

/** 7. text에 target이 몇 번 나오는지 센다. 반복문과 표준 함수 없이 재귀로, 20만 글자에도 멈추지 않게 한다 */
fun countChar(text: String, target: Char): Int = TODO("7번 문제")

/**
 * 8. attempt를 1부터 times까지의 번호로 부르고, null이 아닌 첫 결과를 돌려준다. 모두 실패하면 null.
 * 실패할 때마다 onFail이 있으면 그 번호로 부른다.
 */
fun <T : Any> retry(times: Int, onFail: ((Int) -> Unit)? = null, attempt: (Int) -> T?): T? = TODO("8번 문제")
