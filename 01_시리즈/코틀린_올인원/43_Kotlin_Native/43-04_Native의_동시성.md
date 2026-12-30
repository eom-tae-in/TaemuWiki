---
id: "43-04"
title: Native의 동시성
part: "[[43-00_Kotlin_Native_지도]]"
type: concept
level: 3
scope: platform
platforms: [native]
stability: stable
since: "1.7.20"
prereq:
  - "[[26-02_디스패처와_withContext]]"
  - "[[32-01_코루틴의_경쟁_조건]]"
  - "[[43-03_Native_메모리_관리]]"
related:
  - "[[28-06_디스패처_내부_동작]]"
  - "[[38-02_atomicfu_라이브러리]]"
  - "[[41-05_JS에서의_코루틴]]"
aliases: [네이티브 스레드, 네이티브 Worker, 객체 얼리기, 메인 큐, main queue, native-mt]
examples:
  - _examples/native-lab/threads/src/nativeMain/kotlin/Counter.kt
  - _examples/native-lab/threads/src/nativeMain/kotlin/Main.kt
  - _examples/native-lab/threads/src/nativeTest/kotlin/TicketsTest.kt
sources:
  - kotlin-docs:native-migration-guide
  - kotlin-docs:native-memory-manager
  - kotlin-docs:native-arc-integration
  - kotlin-api:kotlin.concurrent.Volatile
checked_kotlin: "2.5.0"
checked_on: 2026-12-30
status: review
tags: [kotlin/native, kotlin/coroutines]
---

# 43-04. Native의 동시성 — JVM에서 배운 대로 하되, 메인만 조심해요

> **한 줄 요약**: 지금의 네이티브는 **여러 스레드가 객체를 그냥 나눠 써요**. 코루틴도, 동시에 고칠 때의 위험도, 고치는 법도 JVM과 같아요.

![[43-04_where.svg]]

- `Dispatchers.Default`와 `Dispatchers.IO`는 정말로 여러 스레드에서 돌아요.
- `Dispatchers.Main`은 메인 줄을 돌려 주는 사람이 있어야 움직여요. 터미널 도구와 테스트에는 없어요.
- "객체를 얼려야 한다"는 글은 예전 이야기예요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 객체가 [[43-03_Native_메모리_관리|모두가 함께 쓰는 힙]]에 있는 것을 봤어요.
> **이 노트**는 그 객체를 여러 스레드가 만질 때를 다뤄요.
> **다음**은 코틀린 밖으로 나가 [[43-05_C_상호운용(cinterop)|C 라이브러리]]를 불러요.
>
> 이 노트의 목표
> 1. 네이티브에서 코루틴이 어느 스레드에서 도는지 말할 수 있어요.
> 2. 값을 잃어버리는 코드를 알아보고 고칠 수 있어요.
> 3. 인터넷의 옛 글을 걸러 읽을 수 있어요.
>
> 읽는 시간 약 14분 · 회독 레벨 3

## 1. 왜 필요할까

아이폰용 코드를 찾아보다 이런 글을 만나요. "Kotlin/Native에서는 객체를 `freeze()`해야 스레드 사이로 넘길 수 있다." 그대로 따라 했더니 폐기된 함수라는 경고만 나와요.

규칙이 바뀌었는데 글은 남아 있어요. 지금의 규칙을 알아야 필요 없는 일을 안 하고, 정작 필요한 일을 빠뜨리지 않아요.

## 2. 직관

매표소의 판매 기록판을 떠올려요.

- 예전에는 기록판을 유리 상자에 넣고 잠가야 여러 명이 볼 수 있었어요. 볼 수만 있고 고칠 수는 없었어요.
- 지금은 기록판이 그냥 벽에 걸려 있어요. 누구나 읽고 고쳐요.
- 대신 두 사람이 같은 숫자를 보고 동시에 "하나 더"를 적으면 한 장이 사라져요.

> [!tip] 🧩 비유가 깨지는 지점
> 사람은 옆 사람을 보고 기다려요. 스레드는 서로를 못 봐요. 차례를 지키게 하는 장치를 코드에 넣어야 해요.

## 3. 정확한 정의

- 객체는 어느 스레드에서나 읽고 고칠 수 있어요. 따로 할 일이 없어요.
- 같은 값을 동시에 고치면 **경쟁 조건(race condition)이** 생겨요. JVM과 같은 문제예요.
- 디스패처가 쓰는 스레드는 운영체제마다 달라요.

| 디스패처 | 맥과 아이폰 | 리눅스와 윈도우 |
|---|---|---|
| `Default` | 시스템의 전역 큐 | 스레드 묶음 |
| `Main` | 메인 큐 | 따로 만든 스레드 하나 |
| `newSingleThreadContext(…)` | 새 스레드 하나 | 새 스레드 하나 |

> [!info] 🍎 플랫폼: Native — [새 메모리 관리자로 옮기기](https://kotlinlang.org/docs/native-migration-guide.html)
> 코루틴, 채널, Flow가 스레드의 경계를 자유롭게 넘어요. `kotlinx.coroutines` 1.6.0 이상을 쓰고, 이름에 `native-mt`가 붙은 버전은 쓰지 말라고 해요.

## 4. 가장 작은 예제

**코드: 여덟 가지 일을 시키고, 돈 스레드의 번호를 모아요.**

```kotlin title="Main.kt" snippet="_examples/native-lab/threads/src/nativeMain/kotlin/Main.kt#where"
fun where() = runBlocking {
    val main = threadId()
    val threads = List(8) { async(Dispatchers.Default) { sleep(1u); threadId() } }.awaitAll().toSet()
    println("Default: 스레드 ${threads.size}개, 메인 포함? ${main in threads}")
    println("IO: 메인인가? ${withContext(Dispatchers.IO) { threadId() } == main}")
}
```

**결과: 스레드 여덟 개가 나눠 일했어요.**

```text title="threads.kexe where"
Default: 스레드 8개, 메인 포함? false
IO: 메인인가? false
```

`sleep(1u)`은 스레드를 1초 붙잡는 C 함수예요. 일부러 붙잡아서 다른 스레드가 나오게 했어요. `runBlocking`과 `async`를 쓰는 법은 JVM과 한 글자도 다르지 않아요.

## 5. 실행 과정 따라가기

네 코루틴이 표를 10만 장씩, 모두 40만 장 팔아요.

**코드: 그냥 더하는 숫자와 원자적으로 더하는 숫자예요.**

```kotlin title="Counter.kt" snippet="_examples/native-lab/threads/src/nativeMain/kotlin/Counter.kt#counter"
class Tickets {
    var plain = 0
    val safe = AtomicInt(0)
}

suspend fun sell(tickets: Tickets) = coroutineScope {
    repeat(4) {
        launch(Dispatchers.Default) {
            repeat(100_000) {
                tickets.plain++
                tickets.safe.incrementAndFetch()
            }
        }
    }
}
```

**결과: 세 번 돌렸어요. 왼쪽은 매번 틀리고 매번 달라요.**

```text title="threads.kexe count"
그냥 더하기 258464, 원자적 400000 (31.532083ms)
그냥 더하기 265455, 원자적 400000 (32.951125ms)
그냥 더하기 297837, 원자적 400000 (27.941667ms)
```

![[43-04_race.svg]]

`plain++`는 읽고, 더하고, 적는 세 걸음이에요. 두 스레드가 같은 숫자를 읽으면 하나가 사라져요. 오류도 경고도 없어요. 까닭과 고치는 법 전체는 [[32-01_코루틴의_경쟁_조건|공유 상태 노트]]에 있고, 그대로 통해요.

## 6. 내부에서는

아이폰 앱에서 가장 자주 만나는 차이는 `Dispatchers.Main`이에요.

![[43-04_main-line.svg]]

**코드: 메인에 일을 맡기고 1초를 기다려 봐요.**

```kotlin title="Main.kt" snippet="_examples/native-lab/threads/src/nativeMain/kotlin/Main.kt#main-queue"
fun mainQueue() = runBlocking {
    val job = CoroutineScope(Dispatchers.Main).launch { println("메인에서 했어요") }
    delay(1.seconds)
    println("1초 기다린 뒤 끝났나요? ${job.isCompleted}")
    CFRunLoopRunInMode(kCFRunLoopDefaultMode, 0.1, false)
    println("메인 줄을 돌린 뒤 끝났나요? ${job.isCompleted}")
}
```

**결과: 줄을 돌려 주기 전에는 아무 일도 안 일어나요.**

```text title="threads.kexe main"
1초 기다린 뒤 끝났나요? false
메인에서 했어요
메인 줄을 돌린 뒤 끝났나요? true
```

`CFRunLoopRunInMode`는 "메인 줄에 쌓인 일을 잠깐 처리해 주세요"라는 애플의 함수예요. 화면이 있는 앱에서는 화면 틀이 쉬지 않고 이 일을 해 줘요. 터미널 도구에는 그럴 사람이 없어요.

> [!warning] ⚠️ 함정: 테스트가 끝나지 않아요
> 코틀린의 단위 테스트에서도 메인 줄을 돌려 주는 사람이 없어요. `withContext(Dispatchers.Main)`이 든 코드를 테스트하면 끝없이 기다려요. `withTimeoutOrNull`로 감싸도 소용없었어요. 이 노트를 쓰며 그렇게 해 봤더니 프로그램이 2분 넘게 안 끝나 직접 꺼야 했어요. [[33-02_테스트_디스패처|`Dispatchers.setMain`]]으로 바꿔치기해요.

## 7. 다른 개념과의 관계

- **[[41-05_JS에서의_코루틴|JS의 코루틴]]**: 거기는 스레드가 하나라 표를 잃어버리지 않아요. 같은 공통 코드가 네이티브에서는 틀릴 수 있어요.
- **[[32-02_원자적_연산_API와_선택_기준|원자적 연산]]**: `kotlin.concurrent.atomics`는 공통 코드에서 써요. 플랫폼마다 따로 적지 않아요.
- **`Worker`**: 코루틴보다 먼저 있던 네이티브만의 스레드 도구예요.

**코드: 옛 코드를 읽을 때 만나는 모양이에요.**

```kotlin title="Main.kt" snippet="_examples/native-lab/threads/src/nativeMain/kotlin/Main.kt#worker"
fun worker() {
    val kitchen = Worker.start(name = "주방")
    val latte = kitchen.execute(TransferMode.SAFE, { "라떼" }) { "$it 나왔어요" }
    println(latte.result)
    kitchen.requestTermination().result
}
```

`ObsoleteWorkersApi`라는 표시가 붙어 있어요. 새 코드에서는 디스패처를 써요.

## 8. 실전 판단 기준과 대안

| 하려는 것 | 고를 것 |
|---|---|
| 무거운 계산 | `Dispatchers.Default` |
| 파일, 막히는 C 함수 | `Dispatchers.IO` |
| 숫자 하나를 함께 고치기 | `AtomicInt` |
| 여러 값을 묶어 고치기 | [[32-03_Mutex와_Semaphore\|`Mutex`]]나 한 코루틴에게 맡기기 |
| 화면 고치기 | `Dispatchers.Main`. Swift에서 받으면 `@MainActor` |

네이티브에서 `Dispatchers.IO`는 확장 프로퍼티라 `import kotlinx.coroutines.IO`를 따로 적어요. JVM 코드를 옮기다 "IO를 못 찾는다"는 오류가 나면 이것이에요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "네이티브는 스레드마다 메모리가 따로다."** 옛 관리자의 이야기예요.

![[43-04_history.svg]]

> [!note]- 🕰️ 버전별 변화 (1.9.20까지)
> 1.7.20 전에는 얼리지 않은 객체를 다른 스레드에서 만지면 `IncorrectDereferenceException`이 났어요. 얼린 객체를 고치면 `InvalidMutabilityException`이 났어요. 지금 `freeze`는 폐기됐고 아무 일도 하지 않아요. 이 이름들이 보이면 지워도 되는 코드예요.

**오해 2 — "다른 스레드에서 난 오류는 그 스레드만 멈춘다."** 그렇지 않아요.

**코드: 주방에서 난 오류를 아무도 안 받아요.**

```kotlin title="Main.kt" snippet="_examples/native-lab/threads/src/nativeMain/kotlin/Main.kt#uncaught"
fun uncaught() {
    val kitchen = Worker.start(name = "주방")
    kitchen.executeAfter(0L) { error("우유가 없어요") }
    sleep(1u)
    println("가게는 계속 열려 있어요")
}
```

**결과: "가게는 계속 열려 있어요"가 안 나와요. 스택은 줄였어요.**

```text title="threads.kexe uncaught"
Uncaught Kotlin exception: kotlin.IllegalStateException: 우유가 없어요
    at 0   threads.kexe   kfun:uncaught$1.invoke#internal + 103
종료 코드 134
```

JVM에서는 그 스레드만 끝나고 나머지는 계속 돌아요. 네이티브는 **프로그램 전체를 끝내요.** 아이폰 앱이라면 앱이 꺼져요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 원자적 더하기도 여러 스레드가 몰리면 서로 기다려요. 각자 세고 마지막에 합치는 편이 가벼울 때가 많아요.
- **안전성**: 최상위 코루틴에는 [[27-06_CoroutineExceptionHandler_동작_조건|예외 처리기]]를 둬요. 받지 않은 예외 하나가 앱을 꺼요.
- **유지보수**: 최상위 프로퍼티는 그 파일을 처음 건드릴 때 만들어져요. "앱이 켜질 때 저절로 돈다"고 믿는 코드를 두지 않아요.

## 11. 확인 문제

1. 공통 코드의 `var count = 0`을 여러 코루틴이 더해요. JS 테스트는 늘 통과하는데 아이폰에서만 틀려요. 왜일까요?
2. 명령줄 도구에서 `withContext(Dispatchers.Main)`을 불렀더니 멈춰 있어요. 어떻게 고칠까요?
3. 2021년에 쓴 라이브러리가 `freeze()`를 불러요. 지금 무슨 일을 할까요?
4. 안드로이드에서는 멀쩡하던 백그라운드 오류가 아이폰에서는 앱을 꺼요. 무엇부터 볼까요?

> [!example]- 🧩 정답과 해설
> 1. JS는 스레드가 하나라 겹칠 수 없어요. 네이티브는 정말 여럿이 돌아요. `AtomicInt`로 바꾸거나 한 코루틴에게 맡겨요.
> 2. 도구에는 메인 줄을 돌릴 사람이 없어요. 화면이 없으니 `Dispatchers.Default`를 쓰거나 디스패처를 안 바꿔요.
> 3. 아무 일도 안 해요. 빼도 돼요. 더 새 버전이 있는지도 봐요.
> 4. 받지 않은 예외예요. 그 코루틴의 최상위에 예외 처리기가 있는지 봐요.

## 12. 핵심 정리

지금의 네이티브는 JVM처럼 객체를 스레드끼리 그냥 나눠 써요. 그래서 동시에 고치는 값은 원자적 연산이나 `Mutex`로 지켜야 해요. `Dispatchers.Main`은 앱의 메인 줄이 돌아야 움직이므로 터미널 도구와 테스트에서는 쓰지 않아요. 어느 스레드에서든 받지 않은 예외는 프로그램을 끝내요. `freeze`가 나오는 글은 1.7.20 전의 이야기예요.

> [!note]- 🔎 이 노트에서 확인한 방법
> M1 맥에서 2.5.0과 `kotlinx.coroutines` 1.11.0으로 돌렸어요. 잃어버린 표의 수와 스레드 수는 돌릴 때마다 달라요. 리눅스와 윈도우의 디스패처, 옛 예외의 이름은 공식 문서로 확인했어요. `Dispatchers.Main`의 실험은 맥의 명령줄 프로그램으로 했고, 아이폰 앱에서는 돌려 보지 않았어요.

## 이 개념이 쓰이는 코틀린 노트

- [[45-06_멀티플랫폼의_흔한_함정]] — 공통 코드가 한쪽에서만 틀릴 때
- [[43-06_Objective-C·Swift_상호운용]] — Swift의 `async`와 만나기
- [[45-03_iOS_앱_연동]] — 화면에 값을 보내기
