package cafe

import com.sun.net.httpserver.HttpServer
import java.util.concurrent.Executors

// region closing
fun HttpServer.closeOnShutdown(waitSeconds: Int) {
    Runtime.getRuntime().addShutdownHook(
        Thread {
            println("새 주문은 안 받아요")
            stop(waitSeconds)   // 하던 주문은 끝낸다
            println("문을 닫아요")
        },
    )
}
// endregion

fun main() {
    val server = cafeServer(Executors.newVirtualThreadPerTaskExecutor()) { exchange ->
        Thread.sleep(1_000)
        exchange.reply("라테")
        println("주문 하나를 끝냈어요")
    }
    server.closeOnShutdown(waitSeconds = 5)
    println("pid ${ProcessHandle.current().pid()} port ${server.address.port}")
}
