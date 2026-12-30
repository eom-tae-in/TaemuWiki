// 노트: 06-03_클라이언트·서버와_API
package web

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.HttpTimeoutException
import java.time.Duration

/** 주문을 받는 서버. 첫 주문은 적어 두고도 [slowness]만큼 늦게 답한다 */
class OrderDesk(private val slowness: Duration) : AutoCloseable {
    // region desk
    val made = mutableListOf<String>()
    private val receipts = mutableMapOf<String, Int>()

    private fun order(name: String, ticket: String?): Int {
        receipts[ticket]?.let { number -> return number }
        made += name
        if (ticket != null) receipts[ticket] = made.size
        return made.size
    }
    // endregion

    private val server = HttpServer.create(InetSocketAddress("localhost", 0), 0).apply {
        createContext("/orders") { exchange -> exchange.use(::answer) }
        start()
    }

    val port: Int get() = server.address.port

    override fun close() = server.stop(0)

    private fun answer(exchange: HttpExchange) {
        val isFirst = made.isEmpty()
        val number = order(exchange.requestBody.reader().readText(), exchange.requestHeaders.getFirst("Idempotency-Key"))
        if (isFirst) Thread.sleep(slowness)
        val bytes = "$number".toByteArray()
        exchange.sendResponseHeaders(201, bytes.size.toLong())
        exchange.responseBody.write(bytes)
    }
}

class Phone(private val port: Int, private val patience: Duration) {
    private val client: HttpClient = HttpClient.newHttpClient()

    // region order
    fun order(name: String, ticket: String? = null): String {
        repeat(2) {
            try {
                return ask(name, ticket)
            } catch (e: HttpTimeoutException) {
                println("답이 없어서 다시 보내요")
            }
        }
        return "주문했는지 모르겠어요"
    }
    // endregion

    // region ask
    private fun ask(name: String, ticket: String?): String {
        val request = HttpRequest.newBuilder(URI("http://localhost:$port/orders"))
            .timeout(patience)
            .POST(HttpRequest.BodyPublishers.ofString(name))
            .apply { if (ticket != null) header("Idempotency-Key", ticket) }
            .build()
        return client.send(request, HttpResponse.BodyHandlers.ofString()).body()
    }
    // endregion
}
