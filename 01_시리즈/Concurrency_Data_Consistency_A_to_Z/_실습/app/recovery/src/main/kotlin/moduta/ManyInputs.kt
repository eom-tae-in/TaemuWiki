package moduta

import kotlin.random.Random

/** 34장: 속성 기반 시험을 손으로 만들어요. 무작위 배달 순서를 넣고, 틀리면 가장 작은 입력으로 줄여요. */
// #region wallets
/** 이어지는 번호만 더하는 지갑과, 더 새 번호만 남기는 틀린 지갑. */
fun careful(deliveries: List<Int>): Int {
    var have = 0; var sum = 0; val waiting = mutableSetOf<Int>()
    for (v in deliveries) {
        if (onDelta(have, v) == Move.IGNORE) continue
        waiting += v
        while (waiting.remove(have + 1)) { have++; sum += pointsOf(have) }
    }
    return sum
}

fun latestOnly(deliveries: List<Int>): Int {
    var have = 0; var sum = 0
    for (v in deliveries) if (onSnapshot(have, v) == Move.APPLY) {
        have = v; sum += pointsOf(v)
    }
    return sum
}
// #endregion
fun pointsOf(version: Int) = version * 10

// #region property
/** 지켜야 할 성질: 1번부터 n번까지 다 왔으면, 순서와 중복이 어떻든 합은 같아요. */
fun holds(wallet: (List<Int>) -> Int, deliveries: List<Int>): Boolean =
    wallet(deliveries) == (1..(deliveries.maxOrNull() ?: 0)).sumOf(::pointsOf)

/** 무작위 입력: 번호를 섞고, 몇 개는 한 번 더 넣어요. */
fun random(r: Random): List<Int> {
    val all = (1..r.nextInt(1, 9)).toList()
    return (all + all.filter { r.nextBoolean() }).shuffled(r)
}

/** 배달이나 번호를 하나 없애도 틀리면, 그쪽이 더 작은 반례예요. */
fun shrink(wallet: (List<Int>) -> Int, bad: List<Int>): List<Int> {
    val oneLess = bad.indices.map { i -> bad.filterIndexed { j, _ -> j != i } }
    val noNumber = bad.distinct().map { gone ->
        bad.filter { it != gone }.map { if (it > gone) it - 1 else it }
    }
    val next = (oneLess + noNumber)
        .firstOrNull { complete(it) && !holds(wallet, it) }
    return if (next == null) bad else shrink(wallet, next)
}
// #endregion
/** 빠진 번호가 없는 입력만 시험해요. 빠졌으면 합이 다른 것이 당연하니까요. */
fun complete(d: List<Int>) = d.isNotEmpty() && d.toSet() == (1..d.max()).toSet()

fun main() {
    for ((name, wallet) in listOf("이어지는 번호만 더하기" to ::careful, "더 새 번호만 남기기" to ::latestOnly)) {
        val r = Random(2026)
        var tried = 0; var bad: List<Int>? = null
        while (tried < 10_000 && bad == null) { tried++; val d = random(r); if (!holds(wallet, d)) bad = d }
        println("$name: " + if (bad == null) "무작위 ${"%,d".format(tried)}가지 모두 통과" else "${tried}번째 입력에서 실패. 처음 찾은 것 $bad, 줄인 것 ${shrink(wallet, bad)}")
        check((bad == null) == (name.startsWith("이어"))) { name }
    }
}
