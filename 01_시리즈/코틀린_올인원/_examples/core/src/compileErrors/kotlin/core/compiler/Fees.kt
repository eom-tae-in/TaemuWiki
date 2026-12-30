// 노트: 47-03. 멈추지 않는 경고 둘.
package core.compiler

// region fees
@Deprecated("newFee를 쓰세요")
fun oldFee() = 1_000

fun receipt(name: String): String {
    val label = name ?: "손님" // ⚠️ 컴파일 경고(USELESS_ELVIS)
    var total = oldFee()      // ⚠️ 컴파일 경고(DEPRECATION)
    return "$label $total"
}
// endregion
