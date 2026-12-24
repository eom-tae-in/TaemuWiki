package cafe

// region sam-use
val menuBoard = BoardWriter { append("라떼 4500").append('\n').append("모카 5000") }
// endregion

// region lombok-use
fun describe(ticket: Ticket): String = "${ticket.number}번 ${ticket.menu}"
// endregion
