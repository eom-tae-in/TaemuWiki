package cafe

import io.micronaut.http.MediaType
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.Produces
import jakarta.inject.Singleton
import kotlinx.coroutines.delay

// region app
@Singleton
class Prices {
    suspend fun of(menu: String): Int {
        delay(5)
        return if (menu == "latte") 4500 else 4000
    }
}

@Controller("/menu")
class MenuController(private val prices: Prices) {
    @Get("/{name}")
    @Produces(MediaType.TEXT_PLAIN)
    suspend fun price(name: String): String = "$name ${prices.of(name)}원"
}
// endregion

// region missing
interface Card

@Singleton
class Payment(val card: Card)   // Card를 구현한 클래스가 없다
// endregion
