// 노트: 13-99_클래스와_객체_복습
package core.classes

// region quiz-order
open class Parent(log: MutableList<String>) {
    init { log += "부모 init" }
}

class Child(log: MutableList<String>, name: String = "기본".also { log += "기본 인자" }) : Parent(log) {
    val upper = name.uppercase().also { log += "자식 프로퍼티" }
    init { log += "자식 init" }
}
// endregion

// region quiz-equality
class A1(val x: Int)
data class B1(val x: Int)
object C1

fun quizEquality(): List<Boolean> = listOf(
    A1(1) == A1(1),
    B1(1) == B1(1),
    B1(1) === B1(1),
    C1 === C1,
)
// endregion

// region quiz-dispatch
open class Base1 {
    open fun who() = "부모"
    fun call() = who()
}

class Derived1 : Base1() {
    override fun who() = "자식"
}
// endregion

// region library
@kotlin.jvm.JvmInline
value class Isbn(val value: String)

data class Title(val isbn: Isbn, val name: String)

sealed interface LoanResult {
    data class Loaned(val title: Title, val dueInDays: Int) : LoanResult
    data class AlreadyLoaned(val by: String) : LoanResult
    data object NotFound : LoanResult
}

enum class MemberGrade(val loanDays: Int) { BASIC(7), GOLD(14) }

class Library(titles: List<Title>) {
    private val titles = titles.associateBy { it.isbn }
    private val loans = mutableMapOf<Isbn, String>()

    fun loan(isbn: Isbn, member: String, grade: MemberGrade): LoanResult {
        val title = titles[isbn] ?: return LoanResult.NotFound
        loans[isbn]?.let { return LoanResult.AlreadyLoaned(it) }
        loans[isbn] = member
        return LoanResult.Loaned(title, grade.loanDays)
    }

    companion object {
        fun sample(): Library = Library(listOf(Title(Isbn("111"), "코틀린"), Title(Isbn("222"), "자바")))
    }
}

fun message(result: LoanResult): String = when (result) {
    is LoanResult.Loaned -> "${result.title.name}, ${result.dueInDays}일 동안"
    is LoanResult.AlreadyLoaned -> "${result.by} 님이 빌려 갔어요"
    LoanResult.NotFound -> "없는 책이에요"
}
// endregion
