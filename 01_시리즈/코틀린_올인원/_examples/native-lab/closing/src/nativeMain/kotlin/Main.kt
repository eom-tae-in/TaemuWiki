import kotlin.system.exitProcess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking

// region total
/** "라떼,5000,3"을 15000으로. 모양이 다르면 null */
fun wonOf(line: String): Int? {
    val (price, count) = line.split(",").drop(1).map { it.toIntOrNull() ?: return null }
        .takeIf { it.size == 2 } ?: return null
    return price * count
}

/** 계산대마다 파일이 하나다. 여러 스레드가 나눠 읽는다 */
suspend fun totalOf(paths: List<String>): Int = coroutineScope {
    paths.map { path ->
        async(Dispatchers.IO) { readLines(path).mapNotNull(::wonOf).sum() }
    }.awaitAll().sum()
}
// endregion

// region main
fun main(args: Array<String>) {
    val total = try {
        runBlocking { totalOf(args.toList()) }
    } catch (missing: MissingFile) {
        println(missing.message)
        exitProcess(2)
    }
    println("오늘 판 돈 ${total}원")
}
// endregion
