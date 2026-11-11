// 05-01 터미널·경로·환경 변수 — 셸이 경로를 해석하고 명령을 찾는 규칙을 작은 모형으로
// 실제 파일 시스템은 건드리지 않아요. 경로는 "/"로 구분하는 유닉스식으로 다뤄요.
package core.foundations.tools

// region resolve
/** 지금 위치(current)에서 입력한 경로(input)가 가리키는 절대 경로를 계산한다. */
fun resolve(current: String, input: String, home: String = "/home/me"): String {
    val start = when {
        input.startsWith("/") -> emptyList()                     // 절대 경로: 맨 위(/)에서 시작
        input == "~" || input.startsWith("~/") -> parts(home)    // ~: 홈 폴더에서 시작
        else -> parts(current)                                   // 상대 경로: 지금 위치에서 시작
    }
    val rest = parts(input.removePrefix("~"))
    val result = start.toMutableList()
    for (part in rest) {
        when (part) {
            "." -> {}                                            // .  : 지금 폴더 (그대로)
            ".." -> if (result.isNotEmpty()) result.removeAt(result.lastIndex)   // .. : 한 단계 위로
            else -> result += part                               // 그 밖: 그 이름의 폴더로 들어감
        }
    }
    return "/" + result.joinToString("/")
}

private fun parts(path: String): List<String> = path.split("/").filter { it.isNotEmpty() }
// endregion

// region path-lookup
/** 셸이 명령 이름을 실행 파일로 찾는 규칙: PATH의 폴더를 앞에서부터 보고, 처음 찾은 것을 쓴다. */
fun findCommand(name: String, path: String, files: Set<String>): String? {
    if (name.contains("/")) return name.takeIf { it in files }   // 경로를 직접 적으면 PATH를 보지 않는다
    for (dir in path.split(":")) {
        val candidate = "$dir/$name"
        if (candidate in files) return candidate
    }
    return null                                                  // command not found
}
// endregion

// region environment
/** 환경 변수는 "이름=값" 목록이다. 프로그램은 실행될 때 부모(셸)의 목록을 복사해 받는다. */
fun childEnvironment(parent: Map<String, String>, overrides: Map<String, String>): Map<String, String> =
    parent + overrides                                           // 자식에서 바꿔도 부모의 목록은 그대로
// endregion
