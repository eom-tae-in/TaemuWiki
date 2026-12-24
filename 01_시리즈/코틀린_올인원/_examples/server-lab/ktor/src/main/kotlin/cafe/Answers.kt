package cafe

import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// region answers
@Serializable
sealed interface Pickup {
    @Serializable @SerialName("ready")
    data class Ready(val shelf: Int) : Pickup

    @Serializable @SerialName("waiting")
    data class Waiting(val ahead: Int) : Pickup
}

fun Route.pickupRoutes() {
    get("/pickup/narrow") { call.respond(Pickup.Ready(shelf = 3)) }
    get("/pickup/wide") { call.respond<Pickup>(Pickup.Ready(shelf = 3)) }
}
// endregion
