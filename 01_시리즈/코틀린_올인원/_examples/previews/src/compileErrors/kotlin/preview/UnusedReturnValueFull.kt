// 노트: 23-05_미사용_반환값_검사기
// 컴파일 옵션: -Xreturn-value-checker=full
package preview.unused.errors

// region full
fun discount(price: Int): Int = price * 9 / 10

fun checkout() {
    discount(4500) // ⚠️ 컴파일 경고(RETURN_VALUE_NOT_USED)
}
// endregion
