package ser

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

@Serializable
sealed interface Named

@Serializable
@SerialName("a")
data class HasType(val type: String) : Named

class PolymorphismFactsTest {
    @Test
    fun objectWithAndWithoutTag() {
        assertEquals("{}", Json.encodeToString(FreePayment))
        assertEquals("""{"type":"free"}""", Json.encodeToString<Payment>(FreePayment))
        assertEquals("""[{"amount":1,"last4":"1"}]""", Json.encodeToString(listOf(CardPayment(1, "1"))))
    }

    @Test
    fun tagCanComeLast() {
        assertEquals(CashPayment(1), Json.decodeFromString<Payment>("""{"amount":1,"type":"cash"}"""))
    }

    @Test
    fun propertyNamedTypeCollides() {
        assertFails { Json.encodeToString<Named>(HasType("x")) }
    }

    @Test
    fun sealedCanHaveDefault() {
        val tolerant = Json {
            ignoreUnknownKeys = true
            serializersModule = SerializersModule {
                polymorphic(Payment::class) { defaultDeserializer { FreePayment.serializer() } }
            }
        }
        assertEquals(FreePayment, tolerant.decodeFromString<Payment>("""{"type":"bitcoin","amount":5000}"""))
    }
}
