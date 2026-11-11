// 03-04 자료구조와 시간 복잡도 예제의 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.programming

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DataStructuresTest {
    @Test
    fun linearGrowsWithNBinaryWithLogN() {
        for ((n, binary) in listOf(8 to 4, 1024 to 11, 1_000_000 to 20)) {
            val sorted = (1..n).toList()
            assertEquals(n, linearSearchSteps(sorted, n))       // 맨 끝을 찾는 최악의 경우: n번
            assertEquals(binary, binarySearchSteps(sorted, n))  // 약 log₂ n번
        }
    }

    @Test
    fun stdlibBinarySearchAgrees() {
        val sorted = (1..1024).toList()
        assertEquals(1023, sorted.binarySearch(1024))
        assertEquals(-1, sorted.binarySearch(0))                 // 없으면 -(넣을 자리) - 1
    }

    @Test
    fun linkedListPrependIsCheapIndexIsNot() {
        var head: Node? = null
        for (v in 5 downTo 1) head = prepend(head, v)           // 1 → 2 → 3 → 4 → 5
        assertEquals(1 to 0, getAt(head, 0))
        assertEquals(5 to 4, getAt(head, 4))                    // 다섯 번째 값까지 네 번 따라간다
    }

    @Test
    fun hashTableComparesOnlyWithinOneBucket() {
        val spread = TinyHashTable(1024)
        val single = TinyHashTable(1)                           // 칸이 하나뿐이면 목록과 다를 바 없다
        val keys = (0 until 1000).map { "k$it" }
        keys.forEachIndexed { i, k -> spread.put(k, i); single.put(k, i) }
        assertEquals(999 to 1000, single.get("k999"))           // 하나뿐인 칸을 처음부터 끝까지 비교
        val spreadTotal = keys.sumOf { spread.get(it).second }
        val singleTotal = keys.sumOf { single.get(it).second }
        assertEquals(500_500, singleTotal)
        assertTrue(spreadTotal * 50 < singleTotal, "칸을 나누면 비교 횟수가 크게 줄어든다: $spreadTotal")
        assertEquals(null, spread.get("없는 키").first)
    }

    @Test
    fun treeShapeDependsOnInsertOrder() {
        assertEquals(3, depth(buildTree(listOf(4, 2, 6, 1, 3, 5, 7))))   // 고르게 퍼진 트리
        assertEquals(7, depth(buildTree(listOf(1, 2, 3, 4, 5, 6, 7))))   // 정렬된 순서로 넣으면 한 줄로 늘어선다
    }

    @Test
    fun binarySearchNeedsSortedInput() {
        assertTrue(binarySearchOnUnsorted() < 0)   // 들어 있는 5를 "없다"고 답한다
    }

    @Test
    fun quizAnswers() {
        assertEquals(11, binarySearchSteps((1..2000).toList(), 2000))    // 1번
        assertEquals(15, depth(buildTree((1..15).toList())))             // 3번
    }
}
