// 02-03 객체 수명과 가비지 컬렉션 — 도달 가능성의 개념 모델과 메모리 누수
// HeapGraph는 "어떤 객체가 어떤 객체를 가리키는가"만 남긴 개념 모델이에요. 실제 GC의 구현은 플랫폼마다 달라요.
package core.foundations.memory

// region graph
/** 개념 모델: 객체 이름 → 그 객체가 가리키는 객체 이름들 */
class HeapGraph(private val edges: Map<String, List<String>>) {
    val objects: Set<String> get() = edges.keys
    fun refsOf(name: String): List<String> = edges[name].orEmpty()
}
// endregion

// region example-heap
// 지역 변수 user가 User를 가리키고, User → Profile → Avatar. Cart와 Item은 서로만 가리킨다(순환).
val exampleHeap = HeapGraph(
    mapOf(
        "User" to listOf("Profile"),
        "Profile" to listOf("Avatar"),
        "Avatar" to emptyList(),
        "Cart" to listOf("Item"),
        "Item" to listOf("Cart"),
        "OldReport" to emptyList(),
    ),
)
val exampleRoots = listOf("User")   // 루트: 지금 실행 중인 함수의 지역 변수 등이 가리키는 객체
// endregion

// region mark
/** 표시(mark): 루트에서 참조를 따라가며 닿는 객체를 모두 표시한다. 표시한 순서를 돌려준다. */
fun markReachable(heap: HeapGraph, roots: List<String>): List<String> {
    val marked = linkedSetOf<String>()
    val toVisit = ArrayDeque(roots)
    while (toVisit.isNotEmpty()) {
        val name = toVisit.removeFirst()
        if (!marked.add(name)) continue      // 이미 표시했으면 건너뛴다. 그래서 순환이 있어도 끝난다
        toVisit.addAll(heap.refsOf(name))
    }
    return marked.toList()
}

/** 정리(sweep): 표시되지 않은 객체가 정리 대상이다. */
fun garbage(heap: HeapGraph, roots: List<String>): Set<String> =
    heap.objects - markReachable(heap, roots).toSet()
// endregion

// region ref-count
/** 참조 계산 모델: 자기를 가리키는 참조 수가 0이 된 객체만 정리한다. */
fun garbageByRefCount(heap: HeapGraph, roots: List<String>): Set<String> {
    val counts = heap.objects.associateWith { 0 }.toMutableMap()
    for (r in roots) counts[r] = counts.getValue(r) + 1
    for (o in heap.objects) for (t in heap.refsOf(o)) counts[t] = counts.getValue(t) + 1
    val freed = mutableSetOf<String>()
    var changed = true
    while (changed) {                        // 0인 객체를 정리하면 그 객체가 가리키던 대상의 수가 줄어든다
        changed = false
        for (o in heap.objects) {
            if (o !in freed && counts.getValue(o) == 0) {
                freed += o
                changed = true
                for (t in heap.refsOf(o)) counts[t] = counts.getValue(t) - 1
            }
        }
    }
    return freed                             // 서로를 가리키는 순환은 수가 0이 되지 않아 남는다
}
// endregion

// region listener-leak
class EventBus {
    private val listeners = mutableListOf<(String) -> Unit>()

    /** 구독하고, 구독을 끊는 함수를 돌려준다. */
    fun subscribe(listener: (String) -> Unit): () -> Unit {
        listeners += listener
        return { listeners -= listener }
    }

    fun publish(event: String) = listeners.forEach { it(event) }
    val listenerCount: Int get() = listeners.size
}

class Screen(private val bus: EventBus) {
    val cache = IntArray(100_000)            // 화면이 들고 있는 큰 데이터
    var lastEvent: String? = null
    private var unsubscribe: (() -> Unit)? = null

    fun open() {
        unsubscribe = bus.subscribe { lastEvent = it }   // 람다가 this(Screen)를 캡처한다
    }

    fun close() {
        unsubscribe?.invoke()                // 구독을 끊어야 bus → 람다 → Screen 연결이 사라진다
        unsubscribe = null
    }
}
// endregion

// region leak-demo
/** 화면을 열고, close() 없이 버린다. 화면을 가리키는 변수는 없지만 bus가 여전히 람다를, 람다가 화면을 가리킨다. */
fun forgetToClose(bus: EventBus): Screen {
    val screen = Screen(bus)
    screen.open()
    return screen                            // 호출한 쪽이 이 반환값을 버려도 화면은 bus에서 도달 가능하다
}
// endregion
