package core.generics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GenericsTest {
    @Test
    fun whyGenerics() {
        assertEquals(2, anyBoxExample())
        assertEquals(listOf(2, 2027), boxExample())
        assertEquals(3, pantryExample())
    }

    @Test
    fun basics() {
        assertEquals("나" to 3, middleExamples())
        assertEquals("인사" to 5, labeledExample().let { it.label to it.content })
        assertEquals(7, largest(listOf(3, 7, 5)))
        assertEquals("하람", largest(listOf("다온", "하람")))
        assertNull(largest(emptyList<Int>()))
        assertEquals("라테", cheapestName(listOf(Coffee("모카", 5_500), Coffee("라테", 4_500))))
        assertEquals(listOf("라테"), affordableNames())
        assertEquals(listOf("없음", "1"), listOf(describe(null), describe(1)))
        assertEquals(listOf("가", "나"), listOf(orDefault(null, "가"), orDefault<String?>("나", "가")))
        assertEquals(4, inferExamples())
        assertEquals(1L to "첫째", longKey.label to longKey.content)
        assertEquals("1", describeSafely(1))
    }

    @Test
    fun variance() {
        assertEquals("나비, 보리", rollCallExample())
        assertEquals("나비 입양", adopted)
        assertEquals("보리 진료", visited)
        assertEquals(listOf("나비", "보리", "나비"), functionTypeExamples())
        assertTrue(Holder("가").isSameAs("가"))
        assertEquals("가", Holder("가").current())
    }

    @Test
    fun projections() {
        assertEquals(listOf("바둑이", "나비", "보리"), copyFromExample())
        assertEquals(2 to 2, addCatsExample())
        val cats = mutableListOf(Cat("나비"))
        val animals = mutableListOf<Animal>()
        move(cats, animals)
        assertEquals(0 to 1, cats.size to animals.size)
        assertEquals(6.0, arrayTotal)
        assertEquals(listOf("2개, 첫째는 1", "1개, 첫째는 가", "0개, 첫째는 null"), starExamples())
        assertEquals(3, clearAll(listOf(mutableListOf(1, 2), mutableListOf("가"))))
        val target = mutableListOf<Animal>()
        copyAnimals(animals, target)
        assertEquals(1, target.size)
    }

    @Test
    fun erasure() {
        assertTrue(sameClass())
        assertEquals(listOf("목록 2개", "맵 1개", "그 밖"), listOf(listOf(1, 2), mapOf(1 to 2), 3).map(::kindOf))
        assertEquals(listOf("순서 있음: 2", "순서 없음"), listOf(reserve(listOf("다온")), reserve(setOf("다온"))))
        assertEquals(2, pollutedWords().size)
        assertEquals(listOf("가"), toWords(listOf("가")))
        assertNull(toWords(listOf("가", 1)))
        assertEquals(listOf(true, false) to 1, typedBoxExample())
    }

    @Test
    fun reified() {
        assertEquals(listOf("가", 1, null), firstOfExamples())
        assertEquals("가", firstWordExpanded(listOf(1, "가")))
        assertEquals("가", firstOf(listOf(1, "가"), String::class))
        assertEquals("Cat", nameOf<Cat>())
        assertEquals(2, nestedExample())
        assertEquals(listOf(listOf("가", "나"), 2), standardExamples())
        assertEquals(1, countOf<Int>(listOf(1, "가")))
        assertEquals(listOf("나비", null), registryExample())
    }

    @Test
    fun design() {
        assertEquals(listOf("나비", "나비", "빈자리"), splitRolesExample())
        assertEquals(countBefore(listOf(1)), countAfter(listOf("가")))
        assertEquals("라테", cheaperName)
        assertEquals(4_500, cheaperLost(Coffee("라테", 4_500), Coffee("모카", 5_500)).price)
        val store = RawStore(mapOf("age" to 20))
        assertEquals(20, store.get<Int>("age"))
        assertNull(store.get<String>("age"))
    }

    @Test
    fun review() {
        assertEquals(listOf(1, 1, 2), quizVariance())
        assertEquals(listOf(true, true, true, false), quizErasure())
        assertEquals(listOf(16, 2, listOf("코틀린"), listOf("fontSize", "recent")), settingsExample())
    }
}
