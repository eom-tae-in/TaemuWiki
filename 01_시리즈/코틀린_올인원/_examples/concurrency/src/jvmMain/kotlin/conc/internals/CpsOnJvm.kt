// 노트: 28-01_연속_전달_스타일(CPS), 28-03_중단과_재개의_동작_원리
package conc.internals

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED

// region signature
fun signatureOf(name: String): String {
    val method = Class.forName("conc.internals.CpsKt").declaredMethods.single { it.name == name }
    return "${method.returnType.simpleName} $name(${method.parameterTypes.joinToString { it.simpleName }})"
}
// endregion

// region call-raw
fun callCoffeeByHand(): List<String> {
    val log = mutableListOf<String>()
    val grinder = SlowGrinder()
    val method = Class.forName("conc.internals.CpsKt").declaredMethods.single { it.name == "coffee" }
    val next = Continuation<String>(EmptyCoroutineContext) { log += "이어 받음: ${it.getOrThrow()}" }

    val returned = method.invoke(null, grinder, next)
    log += "돌아온 값은 표식: ${returned === COROUTINE_SUSPENDED}"
    grinder.finish()
    return log
}
// endregion

// region stack
private fun framesHere(): List<String> =
    Throwable().stackTrace.filter { it.fileName == "CpsOnJvm.kt" }.map { it.methodName }.filter { it != "framesHere" }

suspend fun outer(pauser: Pauser, log: MutableList<List<String>>) {
    middle(pauser, log)
    log += framesHere()
}

suspend fun middle(pauser: Pauser, log: MutableList<List<String>>) {
    inner(pauser, log)
    log += framesHere()
}

suspend fun inner(pauser: Pauser, log: MutableList<List<String>>) {
    log += framesHere()
    pauser.pause()
    log += framesHere()
}
// endregion
