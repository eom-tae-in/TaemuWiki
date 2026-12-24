import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone

private const val MENUS = """[
  {"name":"라떼","price":5000,"until":"2026-12-25T10:00:00Z"},
  {"name":"샌드위치","price":7000,"until":"2026-12-25T02:00:00Z"}
]"""

private object NoonInSeoul : Clock {
    override fun now() = Instant.parse("2026-12-25T03:00:00Z")
}

class MenuShopTest {
    // region parts
    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private var status = HttpStatusCode.OK
    private var online = true

    private val engine = MockEngine {
        if (!online) throw Error("Fail to fetch")
        respond(MENUS, status, json)
    }
    private val api = MenuApi(engine, "https://cafe.example")
    private val shop = MenuShop(api, MemoryMenuCache(), NoonInSeoul)
    // endregion

    // region tests
    @Test
    fun hidesFinishedMenus() = runTest {
        assertEquals(listOf("라떼"), shop.menus().map { it.name })
    }

    @Test
    fun usesSavedMenusWhenOffline() = runTest {
        shop.menus()
        online = false
        assertEquals(listOf("라떼"), shop.menus().map { it.name })
    }
    // endregion

    @Test
    fun usesSavedMenusWhenTheServerFails() = runTest {
        shop.menus()
        status = HttpStatusCode.BadGateway
        assertEquals(listOf("라떼"), shop.menus().map { it.name })
    }

    @Test
    fun failsWhenNothingIsSaved() = runTest {
        online = false
        assertFailsWith<MenuUnavailable> { shop.menus() }
    }

    // region zone
    @Test
    fun writesTheHourOfTheShop() = runTest {
        val seoul = UtcOffset(hours = 9).asTimeZone()
        val latte = shop.menus().single()
        assertEquals("라떼 · 5000원 · 19시까지", latte.label(seoul))
    }
    // endregion
}
