// 노트: 13-05_인터페이스와_기본_구현
package core.classes.errors

// region interface-rules
interface Counter {
    var count: Int = 0 // ❌ 컴파일 오류(PROPERTY_INITIALIZER_IN_INTERFACE)
    fun next(): Int
}

class Ticket : Counter // ❌ 컴파일 오류(ABSTRACT_MEMBER_NOT_IMPLEMENTED)

val counter = Counter() // ❌ 컴파일 오류(INTERFACE_AS_FUNCTION)
// endregion
