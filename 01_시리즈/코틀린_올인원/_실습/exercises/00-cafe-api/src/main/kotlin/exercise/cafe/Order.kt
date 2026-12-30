// 체크포인트: 카페 주문 API 서버 (노트 00-08_JVM_백엔드_경로, 안내 실습_00_카페_주문_API_서버)
package exercise.cafe

import kotlinx.serialization.Serializable

@Serializable
enum class Status { WAITING, MAKING, READY, PICKED_UP, CANCELLED }

@Serializable
data class NewOrder(val menu: String, val cups: Int = 1)

@Serializable
data class Order(val id: Int, val menu: String, val cups: Int, val status: Status)

/** 1단계. 이 상태에서 [next]로 바꿀 수 있나요? */
fun Status.canMoveTo(next: Status): Boolean =
    TODO("1단계: 요구 사항의 표대로 정해요. 새 상태가 생기면 컴파일러가 알려 주게 when으로 적어요")

/** 1단계. 주문에서 잘못된 점을 **모두** 적어요. 없으면 빈 목록이에요. */
fun NewOrder.problems(): List<String> =
    TODO("1단계: 메뉴와 잔 수를 봐요")
