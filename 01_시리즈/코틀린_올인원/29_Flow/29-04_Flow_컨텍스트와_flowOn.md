---
id: "29-04"
title: Flow 컨텍스트와 flowOn
part: "[[29-00_Flow_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[29-02_Flow_기초]]"
  - "[[26-02_디스패처와_withContext]]"
related:
  - "[[26-01_코루틴_컨텍스트]]"
  - "[[29-05_Flow_버퍼링과_배압]]"
  - "[[29-08_callbackFlow와_channelFlow]]"
aliases: [flowOn, 컨텍스트 보존, context preservation, Flow 불변식]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/flow/FlowContexts.kt
sources:
  - coroutines-api:flowOn
  - coroutines-api:Flow
  - kotlin-docs:flow
  - kotlinx-coroutines:SafeCollector
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 29-04. Flow 컨텍스트와 flowOn — 위쪽만 다른 스레드로

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 흐름을 만들고 연산자를 이어 봤어요. 모두 수집하는 코루틴 안에서 차례로 돌았어요.
> **이 노트**는 그 가운데 **일부만** 다른 디스패처로 옮기는 법이에요. 파일을 읽고 정렬하는 일은 배경에서, 화면을 고치는 일은 화면 스레드에서요.
> **다음**은 이렇게 둘로 나뉜 사이에 무엇이 쌓이는지 보는 [[29-05_Flow_버퍼링과_배압|Flow 버퍼링과 배압]]이에요.
>
> 이 노트의 목표
> 1. 흐름의 각 줄이 어느 컨텍스트에서 도는지 말할 수 있어요.
> 2. `flowOn`을 어디에 둘지 정할 수 있어요.
> 3. `Flow invariant is violated` 오류를 읽고 고칠 수 있어요.
>
> 읽는 시간 약 14분 · 회독 레벨 2

## 1. 왜 필요할까

화면에서 파일의 줄을 하나씩 받아 보여 줘요. 파일을 읽는 일은 화면 스레드에서 하면 안 되니 `withContext(Dispatchers.IO)`가 떠올라요. 그런데 `flow { }` 안에서 그렇게 감싸고 `emit`하면 **실행하자마자 오류**가 나요.

왜 막았을까요? 막지 않으면 화면 코드가 IO 스레드에서 실행돼요. `emit`은 받는 쪽의 람다를 **부르는** 일이라고 했으니까요. 받는 사람은 자기 화면 스레드에서 `collect`했는데, 만든 사람의 사정으로 엉뚱한 스레드에서 화면을 고치게 돼요.

## 2. 직관

주방에서 만든 음식이 식탁으로 와요. **손님은 자기 자리에서** 먹어야 해요. 요리사가 주방에서 먹으라고 손님을 끌고 가면 안 돼요. 그래서 주방과 홀 사이에 **배식구**를 둬요. 요리는 주방에서, 식사는 홀에서, 음식만 배식구를 지나가요. 이 배식구가 `flowOn`이에요.

## 3. 정확한 정의

**컨텍스트 보존(context preservation)**: 흐름은 자기가 어디서 실행되는지를 아래쪽에 드러내지 않아요. `collect`의 람다는 **`collect`를 부른 곳의 컨텍스트**에서 실행돼요.

**`flowOn(컨텍스트)`**: 자기보다 **위쪽**의 연산을 그 컨텍스트에서 실행하게 해요. 아래쪽은 건드리지 않아요.

> [!quote] 📜 명세 — [`flowOn` API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/flow-on.html)
> 이 흐름이 실행되는 컨텍스트를 바꿔요. 앞에 있는 연산자 가운데 자기 컨텍스트가 없는 것에만 영향을 주고, 컨텍스트가 아래쪽으로 새지 않아요. 디스패처가 바뀌면 내보내기와 수집이 서로 다른 코루틴에서 실행되고, 둘 사이에 기본 크기의 채널이 놓여요. 컨텍스트에 `Job`이 들어 있으면 `IllegalArgumentException`이 나요.

> [!tip] 🧩 비유가 깨지는 지점
> 배식구는 한 번 정하면 그대로예요. `flowOn`은 여러 번 쓸 수 있고, 저마다 **바로 위의 구간**만 맡아요. 가까운 것이 이겨요.

## 4. 가장 작은 예제

어디서 도는지 코루틴의 이름으로 확인해요.

```kotlin title="FlowContexts.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/flow/FlowContexts.kt#where"
private suspend fun here(): String = currentCoroutineContext()[CoroutineName]?.name ?: "이름 없음"

fun report(log: MutableList<String>): Flow<Int> = flow {
    log += "읽기: ${here()}"
    emit(1)
}
```

아무것도 안 하면 만드는 쪽이 **받는 쪽을 따라와요.**

```kotlin title="FlowContexts.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/flow/FlowContexts.kt#follows"
suspend fun followsCollector(log: MutableList<String>) {
    val report = report(log)
    withContext(CoroutineName("화면")) { report.collect { log += "보기: ${here()}" } }
    withContext(CoroutineName("테스트")) { report.collect { log += "보기: ${here()}" } }
}
```

```text fragment
[읽기: 화면, 보기: 화면, 읽기: 테스트, 보기: 테스트]
```

## 5. 실행 과정 따라가기

```kotlin title="FlowContexts.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/flow/FlowContexts.kt#flow-on"
suspend fun splitWork(log: MutableList<String>) = withContext(CoroutineName("화면")) {
    report(log)
        .map { log += "정렬: ${here()}"; it }
        .flowOn(Dispatchers.Default + CoroutineName("일꾼"))
        .map { log += "꾸미기: ${here()}"; it }
        .collect { log += "보기: ${here()}" }
}
```

| 줄 | 도는 곳 | 까닭 |
|---|---|---|
| `flow { }`의 "읽기" | 일꾼 | `flowOn` 위 |
| 첫 `map`의 "정렬" | 일꾼 | `flowOn` 위 |
| `flowOn(…)` | 배식구 | |
| 둘째 `map`의 "꾸미기" | 화면 | `flowOn` 아래 |
| `collect`의 "보기" | 화면 | `collect`를 부른 곳 |

코드를 **아래에서 위로** 읽으면 쉬워요. 수집하는 곳에서 시작해 올라가다가, `flowOn`을 만나면 거기부터 컨텍스트가 바뀌어요.

## 6. 내부에서는

1절의 잘못된 코드를 실행해 봐요.

```kotlin title="FlowContexts.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/flow/FlowContexts.kt#wrong"
fun wrongReport(): Flow<Int> = flow {
    withContext(Dispatchers.Default) {
        emit(1)
    }
}
```

```text fragment
java.lang.IllegalStateException: Flow invariant is violated:
		Flow was collected in [...],
		but emission happened in [..., Dispatchers.Default].
		Please refer to 'flow' documentation or use 'flowOn' instead
```

`flow { }`는 수집을 시작할 때의 컨텍스트를 기억해 두고, `emit`할 때 지금의 컨텍스트와 견줘요. 요소가 하나라도 다르면 오류예요. `launch` 안에서 `emit`해도 마찬가지로 막히고, 그때는 "Emission from another coroutine is detected"라고 나와요. 오류에 `Flow invariant`가 보이면 이 노트를 떠올려요.

`flowOn`이 디스패처를 바꾸면 위쪽은 **새 코루틴**에서 돌고, 둘 사이에 채널이 놓여요. 그래서 위쪽은 아래쪽을 기다리지 않고 앞서 나갈 수 있어요. 이름만 바꾸는 것처럼 디스패처가 그대로면 코루틴을 나누지 않아요.

## 7. 다른 개념과의 관계

**`withContext`와 `flowOn`은 맡은 일이 달라요.**

```kotlin title="FlowContexts.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/flow/FlowContexts.kt#right"
fun rightReport(readFile: () -> Int): Flow<Int> = flow { emit(readFile()) }.flowOn(Dispatchers.Default)

fun halfReport(readFile: () -> Int): Flow<Int> = flow {
    val value = withContext(Dispatchers.Default) { readFile() }
    emit(value)
}
```

둘 다 맞는 코드예요. 첫째는 흐름의 구간을 통째로 옮겨요. 둘째는 값을 **만드는 일만** `withContext`로 옮기고 `emit`은 원래 자리에서 해요. `emit`이 `withContext` 안에 들어가지만 않으면 돼요.

- [[26-02_디스패처와_withContext]] — 메인 안전성. 중단 함수는 스스로 안전한 곳으로 옮겨요. 흐름도 마찬가지로 만든 쪽이 `flowOn`을 붙여 돌려줘요.
- [[29-08_callbackFlow와_channelFlow]] — 정말로 여러 코루틴에서 보내야 할 때.

## 8. 실전 판단 기준과 대안

- **`flowOn`은 흐름을 만드는 함수 안에 둬요.** 저장소가 `fun lines() = flow { … }.flowOn(Dispatchers.IO)`를 돌려주면 화면은 디스패처를 몰라도 돼요.
- **`collect`를 `withContext`로 감싸지 않아요.** `withContext(IO) { flow.collect { show(it) } }`는 화면 코드까지 IO로 끌고 가요.
- **이미 메인에서 안전한 중단 함수만 부른다면 `flowOn`이 필요 없어요.** Ktor나 Room의 함수는 스스로 옮겨 가요. 다른 라이브러리는 문서를 확인해요.
- **디스패처는 매개변수로 받아요.** 테스트에서 바꿔 끼우려고요([[33-02_테스트_디스패처|33-02]]).

## 9. 흔한 오해와 실패 사례

- **"`flowOn`을 맨 끝에 쓰면 `collect`도 옮겨진다."** 위쪽만이에요. `collect`는 언제나 부른 곳이에요.
- **"`flowOn`을 여러 번 쓰면 마지막 것이 이긴다."** 붙어 있는 두 `flowOn`에서는 **먼저 쓴 것**(위쪽에 가까운 것)이 이겨요. `.flowOn(IO).flowOn(Default)`의 위쪽은 IO예요.

> [!warning] ⚠️ 함정
> **오류를 없애려고 `Dispatchers.Unconfined`나 `GlobalScope`를 끼워 넣기.** 오류 메시지는 사라질 수 있어도 받는 쪽이 어느 스레드에 있을지 아무도 모르게 돼요. `Flow invariant is violated`가 나오면 답은 둘 중 하나예요. 구간을 옮기려면 `flowOn`, 여러 코루틴에서 보내려면 `channelFlow`예요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 디스패처가 바뀌는 `flowOn`마다 코루틴 하나와 채널 하나가 생겨요. 연산자마다 번갈아 붙이지 않고 구간을 크게 나눠요.
- **안전성**: `flowOn`의 채널에는 값이 미리 와 있을 수 있어요. 취소되면 그 값들은 사라져요. 잃으면 안 되는 값이라면 [[29-05_Flow_버퍼링과_배압|29-05]]를 봐요.
- **유지보수**: "이 흐름은 화면 스레드에서 수집해도 안전해요"를 함수의 약속으로 삼아요.

## 11. 확인 문제

1. 다음에서 A, B, C는 어디에서 도나요? `flow { A }.map { B }.flowOn(Dispatchers.IO).filter { C }`를 화면 스레드에서 수집해요.
2. `flow { coroutineScope { emit(1) } }`는 오류일까요?
3. `flowOn(Job())`은 왜 막아 놓았을까요?

> [!example]- 🧩 정답과 해설
> 1. A와 B는 IO, C는 화면 스레드예요.
> 2. 괜찮아요. `coroutineScope`는 컨텍스트를 바꾸지 않고 같은 코루틴의 연장이라 허용돼요. 그 안에서 `launch`로 `emit`하면 오류예요.
> 3. 수집하는 코루틴과 위쪽 코루틴의 부모·자식 관계가 끊겨서, 수집을 취소해도 위쪽이 안 멈추게 되기 때문이에요.

## 12. 핵심 정리

받는 쪽의 코드는 `collect`를 부른 곳에서 돌아요. 이 약속을 지키려고 `flow { }`는 다른 컨텍스트에서의 `emit`을 막아요. 만드는 쪽을 옮기려면 `flowOn`을 써요. 자기 위쪽만 옮기고, 디스패처가 바뀌면 사이에 채널을 놓아요. 흐름을 만드는 함수가 `flowOn`까지 붙여 돌려주면, 쓰는 사람은 스레드를 걱정하지 않아도 돼요.

## 이 개념이 쓰이는 코틀린 노트

- [[29-05_Flow_버퍼링과_배압]]
- [[29-08_callbackFlow와_channelFlow]]
- [[33-02_테스트_디스패처]]
