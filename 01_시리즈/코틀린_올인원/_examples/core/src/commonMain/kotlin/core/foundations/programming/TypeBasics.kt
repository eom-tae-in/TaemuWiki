// 03-02 타입 기초 — 타입이 정하는 것, 검사 시점, 서브타입
package core.foundations.programming

// region type-decides-operations
/** 같은 + 기호라도 피연산자의 타입이 무엇을 할지 정한다. */
fun plusDependsOnType(): List<Any> = listOf(
    3 + 4,          // Int + Int → 정수 덧셈: 7
    "3" + "4",      // String + String → 이어 붙이기: "34"
    "3" + 4,        // String + Int → 이어 붙이기: "34" (String의 plus는 무엇이든 받는다)
    3.0 + 4,        // Double + Int → 실수 덧셈: 7.0
)
// endregion

// region subtype
/** Any는 모든 null이 아닌 값의 상위 타입이다. 그래서 어떤 값이든 Any 자리에 넣을 수 있다. */
fun describe(value: Any): String = "값: $value"

/** Number 자리에는 Int도 Double도 들어갈 수 있다. Int와 Double은 Number의 서브타입이다. */
fun half(n: Number): Double = n.toDouble() / 2

fun subtypeExamples(): List<Any> = listOf(
    describe("코틀린"),   // String → Any 자리
    describe(42),         // Int → Any 자리
    half(3),              // Int → Number 자리
    half(2.5),            // Double → Number 자리
)
// endregion

// region runtime-check
/** 컴파일러가 아는 타입은 Any뿐이다. 실제로 무엇이 들었는지는 실행 중에 검사한다. */
fun lengthIfText(value: Any): Int =
    if (value is String) value.length   // 실행 중 타입 검사(is)
    else -1

fun forceToInt(value: Any): Int = value as Int   // 틀리면 실행 중에 ClassCastException
// endregion
