package exercise.paradigms

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ParadigmsTest {
    @Test
    fun bottleKeepsItsRules() {
        val bottle = Bottle(500)
        assertEquals(0, bottle.pour(300))
        assertEquals(100, bottle.pour(300))
        assertEquals(500, bottle.amount)
        assertEquals(200, bottle.drink(200))
        assertEquals(300, bottle.drink(900))
        assertEquals(0, bottle.amount)
        assertFailsWith<IllegalArgumentException> { bottle.pour(-1) }
        assertFailsWith<IllegalArgumentException> { bottle.drink(-1) }
        assertEquals(listOf(300, 500, 300, 0), bottle.history())
    }

    @Test
    fun historyDoesNotLeak() {
        val bottle = Bottle(500)
        bottle.pour(100)
        val before = bottle.history()
        bottle.pour(0)
        bottle.pour(100)
        assertEquals(listOf(100), before)
        assertEquals(listOf(100, 200), bottle.history())
        (bottle.history() as? MutableList<Int>)?.clear()
        assertEquals(listOf(100, 200), bottle.history())
    }

    @Test
    fun wrappersCombine() {
        var calls = 0
        val plain = Greeter { name ->
            calls++
            "안녕 $name"
        }
        assertEquals("*안녕 다온*", Decorated(plain, "*").greet("다온"))
        assertEquals("<*안녕 다온*<", Decorated(Decorated(plain, "*"), "<").greet("다온"))
        calls = 0
        val remembering = Remembering(plain)
        repeat(3) { assertEquals("안녕 가람", remembering.greet("가람")) }
        remembering.greet("다온")
        assertEquals(2, calls)
    }

    @Test
    fun pipelineRunsInOrder() {
        val steps: List<(String) -> String> = listOf({ it.trim() }, { it.uppercase() }, { "$it!" })
        assertEquals("HI!", pipeline(steps)("  hi "))
        assertEquals(" 그대로 ", pipeline(emptyList())(" 그대로 "))
    }

    @Test
    fun playerButtons() {
        val playing = Player.Playing("봄", 10)
        val paused = Player.Paused("봄", 10)
        assertEquals(Player.Playing("가을", 0), playing.press(Button.Play("가을")))
        assertEquals(paused, playing.press(Button.Pause))
        assertEquals(playing, paused.press(Button.Resume))
        assertEquals(Player.Playing("봄", 15), playing.press(Button.Tick(5)))
        assertEquals(Player.Stopped, paused.press(Button.Stop))
    }

    @Test
    fun uselessButtonsDoNothing() {
        val paused = Player.Paused("봄", 10)
        assertEquals(paused, paused.press(Button.Tick(5)))
        assertEquals(paused, paused.press(Button.Pause))
        assertEquals(Player.Stopped, Player.Stopped.press(Button.Resume))
        assertEquals(Player.Stopped, Player.Stopped.press(Button.Pause))
    }

    @Test
    fun historyStartsStopped() {
        val history = playHistory(listOf(Button.Play("봄"), Button.Tick(3), Button.Pause))
        assertEquals(listOf(Player.Stopped, Player.Playing("봄", 0), Player.Playing("봄", 3), Player.Paused("봄", 3)), history)
        assertEquals(listOf<Player>(Player.Stopped), playHistory(emptyList()))
    }

    @Test
    fun copiesChangeOnlyOnePlace() {
        val shop = Shop("모퉁이", Owner("다온", Contact("010-1111-2222", "daon@example.com")), listOf(Menu("빵", 2_000), Menu("커피", 3_000)))
        val called = changePhone(shop, "010-3333-4444")
        assertEquals("010-3333-4444", called.owner.contact.phone)
        assertEquals("daon@example.com", called.owner.contact.email)
        assertEquals("010-1111-2222", shop.owner.contact.phone)
        assertEquals(listOf(Menu("빵", 2_500), Menu("커피", 3_000)), changePrice(shop, "빵", 2_500).menus)
        assertEquals(shop, changePrice(shop, "없는 메뉴", 1))
    }
}
