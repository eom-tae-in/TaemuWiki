// 노트: 99-06_연산자_규약_치트시트
package core.delegation

import kotlin.reflect.KProperty

// region spy
/** 기호를 만나면 어떤 함수가 어떤 값으로 불렸는지 적어 둔다. */
class Spy(val name: String, val log: MutableList<String>) : Comparable<Spy> {
    private fun <T> called(call: String, result: T): T =
        result.also { log += "$name.$call" }

    operator fun plus(other: Any?): Spy = called("plus($other)", this)
    operator fun times(other: Any?): Spy = called("times($other)", this)
    operator fun rem(other: Any?): Spy = called("rem($other)", this)
    operator fun unaryMinus(): Spy = called("unaryMinus()", this)
    operator fun not(): Boolean = called("not()", true)
    operator fun inc(): Spy = called("inc()", this)

    override fun compareTo(other: Spy): Int = called("compareTo($other)", 1)
    override fun equals(other: Any?) = called("equals($other)", false)
    override fun hashCode(): Int = name.hashCode()
    override fun toString(): String = name
    // endregion

    // region spy-places
    operator fun get(vararg index: Any?): Int = called("get(${index.joinToString()})", 0)
    operator fun set(index: Any?, value: Any?): Unit = called("set($index, $value)", Unit)
    operator fun contains(item: Any?): Boolean = called("contains($item)", true)
    operator fun rangeTo(end: Any?): String = called("rangeTo($end)", "$name..$end")
    operator fun rangeUntil(end: Any?): String = called("rangeUntil($end)", "$name..<$end")
    operator fun invoke(vararg given: Any?): Int = called("invoke(${given.joinToString()})", 0)

    operator fun iterator(): Iterator<Int> = called("iterator()", listOf(7).iterator())
    operator fun component1(): Int = called("component1()", 1)
    operator fun component2(): Int = called("component2()", 2)
    operator fun getValue(owner: Any?, property: KProperty<*>): Int = called("getValue(${property.name})", 0)
    operator fun setValue(owner: Any?, property: KProperty<*>, value: Int): Unit =
        called("setValue(${property.name}, $value)", Unit)
}
// endregion

/** [expression]을 계산하는 동안 불린 함수들. */
fun callsOf(expression: (a: Spy, b: Spy) -> Any?): List<String> {
    val log = mutableListOf<String>()
    val _ = expression(Spy("a", log), Spy("b", log))
    return log
}
