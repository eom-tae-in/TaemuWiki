package cafe

import codegen.ToMap

// region shelf
/** [MappedType]은 KSP가 만드는 타입이라 첫 라운드에는 아직 없다. */
@ToMap
class Shelf(val label: String, val type: MappedType)
// endregion
