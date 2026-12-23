---
id: "29-08"
title: callbackFlow와 channelFlow
part: "[[29-00_Flow_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[29-04_Flow_컨텍스트와_flowOn]]"
  - "[[28-05_콜백을_중단_함수로_감싸기]]"
related:
  - "[[29-05_Flow_버퍼링과_배압]]"
  - "[[31-01_채널_기초]]"
  - "[[34-01_플랫폼별_코루틴_연동]]"
aliases: [callbackFlow, channelFlow, awaitClose, trySend, ProducerScope, 콜백을 Flow로 바꾸기]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/flow/ChannelFlows.kt
sources:
  - coroutines-api:callbackFlow
  - coroutines-api:channelFlow
  - coroutines-api:awaitClose
  - kotlin-docs:flow
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 29-08. callbackFlow와 channelFlow — 밖에서 오는 값을 흐름으로

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `flow { }`는 다른 코루틴에서의 `emit`을 막는다는 것과, 수집이 멈추면 위쪽도 정리된다는 것을 봤어요.
> **이 노트**는 그 규칙으로는 못 만드는 두 가지를 다뤄요. **콜백**이 부르는 값과, **여러 코루틴**이 함께 만드는 값이에요.
> **다음**은 이 파트를 모아 연습하는 [[29-99_Flow_복습|Flow 복습]]이에요.
>
> 이 노트의 목표
> 1. 리스너 방식의 API를 `callbackFlow`로 감쌀 수 있어요.
> 2. `awaitClose`가 왜 꼭 필요한지 설명할 수 있어요.
> 3. `flow`, `channelFlow`, `callbackFlow` 중에서 고를 수 있어요.
>
> 읽는 시간 약 14분 · 회독 레벨 2

## 1. 왜 필요할까

온도계, GPS, 웹소켓, 단추는 모두 이렇게 생겼어요. "바뀌면 불러 드릴게요. 듣기 싫으면 등록을 풀어 주세요." 값이 하나면 [[28-05_콜백을_중단_함수로_감싸기|suspendCancellableCoroutine]]으로 감쌌어요. 여러 번 오는 값은 어떻게 할까요?

콜백은 보통 함수라 중단 함수인 `emit`을 못 불러요. 게다가 어느 스레드에서 불릴지도 몰라요. `flow { }`로는 안 돼요.

## 2. 직관

**우편함**을 하나 놓아요. 배달부(콜백)는 아무 때나 와서 넣고 가요. 받는 사람(수집하는 쪽)은 자기 속도로 꺼내 읽어요. 이사 갈 때는 **배달을 끊어 달라고** 말해야 해요. 안 그러면 빈집에 편지가 계속 쌓여요.

## 3. 정확한 정의

| 빌더 | 값을 넣는 법 | 끝나는 때 |
|---|---|---|
| `flow { }` | `emit`. 같은 코루틴에서만 | 블록이 끝나면 |
| `channelFlow { }` | `send`. 안에서 띄운 여러 코루틴에서 | 블록과 **자식 코루틴**이 다 끝나면 |
| `callbackFlow { }` | `trySend`. 어느 스레드의 콜백에서든 | `close()`를 부르거나 수집이 취소되면 |

- **`trySend(값)`**: 기다리지 않고 넣어 봐요. 우편함이 차 있으면 넣지 못하고 실패를 돌려줘요.
- **`awaitClose { }`**: 흐름이 닫히거나 취소될 때까지 기다렸다가 블록을 실행해요. 등록을 푸는 자리예요.

> [!quote] 📜 명세 — [`callbackFlow` API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/callback-flow.html)
> 블록이 끝난 뒤에도 콜백이 값을 넣을 수 있도록, `awaitClose`로 흐름을 살려 두어야 해요. `awaitClose`는 수집하는 쪽이 취소하거나 콜백이 `close`를 불렀을 때 등록을 푸는 데 써요. `awaitClose`가 빠지면 콜백이 새는 것을 막으려고 `IllegalStateException`을 던져요.

> [!tip] 🧩 비유가 깨지는 지점
> 우편함이 차면 배달부가 다시 가져갔다가 내일 와요. `trySend`가 실패한 값은 **그냥 사라져요.** 돌려준 결과를 보지 않으면 잃었다는 것도 몰라요.

## 4. 가장 작은 예제

리스너를 받는 온도계예요. 우리가 고칠 수 없는 라이브러리라고 생각해요.

```kotlin title="ChannelFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/flow/ChannelFlows.kt#thermometer"
interface TemperatureListener {
    fun onChanged(degree: Int)

    fun onDisconnected(cause: Exception?)
}

class Thermometer {
    private val listeners = mutableListOf<TemperatureListener>()
    val listenerCount get() = listeners.size

    fun add(listener: TemperatureListener) { listeners += listener }

    fun remove(listener: TemperatureListener) { listeners -= listener }

    fun change(degree: Int) = listeners.toList().forEach { it.onChanged(degree) }

    fun disconnect(cause: Exception? = null) = listeners.toList().forEach { it.onDisconnected(cause) }
}
```

흐름으로 바꿔요.

```kotlin title="ChannelFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/flow/ChannelFlows.kt#readings"
fun Thermometer.readings(): Flow<Int> = callbackFlow {
    val listener = object : TemperatureListener {
        override fun onChanged(degree: Int) { trySend(degree) }

        override fun onDisconnected(cause: Exception?) { close(cause) }
    }
    add(listener)
    awaitClose { remove(listener) }
}
```

네 걸음이에요. 리스너를 만들고, 등록하고, 기다리고, 풀어요. 이제 `thermometer.readings().take(3)`이나 `.debounce(…)`를 쓸 수 있어요.

## 5. 실행 과정 따라가기

| 일어난 일 | 흐름 | 리스너 수 |
|---|---|---|
| `readings()`를 불러요 | 아무 일 없음 | 0 |
| `collect`를 시작해요 | 블록이 돌고 `awaitClose`에서 기다려요 | 1 |
| 온도가 바뀌어요 | `trySend` → 우편함 → `collect` | 1 |
| 수집하는 코루틴을 취소해요 | `awaitClose`의 블록이 실행돼요 | **0** |
| 또는 연결이 끊겨요(`close(cause)`) | 같은 정리 뒤 `collect`에서 `cause`가 나와요 | **0** |

`close()`를 까닭 없이 부르면 흐름이 정상으로 끝나요. 등록은 `readings()`를 부를 때가 아니라 **수집할 때** 일어나요. 두 곳에서 수집하면 리스너도 둘이에요.

## 6. 내부에서는

`callbackFlow`와 `channelFlow`의 우편함은 **채널**이에요. 기본 크기는 64칸이에요. 받는 쪽이 느려서 차면 `trySend`가 실패해요. 두 칸짜리로 줄이고 다섯 번을 연달아 바꿔 보면 이래요.

```kotlin fragment
thermometer.readings().buffer(2)   // 0, 1, 2, 3, 4를 연달아 보내면 [0, 1, 2]만 받아요
```

받는 쪽이 하나를 들고 있고 둘이 우편함에 있어요. 3과 4는 들어갈 자리가 없었어요. 온도처럼 최신 값이 중요하면 `.conflate()`로, 하나도 잃으면 안 되면 `.buffer(Channel.UNLIMITED)`로 정해요. 뒤의 것은 메모리를 걸고 하는 선택이에요.

`awaitClose`를 빼먹으면 어떻게 될까요?

```kotlin title="ChannelFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/flow/ChannelFlows.kt#forgot-close"
fun Thermometer.leakyReadings(): Flow<Int> = callbackFlow {
    add(object : TemperatureListener {
        override fun onChanged(degree: Int) { trySend(degree) }
        override fun onDisconnected(cause: Exception?) { close(cause) }
    })
}
```

블록이 등록만 하고 끝나 버려요. 라이브러리가 `IllegalStateException`으로 알려 주지만, 리스너는 이미 등록된 채로 남아요.

## 7. 다른 개념과의 관계

**`channelFlow`는 여러 코루틴이 함께 보낼 때** 써요. 가게마다 걸리는 시간이 다른 가격 비교예요.

```kotlin title="ChannelFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/flow/ChannelFlows.kt#together"
private suspend fun askShop(shop: String, millis: Int): String {
    delay(millis.milliseconds)
    return shop
}

fun oneByOne(shops: Map<String, Int>): Flow<String> = flow {
    for ((shop, millis) in shops) emit(askShop(shop, millis))
}

fun together(shops: Map<String, Int>): Flow<String> = channelFlow {
    for ((shop, millis) in shops) launch { send(askShop(shop, millis)) }
}
```

세 가게가 300ms, 100ms, 200ms 걸린다면 `oneByOne`은 600ms, `together`는 300ms예요. 그리고 `together`는 **빨리 답한 순서**로 나와요.

`flow { }` 안에서 `launch`로 같은 일을 하면 막혀요.

```kotlin title="ChannelFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/flow/ChannelFlows.kt#broken-launch"
fun brokenTogether(shops: Map<String, Int>): Flow<String> = flow {
    coroutineScope {
        for ((shop, millis) in shops) launch { emit(askShop(shop, millis)) }
    }
}
```

```text fragment
IllegalStateException: Flow invariant is violated:
		Emission from another coroutine is detected.
```

오류 메시지가 `channelFlow`를 쓰라고 안내해요. 여러 코루틴이 받는 쪽의 람다를 **동시에** 부르면 받는 쪽 코드가 경쟁 상태에 빠지거든요. 채널을 사이에 두면 받는 쪽은 여전히 하나씩 받아요.

- [[31-01_채널_기초]] — 우편함의 정체.
- [[34-01_플랫폼별_코루틴_연동]] — 플랫폼의 콜백 API들.

## 8. 실전 판단 기준과 대안

```text fragment
값이 어디에서 오나요?
├─ 내 코드가 차례로 만들어요            → flow { }
├─ 내가 띄운 여러 코루틴이 만들어요     → channelFlow { }
└─ 남이 부르는 콜백에서 와요
     ├─ 한 번만 와요                   → suspendCancellableCoroutine
     └─ 여러 번 와요                   → callbackFlow { }
```

- **여러 화면이 같은 센서를 본다면** 흐름마다 등록하지 말고 `shareIn`으로 하나를 나눠요([[30-04_stateIn과_shareIn|30-04]]).
- **라이브러리에 이미 `Flow` 버전이 있는지** 먼저 찾아요. 직접 감싼 것보다 정리와 스레드를 잘 다뤄 둔 경우가 많아요.

## 9. 흔한 오해와 실패 사례

- **"`trySend`는 실패하면 예외를 던진다."** 결과 값(`ChannelResult`)을 돌려줘요. 확인하거나, 실패하지 않을 버퍼를 골라요.
- **"`awaitClose` 뒤에 정리 코드를 쓰면 된다."** 취소되면 `awaitClose`는 예외로 끝나요. 뒤의 줄은 실행되지 않으니 **블록 안에** 써요.

> [!warning] ⚠️ 함정
> **등록과 `awaitClose` 사이에서 예외가 나는 코드.** `add(listener)` 다음 줄에서 초기 값을 읽다가 예외가 나면 `awaitClose`까지 못 가서 리스너가 남아요. 등록은 `awaitClose` 바로 앞에 두고, 실패할 수 있는 준비는 등록보다 **먼저** 해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 우편함을 거치니 `flow { }`보다 비싸요. 차례로 만들 수 있으면 `flow { }`를 써요.
- **안전성**: 취소는 아무 때나 와요. `awaitClose`의 블록이 콜백과 **동시에** 불릴 수도 있어서, 문서는 등록과 해제 함수가 스레드에 안전해야 한다고 적어요. 메인 스레드에서만 다룰 수 있는 API라면 `flowOn(Dispatchers.Main)`을 붙여 등록과 해제를 거기서 하게 해요.
- **유지보수**: 감싸는 함수를 확장 함수 하나로 모아 두면(`Thermometer.readings()`), 리스너를 직접 다루는 곳이 한 군데가 돼요.

## 11. 확인 문제

1. `readings()`를 두 화면이 따로 수집해요. `listenerCount`는?
2. 배터리 잔량을 콜백으로 받아요. 받는 쪽이 느리고, 최신 값만 있으면 돼요. 무엇을 붙이나요?
3. `channelFlow { launch { delay(100); send(1) } }`에는 `awaitClose`가 없는데 왜 1이 나오나요?

> [!example]- 🧩 정답과 해설
> 1. 2예요. 콜드 플로라 수집마다 블록이 실행되고 저마다 등록해요.
> 2. `.conflate()`예요. 채널이 한 칸짜리가 되고 새 값이 오면 옛 값을 버려요. `trySend`가 실패하지 않아요.
> 3. `channelFlow`는 자식 코루틴이 다 끝날 때까지 기다려요. 콜백은 자식 코루틴이 아니라서 `callbackFlow`에서는 `awaitClose`로 기다려야 해요.

## 12. 핵심 정리

콜백으로 여러 번 오는 값은 `callbackFlow`로 감싸요. 리스너를 등록하고, `trySend`로 넣고, `awaitClose { }`에서 등록을 풀어요. 이 블록이 취소와 종료를 모두 책임져요. 여러 코루틴이 함께 만드는 흐름은 `channelFlow`예요. 둘 다 사이에 채널이 있으니, 찼을 때 무엇을 잃을지 `buffer`나 `conflate`로 정해요. 차례로 만들 수 있으면 `flow { }`로 충분해요.

## 이 개념이 쓰이는 코틀린 노트

- [[30-04_stateIn과_shareIn]]
- [[34-01_플랫폼별_코루틴_연동]]
- [[34-02_리액티브_라이브러리_연동]]
