// 노트: 47-99. 크기를 더하면서 옛 앱도 지키는 라이브러리.
package menu

// region v2
fun priceOf(name: String, size: Int = 1): Int =
    (if (name == "라테") 5_000 else 4_500) + (size - 1) * 500

@Deprecated("1.0으로 컴파일한 앱을 위해 남겨요", level = DeprecationLevel.HIDDEN)
fun priceOf(name: String): Int = priceOf(name, size = 1)
// endregion
