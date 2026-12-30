// 노트: 49-05. 편지를 보내는 코드. 고치기 전과 후의 동작은 같다.
package cafe

// region mailbox
data class Letter(val to: String, val text: String)

interface Mailbox {
    fun send(letter: Letter)

    fun sendAll(letters: List<Letter>) = letters.forEach(::send)
}
// endregion

// region before
class Notice(private val mailbox: Mailbox) {
    fun closedToday(guests: List<String>) {
        for (guest in guests) mailbox.send(Letter(guest, "오늘은 쉬어요"))
    }
}
// endregion

// region after
class BatchedNotice(private val mailbox: Mailbox) {
    fun closedToday(guests: List<String>) = mailbox.sendAll(guests.map { Letter(it, "오늘은 쉬어요") })
}
// endregion

// region payment
interface CardCompany {
    suspend fun pay(amount: Int): String
}

class Till(private val card: CardCompany) {
    suspend fun checkout(amount: Int): String =
        try {
            "승인 ${card.pay(amount)}"
        } catch (_: java.net.SocketTimeoutException) {
            "카드사가 답이 없어요. 현금으로 받아 주세요"
        }
}
// endregion
