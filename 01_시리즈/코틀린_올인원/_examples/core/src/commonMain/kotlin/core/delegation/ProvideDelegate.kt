// 노트: 14-09_provideDelegate로_위임_생성_제어
package core.delegation

import kotlin.properties.PropertyDelegateProvider
import kotlin.properties.ReadOnlyProperty
import kotlin.reflect.KProperty

// region late-check
class LateSetting(private val values: Map<String, String>) {
    operator fun getValue(owner: Any?, property: KProperty<*>): String =
        values[property.name] ?: error("설정이 없어요: ${property.name}")
}

class LateConfig(values: Map<String, String>) {
    val host: String by LateSetting(values)
    val token: String by LateSetting(values)
}
// endregion

// region early-check
class RequiredSetting(private val values: Map<String, String>) {
    operator fun provideDelegate(owner: Any?, property: KProperty<*>): ReadOnlyProperty<Any?, String> {
        val value = values[property.name] ?: error("설정이 없어요: ${property.name}")
        return ReadOnlyProperty { _, _ -> value }
    }
}

class EarlyConfig(values: Map<String, String>) {
    val host: String by RequiredSetting(values)
    val token: String by RequiredSetting(values)
}
// endregion

// region order
class Announce(private val log: MutableList<String>) {
    operator fun provideDelegate(owner: Any?, property: KProperty<*>): Announce {
        log += "준비 ${property.name}"
        return this
    }

    operator fun getValue(owner: Any?, property: KProperty<*>): Int {
        log += "읽기 ${property.name}"
        return property.name.length
    }
}

class Order(log: MutableList<String>) {
    val first by Announce(log)
    init { log += "init" }
    val second by Announce(log)
}

fun provideOrder(): List<String> {
    val log = mutableListOf<String>()
    val order = Order(log)
    log += "합 ${order.first + order.second}"
    return log
}
// endregion

// region registry
abstract class Form {
    private val fields = mutableListOf<String>()
    val fieldNames: List<String> get() = fields

    protected fun field(): PropertyDelegateProvider<Form, ReadOnlyProperty<Form, String>> =
        PropertyDelegateProvider { form, property ->
            form.fields += property.name                    // 아직 읽지 않았어도 목록에 오른다
            ReadOnlyProperty { _, current -> "<${current.name}>" }
        }
}

class LoginForm : Form() {
    val email by field()
    val password by field()
}
// endregion
