// 노트: 62-08_SupervisorJob을_인자로_넘기는_실수
package conc.cases

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlin.time.Duration.Companion.milliseconds

class Album(private val broken: Set<String> = emptySet()) {
    val uploaded = mutableListOf<String>()
    val errors = mutableListOf<String>()
    val handler = CoroutineExceptionHandler { _, error -> errors += error.message.orEmpty() }

    suspend fun upload(photo: String) {
        delay(if (photo in broken) 100.milliseconds else 200.milliseconds)
        if (photo in broken) error("$photo 파일이 깨졌어요")
        uploaded += photo
    }
}

// region misplaced
fun CoroutineScope.uploadAll(album: Album, photos: List<String>): Job =
    launch(SupervisorJob() + album.handler) {   // 한 장이 실패해도 나머지는 계속하려고
        for (photo in photos) launch { album.upload(photo) }
    }
// endregion

// region fixed
fun CoroutineScope.uploadAllSupervised(album: Album, photos: List<String>): Job =
    launch(album.handler) {
        supervisorScope {
            for (photo in photos) launch { album.upload(photo) }
        }
    }
// endregion

// region tree
/** 스코프의 나무에 달린 코루틴이 모두 몇 개인지 */
fun Job.descendants(): Int = children.sumOf { 1 + it.descendants() }
// endregion

fun CoroutineScope.running(): Int = coroutineContext.job.descendants()
