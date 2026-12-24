// IntelliJ IDEA 2026.3의 스크래치 "설명 모드"가 쓰는 것과 같은 스크립트 정의 (노트 52-03_IDE의_스크립팅과_노트북_지원)
package explain

import kotlin.script.experimental.annotations.KotlinScript
import kotlin.script.experimental.api.ScriptCompilationConfiguration
import kotlin.script.experimental.api.ScriptEvaluationConfiguration
import kotlin.script.experimental.api.asSuccess
import kotlin.script.experimental.api.constructorArgs
import kotlin.script.experimental.api.explainField
import kotlin.script.experimental.api.refineConfigurationBeforeEvaluate
import kotlin.script.experimental.api.scriptExecutionWrapper
import kotlin.script.experimental.api.with

@KotlinScript(
    fileExtension = "kts",
    compilationConfiguration = ExplainCompilation::class,
    evaluationConfiguration = ExplainEvaluation::class,
)
abstract class ExplainScript(vararg args: String)

object ExplainCompilation : ScriptCompilationConfiguration({
    explainField("\$\$explain")
})

object ExplainEvaluation : ScriptEvaluationConfiguration({
    refineConfigurationBeforeEvaluate { (_, configuration, _) ->
        configuration.with {
            val values = mutableMapOf<String, Any?>()
            constructorArgs(values)
            scriptExecutionWrapper<Any?> { runScript ->
                try {
                    runScript()
                } finally {
                    values.forEach { (place, value) -> println("$place = $value") }
                }
            }
        }.asSuccess()
    }
})
