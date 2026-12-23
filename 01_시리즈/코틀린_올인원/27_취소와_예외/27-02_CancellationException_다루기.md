---
id: "27-02"
title: CancellationException 다루기
part: "[[27-00_취소와_예외_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[27-01_협력적_취소]]"
  - "[[19-01_예외_처리_기초]]"
related:
  - "[[27-04_코루틴_예외_전파]]"
  - "[[27-07_코루틴_취소의_함정]]"
  - "[[62-06_runCatching이_취소를_삼키는_문제]]"
  - "[[19-05_Result와_runCatching]]"
aliases: [CancellationException, 취소 예외, cancellation exception, 취소 삼키기]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/cancel/CancelException.kt
sources:
  - kotlin-docs:coroutines-cancellation
  - kotlin-docs:coroutines-exception-handling
  - coroutines-api:CancellationException
  - coroutines-api:ensureActive
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 27-02. CancellationException 다루기 — 오류가 아닌 예외

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 취소된 코루틴이 확인하는 곳에서 예외를 던지며 멈춘다고 했어요.
> **이 노트**는 그 예외, `CancellationException`을 다뤄요. 왜 특별한지, 잡아 버리면 무슨 일이 생기는지, 어떻게 지나보내는지예요.
> **다음**은 시간으로 취소하는 [[27-03_타임아웃과_자원_정리|타임아웃과 자원 정리]]예요.
>
> 이 노트의 목표
> 1. 취소 예외를 삼키는 코드를 찾아내고 고칠 수 있어요.
> 2. "내가 취소됐나, 내가 기다리던 상대가 취소됐나"를 가를 수 있어요.
> 3. 취소 예외를 직접 던지면 조용히 끝난다는 것을 설명할 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 2

## 1. 왜 필요할까

서버가 바쁠 때 세 번까지 다시 시도하는 함수를 만들었어요. 잘 돌아요. 그런데 사용자가 화면을 떠나면 로그에 "1번째 실패, 2번째 실패, 3번째 실패"가 한꺼번에 찍히고, 이미 닫힌 화면을 고치려다 앱이 죽어요.

`catch (e: Exception)`이 취소까지 잡았기 때문이에요. 취소는 오류가 아닌데 오류의 옷을 입고 와요. 이 하나를 모르면 멀쩡해 보이는 코드가 취소를 망가뜨려요.

## 2. 직관

건물의 **대피 방송**이에요. 방송이 나오면 하던 일을 멈추고 나가요. "일하는데 시끄럽네"라며 스피커를 끄고 계속 일하면, 나는 못 나가고 문을 잠그려는 사람도 기다려요.

방송을 듣고 가스 불을 끄는 것은 괜찮아요. 불을 끄고 **나가면** 돼요.

## 3. 정확한 정의

**`CancellationException`** 은 코루틴이 정상적으로 취소됐음을 알리는 예외예요. 던져진다는 점은 다른 예외와 같지만, 코루틴 기계가 다르게 다뤄요.

| | 보통 예외 | `CancellationException` |
|---|---|---|
| 뜻 | 실패 | 정상적인 멈춤 |
| 부모에게 | 부모를 취소해요 | 알리지 않아요 |
| `CoroutineExceptionHandler` | 받아요 | 무시해요 |
| 잡았다면 | 처리해도 돼요 | **다시 던져요** |

> [!quote] 📜 명세 — [공식 문서 · 코루틴 취소하기](https://kotlinlang.org/docs/coroutines-cancellation.html#cancel-coroutines)
> `CancellationException`을 잡으면 취소가 번지는 길이 끊길 수 있어요. 꼭 잡아야 한다면 다시 던져서, 취소가 코루틴의 나무를 따라 올바르게 번지게 해요.

타입의 자리도 알아 두면 좋아요. `CancellationException`은 `IllegalStateException`의 자식이에요. `catch (e: IllegalStateException)`에도 잡혀요.

> [!tip] 🧩 비유가 깨지는 지점
> 방송을 끄면 조용해져요. 취소는 아니에요. 예외를 잡아도 `Job`은 이미 취소 상태라, 그다음에 부르는 중단 함수마다 방송이 다시 울려요.

## 4. 가장 작은 예제

문제의 재시도예요.

```kotlin title="CancelException.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cancel/CancelException.kt#swallow"
suspend fun retrySwallowing(log: MutableList<String>, fetch: suspend () -> String): String? {
    repeat(3) { attempt ->
        try {
            return fetch()
        } catch (e: Exception) {
            log += "${attempt + 1}번째 실패: ${e.message}"
        }
    }
    return null
}
```

기다리는 중에 화면을 떠나 봐요.

```kotlin title="CancelException.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cancel/CancelException.kt#leave-screen"
suspend fun leaveDuring(work: suspend (MutableList<String>, suspend () -> String) -> String?): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    val job = launch {
        val result = work(log) { delay(1_000); "내용" }
        log += "화면 고치기: $result"
    }
    delay(100)
    job.cancel(CancellationException("화면을 떠났어요"))
    job.join()
    log
}
```

```text fragment
[1번째 실패: 화면을 떠났어요, 2번째 실패: 화면을 떠났어요, 3번째 실패: 화면을 떠났어요, 화면 고치기: null]
```

두 줄을 더하면 고쳐져요.

```kotlin title="CancelException.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cancel/CancelException.kt#pass-on"
suspend fun retry(log: MutableList<String>, fetch: suspend () -> String): String? {
    repeat(3) { attempt ->
        try {
            return fetch()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log += "${attempt + 1}번째 실패: ${e.message}"
        }
    }
    return null
}
```

`leaveDuring(::retry)`는 빈 목록이에요. 재시도도 화면 고치기도 없어요.

## 5. 실행 과정 따라가기

삼키는 쪽에서 일어난 일이에요.

| 시각 | 일어난 일 |
|---|---|
| 0ms | `fetch()`가 `delay(1_000)`에서 기다려요 |
| 100ms | 취소돼요. `delay`가 취소 예외를 던져요 |
| 100ms | `catch (e: Exception)`이 잡아 "1번째 실패"로 적어요 |
| 100ms | 다시 `fetch()`. 취소된 코루틴이라 `delay`가 **기다리지도 않고** 예외를 던져요 |
| 100ms | 같은 일이 되풀이되고 `null`을 돌려줘요 |
| 100ms | 중단하지 않는 "화면 고치기"가 실행돼요 |

재시도 사이에 `delay`로 쉬는 코드였다면 그 `delay`가 `catch` 바깥에서 예외를 던져 우연히 멈춰요. "우연히 되는" 코드라서 `delay` 하나를 지우는 날 문제가 드러나요.

## 6. 내부에서는

고치는 방법은 셋이에요. 위에서부터 권해요.

1. **좁게 잡아요.** `catch (e: ServerBusy)`처럼 예상하는 실패만 잡으면 취소는 저절로 지나가요.
2. **먼저 지나보내요.** 넓게 잡아야 한다면 앞에 `catch (e: CancellationException) { throw e }`를 둬요. 순서가 중요해요. 뒤에 두면 앞의 `Exception`이 먼저 잡아요.
3. **잡은 뒤 물어봐요.** `catch` 안에서 `currentCoroutineContext().ensureActive()`를 불러요. 내가 취소됐다면 여기서 다시 던져져요.

`finally`는 이 문제와 상관없어요. 예외를 삼키지 않고 정리만 하고 지나보내니까요. 정리가 목적이면 `catch`보다 `finally`예요.

## 7. 다른 개념과의 관계

**취소 예외가 왔다고 꼭 내가 취소된 것은 아니에요.** 기다리던 `Deferred`가 취소돼도 같은 예외가 와요.

```kotlin title="CancelException.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cancel/CancelException.kt#whose"
suspend fun waitFor(friend: Deferred<String>): String = try {
    friend.await()
} catch (_: CancellationException) {
    currentCoroutineContext().ensureActive()
    "친구가 그만뒀어요"
}
```

```kotlin title="CancelException.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cancel/CancelException.kt#friend-stops"
suspend fun friendStops(): String = coroutineScope {
    val friend = async { delay(1_000); "다 했어요" }
    launch { delay(100); friend.cancel() }
    waitFor(friend)
}
```

`친구가 그만뒀어요`예요. `ensureActive()`가 둘을 갈라 줘요. 내가 취소됐다면 여기서 던져지고, 아니라면 다음 줄로 가서 대신할 값을 줘요. 셋째 방법이 필요한 경우가 바로 이때예요.

- [[62-06_runCatching이_취소를_삼키는_문제]] — `runCatching`은 `Throwable`을 다 잡아요. 같은 문제가 더 안 보이게 숨어요.
- [[27-03_타임아웃과_자원_정리]] — `withTimeout`의 예외도 `CancellationException`의 자식이에요. 그래서 생기는 함정이 있어요.

## 8. 실전 판단 기준과 대안

| 하려는 일 | 쓰는 모양 |
|---|---|
| 정리 | `finally`, `use` |
| 특정 실패 처리 | `catch (그 예외)` |
| 무엇이든 실패하면 기본값 | 취소를 먼저 지나보내고 `catch (e: Exception)` |
| 상대의 취소만 처리 | `catch (CancellationException)` 뒤 `ensureActive()` |
| 취소된 까닭을 로그로 | 잡아서 적고 **다시 던지기** |

취소하는 쪽에서는 `cancel(CancellationException("화면을 떠났어요"))`처럼 까닭을 적을 수 있어요. 디버깅할 때 쓰는 글이고, 이것으로 동작을 가르지는 않아요.

## 9. 흔한 오해와 실패 사례

- **"`Exception`만 잡고 `Throwable`은 안 잡았으니 괜찮다."** 취소 예외는 `Exception`이에요.
- **"취소 예외를 잡아서 로그만 남겼다."** 로그 뒤에 `throw e`가 없으면 삼킨 거예요.

> [!warning] ⚠️ 함정
> **취소 예외를 직접 던져서 실패를 알리기.** 조용히 사라져요. 부모도 처리기도 모르고 형제는 계속 돌아요.

```kotlin title="CancelException.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cancel/CancelException.kt#silent-end"
suspend fun quietExit(): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    launch {
        log += "일하는 중"
        throw CancellationException("그만할래요")
    }
    launch { delay(100); log += "형제는 계속" }.join()
    log
}
```

`[일하는 중, 형제는 계속]`이에요. 실패를 알리려면 보통 예외를 던져요. 자바 라이브러리가 `java.util.concurrent.CancellationException`을 던지는 경우도 같은 타입이라 똑같이 사라져요. 라이브러리의 취소가 나에게는 실패라면 다른 예외로 바꿔 던져요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 취소 예외도 만들고 던지는 비용은 있지만, 코루틴 하나가 끝날 때 한 번이에요.
- **안전성**: 재시도, 캐시, 로깅처럼 **아무 블록이나 받아 실행하는 함수**가 가장 위험해요. 이런 함수 하나가 취소를 삼키면 쓰는 곳 전부가 물들어요.
- **유지보수**: 코드 검토에서 `catch (e: Exception)`, `catch (e: Throwable)`, `runCatching`을 찾고, 안에 중단 함수가 있는지 봐요. 있으면 취소를 지나보내는지 확인해요.

## 11. 확인 문제

1. 다음 코드를 고쳐 보세요: `try { upload(file) } catch (e: Exception) { showError("올리기 실패") }`
2. `other.await()`가 `CancellationException`을 던졌어요. 다시 던져야 할까요?
3. `launch { if (stock == 0) throw CancellationException("재고 없음") … }`가 왜 좋지 않을까요?

> [!example]- 🧩 정답과 해설
> 1. `upload`가 던지는 예외만 잡는 것이 가장 좋아요. 넓게 잡아야 한다면 앞에 `catch (e: CancellationException) { throw e }`를 둬요. 그대로 두면 화면을 떠날 때 "올리기 실패"가 떠요.
> 2. 내가 취소된 것이라면 다시 던지고, 상대만 취소된 것이라면 처리해요. `ensureActive()`를 부르면 앞의 경우에만 던져져요.
> 3. 재고가 없다는 사실이 아무에게도 전해지지 않아요. 결과로 돌려주거나(널, 봉인 타입) 보통 예외를 던져요. 그냥 그만두려는 것이면 `return@launch`로 충분해요.

## 12. 핵심 정리

`CancellationException`은 실패가 아니라 정상적인 멈춤을 알려요. 부모도 처리기도 이것을 오류로 보지 않아요. `catch (e: Exception)`이 이것까지 잡으니, 좁게 잡거나 먼저 다시 던져요. 기다리던 상대의 취소와 나의 취소는 `ensureActive()`로 갈라요. 실패를 알릴 때는 이 예외를 던지지 않아요. 조용히 사라져요.

## 이 개념이 쓰이는 코틀린 노트

- [[27-03_타임아웃과_자원_정리]]
- [[27-07_코루틴_취소의_함정]]
- [[62-06_runCatching이_취소를_삼키는_문제]]
