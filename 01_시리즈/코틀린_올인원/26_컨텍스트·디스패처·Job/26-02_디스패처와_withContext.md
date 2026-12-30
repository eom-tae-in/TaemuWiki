---
id: "26-02"
title: 디스패처와 withContext
part: "[[26-00_컨텍스트·디스패처·Job_지도]]"
type: concept
level: 2
scope: platform
platforms: [common, jvm, js, wasm, native]
stability: stable
prereq:
  - "[[26-01_코루틴_컨텍스트]]"
  - "[[04-06_스레드_풀과_스케줄링]]"
related:
  - "[[28-06_디스패처_내부_동작]]"
  - "[[33-02_테스트_디스패처]]"
  - "[[34-03_블로킹_코드와_입출력_다루기]]"
  - "[[62-04_Default_디스패처에서의_블로킹_호출]]"
aliases: [디스패처, dispatcher, CoroutineDispatcher, Dispatchers.Default, Dispatchers.IO, Dispatchers.Main, Dispatchers.Unconfined, withContext, limitedParallelism, 메인 안전성, main-safety]
examples:
  - _examples/concurrency/src/jvmMain/kotlin/conc/context/Threads.kt
  - _examples/concurrency/src/commonMain/kotlin/conc/context/Dispatching.kt
viz: [conc-dispatchers]
sources:
  - kotlin-docs:coroutine-context-and-dispatchers
  - coroutines-api:withContext
  - coroutines-api:Dispatchers.Default
  - coroutines-api:Dispatchers.IO
  - coroutines-api:Dispatchers.Main
  - coroutines-api:Dispatchers.Unconfined
  - coroutines-api:limitedParallelism
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 26-02. 디스패처와 withContext — 어느 스레드에서 돌까요

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[26-01_코루틴_컨텍스트|컨텍스트]]에 디스패처 칸이 있다는 것을 봤어요.
> **이 노트**는 그 칸에 무엇을 넣을지 다뤄요. 네 디스패처의 차이, `withContext`로 잠깐 옮기기, 동시에 도는 수 제한하기, 플랫폼마다 다른 점이에요.
> **다음**은 `Job` 칸을 다루는 [[26-03_Job_수명_주기|Job 수명 주기]]예요.
>
> 이 노트의 목표
> 1. 일의 종류를 보고 `Default`, `IO`, `Main` 중에서 고를 수 있어요.
> 2. `withContext` 앞, 안, 뒤가 각각 어느 스레드에서 도는지 말할 수 있어요.
> 3. 어디서 불러도 안전한 중단 함수를 쓸 수 있어요.
>
> 읽는 시간 약 22분 · 회독 레벨 2

## 1. 왜 필요할까

사진을 줄이는 함수가 100ms 걸려요. `launch` 안에 넣었는데도 화면이 뚝뚝 끊겨요. 코루틴인데 왜 그럴까요?

`launch`는 "따로 진행해 줘"이지 "다른 스레드에서 해 줘"가 아니에요. 화면 스코프에서 시작한 코루틴은 화면 스레드에서 돌아요. 멈추는 곳이 없는 계산이라면 그동안 화면 스레드를 놓아주지 않아요.

누군가는 "이 구간은 저 스레드에서"라고 정해야 해요. 그 담당이 디스패처이고, 구간을 정하는 말이 `withContext`예요.

## 2. 직관

식당의 **배치 담당**이에요. 주문이 오면 어느 자리에서 처리할지 정해요.

- `Default` — 조리대예요. 자리는 화구 수만큼이에요. 손이 계속 움직이는 일을 해요.
- `IO` — 대기석이에요. 택배를 기다리듯 **막힌 채 기다리는** 일을 앉혀 둬요. 그래서 자리가 많아요.
- `Main` — 계산대예요. 하나뿐이고 손님이 보고 있어요. 오래 붙잡으면 안 돼요.

기다리는 사람을 조리대에 앉히면 요리할 자리가 없어지고, 요리사를 계산대에 세우면 손님이 기다려요.

## 3. 정확한 정의

**디스패처(CoroutineDispatcher)** 는 코루틴을 어느 스레드에서 실행할지 정하는 컨텍스트 요소예요.

| 디스패처 | 스레드 | 맡길 일 |
|---|---|---|
| `Dispatchers.Default` | 공유 풀. 많아야 CPU 코어 수(적어도 2) | 계산, 정렬, 파싱 |
| `Dispatchers.IO` | 공유 풀. 동시에 64개(코어가 더 많으면 코어 수) | 스레드를 막는 파일·DB·옛 네트워크 호출 |
| `Dispatchers.Main` | 화면 스레드 하나 | 화면 고치기 |
| `Dispatchers.Unconfined` | 정해지지 않음 | 보통은 쓰지 않아요 |

**`withContext(디스패처) { }`** 는 블록을 그 디스패처에서 실행하고, 결과를 가지고 **원래 디스패처로 돌아와요**. 끝날 때까지 부른 코루틴은 멈춰 있어요. 새 일을 겹치는 것이 아니라 지금 일의 자리를 옮기는 거예요.

> [!quote] 📜 명세 — [`withContext` API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/with-context.html)
> 컨텍스트를 바꿔 블록을 실행하고, 끝날 때까지 멈췄다가 결과를 돌려줘요. 디스패처가 부른 쪽과 다르면 새 디스패처에 맡겨야 하고, 끝난 뒤 다시 원래 디스패처로 보내야 해요. 같으면 옮기는 일이 없어요.

> [!tip] 🧩 비유가 깨지는 지점
> 식당의 조리대와 대기석은 다른 방이에요. `Default`와 `IO`는 **같은 스레드들을 나눠 써요**. 나뉜 것은 방이 아니라 "동시에 몇 명까지"라는 규칙이에요. 그래서 `Default`에서 `IO`로 옮겨도 스레드 이름이 그대로일 수 있어요.

## 4. 가장 작은 예제

계산이 있는 중단 함수예요.

```kotlin title="Dispatching.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/context/Dispatching.kt#main-safe"
class WordCounter(private val compute: CoroutineDispatcher = Dispatchers.Default) {
    suspend fun count(text: String): Map<String, Int> = withContext(compute) {
        text.split(' ').filter { it.isNotBlank() }.groupingBy { it }.eachCount()
    }
}
```

부르는 쪽은 디스패처를 몰라도 돼요. 화면 스레드에서 `counter.count(text)`라고만 불러도 화면이 굳지 않아요. 이런 성질을 **메인 안전성(main-safety)** 이라고 해요. 무거운 일을 아는 함수가 **자기 안에서** 옮기는 것이 관례예요.

디스패처를 생성자에서 받는 것도 눈여겨봐요. 테스트에서는 가상 시간을 쓰는 디스패처로 바꿔 끼워요([[33-02_테스트_디스패처|33-02]]).

## 5. 실행 과정 따라가기

`runBlocking`의 스레드를 화면 스레드라고 생각해요. 사진을 줄이는 동안 단추가 눌렸어요.

```kotlin title="Threads.kt" snippet="_examples/concurrency/src/jvmMain/kotlin/conc/context/Threads.kt#on-screen"
fun shrinkOnScreen(log: MutableList<String>) = runBlocking {
    launch {
        log += "사진: 줄이기 시작"
        val where = shrinkPhoto()
        log += "사진: ${where}에서 줄임"
    }
    launch {
        log += "단추: 눌림"
    }
}
```

계산만 옮긴 쪽이에요.

```kotlin title="Threads.kt" snippet="_examples/concurrency/src/jvmMain/kotlin/conc/context/Threads.kt#off-screen"
fun shrinkOffScreen(log: MutableList<String>) = runBlocking {
    launch {
        log += "사진: 줄이기 시작"
        val where = withContext(Dispatchers.Default) { shrinkPhoto() }
        log += "사진: ${where}에서 줄임"
    }
    launch {
        log += "단추: 눌림"
    }
}
```

단추가 언제 반응하는지, `withContext` 다음 줄은 어느 스레드인지 맞혀 봐요.

> [!viz] V18 · 디스패처와 스레드
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/conc-dispatchers/)
> **학습 목표**: 무거운 계산을 화면 스레드에서 하면 그동안 단추가 눌리지 않고, withContext로 옮기면 화면 스레드가 비었다가 결과를 받아 제자리로 돌아온다는 것을 실행 순서와 스레드 이름으로 확인하고 예측할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 2개 · 6단계)
> > **① 화면 스레드에서 계산해요** — 코루틴 안에 넣었는데도 화면이 굳어요.
> > 1. 사진 코루틴이 화면 스레드에 올라탔어요. 단추 코루틴은 줄에 서 있어요. (Threads.kt 24행)
> > 2. 100ms 뒤예요. shrinkPhoto()에는 중단 지점이 없어서, 계산이 끝날 때까지 화면 스레드가 묶여 있었어요. 단추는 아직 반응하지 못했어요. (Threads.kt 26행)
> >     - 🔮 사진 코루틴이 shrinkPhoto()를 불렀어요. 다음에 찍히는 줄은? → **사진: main에서 줄임**. launch로 시작했어도 같은 스레드예요. 멈추는 곳이 없으니 비켜 주지 않아요.
> > 3. 사진 일이 다 끝나고서야 단추가 반응했어요. 사용자는 100ms 동안 굳은 화면을 본 셈이에요. (Threads.kt 29행)
> >
> > **② withContext로 옮겨요** — 바꾼 것은 계산을 감싼 withContext(Dispatchers.Default) 하나예요.
> > 1. 시작은 같아요. 사진 코루틴이 화면 스레드에 올라탔어요. (Threads.kt 37행)
> > 2. withContext가 계산을 Default로 보내고 사진 코루틴은 화면 스레드에서 내려왔어요. 빈 화면 스레드가 단추에 바로 반응해요. (Threads.kt 42·38행)
> >     - 🔮 사진 코루틴이 withContext(Dispatchers.Default)에 들어갔어요. 다음에 찍히는 줄은? → **단추: 눌림**. 화면 스레드가 비었으니 줄에 서 있던 단추가 바로 실행돼요.
> > 3. 계산이 끝나자 사진 코루틴이 결과를 들고 화면 스레드로 돌아와 다음 줄을 실행했어요. 이 줄을 찍은 스레드는 main이에요. (Threads.kt 39행)
> >     - 🔮 withContext 다음 줄은 어느 스레드가 실행할까요? → **화면 스레드**. withContext는 블록이 끝나면 원래 디스패처로 돌아와요. 그래서 다음 줄에서 화면을 고쳐도 돼요.
> >
> > runBlocking의 스레드를 화면 스레드로 삼아 두 함수를 실제로 실행한 기록이에요. 로그의 순서, 줄 번호, 스레드 이름은 기록 그대로예요. Default의 스레드 번호는 실행마다 달라서 지웠고, 계산은 100ms 동안 스레드를 쓰는 일로 흉내 냈어요.

```text fragment
옮기기 전: 사진 시작 → (100ms 굳음) → 사진 줄임 → 단추
옮긴 뒤:   사진 시작 → 단추 → 사진 줄임(화면 스레드로 돌아와서)
```

## 6. 내부에서는

**자리가 정말 그만큼인지** 재 봤어요. 20ms씩 스레드를 막는 일 300개를 던지고, 동시에 돈 수의 최댓값을 세요.

```kotlin title="Threads.kt" snippet="_examples/concurrency/src/jvmMain/kotlin/conc/context/Threads.kt#how-many"
suspend fun mostAtOnce(dispatcher: CoroutineDispatcher, tasks: Int = 300): Int {
    val running = AtomicInteger()
    val most = AtomicInteger()
    withContext(dispatcher) {
        repeat(tasks) {
            launch {
                most.accumulateAndGet(running.incrementAndGet(), ::maxOf)
                Thread.sleep(20)
                running.decrementAndGet()
            }
        }
    }
    return most.get()
}
```

| 디스패처 | 동시에 돈 최대 수 (코어 8개) |
|---|---|
| `Default` | 8 |
| `IO` | 64 |
| `Default.limitedParallelism(2)` | 2 |
| `IO.limitedParallelism(100)` | 100 |

막는 일 300개를 `Default`에 던지면 8개씩만 진행돼요. 그동안 **다른 계산도 모두 줄을 서요**. 막는 일을 `IO`로 보내는 까닭이에요.

마지막 줄이 특이해요. `IO`에서 떼어 낸 몫은 64의 제한을 받지 않아요. 문서는 이것을 탄력성(elasticity)이라고 불러요. 데이터베이스 연결이 100개라면 `Dispatchers.IO.limitedParallelism(100)`을 전용으로 두면 돼요. `Default`에서 떼어 낸 몫은 여전히 코어 수를 넘지 못해요.

## 7. 다른 개념과의 관계

**플랫폼마다 달라요.** 공통 코드에서 믿어도 되는 것과 아닌 것을 갈라 둬요.

| | JVM | Native | JS·Wasm |
|---|---|---|---|
| `Default` | 스레드 풀 | 스레드 풀 | 이벤트 루프, 스레드 하나 |
| `IO` | 있음 (64) | 있음 (64) | **없음** |
| `Main` | 화면 라이브러리가 있어야 함 | Apple 타깃만 | `Default`와 같음 |

공통 소스셋에서 `Dispatchers.IO`가 보이지 않는 까닭은 JS와 Wasm에 없기 때문이에요. 공통 코드에서는 디스패처를 밖에서 받게 만들고 플랫폼마다 넣어 줘요.

> [!note] 🖥️ JVM에서는 — [`Dispatchers.Main` API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/-dispatchers/-main.html)
> `Main`은 화면이 있는 환경의 것이에요. `kotlinx-coroutines-android`나 `-swing`, `-javafx`가 없으면 쓰는 순간 `IllegalStateException`이 나요. 서버 프로그램에는 `Main`이 없어요.

- [[04-06_스레드_풀과_스케줄링]] — 풀의 크기가 왜 코어 수인지.
- [[28-06_디스패처_내부_동작]] — 스레드를 나눠 쓰는 실제 구현.
- [[32-04_스레드_가두기와_액터_패턴]] — `limitedParallelism(1)`로 공유 상태 지키기.

## 8. 실전 판단 기준과 대안

```text fragment
스레드를 막나요? (파일, JDBC, 옛 HTTP 클라이언트, Thread.sleep)
├─ 네 → withContext(Dispatchers.IO). 수를 맞출 자원이 있으면 IO.limitedParallelism(n)
└─ 아니요 → 오래 계산하나요? (수 ms 이상)
           ├─ 네 → withContext(Dispatchers.Default)
           └─ 아니요 → 옮기지 않아요
```

**이미 중단 함수인 라이브러리는 감싸지 않아요.** Ktor 클라이언트나 `delay`는 스레드를 막지 않아요. `withContext(Dispatchers.IO)`로 감싸면 스레드만 옮겨 다녀요.

**`newSingleThreadContext`보다 `limitedParallelism(1)`이 먼저예요.** 앞의 것은 진짜 스레드를 만들고 꼭 닫아야 해요. 뒤의 것은 기존 풀을 보는 창일 뿐이라 닫을 것이 없어요.

## 9. 흔한 오해와 실패 사례

- **"`withContext`를 두 번 쓰면 두 일이 겹친다."** 차례로 해요. 겹치려면 `async`예요.
- **"`limitedParallelism(1)`이면 한 번에 하나만 들어간다."** 동시에 **실행되는** 것이 하나예요. 멈춘 사이에는 다른 코루틴이 들어와요.

```kotlin title="Dispatching.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/context/Dispatching.kt#one-at-a-time"
suspend fun notAMutex(): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    val single = Dispatchers.Default.limitedParallelism(1)
    withContext(single) {
        repeat(2) { who ->
            launch {
                log += "$who 들어옴"
                delay(20)
                log += "$who 나감"
            }
        }
    }
    log
}
```

```text fragment
[0 들어옴, 1 들어옴, 0 나감, 1 나감]
```

끝날 때까지 하나만 들이려면 [[32-03_Mutex와_Semaphore|`Mutex`]]예요.

> [!warning] ⚠️ 함정
> **`Dispatchers.Unconfined`로 "빠르게" 만들기.** 부른 스레드에서 시작했다가, 멈춘 뒤에는 **깨워 준 쪽의 스레드**에서 이어 가요. 재 보니 멈추기 전은 부른 스레드, `delay` 뒤는 라이브러리 안쪽의 `kotlinx.coroutines.DefaultExecutor`였어요. 거기서 화면을 고치면 앱이 죽어요. [공식 문서](https://kotlinlang.org/docs/coroutine-context-and-dispatchers.html#unconfined-vs-confined-dispatcher)도 일반 코드에서는 쓰지 말라고 해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 디스패처를 옮기면 줄을 두 번 서요. 갈 때 한 번, 올 때 한 번이에요. 목록의 원소마다 옮기지 말고 **반복문 전체**를 한 번 옮겨요.
- **안전성**: `withContext`에 `Job`을 넘기지 않아요. 문서가 지원하지 않는 모양이라고 적어요. 닫아야 하는 자원을 `withContext`의 결과로 돌려주면, 돌아오는 사이 취소됐을 때 자원을 잃을 수 있어요([[27-07_코루틴_취소의_함정|27-07]]).
- **유지보수**: 디스패처 이름을 코드 곳곳에 직접 적으면 테스트에서 바꿀 수 없어요. 생성자로 받고 기본값을 둬요.

## 11. 확인 문제

1. JDBC로 읽은 만 줄을 정렬해서 화면에 보여 줘요. 어디에 어떤 디스패처를 쓸까요?
2. `Dispatchers.Default`에서 돌던 코루틴이 `withContext(Dispatchers.IO)`에 들어갔는데 스레드 이름이 그대로예요. 고장일까요?
3. `images.map { withContext(Dispatchers.Default) { shrink(it) } }`의 문제 두 가지를 찾아요.

> [!example]- 🧩 정답과 해설
> 1. 읽기는 `IO`, 정렬은 `Default`, 보여 주기는 원래의 화면 스레드예요. 읽는 함수와 정렬하는 함수가 각자 안에서 옮기고, 화면 코드는 그냥 차례로 불러요.
> 2. 아니에요. 둘은 스레드를 함께 써서, 되도록 같은 스레드에서 이어 가려고 해요. 달라진 것은 그 스레드가 지금 "IO 자리"로 세어진다는 점이에요.
> 3. 겹치지 않고 하나씩 해요. 그리고 원소마다 스레드를 왕복해요. 겹치려면 `withContext(Dispatchers.Default) { images.map { async { shrink(it) } }.awaitAll() }`이에요.

## 12. 핵심 정리

디스패처는 코루틴의 자리를 정해요. 계산은 `Default`, 스레드를 막는 일은 `IO`, 화면은 `Main`이에요. `withContext`는 구간만 옮기고 원래 자리로 돌아와요. 무거운 일은 그 일을 아는 함수가 안에서 옮겨서, 부르는 쪽은 신경 쓰지 않게 해요. 동시에 도는 수는 `limitedParallelism`으로 줄여요. JS와 Wasm에는 `IO`가 없어요.

## 이 개념이 쓰이는 코틀린 노트

- [[28-06_디스패처_내부_동작]]
- [[29-04_Flow_컨텍스트와_flowOn]]
- [[34-03_블로킹_코드와_입출력_다루기]]
- [[62-04_Default_디스패처에서의_블로킹_호출]]
