---
id: "14-05"
title: Future와 Callable
part: "[[14-00_동시성_심화_지도]]"
level: 3
since: "5"
checked_jdk: 25
status: review
prereq: ["[[14-02_Executor와_ExecutorService]]", "[[06-05_throw·throws와_예외_전파]]"]
aliases: [Future, Callable, FutureTask, 비동기 결과, get, get timeout, cancel, mayInterruptIfRunning, CancellationException, ExecutionException, TimeoutException, Future.State, resultNow, exceptionNow, invokeAll, invokeAny, ExecutorCompletionService, CompletionService, 교환권]
tags: [java/concurrency, level/3, interview]
---

# 14-05. Future와 Callable — 맡긴 일의 결과를 받는 교환권

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 실행기에 작업을 맡기고(14-02), 그 실행기의 구조(14-03)와 예약 실행(14-04)을 봤어요. `submit()`과 `schedule()`은 늘 `Future`를 돌려줬어요.
> **이 노트**는 그 `Future`를 제대로 다뤄요. `Callable`은 값을 돌려주고 검사 예외도 던질 수 있어요. `get()`에 시간 제한을 걸면 **기다림만** 그만둘 뿐 작업은 끝까지 돌았어요. `cancel(false)`는 이미 실행 중인 작업을 멈추지 못해 부작용이 그대로 일어났고, `cancel(true)`도 인터럽트를 보지 않는 작업에는 소용이 없었어요. 작업 5개의 결과를 넣은 순서대로 `get()`하면 첫 결과를 502 ms에 받았지만, 끝난 순서대로 받으면 101 ms에 받았어요. 자바 19의 `state()`·`resultNow()`·`exceptionNow()`까지 봐요.
> **다음**은 `Future`의 한계를 넘어 결과를 이어 붙이는 도구예요: [[14-06_CompletableFuture_완전_정복|14-06 CompletableFuture 완전 정복]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **`Callable<V>`는 값을 돌려주고 예외를 던질 수 있는 작업이고, `Future<V>`는 그 작업의 미래 결과를 나타내는 객체예요. `get()`으로 결과를 기다려 받고(실패는 `ExecutionException`으로 감싸져 와요), `cancel()`로 취소를 요청하고, `isDone()`·`state()`로 상태를 확인해요. 취소와 시간 초과는 작업을 강제로 멈추지 못하고, 작업이 인터럽트에 협조해야 실제로 멈춰요.**

> [!tip] 🏭 자바 공장 비유 — 세탁소 교환권
> 세탁소(실행기)에 옷을 맡기면 **교환권**(`Future`)을 줘요. 교환권으로 할 수 있는 건 네 가지예요. 다 됐는지 묻기(`isDone`), 다 될 때까지 카운터에서 기다렸다 찾기(`get`), 10분만 기다려 보고 안 되면 일단 가기(`get(시간)`), 맡긴 걸 취소하기(`cancel`). 세탁 중 옷이 망가졌다면 찾으러 갔을 때 **사고 확인서**(`ExecutionException`)를 받아요. 원인은 그 안에 적혀 있어요(`getCause()`).
> 그런데 10분 기다리다 그냥 가도 **세탁은 계속돼요**. 취소도 마찬가지예요. 아직 세탁기에 안 넣었으면 바로 취소되지만, 이미 돌고 있으면 "멈춰 주세요"라고 부탁할 수 있을 뿐이고(`cancel(true)`), 세탁기가 그 말을 못 들으면 끝까지 돌아요.
>
> **비유가 깨지는 지점**: 진짜 교환권은 들고 다니기만 해도 아무 일 없지만, `Future`의 `get()`을 부르는 순간 **부른 스레드가 멈춰요**. 결과를 여러 개 기다리면서 하나씩 `get()`하면, 가장 느린 것을 기다리는 동안 이미 끝난 결과를 손도 못 대요(5절).

## 2. `Callable`과 `Future`

```java
@FunctionalInterface
public interface Callable<V> {
    V call() throws Exception;            // 값을 돌려주고, 검사 예외도 던질 수 있음
}

public interface Future<V> {
    V get() throws InterruptedException, ExecutionException;        // 끝날 때까지 기다림
    V get(long timeout, TimeUnit unit) throws …, TimeoutException;   // 정한 시간만
    boolean cancel(boolean mayInterruptIfRunning);
    boolean isCancelled();
    boolean isDone();
    default V resultNow();               // 자바 19+
    default Throwable exceptionNow();    // 자바 19+
    default State state();               // 자바 19+: RUNNING, SUCCESS, FAILED, CANCELLED
}
```

`Runnable.run()`은 값도 없고 검사 예외도 못 던져요. `Callable.call()`은 둘 다 돼요. 실행기는 둘 다 받아요(실습 ①).

```
ok.get() = 42 · run.get() = null                      // Runnable을 submit하면 Future<?>, 결과는 null
bad.get() → ExecutionException, getCause() = java.io.IOException: 디스크 읽기 실패
```

작업이 던진 예외는 **그대로가 아니라** `ExecutionException`에 감싸져 `get()`에서 나와요. 원래 예외는 `getCause()`예요. 작업이 어느 스레드에서 실패했든, 결과를 받는 스레드에서 처리하게 해 주는 장치예요. 그래서 `get()`을 부르지 않으면 실패를 모르고 지나가요(14-02의 `submit` 예외).

**핵심 정리** — `Callable`은 값과 검사 예외가 가능한 작업, `Future`는 그 미래 결과. 작업의 예외는 `get()`에서 `ExecutionException`으로 감싸져 나오고 원인은 `getCause()`.

## 3. 기다리기 — `get()`과 시간 제한

`get()`은 결과가 나올 때까지 **부른 스레드를 멈춰요**. 작업이 영원히 안 끝나면 영원히 기다려요. 그래서 운영 코드에서는 거의 늘 시간 제한을 걸어요. 500 ms 걸리는 작업에 100 ms만 기다려 봤어요(실습 ②).

```
101 ms: TimeoutException — 작업은? isDone=false
605 ms: 작업이 끝까지 돌았나? true (시간 초과는 기다림만 그만둔 것)
```

`TimeoutException`은 "**내가** 기다리는 걸 그만뒀다"는 뜻이지 작업이 멈췄다는 뜻이 아니에요. 작업은 계속 돌며 스레드와 자원을 쓰고, 결과는 아무도 안 받아요. 시간이 지나면 작업도 멈춰야 한다면 시간 초과 뒤에 `cancel(true)`를 함께 불러요.

```java
try {
    return f.get(1, TimeUnit.SECONDS);
} catch (TimeoutException e) {
    f.cancel(true);                     // 기다림을 그만두면서 작업에도 멈춰 달라고
    throw new ServiceTimeoutException(e);
}
```

**핵심 정리** — `get()`은 부른 스레드를 멈추니 운영에선 시간 제한을 건다. `get(시간)`의 `TimeoutException`은 기다림만 그만둔 것이고 작업은 끝까지 돈다(500 ms 작업이 605 ms에 끝남). 작업도 멈추려면 `cancel(true)`를 함께.

## 4. 취소 — `cancel(false)`와 `cancel(true)`

300 ms 잠든 뒤 "부작용"(예: DB 쓰기)을 일으키는 작업을 50 ms에 취소해 봤어요(실습 ③).

| 취소 | `cancel()` | `isCancelled()` | `get()` | 작업 안 | 부작용 |
|---|---|---|---|---|---|
| `cancel(false)` | `true` | `true` | `CancellationException` | 정상 진행 | **일어남** |
| `cancel(true)` | `true` | `true` | `CancellationException` | `InterruptedException` | 안 일어남 |
| `cancel(true)` + 인터럽트를 안 보는 작업 | `true` | `true` | `CancellationException` | 정상 진행 | **일어남** |

셋 다 `cancel()`은 `true`, `isCancelled()`도 `true`, `get()`은 `CancellationException`이었어요. `Future` 입장에서는 모두 "취소됨"이에요. 하지만 작업이 실제로 멈춘 건 **`cancel(true)`이고 작업이 인터럽트에 반응했을 때**뿐이었어요.

- **`cancel(false)`**: 아직 시작 안 한 작업만 막아요. 이미 실행 중이면 끝까지 돌려요. 결과만 버려져요.
- **`cancel(true)`**: 실행 중인 스레드에 **인터럽트**를 보내요. `sleep`·`wait`·`BlockingQueue.take` 같은 메서드는 `InterruptedException`으로 깨어나지만, 계산 반복문은 `isInterrupted()`를 직접 확인해야 멈춰요(13-04).

그래서 **"`isCancelled()`가 `true`니까 부작용은 없었겠지"는 틀린 추론이에요.** 취소 후에도 부작용이 일어날 수 있다는 걸 전제로 설계하세요(멱등한 쓰기, 트랜잭션 등).

`Future.state()`(자바 19)로 보면 이래요(실습 ④).

```
막 제출: slow=RUNNING, 큐에서 대기 중인 waiting=RUNNING
400 ms 뒤: slow=SUCCESS(resultNow=1), waiting=CANCELLED, fail=FAILED(exceptionNow=java.lang.IllegalStateException: 실패)
성공한 Future에 exceptionNow() → IllegalStateException: Task completed with a result
```

`State`에는 "대기 중" 상태가 따로 없어서, 아직 시작 안 한 작업도 `RUNNING`(아직 안 끝남)이에요. `resultNow()`는 성공했을 때, `exceptionNow()`는 실패했을 때만 쓸 수 있고, 아니면 `IllegalStateException`을 던져요. 끝났는지 확인한 뒤(`state()`나 `isDone()`) 결과를 기다림 없이 꺼낼 때 편해요. `ExecutionException`으로 감싸지 않고 바로 꺼내 주는 것도 장점이에요.

**핵심 정리** — `cancel(false)`는 시작 전 작업만 막고, `cancel(true)`는 실행 중인 스레드에 인터럽트를 보낸다. 셋 다 `isCancelled()`가 `true`여도 작업이 실제로 멈춘 건 인터럽트에 반응한 경우뿐(부작용이 두 경우에 일어남). 자바 19 `state()`는 RUNNING·SUCCESS·FAILED·CANCELLED, `resultNow()`·`exceptionNow()`로 기다림 없이 꺼낸다.

## 5. 여러 결과 받기

#### 넣은 순서대로 `get()`하면 가장 느린 것에 묶여요

걸리는 시간이 500, 100, 300, 200, 400 ms인 작업 5개를 스레드 5개 풀에 넣고 결과를 받은 시각을 쟀어요(실습 ⑤).

```
제출 순서대로 get():       500@502 100@502 300@502 200@502 400@502
ExecutorCompletionService: 100@101 200@201 300@301 400@401 500@501
```

넣은 순서대로 `get()`하면 첫 작업(500 ms)을 기다리느라, 100 ms에 끝난 결과도 502 ms에야 처리했어요. `ExecutorCompletionService`는 **끝난 순서대로** 결과를 내주는 큐예요. 끝나는 대로 하나씩 처리하면 첫 결과를 101 ms에 받아요. 검색 결과를 받는 대로 화면에 보여 주거나, 먼저 온 응답부터 처리할 때 써요.

```java
CompletionService<Long> cs = new ExecutorCompletionService<>(executor);
for (Callable<Long> t : tasks) cs.submit(t);
for (int i = 0; i < tasks.size(); i++) {
    Long r = cs.take().get();      // 끝난 것부터
    handle(r);
}
```

#### `invokeAll`과 `invokeAny`

```
invokeAny → "200ms 성공" @201 ms · 나머지: [300ms 작업 인터럽트됨]
invokeAll(100 ms, 400 ms 작업; 제한 250 ms) → @251 ms: SUCCESS(A) CANCELLED
```

- **`invokeAny(작업들)`**: **처음으로 성공한** 결과 하나를 돌려주고 나머지는 취소해요. 100 ms에 실패한 작업은 건너뛰고, 200 ms에 성공한 결과를 받자 300 ms 작업에 인터럽트를 보냈어요. 같은 데이터를 여러 복제본에 물어 가장 빠른 답을 쓸 때 맞아요. 모두 실패하면 `ExecutionException`이에요.
- **`invokeAll(작업들, 시간)`**: 모두 끝날 때까지(또는 시간 제한까지) 기다리고 `Future` 목록을 돌려줘요. 시간 안에 못 끝난 작업은 **취소**돼요(400 ms 작업이 `CANCELLED`).

**핵심 정리** — 넣은 순서대로 `get()`하면 가장 느린 것에 묶인다(첫 결과 502 ms). `ExecutorCompletionService`는 끝난 순서대로 내준다(첫 결과 101 ms). `invokeAny`는 첫 성공을 돌려주고 나머지를 취소, `invokeAll(시간)`은 시간 안에 못 끝난 작업을 취소한다.

## 6. `Future`의 한계

`Future`만으로는 이런 걸 하기 어려워요.

- **결과가 오면 이어서 무언가 하기**: "주문을 조회하면 그 결과로 배송을 조회"하려면 `get()`으로 기다렸다 다음 작업을 넣어야 해요. 기다리는 스레드가 하나 묶여요.
- **여러 결과를 합치기**: "둘 다 오면 합치기", "먼저 오는 걸 쓰기"를 직접 짜야 해요.
- **예외를 결과 흐름 안에서 처리하기**: `get()`을 부른 곳에서 `try`/`catch`해야 해요.
- **밖에서 완료시키기**: 콜백 기반 API의 결과를 `Future`로 바꾸려면 직접 구현해야 해요.

이걸 해결하려고 자바 8에 `CompletableFuture`가 들어왔어요. `Future`를 구현하면서 "끝나면 이어서"를 메서드 사슬로 표현해요. 다음 노트의 주제예요.

> [!example]- 🔮 예측해 보기: 스레드 1개짜리 풀에서, 작업 A가 같은 풀에 작업 B를 넣고 `B.get()`을 부르면? (클릭해서 정답 확인)
> **정답**: 영원히 멈춰요(시간 제한이 없다면).
> **해설**: 풀의 유일한 스레드가 A를 실행하면서 B를 기다리고, B는 큐에서 그 스레드가 비기를 기다려요. 13-12에서 본 **스레드 기아 데드락**이에요. `findDeadlockedThreads()`에도 안 잡혀요. 같은 풀 안에서 그 풀의 `Future`를 `get()`으로 기다리지 마세요. `CompletableFuture`로 이어 붙이면(`thenCompose`) 기다리는 스레드가 없어서 이 문제가 생기지 않아요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `Callable` = 값 + 검사 예외 / `Future` = 미래 결과의 교환권
> 2. 작업의 예외는 `get()`에서 `ExecutionException`으로 감싸져 옴 → `getCause()`
> 3. `get(시간)`의 `TimeoutException`은 기다림만 그만둠 — 작업은 계속(605 ms에 끝남)
> 4. `cancel(false)`는 시작 전만, `cancel(true)`는 인터럽트 — 작업이 협조해야 멈춤
> 5. `isCancelled() == true`여도 부작용은 일어났을 수 있음
> 6. 끝난 순서대로: `ExecutorCompletionService`(첫 결과 101 ms vs 502 ms)
> 7. `invokeAny`(첫 성공, 나머지 취소) · `invokeAll(시간)`(못 끝낸 건 취소) · 자바 19 `state()`·`resultNow()`

## 8. ✅ 스스로 설명해 보기

- [ ] `Runnable`과 `Callable`의 차이를 두 가지 말할 수 있다
- [ ] `get()`에서 `ExecutionException`이 나는 이유와 원래 예외를 꺼내는 법을 말할 수 있다
- [ ] `get(시간)`이 시간 초과되면 작업은 어떻게 되는지 설명할 수 있다
- [ ] `cancel(false)`와 `cancel(true)`의 차이, 그리고 취소된 작업의 부작용 가능성을 설명할 수 있다
- [ ] 여러 작업의 결과를 끝난 순서대로 받는 방법을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `get(1, SECONDS)`이 `TimeoutException`을 던지면 작업도 함께 중단된다
> B. `cancel(true)`를 부르면 실행 중인 작업의 스레드에 인터럽트가 전달된다
> C. `isCancelled()`가 `true`면 그 작업은 아무 부작용도 일으키지 않았다
> D. `invokeAny`는 가장 먼저 성공한 작업의 결과를 돌려주고 나머지를 취소한다
> E. 아직 큐에서 기다리는 작업의 `state()`는 `RUNNING`이다
> **정답**: B, D, E
> **해설**: 시간 초과는 기다림만 그만두고 작업은 끝까지 돌았어요(A). `cancel(true)`는 `runner` 스레드를 인터럽트해요(B). `cancel(false)`나 인터럽트를 안 보는 작업은 취소된 뒤에도 부작용을 일으켰어요(C). `invokeAny`는 첫 성공 뒤 300 ms 작업을 인터럽트했어요(D). `State`에는 대기 상태가 없어 끝나지 않은 건 모두 `RUNNING`이에요(E).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> ExecutorService ex = Executors.newSingleThreadExecutor();
> Future<Integer> a = ex.submit(() -> { Thread.sleep(200); return 1; });
> Future<Integer> b = ex.submit(() -> 2);
> System.out.print(a.state() + " " + b.state() + " ");
> b.cancel(false);
> System.out.print(b.state() + " ");
> System.out.print(a.get() + " " + a.state() + " ");
> try { b.get(); } catch (CancellationException e) { System.out.print("CE "); }
> Future<Integer> c = ex.submit(() -> { throw new IOException("x"); });
> try { c.get(); } catch (ExecutionException e) {
>     System.out.println(e.getCause().getClass().getSimpleName() + " " + c.state());
> }
> ```
> **정답**: `RUNNING RUNNING CANCELLED 1 SUCCESS CE IOException FAILED`
> **해설**: `a`는 실행 중, `b`는 큐에서 대기 중이지만 둘 다 `RUNNING`이에요(대기 상태가 따로 없음). 시작 전인 `b`는 `cancel(false)`로 취소돼 `CANCELLED`이고, 나중에 스레드가 비어도 실행되지 않아요. `a`는 200 ms 뒤 1을 돌려주고 `SUCCESS`예요. 취소된 `b`의 `get()`은 `CancellationException`이에요. `c`의 `IOException`은 `ExecutionException`에 감싸져 오고 상태는 `FAILED`예요. 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[14-06_CompletableFuture_완전_정복|14-06 CompletableFuture 완전 정복]] — `Future`의 한계를 넘어, 결과가 오면 이어서 하고, 여럿을 합치고, 예외와 시간 초과를 흐름 안에서 처리하는 법을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`FutureTask`의 상태 기계, `cancel`의 코드, 기다리는 스레드 목록) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/14-05/` (`FutureDemo.java`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/14-05
> javac -d out FutureDemo.java && java -Dstdout.encoding=UTF-8 -cp out FutureDemo     # ①~⑥ (약 5초)
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ③의 "인터럽트를 안 보는 작업" 반복문에 `if (Thread.currentThread().isInterrupted()) return;`를 넣어 보세요. `cancel(true)` 뒤 부작용이 사라지나요?
> 2. ⑤의 풀 크기를 2로 줄이면 `ExecutorCompletionService`의 결과 순서와 시각은 어떻게 되나요?
> 3. `invokeAny`에 넘긴 작업이 모두 실패하게 바꿔 보세요. 어떤 예외가 나고, `getCause()`는 어느 작업의 예외인가요?

### 🔬 내부 동작

#### `FutureTask`의 상태 기계

`submit()`이 돌려주는 `Future`는 대개 `FutureTask`예요. JDK 25 소스의 상태와 전이예요.

```java
/*
 * Possible state transitions:
 * NEW -> COMPLETING -> NORMAL
 * NEW -> COMPLETING -> EXCEPTIONAL
 * NEW -> CANCELLED
 * NEW -> INTERRUPTING -> INTERRUPTED
 */
private volatile int state;
private static final int NEW = 0, COMPLETING = 1, NORMAL = 2, EXCEPTIONAL = 3,
                         CANCELLED = 4, INTERRUPTING = 5, INTERRUPTED = 6;
```

모든 전이는 `NEW`에서 시작해요. 작업이 끝나면 결과(또는 예외)를 `outcome` 필드에 쓰고 `NORMAL`(또는 `EXCEPTIONAL`)로, 취소되면 `CANCELLED`나 `INTERRUPTED`로 가요. 한번 `NEW`를 떠나면 되돌아오지 않아요. `isDone()`은 `state != NEW`이고, 자바 19의 `state()`는 이 일곱 값을 네 가지(`RUNNING`, `SUCCESS`, `FAILED`, `CANCELLED`)로 묶어 보여 줘요.

`outcome`은 `volatile`이 아닌 평범한 필드예요. 그래도 `get()`한 스레드가 결과를 올바르게 보는 건, 결과를 쓴 **뒤에** `volatile`인 `state`를 바꾸고, `get()`은 `state`를 읽은 **뒤에** `outcome`을 읽기 때문이에요(13-09의 해제·획득). `java.util.concurrent` 문서의 "비동기 계산 → `Future.get()`" happens-before 보장(14-01)이 이렇게 구현돼요.

#### `cancel`의 코드

```java
public boolean cancel(boolean mayInterruptIfRunning) {
    if (!(state == NEW && STATE.compareAndSet
          (this, NEW, mayInterruptIfRunning ? INTERRUPTING : CANCELLED)))
        return false;                          // 이미 끝났거나 취소됐으면 실패
    try {
        if (mayInterruptIfRunning) {
            try {
                Thread t = runner;             // 작업을 실행 중인 스레드
                if (t != null)
                    t.interrupt();             // 할 수 있는 건 인터럽트뿐
            } finally {
                STATE.setRelease(this, INTERRUPTED);
            }
        }
    } finally {
        finishCompletion();                    // 기다리던 get()들을 깨움
    }
    return true;
}
```

취소는 `state`를 CAS로 바꾸는 것이에요. 그 순간부터 `get()`은 `CancellationException`을 던지고, 작업이 나중에 결과를 내도 `state`가 `NEW`가 아니니 버려져요. 실행 중인 작업에 할 수 있는 건 `runner.interrupt()`뿐이에요. 4절에서 `cancel(false)`나 인터럽트를 안 보는 작업이 끝까지 돌며 부작용을 일으킨 이유가 이 코드에 그대로 있어요.

#### 기다리는 스레드 목록

`get()`을 부른 스레드들은 `FutureTask` 안의 단순한 연결 리스트(트라이버 스택)에 `WaitNode`로 매달려 `LockSupport.park`로 잠들어요. 작업이 끝나거나 취소되면 `finishCompletion()`이 목록을 훑으며 모두 `unpark`해요. 락을 쓰지 않고 CAS만으로 목록을 다뤄서 가볍지만, 결과를 기다리는 동안 스레드 자체는 묶여 있어요. 가상 스레드라면 그 비용이 거의 없어요(14-15).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 5 | `Callable`, `Future`, `FutureTask`, `ExecutorCompletionService`, `invokeAll`·`invokeAny` | JSR-166 |
| 8 | `CompletableFuture`(`Future` 구현) | JSR-166e |
| 19 | `Future.resultNow()`, `exceptionNow()`, `state()`, `Future.State` | |

### 🔁 다른 언어로 치면

- **JavaScript**: `Promise`가 `Future`에 해당하지만 처음부터 "끝나면 이어서"(`then`)와 `await`를 중심으로 설계됐어요. 막고 기다리는 `get()`은 없어요. 취소도 기본으로 없어 `AbortController`를 따로 써요.
- **C#**: `Task<T>`가 결과와 이어 붙이기(`ContinueWith`, `await`)를 함께 제공해요. 취소는 `CancellationToken`으로 작업에 **협조를 요청**하는 방식이라 자바의 인터럽트와 철학이 같아요.
- **Python**: `concurrent.futures.Future`가 `result(timeout)`, `cancel()`, `as_completed()`(= `CompletionService`)를 제공해요. 실행 중인 작업은 `cancel()`로 멈추지 못해요.
- **Go**: `Future` 대신 결과를 받을 채널을 넘겨요. 취소는 `context.Context`로 협조를 요청해요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`get()`이 시간 초과되면 작업도 취소된다"
> **사실**: 기다림만 그만둬요. 500 ms 작업은 605 ms에 끝까지 돌았어요(3절). 작업도 멈추려면 `cancel(true)`를 함께 불러야 해요.

> [!bug] 🙅 흔한 오해: "`cancel(true)`는 스레드를 강제로 멈춘다"
> **사실**: 인터럽트를 보낼 뿐이에요. 인터럽트를 확인하지 않는 작업은 끝까지 돌아 부작용을 일으켰어요(4절). 자바에는 스레드를 안전하게 강제로 멈추는 방법이 없어요(13-04의 `stop()`).

> [!bug] 🙅 흔한 오해: "`Future` 목록을 순서대로 `get()`하면 끝난 순서대로 처리된다"
> **사실**: 넣은 순서대로 기다려요. 가장 먼저 넣은 작업이 가장 느리면, 이미 끝난 결과도 그동안 처리하지 못해요(502 ms vs 101 ms).

### 🏭 20년차 실무 노트

- **`get()`에는 늘 시간 제한을.** 시간 제한 없는 `get()`은 원격 시스템이 응답하지 않을 때 요청 스레드를 영원히 묶어요. 시간 초과 뒤에는 `cancel(true)`로 작업도 정리하세요.
- **`ExecutionException`을 그대로 던지지 마세요.** `getCause()`를 꺼내 도메인 예외로 바꾸거나, 원인 예외 종류에 따라 처리하세요. 로그에 `ExecutionException`만 찍히면 원인을 찾기 어려워요.
- **취소 가능성을 설계에 넣으세요.** 오래 걸리는 작업은 반복문마다 인터럽트를 확인하고, 인터럽트를 받으면 정리하고 빠져나오게 만드세요. 그래야 `cancel(true)`와 `shutdownNow()`가 의미가 있어요.
- **새 코드에서 결과를 이어 붙여야 하면 `CompletableFuture`나 가상 스레드를.** `Future` + `get()`으로 사슬을 만들면 단계마다 스레드가 묶여요. 가상 스레드를 쓰면 `get()`으로 막고 기다리는 단순한 코드도 비용이 거의 없어져요(14-15).

> [!danger] 🔥 실무 사고 — "취소했는데 고객에게 문자가 두 번 갔어요"
> **증상**: 알림 서비스에서 문자 발송 요청이 3초 안에 끝나지 않으면 취소하고 다른 발송사로 다시 보내는 기능이 있었어요. 발송사가 느려진 날, 고객들이 같은 문자를 두 번씩 받았다고 항의했어요.
> **원인**: 3초 시간 초과 뒤 `future.cancel(true)`를 부르고 `isCancelled()`가 `true`인 걸 확인한 뒤 대체 발송사로 보냈어요. 그런데 원래 작업은 HTTP 클라이언트 안에서 응답을 기다리고 있었고, 그 클라이언트는 인터럽트에 반응하지 않아 4초 만에 응답을 받고 발송을 마쳤어요(4절). `isCancelled()`는 `Future`의 상태일 뿐, 작업이 멈췄다는 뜻이 아니었어요.
> **해결**: 발송 요청마다 고유한 멱등 키를 붙여 발송사 쪽에서 중복을 막고, HTTP 클라이언트에 요청 단위 타임아웃(2.5초)을 걸어 작업 스스로 멈추게 했어요. 대체 발송은 원래 요청의 최종 상태(실패 확정)를 확인한 뒤에만 하게 바꿨어요.
> **교훈**: 취소는 **요청**이에요. 부작용이 있는 작업은 취소된 뒤에도 끝까지 갔을 수 있다고 가정하고, 멱등성과 작업 자체의 타임아웃으로 지키세요.

### 🎤 면접 포인트

> [!question]- Q. `Future`의 `get()`, `cancel()`은 어떻게 동작하고, `Future`의 한계는 무엇인가요?
> **답변 뼈대**: `Future`는 비동기 작업의 결과를 나타냅니다. `get()`은 결과가 나올 때까지 호출한 스레드를 막고, 작업이 예외를 던졌다면 `ExecutionException`으로 감싸서 던지므로 `getCause()`로 원인을 꺼냅니다. `get(시간)`이 시간 초과되면 기다림만 그만둘 뿐 작업은 계속 돕니다. `cancel(false)`는 아직 시작하지 않은 작업만 막고, `cancel(true)`는 실행 중인 스레드에 인터럽트를 보냅니다. 인터럽트는 요청이라 작업이 반응하지 않으면 끝까지 실행되고, `isCancelled()`가 `true`여도 부작용은 일어났을 수 있습니다. 한계는 결과를 기다리려면 스레드를 막아야 하고, 결과를 이어 붙이거나 여러 결과를 합치는 기능이 없다는 점입니다. 여러 결과를 끝난 순서대로 받으려면 `ExecutorCompletionService`를 써야 하고, 이어 붙이기는 `CompletableFuture`로 해결합니다.
> **꼬리 질문** → "자바 19에서 `Future`에 무엇이 추가됐나요?" → `state()`로 RUNNING·SUCCESS·FAILED·CANCELLED 상태를 확인하고, `resultNow()`·`exceptionNow()`로 끝난 작업의 결과나 예외를 기다림 없이, `ExecutionException`으로 감싸지 않고 꺼낼 수 있습니다. 끝나지 않았거나 상태가 맞지 않으면 `IllegalStateException`을 던집니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18): `FutureDemo.java`(① `Callable`, ② 시간 초과, ③ 취소 셋, ④ `state()`, ⑤ 순서 vs `CompletionService`, ⑥ `invokeAny`·`invokeAll`), 퀴즈 2(`RUNNING RUNNING CANCELLED 1 SUCCESS CE IOException FAILED`, 세 번)
- JDK 25 소스: `java/util/concurrent/FutureTask.java`(상태 전이 주석, 상태 상수, `cancel`, `finishCompletion`, `WaitNode`), `java/util/concurrent/Future.java`(`resultNow`·`exceptionNow`·`state`, `@since 19`), `java/util/concurrent/ExecutorCompletionService.java`
- API 문서: `Future`, `ExecutorService.invokeAny`·`invokeAll`
- Brian Goetz 외, 『Java Concurrency in Practice』 6.3(결과를 내는 작업: `Callable`과 `Future`, `CompletionService`), 7.1(작업 취소)
