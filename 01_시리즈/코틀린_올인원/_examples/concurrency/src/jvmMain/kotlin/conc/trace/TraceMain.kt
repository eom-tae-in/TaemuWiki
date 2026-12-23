// 시각화 V17(conc-state-machine)의 실행 기록 생성기 — JVM 전용, 구현 세부를 관찰한다.
//
// conc.internals.runTeaDemo를 "그대로" 실행하면서
//   1) 로그 한 줄이 추가될 때마다: 누가(바깥/코루틴) 어느 줄에서 실행했는지 (스택 트레이스로 관찰)
//   2) 코루틴이 멈춰 있는 동안: 상태 머신 객체(continuation)의 필드 값 (리플렉션으로 관찰)
// 을 기록한다. 2)는 Kotlin/JVM 컴파일러의 구현 세부이므로 버전이 바뀌면 달라질 수 있다.
//
// 사용: TraceMainKt --root <시리즈 폴더> (--write | --check)
package conc.trace

import conc.internals.Pauser
import conc.internals.runTeaDemo
import java.io.File
import kotlin.coroutines.Continuation
import kotlin.coroutines.jvm.internal.CoroutineStackFrame
import kotlin.system.exitProcess

private const val SOURCE_FILE = "StateMachineDemo.kt"

/** 로그가 추가되는 순간을 관찰하는 목록. 예제 코드는 이 사실을 모른다. */
private class TracingLog(private val pauser: Pauser, private val sourceLines: List<String>) : ArrayList<String>() {
    val events = mutableListOf<Map<String, Any?>>()
    private var lastActor: String? = null
    private var suspensionCount = 0

    /** 인라인 함수(Continuation { … }) 안의 람다는 스택 트레이스에 원래 줄이 남지 않으므로 소스에서 찾는다. */
    private fun lineOfLiteral(text: String): Int? {
        val key = text.substringBefore(" (")
        val index = sourceLines.indexOfFirst { it.contains("\"$key") }
        return if (index >= 0) index + 1 else null
    }

    override fun add(element: String): Boolean {
        val stack = Throwable().stackTrace
        val coroutineFrame = stack.firstOrNull { it.methodName == "makeTea" }
        val driverFrame = stack.firstOrNull { it.methodName == "runTeaDemo" }
        val isCallback = coroutineFrame == null && stack.any { it.className.contains("\$\$inlined\$Continuation") }
        val actor = if (coroutineFrame != null) "coroutine" else "outside"
        val line = coroutineFrame?.lineNumber
            ?: (if (isCallback) lineOfLiteral(element) else null)
            ?: driverFrame?.lineNumber
        val machine = pausedMachine()

        // 실행 주체가 바뀌는 순간 = 중단 또는 재개가 일어난 순간
        if (lastActor == "coroutine" && actor == "outside" && machine != null) {
            suspensionCount += 1
            events += linkedMapOf(
                "type" to "suspend",
                "point" to suspensionCount,
                "line" to machine.suspendedAtLine,
                "jvm" to machine.toMap(),
            )
        } else if (lastActor == "outside" && actor == "coroutine" && suspensionCount > 0) {
            events += linkedMapOf("type" to "resume", "point" to suspensionCount)
        }
        if (lastActor == "coroutine" && actor == "outside" && machine == null && element.contains("종료")) {
            events += linkedMapOf("type" to "complete")
        }

        events += linkedMapOf(
            "type" to "log",
            "actor" to actor,
            "text" to element,
            "line" to line,
            // 바깥 코드가 지금 머물러 있는 줄. 코루틴이 실행되는 동안에도 바깥은 resumeOnce() 호출 안에 있다.
            "driverLine" to driverFrame?.lineNumber,
            "callback" to isCallback,
            "thread" to Thread.currentThread().name,
        )
        lastActor = actor
        return super.add(element)
    }

    /** Pauser가 보관 중인 continuation을 따라가 makeTea의 상태 머신 객체를 찾는다. */
    private fun pausedMachine(): MachineSnapshot? {
        val field = Pauser::class.java.getDeclaredField("saved").apply { isAccessible = true }
        val saved = field.get(pauser) as? Continuation<*> ?: return null
        // suspendCoroutine이 넘겨준 continuation(SafeContinuation)의 호출자 프레임이 makeTea의 상태 머신이다
        val machine = (saved as? CoroutineStackFrame)?.callerFrame ?: return null
        return MachineSnapshot.of(machine, continuationChain(saved))
    }
}

/**
 * Pauser가 보관한 continuation에서 시작해, 각 continuation이 "끝나면 이어서 실행할" 다음 continuation을 따라간다.
 * SafeContinuation은 delegate 필드, 컴파일러가 만든 상태 머신(BaseContinuationImpl)은 completion 필드에 다음 고리를 둔다.
 * 둘 다 표준 라이브러리 구현 세부이므로 학습용 관찰에만 쓴다.
 */
private fun continuationChain(start: Any): List<String> {
    val chain = mutableListOf<String>()
    var current: Any? = start
    while (current != null && chain.size < 10) {
        chain += current.javaClass.name
        current = nextLink(current)
    }
    return chain
}

private fun nextLink(obj: Any): Any? {
    var cls: Class<*>? = obj.javaClass
    while (cls != null) {
        for (name in listOf("delegate", "completion")) {
            val f = runCatching { cls.getDeclaredField(name) }.getOrNull() ?: continue
            f.isAccessible = true
            return f.get(obj)
        }
        cls = cls.superclass
    }
    return null
}

private class MachineSnapshot(
    val className: String,
    val fields: Map<String, Any?>,
    val suspendedAtLine: Int?,
    val chain: List<String>,
) {
    fun toMap(): Map<String, Any?> = linkedMapOf(
        "continuationClass" to className,
        "fields" to fields,
        "chain" to chain,
    )

    companion object {
        fun of(frame: CoroutineStackFrame, chain: List<String>): MachineSnapshot {
            val obj: Any = frame
            val fields = obj.javaClass.declaredFields
                .filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }
                .sortedBy { it.name }
                .associate { f ->
                    f.isAccessible = true
                    f.name to describe(f.get(obj))
                }
            return MachineSnapshot(obj.javaClass.name, fields, frame.getStackTraceElement()?.lineNumber, chain)
        }

        private fun describe(value: Any?): Any? = when (value) {
            null -> null
            is Int, is Long, is Boolean -> value
            is String -> value
            is Pauser -> "Pauser 객체"
            is List<*> -> "로그 목록(${value.size}줄)"
            else -> value.javaClass.simpleName.ifEmpty { value.javaClass.name }
        }
    }
}

// ---------------------------------------------------------------- 작은 JSON 직렬화기

internal fun toJson(value: Any?, indent: String = ""): String = when (value) {
    null -> "null"
    is String -> buildString {
        append('"')
        for (c in value) when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            else -> append(c)
        }
        append('"')
    }
    is Number, is Boolean -> value.toString()
    is Map<*, *> -> if (value.isEmpty()) "{}" else value.entries.joinToString(",\n", "{\n", "\n$indent}") { (k, v) ->
        "$indent  ${toJson(k.toString())}: ${toJson(v, "$indent  ")}"
    }
    is List<*> -> if (value.isEmpty()) "[]" else if (value.all { it !is Map<*, *> && it !is List<*> }) {
        value.joinToString(", ", "[", "]") { toJson(it) }
    } else {
        value.joinToString(",\n", "[\n", "\n$indent]") { "$indent  ${toJson(it, "$indent  ")}" }
    }
    else -> toJson(value.toString())
}

// ---------------------------------------------------------------- 진입점

fun main(args: Array<String>) {
    val root = File(args[args.indexOf("--root") + 1])
    val write = "--write" in args
    val check = "--check" in args
    require(write != check) { "--write 또는 --check 중 하나를 지정하세요" }

    val sourcePath = "_examples/concurrency/src/commonMain/kotlin/conc/internals/StateMachineDemo.kt"
    val pauser = Pauser()
    val log = TracingLog(pauser, File(root, sourcePath).readLines())
    val lines = runTeaDemo(log, pauser)

    val trace = linkedMapOf(
        "scene" to "conc-state-machine",
        "source" to sourcePath,
        "generator" to "_examples/concurrency/src/jvmMain/kotlin/conc/trace/TraceMain.kt",
        "verified_with" to linkedMapOf(
            "kotlin" to KotlinVersion.CURRENT.toString(),
            "jvm" to System.getProperty("java.specification.version"),
        ),
        "events" to log.events,
    )

    val outputs = sceneTraces().mapKeys { (path, _) -> File(root, path) } + mapOf(
        File(root, ".tools/viz/scenes/conc-state-machine/trace.json") to toJson(trace) + "\n",
        File(root, "_examples/golden/conc-state-machine-demo.txt") to lines.joinToString("\n") + "\n",
    )

    var failed = false
    for ((file, content) in outputs) {
        if (write) {
            file.parentFile.mkdirs()
            file.writeText(content)
            println("기록함: ${file.relativeTo(root)}")
        } else {
            val current = if (file.exists()) file.readText() else ""
            if (current != content) {
                failed = true
                System.err.println("불일치: ${file.relativeTo(root)} — generateTraces로 다시 만들고 차이를 검토하세요")
            } else {
                println("일치: ${file.relativeTo(root)}")
            }
        }
    }
    if (failed) exitProcess(1)
}
