package cafe

import codegen.ToMap

// region coffee
@ToMap
class Coffee(val name: String, private val cost: Int)

fun receipt(coffee: Coffee): String = coffee.toMap().entries.joinToString { (label, value) -> "$label=$value" }
// endregion
