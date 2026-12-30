package cafe

import codegen.ToMap

@ToMap
class Guest(val name: String, val visits: List<Int>)
