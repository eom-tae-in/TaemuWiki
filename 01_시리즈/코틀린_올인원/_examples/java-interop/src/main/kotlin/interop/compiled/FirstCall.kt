// 노트: 40-10_JVM_백엔드_코드_생성(심화)
package interop.compiled

// region first-call
fun nanos(work: () -> Unit): Long {
    val start = System.nanoTime()
    work()
    return System.nanoTime() - start
}

fun main() {
    val pay: Pay = Points(3)
    nanos { }
    println("instanceof 줄: ${nanos { labelWithGuard(pay) } / 1_000}µs")
    println("typeSwitch 첫 번째: ${nanos { label(pay) } / 1_000}µs")
    println("typeSwitch 두 번째: ${nanos { label(pay) } / 1_000}µs")
}
// endregion
