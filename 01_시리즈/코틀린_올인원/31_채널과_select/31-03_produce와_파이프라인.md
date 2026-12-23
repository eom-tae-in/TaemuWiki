---
id: "31-03"
title: produce와 파이프라인
part: "[[31-00_채널과_select_지도]]"
type: concept
level: 3
scope: language
platforms: [common]
stability: experimental
prereq:
  - "[[31-01_채널_기초]]"
  - "[[31-02_채널_용량과_오버플로_정책]]"
related:
  - "[[25-04_구조화된_동시성]]"
  - "[[29-03_Flow_연산자]]"
  - "[[18-09_시퀀스와_지연_평가]]"
aliases: [produce, 채널 파이프라인, fan-out, fan-in, 팬아웃, 팬인, consumeEach]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/channels/Pipelines.kt
sources:
  - kotlin-docs:channels
  - coroutines-api:produce
  - coroutines-api:consumeEach
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 31-03. produce와 파이프라인 — 끝나면 저절로 닫히는 채널

> **한 줄 요약**: `produce`는 값을 넣는 코루틴과 채널을 한 번에 만들고 코루틴이 끝나면 채널을 닫아 줘서, 여러 단계를 이어 붙이거나 일을 나눠 맡기기 쉬워요.

![[31-03_two-stage-line.svg]]

- `produce { send(…) }`는 `launch` + `Channel` + `close`를 한 덩어리로 묶은 것이에요.
- 채널 하나를 **여럿이 꺼내면** 일이 나뉘고, **여럿이 넣으면** 한 줄로 모여요.
- 끝까지 안 받을 때는 받는 쪽이 `cancel`해야 넣는 코루틴도 끝나요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 채널을 직접 만들고, 용량을 정하고, 직접 닫았어요.
> **이 노트**는 넣는 코루틴과 채널을 짝으로 만들어요. 그 짝을 이어 붙이고(파이프라인), 나눠 받고, 모아 보내요.
> **다음**은 채널 여러 개를 함께 기다리는 [[31-04_select_식|select 식]]이에요.
>
> 이 노트의 목표
> 1. `produce`가 대신해 주는 일 세 가지를 말할 수 있어요.
> 2. 여러 코루틴이 일을 나눠 맡게 할 수 있어요.
> 3. 넣는 쪽이 여럿일 때 채널을 한 번만, 제때 닫을 수 있어요.
>
> 읽는 시간 약 16분 · 회독 레벨 3

## 1. 왜 필요할까

지금까지는 `Channel()`을 만들고, `launch`에서 넣고, 끝에 `close()`를 불렀어요. 중간에 예외가 나면 `close()`까지 가지 못해요. 받는 쪽은 영원히 기다려요. `try`와 `finally`를 붙이면 되지만 넣는 곳마다 되풀이해야 해요.

`Flow`에서 `flow { }`가 해 준 것처럼, "값을 차례로 만드는 일"을 이름 붙은 함수로 돌려주고 싶어요.

## 2. 직관

공장의 **컨베이어 벨트**예요. 반죽하는 사람이 벨트에 올리면 다음 사람이 받아 굽고, 다시 벨트에 올려요. 사람마다 자기 앞의 벨트만 봐요. 오븐이 느리면 오븐 앞에 사람을 더 세워요. 반죽하는 사람이 퇴근하면 벨트도 멈추고, 차례로 모두 퇴근해요.

## 3. 정확한 정의

```kotlin fragment
fun <E> CoroutineScope.produce(context, capacity = 0, block: suspend ProducerScope<E>.() -> Unit): ReceiveChannel<E>
```

- 블록 안의 `this`는 코루틴 스코프이면서 `SendChannel`이에요. 그래서 바로 `send`를 불러요.
- 돌려받는 것은 `ReceiveChannel`이에요. 밖에서는 꺼낼 수만 있어요.

> [!quote] 📜 명세 — [`produce`](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.channels/produce.html)
> 코루틴이 끝나면 채널이 닫혀요. 돌려받은 채널을 취소하면 코루틴도 취소돼요. 코루틴이 예외로 끝나면 그 예외로 채널을 닫고, 구조화된 동시성에 따라 부모도 취소해요.

> [!warning] 🧪 실험적 · kotlinx.coroutines 1.11.0 — [`produce`](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.channels/produce.html)
> `produce`에는 `@ExperimentalCoroutinesApi`가 붙어 있어요. 부르는 쪽에 `@OptIn(ExperimentalCoroutinesApi::class)`이 필요해요. 공식 문서는 부모 안에서 취소와 오류를 다루는 동작이 바뀔 수 있다고 적어요. 채널, `for`, `consumeEach`에는 이 표시가 없어요.

> [!tip] 🧩 비유가 깨지는 지점
> 진짜 벨트에는 물건이 쌓여요. `produce`의 기본 용량은 0이라, 다음 사람이 받아야 하나를 더 만들어요.

## 4. 가장 작은 예제

**코드: 반죽을 만들고, 굽는 두 단계예요**

```kotlin title="Pipelines.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/Pipelines.kt#stages"
@OptIn(ExperimentalCoroutinesApi::class)
fun CoroutineScope.dough(count: Int): ReceiveChannel<String> = produce {
    for (number in 1..count) send("반죽$number")
}

@OptIn(ExperimentalCoroutinesApi::class)
fun CoroutineScope.baked(dough: ReceiveChannel<String>): ReceiveChannel<String> = produce {
    for (piece in dough) {
        delay(100.milliseconds)
        send("$piece→빵")
    }
}
```

단계 하나는 "채널을 받아 채널을 돌려주는 함수"예요. 그래서 함수를 부르듯이 이어 붙여요.

**코드: 이어 붙이고 포장까지 해요**

```kotlin title="Pipelines.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/Pipelines.kt#pipeline"
suspend fun pipeline(log: MutableList<String>) = coroutineScope {
    for (bread in baked(dough(3))) {
        log += "$bread 포장"
        delay(100.milliseconds)
    }
    log += "끝"
}
```

굽기 100ms와 포장 100ms를 셋씩 하면 600ms일 텐데, 기록의 `끝`은 400ms예요. 빵 1을 포장하는 동안 빵 2가 구워졌어요.

## 5. 실행 과정 따라가기

| 시각 | 반죽 | 굽기 | 포장 |
|---|---|---|---|
| 0ms | 반죽 1을 건네고, 반죽 2를 들고 기다림 | 빵 1을 굽기 시작 | 기다림 |
| 100ms | 반죽 2를 건넴 | 빵 1을 건네고 빵 2를 굽기 시작 | 빵 1 포장 |
| 200ms | 반죽 3을 건네고 끝. **채널이 닫힘** | 빵 2를 건네고 빵 3을 굽기 시작 | 빵 2 포장 |
| 300ms | | 빵 3을 건네고 `for`가 끝남. **채널이 닫힘** | 빵 3 포장 |
| 400ms | | | `for`가 끝남 |

닫힘이 앞 단계에서 뒤 단계로 차례로 전해졌어요. `close()`는 한 번도 쓰지 않았어요.

## 6. 내부에서는

![[31-03_fan-out-and-in.svg]]

### 나눠 받기: 느린 단계에 사람을 더 세워요

**코드: 오븐의 수만 바꿔요**

```kotlin title="Pipelines.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/Pipelines.kt#fan-out"
suspend fun fanOut(workers: Int, log: MutableList<String>) = coroutineScope {
    val orders = dough(6)
    repeat(workers) { index ->
        launch {
            for (piece in orders) {
                delay(100.milliseconds)
                log += "${index + 1}번 오븐 $piece"
            }
        }
    }
}
```

여섯 개를 굽는 데 오븐 하나면 600ms, 셋이면 200ms예요. 누가 무엇을 맡을지 미리 나누지 않았어요. **손이 빈 오븐이 다음 것을 가져가요.** 하나가 유난히 오래 걸려도 나머지가 계속 일해요.

### 모아 보내기: 모두 끝난 다음에 한 번 닫아요

**코드: 오븐과 튀김기가 같은 선반에 올려요**

```kotlin title="Pipelines.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/Pipelines.kt#fan-in"
suspend fun fanIn(log: MutableList<String>) = coroutineScope {
    val shelf = Channel<String>()
    launch {
        coroutineScope {
            launch { repeat(3) { delay(100.milliseconds); shelf.send("오븐 빵") } }
            launch { repeat(2) { delay(160.milliseconds); shelf.send("튀김 빵") } }
        }
        shelf.close()
    }
    for (bread in shelf) log += bread
}
```

안쪽 `coroutineScope`는 두 사람이 모두 끝나야 돌아와요. 그다음 줄의 `close()`는 딱 한 번, 가장 늦은 사람 다음에 불려요. 선반에는 100, 160, 200, 300, 320ms에 온 차례대로 섞여서 올라갔어요.

### 앞 단계의 실패는 부모에게 가요

**코드: 하나를 올린 뒤 오븐이 태워요**

```kotlin title="Pipelines.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/Pipelines.kt#oven-fails"
@OptIn(ExperimentalCoroutinesApi::class)
suspend fun ovenFails(log: MutableList<String>) {
    try {
        coroutineScope {
            val breads = produce { send(1); throw Burnt() }
            for (bread in breads) log += "빵 $bread"
        }
    } catch (e: Burnt) {
        log += "가게까지 전해짐: ${e.message}"
    }
}
```

결과는 `가게까지 전해짐: 태웠어요` **한 줄뿐**이에요. 1을 올렸는데 `빵 1`은 없어요. 받는 쪽이 1을 건네받고 이어서 실행되기 전에 `coroutineScope`가 취소됐어요. 취소된 코루틴의 `receive`는 값을 받았더라도 예외를 던져요. 그 1은 사라졌어요.

## 7. 다른 개념과의 관계

- [[29-03_Flow_연산자]]: 단계를 이어 붙이는 일은 대부분 `map`, `filter`로 더 짧게 써요. 굽기와 포장을 겹치게 하려면 `buffer`를 붙여요.
- [[29-08_callbackFlow와_channelFlow]]: `channelFlow`는 `produce`와 비슷하지만 콜드예요. 수집할 때마다 새로 시작해요.
- [[18-09_시퀀스와_지연_평가]]: 이어 붙이는 모양은 시퀀스와 같아요. 시퀀스는 한 코루틴 안에서 번갈아 돌고, 파이프라인은 단계마다 코루틴이 있어요.
- [[32-03_Mutex와_Semaphore]]: 동시에 하는 일의 수만 제한하면 되면 `Semaphore`가 더 간단해요.

## 8. 실전 판단 기준과 대안

| 하고 싶은 일 | 고를 것 |
|---|---|
| 값을 차례로 바꾸기 | `Flow`의 연산자 |
| 목록을 동시에 몇 개씩 처리하고 결과를 모으기 | `flatMapMerge(동시 개수)`, 또는 `async`와 `Semaphore` |
| 오래 사는 일꾼 여럿이 계속 들어오는 일을 나눠 맡기 | 채널 하나와 `for`를 도는 `launch` 여럿 |
| 여러 곳에서 오는 것을 하나로 모으기 | `merge`. 채널이 이미 있으면 모아 보내기 |

`produce`가 실험적이라 부담스러우면 `Channel()`과 `launch`로 써도 돼요. 그때는 `close()`를 `finally`에 둬요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 나눠 받을 때 `consumeEach` 쓰기
> `consumeEach`는 끝날 때 채널을 **취소**해요. 예외로 끝나도 마찬가지예요. 받는 사람이 여럿인데 하나가 실패하면 나머지의 일감까지 사라져요.

![[31-03_for-or-consume-each.svg]]

**코드: 첫 주문을 태운 다음 남은 주문을 세요**

```kotlin title="Pipelines.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/Pipelines.kt#consume-each-trap"
class Burnt : Exception("태웠어요")

suspend fun burnTheFirst(useConsumeEach: Boolean): List<Int> {
    val orders = Channel<Int>(capacity = 4)
    for (number in 1..4) orders.send(number)
    orders.close()
    try {
        if (useConsumeEach) orders.consumeEach { throw Burnt() } else for (order in orders) throw Burnt()
    } catch (e: Burnt) {
        // 이 사람은 그만두고, 남은 주문은 다른 사람이 맡아요
    }
    return orders.toList()
}
```

`for`로 꺼내면 `[2, 3, 4]`, `consumeEach`로 꺼내면 `[]`가 남아요. 받는 사람이 하나뿐이면 거꾸로 `consumeEach`가 안전해요. 중간에 그만둬도 넣는 쪽을 멈춰 주니까요.

### 끝없이 만드는 쪽을 두고 떠나기

**코드: 두 개만 받고 취소해요**

```kotlin title="Pipelines.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/Pipelines.kt#stop-early"
suspend fun stopEarly(log: MutableList<String>) = coroutineScope {
    val endless = endlessDough(log)
    log += endless.receive()
    log += endless.receive()
    endless.cancel()
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun CoroutineScope.endlessDough(log: MutableList<String>) = produce {
    try {
        var number = 1
        while (true) send("반죽${number++}")
    } finally {
        log += "반죽하는 사람 퇴근"
    }
}
```

`endless.cancel()`을 지우면 `stopEarly`가 끝나지 않아요. 반죽하는 코루틴은 자식이고, 셋째 `send`에서 받을 사람을 기다려요. 부모는 자식이 끝나야 끝나요.

### 그 밖의 오해

- **"단계를 나누면 언제나 빨라진다"**: 채널을 거치는 값에도 비용이 들어요. 단계의 일이 아주 짧으면 오히려 느려져요. 기다림이 있거나 계산이 무거운 단계만 나눠요.
- **"나눠 받으면 차례가 지켜진다"**: 꺼내는 차례는 지켜지지만 **끝나는** 차례는 달라져요. 차례가 필요하면 번호를 함께 보내고 나중에 맞춰요.

## 10. 주의점 — 성능·안전성·유지보수

- **스코프의 확장 함수로**: `CoroutineScope`의 확장 함수로 두면 누가 이 코루틴의 부모인지 보여요. `suspend` 함수 안에서 `GlobalScope.produce`를 부르면 버려진 채 계속 돌아요.
- **`Job`을 넘기지 않기**: `produce(Job()) { … }`는 부모와의 관계를 끊어요. 취소도 실패도 전해지지 않아요.
- **일꾼의 수는 병목이 정해요**: 서버가 동시에 다섯 개만 받는다면 일꾼도 다섯이면 돼요.

## 11. 확인 문제

1. `produce` 블록이 끝난 뒤에도 받을 수 있는 원소가 있을 수 있나요?
2. 오븐 셋이 나눠 받는 중에 하나가 예외로 죽었어요. `for`를 썼다면 채널은 어떻게 되나요? 나머지 둘은요?
3. 넣는 코루틴이 둘인데 저마다 끝에 `close()`를 불러요. 무엇이 잘못되나요?

> [!example]- 🧩 정답과 해설
> 1. 있어요. 용량이 있으면 버퍼에 남은 것이 있을 수 있어요. 닫힌 채널에서도 남은 것은 꺼낼 수 있어요.
> 2. 채널은 그대로예요. 다만 셋이 같은 `coroutineScope`의 `launch`라면 예외가 부모로 가서 나머지도 취소돼요. 하나의 실패를 가두려면 `supervisorScope`를 쓰거나 원소마다 `try`로 감싸요.
> 3. 먼저 끝난 쪽이 닫아서, 늦은 쪽의 `send`가 `ClosedSendChannelException`을 던져요. 둘을 `coroutineScope`로 묶고 그 뒤에서 한 번 닫아요.

## 12. 핵심 정리

`produce`는 넣는 코루틴과 채널을 짝으로 만들고, 코루틴이 끝나거나 실패하면 채널을 닫아요. 단계마다 코루틴을 두고 채널로 이으면 기다리는 시간이 겹쳐요. 하나의 채널을 여럿이 `for`로 꺼내면 손이 빈 쪽이 다음 일을 가져가요. 넣는 쪽이 여럿이면 모두 끝난 다음 한 번 닫고, 다 받지 않을 때는 받는 쪽이 `cancel`해요.

## 이 개념이 쓰이는 코틀린 노트

- [[31-05_채널과_Flow_선택_기준]]
- [[31-99_채널과_select_복습]]
- [[34-04_코루틴_안티패턴]]
