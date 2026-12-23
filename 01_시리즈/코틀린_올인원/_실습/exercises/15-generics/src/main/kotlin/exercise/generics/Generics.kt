// 실습: 제네릭 (노트 15-99_제네릭_복습, 안내 실습_15_제네릭)
package exercise.generics

/** 1. 나중에 넣은 것이 먼저 나온다. 비었을 때 pop과 peek은 null을 돌려준다. peek은 꺼내지 않고 보기만 한다 */
class Stack<T : Any> {
    val size: Int get() = TODO("1번 문제")
    fun push(item: T): Unit = TODO("1번 문제")
    fun pop(): T? = TODO("1번 문제")
    fun peek(): T? = TODO("1번 문제")
}

/** 2. 가장 작은 것과 가장 큰 것. 빈 목록이면 null. 한 번만 훑는다 */
fun <T : Comparable<T>> bounds(items: Iterable<T>): Pair<T, T>? = TODO("2번 문제")

open class Post(val title: String)
class Notice(title: String) : Post(title)

interface Feed<T> {
    fun next(): T
}

fun firstTitle(feed: Feed<Post>): String = feed.next().title

/** 3. 몸을 firstTitle(feed) 한 줄로 쓴다. 컴파일되게 하려면 Feed의 선언을 고쳐야 한다 */
fun noticeTitle(feed: Feed<Notice>): String = TODO("3번 문제")

fun <T> moveAll(from: MutableList<T>, to: MutableList<T>) {
    to.addAll(from)
    from.clear()
}

/** 4. 몸을 moveAll(notices, posts) 한 줄로 쓴다. 컴파일되게 하려면 moveAll의 매개변수 타입을 고쳐야 한다 */
fun archive(notices: MutableList<Notice>, posts: MutableList<Post>): Unit = TODO("4번 문제")

/** 5. value가 Int만 든 목록이면 그 목록을, 아니면 null을 돌려준다. 확인되지 않은 캐스트를 쓰지 않는다 */
fun asIntList(value: Any?): List<Int>? = TODO("5번 문제")

/** 6. T인 것과 아닌 것으로 나눈다. 순서는 지킨다 */
inline fun <reified T> List<Any?>.splitByType(): Pair<List<T>, List<Any?>> = TODO("6번 문제")

class Attribute<T : Any>(val name: String)

/** 7. 열쇠마다 값의 타입이 다른 가방. 없으면 null. 확인되지 않은 캐스트는 이 클래스 안의 한 곳에만 둔다 */
class Attributes {
    operator fun <T : Any> set(attribute: Attribute<T>, value: T): Unit = TODO("7번 문제")
    operator fun <T : Any> get(attribute: Attribute<T>): T? = TODO("7번 문제")

    /** 있으면 바꾼 값을 넣고, 없으면 아무 일도 하지 않는다 */
    fun <T : Any> update(attribute: Attribute<T>, change: (T) -> T): Unit = TODO("7번 문제")
}
