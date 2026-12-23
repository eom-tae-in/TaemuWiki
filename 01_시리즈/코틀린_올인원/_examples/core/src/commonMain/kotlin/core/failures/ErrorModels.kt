// 오류 모델링 선택 기준 (노트 19-06_오류_모델링_선택_기준)
package core.failures

// region stock
class Shelf(private val stock: MutableMap<String, Int>) {
    fun countOrNull(item: String): Int? = stock[item]

    fun take(item: String, count: Int): TakeResult {
        require(count > 0) { "개수는 1 이상이어야 해요: $count" }
        val left = stock[item] ?: return TakeResult.Unknown(item)
        if (left < count) return TakeResult.NotEnough(item, left)
        stock[item] = left - count
        return TakeResult.Taken(left - count)
    }
}

sealed interface TakeResult {
    data class Taken(val left: Int) : TakeResult

    data class NotEnough(val item: String, val left: Int) : TakeResult

    data class Unknown(val item: String) : TakeResult
}
// endregion

// region use
fun answer(result: TakeResult): String = when (result) {
    is TakeResult.Taken -> "꺼냈어요. ${result.left}개 남았어요"
    is TakeResult.NotEnough -> "${result.item}: ${result.left}개뿐이에요"
    is TakeResult.Unknown -> "${result.item}: 없는 물건이에요"
}
// endregion

// region boundary
class NetworkDownException : Exception("연결이 끊겼어요")

fun interface PriceServer {
    fun fetch(item: String): String
}

sealed interface PriceLookup {
    data class Found(val price: Int) : PriceLookup

    data object Offline : PriceLookup

    data class Broken(val raw: String) : PriceLookup
}

fun lookUp(server: PriceServer, item: String): PriceLookup {
    val raw = try {
        server.fetch(item)
    } catch (_: NetworkDownException) {
        return PriceLookup.Offline
    }
    val price = raw.toIntOrNull() ?: return PriceLookup.Broken(raw)
    return PriceLookup.Found(price)
}
// endregion

// region both-doors
class MemberDirectory(private val names: Map<Int, String>) {
    fun findOrNull(id: Int): String? = names[id]

    fun get(id: Int): String = findOrNull(id) ?: throw NoSuchElementException("회원이 없어요: $id")
}
// endregion
