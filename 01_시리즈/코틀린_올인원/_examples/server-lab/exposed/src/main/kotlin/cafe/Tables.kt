package cafe

import org.jetbrains.exposed.v1.core.dao.id.IntIdTable

// region tables
object Guests : IntIdTable("guests") {
    val name = varchar("name", length = 50)
}

object Orders : IntIdTable("orders") {
    val menu = varchar("menu", length = 50)
    val cups = integer("cups")
    val memo = varchar("memo", length = 200).nullable()
    val guest = reference("guest_id", Guests)
}
// endregion
