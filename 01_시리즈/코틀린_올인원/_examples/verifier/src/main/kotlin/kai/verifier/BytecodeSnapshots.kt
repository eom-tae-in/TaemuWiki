// 바이트코드 스냅숏 생성·검사.
// snapshots.txt에 적힌 클래스들을 javap -c -p로 풀어 정규화한 텍스트를 <out>/<이름>.txt로 쓰거나(--write) 비교한다(--check).
// 정규화: 상수 풀 번호(#12, #3.#4 등)는 무관한 변경에도 바뀌므로 "#_"로 바꾼다. 메서드마다 // region 표식을 둘러
// 본문이 snippet="…/이름.txt#클래스.메서드"로 특정 메서드만 가져갈 수 있게 한다. (ADR-0002)
//
// 사용: BytecodeSnapshotsKt --spec <snapshots.txt> --out <폴더> --kotlin <버전>
//        --set 이름=클래스패스 [--set …] (--write | --check)
package kai.verifier

import java.io.File
import java.util.jar.JarFile
import kotlin.system.exitProcess

data class SnapshotSpec(val name: String, val patterns: List<String>, val set: String)

fun readSpec(file: File): List<SnapshotSpec> = file.readLines()
    .map { it.trim() }
    .filter { it.isNotEmpty() && !it.startsWith("#") }
    .map { line ->
        val parts = line.split("|").map { it.trim() }
        require(parts.size == 3) { "형식 오류: $line" }
        SnapshotSpec(parts[0], parts[1].split(Regex("\\s+")), parts[2])
    }

private fun classNamesIn(entry: File): Sequence<String> = when {
    entry.isDirectory -> entry.walkTopDown()
        .filter { it.isFile && it.extension == "class" }
        .map { it.relativeTo(entry).path.removeSuffix(".class").replace(File.separatorChar, '.') }
    entry.isFile && entry.extension == "jar" -> JarFile(entry).use { jar ->
        jar.entries().asSequence().map { it.name }
            .filter { it.endsWith(".class") && !it.startsWith("META-INF") }
            .map { it.removeSuffix(".class").replace('/', '.') }
            .toList().asSequence()
    }
    else -> emptySequence()
}

fun resolveClasses(patterns: List<String>, classpath: String): List<String> {
    val entries = classpath.split(File.pathSeparator).filter { it.isNotBlank() }.map(::File)
    val result = linkedSetOf<String>()
    for (pattern in patterns) {
        if (pattern.endsWith("*")) {
            val prefix = pattern.dropLast(1)
            val matches = entries.asSequence()
                .filter { it.isDirectory || !it.name.startsWith("kotlin-compiler") }
                .flatMap { classNamesIn(it) }
                .filter { it.startsWith(prefix) }
                .toSortedSet()
            require(matches.isNotEmpty()) { "일치하는 클래스가 없습니다: $pattern" }
            result += matches
        } else {
            result += pattern
        }
    }
    return result.toList()
}

private val CONSTANT_REF = Regex("""#\d+(\.#\d+)?(,\s+\d+)?""")
private val CLASS_HEADER = Regex("""^(?:public |final |abstract |private |protected |static |synthetic )*(?:class|interface) ([\w.$]+)""")
private val MEMBER_NAME = Regex("""([\w$<>.]+)\(""")

/** javap 출력의 상수 풀 번호를 지우고, 메서드마다 // region 클래스.메서드 표식을 두른다. */
fun normalize(javap: String): String {
    val lines = javap.lines()
        .filterNot { it.startsWith("Picked up JAVA_TOOL_OPTIONS") }
        .map { it.replace(CONSTANT_REF, "#_").replace(Regex("""#_\s+//"""), "#_ //").trimEnd() }
    val out = StringBuilder()
    var currentClass = ""
    var inMethod = false
    val used = mutableMapOf<String, Int>()
    fun close() { if (inMethod) { out.appendLine("// endregion"); inMethod = false } }

    for ((i, line) in lines.withIndex()) {
        val header = CLASS_HEADER.find(line)
        if (header != null) {
            close()
            currentClass = header.groupValues[1].substringAfterLast('.')
            // 클래스 선언과 필드 목록: // region 클래스.header
            out.appendLine("// region $currentClass.header")
            inMethod = true
            out.appendLine(line)
            continue
        }
        val isMember = line.startsWith("  ") && !line.startsWith("   ") && line.endsWith(";")
        val nextIsCode = lines.getOrNull(i + 1)?.trim() == "Code:"
        if (isMember && nextIsCode) {
            close()
            val raw = if (line.trim() == "static {};") "<clinit>"
            else MEMBER_NAME.find(line)?.groupValues?.get(1)?.substringAfterLast('.') ?: "?"
            val name = if (raw == currentClass) "<init>" else raw
            val key = "$currentClass.$name"
            val n = (used[key] ?: 0) + 1
            used[key] = n
            out.appendLine("// region " + if (n == 1) key else "$key~$n")
            inMethod = true
        } else if (line == "}") {
            close()
        }
        out.appendLine(line)
    }
    close()
    return out.toString().trimEnd() + "\n"
}

fun runJavap(classes: List<String>, classpath: String): String {
    val javap = File(System.getProperty("java.home"), "bin/javap").absolutePath
    val process = ProcessBuilder(listOf(javap, "-c", "-p", "-cp", classpath) + classes)
        .redirectErrorStream(true)
        .start()
    val text = process.inputStream.bufferedReader(Charsets.UTF_8).readText()
    check(process.waitFor() == 0) { "javap 실패:\n$text" }
    return text
}

fun main(args: Array<String>) {
    fun arg(name: String) = args[args.indexOf(name) + 1]
    val spec = readSpec(File(arg("--spec")))
    val outDir = File(arg("--out"))
    val kotlin = arg("--kotlin")
    val sets = args.indices.filter { args[it] == "--set" }.associate {
        val (k, v) = args[it + 1].split("=", limit = 2)
        k to v
    }
    val write = "--write" in args
    require(write != ("--check" in args)) { "--write 또는 --check 중 하나를 지정하세요" }

    var failed = false
    for (s in spec) {
        val cp = sets[s.set] ?: error("클래스패스 집합이 없습니다: ${s.set}")
        val classes = resolveClasses(s.patterns, cp)
        val header = buildString {
            appendLine("# 바이트코드 스냅숏: ${s.name}")
            appendLine("# Kotlin $kotlin · JDK ${System.getProperty("java.specification.version")} · javap -c -p · 클래스패스 집합: ${s.set}")
            appendLine("# 생성: _examples/verifier (BytecodeSnapshots.kt). 손으로 고치지 마세요. 상수 풀 번호는 #_로 정규화했습니다.")
            appendLine()
        }
        val text = header + normalize(runJavap(classes, cp))
        val file = File(outDir, "${s.name}.txt")
        if (write) {
            file.parentFile.mkdirs()
            file.writeText(text)
            println("기록함: ${file.path} (${classes.size}개 클래스)")
        } else if (!file.exists() || file.readText() != text) {
            failed = true
            System.err.println("불일치: ${file.path} — 컴파일러 출력이 바뀌었습니다. 차이를 검토하고 심화 절을 outdated로 표시하세요.")
        } else {
            println("일치: ${file.path}")
        }
    }
    if (failed) exitProcess(1)
}
