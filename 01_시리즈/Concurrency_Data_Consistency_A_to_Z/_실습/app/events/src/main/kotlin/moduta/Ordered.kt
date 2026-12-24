package moduta

/** 30장의 판정. DB도 Kafka도 모르는 순수 함수예요. 번호만 견줘서 무엇을 할지 답해요. */
// #region decide
enum class Move { APPLY, IGNORE, HOLD, CONFLICT }

/** 전체 상태를 담은 이벤트: 더 새 것이면 덮어써요. 사이가 비어도 괜찮아요. */
fun onSnapshot(have: Int, came: Int): Move =
    if (came > have) Move.APPLY else Move.IGNORE

/** 변화량을 담은 이벤트: 바로 다음 번호일 때만 더해요. 건너뛰었으면 기다려요. */
fun onDelta(have: Int, came: Int): Move = when {
    came == have + 1 -> Move.APPLY
    came > have + 1 -> Move.HOLD
    else -> Move.IGNORE
}
// #endregion
