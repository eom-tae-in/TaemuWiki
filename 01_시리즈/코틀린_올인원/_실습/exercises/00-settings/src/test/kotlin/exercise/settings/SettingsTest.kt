package exercise.settings

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class SettingsTest {
    private enum class Size { SMALL, LARGE }

    private object Cup : Schema("cup") {
        val size by choice(default = Size.SMALL)
        val count by int().rule("0보다 커야 해요") { it > 0 }.rule("짝수여야 해요") { it % 2 == 0 }
        val label by text(default = "이름 없음")
    }

    private object Tray : Schema("tray") {
        val color by text()
    }

    private fun problemsOf(vararg schemas: Schema, layers: List<Layer>): List<String> =
        assertFailsWith<SettingsException> { settingsOf(*schemas, layers = layers) }.problems

    @Test
    fun `1 - 프로퍼티의 이름이 열쇠의 이름이 된다`() {
        assertEquals("cup.size", Cup.size.name)
        assertEquals("tray.color", Tray.color.name)
    }

    @Test
    fun `1 - 묶음은 선언한 차례대로 열쇠를 안다`() =
        assertEquals(listOf("cup.size", "cup.count", "cup.label"), Cup.keys.map { it.name })

    @Test
    fun `1 - 읽을 때마다 같은 열쇠다`() = assertSame(Cup.count, Cup.count)

    @Test
    fun `2 - 적은 값을 그 타입으로 꺼낸다`() {
        val settings = settingsOf(Cup, layers = listOf(layer { Cup { count set 4 } }))
        val count: Int = settings[Cup.count]
        assertEquals(4, count)
    }

    @Test
    fun `2 - 적지 않으면 기본값이다`() {
        val settings = settingsOf(Cup, layers = listOf(layer { Cup { count set 2 } }))
        assertEquals("이름 없음", settings[Cup.label])
        assertEquals(Size.SMALL, settings[Cup.size])
    }

    @Test
    fun `2 - 한 층에서 여러 묶음을 채운다`() {
        val both = layer {
            Cup { count set 2 }
            Tray { color set "흰색" }
        }
        val settings = settingsOf(Cup, Tray, layers = listOf(both))
        assertEquals("흰색", settings[Tray.color])
    }

    @Test
    fun `3 - 글자를 열쇠의 타입으로 읽는다`() {
        val settings = settingsOf(Cup, layers = listOf(TextLayer(mapOf("cup.count" to "6", "cup.size" to "large"))))
        val size: Enum<*> = settings[Cup.size]
        assertEquals(6, settings[Cup.count])
        assertEquals("LARGE", size.name)
    }

    @Test
    fun `4 - 뒤의 층이 이긴다`() {
        val code = layer { Cup { count set 2; label set "코드" } }
        val file = TextLayer(mapOf("cup.count" to "8"))
        val settings = settingsOf(Cup, layers = listOf(code, file))
        assertEquals(8, settings[Cup.count])
        assertEquals("코드", settings[Cup.label])
        assertEquals(2, settingsOf(Cup, layers = listOf(file, code))[Cup.count])
    }

    @Test
    fun `4 - 뒤의 층을 못 읽으면 앞의 값으로 넘어가지 않는다`() {
        val layers = listOf(layer { Cup { count set 2 } }, TextLayer(mapOf("cup.count" to "여섯")))
        assertEquals(listOf("cup.count: 읽을 수 없는 값이에요 (여섯)"), problemsOf(Cup, layers = layers))
    }

    @Test
    fun `5 - 없는 값과 어긴 조건을 알린다`() {
        assertEquals(listOf("cup.count: 값이 없어요"), problemsOf(Cup, layers = emptyList()))
        assertEquals(
            listOf("cup.count: 0보다 커야 해요 (-3)", "cup.count: 짝수여야 해요 (-3)"),
            problemsOf(Cup, layers = listOf(layer { Cup { count set -3 } })),
        )
    }

    @Test
    fun `5 - 잘못 적은 이름을 알리고 남의 이름은 두고 본다`() {
        val texts = TextLayer(mapOf("cup.count" to "2", "cup.lable" to "내 컵", "PATH" to "/bin"))
        assertEquals(listOf("cup.lable: 모르는 이름이에요"), problemsOf(Cup, layers = listOf(texts)))
    }

    @Test
    fun `5 - 문제를 하나씩이 아니라 한꺼번에 알린다`() {
        val texts = TextLayer(mapOf("cup.size" to "huge", "cup.count" to "3", "tray.colour" to "흰색"))
        val failure = assertFailsWith<SettingsException> { settingsOf(Cup, Tray, layers = listOf(texts)) }
        assertEquals(
            listOf(
                "cup.size: 읽을 수 없는 값이에요 (huge)",
                "cup.count: 짝수여야 해요 (3)",
                "tray.color: 값이 없어요",
                "tray.colour: 모르는 이름이에요",
            ),
            failure.problems,
        )
        assertContains(failure.message.orEmpty(), "문제가 4개")
    }

    @Test
    fun `6 - 새어 나간 빌더를 만져도 층은 그대로다`() {
        val leaked = LayerBuilder()
        with(leaked) { Cup { count set 2 } }
        val built = leaked.build()
        with(leaked) { Cup { count set 100 } }
        assertEquals(2, settingsOf(Cup, layers = listOf(built))[Cup.count])
    }

    @Test
    fun `6 - 묶음에 없는 열쇠를 물으면 이름을 알려 준다`() {
        val settings = settingsOf(Cup, layers = listOf(layer { Cup { count set 2 } }))
        val failure = assertFailsWith<IllegalArgumentException> { settings[Tray.color] }
        assertContains(failure.message.orEmpty(), "tray.color")
    }
}
