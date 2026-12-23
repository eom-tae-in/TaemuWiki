// 노트: 13-07_enum_class
package core.classes.errors

// region enum-rules
enum class Light { RED, YELLOW, GREEN }

fun action(light: Light): String = when (light) { // ❌ 컴파일 오류(NO_ELSE_IN_WHEN)
    Light.RED -> "멈춤"
    Light.GREEN -> "가기"
}

val light: Light = "RED" // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
// endregion
