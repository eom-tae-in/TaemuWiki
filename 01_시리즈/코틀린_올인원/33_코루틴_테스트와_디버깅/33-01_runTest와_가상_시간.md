---
id: "33-01"
title: runTest와 가상 시간
part: "[[33-00_코루틴_테스트와_디버깅_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[25-04_구조화된_동시성]]"
  - "[[49-01_테스트_기초]]"
related:
  - "[[28-06_디스패처_내부_동작]]"
  - "[[33-02_테스트_디스패처]]"
aliases: [runTest, 가상 시간, virtual time, advanceTimeBy, advanceUntilIdle, runCurrent, backgroundScope, currentTime, kotlinx-coroutines-test]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/testing/Waiting.kt
  - _examples/concurrency/src/commonTest/kotlin/conc/testing/WaitingTest.kt
  - _examples/concurrency/src/jvmTest/kotlin/conc/testing/RunTestJvmTest.kt
sources:
  - coroutines-api:test-module
  - coroutines-api:runTest
  - coroutines-api:TestCoroutineScheduler
  - coroutines-api:TestScope
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/coroutines]
---

# 33-01. runTest와 가상 시간 — 7초 기다리는 코드를 바로 시험해요

> **한 줄 요약**: `runTest`는 진짜 시계 대신 가상 시계로 코루틴을 돌려서, 기다리는 시간은 건너뛰고 몇 초에 무엇을 했는지는 정확히 확인하게 해 줘요.

![[33-01_jump.svg]]

- 테스트 함수는 `= runTest { }` 하나로 써요. 안에서 중단 함수를 그대로 불러요.
- 기다린 시간은 `currentTime`으로 확인해요. 밀리초 단위의 **가상 시각**이에요.
- `launch`한 일은 바로 돌지 않아요. 테스트 본문이 기다리거나 시계를 옮길 때 돌아요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 기다리고, 취소하고, 겹쳐서 하는 코루틴 코드를 썼어요.
> **이 노트**는 그 코드를 실제로 기다리지 않고 시험하는 방법을 다뤄요.
> **다음**은 `withContext`를 쓰는 코드까지 가상 시계에 태우는 [[33-02_테스트_디스패처|테스트 디스패처]]예요.
>
> 이 노트의 목표
> 1. 기다리는 코드를 `runTest`로 시험하고 걸린 시간을 확인할 수 있어요.
> 2. 시계를 옮기는 세 함수가 어디서 멈추는지 구별할 수 있어요.
> 3. 끝나지 않는 일이 있는 코드를 멈추지 않고 시험할 수 있어요.
>
> 읽는 시간 약 16분 · 회독 레벨 2

## 1. 왜 필요할까

연결이 끊기면 1초, 2초, 4초를 쉬며 네 번까지 다시 시도하는 함수가 있어요. `runBlocking`으로 시험하면 한 번에 7초가 걸려요. 이런 테스트가 백 개면 아무도 돌리지 않아요.

시간을 짧게 줄여 시험하면 다른 문제가 생겨요. "10ms 안에 끝나야 한다"는 테스트는 컴퓨터가 바쁜 날 이유 없이 실패해요. 시험하고 싶은 것은 **얼마나 빠른가**가 아니라 **몇 초를 쉬기로 했는가**예요.

## 2. 직관

보드게임의 시계를 떠올려요. 말은 턴이 돌아올 때만 움직이고, 아무도 할 일이 없는 턴은 "다음!" 하고 넘겨요. 백 턴짜리 게임도 실제로는 몇 분이에요.

`runTest`의 시계가 그래요. 모두가 기다리는 중이면 가장 먼저 깨어날 코루틴의 시각으로 시곗바늘을 바로 옮겨요.

## 3. 정확한 정의

**가상 시간**은 테스트 스케줄러가 숫자 하나로 들고 있는 시각이에요. 0에서 시작하고, 할 일이 있는 시각으로 뛰어요.

`runTest`는 `kotlinx-coroutines-test`에 있어요. 테스트 소스셋에만 넣어요.

```kotlin fragment
commonTest.dependencies { implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0") }
```

> [!quote] 📜 명세 — [`runTest` API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-test/kotlinx.coroutines.test/run-test.html)
> 본문을 새 코루틴에서 실행하고 `delay`를 건너뛰어요. 다른 디스패처를 쓰지 않는 한 스레드 하나에서 돌아서, 자식은 본문과 동시에 실행되지 않아요. 본문이 60초(진짜 시간) 안에 끝나지 않으면 테스트가 실패해요.

`runTest`가 확인해 주는 것이 더 있어요.

| 상황 | `runTest`가 하는 일 |
|---|---|
| 자식이 아직 돌고 있어요 | 끝날 때까지 기다려요 |
| 자식이 예외로 끝났어요 | 테스트를 실패로 만들어요 |
| 부모 없는 코루틴이 예외를 던졌어요 | 모아 두었다가 마지막에 던져요 |
| 60초가 지났어요 | 취소하고 실패해요. `timeout`으로 바꿔요 |

> [!warning] 🧪 실험적 · kotlinx.coroutines 1.11.0 — [`kotlinx-coroutines-test` 문서](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-test/)
> `runTest`에는 표시가 없지만, `currentTime`, `advanceTimeBy`처럼 `TestScope`에 붙은 시계 도우미는 `@ExperimentalCoroutinesApi`예요. 테스트 클래스에 `@OptIn`을 한 번 붙여요.

## 4. 가장 작은 예제

**코드: 시험할 함수예요**

```kotlin title="Waiting.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/testing/Waiting.kt#retry"
class Offline : Exception("연결이 끊겼어요")

/** 연결이 끊기면 기다렸다가 다시 한다. 기다리는 시간은 두 배씩 늘어난다 */
suspend fun <T> retrying(times: Int, firstWait: Duration, action: suspend () -> T): T {
    var wait = firstWait
    repeat(times - 1) {
        try {
            return action()
        } catch (_: Offline) {
            delay(wait)
            wait *= 2
        }
    }
    return action()
}
```

**코드: 기다린 시간까지 확인해요**

```kotlin title="WaitingTest.kt" snippet="_examples/concurrency/src/commonTest/kotlin/conc/testing/WaitingTest.kt#retry-test"
@Test
fun waitsLongerEachTime() = runTest {
    var tries = 0
    val answer = retrying(times = 4, firstWait = 1.seconds) {
        if (++tries < 4) throw Offline() else "주문 완료"
    }
    assertEquals("주문 완료", answer)
    assertEquals(7_000, currentTime)   // 1초 + 2초 + 4초
}
```

`currentTime`이 7000이라는 것은 1초, 2초, 4초를 쉬었다는 뜻이에요. 쉬는 시간을 두 배로 늘리는 것을 잊었다면 3000이 나와서 실패해요. `delay(365.days)`를 시험해도 실제로는 약 2ms였어요(JDK 21, Apple M1).

## 5. 실행 과정 따라가기

`launch`한 일이 언제 도는지는 직접 시계를 옮기며 봐요.

**코드: 한 걸음씩 옮겨요**

```kotlin title="WaitingTest.kt" snippet="_examples/concurrency/src/commonTest/kotlin/conc/testing/WaitingTest.kt#steps"
@Test
fun movesTheClockByHand() = runTest {
    val log = mutableListOf<String>()
    launch {
        log += "출발"
        delay(10.minutes)
        log += "도착"
    }
    assertEquals(emptyList(), log)
    runCurrent()
    assertEquals(listOf("출발"), log)
    advanceTimeBy(10.minutes)
    assertEquals(listOf("출발"), log)
    runCurrent()
    assertEquals(listOf("출발", "도착"), log)
}
```

1. `launch`는 할 일을 줄에 넣기만 해요. 기록은 비어 있어요.
2. `runCurrent()`가 지금 시각의 일을 돌려요. "출발"하고 10분을 기다려요.
3. `advanceTimeBy(10.minutes)`는 10분 **직전**까지의 일만 해요. 시계는 10분인데 "도착"은 아직이에요.
4. 다시 `runCurrent()`를 부르면 10분의 일이 돌아요.

![[33-01_how-far.svg]]

본문에서 중단해도 시계가 움직여요. 4절의 `retrying`처럼 중단 함수를 바로 부르면 손으로 옮길 일이 없어요. 세 함수는 **`launch`해 둔 일을 중간에 들여다볼 때** 써요.

## 6. 내부에서는

![[33-01_queue.svg]]

[[28-06_디스패처_내부_동작|28-06]]의 디스패처는 할 일을 줄에 넣고 꺼냈어요. 테스트 스케줄러는 그 줄에 **시각**을 붙인 것이에요. `delay(1000)`은 "지금부터 1000 뒤에 나를 깨워 줘"라는 일을 줄에 넣고 중단하는 것이 전부예요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 · kotlinx.coroutines 1.11.0 — [`TestCoroutineScheduler.kt`](https://github.com/Kotlin/kotlinx.coroutines/blob/1.11.0/kotlinx-coroutines-test/common/src/TestCoroutineScheduler.kt)
> 할 일은 힙에 들어 있고 시각, 그다음 들어온 차례로 정렬돼요. 하나를 꺼낼 때마다 `currentTime`을 그 일의 시각으로 바꾸고 실행해요. `advanceTimeBy`는 목표 시각보다 **작은** 것만 꺼내서 3번 같은 결과가 나와요.

### 뒤에서 도는 일은 따로 띄워요

초안을 30초마다 저장하는 코루틴은 끝나지 않아요. 본문에서 그냥 `launch`하면 `runTest`가 영영 기다리다 60초 뒤에 실패해요.

**코드: 끝나지 않는 일이에요**

```kotlin title="Waiting.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/testing/Waiting.kt#save-every"
/** period마다 저장한다. 스코프가 취소될 때까지 끝나지 않는다 */
fun CoroutineScope.saveEvery(period: Duration, save: suspend () -> Unit): Job = launch {
    while (true) {
        delay(period)
        save()
    }
}
```

**코드: `backgroundScope`에서 띄우면 테스트가 끝날 때 취소돼요**

```kotlin title="WaitingTest.kt" snippet="_examples/concurrency/src/commonTest/kotlin/conc/testing/WaitingTest.kt#background"
@Test
fun savesEveryThirtySeconds() = runTest {
    var saved = 0
    backgroundScope.saveEvery(30.seconds) { saved++ }
    advanceTimeBy(95.seconds)
    assertEquals(3, saved)
}
```

`advanceUntilIdle()`은 이런 뒤편 일만 남으면 멈춰요. 그래서 위의 테스트는 `advanceTimeBy`로 시간을 정해 줘요.

## 7. 다른 개념과의 관계

- [[33-02_테스트_디스패처]]: 가상 시계를 모르는 디스패처로 건너가면 진짜로 기다려요.
- [[27-03_타임아웃과_자원_정리]]: `withTimeout`도 가상 시계를 따라요. 30초 타임아웃을 바로 시험해요.
- [[32-01_코루틴의_경쟁_조건]]: 스레드가 하나라 여러 스레드의 사고는 안 보여요. 그것은 [[33-05_Lincheck로_동시성_검증|33-05]]의 일이에요.

## 8. 실전 판단 기준과 대안

| 시험할 것 | 방법 |
|---|---|
| 중단 함수의 결과와 걸린 시간 | 그냥 부르고 `currentTime` |
| `launch`해 둔 일의 중간 모습 | `runCurrent`, `advanceTimeBy` |
| `launch`해 둔 일을 다 끝낸 뒤 | `advanceUntilIdle` |
| 끝나지 않는 일 | `backgroundScope`와 `advanceTimeBy` |
| 진짜 시간이 필요한 성능 | `runTest`가 아니라 벤치마크 |

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: `launch` 바로 다음 줄에서 결과를 확인해요
> `launch { saved++ }` 다음 줄의 `saved`는 아직 0이에요. `join`하거나 `runCurrent()`를 부른 다음에 확인해요.

- **"`runTest`는 `runBlocking`과 같고 빠르기만 하다"**: 부모 없는 코루틴의 예외까지 모아서 실패로 만들어요. 놓친 오류가 드러나요.
- **"`delay`는 어디서든 건너뛴다"**: 가상 시계를 쓰는 디스패처에서만이에요. `withContext(Dispatchers.Default)` 안의 200ms는 진짜로 200ms예요.
- **"60초는 가상 시간이다"**: 진짜 시간이에요. 가상으로 1년을 기다려도 괜찮아요.

## 10. 주의점 — 성능·안전성·유지보수

- **안전성**: JS에서 `runTest`는 `Promise`를 돌려줘요. 결과를 바로 돌려주고, 테스트 하나에서 두 번 부르거나 뒤에 다른 코드를 두지 않아요. `= runTest { }`로 쓰면 저절로 지켜져요.
- **유지보수**: 시계 숫자를 테스트마다 적으면 정책을 바꿀 때 모두 고쳐야 해요. 시간이 약속인 테스트에서만 `currentTime`을 확인해요.
- **성능**: 테스트가 정말로 몇 초씩 걸리면 어딘가 진짜 디스패처가 남아 있다는 신호예요.

## 11. 확인 문제

1. `launch { delay(1.seconds) }`와 `launch { delay(3.seconds) }`를 띄우고 `advanceUntilIdle()`을 불렀어요. `currentTime`은 얼마인가요?
2. `backgroundScope.saveEvery(30.seconds)`를 띄우고 `advanceTimeBy(30.seconds)`를 불렀어요. 몇 번 저장됐나요?
3. 자식이 던진 예외를 본문에서 잡지 않았는데 단언은 모두 맞았어요. 테스트는 통과하나요?

> [!example]- 🧩 정답과 해설
> 1. 3000이에요. 둘은 겹쳐서 기다리므로 더하지 않아요.
> 2. 0번이에요. 딱 30초의 일은 남아 있어요. `runCurrent()`를 더 부르면 1번이 돼요.
> 3. 아니요. `runTest`가 마지막에 그 예외로 실패해요.

## 12. 핵심 정리

`runTest`는 코루틴을 가상 시계로 돌려서 기다림을 건너뛰어요. 얼마나 쉬었는지는 `currentTime`으로 확인하고, `launch`한 일의 중간은 `runCurrent`와 `advanceTimeBy`로 들여다봐요. `advanceTimeBy`는 딱 그 시각의 일은 남겨 둬요. 끝나지 않는 일은 `backgroundScope`에서 띄워요.

## 이 개념이 쓰이는 코틀린 노트

- [[33-02_테스트_디스패처]]
- [[33-03_Flow_테스트]]
- [[33-99_코루틴_테스트와_디버깅_복습]]
