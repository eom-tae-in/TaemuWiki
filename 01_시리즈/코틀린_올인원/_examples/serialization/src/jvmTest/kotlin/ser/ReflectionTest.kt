package ser

import com.google.gson.Gson
import kotlinx.serialization.MissingFieldException
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertFailsWith

class ReflectionTest {
    @Test
    fun reflectionSkipsTheConstructor() {
        // region gson
        val withoutOwner = """{"stamps": 3}"""

        val card = Gson().fromJson(withoutOwner, StampCard::class.java)
        assertFailsWith<NullPointerException> { card.owner.length }

        assertFailsWith<MissingFieldException> { Json.decodeFromString<StampCard>(withoutOwner) }
        // endregion
    }
}
