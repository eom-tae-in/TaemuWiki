import io.ktor.client.engine.js.Js
import kotlin.time.Clock

// region wiring
fun openShop(server: String): MenuShop {
    val api = MenuApi(Js.create(), server)
    return MenuShop(api, MemoryMenuCache(), Clock.System)
}
// endregion
