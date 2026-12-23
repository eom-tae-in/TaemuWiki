package core.classes

import kotlin.test.Test
import kotlin.test.assertEquals

class ClassesJsTest {
    @Test
    fun uninitializedPropertiesAreUndefined() {
        assertEquals("변이 undefined개", Triangle().summary)
        val log = mutableListOf<String>()
        ProfileScreen("다온", log)
        assertEquals(listOf("Screen: undefined", "ProfileScreen: 다온 님"), log)
    }
}
