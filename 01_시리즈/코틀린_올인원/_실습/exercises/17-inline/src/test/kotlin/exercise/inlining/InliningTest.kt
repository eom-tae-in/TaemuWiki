package exercise.inlining

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class InliningTest {
    @Test
    fun expandedCodeDoesTheSame() {
        val expected = mutableListOf<String>()
        val actual = mutableListOf<String>()
        assertEquals(ringTwice(expected), ringTwiceExpanded(actual))
        assertEquals(expected, actual)
    }

    @Test
    fun bannedWordEndsTheSearch() {
        val seen = mutableListOf<String>()
        assertEquals("바보", firstBanned(listOf("안녕", "", "하늘", "바보", "구름"), setOf("바보"), seen))
        assertEquals(listOf("안녕", "하늘"), seen)
        assertNull(firstBanned(listOf("", "안녕"), setOf("바보"), mutableListOf()))
    }

    @Test
    fun doorClosesHoweverTheBlockEnds() {
        val door = Door()
        assertEquals(true, door.whileOpen { door.open })
        assertFalse(door.open)
        assertEquals("열린 채로 봄", peek(door))
        assertFalse(door.open)
        assertFailsWith<IllegalStateException> { door.whileOpen { error("바람") } }
        assertFalse(door.open)
    }

    @Test
    fun handlerIsKeptForLater() {
        val inbox = Inbox()
        val received = mutableListOf<String>()
        assertEquals("알림 받기", register(inbox, { "알림 받기" }) { received += it })
        assertEquals(emptyList(), received)
        inbox.deliver("새 글")
        assertEquals(listOf("새 글"), received)
    }

    @Test
    fun handlerRunsBetweenTheMarks() {
        val inbox = Inbox()
        val log = mutableListOf<String>()
        registerMarked(inbox, log) { message ->
            if (message.isEmpty()) return@registerMarked
            log += message
        }
        inbox.deliver("가")
        inbox.deliver("")
        assertEquals(listOf("앞", "가", "뒤", "앞", "뒤"), log)
    }

    @Test
    fun storeMakesOnlyOnce() {
        val store = Store()
        assertEquals("값", store.getOrMake("열쇠") { "값" })
        assertEquals("값", store.getOrMake("열쇠") { error("다시 만들지 않아요") })
        assertEquals(1, store.made)
        assertFailsWith<IllegalArgumentException> { store.getOrMake("") { "값" } }
        assertEquals("빠져나감", leaveWithoutSaving(store))
        assertEquals(1, store.made)
    }

    private fun leaveWithoutSaving(store: Store): String {
        store.getOrMake("다른 열쇠") { return "빠져나감" }
        return "저장함"
    }
}
