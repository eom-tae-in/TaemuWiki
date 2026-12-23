// 노트: 13-03_가시성_변경자와_모듈
package core.classes

// region members
open class Vault(private val secret: String) {
    protected val hint: String = secret.take(1) + "*".repeat(secret.length - 1)
    internal var openCount: Int = 0
    var lastResult: String = "아직 없음"
        private set

    fun open(attempt: String): Boolean {
        openCount += 1
        lastResult = if (attempt == secret) "열림" else "실패"
        return attempt == secret
    }

    fun sameSecretAs(other: Vault): Boolean = secret == other.secret   // 같은 클래스라면 다른 객체의 private도 본다
}

class HintVault(secret: String) : Vault(secret) {
    fun showHint(): String = hint                                       // protected라 보인다
}
// endregion

// region file-private
private const val MAX_NAME = 10                                         // 이 파일 안에서만

private fun String.shorten(): String = if (length <= MAX_NAME) this else take(MAX_NAME) + "…"

fun displayName(name: String): String = name.trim().shorten()
// endregion

// region read-only-view
class Playlist {
    private val songs = mutableListOf<String>()
    val titles: List<String> get() = songs.toList()                     // 복사본을 보여 준다

    fun add(title: String) {
        require(title.isNotBlank()) { "제목이 비었어요" }
        songs += title
    }
}
// endregion
