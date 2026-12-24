package cafe

import java.util.*
import kotlin.math.max

// region messy
class order_line(val menu:String,val price:Int,
    val count: Int)
{
    fun Total(): Int { return price*count }
}

fun receipt(lines:List<order_line>,customer:String?,discount:Int=0):String{
  val total=lines.sumOf{it.Total()}-discount
    val name = if(customer==null) "손님" else customer;
    return lines.filter { it.count > 0 }.map { "${it.menu} ${it.count}개" }.joinToString(separator = ", ", prefix = "$name: ") + " 합계 ${total}원"
}
// endregion
