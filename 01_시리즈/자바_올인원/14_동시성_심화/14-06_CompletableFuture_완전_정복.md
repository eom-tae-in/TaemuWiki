---
id: "14-06"
title: CompletableFuture 완전 정복
part: "[[14-00_동시성_심화_지도]]"
level: 3
since: "8"
checked_jdk: 25
status: review
prereq: ["[[14-05_Future와_Callable]]", "[[14-01_java.util.concurrent_지도]]", "[[11-02_람다_표현식]]"]
aliases: [CompletableFuture, CompletionStage, 비동기 프로그래밍, 비동기 조합, supplyAsync, runAsync, thenApply, thenCompose, thenCombine, thenAccept, allOf, anyOf, exceptionally, handle, whenComplete, exceptionallyCompose, orTimeout, completeOnTimeout, CompletionException, thenApplyAsync, 콜백 실행 스레드, 공용 풀, commonPool, 콜백 API 감싸기]
tags: [java/concurrency, level/3, interview]
---

# 14-06. CompletableFuture 완전 정복 — 결과가 오면 이어서

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `Future`는 결과를 받으려면 `get()`으로 막고 기다려야 하고, 결과를 이어 붙이거나 합치는 방법이 없다고 했어요(14-05).
> **이 노트**는 그 한계를 푼 `CompletableFuture`를 끝까지 봐요. 주문을 조회하고, 그 주소로 배송을 조회하면서, 동시에 가격을 조회해 합치는 일을 순서대로 하면 453 ms, 이어 붙이면 255 ms였어요. 그런데 함정이 많아요. 다음 단계의 함수는 **누가 결과를 넣었느냐**에 따라 다른 스레드에서 돌았고, 실패를 아무도 꺼내 보지 않으면 **조용히 사라졌고**, `orTimeout`과 `cancel(true)`는 결과만 정할 뿐 **돌던 작업은 끝까지 돌았어요.** 실행기를 안 주면 2코어 기계에서 막히는 조회 20개가 2,009 ms 걸렸어요(실행기를 주면 105 ms).
> **다음**은 `synchronized`를 넘어서는 잠금 도구예요: [[14-07_Lock과_ReentrantLock|14-07 Lock과 ReentrantLock]]
>
> **본편** 약 40분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심 노트 · 🎬 애니메이션

## 1. 한 문장으로, 그리고 비유

> **`CompletableFuture`는 결과가 들어오면 미리 붙여 둔 다음 단계(`thenApply`, `thenCompose`, `thenCombine` 등)를 실행하는 `Future`예요. 기다리는 스레드 없이 비동기 작업을 사슬로 잇고 합칠 수 있고, 실패도 사슬을 따라 `CompletionException`으로 흘러 `exceptionally`·`handle`에서 처리해요. 다만 결과를 담는 상자일 뿐이라, 시간 제한·취소가 작업을 멈추지는 못하고, 실행기를 지정하지 않으면 공용 풀에서 돌아요.**

> [!tip] 🏭 자바 공장 비유 — 공정 지시서가 붙은 교환권
> 14-05의 교환권(`Future`)은 "다 되면 찾으러 오세요"였어요. 찾으러 와서 기다리는 사람(스레드)이 필요했죠. `CompletableFuture`는 교환권에 **다음 공정 지시서**를 붙여 두는 거예요. "세탁이 끝나면 다림질로 보내고, 다림질이 끝나면 포장해서 배송." 아무도 카운터에서 기다리지 않아도, 앞 공정이 끝나는 순간 그 공정을 마친 직원이 지시서를 보고 다음 공정을 진행해요.
> 두 공정이 서로 기다릴 필요가 없으면(세탁과 수선) 동시에 돌리고, 둘 다 끝나면 합치라고(`thenCombine`) 적어 둘 수 있어요. 세탁 중 사고가 나면 그 뒤 공정은 건너뛰고 "사고 처리" 지시서(`exceptionally`)로 바로 가요.
>
> **비유가 깨지는 지점**: 진짜 공장이면 "이 일감 취소!"라고 외치면 작업자가 손을 멈추지만, `CompletableFuture`의 취소는 **교환권에 '취소됨' 도장만** 찍어요. 세탁기는 그 사실을 모른 채 끝까지 돌아요(6절).

## 2. 그림으로 먼저

🎬 그림으로 먼저 봐요.

![[14-06_cf.svg]]

> [!note] 🎬 장면 해설
> ① 주문 조회 → 그 결과로 배송 조회(`thenCompose`), 동시에 가격 조회 → 합치기(`thenCombine`). 453 ms가 255 ms가 돼요.
> ② `thenApply`는 값을 바꾸고(map), `thenCompose`는 다음 비동기 작업을 펼쳐 이어요(flatMap).
> ③ 다음 단계를 실행하는 스레드는 앞 단계를 끝낸 스레드, 붙인 스레드, 실행기 중 하나예요.
> ④ 실패하면 중간 단계는 건너뛰고 예외가 아래로 흘러요.
> ⑤ 예외를 다루는 세 가지: `exceptionally`, `handle`, `whenComplete`.
> ⑥ 시간 제한·취소는 결과만 정할 뿐 돌고 있는 작업은 멈추지 않아요.
> ⑦ 실행기를 안 주면 공용 풀이에요. 2코어에서는 스레드 1개예요.
> ⑧ 실측 정리예요.

## 3. 만들고, 잇고, 합치기

#### 만들기

| 메서드 | 하는 일 |
|---|---|
| `supplyAsync(Supplier)` / `supplyAsync(Supplier, Executor)` | 값을 만드는 작업을 비동기로 |
| `runAsync(Runnable)` / `runAsync(Runnable, Executor)` | 값 없는 작업을 비동기로 |
| `completedFuture(값)`, `failedFuture(예외)`(9) | 이미 끝난 상태로 |
| `new CompletableFuture<>()` + `complete(값)` / `completeExceptionally(예외)` | 나중에 직접 완료 (콜백 API 감싸기, 7절) |

#### 잇기

| 메서드 | 앞의 결과로 | 돌려주는 것 | 비유 |
|---|---|---|---|
| `thenApply(T → U)` | 값을 바꿈 | `CF<U>` | `map` |
| `thenAccept(T → void)` | 값을 소비 | `CF<Void>` | `forEach` |
| `thenRun(() → void)` | 값 없이 실행 | `CF<Void>` | |
| `thenCompose(T → CF<U>)` | **다음 비동기 작업**을 시작하고 그 결과로 | `CF<U>` | `flatMap` |

`thenCompose`가 중요해요. "주문을 조회한 결과로 배송을 조회"처럼 다음 단계가 또 비동기 작업이라면, `thenApply`로 이으면 `CompletableFuture<CompletableFuture<String>>`이라는 겹친 타입이 생겨 `join().join()`을 해야 해요(실습 ①). `thenCompose`는 안쪽을 펼쳐 한 겹으로 이어 줘요. 스트림과 `Optional`의 `map`·`flatMap`과 같은 짝이에요(11장).

#### 합치기

| 메서드 | 하는 일 |
|---|---|
| `a.thenCombine(b, (x, y) → z)` | 둘 다 끝나면 합침 |
| `a.applyToEither(b, x → z)` | 먼저 끝난 쪽으로 |
| `allOf(cf...)` | 모두 끝나면 완료 — 결과는 `Void`라 각자 `join()`으로 꺼냄 |
| `anyOf(cf...)` | 하나라도 끝나면 완료 — 결과는 `Object` |

주문 조회(100 ms) → 배송 조회(150 ms), 그리고 동시에 가격 조회(200 ms)를 합쳐 봤어요(실습 ①).

```java
CompletableFuture<String> ship = CompletableFuture.supplyAsync(() -> findOrder(7), io)
        .thenCompose(order -> CompletableFuture.supplyAsync(() -> shipping(order.addr()), io));
CompletableFuture<Integer> price = CompletableFuture.supplyAsync(() -> price(7), io);
String r = ship.thenCombine(price, (s, p) -> s + ", " + p + "원").join();
```

```
순서대로 직접 호출       → "서울 내일 도착, 12,000원" @453 ms
thenCompose + thenCombine → "서울 내일 도착, 12,000원" @255 ms
```

255 ms = 주문→배송 경로(250 ms)와 가격(200 ms) 중 긴 쪽이에요. 같은 질문을 서버 5곳(80~400 ms)에 보내면 `anyOf`는 88 ms에 가장 빠른 답을, `allOf`는 409 ms에 모든 답을 줬어요(실습 ⑦). `allOf`는 결과가 `Void`라서 각 `CompletableFuture`를 `join()`으로 꺼내 모아야 해요.

**핵심 정리** — 만들기(`supplyAsync`·`runAsync`·`completedFuture`·`new`+`complete`), 잇기(`thenApply`=map, `thenCompose`=flatMap, `thenAccept`·`thenRun`), 합치기(`thenCombine`, `applyToEither`, `allOf`(Void), `anyOf`(Object)). 주문→배송 + 가격이 순서대로 453 ms → 이어 붙여 255 ms.

## 4. 다음 단계는 누가 실행하나

`thenApply` 같은 메서드에는 짝이 셋 있어요. `thenApply(f)`, `thenApplyAsync(f)`, `thenApplyAsync(f, executor)`. 이름에 `Async`가 없으면 **실행 스레드를 고르지 않아요.** 그래서 실행 스레드가 상황에 따라 달라요(실습 ②).

| 경우 | `f`를 실행한 스레드 |
|---|---|
| (가) 앞 단계가 끝나기 **전에** 붙인 `thenApply` | `io-worker` — 앞 단계를 **끝낸** 스레드 |
| (나) 이미 **끝난** 단계에 붙인 `thenApply` | `main` — `thenApply`를 **부른** 스레드가 그 자리에서 바로 |
| (다) `thenApplyAsync(f)` | 공용 풀 스레드 |
| (라) `thenApplyAsync(f, io)` | `io-worker` — 넘긴 실행기 |

(가)와 (나)의 차이는 **타이밍**이에요. 같은 코드도 앞 단계가 빨리 끝났는지에 따라 실행 스레드가 바뀌어요. 그래서 `thenApply` 안에서 오래 막히면 예상 못 한 스레드를 붙잡아요. 앞 단계를 끝낸 스레드가 네티 같은 이벤트 루프 스레드라면, 그 스레드가 막히는 동안 다른 모든 연결이 멈춰요.

규칙은 이래요.

- 짧고 막히지 않는 변환(형변환, 필드 꺼내기) → `thenApply` 그대로
- 막히는 호출이나 무거운 계산 → `thenApplyAsync(f, 실행기)`로 실행 스레드를 명시

**핵심 정리** — `Async`가 없는 메서드는 앞 단계를 끝낸 스레드(아직 안 끝났을 때 붙인 경우) 또는 붙인 스레드(이미 끝난 경우)에서 실행된다(실측 `io-worker` / `main`). 막히는 함수는 `thenApplyAsync(f, 실행기)`로 실행 스레드를 정한다.

## 5. 예외는 사슬을 따라 흘러요

#### 실패하면 중간 단계를 건너뛰어요

```java
CompletableFuture<Integer> f = CompletableFuture.<Integer>supplyAsync(() -> { throw new IllegalStateException("재고 없음"); })
        .thenApply(x -> x + 1);          // 실행될까?
```

실습 ③의 결과예요.

```
join() → CompletionException, 원인 java.lang.IllegalStateException: 재고 없음 · 중간의 thenApply 실행? false
get()  → ExecutionException, 원인 java.lang.IllegalStateException: 재고 없음
```

앞 단계가 실패하면 그 뒤의 `thenApply`·`thenCompose`·`thenCombine`은 실행되지 않고, 실패가 그대로 다음 단계의 결과가 돼요. 실패는 **`CompletionException`으로** 감싸져 흘러요. `join()`은 `CompletionException`을(검사 예외가 아니라 람다 안에서도 편해요), `get()`은 `Future` 규약대로 `ExecutionException`을 던져요. 둘 다 `getCause()`가 진짜 원인이에요.

#### 예외를 다루는 방법

| 메서드 | 언제 불리나 | 하는 일 | 실측 |
|---|---|---|---|
| `exceptionally(ex → 대체값)` | 실패일 때만 | 대체값으로 회복 | `-1` (받은 `ex`는 `CompletionException`) |
| `handle((값, ex) → 새 값)` | 성공·실패 모두 | 결과를 새 값으로 바꿈 | `"실패: 재고 없음"` |
| `whenComplete((값, ex) → …)` | 성공·실패 모두 | **결과는 그대로** 두고 부수 작업(로그, 정리) | 뒤 상태 `FAILED` 유지 |
| `exceptionallyCompose(ex → CF)`(12) | 실패일 때만 | 다른 비동기 작업으로 대체 | `99` |

처리기가 받는 `ex`는 대개 `CompletionException`이라, 원인에 따라 처리하려면 `ex.getCause()`를 봐야 해요. 처리기 안에서 다시 예외를 던지면 그게 새 실패가 돼요.

#### 아무도 꺼내 보지 않으면

```java
CompletableFuture.runAsync(() -> { throw new IllegalStateException("조용히 사라질 예외"); });
```

```
100 ms 뒤 화면에 찍힌 것: 없음 · 상태 FAILED (꺼내 보기 전엔 아무도 모름)
```

`CompletableFuture` 안의 예외는 결과로 저장될 뿐 어디에도 출력되지 않아요(실습 ④). "던져 놓고 잊는(fire-and-forget)" `runAsync`는 반드시 끝에 `exceptionally`나 `whenComplete`로 로그를 남기세요.

```java
CompletableFuture.runAsync(this::sendAuditLog, io)
        .whenComplete((v, ex) -> { if (ex != null) log.warn("감사 로그 전송 실패", ex); });
```

**핵심 정리** — 실패하면 중간 단계는 건너뛰고(실행? `false`) 실패가 `CompletionException`으로 흐른다. `join()`은 `CompletionException`, `get()`은 `ExecutionException`, 원인은 `getCause()`. 처리는 `exceptionally`(회복), `handle`(성공·실패 모두 변환), `whenComplete`(결과 유지, 로그), `exceptionallyCompose`(비동기 대체). 아무도 꺼내지 않은 실패는 조용히 사라진다.

## 6. 시간 제한과 취소 — 결과만 정해요

자바 9부터 시간 제한이 들어왔어요. 500 ms 걸리는 조회에 100 ms 제한을 걸었어요(실습 ⑤).

```
orTimeout → @103 ms TimeoutException
completeOnTimeout("기본값") → 결과 "기본값" @100 ms
orTimeout이 끊은 원래 조회는? 시작부터 @502 ms에 끝까지 실행됨 (시간 제한이 조회를 멈추지 않음)
```

- **`orTimeout(시간)`**: 시간 안에 안 끝나면 `TimeoutException`으로 완료
- **`completeOnTimeout(기본값, 시간)`**: 시간 안에 안 끝나면 기본값으로 완료

둘 다 **결과를 먼저 정해 버리는 것**이에요. 결과를 채우려던 작업은 끝까지 돌았어요. 취소도 같아요(실습 ⑥).

```
cancel(true)=true · isCancelled=true · 작업이 인터럽트 받음? false · 부작용 일어남? true
```

`FutureTask`의 `cancel(true)`는 실행 중인 스레드에 인터럽트를 보냈지만(14-05), `CompletableFuture`의 `cancel`은 `mayInterruptIfRunning`을 **무시해요.** 문서에도 "this value has no effect in this implementation because interrupts are not used to control processing"이라고 적혀 있어요. `CompletableFuture`는 누가 그 결과를 채울지 모르는 "상자"라서, 상자를 채우려는 스레드를 알 수도, 인터럽트할 수도 없어요.

그래서 시간 제한이나 취소로 **작업까지** 멈추려면 작업 쪽에 장치가 필요해요. HTTP 클라이언트의 요청 타임아웃, JDBC의 쿼리 타임아웃처럼 작업 자체의 시간 제한을 함께 걸고, 오래 도는 계산은 별도의 취소 표시를 확인하게 만드세요.

**핵심 정리** — `orTimeout`(→ `TimeoutException`)과 `completeOnTimeout`(→ 기본값)은 결과를 먼저 정할 뿐 작업은 끝까지 돈다(502 ms). `CompletableFuture.cancel(true)`는 인터럽트하지 않는다(문서: "no effect"). 작업을 멈추려면 작업 자체의 타임아웃이 필요하다.

## 7. 실행기와 콜백 API

#### 실행기를 주지 않으면

`supplyAsync`·`thenApplyAsync` 등에 실행기를 안 주면 **`ForkJoinPool.commonPool()`에서** 돌아요(JDK 25의 `asyncCommonPool`, 14-01). 공용 풀의 크기는 코어 수 − 1이고, 막히는 동안 스레드를 보충하지 않아요. 100 ms 막히는 조회 20개를 동시에 돌렸어요(실습 ⑧).

| 실행기 | 다 끝나는 시간 |
|---|---|
| 기본(공용 풀, 병렬도 1) | **2,009 ms** |
| 스레드 20개 풀 | 105 ms |
| 가상 스레드 실행기 | 113 ms |

공용 풀은 병렬 스트림, `Arrays.parallelSort` 등 JVM 전체가 나눠 쓰는 CPU 계산용 풀이에요. 막히는 I/O를 넣으면 그 풀을 쓰는 다른 코드까지 느려져요. **막히는 작업은 항상 실행기를 넘기세요.** JDK 21 이상이라면 가상 스레드 실행기가 간단한 선택이에요(14-15).

#### 콜백 API를 감싸기

콜백으로 결과를 주는 오래된 API는 `new CompletableFuture<>()`로 감싸 사슬에 넣을 수 있어요(실습 ⑨).

```java
CompletableFuture<String> fetch(String key) {
    CompletableFuture<String> cf = new CompletableFuture<>();
    legacyClient.fetch(key, cf::complete, cf::completeExceptionally);   // 성공·실패 콜백에서 완료
    return cf;
}
fetch("hello").thenApply(s -> s + "!");      // → "HELLO!" (콜백 스레드 legacy-callback에서 실행)
```

`complete`·`completeExceptionally`는 처음 한 번만 효과가 있고(먼저 완료한 쪽이 이김), 결과를 넣은 스레드가 붙어 있던 다음 단계를 실행해요(4절의 (가)).

> [!example]- 🔮 예측해 보기: `allOf(a, b, c).join()`이 끝났을 때 `a.join()`은 기다릴까? `a`가 실패했다면 `allOf`의 결과는? (클릭해서 정답 확인)
> **정답**: `a.join()`은 기다리지 않고 바로 돌려줘요. `a`가 실패했다면 `allOf`도 실패로 완료되지만, **나머지가 모두 끝난 뒤에** 완료돼요.
> **해설**: `allOf`는 넘긴 모든 단계가 끝나야(성공이든 실패든) 완료돼요. 그래서 `allOf(...).join()` 뒤의 `join()`들은 이미 끝난 결과를 꺼내기만 해요. 하나가 실패하면 `allOf`의 결과도 `CompletionException`이지만, 다른 단계들이 다 끝날 때까지는 기다려요. "하나라도 실패하면 곧바로 전체를 실패시키고 나머지를 취소"하려면 직접 조합하거나 구조적 동시성(`StructuredTaskScope`, 14-17)을 써야 해요.

**핵심 정리** — 실행기를 안 주면 공용 풀(코어 수 − 1, 막혀도 보충 없음): 막히는 조회 20개가 2,009 ms, 실행기를 주면 105 ms. 콜백 API는 `new CompletableFuture<>()` + `complete`·`completeExceptionally`로 감싼다.

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `thenApply`(map) · `thenCompose`(flatMap) · `thenCombine` · `allOf`(Void) · `anyOf`(Object)
> 2. 이어 붙이면 기다리는 스레드 없이 병렬로: 453 ms → 255 ms
> 3. `Async` 없는 단계는 끝낸 스레드나 붙인 스레드가 실행 — 막히는 일은 `…Async(f, 실행기)`
> 4. 실패는 중간을 건너뛰고 `CompletionException`으로 흐름 — `exceptionally`·`handle`·`whenComplete`
> 5. 아무도 꺼내지 않은 실패는 조용히 사라짐
> 6. `orTimeout`·`completeOnTimeout`·`cancel(true)`는 결과만 정함 — 작업은 끝까지 돎
> 7. 실행기를 안 주면 공용 풀(2코어에서 1개) — 막히는 작업은 실행기 명시(2,009 → 105 ms)

## 9. ✅ 스스로 설명해 보기

- [ ] `thenApply`와 `thenCompose`의 차이를 타입으로 설명할 수 있다
- [ ] `thenApply`의 함수가 어느 스레드에서 실행되는지 두 경우로 나눠 말할 수 있다
- [ ] 사슬 중간에서 예외가 나면 어떻게 흐르는지, `join()`과 `get()`이 각각 무엇을 던지는지 말할 수 있다
- [ ] `exceptionally`, `handle`, `whenComplete`의 차이를 말할 수 있다
- [ ] `orTimeout`이나 `cancel(true)`로 작업이 멈추지 않는 이유와 대책을 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `thenApply`의 함수는 항상 공용 풀에서 실행된다
> B. 앞 단계가 예외로 끝나면 바로 뒤의 `thenApply`는 실행되지 않는다
> C. `whenComplete`로 예외를 받아 로그를 남기면 그 단계의 결과는 성공으로 바뀐다
> D. `CompletableFuture.cancel(true)`는 실행 중인 작업 스레드에 인터럽트를 보낸다
> E. `allOf`가 돌려주는 `CompletableFuture`의 결과 타입은 `Void`다
> **정답**: B, E
> **해설**: `Async`가 없는 `thenApply`는 앞 단계를 끝낸 스레드나 붙인 스레드에서 돌아요(A, 실측 `io-worker`·`main`). 실패는 중간 단계를 건너뛰어요(B). `whenComplete`는 결과를 바꾸지 않아 상태가 `FAILED` 그대로였어요(C). `CompletableFuture`의 `cancel`은 `mayInterruptIfRunning`을 무시해요(D, 부작용이 일어남). `allOf`는 `CompletableFuture<Void>`예요(E).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> String t1 = CompletableFuture.completedFuture(1).thenApply(x -> Thread.currentThread().getName()).join();
>
> CompletableFuture<Integer> f = new CompletableFuture<>();
> CompletableFuture<String> g = f.thenApply(x -> Thread.currentThread().getName());
> Thread th = new Thread(() -> f.complete(2), "completer");
> th.start(); th.join();
>
> CompletableFuture<Integer> e = CompletableFuture.<Integer>failedFuture(new IOException("x")).thenApply(x -> x + 1);
> String ex = e.handle((v, t) -> t.getClass().getSimpleName() + "/" + t.getCause().getClass().getSimpleName()).join();
>
> System.out.println(t1 + " " + g.join() + " " + ex);
> ```
> **정답**: `main completer CompletionException/IOException`
> **해설**: 이미 끝난 `completedFuture`에 붙인 `thenApply`는 붙인 스레드(`main`)가 그 자리에서 실행해요. `f`는 아직 안 끝났을 때 `thenApply`를 붙였으니, 나중에 `complete(2)`를 부른 `completer` 스레드가 실행해요. 실패한 단계 뒤의 `thenApply`는 건너뛰고, 그 실패는 `CompletionException`(원인 `IOException`)으로 감싸져 `handle`에 도착해요. 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[14-07_Lock과_ReentrantLock|14-07 Lock과 ReentrantLock]] — 실행·결과 묶음을 마치고 락 묶음으로 가요. `synchronized`로는 못 하는 시간 제한, 인터럽트로 중단, 공정성, 조건 여러 개를 주는 `ReentrantLock`을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(결과 필드와 `AltResult`, 의존 단계 스택, 예외가 감싸지는 곳, `cancel`) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/14-06/` (`CfDemo.java`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/14-06
> javac -d out CfDemo.java && java -Dstdout.encoding=UTF-8 -cp out CfDemo      # ①~⑨ (약 6초)
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ①을 `thenCompose` 없이 `supplyAsync(() -> shipping(findOrder(7).addr()))`로 바꾸면 시간이 어떻게 되나요? 왜 그대로일까요, 아니면 왜 달라질까요?
> 2. ②의 (가)에서 `slow`의 지연을 0으로 바꾸고 여러 번 실행해 보세요. `thenApply`를 실행하는 스레드가 매번 같나요?
> 3. ⑤의 조회를 "100 ms마다 취소 표시(`AtomicBoolean`)를 확인하는 반복문"으로 바꾸고, `orTimeout(...).whenComplete`에서 그 표시를 켜 작업까지 멈추게 만들어 보세요.

### 🔬 내부 동작

#### 결과 필드 하나와 `AltResult`

JDK 25 `CompletableFuture`의 상태는 필드 두 개가 전부예요.

```java
volatile Object result;       // Either the result or boxed AltResult
volatile Completion stack;    // Top of Treiber stack of dependent actions
```

`result`가 `null`이면 아직 안 끝난 거예요. 성공하면 값이, 값이 `null`이거나 실패하면 `AltResult`라는 포장 객체가 들어가요(`AltResult(null)` 또는 `AltResult(예외)`). 완료는 `result`를 `null`에서 값으로 CAS하는 한 번의 동작이라(`internalComplete`), 여러 스레드가 동시에 `complete`해도 먼저 한 쪽만 이겨요(7절의 "처음 한 번만").

#### 의존 단계 스택

`thenApply` 등으로 붙인 다음 단계는 `Completion` 객체가 되어 `stack`(락 없는 트라이버 스택)에 쌓여요. 결과가 들어오면 완료한 스레드가 `postComplete()`에서 스택을 꺼내며 하나씩 실행해요. 이미 끝난 상태에서 붙이면 스택에 넣지 않고 그 자리에서 바로 실행해요. 4절의 (가)·(나)가 이 구조에서 나와요. `postComplete()`는 사슬이 길어도 재귀 대신 반복으로 처리해서, 수천 단계짜리 사슬에서도 스택 넘침이 나지 않게 짜여 있어요.

#### 예외가 감싸지는 곳

```java
static AltResult encodeThrowable(Throwable x) {
    return new AltResult((x instanceof CompletionException) ? x :
            wrapInCompletionException(x));
}
```

`supplyAsync`의 작업이 던진 예외나, 앞 단계의 실패를 이어받을 때 이 메서드가 `CompletionException`으로 감싸요(이미 감싸져 있으면 그대로). 그래서 처리기가 받는 `ex`는 대개 `CompletionException`이에요. 반면 `completeExceptionally(ex)`나 `failedFuture(ex)`로 직접 넣은 그 단계 자체는 감싸지 않은 원래 예외를 들고 있고, 그 **다음** 단계부터 감싸져요(퀴즈 2에서 `thenApply` 뒤의 `handle`이 `CompletionException`을 받은 이유). `exceptionNow()`(19)는 감싼 것을 벗겨 원인을 돌려줘요.

#### `cancel`은 결과를 정할 뿐

```java
public boolean cancel(boolean mayInterruptIfRunning) {
    boolean cancelled = (result == null) &&
        internalComplete(new AltResult(new CancellationException()));
    postComplete();
    return cancelled || isCancelled();
}
```

`mayInterruptIfRunning`은 본문에서 쓰이지도 않아요. 결과를 `CancellationException`으로 채우고 의존 단계를 깨울 뿐이에요. `orTimeout`도 마찬가지예요. JDK 25에서는 `arrangeTimeout()`이 공용 풀에 지연 작업(`ScheduledForkJoinTask`)을 걸어 두고, 시간이 되면 그 작업이 이 `CompletableFuture`를 `TimeoutException`으로 완료해요(예전 버전은 `Delayer`라는 별도 스케줄러 스레드를 썼어요). 어느 쪽이든 작업에는 아무 신호도 가지 않아요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 8 | `CompletableFuture`, `CompletionStage` | JSR-166e |
| 9 | `orTimeout`·`completeOnTimeout`, `failedFuture`·`completedStage`·`failedStage`, `delayedExecutor`, `copy`, `minimalCompletionStage`, `newIncompleteFuture` | JEP 266 |
| 12 | `exceptionallyAsync`, `exceptionallyCompose`·`exceptionallyComposeAsync` | |
| 19 | `resultNow`·`exceptionNow`·`state` (`Future` 기본 메서드 재정의) | |
| 25 | 기본 실행기가 `ForkJoinPool.asyncCommonPool()`로 (병렬도 1일 때 작업마다 새 스레드를 만들던 동작이 사라짐) | |

### 🔁 다른 언어로 치면

- **JavaScript**: `Promise`의 `then`이 `thenApply`·`thenCompose`를 겸해요(돌려준 값이 `Promise`면 자동으로 펼침). `catch`가 `exceptionally`, `finally`가 `whenComplete`, `Promise.all`·`Promise.race`가 `allOf`·`anyOf`예요. `async`/`await`로 사슬 없이 쓰는 게 지금의 표준이에요.
- **C#**: `Task.ContinueWith`가 있지만 `async`/`await`가 표준이에요. 자바의 가상 스레드 + 막히는 코드가 비슷한 단순함을 줘요(14-15).
- **Kotlin**: 코루틴의 `async { }`·`await()`과 `kotlinx.coroutines.future`로 `CompletableFuture`와 서로 바꿀 수 있어요.
- **Scala**: `Future`의 `map`·`flatMap`·`recover`가 같은 개념이고, `for` 문법으로 사슬을 써요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`CompletableFuture`를 쓰면 알아서 충분히 병렬로 돈다"
> **사실**: 실행기를 안 주면 공용 풀이고, 2코어에서는 스레드 1개예요. 막히는 조회 20개가 2,009 ms 걸렸어요(7절).

> [!bug] 🙅 흔한 오해: "`orTimeout`을 걸면 느린 작업이 중단된다"
> **사실**: 결과만 `TimeoutException`으로 정하고, 작업은 502 ms에 끝까지 돌았어요(6절). 작업에도 타임아웃을 걸어야 해요.

> [!bug] 🙅 흔한 오해: "`thenApply`는 앞 단계와 같은 스레드에서 돈다"
> **사실**: 앞 단계가 이미 끝났다면 `thenApply`를 **부른** 스레드에서 돌아요(실측 `main`). 타이밍에 따라 달라지니 실행 스레드에 기대는 코드는 `Async` + 실행기로 명시하세요.

### 🏭 20년차 실무 노트

- **사슬의 끝에는 늘 예외 처리.** `exceptionally`나 `handle`, 아니면 `join()`으로 예외를 꺼내는 곳이 있어야 해요. 코드 리뷰에서 "끝이 열린 사슬"을 찾으세요.
- **`join()`은 사슬의 맨 끝, 경계에서만.** 사슬 중간에서 `join()`하면 스레드가 막히고, 같은 풀 안이라면 스레드 기아 데드락까지 생길 수 있어요(13-12). 웹 프레임워크가 `CompletableFuture`를 돌려받을 수 있다면 `join()` 없이 그대로 돌려주세요.
- **용도별 실행기를 만들어 넘기세요.** "외부 API 호출용", "DB 조회용"처럼 나누면, 한쪽이 느려져도 다른 쪽이 버텨요(벌크헤드, 14-22). 스레드 이름에 용도를 넣으면 덤프에서 바로 보여요.
- **가상 스레드가 있다면 사슬 대신 막히는 코드도 고려하세요.** `CompletableFuture` 사슬은 스택 트레이스가 끊겨 디버깅이 어려워요. JDK 21+에서는 가상 스레드에서 평범하게 순서대로 쓰고, 병렬이 필요한 부분만 `CompletableFuture`나 구조적 동시성으로 나누는 방식이 읽기 쉬워요.

> [!danger] 🔥 실무 사고 — "재고 차감이 가끔 두 번 됐어요"
> **증상**: 주문 처리에서 재고 서비스 호출에 `supplyAsync(() -> stock.decrease(item), io).orTimeout(2, SECONDS)`를 쓰고, 시간 초과면 재시도하게 했어요. 재고 서비스가 느려진 날, 몇몇 상품의 재고가 주문 수보다 많이 줄었어요.
> **원인**: `orTimeout`은 `CompletableFuture`를 `TimeoutException`으로 완료할 뿐, 이미 보낸 재고 차감 요청을 멈추지 않았어요(6절). 첫 요청은 3초 만에 성공했고, 그 사이 시간 초과로 판단한 재시도가 같은 차감을 한 번 더 보냈어요.
> **해결**: HTTP 클라이언트 자체에 요청 타임아웃(1.5초)을 걸어 시간이 지나면 연결을 끊게 했고, 재고 차감 요청에 주문 번호 기반 멱등 키를 붙여 재고 서비스가 같은 요청을 두 번 처리하지 않게 했어요. 재시도는 "확실히 실패한 경우"에만 하도록 바꿨어요.
> **교훈**: `CompletableFuture`의 시간 제한은 **기다림의 시간 제한**이에요. 부작용이 있는 원격 호출은 작업 자체의 타임아웃과 멱등성으로 지키세요.

### 🎤 면접 포인트

> [!question]- Q. `CompletableFuture`는 `Future`와 무엇이 다른가요? `thenApply`와 `thenCompose`, 예외 처리는 어떻게 하나요?
> **답변 뼈대**: `Future`는 결과를 받으려면 `get()`으로 막고 기다려야 하고 이어 붙이는 기능이 없습니다. `CompletableFuture`는 결과가 들어오면 실행할 다음 단계를 미리 붙여 둘 수 있어서, 기다리는 스레드 없이 비동기 작업을 사슬로 잇고 합칠 수 있습니다. `thenApply`는 결과 값을 바꾸는 map이고, `thenCompose`는 결과로 또 다른 비동기 작업을 시작해 그 결과로 이어 주는 flatMap입니다. `thenApply`로 비동기 작업을 이으면 `CompletableFuture`가 두 겹이 됩니다. 독립적인 두 결과는 `thenCombine`, 여러 개는 `allOf`·`anyOf`로 합칩니다. 앞 단계가 실패하면 중간 단계는 건너뛰고 실패가 `CompletionException`으로 흘러가며, `exceptionally`로 대체값을, `handle`로 성공·실패 모두를 변환하고, `whenComplete`로 결과를 바꾸지 않고 로그를 남깁니다. 아무도 꺼내지 않은 예외는 조용히 사라지므로 사슬의 끝에서 반드시 처리합니다.
> **꼬리 질문** → "실무에서 주의할 점은?" → 첫째, 실행기를 안 주면 공용 풀을 쓰는데 크기가 코어 수 − 1이라 막히는 작업에 맞지 않습니다. 2코어에서 100 ms 조회 20개가 2초 걸렸고, 실행기를 주면 105 ms였습니다. 둘째, `orTimeout`이나 `cancel(true)`는 결과만 정하고 실행 중인 작업을 멈추지 않으니 작업 자체에도 타임아웃을 겁니다. 셋째, `Async`가 없는 단계는 앞 단계를 끝낸 스레드에서 돌 수 있어 막히는 코드를 넣으면 안 됩니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어, 공용 풀 병렬도 1): `CfDemo.java`(① 파이프라인, ② 실행 스레드 넷, ③ 예외 처리, ④ 버려진 예외, ⑤ 시간 제한, ⑥ 취소, ⑦ `anyOf`·`allOf`, ⑧ 실행기 셋, ⑨ 콜백 감싸기), 퀴즈 2(`main completer CompletionException/IOException`, 세 번)
- JDK 25 소스: `java/util/concurrent/CompletableFuture.java`(`result`·`stack` 필드, `AltResult`, `encodeThrowable`, `postComplete`, `cancel`과 그 문서, `ASYNC_POOL`, `arrangeTimeout`)
- API 문서: `CompletableFuture` 클래스 문서("Actions supplied for dependent completions of non-async methods may be performed by the thread that completes the current CompletableFuture, or by any other caller of a completion method"), `CompletionStage`
- JEP 266(More Concurrency Updates, 자바 9)
- Brian Goetz 외, 『Java Concurrency in Practice』(자바 8 이전이라 `CompletableFuture`는 없지만 6장의 작업 실행·취소 개념이 바탕)
