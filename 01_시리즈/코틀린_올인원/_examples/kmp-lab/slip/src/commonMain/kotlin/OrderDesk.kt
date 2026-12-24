import kotlin.uuid.Uuid

// region desk
interface DraftBox {
    fun save(text: String)
}

class OrderDesk(private val drafts: DraftBox) {
    fun orderNumber(): String = Uuid.random().toString()

    fun pause(text: String): String {
        drafts.save(text)
        return "적던 주문을 저장했어요"
    }
}
// endregion
