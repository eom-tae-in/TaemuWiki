package tangled.store

import java.nio.file.Path
import java.time.LocalDate
import kotlin.io.path.appendText
import kotlin.io.path.readLines

// region file
class LoanFile(private val path: Path) {
    /** 한 줄이 한 건이다: 회원,책,반납일 */
    fun linesOf(member: String): List<String> =
        path.readLines().filter { it.startsWith("$member,") }

    fun append(member: String, book: String, due: LocalDate) =
        path.appendText("$member,$book,$due\n")
}
// endregion
