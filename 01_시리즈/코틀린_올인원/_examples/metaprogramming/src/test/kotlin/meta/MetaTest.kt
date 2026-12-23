package meta

import meta.annotations.SignUp
import meta.annotations.answer
import meta.annotations.limitOf
import meta.annotations.placesOf
import meta.annotations.quiet
import meta.annotations.tags
import meta.map.Coffee
import meta.map.toMap
import meta.map.toMapByReflection
import meta.map.writeToMap
import meta.metadata.Member
import meta.metadata.javaView
import meta.metadata.kotlinView
import meta.metadata.read
import meta.metadata.withVersion
import meta.reflect.Order
import meta.reflect.Safe
import meta.reflect.describe
import meta.reflect.fromMap
import meta.reflect.peek
import meta.reflect.problems
import meta.review.Speaker
import meta.review.livingRoom
import meta.review.load
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.reflect.full.IllegalCallableAccessException
import kotlin.reflect.full.memberProperties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class AnnotationsTest {
    @Test
    fun stickerDoesNothingUntilSomeoneReadsIt() {
        assertEquals(12, quiet.nickname.length)
        assertEquals(8, limitOf(SignUp::nickname))
        assertEquals("너무 길어요", answer)
        assertEquals(listOf("신메뉴", "겨울"), tags())
    }

    @Test
    fun placesFollowTheRules() {
        assertEquals(listOf("param", "property"), placesOf("first"))
        assertEquals(listOf("param", "field"), placesOf("second"))
        assertEquals(listOf("get"), placesOf("third"))
        assertEquals(listOf("param", "property", "field", "get"), placesOf("fourth"))
    }
}

class FullReflectionTest {
    @Test
    fun describesAndBuilds() {
        assertEquals(
            listOf("menu: kotlin.String", "count: kotlin.Int (안 줘도 돼요)", "memo: kotlin.String? (안 줘도 돼요)"),
            describe(Order::class),
        )
        assertEquals(Order("라떼"), fromMap(Order::class, mapOf("menu" to "라떼")))
        assertEquals(Order("라떼", 2, null), fromMap(Order::class, mapOf("menu" to "라떼", "count" to 2, "memo" to null)))
        val missing = assertFailsWith<IllegalArgumentException> { fromMap(Order::class, mapOf("count" to 2)) }
        assertEquals("Order을 만들려면 [menu] 값이 필요해요", missing.message)
        assertFailsWith<IllegalArgumentException> { fromMap(Order::class, mapOf("menu" to "라떼", "count" to "둘")) }
    }

    @Test
    fun readsStickersAtRuntime() {
        val input = meta.reflect.SignUp("아주아주아주긴별명", "안녕")
        assertEquals(listOf("nickname은 8자까지예요. 지금은 9자예요"), problems(input))
    }

    @Test
    fun privateNeedsAKey() {
        val property = Safe::class.memberProperties.first { it.name == "code" }
        assertFailsWith<IllegalCallableAccessException> { property.get(Safe("1234")) }
        assertEquals("1234", peek(Safe("1234")))
    }
}

class ThreeWaysTest {
    @Test
    fun sameMap() {
        val latte = Coffee("라떼", 4_500)
        assertEquals(mapOf("name" to "라떼", "price" to 4_500), latte.toMap())
        assertEquals(latte.toMap(), toMapByReflection(latte))
    }

    @Test
    fun generatedTextIsWhatWeWroteByHand() {
        assertEquals(
            """
            fun Coffee.toMap(): Map<String, Any?> = mapOf(
                "name" to name,
                "price" to price,
            )
            """.trimIndent(),
            writeToMap(Coffee::class),
        )
    }
}

class MetadataTest {
    @Test
    fun twoViews() {
        assertEquals(
            listOf(
                "getAge\$kai_examples_metaprogramming()",
                "greet\$default(Member, String, int, Object)",
                "greet(String)",
                "save(Continuation)",
            ),
            javaView(),
        )
        assertEquals(
            listOf(
                "data true",
                "name: null 가능 true, PUBLIC, getName",
                "age: null 가능 false, INTERNAL, getAge\$kai_examples_metaprogramming",
                "greet: suspend false, 기본값 [to], (Ljava/lang/String;)Ljava/lang/String;",
                "save: suspend true, 기본값 [], (Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            ),
            kotlinView(),
        )
        assertNull(read(java.util.ArrayList::class))
    }

    @Test
    fun strictRefusesTheFarFuture() {
        val original = Member::class.java.getAnnotation(Metadata::class.java)
        KotlinClassMetadata.readStrict(withVersion(original, 2, 6, 0))
        assertFailsWith<IllegalArgumentException> { KotlinClassMetadata.readStrict(withVersion(original, 2, 7, 0)) }
        val lenient = KotlinClassMetadata.readLenient(withVersion(original, 2, 7, 0))
        assertFailsWith<IllegalArgumentException> { lenient.write() }
    }
}

class LoadSettingsTest {
    @Test
    fun missingKeyUsesTheDefault() {
        assertEquals("거실" to 5, livingRoom.name to livingRoom.volume)
        val kitchen = load<Speaker>("볼륨 = 3\n# 메모\n이름 = 부엌")
        assertEquals("부엌" to 3, kitchen.name to kitchen.volume)
    }

    @Test
    fun mistakesShowUpAtRuntime() {
        assertFailsWith<NumberFormatException> { load<Speaker>("이름 = 거실\n볼륨 = 크게") }
        assertFailsWith<IllegalArgumentException> { load<Speaker>("볼륨 = 3") }
    }
}
