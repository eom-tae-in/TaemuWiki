---
id: "40-07"
title: JVM 메모리와 GC
part: "[[40-00_Kotlin_JVM과_자바_상호운용_지도]]"
type: concept
level: 3
scope: implementation
platforms: [jvm]
stability: stable
prereq:
  - "[[02-03_객체_수명과_가비지_컬렉션]]"
  - "[[40-01_JVM_기초]]"
related:
  - "[[40-08_JVM_성능_분석과_벤치마크]]"
  - "[[17-01_람다의_런타임_비용]]"
  - "[[18-10_시퀀스와_컬렉션_선택_기준]]"
aliases: [JVM 힙, G1, ZGC, 세대별 GC, generational GC, 메타스페이스, metaspace, 할당량, Xmx]
examples:
  - _examples/java-interop/src/main/kotlin/interop/jvm/Allocations.kt
  - _examples/java-interop/src/main/kotlin/interop/jvm/Garbage.kt
  - _examples/java-interop/src/test/kotlin/interop/JvmDepthTest.kt
viz: [found-gc-reachability]
sources:
  - java-docs:gc-generations
  - java-docs:gc-collectors
  - java-docs:gc-ergonomics
  - openjdk:jep-474
  - openjdk:jep-523
  - openjdk:jep-534
  - java-spec:runtime-data-areas
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/jvm]
---

# 40-07. JVM 메모리와 GC — 대부분의 객체는 금방 버려져요

> **한 줄 요약**: JVM은 새 객체를 작은 방에 모아 두고 그 방만 자주 치우니, 잠깐 쓰고 버리는 객체는 싸고 **오래 쥐고 있는 객체**가 비싸요.

![[40-07_generations.svg]]

- 청소의 값은 버린 것이 아니라 **살아남은 것**의 양이 정해요.
- GC 기록에서는 **청소한 뒤의 숫자**를 봐요. 그 숫자가 계속 오르면 누군가 쥐고 있어요.
- GC를 고르기 전에, 쓸데없이 만드는 객체부터 줄여요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[02-03_객체_수명과_가비지_컬렉션|객체 수명과 가비지 컬렉션]]에서 "닿을 수 없는 객체를 치운다"는 원리를 봤어요.
> **이 노트**는 JVM이 그 일을 어떻게 빠르게 해내는지, 코틀린 코드의 어디에서 객체가 생기는지 봐요.
> **다음**은 느린 곳을 찾아내는 [[40-08_JVM_성능_분석과_벤치마크|성능 분석과 벤치마크]]예요.
>
> 이 노트의 목표
> 1. 힙이 나뉘어 있는 까닭을 말할 수 있어요.
> 2. GC 기록을 읽고 누수인지 아닌지 가를 수 있어요.
> 3. 코틀린 코드에서 객체가 많이 생기는 자리를 찾을 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 3

## 1. 왜 필요할까

서버의 메모리가 하루 종일 톱니 모양으로 오르내려요. 어떤 사람은 "정상이에요"라고 하고, 어떤 사람은 "새고 있어요"라고 해요. 누가 맞을까요?

또 이런 말도 들어요. "객체를 많이 만들면 느려요. `map`을 쓰지 말고 반복문으로 고치세요." 정말 고쳐야 할까요? JVM이 메모리를 치우는 방법을 알면 숫자를 보고 답할 수 있어요.

## 2. 직관

식당의 쟁반 정리대를 떠올려요.

1. 손님이 쓴 컵은 가까운 **작은 정리대**에 쌓여요.
2. 정리대가 차면 직원은 아직 쓰는 컵만 옆으로 옮기고, 나머지는 한꺼번에 쓸어 버려요.
3. 몇 번을 치워도 계속 쓰는 컵은 안쪽 **찬장**으로 옮겨요. 찬장은 가끔만 정리해요.

버릴 컵이 천 개든 만 개든 쓸어 버리는 일은 비슷해요. 시간은 **옮길 컵**의 수가 정해요.

> [!tip] 🧩 비유가 깨지는 지점
> 직원은 컵을 보고 "다 마셨네" 하고 알아채요. GC는 그런 판단을 못 해요. 누가 그 객체를 가리키고 있는지만 봐요. 다 쓴 객체라도 목록에 들어 있으면 치우지 않아요.

## 3. 정확한 정의

JVM이 쓰는 메모리는 힙만이 아니에요.

![[40-07_areas.svg]]

| 말 | 뜻 |
|---|---|
| **할당** | 힙에 새 객체의 자리를 마련하는 일 |
| **젊은 세대** | 새 객체가 놓이는 구역. Eden과 대기실(survivor) 둘로 나뉘어요 |
| **늙은 세대** | 여러 번 살아남은 객체가 옮겨 가는 구역 |
| **멈춤(pause)** | 청소를 위해 프로그램의 스레드가 다 함께 서는 시간 |
| **처리량** | 전체 시간에서 GC가 아닌 일에 쓴 비율 |

> [!info] 🖥️ 플랫폼: JVM — [HotSpot GC 안내서](https://docs.oracle.com/en/java/javase/21/gctuning/garbage-collector-implementation1.html)
> 세대를 나누는 까닭은 "대부분의 객체는 잠깐만 산다"는 관찰이에요. 젊은 세대가 차면 그곳만 치우는데, 그 비용은 살아 있는 객체의 수에 비례해요. 죽은 객체로 가득한 젊은 세대는 아주 빨리 치워져요.

## 4. 가장 작은 예제

**코드: 10KB짜리 배열을 만들어서, 하나는 버리고 하나는 다 쥐어요.**

```kotlin title="Garbage.kt" snippet="_examples/java-interop/src/main/kotlin/interop/jvm/Garbage.kt#garbage"
fun useAndForget(times: Int): Int {
    var bytes = 0
    repeat(times) { bytes += ByteArray(10_000).size }
    return bytes
}

fun keepAll(times: Int): Int {
    val kept = mutableListOf<ByteArray>()
    repeat(times) { kept += ByteArray(10_000) }
    return kept.size
}
```

둘 다 2만 번이면 200MB를 만들어요. 힙은 64MB만 주고, GC가 한 일을 적게 했어요.

```bash
java -Xmx64m -Xlog:gc -cp … interop.jvm.GarbageKt
```

**결과: `useAndForget`은 끝까지 잘 돌아요.**

```text fragment
Pause Young (Normal) (G1 Evacuation Pause) 38M->1M(64M) 0.4ms
Pause Young (Normal) (G1 Evacuation Pause) 38M->1M(64M) 0.4ms
```

**결과: `keepAll`은 버티다가 멈춰요.**

```text fragment
25M->21M … 33M->33M … 41M->41M
Pause Full … 63M->61M(64M)
java.lang.OutOfMemoryError: Java heap space
```

![[40-07_gc-log.svg]]

만든 양은 똑같아요. 다른 것은 **쥐고 있느냐**뿐이에요.

## 5. 실행 과정 따라가기

기록 한 줄에 숫자가 넷 있어요.

![[40-07_log-line.svg]]

1절의 톱니 그래프로 돌아가요. 톱니의 **아래쪽 끝**이 `1M` 자리예요. 아래쪽 끝이 평평하면 정상이고, 끝이 계단처럼 오르면 새고 있는 거예요.

누가 쥐고 있어서 남는지는 "루트에서 닿는가"로 정해져요.

> [!viz] V33 · GC 도달 가능성과 메모리 누수
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/found-gc-reachability/)
> **학습 목표**: 가비지 컬렉션은 루트(실행 중인 함수의 지역 변수, 전역 변수 등)에서 참조를 따라 닿는 객체만 남기고 나머지를 정리하며, 서로만 가리키는 순환도 루트에서 닿지 않으면 정리되고, 반대로 쓰지 않는 객체라도 리스너 목록처럼 오래 사는 객체가 가리키면 남는다(누수)는 것을 설명할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 3개 · 12단계)
> > **① 표시하고 정리하기**
> > 1. 힙에 객체 여섯 개가 있어요. 루트는 실행 중인 함수의 지역 변수 user 하나이고, User를 가리켜요. Cart와 Item은 서로만 가리켜요. (Reachability.kt 25행)
> > 2. 표시 단계: 루트가 가리키는 User를 표시해요. (Reachability.kt 32행)
> > 3. 표시된 객체가 가리키는 Profile를 따라가 표시해요. (Reachability.kt 36행)
> > 4. 표시된 객체가 가리키는 Avatar를 따라가 표시해요. (Reachability.kt 36행)
> >     - 🔮 Avatar를 표시한 뒤, Cart와 Item도 표시될까요? → **루트에서 따라갈 길이 없어 표시되지 않아요**. 표시는 루트에서 출발해 참조를 따라갈 때만 일어나요. Cart와 Item은 서로를 가리키지만, 루트에서 그 둘로 가는 참조가 없어요.
> > 5. 정리 단계: 표시되지 않은 Cart, Item, OldReport가 정리 대상이에요. 서로를 가리키는 순환(Cart ↔ Item)이라도 루트에서 닿지 않으면 정리돼요. (Reachability.kt 43행)
> >
> > **② 순환과 참조 계산**
> > 1. 참조 계산 방식은 객체마다 "자기를 가리키는 참조 수"를 세요. 루트의 user도 하나로 세요. (Reachability.kt 51행)
> > 2. 수가 0인 OldReport를 정리해요. (Reachability.kt 58행)
> > 3. Cart와 Item은 서로가 서로를 가리켜 수가 1로 남아요. 루트에서 닿지 않는데도 이 방식만으로는 정리되지 않아요. (Reachability.kt 64행)
> >     - 🔮 참조 계산 방식에서 Cart와 Item은 정리될까요? → **서로를 가리켜 수가 0이 되지 않아 남아요**. 참조 계산은 "가리키는 참조가 0개"인 객체만 정리해요. 순환은 루트에서 닿지 않아도 서로의 수를 1로 유지해요. 그래서 참조 계산을 쓰는 시스템은 순환을 따로 처리해야 해요.
> >
> > **③ 리스너 때문에 남는 객체** — ③의 마지막 단계는 close()를 불렀을 때의 모습이에요(closingRemovesTheLink 테스트).
> > 1. forgetToClose가 Screen을 만들어요. 지역 변수 screen이 Screen을 가리켜요. (Reachability.kt 101행)
> > 2. open()이 람다를 bus에 등록해요. 람다는 lastEvent를 바꾸려고 Screen(this)을 캡처해요. 이제 bus → 람다 → Screen 길이 생겼어요. (Reachability.kt 88·102행)
> > 3. forgetToClose가 끝나고, 부른 쪽도 반환값을 버렸다고 해 봐요. Screen을 가리키는 변수는 없지만 bus → 람다 → Screen으로 여전히 도달할 수 있어요. (Reachability.kt 103행)
> >     - 🔮 화면을 가리키는 변수가 하나도 없어요. Screen은 정리될까요? → **bus에서 람다를 거쳐 도달할 수 있어 남아요**. GC는 "변수가 있는가"가 아니라 "루트에서 참조를 따라 닿는가"를 봐요. 오래 사는 bus가 람다를, 람다가 Screen을 가리켜요.
> > 4. close()로 구독을 끊으면 bus의 목록에서 람다가 빠져요. 이제 루트에서 람다와 Screen으로 가는 길이 없으므로 둘 다 정리 대상이에요. (Reachability.kt 92행)
> >
> > 객체와 참조만 남긴 그래프로 그린 개념 모델이에요. 표시·정리 순서는 Reachability.kt의 markReachable·garbage가 실제로 계산한 결과이고 ReachabilityTest가 확인해요. 실제 GC가 언제, 어떤 알고리즘으로 정리하는지는 플랫폼과 구현마다 달라요.

## 6. 내부에서는

코틀린 코드의 어디에서 객체가 생길까요?

![[40-07_bytes.svg]]

이 숫자는 JVM에게 물어본 거예요. JVM은 스레드마다 지금까지 할당한 바이트를 세고 있어요.

**코드: 일을 하기 전과 뒤의 할당량을 빼요.**

```kotlin title="Allocations.kt" snippet="_examples/java-interop/src/main/kotlin/interop/jvm/Allocations.kt#counter"
private val threads = ManagementFactory.getThreadMXBean() as ThreadMXBean

fun allocatedBytes(work: () -> Unit): Long {
    val before = threads.currentThreadAllocatedBytes
    work()
    return threads.currentThreadAllocatedBytes - before
}
```

### 숫자가 상자에 들어갈 때

**코드: 만 개의 숫자를 두 가지로 담아요.**

```kotlin title="Allocations.kt" snippet="_examples/java-interop/src/main/kotlin/interop/jvm/Allocations.kt#numbers"
fun boxedNumbers(count: Int): List<Int> = List(count) { it }

fun primitiveNumbers(count: Int): IntArray = IntArray(count) { it }
```

`List`에는 객체만 담을 수 있어서 `Int`마다 상자를 씌워요. 이것이 **박싱**이에요. `IntArray`는 숫자 4바이트를 그대로 늘어놓아요.

### 글을 이을 때

**코드: 낱말 천 개를 이어요.**

```kotlin title="Allocations.kt" snippet="_examples/java-interop/src/main/kotlin/interop/jvm/Allocations.kt#text"
fun joinByPlus(words: List<String>): String {
    var line = ""
    for (word in words) line += word
    return line
}

fun joinByBuilder(words: List<String>): String = buildString {
    for (word in words) append(word)
}
```

`+=`는 이을 때마다 지금까지의 글을 통째로 새로 복사해요. 낱말이 두 배가 되면 버리는 양은 네 배가 돼요.

### 중간 목록이 생길 때

**코드: 같은 계산을 세 가지로 적었어요.**

```kotlin title="Allocations.kt" snippet="_examples/java-interop/src/main/kotlin/interop/jvm/Allocations.kt#chain"
fun priceByList(prices: List<Int>): Int =
    prices.map { it * 9 / 10 }.filter { it >= 3_000 }.sum()

fun priceBySequence(prices: List<Int>): Int =
    prices.asSequence().map { it * 9 / 10 }.filter { it >= 3_000 }.sum()

fun priceByLoop(prices: List<Int>): Int {
    var total = 0
    for (price in prices) {
        val discounted = price * 9 / 10
        if (discounted >= 3_000) total += discounted
    }
    return total
}
```

**결과: 가격이 만 개일 때 한 번에 만든 양이에요.**

```text fragment
컬렉션 연산: 369,104바이트
시퀀스: 160,152바이트
반복문: 32바이트
```

![[40-07_middle-lists.svg]]

시퀀스는 중간 목록을 안 만들지만, 값이 단계를 넘어갈 때 상자에 들어가요. 반복문은 `Int`를 그대로 더해요.

### 람다가 바깥 값을 기억할 때

**코드: 이름을 기억하는 람다와 기억할 것이 없는 람다예요.**

```kotlin title="Allocations.kt" snippet="_examples/java-interop/src/main/kotlin/interop/jvm/Allocations.kt#lambda"
fun greetings(names: List<String>): List<() -> String> = names.map { name -> { "안녕 $name" } }

fun sameGreetings(names: List<String>): List<() -> String> = names.map { { "안녕" } }
```

천 개를 만들면 앞의 것은 20,072바이트, 뒤의 것은 4,072바이트예요. 뒤의 4,072는 목록의 몫이에요. 기억할 것이 없는 람다는 객체 하나를 다시 쓰니까요. 자세한 것은 [[12-10_람다와_클로저의_JVM_컴파일(심화)|람다의 JVM 컴파일]]에 있어요.

### 만들었는데 사라질 때

**코드: 걸음마다 `Spot`을 하나 만들고 버려요.**

```kotlin title="Allocations.kt" snippet="_examples/java-interop/src/main/kotlin/interop/jvm/Allocations.kt#vanish"
data class Spot(val x: Int, val y: Int)

fun distance(x: Int, y: Int): Int {
    val spot = Spot(x, y)
    return spot.x + spot.y
}

fun walk(steps: Int): Int {
    var total = 0
    for (step in 1..steps) total += distance(step, step)
    return total
}
```

![[40-07_vanish.svg]]

JIT이 "이 객체는 함수 밖으로 나가지 않네" 하고 알아챘어요. 그러면 힙에 만들지 않고 `x`와 `y`만 남겨요. 작은 객체를 겁내지 않아도 되는 까닭이에요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 · JDK 21 — 근거: `_examples/java-interop/src/main/kotlin/interop/jvm/Allocations.kt`
> 이 절의 숫자는 Apple M1, JDK 21에서 잰 거예요. JDK 27부터는 객체마다 붙는 머리말이 기본으로 짧아져서([JEP 534](https://openjdk.org/jeps/534)) 숫자가 작아질 수 있어요. 객체를 없애 주는 최적화도 약속이 아니에요.

## 7. 다른 개념과의 관계

- **[[18-10_시퀀스와_컬렉션_선택_기준|시퀀스와 컬렉션]]**: 중간 목록이 문제가 될 때의 선택 기준이에요.
- **[[17-01_람다의_런타임_비용|람다의 비용]]**: `inline`이 람다 객체를 없애는 까닭이에요.
- **[[13-11_value_class|value class]]**: 감싸면서도 상자를 만들지 않는 방법이에요.
- **[[04-02_동시성과_병렬성|동시성과 병렬성]]**: 코어를 늘려도 GC로 멈추는 시간은 다 함께 겪어요.

## 8. 실전 판단 기준과 대안

어떤 GC를 쓸지는 무엇이 급한지로 정해요.

| GC | 잘하는 것 | 켜는 법 |
|---|---|---|
| **Serial** | 작은 힙(약 100MB까지), 코어 하나 | `-XX:+UseSerialGC` |
| **Parallel** | 일의 총량. 멈춤이 1초쯤 돼도 괜찮을 때 | `-XX:+UseParallelGC` |
| **G1** | 균형. 많은 경우의 기본값 | `-XX:+UseG1GC` |
| **ZGC** | 1ms도 안 되는 멈춤. 대신 CPU를 더 써요 | `-XX:+UseZGC` |

공식 안내서의 첫 조언은 "먼저 JVM이 고르게 두세요"예요. 그래도 목표에 못 미치면 **힙 크기**를 먼저 바꿔 보고, 그다음에 GC를 바꿔요.

> [!info] 🖥️ 플랫폼: JVM — [JEP 474](https://openjdk.org/jeps/474), [JEP 523](https://openjdk.org/jeps/523)
> JDK 21의 ZGC는 `-XX:+ZGenerational`을 더해야 세대를 나눠요. JDK 23부터는 그것이 기본이에요. 또 JDK 26까지는 작은 컴퓨터(코어 하나, 또는 메모리 약 1.8GB 미만)에서 Serial을 골랐지만, JDK 27부터는 어디서나 G1이 기본이에요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`map`은 목록을 만드니 반복문으로 고쳐야 한다."** 만 개에 369KB예요. 4절처럼 금방 버려지는 객체라 값이 싸요. 재 보고 이곳이 느릴 때만 고쳐요.

**오해 2 — "`System.gc()`를 부르면 메모리가 정리된다."** 부탁일 뿐이고, 들어주면 전체를 치우느라 오래 멈춰요. 쥐고 있는 객체는 불러도 안 치워져요.

> [!warning] ⚠️ 함정: 컨테이너의 메모리와 `-Xmx`를 같게 두지 않아요
> 컨테이너에 512MB를 주고 `-Xmx512m`을 적으면, 힙이 다 차기도 전에 컨테이너가 강제로 꺼질 수 있어요. 스택, 메타스페이스, 코드 캐시도 자리가 필요해요. 이때는 `OutOfMemoryError`도 안 남아요. `-XX:MaxRAMPercentage=70`처럼 비율로 적고 나머지를 비워 둬요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 아무것도 정하지 않으면 힙의 최대 크기는 메모리의 1/4이에요. 서버 하나만 도는 컴퓨터라면 너무 작을 수 있어요.
- **안전성**: 캐시는 크기를 정해 둬요. 끝없이 쌓이는 `MutableMap`이 가장 흔한 누수예요.
- **유지보수**: 운영 서버에서는 `-Xlog:gc`를 켜 둬요. 값이 싸고, 문제가 난 뒤에는 지난 기록을 얻을 수 없어요.

## 11. 확인 문제

1. 기록이 `900M->200M`, `900M->205M`, `900M->198M`이에요. 새고 있나요?
2. 기록이 `900M->400M`, `900M->550M`, `900M->700M`이에요. 무엇을 의심할까요?
3. `val total = numbers.map { it.toLong() }.sum()`에서 `numbers`가 `List<Int>`예요. 새 객체가 생기는 자리를 말하고, 줄여 보세요.
4. 1초에 한 번씩 0.8초 멈추는 게임 서버가 있어요. 지금 Parallel GC를 써요. 무엇을 바꿔 볼까요?

> [!example]- 🧩 정답과 해설
> 1. 아니에요. 치운 뒤의 숫자가 200M 근처에서 평평해요. 700M은 쓰고 버린 것이에요.
> 2. 치운 뒤의 숫자가 계속 올라요. 끝없이 쌓이는 목록, 캐시, 떼지 않은 리스너를 찾아요.
> 3. `map`이 새 목록을 만들고, `Long`마다 상자가 생겨요. `numbers.sumOf { it.toLong() }`은 목록 없이 바로 더해요.
> 4. 멈춤이 짧은 G1이나 ZGC로 바꿔요. 그 전에 치운 뒤의 양을 봐서 힙이 너무 작은 것은 아닌지도 확인해요.

## 12. 핵심 정리

JVM은 힙을 세대로 나누고, 새 객체가 모인 곳만 자주 치워요. 비용은 살아남은 객체가 정하니, 잠깐 쓰는 객체는 싸고 오래 쥔 객체가 비싸요. GC 기록에서는 치운 뒤의 숫자를 봐요. 코틀린에서는 박싱, 중간 목록, 바깥 값을 기억하는 람다, 반복되는 문자열 `+`가 객체를 만들어요.

## 이 개념이 쓰이는 코틀린 노트

- [[40-08_JVM_성능_분석과_벤치마크]] — 느린 곳을 찾는 도구
- [[57-02_운영_환경_진단]] — 운영 중인 서버의 메모리 보기
