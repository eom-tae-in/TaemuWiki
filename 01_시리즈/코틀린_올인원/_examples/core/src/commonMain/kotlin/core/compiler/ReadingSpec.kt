// 노트: 47-05. 명세에서 읽은 규칙을 코드로 확인한다.
package core.compiler

// region order
fun orderOfIn(): List<String> = buildList {
    fun wanted(): String { add("왼쪽"); return "모카" }
    fun menu(): Set<String> { add("오른쪽"); return setOf("라테", "모카") }

    wanted() in menu()
}
// endregion

// region expansion
fun lengthOf(text: String?): Int? = text?.length

fun lengthBySpec(text: String?): Int? =
    when (val tmp = text) {
        null -> null
        else -> tmp.length
    }
// endregion
