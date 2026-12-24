import io.ktor.client.engine.cio.CIO
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.time.Clock

// region wiring
class FileMenuCache(private val file: Path) : MenuCache {
    override fun read() = if (file.exists()) file.readText() else null
    override fun write(text: String) = file.writeText(text)
}

fun openShop(server: String, file: Path): MenuShop {
    val api = MenuApi(CIO.create(), server)
    return MenuShop(api, FileMenuCache(file), Clock.System)
}
// endregion

suspend fun main() = report("JVM", openShop("http://localhost:1", Path.of("build/menus.json")))
