package bus

import io.ktor.client.engine.darwin.Darwin
import kotlin.time.Clock

// region open
fun openBoard(stop: String, server: String): BusBoard =
    BusBoard(stop, BusApi(Darwin.create(), server), ArrivalStore(MemoryShelf()), Clock.System)
// endregion
