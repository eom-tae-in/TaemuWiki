// 08-01 Kotlin Playground로 시작하기 — 브라우저에 그대로 붙여 넣어 실행하는 작은 프로그램
package core.intro.env

// region months
fun monthsToGoal(goal: Int, monthly: Int): Int {
    var saved = 0
    var months = 0
    while (saved < goal) {      // 목표에 닿을 때까지
        saved += monthly        // 한 달 치를 모으고
        months++                // 한 달이 지난다
    }
    return months
}
// endregion

// region checked
fun monthsToGoalChecked(goal: Int, monthly: Int): Int {
    require(monthly > 0) { "매달 모으는 금액은 0보다 커야 해요: $monthly" }
    return monthsToGoal(goal, monthly)
}
// endregion
