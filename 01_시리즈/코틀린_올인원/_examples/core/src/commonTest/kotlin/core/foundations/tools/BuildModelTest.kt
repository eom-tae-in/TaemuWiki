// 05-03 버전 비교·의존성 해석·작업 순서 모형의 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.tools

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BuildModelTest {
    @Test
    fun versionsCompareAsNumbers() {
        assertTrue(version("1.10.0") > version("1.9.0"))
        assertTrue("1.10.0" < "1.9.0")                              // 글자로 비교하면 거꾸로다
        assertTrue(version("2.0.0") > version("1.99.99"))
    }

    @Test
    fun majorVersionCarriesTheCompatibilityPromise() {
        assertTrue(promisesCompatibility(version("1.9.0"), version("1.11.0")))
        assertFalse(promisesCompatibility(version("1.11.0"), version("2.0.0")))
        assertFalse(promisesCompatibility(version("1.11.0"), version("1.9.0")))   // 낮추는 것은 약속하지 않는다
        assertFalse(promisesCompatibility(version("0.7.1"), version("0.8.0")))    // 0.x는 초기 개발 단계
    }

    // 실제 의존성 트리(kotlinx-coroutines-core 1.11.0, Kotlin 2.4.21)에서 옮긴 관계
    private val repository = listOf(
        Library("kotlin-stdlib", version("2.4.21"), mapOf("annotations" to version("13.0.0"))),
        Library("kotlin-stdlib", version("2.2.20"), mapOf("annotations" to version("13.0.0"))),
        Library("kotlinx-coroutines-core", version("1.11.0"), mapOf("annotations" to version("23.0.0"), "kotlin-stdlib" to version("2.2.20"))),
        Library("annotations", version("13.0.0")),
        Library("annotations", version("23.0.0")),
    )

    @Test
    fun highestRequestedVersionWins() {
        val direct = mapOf("kotlin-stdlib" to version("2.4.21"), "kotlinx-coroutines-core" to version("1.11.0"))
        assertEquals(
            mapOf(
                "kotlin-stdlib" to version("2.4.21"),
                "kotlinx-coroutines-core" to version("1.11.0"),
                "annotations" to version("23.0.0"),
            ),
            resolveDependencies(direct, repository),
        )
    }

    @Test
    fun transitiveDependenciesComeAlong() {
        val result = resolveDependencies(mapOf("kotlinx-coroutines-core" to version("1.11.0")), repository)
        assertEquals(setOf("kotlinx-coroutines-core", "annotations", "kotlin-stdlib"), result.keys)
        assertEquals(version("2.2.20"), result["kotlin-stdlib"])
    }

    @Test
    fun missingVersionFails() {
        assertFailsWith<IllegalStateException> {
            resolveDependencies(mapOf("kotlinx-coroutines-core" to version("9.9.9")), repository)
        }
    }

    private val tasks = mapOf(
        "classes" to listOf("compileKotlin"),
        "jar" to listOf("classes"),
        "compileTestKotlin" to listOf("classes"),
        "test" to listOf("classes", "compileTestKotlin"),
        "build" to listOf("jar", "test"),
    )

    @Test
    fun tasksRunAfterWhatTheyNeed() {
        assertEquals(listOf("compileKotlin", "classes", "compileTestKotlin", "test"), executionOrder("test", tasks))
        assertEquals(listOf("compileKotlin", "classes", "jar", "compileTestKotlin", "test", "build"), executionOrder("build", tasks))
    }

    @Test
    fun quizAnswers() {
        assertTrue(promisesCompatibility(version("1.4.2"), version("1.12.0")))    // 1번
        assertFalse(promisesCompatibility(version("1.4.2"), version("2.0.0")))
        assertEquals(listOf("compileKotlin", "classes", "jar"), executionOrder("jar", tasks))   // 4번
    }
}
