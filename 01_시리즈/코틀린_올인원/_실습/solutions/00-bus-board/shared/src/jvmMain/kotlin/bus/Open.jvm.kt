package bus

import io.ktor.client.engine.cio.CIO
import java.net.URLEncoder
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.time.Clock

// region shelf
class FileShelf(private val folder: Path) : Shelf {
    override fun read(stop: String): String? = fileOf(stop).takeIf { it.exists() }?.readText()

    override fun write(stop: String, text: String) {
        folder.createDirectories()
        fileOf(stop).writeText(text)
    }

    private fun fileOf(stop: String): Path =
        folder.resolve(URLEncoder.encode(stop, Charsets.UTF_8) + ".json")
}
// endregion

// region open
fun openBoard(stop: String, server: String, folder: Path): BusBoard =
    BusBoard(stop, BusApi(CIO.create(), server), ArrivalStore(FileShelf(folder)), Clock.System)
// endregion
