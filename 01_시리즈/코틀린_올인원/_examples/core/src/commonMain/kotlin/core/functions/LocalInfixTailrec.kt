// 노트: 12-03_지역_함수·infix·tailrec
package core.functions

// region local
fun checkSignUp(name: String, email: String): List<String> {
    val problems = mutableListOf<String>()

    fun check(ok: Boolean, message: String) {        // checkSignUp 안에서만 보인다
        if (!ok) problems += message                 // 바깥의 problems를 쓴다
    }

    check(name.isNotBlank(), "이름이 비었어요")
    check(name.length <= 10, "이름이 너무 길어요")
    check("@" in email, "이메일 모양이 아니에요")
    return problems
}
// endregion

// region local-recursion
class Folder(val name: String, val files: Int, val children: List<Folder> = emptyList())

fun countFiles(root: Folder): Int {
    var total = 0

    fun visit(folder: Folder) {
        total += folder.files
        for (child in folder.children) visit(child)
    }

    visit(root)
    return total
}
// endregion

// region infix
class Schedule {
    val entries = mutableListOf<String>()

    infix fun add(entry: String): Schedule {
        entries += entry
        return this
    }
}

infix fun Int.percentOf(total: Int): Int = total * this / 100

fun infixCalls(): List<Any> = listOf(
    10 percentOf 25_000,                              // 10.percentOf(25_000)과 같다
    (Schedule() add "회의" add "점심").entries,
    "언어" to "코틀린",                                // to도 infix 함수다
)
// endregion

// region infix-precedence
fun infixPrecedence(): List<Any> = listOf(
    1 shl 2 + 3,                                      // 1 shl (2 + 3)
    (1 shl 2) + 3,
    10 percentOf 100 + 100,                           // 10 percentOf (100 + 100)
    0 until 2 * 2,                                    // 0 until (2 * 2)
)
// endregion

// region recursion
fun sumTo(n: Int): Long = if (n == 0) 0 else n + sumTo(n - 1)          // 돌아와서 더할 일이 남는다

tailrec fun sumToTail(n: Int, soFar: Long = 0): Long =
    if (n == 0) soFar else sumToTail(n - 1, soFar + n)                 // 부르고 나면 할 일이 없다
// endregion

// region as-loop
fun sumToLoop(n: Int): Long {
    var soFar = 0L
    var rest = n
    while (rest != 0) {
        soFar += rest
        rest -= 1
    }
    return soFar
}
// endregion
