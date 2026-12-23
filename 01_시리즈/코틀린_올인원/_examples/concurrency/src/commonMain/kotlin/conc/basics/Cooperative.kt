// 협력형 스케줄러 (노트 04-07_선점형과_협력형_멀티태스킹)
package conc.basics

// region scheduler
fun runInTurns(tasks: Map<String, Iterator<String>>): List<String> {
    val log = mutableListOf<String>()
    val waiting = ArrayDeque(tasks.entries)
    while (waiting.isNotEmpty()) {
        val (name, task) = waiting.removeFirst()
        if (!task.hasNext()) continue
        log += "$name: ${task.next()}"
        waiting.addLast(tasks.entries.first { it.key == name })
    }
    return log
}
// endregion

// region polite
fun polite(): Iterator<String> = iterator {
    yield("물 올리기")
    yield("면 넣기")
}

fun greedy(): Iterator<String> = iterator {
    val done = mutableListOf<String>()
    done += "설거지"
    done += "청소"
    done += "빨래"
    yield(done.joinToString())
}
// endregion
