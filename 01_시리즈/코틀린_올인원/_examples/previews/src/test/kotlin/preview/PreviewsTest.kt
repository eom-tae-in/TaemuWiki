// 노트: 23-01 ~ 23-09
package preview

import java.lang.reflect.Modifier
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import preview.companion.Boiling
import preview.companion.Shop
import preview.companion.Temperature
import preview.companion.christmas
import preview.companion.hours
import preview.companion.openingLog
import preview.companion.whoAnswers
import preview.context.Delivery
import preview.context.Size
import preview.destructuring.Order
import preview.destructuring.Room
import preview.explicit.Clock
import preview.explicit.Hall
import preview.explicit.Kitchen
import preview.explicit.Logger
import preview.unused.Cart
import preview.unused.pass
import preview.values.Free
import preview.values.Hours
import preview.values.Money
import preview.values.Paid
import preview.values.Playlist

class CollectionLiteralsTest {
    @Test
    fun literalsBecomeTheExpectedType() {
        assertIs<List<String>>(preview.literals.fruits)
        assertEquals(setOf(90, 80), preview.literals.scores)
        preview.literals.todo += "청소"
        assertEquals(listOf("청소"), preview.literals.todo)
        assertEquals(9500, preview.literals.sum)
    }

    @Test
    fun ownTypesUseOf() {
        assertEquals(listOf("귤", "빵"), preview.literals.picnic.items)
        assertEquals(3000, preview.literals.paid)
        assertEquals(listOf(2, 1), preview.literals.room.rows.map { it.seats.sum() })
    }
}

class CompanionBlocksTest {
    @Test
    fun membersAreCalledByTypeName() {
        assertEquals(0.0, Temperature.Freezing.celsius)
        assertEquals(100.0, Temperature.fromFahrenheit(212.0).celsius)
        assertEquals(100.0, Temperature.Boiling.celsius)
        assertEquals("2026-12-25", LocalDate.christmas(2026).toString())
    }

    @Test
    fun blockWinsOverObject() {
        assertEquals(listOf("블록의 first", "객체의 second", "객체의 first"), whoAnswers())
    }

    @Test
    fun blockIsInitializedBeforeTheFirstInstance() {
        assertEquals("9시부터", Shop.hours())
        assertEquals(emptyList(), openingLog)
        Shop()
        assertEquals(listOf("블록의 sign", "가게 만들기"), openingLog)
    }

    @Test
    fun blockMembersAreJavaStatics() {
        val method = Temperature::class.java.getMethod("fromFahrenheit", Double::class.java)
        assertTrue(Modifier.isStatic(method.modifiers))
        assertTrue(Temperature::class.java.declaredClasses.isEmpty())
    }
}

class FullValueClassesTest {
    @Test
    fun equalityComparesAllValues() {
        assertEquals(Money(3000, "원"), Money(3000, "원"))
        assertEquals(1, setOf(Money(3000, "원"), Money(3000, "원")).size)
        assertEquals("Money(amount=3500, currency=원)", (Money(3000, "원") + Money(500, "원")).toString())
        assertFailsWith<IllegalArgumentException> { Money(-1, "원") }
    }

    @Test
    fun hierarchyAndObjects() {
        assertEquals("무료", preview.values.text(Free))
        assertEquals("3000원", preview.values.text(Paid(Money(3000, "원"))))
        assertFailsWith<IllegalArgumentException> { Hours(18, 9) }
    }

    @Test
    fun onlyTheInlineKindDisappearsFromSignatures() {
        val file = Class.forName("preview.values.FullValueClassesKt").declaredMethods
        assertEquals(listOf(Int::class.java), file.single { it.name.startsWith("find-") }.parameterTypes.toList())
        assertEquals("Seat", file.single { it.name == "sit" }.parameterTypes.single().simpleName)
    }

    @Test
    fun immutabilityIsShallow() {
        val songs = mutableListOf("봄")
        val playlist = Playlist(songs)
        songs += "여름"
        assertEquals("Playlist(songs=[봄, 여름])", playlist.toString())
    }
}

class DestructuringTest {
    private val latte = Order("라떼", 4500, "얼음 적게")

    @Test
    fun shortFormStillUsesPositions() {
        assertEquals("메뉴 4500, 값 라떼", preview.destructuring.swapped(latte))
        assertEquals("메뉴 라떼, 값 4500", preview.destructuring.byName(latte))
        assertEquals("라떼 5000", preview.destructuring.renamed(latte))
        assertEquals(5, preview.destructuring.half(4 to 6))
    }

    @Test
    fun loopsLambdasAndAnyClass() {
        assertEquals(listOf("라떼: 얼음 적게", "귤 3개"), preview.destructuring.lines(listOf(latte), mapOf("귤" to 3)))
        assertEquals(listOf(4500), preview.destructuring.prices(listOf(latte)))
        assertEquals("3×4 = 12", preview.destructuring.describe(Room(3, 4)))
    }
}

class UnusedReturnValuesTest {
    @Test
    fun cartKeepsOnlyUsedResults() {
        assertEquals(listOf("귤", "빵"), preview.unused.filled().items)
        assertEquals(emptyList(), Cart().items)
        assertEquals(3, "세글자".pass { it.length })
    }
}

class ContextSensitiveTest {
    @Test
    fun namesAreFoundThroughTheExpectedType() {
        assertEquals(4000, preview.context.bill)
        assertEquals(Size.LARGE, preview.context.recommend(3))
        assertTrue(preview.context.same)
        assertEquals("역 앞 지나는 중", preview.context.text(Delivery.Moving("역 앞")))
        assertEquals("준비 중", preview.context.text(Delivery.Waiting))
        assertEquals("칠하기 #f00", preview.context.painted)
    }
}

class ExplicitContextTest {
    @Test
    fun implicitAndExplicitCallsAreTheSame() {
        val logger = Logger("가게")
        preview.explicit.implicitly(logger)
        preview.explicit.explicitly(logger)
        assertEquals(listOf("[가게] 주문 라떼", "[가게] 주문 라떼"), logger.lines)
    }

    @Test
    fun someArgumentsCanStayImplicit() {
        val logger = Logger("가게")
        context(logger, Clock(9)) { preview.explicit.openAll() }
        assertEquals(listOf("[가게] 9시 본점 열어요", "[가게] 10시 분점 열어요"), logger.lines)
        assertEquals(
            listOf("주방 청소", "홀 청소"),
            context(Kitchen("주방"), Hall("홀")) { preview.explicit.close() },
        )
    }
}

class ErrorsTodayTest {
    @Test
    fun sealedResultsAndNulls() {
        assertEquals("안녕, 손님1", preview.errors.greet(1))
        assertEquals("없는 손님", preview.errors.greet(0))
        assertEquals("연결 실패 503", preview.errors.greet(-1))
        assertEquals("왜 없는지 몰라요", preview.errors.cardOwner(0))
        assertEquals("왜 없는지 몰라요", preview.errors.cardOwner(2))
        assertEquals("손님1", preview.errors.cardOwner(1))
        assertEquals(preview.errors.firstOf(emptyList()), preview.errors.firstOf(listOf(null)))
    }
}

class OtherPreviewsTest {
    @Test
    fun smallFeatures() {
        assertEquals("귤 5", preview.others.report())
        assertEquals("KOTLIN 30 BASIC 귤", allConstants())
        assertEquals("확인 파랑 100", preview.others.button("확인"))
        assertTrue(preview.others.ignoring<IllegalStateException> { error("앗") })
        assertFailsWith<IllegalArgumentException> { preview.others.ignoring<IllegalStateException> { require(false) } }
        assertFalse(preview.others.ignoring<IllegalStateException> { })
        assertNull(preview.others.member(10))
    }

    private fun allConstants() =
        listOf(preview.others.TITLE, preview.others.LIMIT, preview.others.LEVEL, preview.others.TRIMMED).joinToString(" ")

    @Test
    fun introducedAtLeavesHiddenOverloads() {
        val overloads = Class.forName("preview.others.OtherPreviewsKt").declaredMethods.filter { it.name == "button" }
        assertEquals(listOf(1, 2, 3), overloads.map { it.parameterCount }.sorted())
        assertEquals(2, overloads.count { it.isAnnotationPresent(Deprecated::class.java) })
    }

    @Test
    fun exposedFunctionTakesTheBox() {
        val names = Class.forName("preview.others.OtherPreviewsKt").declaredMethods.map { it.name }.filter { it.startsWith("save") }
        assertEquals(2, names.size)
        assertTrue("save" in names)
    }
}
