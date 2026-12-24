// 노트: 62-09_JPA_엔티티를_data_class로_만든_문제
package broken

import jakarta.persistence.CascadeType
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import org.springframework.data.jpa.repository.JpaRepository

// region cart
@Entity
class Cart {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @OneToMany(
        mappedBy = "cart", cascade = [CascadeType.ALL], orphanRemoval = true,
    )
    var lines: MutableSet<CartLine> = mutableSetOf()
}

@Entity
data class CartLine(
    val menu: String,
    var cups: Int,
    @ManyToOne(fetch = FetchType.LAZY) val cart: Cart,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
)
// endregion

// region take-one
/** 빼기 단추. 한 잔을 줄이고, 0잔이 되면 줄을 지운다 */
fun Cart.takeOne(menu: String): Boolean {
    val line = lines.first { it.menu == menu }
    line.cups -= 1
    return line.cups == 0 && lines.remove(line)
}
// endregion

@Entity
class SafeCart {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @OneToMany(mappedBy = "cart", cascade = [CascadeType.ALL], orphanRemoval = true)
    var lines: MutableSet<SafeCartLine> = mutableSetOf()
}

// region safe-line
@Entity
class SafeCartLine(
    var menu: String,
    var cups: Int,
    @ManyToOne(fetch = FetchType.LAZY) var cart: SafeCart,
) {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    override fun equals(other: Any?): Boolean =
        this === other ||
            (other is SafeCartLine && id != null && id == other.id)

    override fun hashCode(): Int = SafeCartLine::class.hashCode()
}
// endregion

fun SafeCart.takeOne(menu: String): Boolean {
    val line = lines.first { it.menu == menu }
    line.cups -= 1
    return line.cups == 0 && lines.remove(line)
}

interface Carts : JpaRepository<Cart, Long>

interface SafeCarts : JpaRepository<SafeCart, Long>
