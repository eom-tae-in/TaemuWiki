// 노트: 47-04. 증분 컴파일의 회차를 흉내 낸 작은 모형.
package compilerlab.recompile

// region model
/** 파일 하나. [signatures]는 밖에서 보이는 모양, [uses]는 이 파일이 부르는 이름이다. */
data class SourceFile(val signatures: Map<String, String>, val uses: Set<String> = emptySet())

typealias Project = Map<String, SourceFile>
// endregion

// region rounds
fun rounds(edited: Set<String>, before: Project, after: Project): List<Set<String>> = buildList {
    var dirty = edited
    while (dirty.isNotEmpty()) {
        add(dirty)
        val changedNames = dirty.flatMap { file ->
            val old = before.getValue(file).signatures
            val new = after.getValue(file).signatures
            (old.keys + new.keys).filter { old[it] != new[it] }
        }
        val done = flatten().toSet()
        dirty = after.filterValues { file -> file.uses.any(changedNames::contains) }.keys - done
    }
}
// endregion
