package core.delegation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DelegationJvmTest {
    private fun fields(type: Class<*>): Set<String> = type.declaredFields.map { it.name }.toSet()

    @Test
    fun onlyStoredPropertiesHaveFields() {
        assertEquals(setOf("width", "height"), fields(Rectangle::class.java))
        assertEquals(setOf("celsius"), fields(Thermostat::class.java))
        assertEquals(setOf("kilometers", "storedLabel"), fields(Trip::class.java))
    }

    @Test
    fun explicitBackingFieldIsTheOnlyField() {
        assertEquals(setOf("items"), fields(Cart::class.java))
        assertEquals("MutableReading", Sensor::class.java.getDeclaredField("reading").type.simpleName)
        assertEquals("Reading", Sensor::class.java.getMethod("getReading").returnType.simpleName)
    }

    @Test
    fun delegatesAreStoredNextToTheProperty() {
        assertEquals(setOf("\$\$delegatedProperties", "score\$delegate"), fields(Player::class.java))
        assertEquals(setOf("durationSeconds"), fields(Video::class.java))
    }

    @Test
    fun mapDelegateFailsLateWhenTheTypeIsWrong() {
        val profile = Profile(mapOf("name" to "다온", "age" to "스물"))
        assertFailsWith<ClassCastException> { profile.age }
    }
}
