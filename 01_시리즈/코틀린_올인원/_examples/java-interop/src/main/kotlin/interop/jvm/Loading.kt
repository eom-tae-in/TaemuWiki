// 노트: 40-01_JVM_기초
package interop.jvm

// region loading
val log = mutableListOf<String>()

object Dictionary {
    init { log += "사전 준비" }
    fun size(): Int = 3
}

fun openApp(): List<String> {
    log += "앱 시작"
    log += "아직 사전을 안 썼어요"
    log += "단어 ${Dictionary.size()}개"
    return log
}
// endregion
