// 노트: 06-01_HTTP_기초
package web

import java.net.Socket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

// region raw
/** 글을 그대로 보내고, 온 글을 그대로 돌려준다 */
fun talk(port: Int, text: String): String = Socket("localhost", port).use { socket ->
    socket.getOutputStream().write(text.replace("\n", "\r\n").toByteArray())
    socket.getInputStream().reader().readText()
}
// endregion

// region request
val askLatte = """
    GET /menu/latte HTTP/1.1
    Host: localhost
    Connection: close


""".trimIndent()
// endregion

// region client
fun send(port: Int, method: String, path: String, body: String = ""): HttpResponse<String> {
    val request = HttpRequest.newBuilder(URI("http://localhost:$port$path"))
        .method(method, HttpRequest.BodyPublishers.ofString(body))
        .build()
    return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString())
}
// endregion

fun main() = CafeServer(Cafe()::answer).use { server ->
    println(talk(server.port, askLatte))
    println("---")
    for ((method, path, body) in listOf(
        Triple("GET", "/menu/juice", ""),
        Triple("POST", "/orders", "latte"),
        Triple("POST", "/orders", "juice"),
        Triple("DELETE", "/orders/1", ""),
        Triple("DELETE", "/orders/1", ""),
        Triple("GET", "/toilet", ""),
    )) {
        val response = send(server.port, method, path, body)
        println("$method $path $body → ${response.statusCode()} ${response.headers().firstValue("location").orElse("")} ${response.body()}")
    }
}
