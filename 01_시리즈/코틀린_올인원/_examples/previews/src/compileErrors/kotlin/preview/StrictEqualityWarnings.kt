// 노트: 23-09_그_밖의_실험_기능
// 컴파일 옵션: -Xstrict-equality-for-structural-classes
package preview.others.errors

// region equality
data class Point(val x: Int, val y: Int)
data class Size(val x: Int, val y: Int)

fun sameNumbers(point: Point, size: Size) = point == size // ⚠️ 컴파일 경고(INCOMPATIBLE_STRUCTURAL_CLASS_COMPARISON)
// endregion
