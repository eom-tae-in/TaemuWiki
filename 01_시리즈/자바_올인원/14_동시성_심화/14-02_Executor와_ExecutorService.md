---
id: "14-02"
title: Executor와 ExecutorService
part: "[[14-00_동시성_심화_지도]]"
level: 3
since: "5"
checked_jdk: 25
status: review
prereq: ["[[14-01_java.util.concurrent_지도]]", "[[13-02_스레드_만들기]]", "[[13-04_스레드_제어]]"]
aliases: [Executor, ExecutorService, 실행기, 스레드 풀, thread pool, Executors, shutdown, shutdownNow, awaitTermination, close, AutoCloseable, RejectedExecutionException, execute vs submit, ThreadFactory, newFixedThreadPool, newCachedThreadPool, newSingleThreadExecutor, newVirtualThreadPerTaskExecutor, 작업과 스레드 분리]
tags: [java/concurrency, level/3, interview]
---

# 14-02. Executor와 ExecutorService — 작업을 맡기고, 제대로 닫기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `java.util.concurrent`의 지도를 펼쳤어요(14-01). 첫 번째 묶음이 **실행**이었어요.
> **이 노트**는 그 출발점인 `Executor`와 `ExecutorService`예요. "무엇을 할지(작업)"와 "어느 스레드가 언제 할지(실행)"를 나누는 게 핵심이에요. 짧은 작업 10만 개를 작업마다 새 스레드로 돌리면 9.3초, 스레드 2개짜리 풀은 57 ms였어요. 실행기는 **닫는 법**이 중요해요. 닫지 않은 고정 풀은 `main`이 끝나도 JVM을 4초 넘게 붙잡았고, `execute()`로 맡긴 작업의 예외는 스레드를 바꿔 치웠고, `submit()`으로 맡긴 작업의 예외는 `get()`을 부르기 전까지 조용히 숨었어요. 자바 19부터는 `try`로 열고 닫을 수 있어요.
> **다음**은 가장 많이 쓰는 실행기의 속을 열어 봐요: [[14-03_ThreadPoolExecutor_해부|14-03 ThreadPoolExecutor 해부]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **`Executor`는 "이 작업(`Runnable`)을 실행해 줘"라는 메서드 하나짜리 인터페이스이고, `ExecutorService`는 여기에 결과 받기(`submit`), 여러 작업 한꺼번에(`invokeAll`), 그리고 생명주기 관리(`shutdown`·`shutdownNow`·`awaitTermination`·`close`)를 더한 실행기예요. 실행기를 쓰면 작업을 만드는 코드와 스레드를 다루는 코드가 분리되고, 스레드를 재사용해 비용을 줄여요.**

> [!tip] 🏭 자바 공장 비유 — 작업 배분 데스크
> 13장에서는 일이 생길 때마다 **직원을 새로 뽑았어요**(`new Thread()`). 채용에는 시간이 들고(스레드 생성 약 100 μs, 13-02), 일이 몰리면 직원이 수천 명이 되고, 일이 끝나면 내보내야 했어요.
> 실행기는 **작업 배분 데스크**예요. 일감(작업)을 데스크에 놓으면, 데스크가 대기 중인 직원(풀의 스레드)에게 나눠 줘요. 직원은 일을 마치면 다음 일감을 받아요. 일감을 놓는 사람은 누가 언제 처리하는지 몰라도 돼요.
> 하루가 끝나면 데스크를 **닫아야** 해요. "새 일감은 그만 받고 남은 것만 끝내기"(`shutdown`)와 "지금 하던 것도 멈추라고 알리고 남은 일감은 돌려받기"(`shutdownNow`)가 있어요. 데스크를 안 닫으면 직원들이 퇴근하지 않아 공장 문을 잠글 수 없어요(JVM이 안 끝남).
>
> **비유가 깨지는 지점**: 진짜 데스크는 "멈추라"고 하면 직원이 멈추지만, `shutdownNow()`는 직원에게 **인터럽트로 부탁할 뿐**이에요. 인터럽트를 무시하는 작업은 끝까지 계속 돌아요(4절).

## 2. `Executor` — 작업과 실행을 나누기

```java
public interface Executor {
    void execute(Runnable command);
}
```

메서드가 하나뿐이에요. **어디서, 언제, 어떻게** 실행할지는 구현이 정해요. 같은 작업 4개를 네 가지 실행기에 맡겨 봤어요(실습 ①).

| 실행기 | 작업 4개를 실행한 스레드 |
|---|---|
| `Runnable::run` (부른 스레드에서 바로) | 1개: `main` |
| `r -> new Thread(r).start()` (작업마다 새 스레드) | 4개: `Thread-0`~`Thread-3` |
| `Executors.newFixedThreadPool(2)` (스레드 2개 재사용) | 2개: `pool-1-thread-1`, `pool-1-thread-2` |
| `Executors.newVirtualThreadPerTaskExecutor()` (작업마다 가상 스레드) | 4개: 가상 스레드 4개 |

작업을 만드는 코드는 넷 다 똑같아요. 실행 정책만 바꿔 끼우면 돼요. 테스트에서는 `Runnable::run`으로 바꿔 순서대로 실행하고, 운영에서는 풀로 바꾸는 식이에요.

**스레드를 재사용하면 얼마나 다를까요?** 아주 짧은 작업 10만 개를 돌려 봤어요(실습 ⑥).

| 방식 | 시간 |
|---|---|
| 작업마다 `new Thread().start()` | **9,305 ms** |
| `newFixedThreadPool(2)` | 57 ms |
| `newVirtualThreadPerTaskExecutor()` | 122 ms |

플랫폼 스레드를 만들고 없애는 비용이 작업 자체보다 훨씬 커서 160배 넘게 차이 났어요. 가상 스레드는 만들기가 싸서(13-02에서 약 4 μs) 작업마다 만들어도 괜찮아요(14-15).

**핵심 정리** — `Executor`는 `execute(Runnable)` 하나로 작업과 실행 정책을 분리한다(부른 스레드, 작업마다 새 스레드, 풀, 가상 스레드). 짧은 작업 10만 개에 작업마다 플랫폼 스레드는 9,305 ms, 스레드 2개 풀은 57 ms, 가상 스레드는 122 ms.

## 3. `ExecutorService` — 결과와 생명주기

`ExecutorService`는 `Executor`에 두 가지를 더해요.

| 묶음 | 메서드 | 하는 일 |
|---|---|---|
| 결과 받기 | `submit(Runnable)`, `submit(Callable<T>)` | 작업을 맡기고 `Future`를 받음 |
| 여러 작업 | `invokeAll(작업들)`, `invokeAny(작업들)` | 모두 끝날 때까지 / 하나라도 성공할 때까지 기다림 |
| 닫기 | `shutdown()` | 새 작업은 거절, 이미 받은 작업은 모두 실행 |
| | `shutdownNow()` | 새 작업 거절 + 실행 중인 작업에 인터럽트 + 대기 중인 작업 목록을 돌려줌 |
| | `awaitTermination(시간)` | 모두 끝날 때까지 정해진 시간만 기다림 |
| | `close()` (자바 19+) | `shutdown()` 후 끝날 때까지 기다림 |
| 상태 | `isShutdown()`, `isTerminated()` | 닫기 시작했나 / 완전히 끝났나 |

`submit`과 `Future`, `invokeAll`은 14-05에서 자세히 봐요. 이 노트는 **닫기**와 **예외**에 집중해요.

대표적인 실행기는 `Executors`의 정적 메서드로 만들어요.

| 팩터리 | 실체 | 쓰임 |
|---|---|---|
| `newFixedThreadPool(n)` | 스레드 n개 + 크기 제한 없는 큐 | 일정한 동시성 |
| `newCachedThreadPool()` | 스레드 0~무제한, 60초 놀면 정리 | 짧은 작업이 들쭉날쭉할 때 |
| `newSingleThreadExecutor()` | 스레드 1개 + 크기 제한 없는 큐 | 순서대로 하나씩 |
| `newScheduledThreadPool(n)` | 지연·주기 실행 | 14-04 |
| `newVirtualThreadPerTaskExecutor()` | 작업마다 가상 스레드 | 막히는 I/O가 많은 작업(14-15) |
| `newWorkStealingPool()` | `ForkJoinPool` | 작업을 쪼개는 계산(14-14) |

"크기 제한 없는 큐", "스레드 무제한"이 무엇을 뜻하는지, 왜 운영에서 위험한지는 다음 노트(14-03)에서 봐요.

**핵심 정리** — `ExecutorService` = `Executor` + 결과(`submit`, `invokeAll`·`invokeAny`) + 생명주기(`shutdown`, `shutdownNow`, `awaitTermination`, `close`). `Executors`의 팩터리로 고정·캐시·단일·예약·가상 스레드·작업 훔치기 실행기를 만든다.

## 4. 닫기 — `shutdown`, `shutdownNow`, `close`

#### `shutdown()`과 `shutdownNow()`

스레드 1개짜리 실행기에 300 ms 작업 3개를 넣고, 첫 작업이 도는 중에 닫아 봤어요(실습 ②).

| 닫는 법 | 닫은 뒤 새 작업 제출 | 완전히 끝날 때까지 | 결과 |
|---|---|---|---|
| `shutdown()` | `RejectedExecutionException` | 854 ms | 3개 모두 끝남 |
| `shutdownNow()` | `RejectedExecutionException` | **2 ms** | 실행 중이던 작업0은 인터럽트로 중단, 대기 중이던 2개는 실행 안 되고 목록으로 돌려받음 |

`shutdown()`은 "그만 받기", `shutdownNow()`는 "그만 받고 지금 것도 멈춰 달라고 부탁하기"예요. 부탁은 **인터럽트**로 전해져요(13-04). 그래서 인터럽트를 무시하는 작업은 멈추지 않아요.

```
인터럽트를 무시하는 1초짜리 작업에 shutdownNow() → 200 ms 안에 종료? false · 2초 안에? true
```

`shutdownNow()`를 불러도 1초짜리 반복문은 끝까지 돌았어요. 오래 걸리는 작업은 반복문에서 `Thread.currentThread().isInterrupted()`를 확인하거나, 인터럽트에 반응하는 메서드(`sleep`, `BlockingQueue.take`, 인터럽트 가능한 I/O)를 쓰도록 만들어야 실행기를 제때 닫을 수 있어요.

#### 닫지 않으면 JVM이 끝나지 않아요

`main`이 작업 하나를 맡기고 그냥 끝나는 프로그램을 새 JVM으로 돌려 봤어요(실습 ③).

| 실행기 | JVM 종료 |
|---|---|
| `newFixedThreadPool(2)`, 닫지 않음 | **4초 뒤에도 살아 있음** |
| `newFixedThreadPool(2)`, `shutdown()` | 159 ms 만에 종료 |
| `newCachedThreadPool()`, 닫지 않음 | 4초 뒤에도 살아 있음 (60초 놀면 스레드가 정리되어 그때 종료) |
| `newVirtualThreadPerTaskExecutor()`, 닫지 않음 | 62 ms 만에 종료 |

`Executors`가 만드는 풀 스레드는 **데몬이 아니에요**(기본 `ThreadFactory`가 `setDaemon(false)`). 데몬이 아닌 스레드가 하나라도 살아 있으면 JVM은 끝나지 않아요(13-02). 고정 풀의 스레드는 할 일이 없어도 다음 작업을 기다리며 영원히 살아 있어요. 가상 스레드는 항상 데몬이라 JVM 종료를 막지 않아요. 그 대신 `main`이 끝나면 아직 안 끝난 가상 스레드의 작업도 그냥 사라지니, 이것도 닫고 기다려야 해요.

#### 정석적인 닫기, 그리고 `close()`

자바 18까지의 정석은 이랬어요(`ExecutorService` 문서의 예).

```java
void shutdownAndAwaitTermination(ExecutorService pool) {
    pool.shutdown();                                         // 새 작업 거절
    try {
        if (!pool.awaitTermination(60, TimeUnit.SECONDS)) {  // 끝나길 기다림
            pool.shutdownNow();                              // 너무 오래 걸리면 인터럽트
            if (!pool.awaitTermination(60, TimeUnit.SECONDS))
                System.err.println("Pool did not terminate");
        }
    } catch (InterruptedException e) {
        pool.shutdownNow();                                  // 나도 인터럽트를 받았으면
        Thread.currentThread().interrupt();                  // 표시를 되살림
    }
}
```

자바 19부터 `ExecutorService`가 `AutoCloseable`이 되어, `try`로 열면 블록이 끝날 때 `close()`가 불려요.

```java
try (ExecutorService ex = Executors.newFixedThreadPool(2)) {
    for (int i = 0; i < 4; i++) ex.submit(() -> { sleep(200); done.incrementAndGet(); });
}   // close(): shutdown() 후 모두 끝날 때까지 기다림
```

스레드 2개 × 200 ms 작업 4개라, 블록을 나온 시점은 403 ms, 끝난 작업은 4개였어요(실습 ④). 가상 스레드 실행기에 200 ms 작업 1만 개를 넣으면 311 ms에 블록을 나왔어요. `close()`는 **끝날 때까지 기다리고**, 기다리는 중에 인터럽트를 받으면 `shutdownNow()`를 한 번 부른 뒤 계속 기다려요(🔬). 시간 제한은 없으니, 영원히 안 끝나는 작업이 있으면 `close()`도 영원히 기다려요. 그런 경우엔 위의 정석 방식을 쓰세요.

공용 풀(`ForkJoinPool.commonPool()`)은 `close()`나 `shutdown()`을 불러도 닫히지 않아요(`isShutdown()`이 `false`). JVM 전체가 같이 쓰는 풀이니까요.

**핵심 정리** — `shutdown()`은 새 작업만 거절(남은 일은 끝냄, 854 ms), `shutdownNow()`는 인터럽트로 멈춰 달라고 부탁하고 대기 작업을 돌려줌(2 ms) — 인터럽트를 무시하는 작업은 안 멈춘다. 플랫폼 스레드 풀은 데몬이 아니어서 닫지 않으면 JVM이 안 끝난다. 자바 19+ `try (ExecutorService …)`의 `close()`는 `shutdown` 후 끝까지 기다린다(시간 제한 없음). 공용 풀은 닫히지 않는다.

## 5. 예외 — `execute()`와 `submit()`의 차이

스레드 1개짜리 실행기에 작업 3개를 넣고, 가운데 작업이 예외를 던지게 했어요(실습 ⑤).

```
execute()  실행 기록 [작업0@worker-1, 작업1@worker-1, 작업2@worker-2]
   [잡히지 않은 예외] worker-1: java.lang.IllegalStateException: 작업1 실패
submit()   실행 기록 [작업0@worker-1, 작업1@worker-1, 작업2@worker-1]
   get()을 불러야 보임 → ExecutionException, 원인 java.lang.IllegalStateException: 작업1 실패
```

**`execute()`**: 예외가 작업 밖으로 나가 풀의 스레드까지 죽여요. 스레드의 잡히지 않은 예외 처리기가 불리고(기본은 표준 오류에 스택 트레이스 출력), 풀은 죽은 스레드 대신 **새 스레드**(`worker-2`)를 만들어요. 예외는 보이지만 스레드를 계속 갈아 치우는 비용이 들어요.

**`submit()`**: 작업이 `FutureTask`로 감싸져서, 예외는 `Future` 안에 **저장**되고 스레드는 멀쩡해요(`worker-1` 그대로). 대신 `get()`을 부르지 않으면 **예외가 아무 데도 안 보여요**. 로그도 없이 작업이 실패한 채 지나가는 거예요. "결과가 필요 없으니 `submit()`하고 `Future`는 버린다"는 코드가 가장 위험해요.

그래서 규칙은 이래요.

- 결과가 필요 없고 실패를 알아야 한다면 → `execute()`(+ 스레드 팩터리에서 예외 처리기 지정), 또는 작업 안에서 `try`/`catch`로 로그
- 결과가 필요하다면 → `submit()` 후 반드시 `get()`으로 확인(또는 `CompletableFuture`의 예외 처리, 14-06)

#### `ThreadFactory` — 스레드에 이름과 규칙 붙이기

```java
ThreadFactory tf = new ThreadFactory() {
    final AtomicInteger n = new AtomicInteger();
    public Thread newThread(Runnable r) {
        Thread t = new Thread(r, "order-worker-" + n.incrementAndGet());   // 덤프에서 알아볼 이름
        t.setUncaughtExceptionHandler((th, e) -> log.error("작업 실패 " + th.getName(), e));
        return t;
    }
};
ExecutorService ex = Executors.newFixedThreadPool(4, tf);
```

기본 이름 `pool-7-thread-3`은 스레드 덤프에서 어느 풀인지 알 수 없어요. 용도가 드러나는 이름을 붙이세요. JDK 21부터는 `Thread.ofPlatform().name("order-worker-", 1).factory()`로 더 간단히 만들 수 있어요.

**핵심 정리** — `execute()`로 맡긴 작업의 예외는 스레드를 죽이고(예외 처리기 호출, 풀이 새 스레드로 교체), `submit()`으로 맡긴 작업의 예외는 `Future`에 숨어 `get()` 전까지 안 보인다. 결과를 버릴 거면 `execute()`나 작업 안의 `try`/`catch`, 결과가 필요하면 `get()`으로 확인. `ThreadFactory`로 이름과 예외 처리기를 붙인다.

> [!example]- 🔮 예측해 보기: `newFixedThreadPool(1)`에 `execute()`로 예외를 던지는 작업을 1만 번 맡기면, 스레드가 몇 개 만들어질까? (클릭해서 정답 확인)
> **정답**: 대략 1만 개예요. 작업마다 스레드가 죽고 새로 만들어져요.
> **해설**: 풀의 크기는 1로 유지되지만, 예외로 죽은 스레드는 버려지고 다음 작업을 위해 새 스레드가 만들어져요(실습 ⑤의 `worker-2`). 스레드 생성 비용(약 100 μs, 13-02)이 작업마다 붙어요. 실패가 잦은 작업이라면 작업 안에서 예외를 잡아 처리하는 게 성능에도 좋아요. `submit()`이면 스레드는 살아 있지만 예외를 직접 꺼내 봐야 해요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `Executor.execute(Runnable)` 하나로 작업과 실행 정책을 분리
> 2. 스레드 재사용: 짧은 작업 10만 개가 새 스레드 9,305 ms → 풀 57 ms
> 3. `ExecutorService` = 결과(`submit`·`invokeAll`) + 생명주기(`shutdown`·`shutdownNow`·`awaitTermination`·`close`)
> 4. `shutdownNow()`는 인터럽트로 부탁할 뿐 — 무시하는 작업은 안 멈춤
> 5. 플랫폼 스레드 풀은 데몬이 아님 → 닫지 않으면 JVM이 안 끝남
> 6. 자바 19+: `try (ExecutorService ex = …) { }` — 끝날 때까지 기다림
> 7. `execute()` 예외는 스레드를 죽이고, `submit()` 예외는 `get()` 전까지 숨음

## 7. ✅ 스스로 설명해 보기

- [ ] `Executor`가 "작업과 실행을 분리한다"는 게 무슨 뜻인지 예로 설명할 수 있다
- [ ] `shutdown()`과 `shutdownNow()`의 차이를 설명할 수 있다
- [ ] 실행기를 닫지 않으면 JVM이 끝나지 않는 이유를 말할 수 있다
- [ ] `close()`가 하는 일과 한계를 말할 수 있다
- [ ] `execute()`와 `submit()`에서 예외가 어떻게 다르게 처리되는지 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `shutdown()`을 부르면 실행 중인 작업에 인터럽트가 전달된다
> B. `shutdownNow()`는 아직 시작하지 않은 작업 목록을 돌려준다
> C. `newFixedThreadPool`을 닫지 않으면 `main`이 끝나도 JVM이 계속 살아 있다
> D. `submit()`으로 맡긴 작업이 예외를 던지면 잡히지 않은 예외 처리기가 불린다
> E. `try (ExecutorService ex = …)` 블록을 나오면 맡긴 작업이 모두 끝나 있다
> **정답**: B, C, E
> **해설**: `shutdown()`은 새 작업만 거절하고 인터럽트는 보내지 않아요(A). `shutdownNow()`는 대기 작업을 `List<Runnable>`로 돌려줘요(B). 풀 스레드는 데몬이 아니라서 JVM이 끝나지 않았어요(C, 실습 ③). `submit()`의 예외는 `Future`에 저장되고 처리기는 불리지 않아요(D, 실습 ⑤). `close()`는 모두 끝날 때까지 기다려요(E, 403 ms 뒤 4개 모두 끝남).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> ExecutorService ex = Executors.newSingleThreadExecutor();
> Future<?> f1 = ex.submit(() -> {                 // 인터럽트를 무시하고 500 ms 동안 돎
>     long until = System.nanoTime() + 500_000_000L;
>     while (System.nanoTime() < until) { }
> });
> Future<?> f2 = ex.submit(() -> System.out.print("f2 실행 "));
> Thread.sleep(50);
> List<Runnable> pending = ex.shutdownNow();
> System.out.print(pending.size() + " " + ex.isShutdown() + " " + ex.isTerminated() + " ");
> System.out.print(ex.awaitTermination(100, TimeUnit.MILLISECONDS) + " " + f2.isDone() + " ");
> System.out.println(ex.awaitTermination(1, TimeUnit.SECONDS) + " " + f1.isDone());
> ```
> **정답**: `1 true false false false true true` (`"f2 실행"`은 출력되지 않아요)
> **해설**: 50 ms 뒤 `f1`은 실행 중, `f2`는 큐에서 대기 중이에요. `shutdownNow()`는 대기 중인 `f2` 하나를 목록으로 돌려줘요(1). 닫기는 시작됐지만(`true`) `f1`이 인터럽트를 무시하고 돌고 있어 아직 끝나지 않았어요(`false`). 100 ms 기다려도 안 끝나요(`false`). `f2`는 돌려받기만 했지 실행도 취소도 안 돼서 `isDone()`이 `false`예요. 돌려받은 작업을 어떻게 할지는 호출한 쪽의 몫이에요. 1초를 더 기다리면 `f1`의 500 ms가 지나 끝나요(`true true`). 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[14-03_ThreadPoolExecutor_해부|14-03 ThreadPoolExecutor 해부]] — 고정·캐시·단일 실행기의 실체인 `ThreadPoolExecutor`를 열어, 코어 크기·최대 크기·큐·거절 정책이 어떻게 맞물리는지 보고 `Executors` 팩터리의 함정을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`close()`의 코드, `submit`이 예외를 숨기는 구조, 단일 실행기의 자동 종료) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/14-02/` (`ExecDemo.java`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/14-02
> javac -d out ExecDemo.java && java -Dstdout.encoding=UTF-8 -cp out ExecDemo     # ①~⑥ (약 30초)
> javac -d quiz/qout quiz/Quiz.java && java -Dstdout.encoding=UTF-8 -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ②의 "인터럽트를 무시하는 작업"을 반복문에서 `Thread.currentThread().isInterrupted()`를 확인하도록 고쳐 보세요. `shutdownNow()` 뒤 몇 ms 만에 끝나나요?
> 2. ③에 `newCachedThreadPool()`을 닫지 않은 채로 70초 기다리는 변형을 넣어 보세요. 언제 JVM이 끝나나요?
> 3. ⑤의 `submit()` 경우에 `get()`을 부르지 않고, 대신 `ThreadPoolExecutor`를 상속해 `afterExecute(Runnable, Throwable)`를 재정의해 실패를 로그로 남겨 보세요. (힌트: `submit()`이면 `Throwable`이 `null`로 와요. 왜 그럴까요?)

### 🔬 내부 동작

#### `close()`의 코드

JDK 25 `ExecutorService`의 기본 메서드예요.

```java
default void close() {
    boolean terminated = isTerminated();
    if (!terminated) {
        shutdown();
        boolean interrupted = false;
        while (!terminated) {
            try {
                terminated = awaitTermination(1L, TimeUnit.DAYS);
            } catch (InterruptedException e) {
                if (!interrupted) {
                    shutdownNow();
                    interrupted = true;
                }
            }
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
```

`shutdown()` 뒤 하루씩 끝없이 기다려요. 기다리는 스레드가 인터럽트를 받으면 **한 번만** `shutdownNow()`로 작업들에 인터럽트를 전하고, 계속 기다리다가, 다 끝나면 자기 인터럽트 표시를 되살려요. 인터럽트 규약(13-04)을 그대로 따른 구현이에요. 즉 `close()`는 "모든 작업이 끝나기 전에는 돌아오지 않는다"를 보장하고, 그래서 작업이 인터럽트에 반응하지 않으면 영원히 기다려요.

#### `submit()`이 예외를 숨기는 구조

`AbstractExecutorService.submit()`은 작업을 `FutureTask`로 감싸 `execute()`에 넘겨요. `FutureTask.run()`은 작업을 `try`/`catch (Throwable)`로 감싸 예외를 `setException()`으로 자기 안에 저장해요. 그래서 풀의 스레드 입장에서는 작업이 **정상적으로 끝난** 거예요. 잡히지 않은 예외 처리기도, `ThreadPoolExecutor.afterExecute(r, t)`의 `t`도 `null`이에요. 예외를 꺼내는 길은 `Future.get()`(→ `ExecutionException`)뿐이에요. `execute()`는 감싸지 않으니 예외가 `ThreadPoolExecutor.runWorker()`를 뚫고 나가 스레드가 끝나고, 풀은 `processWorkerExit()`에서 빈자리를 새 스레드로 채워요.

#### 단일 실행기의 자동 종료

`Executors.newSingleThreadExecutor()`는 `ThreadPoolExecutor`를 그대로 돌려주지 않고 `AutoShutdownDelegatedExecutorService`로 감싸요. 이 포장 객체는 `Cleaner`에 등록돼 있어서, 아무도 참조하지 않게 되어 GC가 수거하면 안쪽 실행기에 `shutdown()`을 불러 줘요(예전에는 `finalize()`로 같은 일을 했어요). 그래도 GC 시점은 알 수 없으니 여기에 기대지 말고 직접 닫으세요. 이 포장 때문에 `newSingleThreadExecutor()`의 결과는 `ThreadPoolExecutor`로 형변환할 수 없어서, 나중에 크기를 바꾸는 실수를 막아 줘요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 5 | `Executor`, `ExecutorService`, `Executors`, `ThreadPoolExecutor`, `ScheduledExecutorService` | JSR-166 |
| 7 | `ForkJoinPool` | JSR-166y |
| 8 | `Executors.newWorkStealingPool()` | |
| 19 | `ExecutorService`가 `AutoCloseable` — `close()` | |
| 21 | `Executors.newVirtualThreadPerTaskExecutor()`, `Thread.Builder`의 `factory()` | JEP 444 |
| 25 | `ForkJoinPool`이 `ScheduledExecutorService` 구현 | |

### 🔁 다른 언어로 치면

- **Python**: `concurrent.futures.ThreadPoolExecutor`가 자바와 거의 같아요. `with ThreadPoolExecutor() as ex:`가 자바 19의 `try (ExecutorService …)`와 같은 역할을 해요(나올 때 `shutdown(wait=True)`).
- **C#**: `ThreadPool`은 런타임 전체에 하나이고, `Task.Run`이 거기에 맡겨요. 닫을 필요가 없는 대신 크기를 직접 정하기 어려워요.
- **Go**: 실행기 개념 없이 `go f()`로 고루틴을 만들고, 기다림은 `sync.WaitGroup`, 동시성 제한은 버퍼 있는 채널로 해요.
- **Kotlin 코루틴**: `Dispatchers.IO`·`Default`가 용도별 실행기이고, `coroutineScope { }`가 블록이 끝날 때 자식 작업을 모두 기다려요. 자바의 구조적 동시성(14-17)과 같은 생각이에요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`shutdownNow()`를 부르면 작업이 즉시 멈춘다"
> **사실**: 인터럽트를 보낼 뿐이에요. 인터럽트를 확인하지 않는 1초짜리 반복문은 끝까지 돌았어요(4절). 작업이 협조해야 멈춰요.

> [!bug] 🙅 흔한 오해: "`submit()`으로 맡긴 작업이 실패하면 로그에 남는다"
> **사실**: 예외는 `Future` 안에 저장되고 아무 데도 출력되지 않아요. `get()`을 부르지 않으면 실패를 영영 모를 수 있어요(5절).

> [!bug] 🙅 흔한 오해: "가상 스레드 실행기는 데몬이니 닫을 필요가 없다"
> **사실**: JVM 종료를 막지는 않지만, 그 대신 `main`이 끝나면 아직 실행 중인 작업이 **그냥 사라져요**. 작업이 끝나길 기다려야 한다면 `try`로 열어 `close()`가 기다리게 하세요.

### 🏭 20년차 실무 노트

- **실행기는 애플리케이션 수명과 함께 만들고 닫으세요.** 요청마다 `newFixedThreadPool`을 만들고 닫지 않는 코드는 스레드 누수의 단골이에요. 스프링이라면 빈으로 만들어 컨테이너 종료 때 닫히게 하세요.
- **종료 훅이나 컨테이너 종료 콜백에서 정석 닫기(`shutdown` → 시간 제한 `awaitTermination` → `shutdownNow`)를 하세요.** 쿠버네티스는 SIGTERM 뒤 기본 30초를 주니, 그 안에 끝나도록 시간을 나누세요.
- **풀 스레드에는 반드시 이름을.** 장애 때 스레드 덤프에서 `pool-12-thread-7` 300개를 보면 어디서 만든 풀인지 찾느라 시간을 다 써요.
- **`submit()`의 `Future`를 버리지 마세요.** 결과가 필요 없으면 `execute()`를 쓰거나, 작업 본문을 `try`/`catch`로 감싸 실패를 로그로 남기세요. 코드 리뷰에서 "버려진 `Future`"를 찾으세요.

> [!danger] 🔥 실무 사고 — "배포할 때마다 이전 버전이 안 죽어요"
> **증상**: 새 버전을 배포하면 이전 버전 프로세스가 정상 종료되지 않고 남아, 오케스트레이터가 30초 뒤 강제 종료(SIGKILL)했어요. 그 사이 처리 중이던 요청 일부가 끊겼고, 종료 로그도 남지 않았어요.
> **원인**: 메일 발송용으로 `Executors.newFixedThreadPool(4)`를 정적 필드에 만들어 두고 닫는 코드가 없었어요. 웹 서버는 종료됐지만, 데몬이 아닌 풀 스레드 4개가 다음 작업을 기다리며 JVM을 붙잡았어요(실습 ③). 강제 종료로 큐에 남은 메일 수십 통도 사라졌어요.
> **해결**: 실행기를 애플리케이션 컨텍스트의 빈으로 옮기고, 종료 콜백에서 `shutdown()` → `awaitTermination(20초)` → `shutdownNow()`를 하게 했어요. 남은 메일은 `shutdownNow()`가 돌려준 목록을 받아 DB의 재발송 대기열에 저장했어요.
> **교훈**: 실행기를 만들면 **누가, 언제 닫는지**를 같이 정해야 해요. 닫지 않은 풀은 JVM을 붙잡고, 강제 종료는 큐의 작업을 날려요.

### 🎤 면접 포인트

> [!question]- Q. `ExecutorService`를 올바르게 종료하는 방법과 `shutdown()`·`shutdownNow()`의 차이를 설명해 주세요.
> **답변 뼈대**: `shutdown()`은 새 작업을 거절하고 이미 받은 작업은 모두 실행한 뒤 끝나게 합니다. `shutdownNow()`는 새 작업을 거절하면서 실행 중인 작업에 인터럽트를 보내고, 아직 시작하지 않은 작업 목록을 돌려줍니다. 인터럽트는 부탁일 뿐이라 작업이 인터럽트를 확인하지 않으면 멈추지 않습니다. 정석적인 종료는 `shutdown()` 후 `awaitTermination`으로 정해진 시간만큼 기다리고, 그래도 안 끝나면 `shutdownNow()`를 부르는 것입니다. 기다리는 중에 인터럽트를 받으면 `shutdownNow()`를 부르고 인터럽트 표시를 되살립니다. 자바 19부터는 `ExecutorService`가 `AutoCloseable`이라 `try`로 열면 `close()`가 `shutdown` 후 끝날 때까지 기다려 줍니다. 닫지 않으면 플랫폼 스레드 풀은 데몬 스레드가 아니라서 `main`이 끝나도 JVM이 종료되지 않습니다.
> **꼬리 질문** → "`execute()`와 `submit()`은 어떻게 다른가요?" → `submit()`은 `Future`를 돌려주고, 작업의 예외를 `Future` 안에 저장해서 `get()`을 불러야 `ExecutionException`으로 보입니다. `get()`을 안 부르면 실패가 조용히 묻힙니다. `execute()`는 예외가 작업 밖으로 나가 그 스레드를 죽이고 잡히지 않은 예외 처리기가 불리며, 풀은 새 스레드로 빈자리를 채웁니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어): `ExecDemo.java`(① 실행기 넷, ② 닫기 둘 + 인터럽트 무시, ③ 새 JVM 넷, ④ `close()`, ⑤ `execute`·`submit` 예외, ⑥ 작업 10만 개), 퀴즈 2(`1 true false false false true true`, 세 번)
- JDK 25 소스: `java/util/concurrent/ExecutorService.java`(`close()`와 클래스 문서의 `shutdownAndAwaitTermination` 예), `java/util/concurrent/Executors.java`(`newFixedThreadPool`·`newCachedThreadPool`의 실체, `DefaultThreadFactory`의 `setDaemon(false)`, `AutoShutdownDelegatedExecutorService`), `java/util/concurrent/FutureTask.java`(`run`의 `setException`), `java/util/concurrent/ThreadPoolExecutor.java`(`runWorker`, `processWorkerExit`)
- JSR-166, JEP 444
- Brian Goetz 외, 『Java Concurrency in Practice』 6장(작업 실행), 7.2(스레드 기반 서비스 중지)
