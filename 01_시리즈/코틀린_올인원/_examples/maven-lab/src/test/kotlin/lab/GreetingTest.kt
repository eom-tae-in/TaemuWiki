package lab

import kotlin.test.Test
import kotlin.test.assertEquals

class GreetingTest {
    @Test
    fun greets() = assertEquals("태무 님, 저녁이에요", greet(Guest("태무")))

    @Test
    fun javaSeesKotlin() = assertEquals("주인", Clock.host())
}
