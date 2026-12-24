package cafe

import com.sun.net.httpserver.HttpServer
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse.BodyHandlers
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.time.Duration
import kotlin.time.measureTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch

private val client = HttpClient.newHttpClient()

fun rush(server: HttpServer, guests: Int): Duration {
    val order = HttpRequest.newBuilder(URI("http://127.0.0.1:${server.address.port}/order")).build()
    return measureTime {
        val answers = List(guests) { client.sendAsync(order, BodyHandlers.ofString()) }
        CompletableFuture.allOf(*answers.toTypedArray()).join()
        check(answers.all { it.get().body() == "라테" })
    }
}

private fun compare(name: String, threads: ExecutorService, start: (ExecutorService) -> HttpServer) {
    val server = start(threads)
    rush(server, guests = 20)
    println("$name ${rush(server, guests = 100).inWholeMilliseconds}ms")
    server.stop(0)
    threads.shutdownNow()
}

fun main() {
    compare("스레드 10개, 쥐고 기다림   ", Executors.newFixedThreadPool(10)) { cafeServer(it, ::blockingOrder) }
    compare("스레드 1개, 쥐고 기다림    ", Executors.newSingleThreadExecutor()) { cafeServer(it, ::blockingOrder) }
    compare("스레드 1개, 놓고 기다림    ", Executors.newSingleThreadExecutor()) { threads ->
        val scope = CoroutineScope(threads.asCoroutineDispatcher())
        cafeServer(threads) { scope.suspendingOrder(it) }
    }
    compare("스레드 1개, 코루틴인데 sleep", Executors.newSingleThreadExecutor()) { threads ->
        val scope = CoroutineScope(threads.asCoroutineDispatcher())
        cafeServer(threads) { exchange -> scope.launch { blockingOrder(exchange) } }
    }
    compare("가상 스레드, 쥐고 기다림    ", Executors.newVirtualThreadPerTaskExecutor()) { cafeServer(it, ::blockingOrder) }
}
