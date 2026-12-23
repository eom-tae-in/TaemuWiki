// 노트: 16-01_확장_함수, 16-02_확장_프로퍼티, 16-04_nullable_수신_객체와_제네릭_확장
package core.extensions.errors

// region extension-rules
class Account(private val balance: Int)

fun Account.peek(): Int = balance // ❌ 컴파일 오류(INVISIBLE_REFERENCE)
// endregion

// region property-rules
val String.vowels: Int = 3 // ❌ 컴파일 오류(EXTENSION_PROPERTY_WITH_BACKING_FIELD)

val String.cached by lazy { 3 }

val String.stored: Int
    get() = field // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
// endregion

// region receiver-rules
fun String.initial(): Char = first()

fun initialOf(name: String?): Char = name.initial() // ❌ 컴파일 오류(UNSAFE_CALL)

class Money(val won: Int)

fun Money.Companion.zero(): Int = 0 // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)

fun List<Int>.total(): Int = sum()

val wrong = listOf("가").total() // ❌ 컴파일 오류(UNRESOLVED_REFERENCE_WRONG_RECEIVER)
// endregion
