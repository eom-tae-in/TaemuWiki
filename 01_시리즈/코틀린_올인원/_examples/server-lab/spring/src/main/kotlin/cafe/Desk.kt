package cafe

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.springframework.context.annotation.Configuration
import org.springframework.stereotype.Service
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.service.annotation.GetExchange
import org.springframework.web.service.annotation.HttpExchange
import org.springframework.web.service.registry.HttpServiceGroup.ClientType.WEB_CLIENT
import org.springframework.web.service.registry.ImportHttpServices

// region client
@HttpExchange("/beans/{name}")
interface BeanServer {
    @GetExchange("/price")
    suspend fun price(@PathVariable name: String): Int

    @GetExchange("/stock")
    suspend fun stock(@PathVariable name: String): Int
}

@Configuration
@ImportHttpServices(
    group = "beans",
    types = [BeanServer::class],
    clientType = WEB_CLIENT,
)
class BeanServerConfig
// endregion

// region desk
data class Desk(val price: Int, val stock: Int)

@RestController
class DeskController(private val beans: BeanServer) {
    @GetMapping("/desk/{name}")
    suspend fun desk(@PathVariable name: String): Desk = coroutineScope {
        val price = async { beans.price(name) }
        val stock = async { beans.stock(name) }
        Desk(price.await(), stock.await())
    }
}
// endregion

// region bridge
@Service
class Counter(private val orders: OrderService) {
    suspend fun place(menu: String, cups: Int): Order =
        withContext(Dispatchers.IO) { orders.place(menu, cups) }
}
// endregion
