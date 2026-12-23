// 노트: 14-06_클래스_위임
package core.delegation.errors

// region class-delegation-rules
interface Walker { fun move(): String = "걷기" }
interface Swimmer { fun move(): String = "헤엄" }

class Robot(name: String) : Walker by name // ❌ 컴파일 오류(TYPE_MISMATCH)

class Duck(walker: Walker, swimmer: Swimmer) : Walker by walker, Swimmer by swimmer // ❌ 컴파일 오류(MANY_IMPL_MEMBER_NOT_IMPLEMENTED)
// endregion
