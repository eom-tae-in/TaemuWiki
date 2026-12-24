// 노트: 61-03_코틀린_스크립트_활용. 앱이 읽는 우리만의 스크립트 `.menu.kts`
package automation

import java.io.File
import kotlin.script.experimental.annotations.KotlinScript
import kotlin.script.experimental.api.EvaluationResult
import kotlin.script.experimental.api.ResultWithDiagnostics
import kotlin.script.experimental.api.ResultValue
import kotlin.script.experimental.api.ScriptCompilationConfiguration
import kotlin.script.experimental.api.ScriptDiagnostic
import kotlin.script.experimental.api.constructorArgs
import kotlin.script.experimental.host.toScriptSource
import kotlin.script.experimental.jvm.dependenciesFromCurrentContext
import kotlin.script.experimental.jvm.jvm
import kotlin.script.experimental.jvmhost.BasicJvmScriptingHost

// region definition
/** `.menu.kts`의 부모. 여기 있는 이름이 스크립트에서 그냥 보인다 */
@KotlinScript(
    fileExtension = "menu.kts",
    compilationConfiguration = MenuSetting::class,
)
abstract class MenuScript(val event: Boolean) {
    val board = linkedMapOf<String, Int>()

    fun menu(name: String, price: Int) {
        require(price > 0) { "$name 가격이 $price 원이에요" }
        board[name] = price
    }
}

object MenuSetting : ScriptCompilationConfiguration({
    jvm { dependenciesFromCurrentContext(wholeClasspath = true) }
})
// endregion

// region host
fun readMenu(file: File, event: Boolean): Map<String, Int> {
    val result = BasicJvmScriptingHost().evalWithTemplate<MenuScript>(
        file.toScriptSource(),
        evaluation = { constructorArgs(event) },
    )
    return when (val value = result.scriptValue()) {
        is ResultValue.Error -> throw value.error
        else -> (value.scriptInstance as MenuScript).board
    }
}
// endregion

private fun ResultWithDiagnostics<EvaluationResult>.scriptValue(): ResultValue = when (this) {
    is ResultWithDiagnostics.Success -> value.returnValue
    is ResultWithDiagnostics.Failure -> throw MenuFormatException(problems())
}

// region problems
private fun ResultWithDiagnostics<*>.problems(): String = reports
    .filter { it.severity >= ScriptDiagnostic.Severity.ERROR }
    .joinToString("\n") { "${it.location?.start?.line}번째 줄: ${it.message}" }
// endregion

class MenuFormatException(message: String) : IllegalArgumentException(message)
