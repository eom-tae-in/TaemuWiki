// 노트: 10-08_명세로_보는_타입_시스템(심화)
package interop.errors

import interop.compiled.LooseMember

interface Named { val name: String }
interface Priced { val price: Int }

// region ask-flexible
fun fromJava(member: LooseMember) {
    val type: Nothing = member.name() // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
}
// endregion

// region ask-intersection
fun both(item: Any) {
    if (item is Named && item is Priced) {
        val type: Nothing = item // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    }
}
// endregion

// region ask-definitely
fun <T> notNull(value: T) {
    val type: Nothing = value!! // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
}
// endregion

// region ask-literal
fun literals(small: Byte) {
    val one: Nothing = listOf(1, 2) // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    val two: Nothing = listOf(1, 2L) // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    val three: Nothing = listOf(1, small) // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
}
// endregion

// region literal-limits
fun limits(count: Int, total: Long) {
    val copied: Long = count // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    val big: Byte = 300 // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    println(total == 1) // ❌ 컴파일 오류(EQUALITY_NOT_APPLICABLE)
}
// endregion
