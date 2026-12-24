// 노트: 23-08_오류_합집합_타입_제안(Rich_Errors)
package preview.errors

// region sealed
class User(val name: String)

sealed interface LoadResult {
    class Loaded(val user: User) : LoadResult
    data object NotFound : LoadResult
    class Offline(val code: Int) : LoadResult
}

fun load(id: Int): LoadResult = when {
    id < 0 -> LoadResult.Offline(503)
    id == 0 -> LoadResult.NotFound
    else -> LoadResult.Loaded(User("손님$id"))
}

fun greet(id: Int): String = when (val result = load(id)) {
    is LoadResult.Loaded -> "안녕, ${result.user.name}"
    LoadResult.NotFound -> "없는 손님"
    is LoadResult.Offline -> "연결 실패 ${result.code}"
}
// endregion

// region null
class Card(val owner: String)

fun findUser(id: Int): User? = if (id > 0) User("손님$id") else null

fun findCard(user: User): Card? = if (user.name.endsWith("1")) Card(user.name) else null

fun cardOwner(id: Int): String = findUser(id)?.let(::findCard)?.owner ?: "왜 없는지 몰라요"
// endregion

// region first
fun firstOf(items: List<String?>): String = when (items.firstOrNull()) {
    null -> "비었거나, 첫 값이 null"
    else -> "값이 있어요"
}
// endregion
