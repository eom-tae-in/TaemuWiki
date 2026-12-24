package bike.ch27

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue as readOld
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jacksonMapperBuilder
import tools.jackson.module.kotlin.readValue

/** 같은 data class를 Jackson 2와 3의 Kotlin 모듈로 읽어요. */
class KotlinReadingTest {
    // #region kotlin
    data class Loose(val eventId: String, val points: Int)
    data class Strict(val eventId: String, val points: Int?) {
        init { requireNotNull(points) { "points가 없음" } }
    }
    // #endregion

    @Test fun `빠진 필드를 Kotlin으로 읽는다`() {
        val old = jacksonObjectMapper()
        val new = jacksonMapperBuilder().build()
        val noPoints = """{"eventId":"E1"}"""
        val noId = """{"points":200}"""
        told("점수 없음, Loose", { old.readOld<Loose>(noPoints) }, { new.readValue<Loose>(noPoints) })
        told("점수 없음, Strict", { old.readOld<Strict>(noPoints) }, { new.readValue<Strict>(noPoints) })
        told("번호 없음, Loose", { old.readOld<Loose>(noId) }, { new.readValue<Loose>(noId) })
    }

    private fun told(name: String, two: () -> Any, three: () -> Any) {
        fun result(read: () -> Any) = runCatching(read).fold({ "$it" }, { "거절" })
        println("$name: Jackson 2 ${result(two)} / Jackson 3 ${result(three)}")
    }
}
