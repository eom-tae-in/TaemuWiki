// 노트: 13-01_클래스와_생성자
package core.classes.errors

// region class-rules
class Greeting(name: String) {
    fun hello(): String = "안녕, $name" // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}

class Room(val number: Int) {
    val floor: Int // ❌ 컴파일 오류(MUST_BE_INITIALIZED_OR_BE_ABSTRACT)
    constructor(text: String) { // ❌ 컴파일 오류(PRIMARY_CONSTRUCTOR_DELEGATION_CALL_EXPECTED)
    }
}
// endregion
