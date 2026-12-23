// 노트: 13-04_상속과_오버라이드
package core.classes.errors

// region inheritance-rules
class Cat
class Kitten : Cat() // ❌ 컴파일 오류(FINAL_SUPERTYPE)

open class Animal {
    open fun sound(): String = "..."
    fun name(): String = "동물"
}

class Dog : Animal() {
    fun sound(): String = "멍멍" // ❌ 컴파일 오류(VIRTUAL_MEMBER_HIDDEN)
    override fun name(): String = "개" // ❌ 컴파일 오류(OVERRIDING_FINAL_MEMBER)
}

interface Swimmer { fun move(): String = "헤엄친다" }
interface Walker { fun move(): String = "걷는다" }

class Duck : Swimmer, Walker // ❌ 컴파일 오류(MANY_INTERFACES_MEMBER_NOT_IMPLEMENTED)
// endregion
