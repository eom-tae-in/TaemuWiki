package broken

import cafe.CafeProperties
import cafe.Order
import cafe.OrderRepository
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.slf4j.MDCContext
import kotlinx.coroutines.withContext
import org.slf4j.MDC
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

// region final
@Service
class Till(private val cafe: CafeProperties) {
    @Transactional
    fun open(): String = "${cafe.name} 열었어요"

    @Transactional
    final fun close(): String = "${cafe.name} 닫았어요"
}
// endregion

// region checked
@Service
class Receipts(private val orders: OrderRepository) {
    @Transactional
    fun print(menu: String) {
        orders.save(Order(menu, 1))
        throw IOException("종이가 없어요")
    }

    @Transactional(rollbackFor = [Exception::class])
    fun printOrUndo(menu: String) {
        orders.save(Order(menu, 1))
        throw IOException("종이가 없어요")
    }
}
// endregion

// region suspend
@Service
class Ledger(private val orders: OrderRepository) {
    @Transactional
    suspend fun writeThenFail(menu: String) {
        orders.save(Order(menu, 1))
        error("문제가 생겼어요")
    }
}
// endregion

// region mdc
@RestController
class OrderNumberController {
    @GetMapping("/lost")
    suspend fun lost(): String {
        delay(5.milliseconds)   // 다른 스레드에서 이어진다
        return "주문 ${MDC.get("order")}"
    }

    @GetMapping("/kept")
    suspend fun kept(): String = withContext(MDCContext()) {
        delay(5.milliseconds)
        "주문 ${MDC.get("order")}"
    }
}
// endregion
