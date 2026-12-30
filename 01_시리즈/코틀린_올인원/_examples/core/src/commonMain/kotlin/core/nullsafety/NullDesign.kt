// 노트: 11-08_null_설계_판단_기준
package core.nullsafety

// region absence
class Member(val id: Int, val name: String, val introduction: String? = null)

class MemberStore(private val members: List<Member>) {
    fun find(id: Int): Member? = members.find { it.id == id }                  // 없을 수 있는 질문

    fun search(keyword: String): List<Member> = members.filter { keyword in it.name }   // 없으면 빈 목록

    fun get(id: Int): Member =                                                 // 있어야 하는 것을 요구
        find(id) ?: throw NoSuchElementException("회원 ${id}번이 없어요")
}
// endregion

// region null-loses-reason
fun parseAgeOrNull(text: String): Int? {
    val age = text.trim().toIntOrNull() ?: return null
    return if (age in 0..150) age else null                // 숫자가 아닌 것과 범위 밖이 같은 null이 된다
}
// endregion

// region sealed-result
sealed interface AgeResult {
    data class Valid(val age: Int) : AgeResult
    data object Empty : AgeResult
    data class NotANumber(val text: String) : AgeResult
    data class OutOfRange(val age: Int) : AgeResult
}

fun parseAge(text: String): AgeResult {
    if (text.isBlank()) return AgeResult.Empty
    val age = text.trim().toIntOrNull() ?: return AgeResult.NotANumber(text)
    return if (age in 0..150) AgeResult.Valid(age) else AgeResult.OutOfRange(age)
}

fun ageMessage(result: AgeResult): String = when (result) {
    is AgeResult.Valid -> "${result.age}살로 저장했어요"
    AgeResult.Empty -> "나이를 입력해 주세요"
    is AgeResult.NotANumber -> "'${result.text}'은(는) 숫자가 아니에요"
    is AgeResult.OutOfRange -> "0부터 150 사이로 입력해 주세요"
}
// endregion

// region push-to-edge
class SignUpForm(val name: String?, val email: String?, val phone: String?)

class SignUp(val name: String, val email: String, val phone: String?)

fun toSignUp(form: SignUpForm): SignUp? {
    val name = form.name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val email = form.email?.trim()?.takeIf { "@" in it } ?: return null
    return SignUp(name, email, form.phone)                 // 전화번호는 정말로 없어도 된다
}

fun welcome(signUp: SignUp): String = "${signUp.name}님, ${signUp.email}로 안내를 보냈어요"
// endregion

// region related-nulls
class DeliveryLoose(val address: String?, val trackingNumber: String?, val pickupStore: String?)

sealed interface Delivery {
    data class Parcel(val address: String, val trackingNumber: String?) : Delivery
    data class Pickup(val store: String) : Delivery
}

fun guide(delivery: Delivery): String = when (delivery) {
    is Delivery.Parcel -> "${delivery.address}로 보내요 (${delivery.trackingNumber ?: "송장 준비 중"})"
    is Delivery.Pickup -> "${delivery.store}에서 찾아가세요"
}
// endregion
