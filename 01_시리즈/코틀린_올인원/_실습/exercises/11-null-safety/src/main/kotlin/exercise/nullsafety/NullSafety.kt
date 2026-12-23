// 실습: null 안전성 (노트 11-01~11-08, 안내 실습_11_null_안전성)
// 규칙: `!!`와 `as`를 쓰지 않습니다. 스마트 캐스트, `?.`, `?:`, 조기 반환만으로 풀어 보세요.
package exercise.nullsafety

/** 1. 이름의 첫 글자를 대문자로 돌려준다. null이거나 공백뿐이면 "?" */
fun initial(name: String?): String = TODO("1번 문제")

class Circle(val radius: Double)
class Rect(val width: Double, val height: Double)

/** 2. 원과 사각형의 넓이. 그 밖의 값이면 null (원 넓이는 kotlin.math.PI 사용) */
fun area(shape: Any?): Double? = TODO("2번 문제")

class Coupon(val percent: Int)
class Cart(var coupon: Coupon?, val total: Int)

/** 3. 쿠폰이 있으면 할인한 금액(소수점 아래 버림), 없으면 그대로. cart.coupon은 var 프로퍼티라는 점에 주의 */
fun payable(cart: Cart): Int = TODO("3번 문제")

/** 4. 포트 번호 문자열을 정수로. null·공백·숫자가 아님·1..65535 밖이면 null */
fun parsePort(text: String?): Int? = TODO("4번 문제")

/** 5. 숫자로 읽히는 것만 모은 평균. null, 빈칸, 숫자가 아닌 글자는 뺀다. 남는 것이 없으면 null */
fun averageScore(texts: List<String?>?): Double? = TODO("5번 문제")

class SignUpForm(val name: String?, val email: String?)

sealed interface SignUpResult {
    data class Ok(val name: String, val email: String) : SignUpResult
    data class Missing(val fields: List<String>) : SignUpResult
}

/** 6. 앞뒤 공백을 지운 이름과 이메일이 모두 있으면 Ok. 비어 있는 칸은 "이름", "이메일" 순서로 Missing에 담는다 */
fun signUp(form: SignUpForm): SignUpResult = TODO("6번 문제")
