import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

// region load
suspend fun load(): String = withContext(Dispatchers.IO) { "메뉴" }

fun loadNow(): String = runBlocking { load() }
// endregion
