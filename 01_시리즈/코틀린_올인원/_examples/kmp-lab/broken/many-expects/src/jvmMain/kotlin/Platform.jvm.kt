import java.nio.file.Path
import java.time.LocalDate
import java.util.UUID
import kotlin.io.path.writeText

actual class AppContext(val folder: Path)

actual fun toast(context: AppContext, text: String) = println(text)
actual fun saveDraft(context: AppContext, text: String) = context.folder.resolve("draft.txt").writeText(text)
actual fun today(): String = LocalDate.now().toString()
actual fun orderNumber(): String = UUID.randomUUID().toString()
