// 노트: 61-03_코틀린_스크립트_활용. 다른 스크립트가 @file:Import로 가져다 쓰는 파일
// region dry-run
/** `--apply`를 붙이기 전에는 무엇을 할지만 알려 준다 */
class Plan(args: Array<String>) {
    private val real = "--apply" in args

    fun step(what: String, action: () -> Unit) {
        println(if (real) what else "(연습) $what")
        if (real) action()
    }
}
// endregion
