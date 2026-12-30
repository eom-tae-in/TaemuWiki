// 노트: 14-02_const와_최상위_프로퍼티
package core.delegation

// region const
const val MAX_LOGIN_TRIES = 3
const val LOGIN_GUIDE = "비밀번호는 ${MAX_LOGIN_TRIES}번까지 틀릴 수 있어요"

fun remaining(used: Int): Int = MAX_LOGIN_TRIES - used
// endregion

// region const-functions
const val APP_NAME = "  코틀린 가계부 ".trim()
const val LOG_TAG = "ledger".uppercase()
// endregion

// region top-level
val supportedLanguages: List<String> = listOf("ko", "en")   // 파일에 하나뿐인 프로퍼티
private var greetingCount = 0                                // 이 파일에서만 보인다

fun greet(language: String): String {
    greetingCount += 1
    val text = if (language in supportedLanguages && language == "ko") "안녕하세요" else "Hello"
    return "$text ($greetingCount)"
}
// endregion

// region annotation
@Deprecated(OLD_PRICE_MESSAGE, ReplaceWith("priceOf(menu)"))
fun price(menu: String): Int = priceOf(menu)

const val OLD_PRICE_MESSAGE = "priceOf를 쓰세요"

fun priceOf(menu: String): Int = if (menu == "라테") 4_500 else 4_000
// endregion

// region const-in-object
val configLog = mutableListOf<String>()

object Config {
    init { configLog += "Config 준비" }
    const val VERSION = 7
    val name: String = "앱"
}

fun constDoesNotTouchTheObject(): List<String> {
    configLog += "버전 ${Config.VERSION}"
    configLog += "이름 ${Config.name}"
    return configLog.toList()
}
// endregion
