package cafe

import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing

// region cafe
fun Application.cafe(orders: Orders = MemoryOrders()) {
    install(ContentNegotiation) { json() }
    answerErrors()
    routing { orderRoutes(orders) }
}
// endregion
