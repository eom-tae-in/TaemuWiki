// 노트: 61-01_대화형·노트북_환경. 칸을 하나씩 돌리고 앞 칸을 기억하는 가장 작은 엔진.
package notebook

import javax.script.ScriptEngineManager

// region notebook
/** 칸을 받는 대로 컴파일해 돌린다. 앞 칸에서 만든 이름은 뒤 칸에서 보인다 */
class Notebook {
    private val engine = ScriptEngineManager().getEngineByExtension("kts")

    fun run(cell: String): Any? = engine.eval(cell)
}
// endregion
