package bus

import io.ktor.client.engine.js.Js
import kotlin.time.Clock

// region open
fun openBoard(stop: String, server: String): BusBoard =
    BusBoard(stop, BusApi(Js.create(), server), ArrivalStore(MemoryShelf()), Clock.System)
// endregion
