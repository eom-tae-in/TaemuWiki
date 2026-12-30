// 노트: 47-01, 47-03, 47-06. 컴파일러를 함수처럼 부른다.
package compilerlab

import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.writeText

private val DIAGNOSTIC = Regex("""^(?:.*/)?([^/]+\.kt:\d+:\d+: |)(error|warning): .*$""")
private val LIBRARIES = System.getProperty("java.class.path").split(File.pathSeparator)
    .filter { File(it).name.startsWith("kotlin-stdlib-") }

/** [messages]는 오류와 경고 줄만 남긴 것이다. */
class Compiled(val succeeded: Boolean, val messages: List<String>, val classes: Path)

// region compile
fun compile(sources: List<Path>, vararg options: String, libraries: List<Path> = emptyList()): Compiled {
    val classes = Files.createTempDirectory("compiled")
    val printed = ByteArrayOutputStream()
    val exitCode = K2JVMCompiler().exec(
        PrintStream(printed, true, Charsets.UTF_8),
        "-no-stdlib", "-no-reflect",
        "-classpath", (LIBRARIES + libraries).joinToString(File.pathSeparator),
        "-d", classes.toString(),
        *options,
        *sources.map(Path::toString).toTypedArray(),
    )
    val messages = printed.toString(Charsets.UTF_8).lines().filter(DIAGNOSTIC::matches)
    return Compiled(exitCode == ExitCode.OK, messages.map { it.substringAfterLast("/src/") }, classes)
}
// endregion

fun compileText(text: String, vararg options: String, libraries: List<Path> = emptyList()): Compiled {
    val file = Files.createTempDirectory("source").resolve("Main.kt").apply { writeText(text) }
    val compiled = compile(listOf(file), *options, libraries = libraries)
    return Compiled(compiled.succeeded, compiled.messages.map { it.substringAfter("${file.parent}/") }, compiled.classes)
}
