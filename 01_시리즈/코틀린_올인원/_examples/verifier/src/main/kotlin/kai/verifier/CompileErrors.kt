// 컴파일 실패 기대 검사.
// 각 파일을 단독으로 컴파일해서, "// ❌ 컴파일 오류(진단 이름)" 표시가 붙은 줄에서만 그 진단의 오류가 나는지 확인한다.
// 표시가 없는 줄의 오류, 표시했는데 나지 않은 오류, 다른 진단 이름은 모두 실패로 본다.
//
// 한 줄에서 여러 진단이 나면 쉼표로 이어 적는다: "// ❌ 컴파일 오류(A, B)"
// "// ⚠️ 컴파일 경고(진단 이름)"이 하나라도 있는 파일은 경고도 같은 방식으로 비교한다.
// "// 컴파일 옵션: -X…" 줄이 있으면 그 파일에만 옵션을 넣어 컴파일한다 (실험 기능용).
//
// 사용: CompileErrorsKt --dir <compileErrors 폴더> [--dir <폴더> …] --stdlib <kotlin-stdlib.jar> [--library <jar> …] [--plugin <컴파일러 플러그인.jar> …]
package kai.verifier

import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.nio.file.Files
import kotlin.system.exitProcess

private val EXPECTED_ERROR = Regex("""//\s*❌\s*컴파일 오류\(([A-Z0-9_, ]+)\)""")
private val EXPECTED_WARNING = Regex("""//\s*⚠️\s*컴파일 경고\(([A-Z0-9_, ]+)\)""")
private val COMPILER_OPTIONS = Regex("""^//\s*컴파일 옵션:\s*(.+)$""")
private val DIAGNOSTIC_LINE = Regex("""^(.+?):(\d+):(\d+): (error|warning): \[([A-Z0-9_]+)] (.*)$""")

enum class Severity(val label: String) { ERROR("오류"), WARNING("경고") }

data class Diagnostic(val line: Int, val name: String, val severity: Severity = Severity.ERROR)

/** 시각화가 실제 컴파일러 메시지를 보여줄 수 있도록 남기는 기록 (--report). 메시지는 버전마다 다를 수 있어 비교하지 않는다. */
private val reported = mutableListOf<Map<String, Any>>()

fun expectedDiagnostics(file: File): Set<Diagnostic> =
    file.readLines().flatMapIndexed { index, text ->
        listOf(EXPECTED_ERROR to Severity.ERROR, EXPECTED_WARNING to Severity.WARNING).flatMap { (pattern, severity) ->
            pattern.find(text)?.groupValues?.get(1)?.split(",").orEmpty().map { Diagnostic(index + 1, it.trim(), severity) }
        }
    }.toSet()

fun compilerOptions(file: File): List<String> =
    file.readLines().firstNotNullOfOrNull { COMPILER_OPTIONS.find(it) }
        ?.groupValues?.get(1)?.trim()?.split(Regex("\\s+"))
        .orEmpty()

fun compileAndCollect(file: File, libraries: List<File>, plugins: List<File>, severities: Set<Severity>): Pair<Set<Diagnostic>, String> {
    val out = Files.createTempDirectory("kai-compile-errors").toFile()
    val buffer = ByteArrayOutputStream()
    PrintStream(buffer, true, Charsets.UTF_8).use { stream ->
        K2JVMCompiler().exec(
            stream,
            "-no-stdlib", "-no-reflect",
            "-classpath", libraries.joinToString(File.pathSeparator) { it.absolutePath },
            "-Xrender-internal-diagnostic-names",
            *plugins.map { "-Xplugin=${it.absolutePath}" }.toTypedArray(),
            *compilerOptions(file).toTypedArray(),
            "-d", out.absolutePath,
            file.absolutePath,
        )
    }
    out.deleteRecursively()
    val text = buffer.toString(Charsets.UTF_8)
    val diagnostics = text.lines().mapNotNull { DIAGNOSTIC_LINE.find(it) }.mapNotNull { match ->
        val (_, line, _, severityName, name, message) = match.destructured
        val severity = Severity.valueOf(severityName.uppercase())
        if (severity !in severities) return@mapNotNull null
        reported += mapOf(
            "file" to file.invariantSeparatorsPath,
            "line" to line.toInt(),
            "name" to name,
            "message" to message,
        )
        Diagnostic(line.toInt(), name, severity)
    }.toSet()
    return diagnostics to text
}

fun main(args: Array<String>) {
    val dirs = args.indices.filter { args[it] == "--dir" }.map { File(args[it + 1]) }
    val libraries = args.indices.filter { args[it] == "--stdlib" || args[it] == "--library" }.map { File(args[it + 1]) }
    val plugins = args.indices.filter { args[it] == "--plugin" }.map { File(args[it + 1]) }
    val files = dirs.flatMap { dir ->
        dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.map { dir to it }.toList()
    }.sortedBy { it.second.path }
    require(files.isNotEmpty()) { "검사할 파일이 없습니다: $dirs" }

    var failed = 0
    for ((dir, file) in files) {
        val expected = expectedDiagnostics(file)
        val severities = expected.mapTo(mutableSetOf(Severity.ERROR)) { it.severity }
        val (actual, output) = compileAndCollect(file, libraries, plugins, severities)
        val name = file.relativeTo(dir.parentFile.parentFile.parentFile.parentFile).path
        if (expected.isEmpty()) {
            failed++
            println("실패  $name — ❌나 ⚠️ 표시가 하나도 없습니다 (이 폴더의 예제는 기대하는 진단을 표시해야 합니다)")
        } else if (expected == actual) {
            println("통과  $name — ${expected.joinToString { "${it.line}행 ${it.name}" }}")
        } else {
            failed++
            println("실패  $name")
            (expected - actual).forEach { println("      기대했지만 나지 않음: ${it.line}행 ${it.severity.label} ${it.name}") }
            (actual - expected).forEach { println("      기대하지 않은 ${it.severity.label}: ${it.line}행 ${it.name}") }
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
