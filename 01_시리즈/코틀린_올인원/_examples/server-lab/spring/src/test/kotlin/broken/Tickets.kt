package broken

import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.ManyToOne
import jakarta.persistence.Transient
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.data.jpa.repository.JpaRepository

@SpringBootApplication
class BrokenApplication

// region entities
@Entity
class Seat(val name: String) {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0

    @Transient   // 표에는 없는 칸
    val label = "$name 자리"
}

@Entity
data class Ticket(
    val menu: String,
    var cups: Int,
    @ManyToOne(fetch = FetchType.LAZY) val seat: Seat,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
)
// endregion

interface Seats : JpaRepository<Seat, Long>

interface Tickets : JpaRepository<Ticket, Long> {
    // region returns
    fun findFirstByMenu(menu: String): Ticket?   // 없으면 null
    fun getByMenu(menu: String): Ticket          // 없으면 예외
    // endregion
}
