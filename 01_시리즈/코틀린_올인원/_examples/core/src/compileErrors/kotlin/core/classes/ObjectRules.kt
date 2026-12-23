// 노트: 13-09_object와_companion_object
package core.classes.errors

// region object-rules
object Settings {
    val theme = "어둡게"
}

class Profile(val name: String) {
    companion object {
        fun shout(): String = name.uppercase() // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
    }
}

val another = Settings() // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
fun size() = object { val width = 3 }
val width = size().width // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
// endregion
