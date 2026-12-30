// 노트: 39-01_플랫폼별_컴파일_파이프라인
package core.platforms

// region fee
fun feeFor(age: Int): Int = when {
    age < 8 -> 0
    else -> 12_000
}
// endregion
