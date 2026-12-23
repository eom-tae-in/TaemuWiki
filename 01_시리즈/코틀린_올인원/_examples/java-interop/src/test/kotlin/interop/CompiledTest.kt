package interop

import interop.compiled.*
import java.lang.reflect.InvocationTargetException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.test.*

class CompiledTest {
    private val nullChecks = Class.forName("interop.compiled.NullChecksKt")

    @Test
    fun publicFunctionChecksItsParameter() {
        val failure = assertFailsWith<NullPointerException> { Meddler.shoutNull() }
        assertEquals(
            "Parameter specified as non-null is null: method interop.compiled.NullChecksKt.shout, parameter text",
            failure.message,
        )
        assertEquals("shout", failure.stackTrace.first().methodName)
    }

    @Test
    fun privateFunctionHasNoCheck() {
        val whisper = nullChecks.getDeclaredMethod("whisper", String::class.java).apply { isAccessible = true }
        assertEquals("null…", whisper.invoke(null, null))
        val hum = nullChecks.getMethod("hum", String::class.java)
        assertIs<NullPointerException>(assertFailsWith<InvocationTargetException> { hum.invoke(null, null) }.cause)
    }

    @Test
    fun valueFromJavaIsCheckedWhereItEnters() {
        val failure = assertFailsWith<NullPointerException> { nameLength(LooseMember(null)) }
        assertEquals("name(...) must not be null", failure.message)
        assertEquals("nameLength", failure.stackTrace.first().methodName)
    }

    @Test
    fun operatorsLeaveDifferentMessages() {
        assertNull(assertFailsWith<NullPointerException> { force(null) }.message)
        assertEquals(
            "null cannot be cast to non-null type kotlin.String",
            assertFailsWith<NullPointerException> { cast(null) }.message,
        )
        assertEquals(
            "lateinit property title has not been initialized",
            assertFailsWith<UninitializedPropertyAccessException> { Panel().show() }.message,
        )
    }

    @Test
    fun dataClassMembers() {
        val names = Seat::class.java.declaredMethods.map { it.name }.sorted()
        assertEquals(
            listOf("component1", "component2", "copy", "copy\$default", "equals", "getName", "getRow", "hashCode", "toString"),
            names,
        )
        assertEquals("Seat(row=3, name=창가)", Seat(3, "창가").toString())
        assertEquals(3 * 31 + "창가".hashCode(), Seat(3, "창가").hashCode())
    }

    @Test
    fun companionStateLivesInTheOuterClass() {
        assertEquals(setOf("code", "Companion", "PRICE", "sold"), Ticket::class.java.declaredFields.map { it.name }.toSet())
        assertEquals(0, Class.forName("interop.compiled.Ticket\$Companion").declaredFields.size)
        assertEquals("T1", Ticket.issue().code)
    }

    @Test
    fun defaultsMakeHelpers() {
        assertEquals(3, Window::class.java.declaredConstructors.size)
        val fromJava = Window::class.java.getConstructor().newInstance()
        assertEquals(80 to 24, fromJava.width to fromJava.height)
        assertEquals(120 to 24, wide(Window()).let { it.width to it.height })
        val memberNames = Window::class.java.declaredMethods.map { it.name }
        assertContains(memberNames, "redraw\$kai_examples_java_interop")
        assertContains(nullChecks.declaredMethods.map { it.name }, "hum")
    }

    @Test
    fun valueClassDisappearsFromSignatures() {
        val methods = Class.forName("interop.compiled.ClassShapesKt").declaredMethods
        val find = methods.single { it.name.startsWith("find-") }
        assertEquals(listOf<Class<*>>(String::class.java), find.parameterTypes.toList())
    }

    @Test
    fun delegateFields() {
        fun fields(type: Class<*>) = type.declaredFields.map { it.name }.toSet()
        assertEquals(setOf("\$\$delegatedProperties", "nickname\$delegate"), fields(Profile::class.java))
        assertEquals(setOf("body\$delegate"), fields(Report::class.java))
        assertEquals(setOf("fontSize"), fields(Settings::class.java))
        assertEquals("lazy", "lazy".also { Report().body })
        val report = Report()
        val holder = Report::class.java.getDeclaredField("body\$delegate").apply { isAccessible = true }.get(report)
        assertEquals("kotlin.SynchronizedLazyImpl", holder.javaClass.name)
        assertEquals("Lazy value not initialized yet.", holder.toString())
        report.body
        assertEquals("본문", holder.toString())
    }

    @Test
    fun smallLazyComputesOnceEvenWhenRaced() {
        repeat(200) {
            val computed = AtomicInteger()
            val lazy = SmallLazy { Thread.sleep(1); computed.incrementAndGet() }
            val readers = List(4) { thread { lazy.value } }
            readers.forEach { it.join() }
            assertEquals(1, computed.get())
        }
        var tries = 0
        val failing = SmallLazy { if (++tries == 1) error("처음은 실패") else "성공" }
        assertFailsWith<IllegalStateException> { failing.value }
        assertEquals("성공", failing.value)
    }

    @Test
    fun wildcardsFollowDeclaredVariance() {
        val methods = Class.forName("interop.compiled.VarianceShapesKt").declaredMethods.associateBy { it.name }
        fun parameter(name: String) = methods.getValue(name).genericParameterTypes.single().typeName.replace("interop.compiled.", "")
        assertEquals("java.util.List<? extends Item>", parameter("readAll"))
        assertEquals("java.util.List<Pen>", parameter("readPens"))
        assertEquals("java.util.List<Item>", parameter("changeAll"))
        assertEquals("Sink<? super Pen>", parameter("pour"))
        assertEquals("java.util.List<Item>", parameter("plain"))
        assertEquals("java.util.List<? extends Pen>", parameter("loose"))
        assertEquals(
            "java.util.List<Item>",
            methods.getValue("makeAll").genericReturnType.typeName.replace("interop.compiled.", ""),
        )
        assertEquals(2, Meddler.count(listOf(Pen(), Pen())))
    }

    @Test
    fun bridgeMethods() {
        val nexts = PenSource::class.java.declaredMethods.filter { it.name == "next" }
        assertEquals(mapOf("Pen" to false, "Object" to true), nexts.associate { it.returnType.simpleName to it.isBridge })
        @Suppress("UNCHECKED_CAST")
        val raw = Version(1) as Comparable<Any>
        assertFailsWith<ClassCastException> { raw.compareTo("1") }
    }

    @Test
    fun extensionsAreChosenByDeclaredType() {
        assertEquals("원", Circle().label())
        assertEquals("도형", labelOf(Circle()))
        assertEquals("가", "가 나".firstWord())
        assertEquals(2, "가 나".wordCount)
        assertEquals("-", null.orDash())
        assertEquals("★가", Printer("★").print("가"))
        assertEquals("가나", "가나다".cut(2))
        assertEquals("좋은 아침, 하루", with(Clock(9)) { "하루".greeting() })
        assertEquals("둘", buildNote { append("둘") })
    }

    @Test
    fun inlinedFramesPointPastTheFile() {
        val inside = assertFailsWith<IllegalStateException> { crashInside() }.stackTrace.first()
        assertEquals("crashInside", inside.methodName)
        val lineCount = 41
        assertTrue(inside.lineNumber > lineCount, "${inside.lineNumber}")
        val inLambda = assertFailsWith<NumberFormatException> { crashInLambda() }.stackTrace
            .first { it.className.startsWith("interop") }
        assertTrue(inLambda.lineNumber <= lineCount, "${inLambda.lineNumber}")
        assertEquals(sumPlain(5), sumInlined(5))
        assertTrue(isText("가"))
    }

    @Test
    fun javaCanChangeAReadOnlyView() {
        val shelf = Shelf()
        val view = shelf.view()
        Meddler.scribble(shelf.view())
        assertEquals(listOf("코틀린", "낙서"), view)
        Meddler.scribble(shelf.copy())
        assertEquals(2, shelf.view().size)
    }

    @Test
    fun whatHappensDependsOnTheRealList() {
        assertFailsWith<UnsupportedOperationException> { Meddler.scribble(listOf("가", "나")) }
        val two = listOf("가", "나")
        Meddler.replaceFirst(two)
        assertEquals(listOf("낙서", "나"), two)
        assertFailsWith<UnsupportedOperationException> { Meddler.replaceFirst(listOf("가")) }
        assertFailsWith<UnsupportedOperationException> { Meddler.scribble(Pair2("가", "나")) }
        assertEquals("java.util.Arrays\$ArrayList", two.javaClass.name)
        assertEquals("java.util.Collections\$SingletonList", listOf("가").javaClass.name)
        assertEquals("kotlin.collections.EmptyList", emptyList<String>().javaClass.name)
    }

    @Test
    fun mutableCheckLooksAtAMarker() {
        assertTrue(canChange(listOf("가", "나")))
        assertFalse(canChange(Pair2("가", "나")))
        assertFalse(canChange(emptyList<String>()))
        assertTrue(canRead(Pair2("가", "나")))
        val frozen: Any = java.util.Collections.unmodifiableList(listOf(1))
        assertTrue(canChange(frozen))
        val failure = assertFailsWith<UnsupportedOperationException> {
            @Suppress("UNCHECKED_CAST")
            (OneBook("가") as java.util.Collection<String>).add("나")
        }
        assertEquals("Operation is not supported for read-only collection", failure.message)
    }
}
