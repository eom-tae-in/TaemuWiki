// 컴파일이 실패하는 예: 던질 수 있는 것, Result의 완전성 (노트 19-01, 19-05, 19-06)
package core.failures.errors

// region throwable
class NotAnException(val message: String)

fun throwAnything() {
    throw NotAnException("안 돼요") // ❌ 컴파일 오류(TYPE_MISMATCH)
}
// endregion

// region missing-branch
sealed interface Saved {
    data object Done : Saved

    data class Full(val limit: Int) : Saved
}

fun explain(saved: Saved): String = when (saved) { // ❌ 컴파일 오류(NO_ELSE_IN_WHEN)
    Saved.Done -> "저장했어요"
}
// endregion

// region generic-exception
class Failed<T>(val value: T) : Exception() // ❌ 컴파일 오류(GENERIC_THROWABLE_SUBCLASS)
// endregion
