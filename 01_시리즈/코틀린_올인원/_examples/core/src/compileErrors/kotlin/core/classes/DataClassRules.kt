// 노트: 13-06_data_class
package core.classes.errors

// region data-class-rules
data class Empty() // ❌ 컴파일 오류(DATA_CLASS_WITHOUT_PARAMETERS)
data class Loose(title: String) // ❌ 컴파일 오류(DATA_CLASS_NOT_PROPERTY_PARAMETER)

@ConsistentCopyVisibility
data class Email private constructor(val value: String) {
    companion object {
        fun of(text: String): Email? = if ("@" in text) Email(text) else null
    }
}

fun broken(email: Email): Email = email.copy(value = "골뱅이 없음") // ❌ 컴파일 오류(INVISIBLE_REFERENCE)
// endregion
