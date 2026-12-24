package cafe

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

// region entity
@Entity
@Table(name = "orders")
class Order(
    @Column(nullable = false)
    var menu: String,
    var cups: Int,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    override fun equals(other: Any?): Boolean =
        this === other || (other is Order && id != null && id == other.id)

    override fun hashCode(): Int = Order::class.hashCode()
}
// endregion

// region repository
interface OrderRepository : JpaRepository<Order, Long> {
    fun findFirstByMenu(menu: String): Order?
}
// endregion

// region service
@Service
class OrderService(
    private val orders: OrderRepository,
    private val cafe: CafeProperties,
) {
    @Transactional
    fun place(menu: String, cups: Int): Order {
        if (cups > cafe.maxCups) throw TooManyCups(cafe.maxCups)
        return orders.save(Order(menu, cups))
    }

    @Transactional(readOnly = true)
    fun find(id: Long): Order? = orders.findByIdOrNull(id)
}
// endregion
