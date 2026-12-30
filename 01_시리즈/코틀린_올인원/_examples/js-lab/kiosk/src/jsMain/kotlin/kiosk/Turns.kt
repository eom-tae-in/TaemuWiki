package kiosk

// region host
/** 언어가 아니라, 엔진을 품은 브라우저나 Node.js가 주는 기능 */
external fun setTimeout(callback: () -> Unit, milliseconds: Int): dynamic
external object performance {
    fun now(): Double
}
// endregion

// region open
fun openShop(note: (String) -> Unit) {
    setTimeout({ note("첫 손님이 왔어요") }, 50)
    note("문을 열었어요")
}
// endregion

// region late
/** 10ms 뒤에 부르라고 해 놓고 [work]를 한다. 실제로 몇 ms 뒤에 불렸나 */
fun lateness(work: () -> Unit, report: (Double) -> Unit) {
    val asked = performance.now()
    setTimeout({ report(performance.now() - asked) }, 10)
    work()
}

fun busyFor(milliseconds: Int) {
    val start = performance.now()
    while (performance.now() - start < milliseconds) { /* 계산하는 척 */ }
}
// endregion

// region slices
/** 긴 일을 조각내고, 조각 사이마다 차례를 내준다 */
fun inSlices(slices: Int, slice: () -> Unit, done: () -> Unit) {
    if (slices == 0) return done()
    slice()
    setTimeout({ inSlices(slices - 1, slice, done) }, 0)
}
// endregion
