// 02-03 도달 가능성 모델과 리스너 누수 예제의 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.memory

import kotlin.test.Test
import kotlin.test.assertEquals

class ReachabilityTest {
    @Test
    fun markFollowsReferencesFromRoots() {
        assertEquals(listOf("User", "Profile", "Avatar"), markReachable(exampleHeap, exampleRoots))
        assertEquals(setOf("Cart", "Item", "OldReport"), garbage(exampleHeap, exampleRoots))
    }

    @Test
    fun cycleIsCollectedByTracingButNotByRefCount() {
        assertEquals(setOf("OldReport"), garbageByRefCount(exampleHeap, exampleRoots))
    }

    @Test
    fun noRootsMeansEverythingIsGarbage() {
        assertEquals(exampleHeap.objects, garbage(exampleHeap, emptyList()))
    }

    @Test
    fun listenerKeepsScreenReachable() {
        val bus = EventBus()
        val screen = forgetToClose(bus)
        assertEquals(1, bus.listenerCount)
        bus.publish("새 알림")
        assertEquals("새 알림", screen.lastEvent)   // 닫지 않은 화면이 여전히 이벤트를 받는다
    }

    @Test
    fun closingRemovesTheLink() {
        val bus = EventBus()
        val screen = Screen(bus)
        screen.open()
        screen.close()
        assertEquals(0, bus.listenerCount)
        bus.publish("새 알림")
        assertEquals(null, screen.lastEvent)
    }

    @Test
    fun quizAnswers() {
        // 1번: 루트가 Item 하나뿐이면, 순환(Item ↔ Cart)만 남고 나머지는 정리 대상
        assertEquals(setOf("User", "Profile", "Avatar", "OldReport"), garbage(exampleHeap, listOf("Item")))
        // 3번: 루트가 Profile이면 User는 정리 대상, Avatar는 남는다
        assertEquals(listOf("Profile", "Avatar"), markReachable(exampleHeap, listOf("Profile")))
    }
}
