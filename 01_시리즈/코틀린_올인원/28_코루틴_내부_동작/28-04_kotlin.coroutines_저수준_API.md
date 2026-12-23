---
id: "28-04"
title: kotlin.coroutines 저수준 API
part: "[[28-00_코루틴_내부_동작_지도]]"
type: concept
level: 3
scope: language
platforms: [common]
stability: stable
since: "1.3"
prereq:
  - "[[28-03_중단과_재개의_동작_원리]]"
  - "[[24-03_코루틴의_언어_지원과_라이브러리]]"
related:
  - "[[28-05_콜백을_중단_함수로_감싸기]]"
  - "[[28-06_디스패처_내부_동작]]"
  - "[[28-07_코루틴으로_본_sequence_빌더]]"
aliases: [suspendCoroutine, startCoroutine, createCoroutine, ContinuationInterceptor, 인터셉터, suspendCoroutineUninterceptedOrReturn, coroutine intrinsics]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/internals/LowLevel.kt
sources:
  - kotlin-api:kotlin.coroutines
  - kotlin-api:kotlin.coroutines.intrinsics
  - kotlin-api:suspendCoroutine
  - kotlin-api:createCoroutine
  - kotlin-api:suspendCoroutineUninterceptedOrReturn
  - kotlin-spec:coroutines
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 28-04. kotlin.coroutines 저수준 API — launch를 만들 때 쓰는 부품들

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 중단과 재개가 오르내리는 길을 따라갔어요. 그 예제에는 `startCoroutine`, `suspendCoroutine` 같은 낯선 이름이 나왔어요.
> **이 노트**는 그 부품들을 모아 정리해요. 표준 라이브러리에 든 것이 전부이고, `launch`와 `async`도 결국 이것으로 만들어졌어요.
> **다음**은 부품 가운데 실제로 자주 쓰는 하나, [[28-05_콜백을_중단_함수로_감싸기|콜백을 중단 함수로 감싸기]]예요.
>
> 이 노트의 목표
> 1. 코루틴을 만들고, 시작하고, 멈추고, 끼어드는 네 가지 부품을 가를 수 있어요.
> 2. 작은 `async`를 직접 만들어 보며 빌더의 원리를 설명할 수 있어요.
> 3. 안전한 함수와 내장 함수의 차이를 알고, 언제 쓰지 말아야 하는지 말할 수 있어요.
>
> 읽는 시간 약 18분 · 회독 레벨 3

## 1. 왜 필요할까

`launch`는 언어의 기능이 아니라 라이브러리의 함수예요. 그렇다면 보통 함수인 `launch`는 중단 함수를 **어떻게 시작할까요?** 컨티뉴에이션을 어디서 구할까요?

이 노트의 부품을 앱에서 직접 쓸 일은 거의 없어요. 그래도 한 번 만들어 보면 `Deferred`, 디스패처, `sequence { }`가 마법이 아니라 몇십 줄짜리 조립품으로 보여요. 라이브러리의 소스를 읽거나 이상한 오류를 만났을 때 겁이 안 나요.

## 2. 직관

자동차를 사면 시동 버튼만 눌러요. 정비소에는 엔진, 배터리, 전선이 따로 있어요. 운전자는 몰라도 되지만, 한 번 조립해 보면 시동이 안 걸릴 때 어디를 볼지 알아요.

`kotlinx.coroutines`가 자동차이고 `kotlin.coroutines`가 부품 상자예요. 상자 안에 **빼면 다치는 부품**이 든 칸이 하나 더 있는데, 이름이 `intrinsics`예요.

## 3. 정확한 정의

| 부품 | 하는 일 |
|---|---|
| `block.startCoroutine(완료)` | 중단 람다를 코루틴으로 만들어 바로 시작해요 |
| `block.createCoroutine(완료)` | 만들기만 해요. 돌려받은 것을 `resume(Unit)`하면 시작해요 |
| `suspendCoroutine { 컨티뉴에이션 -> }` | 지금 코루틴의 컨티뉴에이션을 꺼내 줘요 |
| `ContinuationInterceptor` | 이어 실행하는 순간마다 끼어들어요. 디스패처의 뿌리예요 |
| `CoroutineContext`, `EmptyCoroutineContext` | 코루틴에 딸린 값들. [[26-01_코루틴_컨텍스트\|26-01]]에서 봤어요 |

**완료 컨티뉴에이션**은 코루틴이 끝났을 때 결과나 예외를 받는 쪽이에요. 빌더가 넘겨주는 첫 컨티뉴에이션이고, 여기의 `context`가 코루틴의 컨텍스트가 돼요.

> [!quote] 📜 명세 — [`suspendCoroutine` API](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.coroutines/suspend-coroutine.html)
> 현재 컨티뉴에이션을 얻고 지금 실행 중인 코루틴을 멈춰요. 재개는 같은 스택 프레임에서 바로 해도 되고, 나중에 같은 스레드나 다른 스레드에서 해도 돼요. 두 번째로 재개하면 `IllegalStateException`이 나요.

> [!tip] 🧩 비유가 깨지는 지점
> 자동차 부품은 회사마다 달라요. 이 부품들은 언어에 딸린 표준이라 `kotlinx.coroutines`가 아닌 라이브러리도 같은 것을 써요. 표준 라이브러리의 `sequence { }`가 그래요.

## 4. 가장 작은 예제

만들기와 시작하기를 나눠 봐요.

```kotlin title="LowLevel.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/internals/LowLevel.kt#create"
fun createThenStart(): List<String> {
    val log = mutableListOf<String>()
    val block: suspend () -> Unit = { log += "본문" }
    val notStarted = block.createCoroutine(Continuation(EmptyCoroutineContext) { log += "끝" })
    log += "만들기만 함"
    notStarted.resume(Unit)
    return log
}
```

```text fragment
[만들기만 함, 본문, 끝]
```

`launch(start = LAZY)`가 떠올라요. "처음 시작"도 재개의 하나라는 점이 재미있어요. 아직 한 줄도 실행하지 않은 상태에서 이어 가는 거예요.

이제 `async`를 닮은 것을 만들어요. 스무 줄 남짓이에요.

```kotlin title="LowLevel.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/internals/LowLevel.kt#later"
class Later<T> {
    private var result: Result<T>? = null
    private val waiting = mutableListOf<Continuation<T>>()

    suspend fun get(): T = suspendCoroutine { continuation ->
        val ready = result
        if (ready != null) continuation.resumeWith(ready) else waiting += continuation
    }

    fun complete(value: Result<T>) {
        result = value
        waiting.forEach { it.resumeWith(value) }
        waiting.clear()
    }
}

fun <T> later(context: CoroutineContext = EmptyCoroutineContext, block: suspend () -> T): Later<T> {
    val later = Later<T>()
    block.startCoroutine(Continuation(context) { result -> later.complete(result) })
    return later
}
```

- `later`는 **보통 함수**예요. 완료 컨티뉴에이션을 스스로 만들어 넘기니 중단 함수를 시작할 수 있어요. 이것이 빌더예요.
- `get`은 결과가 있으면 바로, 없으면 컨티뉴에이션을 줄에 세워 둬요. 이것이 `await`예요.

## 5. 실행 과정 따라가기

피자가 구워지기를 기다렸다가 먹는 코드예요.

```kotlin title="LowLevel.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/internals/LowLevel.kt#later-use"
fun dinner(): List<String> {
    val log = mutableListOf<String>()
    val oven = Pauser()
    val pizza = later { oven.pause(); "피자" }
    later { log += "${pizza.get()} 먹기" }
    log += "식탁 차리기"
    oven.resumeOnce()
    return log
}
```

```text fragment
[식탁 차리기, 피자 먹기]
```

1. 첫 `later`가 바로 시작돼 `oven.pause()`에서 멈춰요. `later`는 돌아와요.
2. 둘째 `later`가 시작돼 `pizza.get()`에서 멈춰요. 컨티뉴에이션이 `waiting`에 들어가요.
3. 바깥이 "식탁 차리기"를 적어요.
4. `oven.resumeOnce()`가 첫 코루틴을 이어 줘요. "피자"를 돌려주고 끝나요.
5. 완료 컨티뉴에이션이 `later.complete`를 부르고, 기다리던 둘째 코루틴이 재개돼요.

진짜 `async`와 견주면 빠진 것이 많아요. 취소도, 부모와 자식도, 디스패처도, 여러 스레드에서의 안전도 없어요. **그것들이 `kotlinx.coroutines`의 몫**이에요.

## 6. 내부에서는

**인터셉터**는 컨티뉴에이션이 이어 실행되는 순간마다 끼어들어요. 원래 것을 감싼 새 컨티뉴에이션을 돌려주면 돼요.

```kotlin title="LowLevel.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/internals/LowLevel.kt#interceptor"
class Noting(private val log: MutableList<String>) :
    AbstractCoroutineContextElement(ContinuationInterceptor), ContinuationInterceptor {
    override fun <T> interceptContinuation(continuation: Continuation<T>): Continuation<T> =
        Continuation(continuation.context) { result ->
            log += "[이어 실행]"
            continuation.resumeWith(result)
        }
}

fun notedTea(): List<String> {
    val log = mutableListOf<String>()
    val pauser = Pauser()
    later(Noting(log)) { makeTea(cups = 1, pauser, log) }
    pauser.resumeOnce()
    pauser.resumeOnce()
    return log
}
```

28-02의 `makeTea`를 이 인터셉터와 함께 돌린 결과예요.

```text fragment
[이어 실행]
코루틴: 물 200ml를 끓이기 시작
[이어 실행]
코루틴: 찻잎 1스푼을 넣음
[이어 실행]
코루틴: 차 1잔 완성 (물 200ml)
```

처음 시작까지 세 번이에요. `log += "[이어 실행]"` 자리에 "이 일을 스레드 풀의 줄에 세우기"를 넣으면 디스패처가 돼요. [[28-06_디스패처_내부_동작|28-06]]에서 만들어요.

**내장 함수(intrinsics)** 는 한 겹 더 아래예요. `suspendCoroutine`은 "멈추기 전에 이미 재개했는지"와 "두 번 재개하지 않았는지"를 살피는 객체를 하나 끼워요. 그것조차 없는 것이 `suspendCoroutineUninterceptedOrReturn`이에요.

```kotlin title="LowLevel.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/internals/LowLevel.kt#intrinsic"
class Mailbox {
    private val letters = ArrayDeque<String>()
    private var reader: Continuation<String>? = null

    suspend fun take(): String = suspendCoroutineUninterceptedOrReturn { continuation ->
        letters.removeFirstOrNull() ?: COROUTINE_SUSPENDED.also { reader = continuation.intercepted() }
    }

    fun put(letter: String) {
        val waiting = reader
        reader = null
        if (waiting != null) waiting.resume(letter) else letters.addLast(letter)
    }
}
```

블록이 **값을 돌려주면** 멈추지 않고, **표식을 돌려주면** 멈춰요. 편지가 있으면 객체를 만들지 않고 바로 돌아가는 빠른 경로를 손수 만든 거예요. 반환 타입이 `Any?`라 컴파일러는 아무것도 확인해 주지 않아요.

## 7. 다른 개념과의 관계

| `kotlinx.coroutines` | 아래에 있는 부품 | 라이브러리가 더한 것 |
|---|---|---|
| `launch`, `async` | `createCoroutineUnintercepted` | `Job` 나무, 예외 전파, 시작 방식 |
| `await`, `delay` | `suspendCancellableCoroutine` → `suspendCoroutineUninterceptedOrReturn` | 취소 |
| 디스패처 | `ContinuationInterceptor` | 스레드 풀, 즉시 취소 확인 |

- [[24-03_코루틴의_언어_지원과_라이브러리]] — 이 경계를 그림으로 본 노트.
- [[28-07_코루틴으로_본_sequence_빌더]] — `kotlinx.coroutines` 없이 부품만으로 만든 도구.

## 8. 실전 판단 기준과 대안

| 하려는 일 | 쓰는 것 |
|---|---|
| 앱에서 코루틴 시작 | `launch`, `async`. 저수준 부품을 쓰지 않아요 |
| 콜백 API 감싸기 | `suspendCancellableCoroutine` |
| 표준 라이브러리만 쓸 수 있는 모듈에서 감싸기 | `suspendCoroutine` |
| 값을 하나씩 내는 도구 | `sequence { }`, `iterator { }` |
| 나만의 코루틴 라이브러리, 언어 도구 | `createCoroutine`, 인터셉터 |
| 아주 자주 불리는 경로를 측정까지 하고 다듬기 | `intrinsics` |

## 9. 흔한 오해와 실패 사례

- **"`startCoroutine`이 `launch`보다 가볍고 빠르니 이걸 쓰자."** 취소도 부모도 없는 코루틴이 생겨요. 아무도 관리하지 않는 `GlobalScope`보다도 나빠요.
- **"`COROUTINE_SUSPENDED`를 변수에 담아 비교에 쓰자."** API 문서가 하지 말라고 적어 둔 일이에요. 내장 함수 블록의 반환값으로만 써요.

> [!warning] ⚠️ 함정
> **내장 함수의 블록 안에서 바로 `resume`을 부르기.** `suspendCoroutineUninterceptedOrReturn` 안에서 재개하고 표식을 돌려주면, 아직 멈추지도 않은 코루틴이 겹쳐 실행돼요. [문서](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.coroutines.intrinsics/suspend-coroutine-unintercepted-or-return.html)도 같은 스택 프레임에서 재개하지 말라고 해요. 값이 이미 있으면 재개하지 말고 **돌려줘요.** 확신이 없으면 `suspendCoroutine`을 써요. 이쪽은 어느 순서든 안전해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 내장 함수로 아끼는 것은 객체 하나예요. 네트워크 호출 옆에서는 보이지 않아요. 측정이 먼저예요.
- **안전성**: 이 노트의 `Later`와 `Mailbox`는 한 스레드에서만 안전해요. `result`를 확인하고 줄을 서는 사이에 다른 스레드가 끼어들 수 있어요.
- **유지보수**: 저수준 부품을 쓰는 코드는 한 파일에 가두고 바깥에는 중단 함수만 내보여요. 읽는 사람 대부분이 이 부품을 몰라요.

## 11. 확인 문제

1. `later { 1 }.get()`은 멈출까요?
2. `startCoroutine`에 넘긴 완료 컨티뉴에이션이 결과를 무시하면(`Continuation(…) { }`) 본문의 예외는 어떻게 되나요?
3. `ContinuationInterceptor`가 컨텍스트의 요소인 것이 왜 편리할까요?

> [!example]- 🧩 정답과 해설
> 1. 멈추지 않아요. 본문이 바로 끝나 `result`가 있으니 `suspendCoroutine` 안에서 곧바로 재개하고, 멈추기 전에 재개된 것을 알아채 결과를 그대로 돌려줘요.
> 2. 조용히 사라져요. 결과의 실패를 아무도 안 봤어요. 빌더를 만드는 사람은 실패를 어디로 보낼지 정해야 해요. `kotlinx.coroutines`가 예외 전파에 공을 들인 까닭이에요.
> 3. 컨텍스트는 자식과 안쪽 함수로 물려져요. 디스패처를 한 번 정하면 그 안의 코루틴이 모두 같은 자리에서 이어져요.

## 12. 핵심 정리

코루틴의 부품은 표준 라이브러리에 있어요. `createCoroutine`과 `startCoroutine`이 중단 람다를 코루틴으로 만들고, `suspendCoroutine`이 컨티뉴에이션을 꺼내 주고, `ContinuationInterceptor`가 이어 실행되는 순간에 끼어들어요. 빌더는 완료 컨티뉴에이션을 스스로 만들어 넘기는 보통 함수예요. 더 아래의 `intrinsics`는 확인 장치가 없는 칸이라 라이브러리를 만들 때만 열어요. 앱에서는 이 부품으로 조립된 `kotlinx.coroutines`를 써요.

## 이 개념이 쓰이는 코틀린 노트

- [[28-05_콜백을_중단_함수로_감싸기]]
- [[28-06_디스패처_내부_동작]]
- [[28-07_코루틴으로_본_sequence_빌더]]
