package cafe

import io.micronaut.context.ApplicationContext
import io.micronaut.context.exceptions.DependencyInjectionException
import io.micronaut.http.client.HttpClient
import io.micronaut.runtime.server.EmbeddedServer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.http4k.core.Method.GET
import org.http4k.core.Request

class OthersTest {
    @Test
    fun micronautAnswers() {
        ApplicationContext.run(EmbeddedServer::class.java).use { server ->
            val client = server.applicationContext
                .createBean(HttpClient::class.java, server.url)

            val answer = client.toBlocking().retrieve("/menu/latte")
            assertEquals("latte 4500원", answer)
        }
    }

    // region missing
    @Test
    fun aMissingBeanIsFoundLate() {
        ApplicationContext.run().use { context ->   // 여기까지는 잘 켜진다
            assertFailsWith<DependencyInjectionException> {
                context.getBean(Payment::class.java)
            }
        }
    }
    // endregion

    // region http4k
    @Test
    fun theWholeServerIsAFunction() {
        val answer = cafe(Request(GET, "/menu/latte"))

        assertEquals("latte 4500원", answer.bodyString())
        assertEquals("open", answer.header("X-Cafe"))
    }
    // endregion
}
