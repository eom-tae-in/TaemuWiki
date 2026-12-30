package bus

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.io.path.name
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking

class OpenBoardJvmTest {
    private val folder = createTempDirectory("shelf")

    @Test
    fun step5_filesOutliveTheApp() {
        val nested = folder.resolve("bus/stops")
        assertNull(FileShelf(nested).read("강남역"))
        FileShelf(nested).write("강남역", "네 시")
        assertEquals("네 시", FileShelf(nested).read("강남역"))
    }

    @Test
    fun step5_nameCannotLeaveTheFolder() {
        val inside = folder.resolve("inside")
        val shelf = FileShelf(inside)
        shelf.write("../밖", "몰래")
        shelf.write("서울역/2번 출구", "여기")
        assertEquals("몰래", shelf.read("../밖"))
        assertEquals("여기", shelf.read("서울역/2번 출구"))
        assertEquals(listOf("inside"), Files.list(folder).use { all -> all.map { it.name }.toList() })
    }

    @Test
    fun step5_realEngineAndFilesWorkTogether() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("localhost", 0), 0)
        server.createContext("/stops") { exchange ->
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { it.write("""[{"bus":"143","minutes":50}]""".toByteArray()) }
        }
        server.start()
        val address = "http://localhost:${server.address.port}"
        openBoard("강남역", address, folder).refresh()
        server.stop(0)

        val reopened = openBoard("강남역", address, folder)
        reopened.refresh()
        assertEquals("방금 전 정보예요", (reopened.state.value as BoardState.Showing).notice)
    }
}
