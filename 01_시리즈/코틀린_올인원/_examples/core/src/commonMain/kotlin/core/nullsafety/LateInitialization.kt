// 노트: 11-05_lateinit과_지연_초기화
package core.nullsafety

// region lateinit
class Player {
    lateinit var song: String                // 아직 값이 없다. 타입은 String이지 String?가 아니다

    fun choose(title: String) {
        song = title
    }

    fun play(): String = "재생: ${song.uppercase()}"     // null 검사가 필요 없다
}
// endregion

// region is-initialized
class Recorder {
    private lateinit var file: String

    fun open(name: String) {
        file = name
    }

    fun close(): String = if (::file.isInitialized) "$file 닫음" else "열린 파일 없음"
}
// endregion

// region lazy
class Report(private val rows: List<Int>) {
    var computed: Int = 0
        private set

    val total: Int by lazy {                 // 처음 읽을 때 한 번 계산하고 기억한다
        computed += 1
        rows.sum()
    }
}
// endregion

// region lazy-failure
class Settings(private val read: () -> String) {
    val theme: String by lazy { read() }
}

fun lazyAfterFailure(): List<String> {
    var attempts = 0
    val settings = Settings {
        attempts += 1
        if (attempts == 1) error("아직 준비 안 됨") else "어두운 테마"
    }
    val first = runCatching { settings.theme }.exceptionOrNull()?.message ?: "성공"
    return listOf(first, settings.theme, "시도 ${attempts}번")
}
// endregion

// region constructor-first
class PlayerWithSong(private val song: String) {        // 만들 때 받으면 빈 상태가 아예 없다
    fun play(): String = "재생: ${song.uppercase()}"
}

class EmptyPlayer {
    fun choose(title: String): PlayerWithSong = PlayerWithSong(title)
}
// endregion
