// 03-04 자료구조와 시간 복잡도 — 걸린 시간 대신 "몇 번 일했는가"를 세어 비교한다
package core.foundations.programming

// region search-steps
/** 앞에서부터 하나씩 비교한다. 찾을 때까지 비교한 횟수를 돌려준다. */
fun linearSearchSteps(sorted: List<Int>, target: Int): Int {
    var steps = 0
    for (x in sorted) {
        steps++
        if (x == target) return steps
    }
    return steps
}

/** 정렬된 목록의 가운데와 비교해 절반을 버리는 일을 반복한다. 비교한 횟수를 돌려준다. */
fun binarySearchSteps(sorted: List<Int>, target: Int): Int {
    var low = 0
    var high = sorted.lastIndex
    var steps = 0
    while (low <= high) {
        val mid = (low + high) / 2
        steps++
        when {
            sorted[mid] == target -> return steps
            sorted[mid] < target -> low = mid + 1    // 가운데보다 크면 왼쪽 절반을 버린다
            else -> high = mid - 1                    // 가운데보다 작으면 오른쪽 절반을 버린다
        }
    }
    return steps
}
// endregion

// region linked-list
/** 연결 리스트의 칸: 값과, 다음 칸으로 가는 참조 */
class Node(val value: Int, val next: Node?)

/** 맨 앞에 붙이기: 새 칸 하나만 만들고 기존 칸은 건드리지 않는다. 길이와 관계없이 일이 일정하다. */
fun prepend(head: Node?, value: Int): Node = Node(value, head)

/** index번째 값 찾기: 앞에서부터 index번 따라가야 한다. (값, 따라간 횟수)를 돌려준다. */
fun getAt(head: Node?, index: Int): Pair<Int, Int> {
    var node = head
    var hops = 0
    while (hops < index) {
        node = node?.next ?: error("범위 밖: $index")
        hops++
    }
    return (node ?: error("빈 리스트")).value to hops
}
// endregion

// region hash-table
/** 아주 작은 해시 테이블: 키의 hashCode로 칸(bucket)을 고르고, 같은 칸에 든 것끼리만 비교한다. */
class TinyHashTable(bucketCount: Int) {
    private val buckets = Array(bucketCount) { mutableListOf<Pair<String, Int>>() }

    private fun bucketOf(key: String) = buckets[(key.hashCode() and Int.MAX_VALUE) % buckets.size]

    fun put(key: String, value: Int) {
        val bucket = bucketOf(key)
        bucket.removeAll { it.first == key }
        bucket += key to value
    }

    /** (값, 찾느라 비교한 횟수) */
    fun get(key: String): Pair<Int?, Int> {
        var compared = 0
        for ((k, v) in bucketOf(key)) {
            compared++
            if (k == key) return v to compared
        }
        return null to compared
    }
}
// endregion

// region tree
/** 이진 탐색 트리의 칸: 왼쪽에는 작은 키, 오른쪽에는 큰 키 */
class TreeNode(val key: Int) {
    var left: TreeNode? = null
    var right: TreeNode? = null
}

fun insert(root: TreeNode?, key: Int): TreeNode {
    if (root == null) return TreeNode(key)
    if (key < root.key) root.left = insert(root.left, key) else root.right = insert(root.right, key)
    return root
}

fun buildTree(keys: List<Int>): TreeNode? = keys.fold(null as TreeNode?) { tree, key -> insert(tree, key) }

/** 맨 위에서 가장 깊은 칸까지의 층 수 = 찾을 때 최악의 비교 횟수 */
fun depth(root: TreeNode?): Int = if (root == null) 0 else 1 + maxOf(depth(root.left), depth(root.right))
// endregion

// region unsorted-binary-search
/** 정렬되지 않은 목록에 이진 탐색을 쓰면, 들어 있는 원소도 못 찾을 수 있다. */
fun binarySearchOnUnsorted(): Int {
    val numbers = listOf(5, 1, 4, 2, 3)   // 정렬되어 있지 않다
    return numbers.binarySearch(5)        // 5는 0번에 있지만, 결과는 정해져 있지 않다
}
// endregion
