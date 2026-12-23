// 05-02 Git 모형의 동작 검증. 기대값은 같은 순서로 실행한 실제 Git(2.40.0)의 출력과 같다.
package core.foundations.tools

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class GitModelTest {
    private fun repoWithFirstCommit() = ToyGit().apply {
        workingTree["list.txt"] = "우유"
        add("list.txt")
        commit("장보기 목록 추가")
    }

    @Test
    fun fileMovesThroughThreeAreas() {
        val git = ToyGit()
        git.workingTree["list.txt"] = "우유"
        assertEquals(listOf("?? list.txt"), status(git))          // 새 파일: 추적하지 않음
        git.add("list.txt")
        assertEquals(listOf("A  list.txt"), status(git))          // 스테이징됨
        git.commit("장보기 목록 추가")
        assertEquals(emptyList(), status(git))                    // 깨끗함
        git.workingTree["list.txt"] = "우유 달걀"
        assertEquals(listOf(" M list.txt"), status(git))          // 고쳤지만 스테이징 전
        git.add("list.txt")
        assertEquals(listOf("M  list.txt"), status(git))
    }

    @Test
    fun commitTakesTheStagedContentNotTheWorkingTree() {
        val git = repoWithFirstCommit()
        git.workingTree["list.txt"] = "우유 달걀"
        git.add("list.txt")
        git.workingTree["list.txt"] = "우유 달걀 빵"                // add 뒤에 또 고침
        assertEquals(listOf("MM list.txt"), status(git))
        git.commit("달걀 추가")
        assertEquals("우유 달걀", git.head?.files?.get("list.txt"))  // 빵은 커밋에 없다
        assertEquals(listOf(" M list.txt"), status(git))
        assertEquals(listOf("달걀 추가", "장보기 목록 추가"), history(git.head))
    }

    @Test
    fun nothingStagedMeansNothingToCommit() {
        val git = repoWithFirstCommit()
        git.workingTree["list.txt"] = "우유 달걀"
        assertFailsWith<IllegalStateException> { git.commit("add를 잊음") }
    }

    @Test
    fun branchIsAMovableNameForACommit() {
        val git = repoWithFirstCommit()
        val first = git.head
        createAndSwitch(git, "try")
        assertSame(first, git.head)                                // 만든 직후에는 같은 커밋을 가리킨다
        git.workingTree["list.txt"] = "우유 빵"
        assertFailsWith<IllegalStateException> { switchTo(git, "main") }
        git.add("list.txt")
        git.commit("빵 추가")
        switchTo(git, "main")
        assertSame(first, git.head)                                // main은 움직이지 않았다
        assertEquals("우유", git.workingTree["list.txt"])
        switchTo(git, "try")
        assertEquals("우유 빵", git.workingTree["list.txt"])
        assertSame(first, git.head?.parent)
    }

    @Test
    fun quizAnswers() {
        val git = ToyGit()                                         // 2번: a만 add하고 커밋
        git.workingTree["a.txt"] = "1"
        git.workingTree["b.txt"] = "1"
        git.add("a.txt")
        git.commit("a 추가")
        assertEquals(setOf("a.txt"), git.head?.files?.keys)
        assertEquals(listOf("?? b.txt"), status(git))
    }
}
