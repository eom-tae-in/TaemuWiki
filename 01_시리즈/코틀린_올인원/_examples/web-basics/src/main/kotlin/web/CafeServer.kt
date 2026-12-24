// 노트: 06-01_HTTP_기초
package web

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress

/** 비어 있는 포트 하나를 골라 [answer]로 답하는 서버. 요청이 오면 글을 [Request]로, [Reply]를 다시 글로 바꾼다 */
class CafeServer(private val answer: (Request) -> Reply) : AutoCloseable {
    private val server = HttpServer.create(InetSocketAddress("localhost", 0), 0).apply {
        createContext("/") { exchange -> exchange.use { it.send(answer(it.read())) } }
        start()
    }

    val port: Int get() = server.address.port

    override fun close() = server.stop(0)

    private fun HttpExchange.read() = Request(requestMethod, requestURI.path, requestBody.reader().readText())

    private fun HttpExchange.send(reply: Reply) {
        val bytes = reply.body.toByteArray()
        reply.headers.forEach { (name, value) -> responseHeaders.add(name, value) }
        if (bytes.isNotEmpty()) responseHeaders.add("Content-Type", "text/plain; charset=utf-8")
        sendResponseHeaders(reply.status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
        responseBody.write(bytes)
    }
}
