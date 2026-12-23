// 05-03 빌드와 의존성 기초 — 버전 비교, 전이 의존성 해석, 작업 순서를 작은 모형으로
// 실제 Gradle은 훨씬 많은 규칙을 다뤄요. 여기서는 기본 규칙의 뼈대만 옮겼어요.
package core.foundations.tools

// region version
/** 시맨틱 버전: 주(major).부(minor).수(patch) */
data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {
    override fun compareTo(other: Version): Int =
        compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })   // 글자가 아니라 숫자로, 왼쪽부터
}

fun version(text: String): Version {
    val (major, minor, patch) = text.split(".").map { it.toInt() }
    return Version(major, minor, patch)
}

/** 시맨틱 버전의 약속: 주 버전이 같으면(0은 제외) 더 높은 버전으로 올려도 기존 코드가 동작한다. */
fun promisesCompatibility(from: Version, to: Version): Boolean =
    from.major > 0 && from.major == to.major && to >= from
// endregion

// region resolve
/** 라이브러리 하나: 이름, 버전, 그리고 이 라이브러리가 필요로 하는 다른 라이브러리들 */
class Library(val name: String, val version: Version, val needs: Map<String, Version> = emptyMap())

/** 직접 적은 의존성에서 시작해, 필요한 것을 따라가며 모은다. 같은 이름이 겹치면 높은 버전 하나만 고른다. */
fun resolveDependencies(direct: Map<String, Version>, repository: List<Library>): Map<String, Version> {
    val selected = mutableMapOf<String, Version>()
    val waiting = ArrayDeque(direct.toList())
    while (waiting.isNotEmpty()) {
        val (name, version) = waiting.removeFirst()
        val current = selected[name]
        if (current != null && current >= version) continue          // 이미 같거나 높은 버전을 골랐다
        val library = repository.find { it.name == name && it.version == version }
            ?: error("Could not find $name:$version")                 // 저장소에 그런 버전이 없다
        selected[name] = version
        waiting += library.needs.toList()                             // 전이 의존성도 차례를 기다린다
    }
    return selected
}
// endregion

// region task-order
/** 작업(task) 하나를 요청하면, 그 작업이 필요로 하는 작업부터 한 번씩 실행한다. */
fun executionOrder(requested: String, dependsOn: Map<String, List<String>>): List<String> {
    val order = mutableListOf<String>()
    fun visit(task: String) {
        if (task in order) return
        for (needed in dependsOn[task].orEmpty()) visit(needed)
        order += task
    }
    visit(requested)
    return order
}
// endregion
