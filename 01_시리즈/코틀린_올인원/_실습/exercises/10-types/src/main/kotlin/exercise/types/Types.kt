package exercise.types

/** 1. null은 "없음", 정수는 "정수 7", 빈 글자는 "빈 글자", 글자는 "글자 3자", 목록은 "목록 2개", 나머지는 "모름" */
fun describe(value: Any?): String = TODO("1번 문제")

/** 2. 두 수의 가운데(0 쪽으로 버림). low <= high. 어떤 Int를 넣어도 넘치지 않는다 */
fun midpoint(low: Int, high: Int): Int = TODO("2번 문제")

/** 3. 두 실수의 차이가 tolerance 이하면 참. 같은 무한대끼리는 참, NaN은 무엇과도 거짓 */
fun nearlyEqual(a: Double, b: Double, tolerance: Double): Boolean = TODO("3번 문제")

/** 4. 하이픈을 뺀 글자가 같으면 같은 책 번호다. "89-01"과 "8901"은 같다 */
class BookNumber(val text: String) {
    override fun equals(other: Any?): Boolean = TODO("4번 문제")
    override fun hashCode(): Int = TODO("4번 문제")
}

/** 5. "port"의 값이 정수이거나 정수로 읽히는 글자면 돌려준다. 아니거나 1..65535 밖이면 configError를 부른다 */
fun readPort(settings: Map<String, Any?>): Int = TODO("5번 문제")

/** 5번에서 쓰는 함수. 반환 타입도 알맞게 고친다 */
fun configError(message: String): Unit = throw IllegalArgumentException(message)
