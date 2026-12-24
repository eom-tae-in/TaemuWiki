// 노트: 40-10_JVM_백엔드_코드_생성(심화)
package interop.compiled

// region startup
val startLog = StringBuilder()
val menuBoard = "메뉴판".also { startLog.append("메뉴판 ") }
val stockTable = "재고표".also { startLog.append("재고표 ") }
const val OPEN_HOUR = 9

object Alarm {
    init { startLog.append("알림 ") }
    const val SOUND = "딩동"
    val volume = 5
}
// endregion
