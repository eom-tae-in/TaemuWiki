package cafe

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.coroutines.runBlocking
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.client.RestTestClient
import org.springframework.test.web.servlet.client.expectBody

@SpringBootTest(webEnvironment = RANDOM_PORT)
@AutoConfigureRestTestClient
class DeskTest(private val client: RestTestClient, private val counter: Counter) {
    // region desk
    @Test
    fun bothQuestionsAreAskedTogether() {
        val desk = client.get().uri("/desk/예가체프").exchange()
            .expectStatus().isOk
            .expectBody<Desk>().returnResult().responseBody

        assertEquals(Desk(price = 7, stock = 7), desk)
    }
    // endregion

    @Test
    fun aBlockingServiceCanBeCalledFromACoroutine() = runBlocking {
        assertNotNull(counter.place("라테", 1).id)
    }

    companion object {
        /** 두 요청이 함께 도착해야 답한다. 하나씩 물으면 첫 요청이 답을 못 받는다. */
        private val both = CountDownLatch(2)
        private val beans = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            executor = Executors.newVirtualThreadPerTaskExecutor()
            createContext("/") { exchange ->
                both.countDown()
                val together = both.await(3, SECONDS)
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(if (together) 200 else 500, 0)
                exchange.responseBody.use { it.write("7".toByteArray()) }
            }
            start()
        }

        @JvmStatic
        @DynamicPropertySource
        fun address(registry: DynamicPropertyRegistry) {
            registry.add("spring.http.serviceclient.beans.base-url") { "http://127.0.0.1:${beans.address.port}" }
        }
    }
}
