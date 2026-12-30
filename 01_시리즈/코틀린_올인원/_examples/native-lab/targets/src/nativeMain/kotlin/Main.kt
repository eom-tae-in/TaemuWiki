import kotlin.experimental.ExperimentalNativeApi

// region main
@OptIn(ExperimentalNativeApi::class)
fun main() {
    println("${Platform.osFamily} ${Platform.cpuArchitecture}")
}
// endregion
