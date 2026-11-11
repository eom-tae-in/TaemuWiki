---
id: "15-03"
title: "Project Reactor — Mono와 Flux"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 실무
status: 완료
animation: 계획
star: false
verified: 2026-11-11
versions: "Reactor 3.8 · Spring Boot 4.1"
tags: [spring, spring/reactive]
---

# 15-03. Project Reactor — Mono와 Flux

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: '구독하기 전엔 아무 일도 일어나지 않는다'는 건 무슨 뜻일까?
>
> 이 장을 마치면,
> - **`Mono`(0..1)와 `Flux`(0..N)**를 구분하고 언제 무엇을 돌려줄지 **고를 수 있어요**
> - 생성 연산자 **`just` · `fromCallable` · `defer` · `create` · `generate`**의 실행 시점 차이를 **실행 결과로 설명할 수 있어요**
> - **조립 시점(assembly)과 구독 시점(subscription)**을 구분할 수 있어요
> - **Cold vs Hot** 발행자와 `share` · `replay` · `Sinks`를 상황에 맞게 쓸 수 있어요
> - **`block()`이 언제 위험한지**(논블로킹 스레드) 알아요
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[15-02_Reactive_Streams와_배압|15-02 Reactive Streams]] · 📌 기준 Reactor 3.8 (확인 2026-11-11)

> **한 줄 요약**: `Mono`와 `Flux`는 **"데이터가 앞으로 흘러갈 파이프라인의 설계도"**예요. `map`·`filter`를 이어 붙이는 건 **조립**일 뿐이고, 누군가 **`subscribe()`하는 순간** 비로소 데이터가 흐르고 부작용이 일어나요. 그래서 `Mono.just(계산())`는 조립할 때 계산하고, `Mono.fromCallable(() -> 계산())`은 **구독할 때마다** 계산해요. 기본은 **구독자마다 처음부터 새로 흐르는 Cold**이고, 여러 구독자가 **한 흐름을 나눠 보려면 Hot**(`share`·`replay`·`Sinks`)으로 바꿔요.

🗺 **지금 어디쯤?** `리액티브` › `15 리액티브` › **Mono와 Flux** — [[15-02_Reactive_Streams와_배압|15-02]]의 `Publisher` 계약을 Reactor가 어떻게 구현했는지 봐요. 다음 장 [[15-04_Reactor_연산자|15-04]]에서 이 파이프라인을 변환·조합하는 연산자를 배워요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **`Mono<T>`** | 값이 **0개 또는 1개**인 비동기 결과 (한 건 조회, 저장 결과) |
| **`Flux<T>`** | 값이 **0개 이상 N개**인 비동기 흐름 (목록, 스트림) |
| **조립(assembly)** | 연산자를 이어 붙여 파이프라인을 **만드는** 것. 아직 아무것도 실행되지 않음 |
| **구독(subscription)** | `subscribe()`로 파이프라인을 **작동**시키는 것. 이때부터 데이터가 흐름 |
| **Cold 발행자** | 구독자마다 **처음부터 새로** 데이터를 만들어 줌 (기본값) |
| **Hot 발행자** | 구독과 상관없이 흐르는 데이터를 **여러 구독자가 함께** 봄. 늦게 오면 앞부분을 놓침 |
| **`Sinks`** | 코드에서 **직접 신호를 밀어 넣는** Hot 발행자 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 팀이 처음 Reactor 코드를 썼을 때 이런 버그들이 나왔어요.

1. **아무 일도 안 일어난다** — `orderRepository.save(order).map(...)`을 호출했는데 DB에 저장이 안 됐어요. 반환값을 **구독하지 않았거든요**. 컨트롤러가 반환하지도, `subscribe()`하지도 않았어요.
2. **너무 일찍 일어난다** — `Mono.just(paymentClient.pay(order))`로 "결제를 리액티브하게" 했는데, 재시도(`retry`)를 걸어도 결제가 **다시 시도되지 않았어요**. `just`는 조립할 때 이미 결제를 한 번 해 버리고 그 결과만 담아 두거든요.
3. **두 번 일어난다** — 같은 `Mono`를 두 곳에서 구독했더니 외부 API가 **두 번** 불렸어요. Cold라서 구독마다 새로 실행돼요.
4. **멈춘다** — 이벤트 루프 안에서 `block()`을 불러 `IllegalStateException`이 났어요.

이 장은 이 네 가지를 한 번에 정리해요: **언제 실행되는가**(조립 vs 구독, 생성 연산자의 차이), **몇 번 실행되는가**(Cold vs Hot), **어디서 기다리면 안 되는가**(`block`).

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> - **조립** = **레시피 카드** 작성. "원두 갈기 → 추출 → 우유 붓기"를 적어 두는 것만으로 커피가 나오진 않아요.
> - **구독** = 손님이 **주문**하는 순간. 그제야 바리스타가 레시피대로 만들어요.
> - **`just`** = 미리 내려 둔 **보온병 커피**. 레시피 카드를 쓸 때 이미 커피를 내렸고, 손님이 몇 명이 와도 **같은 보온병**에서 따라요.
> - **`fromCallable` / `defer`** = **주문마다 새로 내리는** 커피.
> - **Cold** = 손님마다 처음부터 **개인 공연**을 해 주는 버스커. **Hot** = 정해진 시간에 시작하는 **라이브 공연**. 늦게 온 손님은 앞 곡을 못 들어요(`share`). **녹음해 둔 마지막 두 곡을 들려주는**(`replay(2)`) 공연도 있어요.
>
> **비유와 실제가 다른 점**: 진짜 레시피 카드는 한 번 쓰면 끝이지만, Reactor 파이프라인은 **불변 객체**라서 연산자를 붙일 때마다 **새 파이프라인**이 만들어져요. `flux.map(...)`의 반환값을 버리면 그 `map`은 사라져요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 `Mono` vs `Flux`

| | `Mono<T>` | `Flux<T>` |
|---|---|---|
| 개수 | 0 또는 1 | 0..N (무한 가능) |
| 끝 신호 | `onNext` 후 `onComplete`, 또는 `onComplete`만(비어 있음), 또는 `onError` | `onNext`×N 후 `onComplete` 또는 `onError` |
| 예 | `findById`, `save`, HTTP 응답 하나 | `findAll`, SSE 스트림, 메시지 구독 |
| 변환 | `flatMapMany` → `Flux` | `next()`·`collectList()`·`reduce` → `Mono` |

"없음"은 `null`이 아니라 **빈 `Mono`**(`Mono.empty()`)로 표현해요. `Mono.just(null)`은 바로 `NullPointerException`이에요(5.2 C5). 값이 `null`일 수 있으면 `Mono.justOrEmpty(…)`나 `fromCallable`(반환값 `null` → 빈 `Mono`)을 써요(C4).

### 4.2 조립 vs 구독

> [!todo] 🎬 애니메이션 계획 — `15-03-assembly-subscribe.svg`
> 왼쪽에서 `Flux.just` → `map` → `filter` 블록이 레고처럼 하나씩 끼워지는데 구슬(데이터)은 전혀 움직이지 않는 조립 장면(캡션 "조립: 아무 일도 없음"). 이어서 오른쪽 끝에서 `subscribe()` 스위치를 켜면, 구독 신호가 **오른쪽 → 왼쪽**으로 거슬러 올라가 소스에 닿고(`onSubscribe`, `request`), 그제야 구슬이 **왼쪽 → 오른쪽**으로 흘러나오는 장면. 아직 제작 전이라 아래 결과와 설명으로 대신해요.

```java
Flux<String> pipeline = Flux.just("아메리카노", "라떼")
    .doOnSubscribe(s -> log.add("구독됨"))
    .map(c -> { log.add("map " + c); return c.toUpperCase(); });
log.add("조립 끝 (아직 아무 일 없음)");
pipeline.subscribe(c -> log.add("받음 " + c));
// [조립 끝 (아직 아무 일 없음), 구독됨, map 아메리카노, 받음 아메리카노, map 라떼, 받음 라떼]
```

1. 연산자를 붙이는 동안엔 **객체만 만들어져요**(조립 시점). 로그의 첫 줄이 "조립 끝"이에요.
2. `subscribe()`하면 구독이 **아래(구독자)에서 위(소스)로** 거슬러 올라가고(`onSubscribe`, `request`), 그다음 데이터가 **위에서 아래로** 흘러요.
3. 원소 단위로 흘러요. "모두 `map` → 모두 받기"가 아니라 "아메리카노 `map` → 받기 → 라떼 `map` → 받기"예요.

WebFlux에선 우리가 `subscribe()`를 부르지 않아요. 컨트롤러가 **`Mono`/`Flux`를 반환**하면 프레임워크가 구독해요([[15-09_WebFlux_아키텍처|15-09]]). 그래서 반환하지 않은 `Mono`는 **영원히 실행되지 않아요**(2절의 1번).

### 4.3 생성 연산자 — 언제 실행되나

| 연산자 | 실행 시점 | 쓰는 곳 |
|---|---|---|
| `Mono.just(v)` / `Flux.just(…)` | **조립할 때** 값이 이미 있음 | 이미 가진 값 |
| `Mono.empty()` · `Mono.error(e)` | — | 빈 결과·오류 |
| `Mono.fromCallable(() -> …)` · `fromSupplier` | **구독할 때마다** | 블로킹·계산 감싸기(+ `subscribeOn`, [[15-05_스케줄러와_스레드\|15-05]]) |
| `Mono.defer(() -> mono)` | 구독할 때마다 **발행자를 새로** 만듦 | 구독 시점 상태로 다른 흐름 고르기, 재시도 |
| `Mono.fromFuture(…)` | 이미 시작된 작업 (`Supplier`로 주면 구독 시) | `CompletableFuture` 연결 |
| `Flux.fromIterable` · `range` · `interval` | 구독 시 | 컬렉션·숫자·시계 |
| `Flux.create(sink -> …)` | 구독 시 콜백 등록, **여러 번·여러 스레드에서** `next` 가능 | **콜백 API 연결**(리스너, 이벤트) |
| `Flux.push(sink -> …)` | `create`와 같지만 **단일 스레드** 생산자용 | |
| `Flux.generate(상태, (st, sink) -> …)` | **요청마다 한 번**, 동기, `next` 한 번 | 상태 기반 순차 생성(페이지 넘기기) |
| `Mono.using` / `Flux.using` | 구독 시 자원 열고, 끝나면 닫음 | 파일·연결 같은 자원 |

5.2의 C1~C3이 핵심이에요. `just`는 **조립 직후 이미 1번 실행**(C0), 두 번 구독해도 같은 값(C1). `fromCallable`·`defer`는 구독마다 새로 실행돼 2·3번째, 4·5번째(C2·C3). 부작용이 있는 작업(결제, 외부 호출)을 `just`로 감싸면 2절의 2번 버그가 나요.

### 4.4 Cold vs Hot

| | Cold (기본) | Hot |
|---|---|---|
| 구독자마다 | **처음부터 따로** 실행 | **한 흐름을 공유** |
| 늦게 온 구독자 | 처음부터 다 받음 | **지나간 건 못 받음**(replay 제외) |
| 소스 실행 횟수 | 구독자 수만큼 (H1: 2번) | 한 번 (H2: 1번) |
| 예 | HTTP 호출, DB 조회, `range` | 마우스 이벤트, 브로커 구독, `share()`·`Sinks` |

Cold를 Hot으로 바꾸는 연산자:

| 연산자 | 동작 | 5.4 |
|---|---|---|
| `share()` | 첫 구독자가 오면 시작, 구독자들이 **공유**, 모두 떠나면 멈춤 | H2: 늦게 온 D는 `[2, 3, 4]` |
| `replay(n).autoConnect()` | 공유 + **마지막 n개를 녹화**해 늦게 온 구독자에게 먼저 줌 | H3: F는 `[1, 2, 3, 4]`(1을 다시 받음) |
| `cache()` | 모두 녹화(무한 replay) — `Mono` 결과 재사용에 흔함 | |
| `publish().autoConnect(n)` | n명이 모이면 시작 | |

**`Sinks`**는 Hot 발행자를 코드로 직접 만드는 도구예요. `Sinks.one()`(Mono), `Sinks.many().unicast()`(구독자 1명), `.multicast()`(여럿, 늦게 온 쪽은 이후 것만, H4), `.replay()`(녹화). 신호는 `tryEmitNext`로 넣고 결과(`OK`, `FAIL_ZERO_SUBSCRIBER`, `FAIL_NON_SERIALIZED` …)를 확인해요. 예전의 `Processor`(`EmitterProcessor` 등)는 7.x 시대엔 쓰지 않아요.

### 4.5 `block()` — 어디서 기다리면 안 되나

- `block()`·`blockFirst()`·`blockLast()`는 결과가 올 때까지 **현재 스레드를 멈춰요**.
- Reactor는 **논블로킹으로 표시된 스레드**(`parallel`, `single`, Netty 이벤트 루프)에서 `block()`을 부르면 **`IllegalStateException: block()/blockFirst()/blockLast() are blocking, which is not supported in thread parallel-2`**를 던져요(5.5 B1b). 이벤트 루프가 멈추는 걸 막는 안전장치예요.
- 테스트·`main`·`boundedElastic` 스레드에선 동작해요(B2·B3). 하지만 리액티브 앱 코드 안에서 `block()`은 거의 항상 설계 냄새예요. 연산자로 이어 붙이세요.
- 예외: 값이 이미 있는 `Mono.just(...)`는 `block()`을 재정의해 **값을 그대로 돌려줘서** 논블로킹 스레드에서도 오류가 안 나요(B1). 그래서 "테스트에선 됐는데 운영에선 터진다"가 생기니 이 예외에 기대지 마세요.

---

## 5. 🟡 코드로 보기

### 5.1 조립 vs 구독 — 4.2의 결과

```
L1 = [조립 끝 (아직 아무 일 없음), 구독됨, map 아메리카노, 받음 아메리카노, map 라떼, 받음 라떼]
```

### 5.2 생성 연산자의 실행 시점 — 실행해 보기

```java
static int brewCount = 0;
static String brew(String name) { brewCount++; return name + "(" + brewCount + "번째 추출)"; }

Mono<String> j = Mono.just(brew("just"));                         // ① 조립할 때 실행
Mono<String> c = Mono.fromCallable(() -> brew("fromCallable"));   // ② 구독마다
Mono<String> d = Mono.defer(() -> Mono.just(brew("defer")));      // ③ 구독마다 Mono 새로
```

```
// 결과 (Reactor 3.8.7)
C0 조립 직후 추출 횟수 = 1
C1 just ×2         = just(1번째 추출), just(1번째 추출)
C2 fromCallable ×2 = fromCallable(2번째 추출), fromCallable(3번째 추출)
C3 defer ×2        = defer(4번째 추출), defer(5번째 추출)
C4 Mono.justOrEmpty(null) = false(빈 Mono) / Mono.fromCallable(() -> null) = false(빈 Mono)
C5 Mono.just(null) = NullPointerException: value
```

### 5.3 콜백 API 연결 — `create`와 `generate`

```java
// 콜백 기반 "주문 벨" 리스너를 Flux로
Flux<String> orders = Flux.create(sink -> {
    bell.register(sink::next);                                     // 콜백이 올 때마다 신호
    sink.onDispose(() -> /* 리스너 해제 */);                        // 취소·완료 시 정리
});
orders.take(2).subscribe(got::add);
bell.ring("1번 주문"); bell.ring("2번 주문"); bell.ring("3번 주문");

// 상태 기반 생성 (요청마다 하나씩)
Flux<Integer> fib = Flux.generate(() -> new int[]{0, 1}, (st, sink) -> {
    sink.next(st[0]);
    return new int[]{st[1], st[0] + st[1]};
});
```

```
G0 리스너 정리                                  ← take(2)가 취소하자 onDispose 호출
G1 Flux.create take(2) = [1번 주문, 2번 주문]
G2 Flux.generate take(10) = [0, 1, 1, 2, 3, 5, 8, 13, 21, 34]
```

`create`는 우리가 가진 **콜백·리스너 API를 리액티브로 바꾸는 다리**예요. 취소되면 `onDispose`에서 리스너를 꼭 해제해요(누수 방지). `generate`는 **요청이 올 때마다** 한 번씩 불려서 배압을 자연스럽게 따라요.

### 5.4 Cold vs Hot — 실행해 보기

```java
Flux<Long> cold = Flux.interval(Duration.ofMillis(50)).take(5);
Flux<Long> hot  = cold.share();
Flux<Long> rep  = cold.replay(2).autoConnect();
Sinks.Many<String> sink = Sinks.many().multicast().onBackpressureBuffer();
```

```
H1 cold   : 구독자 A=[0, 1, 2, 3, 4]  B(120ms 늦게)=[0, 1, 2, 3, 4]  소스 구독 횟수=2
H2 share(): 구독자 C=[0, 1, 2, 3, 4]  D(120ms 늦게)=[2, 3, 4]        소스 구독 횟수=1
H3 replay(2).autoConnect(): E=[0, 1, 2, 3, 4]  F(170ms 늦게)=[1, 2, 3, 4]
H4 Sinks.many().multicast(): G=[라떼 나왔어요, 모카 나왔어요]  H(나중 구독)=[모카 나왔어요]  결과=OK
   / directBestEffort, 구독자 없음 = FAIL_ZERO_SUBSCRIBER
```

- **H1**: Cold는 늦게 온 B도 0부터 받고, 소스(타이머)가 **두 번** 돌아요.
- **H2**: `share()`는 소스 한 번, 늦게 온 D는 지나간 0·1을 못 받아요.
- **H3**: `replay(2)`는 녹화해 둔 마지막 두 개(1, 2)부터 줘서 F가 1을 받았어요.
- **H4**: `Sinks`로 직접 넣은 신호를 구독자들이 함께 받아요. 구독자가 없을 때 넣으면 종류에 따라 `FAIL_ZERO_SUBSCRIBER`.

### 5.5 `block()` — 실행해 보기

```java
Mono.delay(Duration.ofMillis(10))                                          // parallel 스케줄러에서 이어짐
    .map(x -> Mono.just("커피").delayElement(Duration.ofMillis(5)).block())  // 진짜 기다려야 하는 block
    .block();
```

```
B1  논블로킹 스레드에서 Mono.just(..).block()   = parallel-1 안에서 block → 커피   ← 값이 이미 있어 통과
B1b 논블로킹 스레드에서 지연 Mono block()        = IllegalStateException: block()/blockFirst()/blockLast() are blocking,
                                                  which is not supported in thread parallel-2
B2  테스트(main) 스레드에서 block()              = 커피 on main
B3  boundedElastic 스레드에서 block()            = 커피 on boundedElastic-1
```

> [!example] 🧪 직접 해보기
> 1. 5.2의 `j`(just)에 `.retry(3)`을 붙이고 `brew` 안에서 예외를 던지게 해 보세요. 조립 때 이미 터지거나, 재시도해도 `brew`가 다시 불리지 않아요. `fromCallable`로 바꾸면 재시도마다 다시 불려요.
> 2. 외부 API를 부르는 `Mono`에 `.cache()`를 붙이고 두 번 구독해 보세요. 호출이 한 번만 일어나요. 대신 실패도 캐시되니 `cache(ttl)`이나 `Mono.fromCallable(...).cache(성공 ttl, 실패 ttl, 빈값 ttl)`을 검토해요.
> 3. 5.4의 `share()` 대신 `publish().autoConnect(2)`로 바꾸면 두 번째 구독자가 올 때까지 시작하지 않아요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`Mono`를 반환하는 메서드를 호출하면 작업이 시작된다"
> **왜 그렇게 생각하기 쉬울까?** 일반 메서드는 호출하면 실행되니까요.
> ✅ **사실**: 대부분 **설계도만 돌려줘요**. 반환값을 구독(또는 WebFlux에 반환, 다른 흐름에 `then`·`flatMap`으로 연결)해야 실행돼요. `repository.save(e);`처럼 반환값을 버리면 저장되지 않아요(2절 1번).

> [!failure] ❌ 오해 2: "`Mono.just(호출())`로 감싸면 비동기가 된다"
> **왜 그렇게 생각하기 쉬울까?** 반환형이 `Mono`가 되니까요.
> ✅ **사실**: `호출()`은 **지금, 현재 스레드에서** 실행되고 결과만 담겨요(C0). 지연 실행하려면 `fromCallable`/`defer`, 다른 스레드로 보내려면 `subscribeOn`([[15-05_스케줄러와_스레드|15-05]]).

> [!failure] ❌ 오해 3: "같은 `Mono`를 여러 번 쓰면 결과가 재사용된다"
> **왜 그렇게 생각하기 쉬울까?** 변수에 담아 뒀으니까요.
> ✅ **사실**: 기본은 **Cold** — 구독마다 다시 실행돼요(H1, C2). 결과를 재사용하려면 `cache()`, 흐름을 공유하려면 `share()`/`replay()`.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 반환하지 않은 `Mono` / 끊긴 체인
> **증상**: 로그도 오류도 없이 저장·알림이 안 돼요.
> **원인**: `notify(order);`처럼 `Mono`를 반환하는 메서드의 결과를 버렸어요. 또는 `flux.map(...)`의 반환값을 안 쓰고 원래 `flux`를 반환했어요.
> **해결**: 모든 `Mono`/`Flux`는 **반환하거나 이어 붙여요**(`then`, `flatMap`, `zip`). IDE의 "반환값 무시" 경고를 켜 두세요.

> [!warning] ⚠️ 함정 2: `subscribe()`를 코드 안에서 직접 호출
> **증상**: 요청이 끝났는데 뒤에서 작업이 계속 돌고, 오류가 응답에 반영되지 않아요.
> **원인**: 컨트롤러·서비스 안에서 `something().subscribe()`를 불러 **흐름에서 떼어냈어요**(fire-and-forget). 오류·취소·컨텍스트가 끊겨요.
> **해결**: 구독은 프레임워크(WebFlux, 메시지 리스너)나 앱의 "끝"에서 한 번. 정말 분리해야 하는 작업이면 명시적으로 다른 스케줄러·큐로 넘기고 오류를 기록해요.

> [!warning] ⚠️ 함정 3: `Sinks`를 여러 스레드에서 `tryEmitNext`
> **증상**: 가끔 신호가 사라지고 `FAIL_NON_SERIALIZED`가 돌아와요.
> **원인**: Reactive Streams는 신호가 직렬이어야 해서(15-02 Rule 1.3), `Sinks`는 동시 호출을 감지하면 실패를 돌려줘요.
> **해결**: `emitNext(value, EmitFailureHandler.busyLooping(Duration))`처럼 재시도 정책을 주거나, 한 스레드에서만 넣어요.

**베스트 프랙티스**

- **부작용·외부 호출은 `fromCallable`/`defer`**, 이미 가진 값만 `just`.
- **반환하거나 이어 붙이기** — 앱 코드에서 `subscribe()`·`block()` 직접 호출 지양.
- **공유가 필요할 때만 Hot**(`share`·`replay`·`cache`), 기본은 Cold.
- **콜백 API는 `create` + `onDispose` 정리**, 순차 생성은 `generate`.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스로 확인 1 — `block()`의 안전장치와 예외 (펼치기)
> - `Mono#block()`은 `BlockingMonoSubscriber`로 구독하고 `blockingGet()`에서 기다려요. 이때 현재 스레드가 `NonBlocking` 마커(Reactor의 `parallel`·`single` 스레드, Reactor Netty 이벤트 루프)면 `IllegalStateException("block()/blockFirst()/blockLast() are blocking, which is not supported in thread …")`(B1b).
> - `MonoJust`는 `block()`·`block(Duration)`을 **재정의해 값을 바로 돌려줘요**(B1). 스칼라 최적화예요.
>
> 📁 `reactor-core` 3.8.7 — `Mono.java`(1768행 근처 `block()`), `MonoJust.java`, `BlockingSingleSubscriber.java`

> [!info]- 🔬 소스로 확인 2 — 조립 시점과 Hooks (펼치기)
> - 연산자는 호출될 때 새 `Flux`/`Mono` 객체(`FluxMap`, `FluxFilter`…)를 만들어 **원본을 감싸요**(데코레이터). `subscribe()` 시 바깥에서 안쪽으로 `subscribe`가 전달되고, 각 연산자가 자기 `Subscriber`를 끼워 넣어요.
> - `Hooks.onOperatorDebug()`나 `checkpoint()`는 조립 시점의 스택을 기록해 두었다가 오류 때 보여 줘요([[15-08_리액티브_테스트와_디버깅|15-08]]).

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | 2013~2015 | Reactor 1·2 (이벤트 버스 성격) | |
> | **2016** | **Reactor 3.0** — Reactive Streams 기반 `Mono`/`Flux` | 스프링 5의 기반 |
> | 3.4 (2020) | **`Sinks`** 도입, `Processor` 계열 사용 중단 예고 | 안전한 Hot 생성 |
> | 3.5 (2022) | `Processor` 계열 제거, Micrometer 컨텍스트 전파 통합 | ([[15-07_Context와_컨텍스트_전파\|15-07]]) |
> | 3.6~3.8 (2023~2025) | 가상 스레드를 쓰는 `boundedElastic`(3.6), JSpecify 널 주석(`org.jspecify.annotations.Nullable`) | 이 장의 기준 3.8.7 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - `Mono` = 0..1, `Flux` = 0..N, "없음"은 빈 `Mono`(null 금지).
> - **조립은 설계도, 구독해야 실행**. 반환하지 않은 `Mono`는 영원히 안 돌아요.
> - `just` = 조립 때 실행(같은 값 재사용), `fromCallable`·`defer` = 구독마다 실행. 콜백 연결은 `create`, 순차 생성은 `generate`.
> - 기본 **Cold**(구독마다 처음부터), 공유는 `share`·`replay`·`cache`·`Sinks`(**Hot**).
> - `block()`은 논블로킹 스레드에서 `IllegalStateException` — 앱 코드에선 연산자로 이어 붙이기.
> - 🔑 **한 문장 암기**: "**레시피만 써서는 커피가 안 나온다 — 주문(구독)이 들어와야 내린다. 보온병(just)은 미리 내린 한 통뿐.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[15-02_Reactive_Streams와_배압|15-02 Publisher 계약]]
- 이 장을 기반으로 하는 개념: [[15-04_Reactor_연산자|15-04 연산자]] → [[15-05_스케줄러와_스레드|15-05 스케줄러]] → [[15-08_리액티브_테스트와_디버깅|15-08 StepVerifier]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 출력 순서는?

```java
Mono<String> m = Mono.fromCallable(() -> { System.out.print("A "); return "x"; })
                     .map(v -> { System.out.print("B "); return v + "!"; });
System.out.print("C ");
m.subscribe(v -> System.out.print("D "));
m.subscribe(v -> System.out.print("E "));
```

> [!success]- 정답과 해설
> **`C A B D A B E`**(실행 확인). 조립 동안엔 아무것도 안 해서 `C`가 먼저, 구독마다(Cold) `A B`가 다시 실행돼요. `fromCallable`을 `just`로 바꾸면 `A`가 맨 앞에 한 번만 찍혀요(`A C B D B E`).

**문제 2. (버그 찾기)** 주문 저장 후 알림을 보내는 서비스예요. 알림이 안 가요. 문제 두 가지는?

```java
Mono<Order> place(Order o) {
    Mono<Order> saved = repository.save(o);
    notifier.send(o);                                            // Mono<Void> 반환
    return Mono.just(paymentClient.charge(o)).then(saved);       // charge는 블로킹 결제 호출
}
```

> [!success]- 정답과 해설
> 1. **`notifier.send(o)`의 반환값을 버렸어요** — 구독되지 않아 알림이 안 가요. `saved.flatMap(s -> notifier.send(s).thenReturn(s))`처럼 이어 붙여요.
> 2. **`Mono.just(paymentClient.charge(o))`** — 결제가 **조립 시점에, 현재 스레드에서(블로킹)** 실행되고, 이후 재시도해도 다시 실행되지 않아요. `Mono.fromCallable(() -> paymentClient.charge(o)).subscribeOn(Schedulers.boundedElastic())`처럼 감싸요.

**문제 3. (설계 선택)** 각 상황에 맞는 것은? ⓐ Cold 그대로 ⓑ `share()` ⓒ `cache()` ⓓ `Sinks.many().multicast()`
- (A) 앱 시작 시 한 번 읽어 여러 곳에서 쓰는 설정 조회 `Mono`
- (B) 주방 주문 알림을 여러 SSE 구독자에게 보내기
- (C) 사용자별 주문 목록 조회
- (D) 비싼 외부 시세 스트림을 여러 컴포넌트가 동시에 구독, 늦게 온 쪽은 이후 것만

> [!success]- 정답과 해설
> (A) **ⓒ** — 결과를 기억해 재사용. (B) **ⓓ** — 코드에서 신호를 밀어 넣고 여러 구독자에게. (C) **ⓐ** — 요청마다 새로. (D) **ⓑ** — 소스 한 번, 공유.

---

## 12. 🎤 면접 질문

> [!question]- Q. "구독하기 전엔 아무 일도 일어나지 않는다"는 무슨 뜻인가요?
> `Mono`·`Flux`에 연산자를 이어 붙이는 것은 실행 계획을 조립하는 것뿐이고, `subscribe()`가 호출돼야 구독 신호가 소스까지 올라가고 요청이 전달되며 데이터가 흐릅니다. 그래서 반환하지 않은 `Mono`는 실행되지 않고, 같은 `Mono`를 두 번 구독하면 Cold 발행자는 두 번 실행됩니다. WebFlux에서는 컨트롤러가 반환한 `Mono`를 프레임워크가 구독합니다.
>
> ↳ **꼬리 질문**: `Mono.just`와 `Mono.fromCallable`의 차이는요? → `just`는 조립 시점에 이미 계산된 값을 담아 몇 번 구독해도 같은 값을 주고, `fromCallable`은 구독할 때마다 람다를 실행합니다. 외부 호출이나 부작용은 `fromCallable`·`defer`로 감싸야 지연 실행과 재시도가 제대로 됩니다.

> [!question]- Q. Cold와 Hot 발행자의 차이는요?
> Cold는 구독자마다 처음부터 데이터를 새로 만들어 주는 것으로 HTTP 호출이나 DB 조회가 그렇습니다. Hot은 구독과 무관하게 흐르는 데이터를 여러 구독자가 공유해서 늦게 온 구독자는 지나간 데이터를 놓칩니다. `share()`, `replay(n)`, `cache()`로 Cold를 Hot으로 바꾸고, 코드에서 직접 신호를 넣을 땐 `Sinks`를 씁니다.

---

## ✅ 셀프 체크

- [ ] `Mono`와 `Flux`의 차이와 "없음"의 표현을 설명할 수 있다
- [ ] 조립 시점과 구독 시점을 로그로 구분할 수 있다
- [ ] `just` · `fromCallable` · `defer` · `create` · `generate`의 실행 시점과 용도를 고를 수 있다
- [ ] Cold/Hot과 `share` · `replay` · `cache` · `Sinks`를 상황에 맞게 쓸 수 있다
- [ ] `block()`이 실패하는 스레드와 대안을 안다

## 📚 참고 자료

- [Reactor Reference — Reactor Core Features (Flux, Mono, Sinks)](https://projectreactor.io/docs/core/release/reference/coreFeatures.html) · [Hot vs Cold](https://projectreactor.io/docs/core/release/reference/advancedFeatures/reactor-hotCold.html) · [Programmatically creating a sequence](https://projectreactor.io/docs/core/release/reference/coreFeatures/programmatically-creating-sequence.html)
- 소스 대조: `reactor-core` 3.8.7 — `Mono#block`, `MonoJust`(block 재정의), `BlockingSingleSubscriber`
- 실행 확인: 조립 vs 구독(L1), 생성 연산자 실행 시점(C0~C5), `create`·`generate`(G0~G2), Cold/`share`/`replay`/`Sinks`(H1~H4), `block()`의 스레드별 동작(B1~B3) — Reactor 3.8.7 · JDK 21

---

⬅️ 이전: [[15-02_Reactive_Streams와_배압|15-02 Reactive Streams 명세와 배압]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-04_Reactor_연산자|15-04 Reactor 연산자 핵심]]
