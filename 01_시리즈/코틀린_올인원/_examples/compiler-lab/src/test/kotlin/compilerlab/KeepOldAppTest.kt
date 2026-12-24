package compilerlab

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

/** 노트 47-99: 매개변수를 더하면서도 이미 배포한 앱이 돌게 한다. */
class KeepOldAppTest {
    private val sources = Path.of("src/test/resources")
    private val v1 = compile(listOf(sources.resolve("menu/v1/Menu.kt"))).classes
    private val v2 = compile(listOf(sources.resolve("menu/v2/Menu.kt"))).classes

    private fun appBuiltWith(library: Path): Compiled =
        compile(listOf(sources.resolve("app/App.kt")), libraries = listOf(library))

    @Test fun oldAppRunsWithNewLibrary() =
        assertEquals("모카 4500원", callOrder(appBuiltWith(v1).classes, v2, owner = "app.AppKt"))

    @Test fun rebuiltAppGetsNoWarning() {
        val rebuilt = appBuiltWith(v2)
        assertEquals(emptyList(), rebuilt.messages)
        assertEquals("모카 4500원", callOrder(rebuilt.classes, v2, owner = "app.AppKt"))
    }
}
