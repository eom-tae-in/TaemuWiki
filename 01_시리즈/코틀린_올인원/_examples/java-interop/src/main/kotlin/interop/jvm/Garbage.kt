// 노트: 40-07_JVM_메모리와_GC
package interop.jvm

// region garbage
fun useAndForget(times: Int): Int {
    var bytes = 0
    repeat(times) { bytes += ByteArray(10_000).size }
    return bytes
}

fun keepAll(times: Int): Int {
    val kept = mutableListOf<ByteArray>()
    repeat(times) { kept += ByteArray(10_000) }
    return kept.size
}
// endregion

fun main(args: Array<String>) {
    println(if ("keep" in args) keepAll(20_000) else useAndForget(20_000))
}
