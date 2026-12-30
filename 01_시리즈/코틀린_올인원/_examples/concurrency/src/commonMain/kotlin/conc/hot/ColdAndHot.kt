// 콜드 스트림과 핫 스트림 — 노래 파일은 틀 때마다 처음부터, 라디오는 켠 순간부터
package conc.hot

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

private val playlist = listOf("봄", "여름", "가을")

// region cold
fun songFile(log: MutableList<String>): Flow<String> = flow {
    for (song in playlist) {
        log += "파일: $song"
        emit(song)
        delay(100.milliseconds)
    }
}
// endregion

// region hot
class RadioStation(private val log: MutableList<String>) {
    private val onAir = MutableSharedFlow<String>()
    val songs: SharedFlow<String> = onAir.asSharedFlow()

    suspend fun broadcast() {
        for (song in playlist) {
            log += "방송국: $song"
            onAir.emit(song)
            delay(100.milliseconds)
        }
    }
}
// endregion

// region listen
fun CoroutineScope.listen(name: String, songs: Flow<String>, log: MutableList<String>): Job =
    launch { songs.collect { log += "$name: $it" } }
// endregion

// region two-files
suspend fun playFile(log: MutableList<String>) = coroutineScope {
    val songs = songFile(log)
    listen("민지", songs, log)
    delay(150.milliseconds)
    listen("준호", songs, log)
}
// endregion

// region radio
suspend fun playRadio(log: MutableList<String>) = coroutineScope {
    val radio = RadioStation(log)
    launch { radio.broadcast() }
    delay(50.milliseconds)
    val minji = listen("민지", radio.songs, log)
    delay(100.milliseconds)
    val junho = listen("준호", radio.songs, log)
    delay(150.milliseconds)
    log += "방송이 끝났는데 민지는 듣는 중? ${minji.isActive}"
    minji.cancel()
    junho.cancel()
}
// endregion
