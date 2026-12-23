// 노트: 12-02_기본_인자와_이름_있는_인자
package core.functions.errors

// region parameter-rules
fun seat(row: Int = 1, name: String): String = "$row$name"

fun joinAll(vararg tags: String): String = tags.joinToString()

fun parameterRules(tags: List<String>) {
    seat( // ❌ 컴파일 오류(NO_VALUE_FOR_PARAMETER)
        "다온", // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
    )
    seat(name = "다온", raw = 2) // ❌ 컴파일 오류(NAMED_PARAMETER_NOT_FOUND)
    joinAll(*tags) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
}
// endregion
