package ops

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val kitchen = Dispatchers.Default.limitedParallelism(2, "주방")

// region fixed
suspend fun makeOrderFixed(menu: String): String = withContext(kitchen) {
    grind(menu)   // 기다리는 동안 자리를 내어 준다
}
// endregion
