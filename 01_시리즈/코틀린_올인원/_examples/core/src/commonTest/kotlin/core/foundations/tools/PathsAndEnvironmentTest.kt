// 05-01 경로 해석·명령 찾기·환경 변수 모형의 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.tools

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PathsAndEnvironmentTest {
    private val here = "/home/me/TaemuWiki"

    @Test
    fun absoluteAndRelativePaths() {
        assertEquals("/etc/hosts", resolve(here, "/etc/hosts"))                  // 절대 경로는 지금 위치와 무관
        assertEquals("/home/me/TaemuWiki/notes", resolve(here, "notes"))        // 상대 경로
        assertEquals("/home/me/TaemuWiki/notes", resolve(here, "./notes"))
        assertEquals("/home/me", resolve(here, ".."))
        assertEquals("/home/me/Downloads", resolve(here, "../Downloads"))
        assertEquals("/home/me/projects", resolve(here, "~/projects"))
        assertEquals("/", resolve("/", ".."))                                   // 맨 위에서 더 올라갈 곳은 없다
    }

    @Test
    fun pathOrderDecidesWhichCommandRuns() {
        val files = setOf("/usr/bin/java", "/opt/jdk21/bin/java", "/usr/bin/git")
        assertEquals("/opt/jdk21/bin/java", findCommand("java", "/opt/jdk21/bin:/usr/bin", files))
        assertEquals("/usr/bin/java", findCommand("java", "/usr/bin:/opt/jdk21/bin", files))
        assertNull(findCommand("kotlinc", "/usr/bin", files))                    // command not found
        assertEquals("/opt/jdk21/bin/java", findCommand("/opt/jdk21/bin/java", "", files))
    }

    @Test
    fun childGetsACopy() {
        val parent = mapOf("HOME" to "/home/me", "LANG" to "C")
        val child = childEnvironment(parent, mapOf("LANG" to "C.UTF-8"))
        assertEquals("C.UTF-8", child["LANG"])
        assertEquals("C", parent["LANG"])
        assertEquals("/home/me", child["HOME"])
    }

    @Test
    fun quizAnswers() {
        assertEquals("/home/me/TaemuWiki/_examples", resolve("/home/me/TaemuWiki/notes", "../_examples"))   // 1번
        assertEquals("/home/me", resolve("/home/me/a/b", "../.."))                                          // 2번
    }
}
