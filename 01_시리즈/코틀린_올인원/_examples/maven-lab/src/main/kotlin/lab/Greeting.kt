package lab

// region kotlin
data class Guest(val name: String)

fun greet(guest: Guest): String = "${guest.name} 님, ${Clock.partOfDay(20)}이에요"
// endregion

fun main() = println(greet(Guest("태무")))
