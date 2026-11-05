// 02-01 변수와 메모리 · 02-02 값과 참조 · 09-02 val과 var — 시각화 V01(found-references)의 원본
// 호출 스택과 힙은 개념 모델이에요. 언어는 "변수는 값(또는 객체로 가는 참조)을 담고,
// 객체는 누군가 가리키는 동안 남는다"는 동작을 정하고, 실제 배치는 플랫폼이 정해요.
package core.foundations.memory

// region frames
fun area(width: Int, height: Int): Int {
    val result = width * height   // area를 부를 때마다 새로 생기는 지역 변수
    return result
}

fun totalArea(): Int {
    val a = area(2, 3)            // 첫 번째 호출: 프레임 하나가 생겼다 사라진다
    val b = area(4, 5)            // 두 번째 호출: 새 프레임, 새 result
    return a + b
}
// endregion

// region heap
class Box(var count: Int)

fun makeBox(): Box {
    val box = Box(1)              // 객체를 만들고, 변수 box에는 그 객체로 가는 참조를 담는다
    return box                    // 참조를 돌려준다. 객체는 복사되지 않는다
}

fun useBox(): Int {
    val mine = makeBox()          // makeBox의 프레임은 사라져도 객체는 남는다
    mine.count += 1
    return mine.count
}
// endregion

// region alias
fun sharedReference(): List<Int> {
    val first = Box(10)
    val second = first            // 객체를 복사하지 않는다. 같은 객체로 가는 참조를 하나 더 만든다
    second.count = 99
    return listOf(first.count, second.count)
}
// endregion

// region val-reference
fun valFixesOnlyTheReference(): Int {
    val box = Box(1)
    box.count = 5                 // 된다: val이 고정하는 것은 "어느 객체를 가리키는가"뿐이다
    // box = Box(2)               // 안 된다: val 변수에 다른 참조를 다시 넣을 수 없다
    return box.count
}
// endregion

// region copy-value
fun reassignOnlyChangesOneVariable(): List<Int> {
    val x = 10
    var y = x                     // y도 10을 담는다
    y = 20                        // y가 담은 값만 바뀐다. x는 그대로
    return listOf(x, y)
}
// endregion

// region recursion-depth
/** 자기 자신을 n번 부른다. 호출이 끝나기 전까지 프레임이 n개 쌓인다. */
fun depth(n: Int): Int = if (n == 0) 0 else 1 + depth(n - 1)
// endregion
