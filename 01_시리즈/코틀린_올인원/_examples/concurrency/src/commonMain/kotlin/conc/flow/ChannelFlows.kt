// 노트: 29-08_callbackFlow와_channelFlow
package conc.flow

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

// region thermometer
interface TemperatureListener {
    fun onChanged(degree: Int)

    fun onDisconnected(cause: Exception?)
}

class Thermometer {
    private val listeners = mutableListOf<TemperatureListener>()
    val listenerCount get() = listeners.size

    fun add(listener: TemperatureListener) { listeners += listener }

    fun remove(listener: TemperatureListener) { listeners -= listener }

    fun change(degree: Int) = listeners.toList().forEach { it.onChanged(degree) }

    fun disconnect(cause: Exception? = null) = listeners.toList().forEach { it.onDisconnected(cause) }
}
// endregion

// region readings
fun Thermometer.readings(): Flow<Int> = callbackFlow {
    val listener = object : TemperatureListener {
        override fun onChanged(degree: Int) { trySend(degree) }

        override fun onDisconnected(cause: Exception?) { close(cause) }
    }
    add(listener)
    awaitClose { remove(listener) }
}
// endregion

// region forgot-close
fun Thermometer.leakyReadings(): Flow<Int> = callbackFlow {
    add(object : TemperatureListener {
        override fun onChanged(degree: Int) { trySend(degree) }
        override fun onDisconnected(cause: Exception?) { close(cause) }
    })
}
// endregion

// region together
private suspend fun askShop(shop: String, millis: Int): String {
    delay(millis.milliseconds)
    return shop
}

fun oneByOne(shops: Map<String, Int>): Flow<String> = flow {
    for ((shop, millis) in shops) emit(askShop(shop, millis))
}

fun together(shops: Map<String, Int>): Flow<String> = channelFlow {
    for ((shop, millis) in shops) launch { send(askShop(shop, millis)) }
}
// endregion

// region broken-launch
fun brokenTogether(shops: Map<String, Int>): Flow<String> = flow {
    coroutineScope {
        for ((shop, millis) in shops) launch { emit(askShop(shop, millis)) }
    }
}
// endregion
