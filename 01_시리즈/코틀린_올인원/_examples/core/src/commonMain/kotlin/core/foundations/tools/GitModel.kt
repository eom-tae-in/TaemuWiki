// 05-02 Git 기초 — 작업 트리·스테이징 영역·커밋·브랜치의 관계를 작은 모형으로
// 실제 Git 저장소는 건드리지 않아요. 파일 삭제·이름 바꾸기·병합은 다루지 않아요.
package core.foundations.tools

// region commit
/** 커밋: 그 순간 파일 전체의 스냅숏. 부모(바로 앞 커밋)를 기억해서 역사가 이어진다. */
class Commit(val message: String, val parent: Commit?, val files: Map<String, String>)

fun history(from: Commit?): List<String> =
    generateSequence(from) { it.parent }.map { it.message }.toList()   // 최신 커밋부터 거슬러 올라간다
// endregion

// region three-areas
class ToyGit {
    val workingTree = mutableMapOf<String, String>()             // 작업 트리: 편집기로 고치는 파일
    var stagingArea = mapOf<String, String>()                    // 스테이징 영역: 다음 커밋에 담을 내용
    val branches = mutableMapOf<String, Commit?>("main" to null) // 브랜치 이름 → 그 브랜치의 최신 커밋
    var currentBranch = "main"
    val head: Commit? get() = branches[currentBranch]            // HEAD: 지금 브랜치의 최신 커밋

    /** git add: 지금 이 순간의 파일 내용을 스테이징 영역에 복사한다. */
    fun add(path: String) {
        stagingArea = stagingArea + (path to workingTree.getValue(path))
    }

    /** git commit: 작업 트리가 아니라 스테이징 영역을 스냅숏으로 남긴다. */
    fun commit(message: String) {
        check(stagingArea != head?.files.orEmpty()) { "커밋할 내용이 스테이징 영역에 없어요" }
        branches[currentBranch] = Commit(message, parent = head, files = stagingArea)
    }
}
// endregion

// region status
/** git status --short: 왼쪽 글자는 "커밋 ↔ 스테이징", 오른쪽 글자는 "스테이징 ↔ 작업 트리"의 차이. */
fun status(git: ToyGit): List<String> {
    val lines = mutableListOf<String>()
    for (path in (git.workingTree.keys + git.stagingArea.keys).sorted()) {
        val committed = git.head?.files?.get(path)
        val staged = git.stagingArea[path]
        val working = git.workingTree[path]
        if (staged == null) {
            lines += "?? $path"                                  // Git이 아직 추적하지 않는 새 파일
            continue
        }
        val left = if (committed == null) "A" else if (staged != committed) "M" else " "
        val right = if (working != staged) "M" else " "
        if (left + right != "  ") lines += "$left$right $path"
    }
    return lines
}
// endregion

// region branch
/** git switch -c: 새 브랜치는 파일 복사본이 아니라, 지금 커밋을 가리키는 이름 하나다. */
fun createAndSwitch(git: ToyGit, branch: String) {
    require(branch !in git.branches) { "이미 있는 브랜치예요: $branch" }
    git.branches[branch] = git.head
    git.currentBranch = branch
}

/** git switch: 그 브랜치의 최신 커밋으로 작업 트리를 바꾼다. */
fun switchTo(git: ToyGit, branch: String) {
    require(branch in git.branches) { "없는 브랜치예요: $branch" }
    // 단순하게 만든 규칙. 실제 Git은 바꾸다가 덮어쓰게 될 변경이 있을 때만 거부한다.
    check(status(git).all { it.startsWith("??") }) { "커밋하지 않은 변경이 있어요" }
    git.workingTree -= git.stagingArea.keys
    git.currentBranch = branch
    git.stagingArea = git.head?.files.orEmpty()
    git.workingTree += git.stagingArea
}
// endregion
