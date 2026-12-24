package tour

import org.jetbrains.kotlinx.dataframe.api.dataFrameOf
import org.jetbrains.kotlinx.dataframe.api.first

// region wrong-column
fun columnNames() {
    val sales = dataFrameOf("menu" to listOf("라떼"), "price" to listOf(5000))
    val price: Int = sales.first().price
    val cost = sales.first().cost // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}
// endregion
