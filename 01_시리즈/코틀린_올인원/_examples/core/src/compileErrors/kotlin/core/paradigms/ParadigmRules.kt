// 컴파일이 실패하는 예: final, 캡슐화, 빠뜨린 상태 (노트 20-01, 20-03)
package core.paradigms.errors

// region final
class Invoice {
    fun total(): Int = 0
}

class TaxInvoice : Invoice() // ❌ 컴파일 오류(FINAL_SUPERTYPE)
// endregion

// region hidden
class Counter {
    var count = 0
        private set
}

fun cheat(counter: Counter) {
    counter.count = 100 // ❌ 컴파일 오류(INVISIBLE_SETTER)
}
// endregion

// region new-state
sealed interface Light {
    data object On : Light

    data object Off : Light

    data object Blinking : Light
}

fun describe(light: Light): String = when (light) { // ❌ 컴파일 오류(NO_ELSE_IN_WHEN)
    Light.On -> "켜짐"
    Light.Off -> "꺼짐"
}
// endregion
