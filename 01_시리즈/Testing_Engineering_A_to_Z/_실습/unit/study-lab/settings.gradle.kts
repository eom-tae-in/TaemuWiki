rootProject.name = "study-lab"

include("tool")     // 테스트를 골라 돌리고 결과를 짧게 적는 작은 실행기
include("core")     // 올바른 제품 코드와 통과하는 테스트
include("broken")   // 교육용: 일부러 틀리게 만든 테스트. 기본 검사(check)에는 들어가지 않아요
include("coroutine") // Kotlin 코루틴의 가상 시간
