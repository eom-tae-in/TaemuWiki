// 정답: 클로저 (해설: 해설_12_클로저)
package exercise.closures

fun makeAccumulator(start: Int): (Int) -> Int {
    var total = start                 // 호출마다 새로 생기는 변수 — 누적기마다 따로
    return { amount ->
        total += amount
        total
    }
}

fun makeIdGenerator(prefix: String): () -> String {
    var next = 0
    return { "$prefix-${++next}" }
}

fun <T, R> memoize(f: (T) -> R): (T) -> R {
    val cache = mutableMapOf<T, R>()  // val이지만 가리키는 맵의 내용은 바뀔 수 있다
    return { arg ->
        if (arg in cache) cache.getValue(arg)        // 저장된 값이 null이어도 그대로 돌려준다
        else f(arg).also { cache[arg] = it }
    }
}

fun makeButtons(labels: List<String>): List<() -> String> =
    labels.mapIndexed { index, label -> { "$label (${index + 1}번째)" } }   // 람다마다 자기 index·label을 캡처
