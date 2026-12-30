// 실습: 확장과 수신 객체 (노트 16-99_확장과_수신_객체_복습, 안내 실습_16_확장과_수신_객체)
package exercise.extensions

/** 1. 골뱅이 앞을 첫 글자만 남기고 별 세 개로 가린다. "daon@example.com" → "d***@example.com". 골뱅이가 없거나 맨 앞에 있으면 그대로 */
fun String.hideEmail(): String = TODO("1번 문제")

class Clock(var hour: Int, var minute: Int)

/** 2. 0시부터 센 분. 넣으면 hour와 minute이 바뀐다. 하루(1440분)를 넘거나 음수이면 하루 안으로 돌린다 */
var Clock.minutesOfDay: Int
    get() = TODO("2번 문제")
    set(value) = TODO("2번 문제")

open class Shape
class Square : Shape()
class Circle : Shape()

fun Shape.kind(): String = "도형"
fun Square.kind(): String = "정사각형"
fun Circle.kind(): String = "원"

/** 3. 실제 모양의 이름이 나와야 하는데 전부 "도형"이 나온다. 이 함수는 그대로 두고 위의 선언을 고친다 */
fun kinds(shapes: List<Shape>): List<String> = shapes.map { it.kind() }

/** 4. 끝에서 둘째 원소. 목록이 null이거나 원소가 둘보다 적으면 null */
fun <T> List<T>?.secondToLastOrNull(): T? = TODO("4번 문제")

/** 5. 영수증 만들기. item은 줄을 더하고 discount는 할인을 쌓는다 */
class Invoice {
    fun item(name: String, price: Int): Unit = TODO("5번 문제")
    fun discount(amount: Int): Unit = TODO("5번 문제")

    /** "이름 가격" 줄들과 마지막 줄 "합계 금액". 합계는 0보다 작아지지 않는다 */
    override fun toString(): String = TODO("5번 문제")
}

fun invoice(block: Invoice.() -> Unit): Invoice = TODO("5번 문제")

class Member(val name: String) {
    var level: Int = 0
    var greeting: String = ""
}

/** 6. 이름의 앞뒤 빈칸을 지우고, 남은 것이 없거나 null이면 null. 아니면 레벨 1과 "이름님 환영해요"를 넣은 회원을 돌려주고, log에 "가입 이름"을 남긴다 */
fun register(name: String?, log: MutableList<String>): Member? = TODO("6번 문제")

interface Words {
    fun hello(): String
    fun bye(): String
}

/** 7. 문맥의 말로 "인사, 이름"을 만든다 */
context(words: Words)
fun greet(name: String): String = TODO("7번 문제")

/** 7. "인사, 이름"과 "작별, 이름"을 순서대로. 인사는 greet을 부른다 */
context(words: Words)
fun visit(name: String): List<String> = TODO("7번 문제")

/** 7. 말마다 visit을 불러 한 목록으로 잇는다 */
fun visitAll(languages: List<Words>, name: String): List<String> = TODO("7번 문제")
