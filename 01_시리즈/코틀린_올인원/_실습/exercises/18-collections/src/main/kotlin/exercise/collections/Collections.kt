// 실습: 컬렉션과 데이터 처리 (노트 18-99_컬렉션과_데이터_처리_복습, 안내 실습_18_컬렉션과_데이터_처리)
package exercise.collections

data class Order(val id: Int, val customer: String, val items: List<Item>, val paid: Boolean)

data class Item(val name: String, val count: Int, val price: Int)

/** 1. 결제한 주문에 든 물건 이름을, 겹치지 않게, 처음 나온 순서로 */
fun paidItemNames(orders: List<Order>): List<String> = TODO("1번 문제")

/** 2. 손님별로 결제한 금액의 합. 결제하지 않은 주문만 있는 손님은 들어가지 않는다 */
fun spentByCustomer(orders: List<Order>): Map<String, Int> = TODO("2번 문제")

/** 3. 많이 쓴 순서로 손님 이름을 limit명까지. 금액이 같으면 이름순 */
fun topCustomers(orders: List<Order>, limit: Int): List<String> = TODO("3번 문제")

/** 4. 주문이 하나라도 있고 모두 결제됐으면 true. 주문이 없으면 false */
fun allSettled(orders: List<Order>): Boolean = TODO("4번 문제")

/** 5. 태그마다 글 번호 목록. add한 순서를 지킨다. 밖으로 준 목록이나 맵은 나중에 add해도 바뀌지 않는다 */
class TagIndex {
    fun add(postId: Int, tags: List<String>): Unit = TODO("5번 문제")

    fun postsOf(tag: String): List<Int> = TODO("5번 문제")

    fun snapshot(): Map<String, List<Int>> = TODO("5번 문제")
}

/** 6. days개씩 창을 밀며 평균을 구한다. 자료가 모자라면 빈 목록 */
fun movingAverages(values: List<Int>, days: Int): List<Double> = TODO("6번 문제")

/** 7. 콜라츠 수열. 짝수면 반으로, 홀수면 세 배 더하기 1. 1에 닿으면 1까지 내고 끝난다. 달라고 할 때만 계산한다 */
fun collatz(start: Long): Sequence<Long> = TODO("7번 문제")

/** 8. "이름=값" 줄들을 맵으로. 빈 줄과 #으로 시작하는 줄은 건너뛴다. 이름과 값의 앞뒤 빈칸은 없앤다. =가 없거나 이름이 빈 줄은 무시한다. 값에는 =가 들어 있어도 된다. 같은 이름이면 나중 것 */
fun readConfig(text: String): Map<String, String> = TODO("8번 문제")
