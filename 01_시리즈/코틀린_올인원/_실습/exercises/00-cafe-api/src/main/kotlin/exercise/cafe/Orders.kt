package exercise.cafe

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable
import org.jetbrains.exposed.v1.jdbc.Database

/** 주문을 간직하는 곳. 테스트는 이 자리에 가짜를 넣기도 해요. */
interface Orders {
    suspend fun add(order: NewOrder): Order
    suspend fun find(id: Int): Order?

    /** 먼저 들어온 것부터. [status]가 null이면 모두 */
    suspend fun list(status: Status? = null): List<Order>

    /** 지금 [from]일 때만 [to]로 바꿔요. 바꿨으면 true */
    suspend fun move(id: Int, from: Status, to: Status): Boolean
}

object OrderTable : IntIdTable("orders") {
    val menu = varchar("menu", length = 50)
    val cups = integer("cups")
    val status = enumerationByName<Status>("status", length = 20)
}

/** 2단계. JDBC는 스레드를 붙들어요. 모든 질의를 [io]에서 돌려요. */
class DbOrders(
    private val database: Database,
    private val io: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(10),
) : Orders {
    override suspend fun add(order: NewOrder): Order =
        TODO("2단계: 처음 상태는 WAITING이에요")

    override suspend fun find(id: Int): Order? =
        TODO("2단계")

    override suspend fun list(status: Status?): List<Order> =
        TODO("2단계: 번호 순서예요")

    override suspend fun move(id: Int, from: Status, to: Status): Boolean =
        TODO("2단계: 읽고 나서 고치지 말고, UPDATE 한 번으로 끝내요")
}
