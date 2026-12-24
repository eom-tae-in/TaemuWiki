package compat

import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.lang.reflect.InvocationTargetException
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.div
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

private val STDLIB: String = System.getProperty("java.class.path").split(File.pathSeparator)
    .first { File(it).name.startsWith("kotlin-stdlib-") }

/** [classes]가 없으면 컴파일하지 못한 것이다. */
class Compiled(val classes: Path?, val firstError: String?)

private fun compile(sources: Path, vararg libraries: Path): Compiled {
    val classes = Files.createTempDirectory("compat")
    val printed = ByteArrayOutputStream()
    val exitCode = K2JVMCompiler().exec(
        PrintStream(printed, true, Charsets.UTF_8),
        "-no-stdlib", "-no-reflect", "-jvm-target", "21",
        "-classpath", (listOf(STDLIB) + libraries).joinToString(File.pathSeparator),
        "-d", classes.toString(),
        sources.toString(),
    )
    val firstError = printed.toString(Charsets.UTF_8).lines().firstOrNull { "error: " in it }
    return Compiled(classes.takeIf { exitCode == ExitCode.OK }, firstError?.substringAfter("error: "))
}

private fun run(client: Path, library: Path): String {
    val urls = arrayOf(client.toUri().toURL(), library.toUri().toURL())
    URLClassLoader(urls, Compiled::class.java.classLoader).use { loader ->
        return try {
            loader.loadClass("ClientKt").getMethod("run").invoke(null) as String
        } catch (error: InvocationTargetException) {
            error.targetException.javaClass.simpleName
        }
    }
}

// region outcome
/** 라이브러리만 바꿔 끼운 결과와, 앱을 다시 컴파일한 결과를 함께 적는다. */
class Outcome(
    val name: String,
    val before: String,
    val swapped: String,
    val recompiled: String,
) {
    override fun toString() = "$name | $before | $swapped | $recompiled"
}
// endregion

// region measure
fun measure(case: Path): Outcome {
    val v1 = checkNotNull(compile(case / "v1").classes)
    val v2 = checkNotNull(compile(case / "v2").classes)
    val oldClient = checkNotNull(compile(case / "client", v1).classes)
    val newClient = compile(case / "client", v2)
    return Outcome(
        name = case.name,
        before = run(oldClient, v1),
        swapped = run(oldClient, v2),
        recompiled = newClient.classes?.let { run(it, v2) }
            ?: "컴파일 오류: ${newClient.firstError}",
    )
}
// endregion

fun cases(): List<Path> = Path.of(System.getProperty("compat.cases", "cases")).listDirectoryEntries().sorted()

fun main() {
    cases().forEach { println(measure(it)) }
}
