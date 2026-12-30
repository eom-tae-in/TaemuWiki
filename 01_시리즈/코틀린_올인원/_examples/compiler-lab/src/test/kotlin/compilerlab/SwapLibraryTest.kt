package compilerlab

import java.net.URLClassLoader
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal fun callOrder(application: Path, library: Path, owner: String): String =
    URLClassLoader(arrayOf(application.toUri().toURL(), library.toUri().toURL())).use { loader ->
        val order = loader.loadClass(owner).getMethod("order")
        runCatching { order.invoke(null) as String }.getOrElse { throw it.cause!! }
    }

/** 노트 47-04: 라이브러리만 새것으로 바꾸고 앱은 다시 컴파일하지 않는다. */
class SwapLibraryTest {
    private val menu = """
        package menu
        const val SHOP = "콩다방"
        fun priceOf(name: String): Int = 4_500
    """.trimIndent()
    private val app = """
        package app
        import menu.*
        fun order(): String = SHOP + " " + priceOf("라테")
    """.trimIndent()

    private fun runWith(newMenu: String): String {
        val oldLibrary = compileText(menu).classes
        val application = compileText(app, libraries = listOf(oldLibrary)).classes
        return callOrder(application, compileText(newMenu).classes, owner = "app.MainKt")
    }

    @Test fun newBodyIsUsed() = assertEquals("콩다방 5000", runWith(menu.replace("4_500", "5_000")))

    @Test fun oldConstantStays() = assertEquals("콩다방 4500", runWith(menu.replace("콩다방", "콩커피")))

    @Test fun newReturnTypeBreaksTheApp() {
        val failure = assertFailsWith<NoSuchMethodError> { runWith(menu.replace(": Int", ": Long")) }
        assertEquals("'int menu.MainKt.priceOf(java.lang.String)'", failure.message)
    }

    @Test fun newDefaultParameterBreaksTheApp() {
        assertFailsWith<NoSuchMethodError> { runWith(menu.replace("name: String", "name: String, size: Int = 1")) }
    }
}
