// 컴파일되지 않아야 하는 예제. 노트: 11-04_스마트_캐스트 §9
package core.nullsafety.errors

// region custom-getter
class Dice {
    // val이지만 읽을 때마다 getter가 새로 계산한다
    val face: Int? get() = (1..6).random().takeIf { it != 6 }
}

fun nextFace(dice: Dice): Int {
    if (dice.face != null) {
        return dice.face + 1 // ❌ 컴파일 오류(SMARTCAST_IMPOSSIBLE)
    }
    return 0
}
// endregion

// region open-property
open class Base {
    open val label: String? = "기본"
}

fun labelLength(base: Base): Int {
    if (base.label != null) {
        return base.label.length // ❌ 컴파일 오류(SMARTCAST_IMPOSSIBLE)
    }
    return 0
}
// endregion
