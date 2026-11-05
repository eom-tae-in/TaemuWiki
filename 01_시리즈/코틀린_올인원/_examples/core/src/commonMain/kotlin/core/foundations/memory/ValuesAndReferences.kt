// 02-02 값과 참조 — 별칭, 복사, 가변과 불변, 동일성과 동등성
package core.foundations.memory

// region alias-list
fun aliasingList(): List<String> {
    val original = mutableListOf("사과")
    val alias = original               // 목록을 복사하지 않는다. 같은 목록을 가리키는 이름이 하나 더 생긴다
    alias.add("배")
    return original                    // [사과, 배]: alias로 바꾼 것이 original에서도 보인다
}
// endregion

// region copy
fun copyBreaksTheLink(): Pair<List<String>, List<String>> {
    val original = mutableListOf("사과")
    val copy = original.toMutableList()  // 내용이 같은 새 목록 객체를 만든다
    copy.add("배")
    return original to copy              // [사과] / [사과, 배]
}
// endregion

// region shared-by-call
/** 받은 목록 객체 자체를 바꾼다. 호출한 쪽의 목록이 바뀐다. */
fun addDefaultTag(tags: MutableList<String>) {
    tags.add("기본")
}

fun callerSeesTheChange(): List<String> {
    val mine = mutableListOf("코틀린")
    addDefaultTag(mine)                // mine이 가리키는 목록의 참조가 넘어간다
    return mine                        // [코틀린, 기본]
}

/** 받은 목록은 건드리지 않고, 새 목록을 만들어 돌려준다. */
fun withDefaultTag(tags: List<String>): List<String> = tags + "기본"
// endregion

// region immutable-string
fun immutableValuesLookCopied(): List<String> {
    var a = "코틀린"
    val b = a                          // a와 b는 같은 문자열 객체를 가리킨다
    a += "!"                           // 문자열을 바꾸는 것이 아니라, 새 문자열을 만들어 a에 다시 넣는다
    return listOf(a, b)                // [코틀린!, 코틀린]: b는 영향을 받지 않는다
}
// endregion

// region equality
class Point(val x: Int, val y: Int)              // 일반 클래스: equals를 재정의하지 않았다
data class DataPoint(val x: Int, val y: Int)     // data class: 내용을 비교하는 equals가 만들어진다

fun equalityExamples(): List<Boolean> {
    val p1 = Point(1, 2)
    val p2 = Point(1, 2)
    val d1 = DataPoint(1, 2)
    val d2 = DataPoint(1, 2)
    return listOf(
        p1 == p2,     // false: 기본 equals는 "같은 객체인가"를 본다
        p1 === p1,    // true:  같은 객체
        d1 == d2,     // true:  내용(x, y)이 같다
        d1 === d2,    // false: 서로 다른 객체 두 개
    )
}
// endregion

// region mutable-key
data class Tag(var name: String)

/** 집합에 넣은 뒤 내용을 바꾸면, 집합이 그 원소를 찾을지 못 찾을지 정해져 있지 않다. */
fun lookUpAfterMutation(): Boolean {
    val tag = Tag("코틀린")
    val tags = hashSetOf(tag)
    tag.name = "자바"                   // 같은 객체지만 equals·hashCode가 쓰는 내용이 바뀌었다
    return tag in tags                  // Kotlin/JVM에서는 false. 다른 플랫폼에서는 true가 나오기도 한다
}
// endregion
