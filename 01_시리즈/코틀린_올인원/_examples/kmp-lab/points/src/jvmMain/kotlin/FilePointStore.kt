import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.readLines

// region store
class FilePointStore(private val file: Path) : PointStore {
    override fun add(points: Int) = file.appendText("$points\n")
    override fun total(): Int = file.readLines().sumOf { it.toInt() }
}
// endregion
