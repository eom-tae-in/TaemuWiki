---
id: "31-04"
title: select 식
part: "[[31-00_채널과_select_지도]]"
type: concept
level: 3
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[31-01_채널_기초]]"
  - "[[25-05_중단_함수_조합]]"
related:
  - "[[27-03_타임아웃과_자원_정리]]"
  - "[[31-03_produce와_파이프라인]]"
aliases: [select 식, selectUnbiased, onReceive, onAwait, onTimeout, onReceiveCatching]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/channels/Selecting.kt
viz: [conc-select]
sources:
  - kotlin-docs:select-expression
  - coroutines-api:select
  - coroutines-api:selectUnbiased
  - coroutines-api:onTimeout
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 31-04. select 식 — 여럿을 함께 기다리다 먼저 된 하나를 골라요

> **한 줄 요약**: `select`는 여러 중단 함수를 함께 기다리다가 가장 먼저 된 것 **하나만** 고르고, 고른 절의 결과를 돌려줘요.

![[31-04_first-one-wins.svg]]

- 절마다 "무엇을 기다릴지"와 "됐을 때 할 일"을 적어요. 고르는 것은 딱 하나예요.
- 동시에 준비돼 있으면 **먼저 적은 절**이 이겨요. 온 차례가 아니에요.
- 고르지 않은 쪽의 일은 계속 돌아요. 필요 없으면 직접 취소해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 채널 하나에 넣고, 하나에서 꺼냈어요.
> **이 노트**는 채널 여러 개나 `Deferred` 여러 개를 함께 기다려요. "이것 아니면 저것, 먼저 오는 쪽"을 써요.
> **다음**은 지금까지의 도구를 언제 쓸지 정하는 [[31-05_채널과_Flow_선택_기준|채널과 Flow 선택 기준]]이에요.
>
> 이 노트의 목표
> 1. 여러 채널에서 먼저 온 값을 받는 코드를 쓸 수 있어요.
> 2. 먼저 적은 절이 이기는 규칙 때문에 생기는 굶주림을 찾을 수 있어요.
> 3. 닫힌 채널이 섞인 `select`를 안전하게 쓸 수 있어요.
>
> 읽는 시간 약 16분 · 회독 레벨 3

## 1. 왜 필요할까

안내 데스크에 전화 줄과 방문 줄이 있고 직원은 한 명이에요. `phone.receive()`를 부르면 전화가 올 때까지 멈춰요. 그사이에 온 방문 손님은 못 받아요. 순서를 바꿔도 마찬가지예요.

줄마다 코루틴을 하나씩 두면 두 손님을 **동시에** 응대하게 돼요. 직원은 한 명인데요. 필요한 것은 "둘 중 먼저 오는 하나"예요.

## 2. 직관

횟집의 **진동벨 여러 개**예요. 벨을 모두 테이블에 올려 두고 기다리다가, 먼저 울린 벨의 음식을 가지러 가요. 한 번에 하나만 가져와요. 나머지 벨은 그대로 두고, 돌아와서 다시 기다려요.

## 3. 정확한 정의

```kotlin fragment
val result = select { a.onReceive { "a: $it" }; b.onReceive { "b: $it" } }
```

| 기다리는 것 | 혼자 기다릴 때 | `select`의 절 |
|---|---|---|
| 채널에서 받기 | `receive()` | `onReceive` |
| 닫힘까지 결과로 받기 | `receiveCatching()` | `onReceiveCatching` |
| 채널에 넣기 | `send(값)` | `onSend(값)` |
| 결과 하나 | `await()` | `onAwait` |
| 끝나기만 기다리기 | `join()` | `onJoin` |
| 시간 | `delay(시간)` | `onTimeout(시간)` |

> [!quote] 📜 명세 — [`select`](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.selects/select.html)
> 많아야 절 하나가 원자적으로 선택되고, 그 블록의 결과가 `select`의 결과가 돼요. 어느 절이 실패하면 `select`가 그 예외를 던지고, 아무 절도 선택되지 않아요. 여러 절을 동시에 고를 수 있으면 첫째 절이 우선이에요. 치우치지 않게 고르려면 `selectUnbiased`를 써요.

> [!warning] 🧪 실험적 · kotlinx.coroutines 1.11.0 — [`onTimeout`](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.selects/on-timeout.html)
> `onTimeout`에는 `@ExperimentalCoroutinesApi`가 붙어 있어 `@OptIn`이 필요해요. `select`와 나머지 절에는 이 표시가 없어요. 다만 [공식 가이드](https://kotlinlang.org/docs/select-expression.html)는 아직 `select` 전체를 실험적 기능으로 소개하고, 바뀔 수 있다고 적어요.

> [!tip] 🧩 비유가 깨지는 지점
> 진동벨 두 개가 같은 순간에 울리면 아무거나 집어요. `select`는 언제나 **코드에서 위에 적은 것**부터 집어요.

## 4. 가장 작은 예제

**코드: 직원 한 명이 두 줄을 함께 봐요**

```kotlin title="Selecting.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/Selecting.kt#desk"
suspend fun desk(phone: ReceiveChannel<String>, visit: ReceiveChannel<String>, log: MutableList<String>) {
    repeat(5) {
        val guest = select {
            phone.onReceive { "전화 $it" }
            visit.onReceive { "방문 $it" }
        }
        log += "응대: $guest"
        delay(200.milliseconds)
    }
}
```

`select`는 식이에요. 고른 절의 블록이 돌려준 글자가 `guest`에 담겨요. `onReceive`의 `it`은 이미 채널에서 꺼낸 값이에요. 고르지 않은 줄에서는 아무것도 꺼내지 않았어요.

## 5. 실행 과정 따라가기

첫 시나리오에서는 300ms와 500ms에 누가 먼저인지 봐요. 둘째와 셋째는 서버 둘에 함께 묻는 코드예요.

> [!viz] V38 · 먼저 된 하나 고르기 (select)
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/conc-select/)
> **학습 목표**: 전화 줄과 방문 줄을 함께 기다릴 때 누가 먼저 응대받는지, 두 서버 중 누구의 답이 골라지는지, 아무도 답하지 않으면 언제 포기하는지 예측할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 3개 · 13단계)
> > **① 두 줄, 직원 한 명** — 한 사람을 응대하는 데 200ms가 걸려요. 끝날 때마다 select로 다음 손님을 골라요.
> > 1. 아무도 없어서 select가 기다리다가, 민지의 전화가 오자 바로 골랐어요. (Selecting.kt 41·25행)
> > 2. 직원이 바쁜 사이에 준호가 찾아왔어요. (Selecting.kt 41행)
> > 3. 서연의 전화도 왔어요. 준호보다 늦었어요. (Selecting.kt 41행)
> > 4. 둘 다 준비돼 있으면 먼저 적은 절이 이겨요. 늦게 온 서연이 먼저예요. (Selecting.kt 25행)
> >     - 🔮 준호(방문)가 서연(전화)보다 먼저 왔어요. 직원은 누구를 고를까요? → **전화인 서연**. select는 온 시각을 모르고, 적힌 차례로 살펴요. 고르는 것은 하나뿐이에요.
> > 5. 방문 줄에 지우가 섰어요. (Selecting.kt 41행)
> > 6. 또 전화예요. (Selecting.kt 41행)
> > 7. 준호는 300ms째 기다리는데 또 전화가 먼저예요. 전화가 끊이지 않으면 방문 손님은 계속 밀려요. (Selecting.kt 25행)
> >     - 🔮 500ms에 직원이 고를 사람은? → **방금 전화한 하준**. 이번에도 첫째 절이 준비돼 있어요.
> > 8. 전화가 비고서야 준호 차례예요. 200ms에 와서 700ms에 응대받았어요. (Selecting.kt 25행)
> > 9. 같은 줄 안에서는 온 차례대로예요. (Selecting.kt 25행)
> >
> > **② 먼저 온 답 쓰기** — 서울은 200ms, 부산은 120ms가 걸려요. 300ms까지 기다려요.
> > 1. 두 서버에 함께 묻고, 세 절을 걸어 두고 기다려요. 서울의 답, 부산의 답, 300ms예요. (Selecting.kt 63행)
> > 2. 부산이 먼저 답해서 골랐어요. 서울은 아직 일하는 중이라 cancel로 직접 멈춰야 해요. (Selecting.kt 65·56·57행)
> >     - 🔮 부산이 골라졌어요. 서울에 물어본 일은? → **내가 취소할 때까지 계속한다**. select는 기다림만 거둬요. async로 시작한 일은 내 책임이에요.
> >
> > **③ 둘 다 늦으면** — 이번에는 서울 500ms, 부산 400ms예요.
> > 1. 똑같이 묻고 기다려요. (Selecting.kt 63행)
> > 2. 아무도 답하지 않아 onTimeout이 골라졌어요. 예외가 아니라 값을 돌려줘요. (Selecting.kt 56·54행)
> >     - 🔮 300ms가 됐어요. firstAnswer는? → **"답 없음"을 고른다**. onTimeout도 절 하나예요. 먼저 된 것이 시간이었어요.
> >
> > 가상 시각 위에서 실제로 실행한 기록이에요. 시각, 순서, 줄 번호는 기록 그대로이고, 줄에 서 있는 사람은 기록에서 왔지만 아직 응대받지 않은 사람을 세어 그렸어요.

## 6. 내부에서는

### 걸어 두고, 하나가 오면 나머지는 거둬요

`select`는 두 번에 나눠 움직여요.

1. 적힌 차례로 살펴보며 **지금 당장** 되는 절이 있는지 봐요. 있으면 그 자리에서 골라요.
2. 하나도 없으면 절마다 "나 기다려요"를 걸어 두고 중단해요. 가장 먼저 된 절이 깨우고, 나머지에 걸어 둔 것은 거둬요.

첫 단계 때문에 위에 적은 절이 우선이에요. 둘째 단계에서는 정말로 먼저 온 쪽이 이겨요.

### 먼저 온 답을 쓰고 나머지는 취소해요

**코드: 두 서버에 묻고 300ms까지만 기다려요**

```kotlin title="Selecting.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/Selecting.kt#first-answer"
@OptIn(ExperimentalCoroutinesApi::class)
suspend fun firstAnswer(seoul: Int, busan: Int, log: MutableList<String>) = coroutineScope {
    val servers = listOf(async { ask("서울", seoul, log) }, async { ask("부산", busan, log) })
    val answer = select {
        for (server in servers) server.onAwait { it }
        onTimeout(300.milliseconds) { "답 없음" }
    }
    log += "고름: $answer"
    servers.forEach { it.cancel() }
}
```

절은 `for`로도 걸 수 있어요. `select`의 블록은 절을 등록하는 보통 코드예요.

`servers.forEach { it.cancel() }`이 없으면 어떻게 될까요? 답은 120ms에 골랐지만 `coroutineScope`는 서울이 답하는 200ms까지 끝나지 못해요. `select`는 **기다림만** 거두고, 시작한 일은 그대로 둬요.

### 보낼 곳도 고를 수 있어요

**코드: 우리 주방이 바쁘면 옆 가게로 보내요**

```kotlin title="Selecting.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/Selecting.kt#send-to-free"
suspend fun sendToFree(log: MutableList<String>) = coroutineScope {
    val kitchen = Channel<Int>()
    val nextDoor = Channel<Int>()
    launch { for (order in kitchen) { log += "우리 주방 $order"; delay(250.milliseconds) } }
    launch { for (order in nextDoor) log += "옆 가게 $order" }
    for (order in 1..5) {
        delay(100.milliseconds)
        select {
            kitchen.onSend(order) { }
            nextDoor.onSend(order) { }
        }
    }
    kitchen.close()
    nextDoor.close()
}
```

기록은 `우리 주방 1`, `옆 가게 2`, `옆 가게 3`, `우리 주방 4`, `옆 가게 5`예요. 여기서는 치우침이 **도움**이 돼요. 우리 주방이 비어 있으면 꼭 우리 주방으로 가요.

## 7. 다른 개념과의 관계

- [[27-03_타임아웃과_자원_정리]]: 하나만 기다리다 포기하는 일은 `withTimeoutOrNull`이 더 간단해요.
- [[29-03_Flow_연산자]]: 여러 흐름을 온 차례대로 합치기만 하면 `merge`를 써요.
- [[25-05_중단_함수_조합]]: `awaitAll`은 모두를, `select`는 먼저 된 하나를 기다려요.

## 8. 실전 판단 기준과 대안

| 하고 싶은 일 | 고를 것 |
|---|---|
| 여러 흐름에서 오는 것을 모두 처리 | `merge` |
| 시간 제한 하나 | `withTimeoutOrNull` |
| 급한 일과 보통 일을 한 코루틴이 처리 | `select`. 급한 쪽을 위에 |
| 같은 요청을 여러 곳에 보내 먼저 온 답 쓰기 | `select`와 `onAwait`. 나머지는 취소 |
| 채널 받기와 다른 일의 끝을 함께 기다리기 | `select`와 `onReceive`, `onJoin` |

`select`가 필요한 곳은 많지 않아요. 여러 **종류**의 기다림을 한 코루틴이 다뤄야 할 때 꺼내요.

## 9. 흔한 오해와 실패 사례

### 위에 적은 줄이 끊이지 않으면 아래는 굶어요

![[31-04_first-clause-first.svg]]

두 채널에 천 개씩 넣고 천 번 골라 봤어요.

**코드: 첫째 절이 몇 번 골라지는지 세요**

```kotlin title="Selecting.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/Selecting.kt#unbiased"
suspend fun countFirstLine(times: Int, unbiased: Boolean): Int {
    val phone = Channel<Int>(Channel.UNLIMITED)
    val visit = Channel<Int>(Channel.UNLIMITED)
    repeat(times) { phone.send(it); visit.send(it) }
    return (1..times).count {
        if (unbiased) selectUnbiased { phone.onReceive { true }; visit.onReceive { false } }
        else select { phone.onReceive { true }; visit.onReceive { false } }
    }
}
```

`select`는 1000번 모두 첫째였고, `selectUnbiased`는 돌릴 때마다 달라지지만 500번 언저리였어요. 절을 살펴보기 전에 차례를 섞기 때문이에요.

> [!warning] ⚠️ 함정: 닫힌 채널은 늘 준비돼 있어요
> `onReceiveCatching`에게 "닫혔음"도 결과예요. 닫힌 채널을 위에 두고 되풀이하면 그 절만 끝없이 골라져요. `onReceive`를 쓰면 닫힌 채널에서 예외가 나요.

**코드: 준호가 기다리는데도 닫힌 전화만 골라요**

```kotlin title="Selecting.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/Selecting.kt#closed-one"
suspend fun closedOne(log: MutableList<String>) {
    val phone = Channel<String>()
    val visit = Channel<String>(capacity = 1)
    phone.close()
    visit.send("준호")
    repeat(3) {
        val picked = select {
            phone.onReceiveCatching { result -> result.getOrNull() ?: "전화선이 닫힘" }
            visit.onReceive { "방문 $it" }
        }
        log += picked
    }
}
```

세 번 모두 `전화선이 닫힘`이에요. 닫힌 채널은 다음 바퀴부터 빼야 해요.

**코드: 열린 줄만 남기고, 모두 닫히면 끝나요**

```kotlin title="Selecting.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/Selecting.kt#until-both-close"
suspend fun untilBothClose(phone: ReceiveChannel<String>, visit: ReceiveChannel<String>, log: MutableList<String>) {
    val open = mutableListOf(phone, visit)
    while (open.isNotEmpty()) {
        select<Unit> {
            for (line in open.toList()) {
                line.onReceiveCatching { result ->
                    result.onSuccess { log += it }.onClosed { open -= line }
                }
            }
        }
    }
}
```

### 그 밖의 오해

- **"`select`는 `when`처럼 조건을 본다"**: 조건이 아니라 **기다림**을 걸어요. `else`에 해당하는 절은 없어요. 기다리지 않고 살펴보려면 `tryReceive`를 `when`과 함께 써요.
- **"블록이 도는 동안에도 다른 절을 본다"**: 하나를 고른 다음은 보통 코드예요. 블록이 오래 걸리면 다음 `select`까지 아무도 못 봐요.

## 10. 주의점 — 성능·안전성·유지보수

- **굶주림을 일부러 고르기**: 급한 줄을 위에 두는 것은 좋은 설계예요. 다만 급한 일이 끊이지 않을 수 있는지 따져요.
- **진 쪽을 정리하기**: `async`로 시작한 것은 `cancel`해요. 채널은 다음 바퀴에 또 쓰니 그대로 둬요.
- **절마다 다른 채널을 쓰기**: 어느 줄에서 왔는지가 뜻을 정하면 채널을 나누고, 아니면 하나로 모으는 편이 읽기 쉬워요.

## 11. 확인 문제

1. 두 채널에 모두 값이 하나씩 있어요. `select`를 한 번 부르면 남은 값은 모두 몇 개인가요?
2. `select`로 먼저 온 답을 골랐는데 함수가 늦게 끝나요. 무엇을 빠뜨렸을까요?
3. "정지" 채널과 "일" 채널을 함께 기다려요. 정지를 곧바로 따르게 하려면 어떻게 적어야 하나요?

> [!example]- 🧩 정답과 해설
> 1. 하나예요. 고른 채널에서만 꺼내고, 다른 채널의 값은 그대로 있어요.
> 2. 나머지 `async`를 취소하지 않았어요. 부모 스코프가 그 일이 끝나기를 기다려요.
> 3. 정지 채널을 위에 적어요. 둘 다 준비돼 있어도 정지가 먼저예요. 이미 하고 있는 일까지 멈추려면 그 일을 `launch`로 따로 두고 취소해야 해요.

## 12. 핵심 정리

`select`는 여러 기다림을 함께 걸고 먼저 된 절 하나만 골라요. 이미 준비된 절이 여럿이면 위에 적은 것이 이기고, 고르게 뽑으려면 `selectUnbiased`를 써요. 고르지 않은 일은 취소되지 않으니 직접 정리해요. 닫힌 채널의 `onReceiveCatching`은 늘 골라지므로, 닫힌 채널은 다음 바퀴에서 빼요.

## 이 개념이 쓰이는 코틀린 노트

- [[31-99_채널과_select_복습]]
- [[32-04_스레드_가두기와_액터_패턴]]
