// 노트: 16-07_컨텍스트_매개변수, 16-08_context_receivers_폐기와_이행
package core.extensions.errors

// region context-rules
interface Logger {
    fun add(message: String)
}

context(logger: Logger)
fun save(menu: String) = logger.add(menu)

fun nobody() = save("라테") // ❌ 컴파일 오류(NO_CONTEXT_ARGUMENT)

context(logger: Logger)
fun implicit() = add("라테") // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)

fun two(first: Logger, second: Logger) = context(first, second) {
    save("라테") // ❌ 컴파일 오류(AMBIGUOUS_CONTEXT_ARGUMENT)
}

context(logger: Logger)
fun reference() = ::save // ❌ 컴파일 오류(CALLABLE_REFERENCE_TO_CONTEXTUAL_DECLARATION)
// endregion

// region receivers-syntax
context(Logger) // ❌ 컴파일 오류(CONTEXT_PARAMETER_WITHOUT_NAME)
fun old(menu: String) = println(menu)
// endregion
