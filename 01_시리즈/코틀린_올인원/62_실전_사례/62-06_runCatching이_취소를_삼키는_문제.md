---
id: "62-06"
title: runCatching이 취소를 삼키는 문제
part: "[[62-00_실전_사례_지도]]"
type: case
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[27-02_CancellationException_다루기]]"
  - "[[19-05_Result와_runCatching]]"
related:
  - "[[27-07_코루틴_취소의_함정]]"
  - "[[27-03_타임아웃과_자원_정리]]"
aliases: [StandaloneCoroutine was cancelled, JobCancellationException, 취소를 오류로 보여 주기, SuspendFunSwallowedCancellation]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/cases/SwallowedCancel.kt
  - _examples/concurrency/src/commonTest/kotlin/conc/cases/CasesTest.kt
sources:
  - coroutines-api:ensureActive
  - coroutines-api:withTimeout
  - detekt:coroutines-rules
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/coroutines]
---

# 62-06. runCatching이 취소를 삼키는 문제 — 글자를 칠 때마다 오류가 번쩍여요

> **한 줄 요약**: `runCatching`은 "이제 그만하세요"라는 신호까지 실패로 바꿔 주니, 실패를 다루기 전에 `ensureActive()`로 **내가 취소된 것인지** 먼저 물어요.

![[62-06_flashing.svg]]

- 로그에 `StandaloneCoroutine was cancelled`가 있으면 고장이 아니라 **취소**예요.
- 취소 예외를 다시 던지기만 하면 이번에는 **시간 초과**가 사라져요.
- 가르는 기준은 예외의 종류가 아니라 **지금 내 코루틴의 상태**예요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 취소는 [[27-02_CancellationException_다루기|예외로 전해진다]]는 것과 [[19-05_Result와_runCatching|runCatching]]이 예외를 값으로 바꾼다는 것을 배웠어요.
> **이 노트**는 둘이 만나서 생긴 사고를 고치고, 흔한 고치기가 만드는 두 번째 사고까지 봐요.
> **다음** 사례는 두 번째 알림이 뜨지 않는 [[62-07_StateFlow가_반복_이벤트를_버리는_문제|StateFlow]]예요.
>
> 이 노트의 목표
> 1. 취소가 오류로 둔갑한 로그를 알아볼 수 있어요.
> 2. 취소와 시간 초과를 함께 바르게 다룰 수 있어요.
> 3. 취소했을 때 아무 말도 없는지 테스트할 수 있어요.
>
> 읽는 시간 약 12분 · 회독 레벨 2

## 1. 증상

글자를 칠 때마다 바로 찾아 주는 메뉴 검색창이에요.

- 빨리 치면 빨간 "오류" 글이 번쩍였다가 결과로 바뀌어요.
- 오류 집계판에서 검색 실패율이 60%예요. 서버의 기록에는 실패가 없어요.
- 천천히 치면 멀쩡해요.

## 2. 재현

**코드: 새 글자가 들어오면 앞의 검색을 취소해요**

```kotlin title="SwallowedCancel.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cases/SwallowedCancel.kt#search"
class SearchBox(private val scope: CoroutineScope, private val show: (String) -> Unit) {
    private var searching: Job? = null

    fun typed(word: String) {
        searching?.cancel()   // 앞 글자의 검색은 이제 필요 없다
        searching = scope.launch {
            runCatching { findMenus(word) }
                .onSuccess { show(it) }
                .onFailure { show("오류: ${it.message}") }
        }
    }
}
```

검색은 0.3초가 걸려요. "라", "라떼", "라떼 톨"을 0.1초마다 쳤어요.

**결과: 앞의 두 검색이 오류를 띄워요**

```text fragment
100ms 오류: StandaloneCoroutine was cancelled
200ms 오류: StandaloneCoroutine was cancelled
500ms 라떼 톨 결과
```

## 3. 원인 찾기

### 오류의 글을 끝까지 읽어요

`StandaloneCoroutine`은 `launch`가 만드는 코루틴의 이름이에요. "`launch`로 시작한 코루틴이 취소됐어요"라는 뜻이고, 취소한 것은 우리 코드의 `searching?.cancel()`이에요.

1. "라떼"를 치면 `cancel()`이 "라" 검색을 멈춰요.
2. 기다리던 `delay`가 `CancellationException`을 던지며 깨어나요.
3. `runCatching`이 그것을 잡아 "실패한 결과"로 바꿔요.
4. `onFailure`가 화면에 오류를 띄워요. 이미 필요 없어진 코루틴이 화면을 만진 거예요.

> [!note] 🧭 왜 `delay`에서 멈추지 않았나요
> 취소는 명령이 아니라 예외예요. 끝까지 날아가야 코루틴이 끝나요. 중간에 누가 잡으면 코루틴은 다음 줄을 계속해요.([[27-01_협력적_취소|27-01]])

## 4. 고치기

### 흔한 고치기는 다른 것을 숨겨요

**코드: 취소 예외만 골라 다시 던져요**

```kotlin title="SwallowedCancel.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cases/SwallowedCancel.kt#rethrow"
suspend fun searchRethrowing(word: String, show: (String) -> Unit) {
    try {
        show(findMenus(word))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        show("오류: ${e.message}")
    }
}
```

번쩍임은 사라져요. 그런데 이 앱의 검색에는 0.5초 시간 제한이 있어요. "전부"를 찾으면 2초가 걸려서 시간이 초과돼요.

**결과: 이번에는 화면에 아무것도 안 나와요**

```text fragment
[]
```

`withTimeout`이 던지는 `TimeoutCancellationException`도 `CancellationException`의 한 종류예요. 다시 던져진 예외는 `launch`에 닿고, `launch`는 "취소됐구나" 하고 조용히 끝나요. 손님은 돌아가는 동그라미만 봐요.

![[62-06_three-fixes.svg]]

### 예외 말고 나를 봐요

**코드: 실패를 다루기 전에 한 줄을 넣어요**

```kotlin title="SwallowedCancel.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cases/SwallowedCancel.kt#ensure-active"
suspend fun searchChecking(word: String, show: (String) -> Unit) {
    runCatching { findMenus(word) }
        .onSuccess { show(it) }
        .onFailure {
            currentCoroutineContext().ensureActive()   // 내가 취소된 거라면 여기서 끝난다
            show("오류: ${it.message}")
        }
}
```

`ensureActive()`는 지금 코루틴이 취소됐으면 취소 예외를 던지고, 아니면 아무 일도 안 해요.

![[62-06_who-cancelled.svg]]

시간 초과는 `withTimeout` **안쪽**만 취소한 거예요. 검색 코루틴 자신은 멀쩡하니 실패로 다루고 "오류: Timed out"을 보여 줘요.

> [!warning] ⚠️ 함정: 넓게 잡은 채 두기
> `runCatching`은 메모리 부족 같은 `Error`도 잡아요. 예상한 실패만 다루려면 `catch (e: IOException)`처럼 좁게 잡는 것이 먼저예요. 그러면 취소는 애초에 안 잡혀요. 공통 도우미로 만들어 쓰는 법은 [[27-07_코루틴_취소의_함정|27-07]]에 있어요.

## 5. 다시 생기지 않게

**코드: 중간에 취소하고, 아무 말도 없었는지 봐요**

```kotlin title="CasesTest.kt" snippet="_examples/concurrency/src/commonTest/kotlin/conc/cases/CasesTest.kt#cancel-test"
@Test
fun cancelledSearchSaysNothing() = runTest {
    val said = mutableListOf<String>()
    val search = launch { searchChecking("라떼") { said += it } }
    delay(100.milliseconds)
    search.cancelAndJoin()
    assertEquals(emptyList(), said)   // 취소했으면 결과도 오류도 없어야 한다
}
```

화면을 바꾸거나 요청을 보내는 함수라면 이 테스트를 하나씩 둬요. 시간 초과 테스트도 짝으로 둬요. 둘 중 하나만 있으면 4절처럼 다른 쪽이 망가져도 몰라요.

- **린트**: detekt의 [`SuspendFunSwallowedCancellation`](https://detekt.dev/docs/rules/coroutines/)은 `runCatching` 안에서 중단 함수를 부르면 알려 줘요. 기본으로 꺼져 있고, 타입 정보를 켜야 돌아요.
- **집계**: 오류를 세는 공통 코드에서 코루틴이 취소된 경우를 빼요.

## 6. 확인 문제

1. 되풀이해서 새 글을 가져오는 코드예요. `while (true) { runCatching { load() }; delay(1_000) }`은 취소하면 멈출까요?
2. `val a = async { load() }`를 다른 곳에서 `a.cancel()`했어요. `runCatching { a.await() }`에서 `ensureActive()`를 부르면 어떻게 될까요?
3. `withTimeoutOrNull`을 쓰면 4절의 두 번째 사고를 피할 수 있을까요?

> [!example]- 🧩 정답과 해설
> 1. 멈춰요. `load()`에서 난 취소는 삼켜지지만, 바로 다음 `delay`가 `runCatching` 밖에서 다시 취소 예외를 던져요. `delay`까지 안에 넣었다면 안 멈춰요.
> 2. 그냥 지나가요. 취소된 것은 `a`이고 나는 살아 있으니까요. "결과를 못 받았다"는 실패로 다루면 돼요. 취소 예외를 무조건 다시 던졌다면 나까지 조용히 끝났을 거예요.
> 3. 네. 시간이 초과되면 예외 대신 `null`이 와요. `null`이면 시간 초과, 예외면 진짜 실패, 취소면 다시 던지기로 깔끔하게 나뉘어요. 결과로 `null`이 올 수 없을 때 좋은 방법이에요.

## 7. 핵심 정리

`runCatching`은 취소도 실패로 바꿔서, 필요 없어진 코루틴이 화면에 오류를 띄우게 해요. 취소 예외를 모두 다시 던지면 시간 초과가 조용히 사라져요. 실패를 다루기 전에 `ensureActive()`를 부르면 내가 취소된 경우만 걸러져요. 취소했을 때 아무 말도 없는지, 시간이 초과됐을 때 말을 하는지를 짝으로 테스트해요.

## 이 개념이 쓰이는 코틀린 노트

- [[27-02_CancellationException_다루기]] — 취소 예외의 규칙
- [[27-07_코루틴_취소의_함정]] — 취소를 망가뜨리는 다른 모양들
- [[19-05_Result와_runCatching]] — `runCatching`이 어울리는 곳
- [[19-07_예외_처리_안티패턴]] — 넓게 잡기의 다른 사고들
