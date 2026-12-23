// 노트: 40-04_코틀린에서_자바_호출하기
package interop.errors

import interop.library.BookStore

// region nullness-rules
fun memoLength(store: BookStore): Int = store.memo().length // ❌ 컴파일 오류(UNSAFE_CALL)

fun memo(store: BookStore): String = store.memo() // ❌ 컴파일 오류(RETURN_TYPE_MISMATCH)
// endregion
