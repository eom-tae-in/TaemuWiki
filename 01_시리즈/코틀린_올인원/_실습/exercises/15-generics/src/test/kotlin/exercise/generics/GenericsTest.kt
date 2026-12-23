package exercise.generics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GenericsTest {
    @Test
    fun stackReturnsTheLastItemFirst() {
        val stack = Stack<String>()
        assertNull(stack.pop())
        stack.push("가")
        stack.push("나")
        assertEquals("나", stack.peek())
        assertEquals(2, stack.size)
        assertEquals(listOf("나", "가", null), listOf(stack.pop(), stack.pop(), stack.peek()))
    }

    @Test
    fun boundsWorksForAnythingComparable() {
        assertEquals(1 to 9, bounds(listOf(5, 1, 9, 3)))
        assertEquals("가" to "하", bounds(setOf("나", "하", "가")))
        assertEquals(7 to 7, bounds(listOf(7)))
        assertNull(bounds(emptyList<Int>()))
    }

    @Test
    fun boundsReadsOnce() {
        var reads = 0
        val once = Iterable {
            reads++
            listOf(3, 1, 2).iterator()
        }
        assertEquals(1 to 3, bounds(once))
        assertEquals(1, reads)
    }

    @Test
    fun feedOfNoticesIsAFeedOfPosts() {
        val feed = object : Feed<Notice> {
            override fun next(): Notice = Notice("점검 안내")
        }
        assertEquals("점검 안내", noticeTitle(feed))
    }

    @Test
    fun noticesMoveIntoPosts() {
        val notices = mutableListOf(Notice("하나"), Notice("둘"))
        val posts = mutableListOf(Post("처음"))
        archive(notices, posts)
        assertEquals(listOf("처음", "하나", "둘"), posts.map { it.title })
        assertEquals(0, notices.size)
    }

    @Test
    fun intListIsReallyChecked() {
        assertEquals(listOf(1, 2), asIntList(listOf(1, 2)))
        assertEquals(emptyList(), asIntList(emptyList<String>()))
        assertNull(asIntList(listOf(1, "둘")))
        assertNull(asIntList(listOf(1, null)))
        assertNull(asIntList("1, 2"))
        assertNull(asIntList(null))
    }

    @Test
    fun splitKeepsTheOrder() {
        val (words, rest) = listOf(1, "가", null, "나", 2.5).splitByType<String>()
        assertEquals(listOf("가", "나"), words)
        assertEquals(listOf(1, null, 2.5), rest)
    }

    @Test
    fun attributesRememberTheirTypes() {
        val name = Attribute<String>("name")
        val tags = Attribute<List<String>>("tags")
        val otherName = Attribute<Int>("name")
        val attributes = Attributes()
        attributes[name] = "다온"
        attributes[tags] = listOf("새 글")
        attributes.update(tags) { it + "공지" }
        attributes.update(otherName) { it + 1 }
        assertEquals(2, attributes[name]?.length)
        assertEquals(listOf("새 글", "공지"), attributes[tags])
        assertNull(attributes[otherName])
    }
}
