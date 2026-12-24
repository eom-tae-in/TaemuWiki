// 노트: 47-06. 파일 하나를 컴파일하며 FIR, IR, 로어링이 끝난 IR을 찍는다.
package compilerlab

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.streams.asSequence

/** 로어링 [phase]를 지나기 전이나 지난 뒤의 IR. */
fun dumpAround(source: Path, phase: String, moment: String): String {
    val folder = Files.createTempDirectory("ir")
    compile(listOf(source), "-Xphases-to-dump-$moment=$phase", "-Xdump-directory=$folder")
    val dump = Files.walk(folder).use { files -> files.asSequence().first { it.name.endsWith(".$phase.ir") } }
    return dump.readText()
}

fun main(arguments: Array<String>) {
    val source = Path.of(arguments.firstOrNull() ?: "src/main/kotlin/compilerlab/stages/NameTag.kt")
    compile(listOf(source), "-Xplugin=${System.getProperty("peek.jar")}")
    println("== 로어링 뒤\n" + dumpAround(source, "JvmIrValidationAfterLoweringPhase", "after"))
}
