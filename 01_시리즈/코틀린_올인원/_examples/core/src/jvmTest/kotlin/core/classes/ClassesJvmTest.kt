package core.classes

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClassesJvmTest {
    @Test
    fun openMembersSeeUninitializedPropertiesInTheConstructor() {
        val log = mutableListOf<String>()
        ProfileScreen("다온", log)
        assertEquals(listOf("Screen: null", "ProfileScreen: 다온 님"), log)
        assertEquals("변이 0개", Triangle().summary)
    }

    @Test
    fun leakedThisIsSeenHalfBuilt() {
        val registry = Registry()
        val member = Member(registry, "다온")
        assertEquals(listOf("다온 0등급"), registry.names)
        assertEquals("다온 5등급", member.describe())
    }

    @Test
    fun changedKeyIsLostInAHashSet() {
        val tags = brokenKey()
        assertFalse(Tag("바다") in tags)
        assertFalse(tags.first() in tags)
    }

    @Test
    fun valueClassParametersAreTheUnderlyingType() {
        assertEquals(listOf("maybe(UserId)", "plain(int)"), parameterTypes())
    }

    @Test
    fun plainObjectPrintsAHash() {
        assertTrue(PlainEnd.toString().startsWith("core.classes.PlainEnd@"))
    }
}
