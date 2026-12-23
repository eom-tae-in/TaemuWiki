// 노트: 15-02_제네릭_클래스와_함수
package core.generics.errors

// region generic-basics-rules
class Song(val title: String)

class Ranking<T : Comparable<T>>(val items: List<T>)

class Required<T : Any>(val value: T)

fun <T> lengthOf(value: T): Int = value.length // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)

fun show(songs: Ranking<Song>) = println(songs) // ❌ 컴파일 오류(UPPER_BOUND_VIOLATED)

fun show(text: Required<String?>) = println(text) // ❌ 컴파일 오류(UPPER_BOUND_VIOLATED)

val nothing = mutableListOf() // ❌ 컴파일 오류(CANNOT_INFER_PARAMETER_TYPE)
// endregion
