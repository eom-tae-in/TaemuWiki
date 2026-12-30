// 노트: 23-07_명시적_컨텍스트_인자
// 컴파일 옵션: -Xexplicit-context-arguments
package preview.explicit.errors

class Logger(val name: String)

// region names
context(logger: Logger) fun order(menu: String) = "${logger.name} $menu"
context(_: Logger) fun close() = "닫아요"
context(logger: Logger) val title: String get() = logger.name

val byPosition = order("라떼", Logger("가게")) // ❌ 컴파일 오류(NO_CONTEXT_ARGUMENT, TOO_MANY_ARGUMENTS)
val unnamed = close(logger = Logger("가게")) // ❌ 컴파일 오류(NO_CONTEXT_ARGUMENT, NAMED_PARAMETER_NOT_FOUND)
// endregion

// region ambiguous
class Kitchen
class Hall

context(kitchen: Kitchen) fun clean() = "주방"
context(hall: Hall) fun clean() = "홀"

context(k: Kitchen, h: Hall)
fun cleanAll() = clean() // ❌ 컴파일 오류(OVERLOAD_RESOLUTION_AMBIGUITY)
// endregion
