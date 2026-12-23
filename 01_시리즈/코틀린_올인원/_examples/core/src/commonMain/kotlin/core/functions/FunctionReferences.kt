// 노트: 12-07_함수_참조
package core.functions

// region basic
fun isEven(number: Int): Boolean = number % 2 == 0

fun basicReference(): List<List<Int>> = listOf(
    listOf(1, 2, 3, 4).filter { isEven(it) },
    listOf(1, 2, 3, 4).filter(::isEven),
)
// endregion

// region kinds
data class Book(val title: String, val pages: Int) {
    fun isThick(limit: Int): Boolean = pages > limit
}

fun kinds(): List<Any> {
    val books = listOf(Book("코틀린", 300), Book("자바", 900))
    val make: (String, Int) -> Book = ::Book                    // 생성자
    val thick: (Book, Int) -> Boolean = Book::isThick            // 멤버. 객체를 첫 인자로 받는다
    return listOf(
        books.map(Book::title),                                  // 프로퍼티
        books.sumOf(Book::pages),
        make("고", 200),
        thick(books[1], 500),
    )
}
// endregion

// region bound
fun boundReference(): List<Any> {
    val kotlin = Book("코틀린", 300)
    val thicker: (Int) -> Boolean = kotlin::isThick              // 객체가 이미 정해졌다
    val blocked = setOf("광고", "스팸")
    return listOf(
        thicker(200),
        listOf("인사", "광고", "질문").filterNot(blocked::contains),
    )
}
// endregion

// region bound-when
class Speaker(var greeting: String) {
    fun say(name: String): String = "$greeting, $name"
}

fun boundWhen(): List<String> {
    var speaker = Speaker("안녕")
    val byReference: (String) -> String = speaker::say           // 지금의 객체를 붙잡는다
    val byLambda: (String) -> String = { speaker.say(it) }       // 부를 때 변수를 다시 읽는다
    speaker = Speaker("반가워")
    return listOf(byReference("다온"), byLambda("다온"))
}
// endregion

// region overloads
fun show(value: Int): String = "정수 $value"
fun show(value: String): String = "글자 $value"

fun overloads(): List<String> {
    val showNumber: (Int) -> String = ::show                     // 자리의 타입이 하나를 고른다
    return listOf(showNumber(3), listOf("가").map<String, String>(::show).first())
}
// endregion

// region defaults
fun tag(text: String, mark: String = "#"): String = mark + text

fun defaultArguments(): List<String> = listOf("여행", "바다").map(::tag)   // 기본 인자는 채워서 맞춰 준다
// endregion

// region property-reference
class Profile(var nickname: String)

fun propertyReference(): List<String> {
    val profile = Profile("돌")
    val nickname = profile::nickname                             // 값이 아니라 프로퍼티를 가리킨다
    val before = nickname.get()
    nickname.set("바위")
    return listOf(before, profile.nickname, nickname.name)
}
// endregion
