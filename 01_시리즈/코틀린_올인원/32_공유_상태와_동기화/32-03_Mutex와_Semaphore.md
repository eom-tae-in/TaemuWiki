---
id: "32-03"
title: Mutex와 Semaphore
part: "[[32-00_공유_상태와_동기화_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[32-01_코루틴의_경쟁_조건]]"
related:
  - "[[27-01_협력적_취소]]"
  - "[[31-05_채널과_Flow_선택_기준]]"
  - "[[32-04_스레드_가두기와_액터_패턴]]"
aliases: [Mutex, Semaphore, withLock, withPermit, 상호 배제, 세마포어, 재진입]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/sharing/Locks.kt
  - _examples/concurrency/src/commonMain/kotlin/conc/sharing/Wallets.kt
  - _examples/concurrency/src/compileErrors/kotlin/conc/internals/SuspensionPointErrors.kt
viz: [conc-race-and-mutex]
sources:
  - coroutines-api:Mutex
  - coroutines-api:Mutex-withLock
  - coroutines-api:Semaphore
  - coroutines-api:limitedParallelism
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/coroutines]
---

# 32-03. Mutex와 Semaphore — 기다리는 동안 스레드를 놓아주는 자물쇠

> **한 줄 요약**: `Mutex`는 한 번에 한 코루틴만, `Semaphore`는 한 번에 `n`개만 들여보내고, 기다리는 코루틴은 스레드를 붙잡지 않고 중단해요.

![[32-03_one-key.svg]]

- 확인과 바꾸기 사이에 **중단이 있으면** `mutex.withLock { }`으로 통째로 묶어요.
- `Mutex`는 **재진입할 수 없어요.** 쥔 채로 또 잠그면 영영 기다려요.
- "동시에 몇 개까지"는 `Semaphore`예요. `limitedParallelism`은 중단한 코루틴을 세지 않아요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 원자적 연산으로 값 하나를 바꿨어요. 중간에 기다려야 하는 일은 못 지켰어요.
> **이 노트**는 1000점 지갑을 고쳐요. 확인하고, 가게에 묻고, 빼는 세 걸음을 한 덩어리로 묶어요.
> **다음**은 자물쇠 대신 만지는 자리를 한 곳으로 모으는 [[32-04_스레드_가두기와_액터_패턴|가두기와 액터]]예요.
>
> 이 노트의 목표
> 1. 중단이 들어 있는 임계 구역을 안전하게 묶을 수 있어요.
> 2. `Mutex`가 스스로 멈추는 두 가지 실수를 피할 수 있어요.
> 3. 동시에 하는 일의 수를 정확히 제한할 수 있어요.
>
> 읽는 시간 약 18분 · 회독 레벨 2

## 1. 왜 필요할까

자바의 `synchronized`로 지갑을 묶으려 했더니 컴파일되지 않아요.

**코드: 잠근 채로 중단할 수 없어요**

```kotlin title="SuspensionPointErrors.kt" snippet="_examples/concurrency/src/compileErrors/kotlin/conc/internals/SuspensionPointErrors.kt#critical-section"
private val lock = Any()

suspend fun pauseWhileLocked(pauser: Pauser) {
    synchronized(lock) {
        pauser.pause() // ❌ 컴파일 오류(SUSPENSION_POINT_INSIDE_CRITICAL_SECTION)
    }
}
```

`synchronized`의 자물쇠는 **스레드**가 쥐어요. 코루틴은 중단했다가 다른 스레드에서 깨어날 수 있으니, 잠근 스레드와 푸는 스레드가 달라져요. 그래서 컴파일러가 막아요. 코루틴에게는 코루틴의 자물쇠가 필요해요.

## 2. 직관

- **`Mutex`는 화장실 열쇠 하나**예요. 쥔 사람만 들어가고, 나머지는 온 차례대로 기다려요.
- **`Semaphore`는 놀이기구의 안전 조끼 두 벌**이에요. 두 명까지 타고, 한 명이 내려 조끼를 돌려주면 다음 사람이 타요.

기다리는 사람은 문 앞에 서 있지 않아요. 진동벨을 받아 가서 딴 일을 하다가, 차례가 되면 불려 와요. 스레드가 놀지 않는다는 뜻이에요.

## 3. 정확한 정의

```kotlin fragment
val answer = mutex.withLock { /* 한 번에 하나만 */ }
val file = semaphore.withPermit { /* 한 번에 n개까지 */ }
```

> [!quote] 📜 명세 — [`Mutex`](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.sync/-mutex/)
> 잠김과 풀림의 두 상태가 있어요. 재진입할 수 없어서, 지금 쥐고 있는 바로 그 코루틴이 `lock`을 불러도 중단돼요. 공평해서 기다린 차례대로 깨어나요. `lock`은 취소할 수 있고, 기다리다 취소되면 `CancellationException`이 나요.

> [!quote] 📜 명세 — [`Semaphore`](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.sync/-semaphore/)
> 허가의 수를 관리해요. `acquire`는 허가를 하나 가져가거나 생길 때까지 중단하고, `release`는 하나를 돌려줘요. 온 차례를 지켜요. 허가가 하나인 `Semaphore`는 사실상 `Mutex`예요.

![[32-03_block-or-suspend.svg]]

> [!tip] 🧩 비유가 깨지는 지점
> 열쇠를 쥔 사람은 자기가 쥔 줄 알아요. `Mutex`는 **누가** 쥐었는지 묻지 않아요. 쥔 코루틴이 또 달라고 해도 똑같이 줄을 세워요.

## 4. 가장 작은 예제

**코드: 확인부터 빼기까지 한 덩어리로 묶어요**

```kotlin title="Wallets.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/sharing/Wallets.kt#locked-wallet"
class LockedWallet(points: Int) : Wallet {
    private val mutex = Mutex()
    override var points = points
        private set

    override suspend fun spend(price: Int): Boolean = mutex.withLock {
        if (points < price) return false
        askShop()
        points -= price
        true
    }
}
```

1000점으로 커피와 케이크를 함께 사 봤어요. `커피: 샀어요`, `케이크: 포인트가 모자라요`, 남은 포인트 300이에요. `withLock`은 인라인 함수라서 안에서 `return`도, 중단도 할 수 있고, 어떻게 나가든 `finally`에서 풀어 줘요.

## 5. 실행 과정 따라가기

자물쇠가 막는 것은 **순서가 섞이는 것**이에요. 셋째 시나리오에서 B가 문 앞에서 멈추는 자리를 봐요. 그림의 `synchronized`는 B의 스레드를 세우고, `Mutex`라면 B의 코루틴만 중단해요.

> [!viz] V27 · 경쟁 조건과 Mutex
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/conc-race-and-mutex/)
> **학습 목표**: value++가 읽기·더하기·쓰기 세 단계라는 것을 알고, 두 흐름이 겹치는 순서를 바꿔 가며 언제 더한 것이 사라지는지 예측하고, 락이 그 사이에 끼어드는 것을 막는 까닭을 설명할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 3개 · 16단계)
> > **① A가 다 끝내고 B가 해요** — 운이 좋은 순서예요. 테스트에서 대개 이렇게 돌아가서 사고를 못 봐요.
> > 1. 방문자 수는 10이에요. 스레드 A와 B가 한 번씩 increment()를 부르려고 해요. (Races.kt 15행)
> > 2. A가 value를 읽어 10을 가져와요. (Races.kt 16행)
> > 3. A가 1을 더해 11을 적어요. 여기까지 아무도 끼어들지 않았어요. (Races.kt 16행)
> > 4. 이제 B 차례예요. B는 11을 읽어요. (Races.kt 16행)
> > 5. B가 12를 적어요. 두 번 더해서 12, 맞는 답이에요. 순서가 겹치지 않았을 뿐, 코드가 안전해서가 아니에요. (Races.kt 16행)
> >
> > **② A가 읽은 직후에 B가 끼어들어요** — 두 번 더했는데 11이에요. 이것을 갱신 손실이라고 해요.
> > 1. 같은 코드, 같은 시작이에요. value는 10이에요. (Races.kt 15행)
> > 2. A가 10을 읽었어요. 아직 적지는 않았어요. (Races.kt 16행)
> > 3. 여기서 운영체제가 A를 멈추고 B를 돌려요. B도 10을 읽어요. A가 더한 11은 아직 힙에 없으니까요. (Races.kt 16행)
> >     - 🔮 A가 10을 읽은 직후에 B로 바뀌었어요. B가 읽는 값은 얼마일까요? → **10**. A는 읽기만 했고 아직 쓰지 않았어요. 힙의 value는 그대로 10이에요.
> > 4. B가 11을 적고 끝나요. (Races.kt 16행)
> > 5. A가 깨어나 멈췄던 자리부터 이어 가요. 예전에 읽은 10에 1을 더해 11을 적어요. B가 더한 것이 사라졌어요. (Races.kt 16행)
> >     - 🔮 깨어난 A는 무엇을 적을까요? → **11. 아까 읽은 10에 1을 더해요**. A는 value를 다시 읽지 않아요. 멈추기 전에 읽어 둔 10으로 계산해요.
> >
> > **③ 락을 걸고 같은 자리에서 끼어들어요**
> > 1. 이번에는 세 단계를 synchronized로 묶었어요. 열쇠는 하나이고 지금 비어 있어요. (Races.kt 52행)
> > 2. A가 열쇠를 쥐고 들어가 10을 읽어요. (Races.kt 52행)
> > 3. 운영체제가 B로 바꿔도 B는 문 앞에서 막혀요. 읽지도 못해요. (Races.kt 52행)
> >     - 🔮 A가 락 안에서 멈춘 사이 B로 바뀌었어요. B는 어떻게 될까요? → **락이 빌 때까지 기다려요**. 락은 스레드를 멈추지 않게 하는 것이 아니라, 락을 쥔 쪽이 끝날 때까지 다른 쪽이 못 들어오게 해요.
> > 4. A가 이어서 11을 적고 열쇠를 돌려놓아요. (Races.kt 52행)
> > 5. B가 열쇠를 쥐고 들어가 11을 읽어요. 최신 값이에요. (Races.kt 52행)
> > 6. B가 12를 적어요. 언제 끼어들어도 답이 같아요. (Races.kt 52행)
> >
> > 시나리오를 고르는 것은 "운영체제가 언제 바꿀지"를 대신 정하는 일이에요. 단계는 손으로 나눈 개념 모델이고, 읽기·더하기·쓰기로 나뉜다는 근거는 VisitorCounter.increment의 바이트코드(getfield, iadd, putfield)예요. 사라지는 덧셈은 ThreadBasicsTest가 순서를 고정해 재현해요.

## 6. 내부에서는

### 취소돼도 열쇠는 돌아와요

**코드: 쥔 사람과 기다리던 사람을 취소해요**

```kotlin title="Locks.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/sharing/Locks.kt#cancel"
suspend fun cancelHolderAndWaiter(log: MutableList<String>) = coroutineScope {
    val key = Mutex()
    suspend fun use(name: String) = key.withLock {
        log += "$name 들어감"
        delay(300.milliseconds)
        log += "$name 나옴"
    }
    val holder = launch { use("민지") }
    val waiter = launch { use("준호") }
    launch { use("서연") }
    delay(50.milliseconds)
    waiter.cancel()
    delay(50.milliseconds)
    holder.cancel()
}
```

**결과: 다음 차례가 멈추지 않고 이어져요**

```text fragment
0ms    민지 들어감
50ms   준호가 기다리다 취소됨
100ms  민지가 쥔 채 취소됨 → 바로 서연 들어감
400ms  서연 나옴
```

준호는 줄에서 빠지고, 민지의 열쇠는 `withLock`의 `finally`가 풀어서 서연에게 갔어요. `lock()`과 `unlock()`을 따로 부르면 이 정리를 직접 해야 해요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 · kotlinx.coroutines 1.11.0 — [`Mutex.kt`](https://github.com/Kotlin/kotlinx.coroutines/blob/1.11.0/kotlinx-coroutines-core/common/src/sync/Mutex.kt)
> `MutexImpl`은 허가가 하나인 `SemaphoreAndMutexImpl`을 물려받아요. 두 도구가 같은 대기 줄을 써요. 비어 있으면 원자적 연산 한 번으로 지나가고, 차 있을 때만 이어 갈 자리를 줄에 넣고 중단해요.

## 7. 다른 개념과의 관계

### 동시에 하는 일의 수를 막아요

![[32-03_two-permits.svg]]

**코드: 파일 넷을 둘씩 내려받아요**

```kotlin title="Locks.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/sharing/Locks.kt#downloads"
suspend fun download(file: Int, log: MutableList<String>) {
    log += "$file 시작"
    delay(100.milliseconds)
    log += "$file 끝"
}

suspend fun downloadWithPermits(log: MutableList<String>) = coroutineScope {
    val permits = Semaphore(2)
    for (file in 1..4) launch { permits.withPermit { download(file, log) } }
}
```

**코드: 디스패처로 줄이면 막히지 않아요**

```kotlin title="Locks.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/sharing/Locks.kt#parallelism"
suspend fun downloadOnTwoThreads(dispatcher: CoroutineDispatcher, log: MutableList<String>) =
    withContext(dispatcher.limitedParallelism(2)) {
        for (file in 1..4) launch { download(file, log) }
    }
```

앞의 것은 200ms가 걸려요. 뒤의 것은 넷이 0ms에 함께 시작해 100ms에 모두 끝나요. `limitedParallelism(2)`는 **지금 실행 중인** 코루틴만 세는데, 응답을 기다리는 코루틴은 중단해 있거든요.

- [[31-05_채널과_Flow_선택_기준]]: 목록을 `n`개씩 처리하고 끝난다면 `flatMapMerge(n)`도 같은 일을 해요.

## 8. 실전 판단 기준과 대안

| 하고 싶은 일 | 고를 것 |
|---|---|
| 확인, 중단, 바꾸기를 묶기 | `Mutex` |
| 서버에 한꺼번에 가는 요청 수 줄이기 | `Semaphore(n)` |
| 스레드를 막는 일의 수 줄이기 | `limitedParallelism(n)` |
| 중단 없이 짧게 여러 값 바꾸기 (JVM) | `synchronized`도 좋아요 |
| 숫자 하나 바꾸기 | 원자적 연산 |

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 잠근 함수가 잠그는 함수를 불러요
> 자바의 자물쇠는 같은 스레드가 또 들어갈 수 있어서 이런 코드가 돌아갔어요. `Mutex`로 바꾸면 자기 자신을 기다리며 멈춰요. 오류도, 로그도 없어요.

**코드: `addAll`이 `add`를 불러 영영 기다려요**

```kotlin title="Locks.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/sharing/Locks.kt#reentrant"
class Notebook {
    private val mutex = Mutex()
    private val lines = mutableListOf<String>()

    suspend fun add(line: String) = mutex.withLock { lines += line }

    suspend fun addAll(new: List<String>) = mutex.withLock {
        for (line in new) add(line)
    }
}

suspend fun stuck(): Boolean = withTimeoutOrNull(1000.milliseconds) { Notebook().addAll(listOf("가")) } == null
```

**코드: 잠그는 함수와 일하는 함수를 나눠요**

```kotlin title="Locks.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/sharing/Locks.kt#split"
class SafeNotebook {
    private val mutex = Mutex()
    private val lines = mutableListOf<String>()

    suspend fun add(line: String) = mutex.withLock { addLocked(line) }

    suspend fun addAll(new: List<String>) = mutex.withLock { new.forEach(::addLocked) }

    suspend fun all(): List<String> = mutex.withLock { lines.toList() }

    private fun addLocked(line: String) {
        lines += line
    }
}
```

`addLocked`는 `private`이고 이름이 "이미 잠근 뒤에 불러요"를 말해요. 공개된 함수만 잠가요.

어디서 멈추는지 찾을 때는 주인을 적어요. 같은 주인이 또 잠그면 기다리는 대신 예외가 나요.

**코드: 주인을 적으면 바로 알려 줘요**

```kotlin title="Locks.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/sharing/Locks.kt#owner"
suspend fun lockTwiceWithOwner(): String {
    val mutex = Mutex()
    val me = "민지"
    mutex.lock(me)
    return try {
        mutex.lock(me)
        "또 잠갔어요"
    } catch (e: IllegalStateException) {
        "이미 쥐고 있어요"
    }
}
```

### 그 밖의 오해

- **"읽기만 하는 함수는 안 잠가도 된다"**: 쓰는 쪽이 여러 값을 바꾸는 중간을 볼 수 있어요. `all()`처럼 읽을 때도 잠그고, 안의 목록 대신 **베낀 것**을 돌려줘요.
- **"`Mutex`를 함수 안에서 만들었다"**: 부를 때마다 새 자물쇠라 아무도 막지 않아요. 지킬 값과 같은 곳, 곧 클래스의 프로퍼티로 둬요.

## 10. 주의점 — 성능·안전성·유지보수

- **짧게 쥐어요**: 쥔 채로 네트워크를 기다리면 모두가 그만큼 기다려요. 지갑 예제는 한 사람의 지갑이라 괜찮았어요. 가게 전체의 자물쇠였다면 손님이 한 명씩만 결제해요. 줄이는 방법은 [[32-99_공유_상태와_동기화_복습|복습]]의 예매 창구에서 봐요.
- **여러 개를 쥘 때는 차례를 정해요**: 서로 다른 차례로 두 `Mutex`를 쥐면 코루틴끼리도 교착 상태가 돼요.
- **허가를 되돌려 받는 자리에서 또 달라고 하지 않아요**: `Semaphore(2)` 안에서 같은 허가를 또 얻는 코루틴이 둘이면 모두 멈춰요.
- **아주 잦은 짧은 일에는 비싸요**: 십만 번 더하는 데 원자적 연산은 약 4.5ms, `Mutex`는 약 150ms였어요(JDK 21, Apple M1).

## 11. 확인 문제

1. `mutex.withLock { points -= price }` 앞에서 `if (points < price) return false`를 확인해요. 안전한가요?
2. 번역 서버가 "동시에 다섯 건까지"를 요구해요. `Dispatchers.IO.limitedParallelism(5)`로 지킬 수 있나요?
3. 잠근 채로 `delay(5000)`을 하는 코루틴을 취소하면 다음 사람은 언제 들어가나요?

> [!example]- 🧩 정답과 해설
> 1. 아니요. 확인이 밖에 있어서 둘 다 통과한 뒤 차례로 빼요. 확인도 안으로 옮겨요.
> 2. 중단하는 방식의 HTTP 클라이언트라면 못 지켜요. 기다리는 요청을 세지 않아요. `Semaphore(5)`를 써요. 스레드를 막는 클라이언트라면 지켜져요.
> 3. 곧바로예요. `delay`가 취소에 반응하고 `withLock`의 `finally`가 풀어 줘요.

## 12. 핵심 정리

확인과 바꾸기 사이에 중단이 있으면 `Mutex`로 통째로 묶고, 풀기는 `withLock`에 맡겨요. `Mutex`는 재진입할 수 없으니 잠그는 함수와 일하는 함수를 나눠요. 동시에 하는 일의 수는 `Semaphore`로 막고, `limitedParallelism`은 스레드를 막는 일에만 써요. 자물쇠는 짧게, 여러 개면 정해 둔 차례로 쥐어요.

## 이 개념이 쓰이는 코틀린 노트

- [[32-99_공유_상태와_동기화_복습]]
- [[34-03_블로킹_코드와_입출력_다루기]]
