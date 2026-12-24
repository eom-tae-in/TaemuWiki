package cafe

import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.dao.IntEntity
import org.jetbrains.exposed.v1.dao.IntEntityClass

// region dao
class Guest(id: EntityID<Int>) : IntEntity(id) {
    companion object : IntEntityClass<Guest>(Guests)

    var name by Guests.name
}

class CafeOrder(id: EntityID<Int>) : IntEntity(id) {
    companion object : IntEntityClass<CafeOrder>(Orders)

    var menu by Orders.menu
    var cups by Orders.cups
    var guest by Guest referencedOn Orders.guest
}
// endregion
