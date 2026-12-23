// 컴파일 실패 기대 검사.
// 각 파일을 단독으로 컴파일해서, "// ❌ 컴파일 오류(진단 이름)" 표시가 붙은 줄에서만 그 진단의 오류가 나는지 확인한다.
// 표시가 없는 줄의 오류, 표시했는데 나지 않은 오류, 다른 진단 이름은 모두 실패로 본다.
//
// 사용: CompileErrorsKt --dir <compileErrors 폴더> [--dir <폴더> …] --stdlib <kotlin-stdlib.jar> [--library <jar> …]
package kai.verifier

import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.nio.file.Files
import kotlin.system.exitProcess

private val EXPECT = Regex("""//\s*❌\s*컴파일 오류\(([A-Z0-9_]+)\)""")
private val ERROR_LINE = Regex("""^(.+?):(\d+):(\d+): error: \[([A-Z0-9_]+)] (.*)$""")

data class Diagnostic(val line: Int, val name: String)

/** 시각화가 실제 컴파일러 메시지를 보여줄 수 있도록 남기는 기록 (--report). 메시지는 버전마다 다를 수 있어 비교하지 않는다. */
private val reported = mutableListOf<Map<String, Any>>()

fun expectedDiagnostics(file: File): Set<Diagnostic> =
    file.readLines().mapIndexedNotNull { index, text ->
        EXPECT.find(text)?.let { Diagnostic(index + 1, it.groupValues[1]) }
    }.toSet()

fun compileAndCollectErrors(file: File, libraries: List<File>): Pair<Set<Diagnostic>, String> {
    val out = Files.createTempDirectory("kai-compile-errors").toFile()
    val buffer = ByteArrayOutputStream()
    PrintStream(buffer, true, Charsets.UTF_8).use { stream ->
        K2JVMCompiler().exec(
            stream,
            "-no-stdlib", "-no-reflect",
            "-classpath", libraries.joinToString(File.pathSeparator) { it.absolutePath },
            "-Xrender-internal-diagnostic-names",
            "-d", out.absolutePath,
            file.absolutePath,
        )
    }
    out.deleteRecursively()
    val text = buffer.toString(Charsets.UTF_8)
    val errors = text.lines().mapNotNull { line ->
        ERROR_LINE.find(line)?.let {
            reported += mapOf(
                "file" to file.invariantSeparatorsPath,
                "line" to it.groupValues[2].toInt(),
                "name" to it.groupValues[4],
                "message" to it.groupValues[5],
            )
            Diagnostic(it.groupValues[2].toInt(), it.groupValues[4])
        }
    }.toSet()
    return errors to text
}

fun main(args: Array<String>) {
    val dirs = args.indices.filter { args[it] == "--dir" }.map { File(args[it + 1]) }
    val libraries = args.indices.filter { args[it] == "--stdlib" || args[it] == "--library" }.map { File(args[it + 1]) }
    val files = dirs.flatMap { dir ->
        dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.map { dir to it }.toList()
    }.sortedBy { it.second.path }
    require(files.isNotEmpty()) { "검사할 파일이 없습니다: $dirs" }

    var failed = 0
    for ((dir, file) in files) {
        val expected = expectedDiagnostics(file)
        val (actual, output) = compileAndCollectErrors(file, libraries)
        val name = file.relativeTo(dir.parentFile.parentFile.parentFile.parentFile).path
        if (expected.isEmpty()) {
            failed++
            println("실패  $name — ❌ 표시가 하나도 없습니다 (컴파일 실패 예제는 기대 오류를 표시해야 합니다)")
        } else if (expected == actual) {
            println("통과  $name — ${expected.joinToString { "${it.line}행 ${it.name}" }}")
        } else {
            failed++
            println("실패  $name")
            (expected - actual).forEach { println("      기대했지만 나지 않음: ${it.line}행 ${it.name}") }
            (actual - expected).forEach { println("      기대하지 않은 오류: ${it.line}행 ${it.name}") }
            println(output.prependIndent("      | "))
        }
    }
    println("컴파일 실패 기대 검사: ${files.size}개 파일, 실패 $failed")

    // --report <파일> --root <저장소 루트>: 진단 메시지 기록(JSON). 경로는 저장소 기준 상대 경로로 남긴다.
    if ("--report" in args) {
        val report = File(args[args.indexOf("--report") + 1])
        val root = File(args[args.indexOf("--root") + 1]).canonicalFile.invariantSeparatorsPath + "/"
        val kotlin = KotlinCompilerVersionHolder.version
        val json = buildString {
            appendLine("{")
            appendLine("  \"compiler\": \"$kotlin\",")
            appendLine("  \"diagnostics\": [")
            appendLine(reported.sortedWith(compareBy({ it["file"] as String }, { it["line"] as Int })).joinToString(",\n") { d ->
                val f = (d["file"] as String).removePrefix(root)
                "    { \"file\": \"$f\", \"line\": ${d["line"]}, \"name\": \"${d["name"]}\", \"message\": \"${(d["message"] as String).replace("\\", "\\\\").replace("\"", "\\\"")}\" }"
            })
            appendLine("  ]")
            appendLine("}")
        }
        report.parentFile.mkdirs()
        report.writeText(json)
        println("기록함: ${report.path}")
    }
    if (failed > 0) exitProcess(1)
}

private object KotlinCompilerVersionHolder {
    val version: String = runCatching {
        Class.forName("org.jetbrains.kotlin.config.KotlinCompilerVersion").getField("VERSION").get(null) as String
    }.getOrDefault("unknown")
}
