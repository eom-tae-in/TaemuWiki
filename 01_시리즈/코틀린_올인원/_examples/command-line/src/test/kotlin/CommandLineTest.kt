import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private data class Result(val exitCode: Int, val output: String)

class CommandLineTest {
    private val kotlinHome = File(System.getProperty("kotlin.home.dir"))
    private val examples = File(System.getProperty("examples.dir"))
    private val work = Files.createTempDirectory("command-line").toFile()
    private val stdlib = kotlinHome.resolve("lib/kotlin-stdlib.jar").absolutePath

    @AfterTest
    fun cleanUp() {
        work.deleteRecursively()
    }

    private fun run(vararg command: String): Result {
        val process = ProcessBuilder(*command).directory(work).redirectErrorStream(true)
            .apply { environment()["LC_ALL"] = System.getenv("LC_ALL") ?: "C.UTF-8" }
            .start()
        val output = process.inputStream.bufferedReader().readText()
        return Result(process.waitFor(), output.trim())
    }

    private fun java(vararg args: String) =
        run("java", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", *args)

    /** 배포판의 kotlinc 스크립트와 같은 진입점(K2JVMCompiler)을 실행한다. */
    private fun kotlinc(vararg args: String) = java(
        "-Dkotlin.home=$kotlinHome", "-cp", "$kotlinHome/lib/*",
        "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler", *args,
    )

    private fun program(name: String) = examples.resolve("programs/$name").absolutePath
    private fun script(name: String) = examples.resolve("scripts/$name").absolutePath

    @Test
    fun compilingToDirectoryMakesClassFile() {
        assertEquals(0, kotlinc(program("hello.kt"), "-d", "out").exitCode)
        val classFile = work.resolve("out/HelloKt.class")
        assertTrue(classFile.exists())
        assertEquals(52, classFile.readBytes()[7].toInt())     // -jvm-target 기본값 1.8
        assertEquals("안녕, 코틀린!", java("-cp", "out", "HelloKt").output)
    }

    @Test
    fun jarWithoutRuntimeNeedsStandardLibrary() {
        kotlinc(program("names.kt"), "-d", "names.jar")
        val failed = java("-jar", "names.jar")
        assertNotEquals(0, failed.exitCode)
        assertContains(failed.output, "java.lang.NoClassDefFoundError: kotlin/jvm/internal/Intrinsics")

        val withLibrary = java("-cp", "names.jar${File.pathSeparator}$stdlib", "NamesKt", "준호", "민지")
        assertEquals("안녕, 민지!\n안녕, 준호!", withLibrary.output)
    }

    @Test
    fun jarWithRuntimeRunsAlone() {
        kotlinc(program("names.kt"), "-d", "small.jar")
        kotlinc(program("names.kt"), "-include-runtime", "-d", "names.jar")
        assertEquals("안녕, 자바!\n안녕, 코틀린!", java("-jar", "names.jar").output)
        assertTrue(work.resolve("small.jar").length() < 10_000)
        assertTrue(work.resolve("names.jar").length() > 1_000_000)
    }

    @Test
    fun helloDoesNotTouchStandardLibrary() {
        kotlinc(program("hello.kt"), "-d", "hello.jar")
        assertEquals("안녕, 코틀린!", java("-jar", "hello.jar").output)
    }

    @Test
    fun filesOfOneProgramAreCompiledTogether() {
        val alone = kotlinc(program("shop/App.kt"), "-d", "alone")
        assertNotEquals(0, alone.exitCode)
        assertContains(alone.output, "unresolved reference 'priceText'")

        kotlinc(program("shop"), "-d", "shop")
        assertEquals("4500원", java("-cp", "shop${File.pathSeparator}$stdlib", "shop.AppKt").output)
    }

    @Test
    fun packageIsPartOfTheClassName() {
        kotlinc(program("cafe.kt"), "-d", "out")
        assertTrue(work.resolve("out/cafe/CafeKt.class").exists())
        assertEquals("라테 4950원", java("-cp", "out${File.pathSeparator}$stdlib", "cafe.CafeKt").output)
    }

    @Test
    fun scriptRunsWithoutMain() {
        assertEquals("2개, 합계 31000원\n무료 배송", kotlinc("-script", script("calc.kts"), "--", "12000", "19000").output)
        assertEquals("1개, 합계 9000원", kotlinc("-script", script("calc.kts"), "--", "9000").output)
    }

    @Test
    fun scriptIsCompiledBeforeRunning() {
        val result = kotlinc("-script", script("broken.kts"))
        assertNotEquals(0, result.exitCode)
        assertContains(result.output, "initializer type mismatch: expected 'Int', actual 'String'.")
        assertFalse(result.output.contains("문제가 없어 보여요\n"))
    }

    @Test
    fun scriptShowsOnlyTheLastValue() {
        assertEquals("6000", kotlinc("-script", script("sales.kts")).output)
    }

    @Test
    fun explainModeRecordsEveryValue() {
        val definition = File(explain.ExplainScript::class.java.protectionDomain.codeSource.location.toURI())
        val classPath = listOf(definition, kotlinHome.resolve("lib/kotlin-scripting-jvm.jar"))
        val result = kotlinc(
            "-cp", classPath.joinToString(File.pathSeparator),
            "-script", script("sales.kts"),
            "-Xplugin=$kotlinHome/lib/kotlin-power-assert-compiler-plugin.jar",
            "-Xallow-any-scripts-in-source-roots",
            "-P", "plugin:kotlin.scripting:script-templates=${explain.ExplainScript::class.java.name}",
            "-P", "plugin:kotlin.scripting:disable-script-definitions-autoloading=true",
            "-P", "plugin:kotlin.scripting:disable-standard-script=true",
            "-P", "plugin:kotlin.scripting:enable-script-explanation=true",
        )
        val values = result.output.lines().filter { " = " in it }.map { it.substringAfter(" = ") }
        assertEquals(listOf("[4500, 3000, 6000]", "13500", "6000"), values.distinct(), result.output)
    }

    @Test
    fun mainKtsResolvesLibrary() {
        val mainKts = kotlinHome.resolve("lib/kotlin-main-kts.jar").absolutePath
        val result = kotlinc("-cp", mainKts, "-script", script("days-left.main.kts"), "--", "2026-01-01", "2026-12-31")
        assertEquals("2026-01-01부터 2026-12-31까지 364일", result.output)
    }

    private fun tidyPhotos(vararg args: String) = kotlinc(
        "-cp", kotlinHome.resolve("lib/kotlin-main-kts.jar").absolutePath,
        "-script", script("tidy-photos.main.kts"), "--", *args,
    )

    private fun photo(name: String, minute: Long) = work.resolve("photos/$name")
        .apply { parentFile.mkdirs(); writeText(name); setLastModified(minute * 60_000) }

    private fun photoNames() = work.resolve("photos").list()!!.sorted()

    // region tidy
    @Test
    fun scriptOnlyTellsUntilAskedToApply() {
        photo("IMG_9.jpg", minute = 1)
        photo("IMG_3.jpg", minute = 2)

        val told = tidyPhotos("photos").output.lines()
        assertEquals("(연습) IMG_9.jpg → photo-001.jpg", told[0])
        assertEquals("(연습) IMG_3.jpg → photo-002.jpg", told[1])
        assertEquals(listOf("IMG_3.jpg", "IMG_9.jpg"), photoNames())
    }
    // endregion

    // region again
    @Test
    fun runningAgainChangesNothing() {
        photo("IMG_9.jpg", minute = 1)
        tidyPhotos("photos", "--apply")
        assertEquals("", tidyPhotos("photos", "--apply").output)

        photo("IMG_1.jpg", minute = 3)
        val third = tidyPhotos("photos", "--apply")
        assertEquals("IMG_1.jpg → photo-002.jpg", third.output)
        assertEquals(listOf("photo-001.jpg", "photo-002.jpg"), photoNames())
    }
    // endregion

    @Test
    fun scriptTellsHowToUseIt() {
        val result = tidyPhotos()
        assertEquals("쓰는 법: tidy-photos.main.kts <폴더> [--apply]", result.output)
        assertEquals(1, result.exitCode)
    }

    @Test
    fun replIsGone() {
        val withoutArguments = kotlinc()
        assertNotEquals(0, withoutArguments.exitCode)
        assertContains(withoutArguments.output, "error: no source files")
        val withOption = kotlinc("-Xrepl")
        assertNotEquals(0, withOption.exitCode)
        assertContains(withOption.output, "the argument '-Xrepl' was removed in Kotlin 2.5.0. It has no effect.")
    }
}
