---
id: "15-04"
title: "Reactor 연산자 핵심"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 실무
status: 완료
animation: 계획
star: false
verified: 2026-11-11
versions: "Reactor 3.8"
tags: [spring, spring/reactive]
---

# 15-04. Reactor 연산자 핵심

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 비동기 데이터 흐름을 어떻게 변환하고 조합할까?
>
> 이 장을 마치면,
> - **마블 다이어그램**을 읽을 수 있어요
> - **`map` · `flatMap` · `concatMap` · `flatMapSequential` · `switchMap`의** 차이(순서 · 동시성 · 취소)를 **실행 결과로 설명하고 고를 수 있어요**
> - 필터링·축소(`filter` · `take` · `reduce` · `collectList`)와 조합(`zip` · `merge` · `concat` · `combineLatest`)을 쓸 수 있어요
> - `doOn*` 부수 효과, `buffer` · `window`로 묶기를 할 수 있어요
> - **"subscribe 안에서 subscribe"가** 왜 안 되는지 말할 수 있어요
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[15-03_Mono와_Flux|15-03 Mono와 Flux]] · 📌 기준 Reactor 3.8 (확인 2026-11-11)

> **한 줄 요약**: 연산자는 흐름을 바꾸는 **파이프 부품**이에요. 가장 중요한 갈림길은 **"변환 결과가 값인가, 또 다른 비동기 흐름인가"예요**. 값이면 `map`, 비동기(`Mono`·`Flux`)면 `flatMap` 계열인데, 여기서 다시 **순서를 지킬지**(`concatMap` · `flatMapSequential`)와 **동시에 몇 개까지 돌릴지**(`flatMap`의 동시성), **새 값이 오면 이전 걸 취소할지**(`switchMap`)를 골라요. 그리고 비동기 흐름을 기다리려고 **안에서 `subscribe()`하지 말고** 이 연산자들로 **이어 붙여요**.

🗺 **지금 어디쯤?** `리액티브` › `15 리액티브` › **Reactor 연산자** — [[15-03_Mono와_Flux|15-03]]에서 만든 흐름을 이제 변환·조합해요. 다음 장 [[15-05_스케줄러와_스레드|15-05]]에서 이 연산자들이 **어느 스레드에서** 도는지 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **마블 다이어그램** | 시간 축 위의 구슬(값)과 끝 표시(`\|` 완료, `X` 오류)로 연산자 동작을 그린 그림 |
| **안쪽(inner) 발행자** | `flatMap` 등에서 원소마다 만들어지는 `Mono`/`Flux` |
| **동시성(concurrency)** | 안쪽 발행자를 **동시에 몇 개까지** 구독하는가 |
| **평탄화(flatten)** | "흐름의 흐름"(`Flux<Mono<T>>`)을 하나의 흐름(`Flux<T>`)으로 펴는 것 |
| **부수 효과(side effect)** | 흐름을 바꾸지 않고 로그·지표 등 밖의 일을 하는 것 (`doOn*`) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**의 "주문 4건을 바리스타에게 보내고 결과를 모으기" 코드가 처음엔 이랬어요.

```java
orders.subscribe(order -> barista.make(order).subscribe(result -> results.add(result)));   // 안에서 또 subscribe
return results;                                                                              // 비어 있음
```

1. **결과가 비어 있다** — 바깥 흐름이 끝난 시점에 안쪽 작업은 **아직 진행 중**이었어요.
2. **오류가 사라진다** — 바리스타가 실패해도 바깥은 몰랐고, 로그에만 `ErrorCallbackNotImplemented`가 찍혔어요.
3. **순서·동시성 제어가 없다** — 주문 1번이 오래 걸리면 2·3·4번 결과가 먼저 섞여 들어왔고, 주문이 1,000건이면 1,000개가 한꺼번에 바리스타에게 몰렸어요.

연산자는 이 세 가지를 **선언적으로** 정해요. "안쪽 흐름을 이어 붙여 하나로"(`flatMap` 계열), "순서는?", "동시에 몇 개?", "오류는 바깥 흐름으로".

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 주문서(원소)가 컨베이어로 들어와요. 1번 주문은 300ms, 2번 100ms, 3번 200ms, 4번 50ms 걸려요.
>
> - **`map`** = 주문서에 **도장만** 찍어 넘기기. 바로 끝나는 동기 변환.
> - **`flatMap`** = 바리스타 여러 명에게 **동시에** 나눠 주고, **먼저 나온 잔부터** 내보내기 → 4, 2, 3, 1번 순. 가장 빠름.
> - **`concatMap`** = 바리스타 **한 명**이 1번 끝나야 2번 시작 → 1, 2, 3, 4번 순. 가장 느림.
> - **`flatMapSequential`** = 여럿이 **동시에** 만들되, 내보낼 땐 **주문 순서대로 줄 세우기** → 1, 2, 3, 4번 순, 빠름.
> - **`switchMap`** = 새 주문이 오면 **만들던 걸 버리고** 새 주문 시작(검색창 자동완성처럼 "최신만 중요").
>
> **비유와 실제가 다른 점**: 바리스타 수는 정해져 있지 않아요. `flatMap`은 기본으로 **최대 256개**까지 동시에 안쪽 흐름을 구독해요(5.1 T6). 하류 API가 감당 못 하면 동시성을 직접 줄여야 해요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 마블 다이어그램 읽기

```
입력 :  ──1────2────3────4──|
         flatMap(i -> 비동기 i)
출력 :  ───────4──2────3─────1──|      (끝나는 순서대로)
```

- 가로는 시간, 구슬은 `onNext`, `|`는 `onComplete`, `X`는 `onError`.
- 레퍼런스의 각 연산자 자바독에 이런 그림이 있어요. **위 줄이 입력, 가운데 상자가 연산자, 아래 줄이 출력**이에요.

### 4.2 변환 — 값이냐 흐름이냐

> [!todo] 🎬 애니메이션 계획 — `15-04-flatmap-vs-concatmap.svg`
> 위쪽 컨베이어에 1·2·3·4번 구슬이 들어오고, 각 구슬이 바리스타 칸으로 들어가 서로 다른 시간(300·100·200·50ms) 뒤에 잔이 되어 나와요. 왼쪽 레인(`flatMap`)은 4→2→3→1 순으로 섞여 나오고 전체 300ms, 가운데 레인(`concatMap`)은 1번이 끝날 때까지 2번이 대기해 1→2→3→4 순으로 650ms, 오른쪽 레인(`flatMapSequential`)은 동시에 만들되 출구에서 순서를 기다려 1→2→3→4 순으로 300ms. 아직 제작 전이라 아래 표와 5.1 결과로 대신해요.

| 연산자 | 함수 반환 | 안쪽 구독 | 출력 순서 | 5.1 (300·100·200·50ms) |
|---|---|---|---|---|
| `map` | **값** `T → R` | — | 입력 순서 | `[1000, 2000, 3000, 4000]` |
| `flatMap` | **발행자** `T → Publisher<R>` | **동시**(기본 최대 256) | **끝나는 순서** | `[4, 2, 3, 1]` **300ms** |
| `flatMap(f, 2)` | 발행자 | 동시 **2개까지** | 끝나는 순서 | `[2, 1, 3, 4]` 351ms |
| `concatMap` | 발행자 | **하나씩**(이전이 끝나야 다음) | 입력 순서 | `[1, 2, 3, 4]` **652ms** |
| `flatMapSequential` | 발행자 | 동시 | **입력 순서**(앞이 끝날 때까지 버퍼링) | `[1, 2, 3, 4]` **302ms** |
| `switchMap` | 발행자 | 하나만, **새 원소가 오면 이전 취소** | — | 120ms 간격 입력 → `[2, 4]` |

고르는 기준:
- 결과가 **값**이면 `map`. 함수가 `Mono`를 돌려주는데 `map`을 쓰면 `Flux<Mono<R>>`이 되고 안쪽은 **구독되지 않아요**.
- 순서 상관없고 빠르게 → `flatMap`(필요하면 동시성 제한).
- **순서가 중요**(이벤트 처리 순서, 같은 계좌 거래) → `concatMap`(느림) 또는 `flatMapSequential`(빠르지만 메모리 버퍼).
- **최신 요청만 의미**(검색어 입력, 화면 전환) → `switchMap`.
- `Mono`에서는 `flatMap`(결과 `Mono`), `flatMapMany`(결과 `Flux`), 끝나고 다른 일만 할 땐 `then(…)`·`thenReturn(v)`.

### 4.3 필터링 · 축소

| 분류 | 연산자 | 5.2 (`[4500, 5000, 3000, 6500, 5000, 4000]`) |
|---|---|---|
| 거르기 | `filter`, `distinct`, `take(n)`, `skip(n)`, `takeWhile`, `takeUntil` | `filter(≥5000)` = `[5000, 6500, 5000]`, `distinct` = 5개, `take(2)`, `skip(4)` |
| 축소 → `Mono` | `reduce`, `count`, `collectList`, `collectMap`, `collectMultimap`, `all`, `any` | 합 28000, 개수 6, 비쌈/보통 그룹 |
| 빈 결과 | `defaultIfEmpty(v)`, `switchIfEmpty(대체 흐름)` | 빈 `reduce` → 빈 `Mono`, `defaultIfEmpty(0)` → 0 |

`collectList()`는 **모든 원소를 메모리에 모아요**. 끝이 없거나 아주 큰 흐름엔 쓰지 않아요.

### 4.4 조합

| 연산자 | 동작 | 5.3 (A: 100ms 간격 3개, B: 150ms 간격 2개) |
|---|---|---|
| `zip` | 각 소스에서 **하나씩 짝지어**, 가장 짧은 쪽에 맞춤 | `[A1+B1, A2+B2]` |
| `merge` | 오는 대로 **섞어서** | `[A1, B1, A2, B2, A3]` |
| `concat` | 앞 소스가 **끝난 뒤** 다음 소스 구독 | `[A1, A2, A3, B1, B2]` |
| `combineLatest` | 어느 쪽이든 새 값이 오면 **각자의 최신 값**으로 조합 | `[A1+B1, A2+B1, A3+B1, A3+B2]` |
| `Mono.zip(m1, m2)` | 둘 다 끝나면 튜플 — **병렬 대기** | 200ms + 300ms → **302ms** |
| `Mono.when(…)` | 모두 끝나기만 기다림(`Mono<Void>`) | |

`Mono.zip`은 "메뉴와 재고를 **동시에** 조회해 합치기"의 기본 도구예요. 순서대로 `flatMap`하면 500ms, `zip`이면 300ms예요. 단, **하나라도 비어 있으면 결과도 비어요**(5.3 C6) — 빈 값 가능성이 있으면 `defaultIfEmpty`로 채워 두세요.

### 4.5 부수 효과 `doOn*`

| 연산자 | 언제 |
|---|---|
| `doOnSubscribe` · `doOnRequest` | 구독 · 요청 |
| `doOnNext` | 원소마다 |
| `doOnError` · `doOnComplete` · `doOnCancel` | 각 종료 |
| `doFinally(signalType)` | 어떻게 끝나든 마지막에 한 번 (정리용) |

5.4의 순서: `doOnSubscribe → doOnRequest(무제한) → doOnNext 1 → subscriber 1 → doOnNext 2 → subscriber 2 → doOnComplete → doFinally onComplete`. `doOn*`은 **관찰용**이에요. 여기서 값을 바꾸거나 다른 비동기 작업을 시작하면 안 돼요(그건 `map`·`flatMap`의 일).

### 4.6 묶기 — `buffer` · `window`

| 연산자 | 결과 | 5.5 |
|---|---|---|
| `buffer(n)` | `Flux<List<T>>` | `range(1,8).buffer(3)` = `[[1,2,3],[4,5,6],[7,8]]` |
| `bufferTimeout(n, 시간)` | n개가 차거나 시간이 지나면 | 50ms 간격, (5, 120ms) = `[[1,2,3],[4,5,6],[7]]` |
| `window(n)` | `Flux<Flux<T>>` — 리스트 대신 **작은 흐름** | 창별 합 `[6, 15, 15]` |

`buffer`는 일괄 저장(INSERT 묶기)·배치 API 호출에, `window`는 묶음을 다시 흐름으로 처리할 때 써요.

### 4.7 subscribe 안에서 subscribe — 왜 안 될까

2절의 코드를 실행하면(5.6):
- 바깥이 **끝난 시점에 결과는 `[]`**(N1) — 안쪽은 따로 돌고 있어요. 400ms 뒤에야 다 찼어요(N2).
- 안쪽 오류는 **바깥 `onError`로 오지 않고**(`[]`, N3) 로그에 `ErrorCallbackNotImplemented`만 남아요.
- 취소·배압·컨텍스트([[15-07_Context와_컨텍스트_전파|15-07]])도 안쪽으로 전달되지 않아요.

`flatMap`으로 이어 붙이면 안쪽이 **바깥 흐름의 일부**가 돼서, 오류가 바깥으로 오고(N4 — 첫 오류에서 흐름이 끝나고 `onErrorResume`이 처리), 끝나는 시점·취소·동시성이 하나로 관리돼요.

---

## 5. 🟡 코드로 보기

> 실험 공통: `make(order)`는 주문 번호별로 300·100·200·50ms 뒤에 결과를 내는 `Mono`예요. `import`는 생략했어요.

### 5.1 변환 연산자 — 실행해 보기

```java
Flux.just(1, 2, 3, 4).flatMap(Cafe::make);              // T2
Flux.just(1, 2, 3, 4).concatMap(Cafe::make);            // T3
Flux.just(1, 2, 3, 4).flatMapSequential(Cafe::make);    // T4
Flux.just(1, 2, 3, 4).flatMap(Cafe::make, 2);           // T5 동시성 2
Flux.just(1, 2, 3, 4).delayElements(Duration.ofMillis(120)).switchMap(Cafe::make);   // T7
```

```
// 결과 (Reactor 3.8.7)
T1 map               = [1000, 2000, 3000, 4000]
T2 flatMap           = [4번(50ms), 2번(100ms), 3번(200ms), 1번(300ms)] 300ms
T3 concatMap         = [1번(300ms), 2번(100ms), 3번(200ms), 4번(50ms)] 652ms
T4 flatMapSequential = [1번(300ms), 2번(100ms), 3번(200ms), 4번(50ms)] 302ms
T5 flatMap(동시성 2)  = [2번(100ms), 1번(300ms), 3번(200ms), 4번(50ms)] 351ms
T6 flatMap 기본 최대 동시 내부 구독 = 257   (1,000개 입력, 기본 256 + 측정 경계 오차)
T7 switchMap         = [2번(100ms), 4번(50ms)] 534ms
```

- **T5**: 동시성 2라 1·2번이 먼저 시작, 2번이 100ms에 끝나자 3번 시작(→300ms), 1번이 300ms에 끝나자 4번 시작(→350ms).
- **T6**: `flatMap`의 기본 동시성은 `Queues.SMALL_BUFFER_SIZE`(256)예요. 측정값 257은 카운터를 내리는 `doFinally`가 다음 안쪽 구독보다 늦게 돌아 생긴 겹침이에요(8절). 하류 API에 1,000개를 보내도 한꺼번에 1,000개가 가진 않지만, **256개는 동시에 가요**.
- **T7**: 1번(120ms에 도착, 420ms에 끝날 예정)은 2번이 240ms에 오자 **취소**, 2번은 340ms에 끝나 출력, 3번은 4번(480ms)에 취소, 4번은 530ms에 출력.

### 5.2~5.5 필터링 · 조합 · 부수 효과 · 묶기 — 실행 결과

```
F1 filter(>=5000) = [5000, 6500, 5000] / distinct = [4500, 5000, 3000, 6500, 4000] / take(2) = [4500, 5000] / skip(4) = [5000, 4000]
F2 reduce(합) = 28000 / count = 6 / collectMultimap = {비쌈=[5000, 6500, 5000], 보통=[4500, 3000, 4000]}
F3 빈 Flux.reduce → 값 있음? false / defaultIfEmpty(0) = 0
C1 zip = [A1+B1, A2+B2]                     C2 merge = [A1, B1, A2, B2, A3]
C3 concat = [A1, A2, A3, B1, B2]            C4 combineLatest = [A1+B1, A2+B1, A3+B1, A3+B2]
C5 Mono.zip(200ms, 300ms) = 메뉴,12 302ms    C6 zip에 빈 Mono → 값 있음? false
D1 doOn* 순서 = [doOnSubscribe, doOnRequest 9223372036854775807, doOnNext 1, subscriber 1,
                doOnNext 2, subscriber 2, doOnComplete, doFinally onComplete]
W1 buffer(3) = [[1, 2, 3], [4, 5, 6], [7, 8]]
W2 window(3) → 창별 합 = [6, 15, 15]
W3 bufferTimeout(5, 120ms) = [[1, 2, 3], [4, 5, 6], [7]]
```

### 5.6 subscribe 안에서 subscribe vs flatMap — 실행해 보기

```java
Flux.just(1, 2, 3, 4).subscribe(i -> make(i).subscribe(bad::add), e -> {}, latch::countDown);   // ✗
Flux.just(1, 2).subscribe(i -> Mono.error(new IllegalStateException("바리스타 부재 " + i)).subscribe(),
                          e -> errors.add(e.getMessage()));                                       // ✗ 오류 흐름
Flux.just(1, 2).flatMap(i -> Mono.error(new IllegalStateException("바리스타 부재 " + i)))
    .onErrorResume(e -> Mono.just("처리됨: " + e.getMessage()));                                   // ✓
```

```
N1 바깥 완료 시점의 결과 = []    (안쪽은 아직 진행 중)
N2 400ms 뒤 = [4번(50ms), 2번(100ms), 3번(200ms), 1번(300ms)]
   reactor.core.Exceptions$ErrorCallbackNotImplemented: java.lang.IllegalStateException: 바리스타 부재 1   ← 로그로만
   reactor.core.Exceptions$ErrorCallbackNotImplemented: java.lang.IllegalStateException: 바리스타 부재 2
N3 안쪽 오류가 바깥 onError로 = []   (오류가 흐름에서 사라짐)
N4 flatMap으로 = [처리됨: 바리스타 부재 1]   (첫 오류에서 흐름이 끝나고 onErrorResume이 대체)
```

### 5.7 ☕ Spring Café 실무 — 주문 화면 한 번에 조립하기

```java
Mono<OrderPage> page(long orderId) {
    Mono<Order> order = orders.findById(orderId);
    return order.flatMap(o -> Mono.zip(                                            // ① 주문을 먼저, 그다음 병렬로
            menu.find(o.menuId()),
            payments.status(o.id()).defaultIfEmpty(PaymentStatus.PENDING),        // ② zip은 빈 값에 약함
            points.balance(o.memberId()).timeout(Duration.ofMillis(300), Mono.just(0)))   // ③ 느린 곳은 대체값
        .map(t -> new OrderPage(o, t.getT1(), t.getT2(), t.getT3())));
}

Flux<Receipt> printAll(Flux<Order> today) {
    return today.flatMap(o -> printer.print(o), 4);                               // ④ 프린터 4대만큼만 동시
}
```

① 의존이 있는 건 `flatMap`으로 순서대로, 의존 없는 셋은 `Mono.zip`으로 **동시에**. ② `zip`은 하나라도 비면 전체가 비니 기본값으로 채워요. ③ 느린 하위 호출은 `timeout`으로 한계를 둬요([[15-06_에러_처리와_재시도|15-06]]). ④ 하위 자원 수에 맞춰 `flatMap` 동시성을 제한해요.

> [!example] 🧪 직접 해보기
> 1. 5.1의 `flatMap(Cafe::make)`를 `map(Cafe::make)`로 바꾸고 결과 타입과 실행 여부를 보세요. `Flux<Mono<String>>`이 되고 바리스타는 아무도 일하지 않아요.
> 2. 5.7의 `Mono.zip` 셋을 `flatMap` 체인으로 바꿔 시간 차이를 재 보세요.
> 3. 검색창 시뮬레이션: 100ms마다 글자가 하나씩 오는 `Flux`에 `switchMap(q -> search(q))`(각 150ms)를 걸고, 마지막 검색 결과만 나오는지 확인해요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`flatMap`은 순서를 지킨다"
> **왜 그렇게 생각하기 쉬울까?** 동기 컬렉션의 `flatMap`(Stream)은 순서를 지키니까요.
> ✅ **사실**: Reactor의 `flatMap`은 안쪽을 **동시에** 구독해 **끝나는 순서대로** 내보내요(T2: 4, 2, 3, 1). 순서가 필요하면 `concatMap`이나 `flatMapSequential`.

> [!failure] ❌ 오해 2: "`doOnNext`에서 저장 같은 작업을 해도 된다"
> **왜 그렇게 생각하기 쉬울까?** 원소마다 불리니 편해요.
> ✅ **사실**: `doOnNext` 안에서 `Mono`를 반환하는 작업을 부르면 **구독되지 않거나**(반환값 무시), 직접 `subscribe()`하면 5.6의 문제(흐름에서 떨어짐)가 생겨요. 비동기 작업은 `flatMap`/`concatMap`, `doOn*`은 로그·지표용.

> [!failure] ❌ 오해 3: "`Mono.zip`은 하나가 비어도 나머지로 결과를 만든다"
> **왜 그렇게 생각하기 쉬울까?** "가능한 것만 합치기"를 기대하니까요.
> ✅ **사실**: 하나라도 **비어 있으면 결과도 빈 `Mono`예요**(C6). 빈 값이 정상인 소스엔 `defaultIfEmpty`를 붙여요(5.7 ②).

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `flatMap`으로 하위 시스템 폭주
> **증상**: 주문 10,000건 재처리 배치가 결제사 API에 수백 개 동시 요청을 보내 429·타임아웃이 쏟아졌어요.
> **원인**: `flatMap` 기본 동시성 256(T6).
> **해결**: `flatMap(f, 하위가 감당할 수)` 또는 `concatMap`, 필요하면 속도 제한(`delayElements`, `limitRate`). 커넥션 풀 크기와 맞춰요.

> [!warning] ⚠️ 함정 2: 큰 흐름에 `collectList`
> **증상**: 주문 내역 내보내기에서 메모리 부족.
> **원인**: 수백만 건을 `collectList()`로 한 리스트에 모았어요.
> **해결**: 흐름 그대로 내보내기(스트리밍 응답, [[15-13_SSE_WebSocket_RSocket|15-13]])나 `buffer(n)`으로 묶어 처리.

> [!warning] ⚠️ 함정 3: 순서가 중요한데 `flatMap`
> **증상**: 같은 계좌의 입금·출금 이벤트가 뒤바뀌어 잔액이 음수가 됐어요.
> **원인**: `flatMap`이 끝나는 순서로 처리했어요.
> **해결**: 키(계좌)별로 `groupBy` 후 그룹 안에서 `concatMap`, 전체 순서가 필요하면 `concatMap`.

**베스트 프랙티스**

- **값이면 `map`, 비동기면 `flatMap` 계열** — `Mono`를 `map`하지 않기.
- **순서·동시성·취소를 명시** — `flatMap(f, n)` / `concatMap` / `flatMapSequential` / `switchMap`.
- **병렬 조회는 `Mono.zip`**, 빈 값은 `defaultIfEmpty`.
- **`doOn*`은 관찰만**, 정리는 `doFinally`.
- **안에서 `subscribe()` 금지** — 이어 붙이기.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스로 확인 1 — `flatMap`의 동시성과 선요청 (펼치기)
> - `Flux#flatMap(mapper)`는 `flatMap(mapper, Queues.SMALL_BUFFER_SIZE, Queues.XS_BUFFER_SIZE)`를 불러요 — 최대 동시 안쪽 구독 256, 안쪽별 선요청 32. 위쪽(바깥 소스)으로는 처음에 동시성만큼(256) 요청하고, 안쪽이 끝날 때마다 보충해요([[15-02_Reactive_Streams와_배압|15-02]]).
> - `concatMap`은 3.8.7에서 `FluxConcatMapNoPrefetch`예요. 바깥에 **미리 요청하지 않고**, 안쪽 하나가 끝나고 하류 요청이 있을 때만 다음 원소를 1개 요청해 구독해요(자바독: "no prefetching is done on the source"). `switchMap`도 `FluxSwitchMapNoPrefetch`예요.
> - `flatMapSequential`은 동시성 256 · 안쪽 선요청 32로 안쪽을 동시에 구독하되 **결과를 안쪽별 큐에 모아** 앞 순서가 끝날 때 내보내요(그래서 메모리 사용).
> - 5.1 T6이 256이 아니라 257로 찍힌 이유: 카운터를 내리는 `doFinally`는 완료 신호를 하류(`flatMap`)에 넘긴 **뒤에** 돌아요. 그 사이 `flatMap`이 다음 원소를 요청해 새 안쪽을 구독하니 순간적으로 하나가 겹쳐 보여요.
>
> 📁 `reactor-core` 3.8.7 — `Flux#flatMap` · `#concatMap` · `#flatMapSequential` · `#switchMap`, `Queues.SMALL_BUFFER_SIZE`(256) · `XS_BUFFER_SIZE`(32), `FluxConcatMapNoPrefetch`, `FluxMergeSequential`

> [!info]- 🔬 소스로 확인 2 — 오류 콜백이 없을 때 (펼치기)
> - `subscribe(consumer)`처럼 오류 처리기 없이 구독한 흐름에서 오류가 나면, Reactor는 `Exceptions.errorCallbackNotImplemented(e)`로 감싸 `Operators.onErrorDropped` 훅을 거쳐 **로그로만** 남겨요(5.6의 `ErrorCallbackNotImplemented`). 흐름 밖에서 구독했기 때문에 바깥은 알 길이 없어요.
>
> 📁 `reactor-core` 3.8.7 — `LambdaSubscriber#onError`, `Operators#onErrorDropped`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Rx.NET(2009) · RxJava(2013) | 연산자 어휘와 마블 다이어그램 정립 | 이름 대부분이 그대로 이어짐 |
> | Reactor 3.0 (2016) | Reactive Streams 기반 연산자 재구현, 퓨전(fusion) 최적화 | |
> | 3.4 (2020) | `Sinks` API, 선요청 없는 `concatMap(f, 0)` 구현 추가 | 3.4.0의 기본 `concatMap(f)`는 아직 선요청 있는 구현 |
> | 3.5 (2022) | **기본 `concatMap(f)` · `switchMap(f)`가 선요청 없는 구현으로** | 바깥에 미리 당겨 오지 않아 취소·지연 원소 처리가 자연스러움 |
> | 3.8 (2025) | 이 장의 기준 | |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **값 → `map`, 비동기 → `flatMap` 계열**.
> - `flatMap` = 동시(기본 256)·끝나는 순서, `concatMap` = 하나씩·순서, `flatMapSequential` = 동시·순서, `switchMap` = 최신만(이전 취소).
> - 조합: `zip`(짝), `merge`(섞기), `concat`(이어서), `combineLatest`(최신끼리), `Mono.zip`(병렬 대기, 빈 값 주의).
> - `doOn*`은 관찰만, `buffer`/`window`로 묶기, `collectList`는 작은 흐름만.
> - **subscribe 안의 subscribe 금지** — 결과·오류·취소가 흐름에서 떨어져요.
> - 🔑 **한 문장 암기**: "**도장만 찍으면 map, 바리스타에게 맡기면 flatMap — 순서가 필요하면 concat, 최신만 원하면 switch.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[15-03_Mono와_Flux|15-03 Mono·Flux]], [[15-02_Reactive_Streams와_배압|15-02 선요청]]
- 이 장을 기반으로 하는 개념: [[15-05_스케줄러와_스레드|15-05 스케줄러]] → [[15-06_에러_처리와_재시도|15-06 에러·재시도]] → [[15-11_WebClient_심화|15-11 WebClient 병렬 호출]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** `make`가 5절과 같을 때(1번 300ms, 2번 100ms, 3번 200ms, 4번 50ms) 결과 순서와 대략의 시간은?
- (a) `Flux.just(4, 3, 2, 1).concatMap(this::make)`
- (b) `Flux.just(1, 2, 3, 4).flatMap(this::make, 1)`
- (c) `Flux.just(1, 2, 3, 4).flatMapSequential(this::make, 2)`

> [!success]- 정답과 해설
> (a) `[4, 3, 2, 1]`, 약 650ms(50+200+100+300) — 입력 순서대로 하나씩.
> (b) `[1, 2, 3, 4]`, 약 650ms — 동시성 1이면 `concatMap`과 같아요.
> (c) `[1, 2, 3, 4]`, 약 350ms — 1·2 동시 시작, 2가 100ms에 끝나 3 시작(→300ms), 1이 300ms에 끝나 4 시작(→350ms). 출력은 순서대로.

**문제 2. (버그 찾기)** 문제 세 가지는?

```java
Flux<Receipt> process(Flux<Order> orders) {
    return orders
        .doOnNext(o -> auditLog.save(o))                       // Mono<Void> 반환
        .map(o -> payment.charge(o))                           // Mono<Receipt> 반환
        .flatMap(r -> r);                                      // ???
}
```

> [!success]- 정답과 해설
> 1. **`doOnNext`에서 `auditLog.save(o)`** — 반환된 `Mono`가 구독되지 않아 감사 로그가 저장되지 않아요. `concatMap(o -> auditLog.save(o).thenReturn(o))`처럼 흐름에 넣어요.
> 2. **`map`으로 `Mono`를 만듦** — `Flux<Mono<Receipt>>`가 돼요. 다음 줄의 `flatMap(r -> r)`이 우연히 평탄화하지만, 처음부터 `flatMap(o -> payment.charge(o))`가 맞아요.
> 3. **결제 동시성 무제한(256)** — 결제사에 몰려요. `flatMap(…, n)`이나 `concatMap`으로 제한하고, 같은 주문의 순서가 중요하면 `concatMap`.

**문제 3. (설계 선택)** 각 상황에 맞는 연산자는?
- (A) 상품 상세 화면: 상품·리뷰·재고 세 API를 동시에 불러 합침
- (B) 이벤트 로그를 받은 순서대로 DB에 반영
- (C) 지도에서 사용자가 화면을 옮길 때마다 주변 매장 조회(마지막 화면만 의미)
- (D) 주문 1,000건을 결제 API(동시 10개까지 허용)로 처리, 순서 무관

> [!success]- 정답과 해설
> (A) **`Mono.zip`**. (B) **`concatMap`**. (C) **`switchMap`**. (D) **`flatMap(f, 10)`**.

---

## 12. 🎤 면접 질문

> [!question]- Q. `map`과 `flatMap`, `concatMap`의 차이는요?
> `map`은 원소를 동기적으로 다른 값으로 바꾸고, `flatMap`은 원소마다 `Mono`·`Flux`를 만들어 그 결과를 하나의 흐름으로 펼칩니다. `flatMap`은 안쪽을 동시에(기본 최대 256개) 구독해 끝나는 순서대로 내보내므로 빠르지만 순서가 섞입니다. `concatMap`은 안쪽을 하나씩 순서대로 구독해 순서를 지키지만 느리고, `flatMapSequential`은 동시에 구독하되 결과를 버퍼링해 입력 순서로 내보냅니다.
>
> ↳ **꼬리 질문**: `subscribe` 안에서 `subscribe`하면 왜 안 되나요? → 안쪽이 바깥 흐름과 분리돼 바깥이 끝나도 안쪽은 진행 중이고, 안쪽 오류가 바깥 `onError`로 전달되지 않으며, 취소·배압·컨텍스트도 이어지지 않습니다. `flatMap` 계열로 이어 붙여야 합니다.

> [!question]- Q. 여러 API를 병렬로 호출해 합치려면요?
> 서로 의존이 없으면 `Mono.zip`으로 동시에 구독해 모두 끝났을 때 튜플로 합칩니다. 하나라도 비면 결과가 비므로 빈 값이 가능한 쪽에 `defaultIfEmpty`를 두고, 느린 쪽엔 `timeout`과 대체값을 둡니다. 개수가 많은 목록이면 `flatMap`에 동시성 제한을 줍니다.

---

## ✅ 셀프 체크

- [ ] 마블 다이어그램을 읽을 수 있다
- [ ] `map` · `flatMap` · `concatMap` · `flatMapSequential` · `switchMap`을 순서·동시성·취소로 구분할 수 있다
- [ ] `zip` · `merge` · `concat` · `combineLatest`의 결과를 예측할 수 있다
- [ ] `doOn*`의 역할과 한계, `buffer`/`window`를 쓸 수 있다
- [ ] subscribe 안의 subscribe가 왜 안 되는지 설명하고 `flatMap`으로 고칠 수 있다

## 📚 참고 자료

- [Reactor Reference — Which operator do I need?](https://projectreactor.io/docs/core/release/reference/apdx-operatorChoice.html) · [Flux Javadoc (마블 다이어그램)](https://projectreactor.io/docs/core/release/api/reactor/core/publisher/Flux.html)
- 소스 대조: `reactor-core` 3.8.7 — `Flux#flatMap`(기본 동시성 `Queues.SMALL_BUFFER_SIZE` 256, 안쪽 선요청 `XS_BUFFER_SIZE` 32), `FluxConcatMapNoPrefetch`, `FluxSwitchMapNoPrefetch`, `FluxMergeSequential`, `LambdaSubscriber`(`errorCallbackNotImplemented`). 3.4.0 · 3.5.0 jar의 `concatMap(f)` · `switchMap(f)` 바이트코드 비교
- 실행 확인: 변환 연산자 순서·시간(T1~T7), 필터·축소(F1~F3), 조합(C1~C6), `doOn*` 순서(D1), 묶기(W1~W3), subscribe 중첩 vs `flatMap`(N1~N4) — Reactor 3.8.7 · JDK 21

---

⬅️ 이전: [[15-03_Mono와_Flux|15-03 Project Reactor]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-05_스케줄러와_스레드|15-05 스케줄러와 스레드]]
