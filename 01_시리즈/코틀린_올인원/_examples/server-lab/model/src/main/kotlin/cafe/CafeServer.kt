package cafe

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.Executor
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// region server
/** 주문이 오면 [executor]의 스레드가 [handle]을 부른다. */
fun cafeServer(
    executor: Executor,
    handle: (HttpExchange) -> Unit,
): HttpServer {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.executor = executor
    server.createContext("/order") { exchange -> handle(exchange) }
    server.start()
    return server
}

fun HttpExchange.reply(body: String) {
    val bytes = body.encodeToByteArray()
    sendResponseHeaders(200, bytes.size.toLong())
    responseBody.use { it.write(bytes) }
}
// endregion

// region handlers
val askingDatabase = 50.milliseconds

fun blockingOrder(exchange: HttpExchange) {
    Thread.sleep(askingDatabase.inWholeMilliseconds)   // 쥔 채 기다린다
    exchange.reply("라테")
}

fun CoroutineScope.suspendingOrder(exchange: HttpExchange) {
    launch {
        delay(askingDatabase)   // 놓고 기다린다
        exchange.reply("라테")
    }
}
// endregion
