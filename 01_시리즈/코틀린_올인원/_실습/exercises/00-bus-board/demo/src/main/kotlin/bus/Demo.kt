package bus

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.runBlocking

private const val COMING = """[{"bus":"143","minutes":4,"seats":12},{"bus":"302","minutes":0,"seats":0}]"""

/** 가짜 서버를 켜고 한 번, 끄고 한 번 안내판을 새로 고친다 */
fun main() = runBlocking {
    val server = HttpServer.create(InetSocketAddress("localhost", 0), 0)
    server.createContext("/stops") { exchange ->
        exchange.sendResponseHeaders(200, 0)
        exchange.responseBody.use { it.write(COMING.toByteArray()) }
    }
    server.start()

    val board = openBoard("강남역", "http://localhost:${server.address.port}", createTempDirectory("shelf"))
    println("켜자마자:   ${board.state.value}")
    board.refresh()
    println("받은 뒤:    ${board.state.value}")
    server.stop(0)
    board.refresh()
    println("끊긴 뒤:    ${board.state.value}")
}
