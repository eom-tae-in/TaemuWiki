package rehearsal

import java.io.DataInputStream
import java.io.File
import java.util.jar.JarFile
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val VERSION = "1.1.0"
private const val JAVA_17 = 61

class RehearsalTest {
    private val notes = File(System.getProperty("library.notes"))
    private val published = File(System.getProperty("library.repository"), "com/example/masking")

    @Test
    fun `5 - 공개 API를 플랫폼마다 기록했다`() {
        val jvm = existing(notes.resolve("api/masking.api")).readText()
        assertContains(jvm, "mask (Ljava/lang/String;)Ljava/lang/String;")
        assertContains(jvm, "mask (Ljava/lang/String;I)Ljava/lang/String;")

        val klib = existing(notes.resolve("api/masking.klib.api")).readText()
        assertContains(klib, "mask(kotlin/String): kotlin/String")
        assertContains(klib, "mask(kotlin/String, kotlin/Int): kotlin/String")
    }

    @Test
    fun `5 - 변경 기록의 맨 위가 이번 버전이다`() {
        val latest = existing(notes.resolve("changes.txt")).readText().trim().split("\n\n").first().lines()
        assertEquals(VERSION, latest.first())
        assertTrue(latest.drop(1).any { it.startsWith("- 더함: ") }, "'- 더함: '으로 시작하는 줄이 없어요")
    }

    @Test
    fun `6 - JVM과 JS의 파일을 함께 내놓는다`() {
        listOf(
            published("masking", ".module"),
            published("masking-jvm", ".jar"),
            published("masking-jvm", "-sources.jar"),
            published("masking-js", ".klib"),
            published("masking-js", "-sources.jar"),
        ).forEach(::existing)
    }

    @Test
    fun `6 - 설명서에 빠진 것이 없다`() = listOf("masking", "masking-jvm", "masking-js").forEach { artifact ->
        val written = pom(artifact).children().map { it.tagName }
        val missing = listOf("name", "description", "url", "licenses", "developers", "scm") - written.toSet()
        assertEquals(emptyList(), missing, "$artifact 의 설명서에 없는 것")
    }

    @Test
    fun `6 - 자바 17에서도 돈다`() = JarFile(existing(published("masking-jvm", ".jar"))).use { jar ->
        val entry = jar.getJarEntry("masking/MaskingKt.class")
        val major = DataInputStream(jar.getInputStream(entry)).use { it.skipBytes(6); it.readUnsignedShort() }
        assertTrue(major <= JAVA_17, "클래스 파일 버전이 ${major}예요. 자바 17은 ${JAVA_17}까지 읽어요")
    }

    @Test
    fun `6 - 만드는 도구는 딸려 가지 않는다`() {
        val dependencies = pom("masking-jvm").getElementsByTagName("dependency")
        val names = List(dependencies.length) { index ->
            (dependencies.item(index) as Element).getElementsByTagName("artifactId").item(0).textContent
        }
        assertEquals(listOf("kotlin-stdlib"), names)
    }

    private fun published(artifact: String, suffix: String) = published.resolve("$artifact/$VERSION/$artifact-$VERSION$suffix")

    private fun existing(file: File): File = file.also { assertTrue(it.isFile, "아직 없어요: ${it.name}") }

    private fun pom(artifact: String): Element = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(existing(published(artifact, ".pom"))).documentElement

    private fun Element.children(): List<Element> = List(childNodes.length) { childNodes.item(it) }.filterIsInstance<Element>()
}
