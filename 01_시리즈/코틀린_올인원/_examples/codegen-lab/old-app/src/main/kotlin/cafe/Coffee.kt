package cafe

import codegen.ToMap

// region coffee
@ToMap
data class Coffee(val name: String, val price: Int = 4500, val memo: String?)

fun receipt(coffee: Coffee): String = CoffeeMaps.toMap(coffee).entries.joinToString { (label, value) -> "$label=$value" }
// endregion
