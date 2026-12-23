// 실습: 클로저 (노트 12-06_클로저, 안내 실습_12_함수와_람다)
// 규칙: 클래스를 새로 만들지 말고, 람다가 캡처한 변수로 상태를 유지해요.
package exercise.closures

/** 1. 부를 때마다 받은 값을 더해 지금까지의 합을 돌려주는 함수. 시작값은 start */
fun makeAccumulator(start: Int): (Int) -> Int = TODO("1번 문제")

/** 2. 부를 때마다 "prefix-1", "prefix-2", … 를 돌려주는 함수. 생성기마다 번호를 따로 센다 */
fun makeIdGenerator(prefix: String): () -> String = TODO("2번 문제")

/** 3. 같은 인자로 다시 부르면 f를 다시 실행하지 않고 저장해 둔 결과를 돌려주는 함수. 결과가 null이어도 저장한다 */
fun <T, R> memoize(f: (T) -> R): (T) -> R = TODO("3번 문제")

/** 4. 레이블마다 버튼 동작(람다)을 만든다. 동작은 "레이블 (n번째)"를 돌려준다. n은 1부터 */
fun makeButtons(labels: List<String>): List<() -> String> = TODO("4번 문제")
