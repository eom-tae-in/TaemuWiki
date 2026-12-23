package conc.hot

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class HotReviewTest {
    @Test
    fun quizzes() = runTest {
        assertEquals(listOf(1, 3, 4), quizState())
        assertEquals(listOf(1, 2, 3, 4) to listOf(2, 3, 4), quizShared())
    }

    private class FakeServer : DeliveryServer {
        var connected = 0
        var connectedTotal = 0

        override fun steps(): Flow<Step> = flow {
            emit(Step.COOKING)
            delay(300.milliseconds)
            emit(Step.ON_THE_WAY)
            delay(400.milliseconds)
            emit(Step.ARRIVED)
            delay(1.seconds * 1000)
        }.onStart { connected++; connectedTotal++ }.onCompletion { connected-- }

        override fun distances(): Flow<Int> = flow {
            for (distance in 3 downTo 0) {
                emit(distance)
                delay(200.milliseconds)
            }
        }
    }

    @Test
    fun delivery() = runTest {
        val server = FakeServer()
        val model = DeliveryModel(server, backgroundScope)
        assertEquals(DeliveryScreen(), model.screen.value)
        val seen = mutableListOf<String>()
        val screens = listOf("폰", "시계").map { name ->
            launch { model.screen.collect { if (name == "폰") seen += "$currentTime ${it.step.label} ${it.distance} ${it.favorite}" } }
        }
        delay(350.milliseconds)
        model.toggleFavorite()
        delay(450.milliseconds)
        assertEquals(1, server.connectedTotal)
        screens.forEach { it.cancel() }
        delay(4.seconds)
        assertEquals(1, server.connected)
        delay(2.seconds)
        assertEquals(0, server.connected)
        assertEquals(
            listOf("0 조리 중 null false", "300 배달 중 2 false", "350 배달 중 2 true", "400 배달 중 1 true", "600 배달 중 0 true", "700 도착 null true"),
            seen,
        )
    }
}
