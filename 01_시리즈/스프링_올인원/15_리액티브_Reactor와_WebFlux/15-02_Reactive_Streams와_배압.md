---
id: "15-02"
title: "Reactive Streams 명세와 배압(Backpressure)"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 실무
status: 완료
animation: 계획
star: true
verified: 2026-11-11
versions: "Reactive Streams 1.0.4 · JDK 21 Flow · Reactor 3.8"
tags: [spring, spring/reactive]
---

# 15-02. Reactive Streams 명세와 배압(Backpressure)

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 생산자가 너무 빠르면 소비자는 어떻게 버틸까?
>
> 이 장을 마치면,
> - Reactive Streams의 네 인터페이스 **Publisher · Subscriber · Subscription · Processor**를 **설명할 수 있어요**
> - 신호 순서 **`onSubscribe → request(n) → onNext* → onComplete | onError`를** 로그로 읽을 수 있어요
> - **배압**이 "소비자가 처리할 수 있는 만큼만 **요청(pull)하는** 것"임을 이해하고, Reactor 연산자들의 **선요청(prefetch)을** 읽을 수 있어요
> - 배압을 따르지 못하는 소스(시간 기반 `interval` 등)에 **drop · latest · buffer** 전략을 고를 수 있어요
> - JDK의 `java.util.concurrent.Flow`와 Reactor·RxJava의 관계를 알아요
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[15-01_왜_리액티브인가|15-01 왜 리액티브인가]] · 📌 기준 Reactive Streams 1.0.4 · JDK 21 · Reactor 3.8 (확인 2026-11-11)

> **한 줄 요약**: Reactive Streams는 비동기 데이터 흐름의 **표준 계약**이에요. 핵심은 **구독자가 `request(n)`으로 "n개까지 줘"라고 말해야만** 발행자가 그만큼 `onNext`를 보낸다는 규칙이에요. 이게 **배압**이에요. 빠른 생산자가 느린 소비자를 **넘쳐흐르게 하지 못하게** 소비자 쪽에서 속도를 조절해요. Reactor의 `Mono`·`Flux`, RxJava, JDK 9의 `Flow`가 모두 이 계약을 구현해서 서로 맞물려요.

🗺 **지금 어디쯤?** `리액티브` › `15 리액티브` › **Reactive Streams와 배압** — [[15-01_왜_리액티브인가|15-01]]에서 "기다리는 동안 스레드를 놓아준다"를 봤어요. 그러려면 데이터가 **비동기로 흘러야** 하고, 흐름에는 **속도 조절**이 필요해요. 이 장은 그 계약이고, 다음 장 [[15-03_Mono와_Flux|15-03]]부터 Reactor 구현을 써요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **Publisher** | 데이터를 **내보내는** 쪽. `subscribe(Subscriber)` 하나만 가져요 |
| **Subscriber** | 데이터를 **받는** 쪽. `onSubscribe`·`onNext`·`onError`·`onComplete` 네 콜백 |
| **Subscription** | 둘을 잇는 **연결 고리**. `request(n)`(n개 더 줘)과 `cancel()`(그만) |
| **Processor** | Subscriber이면서 Publisher. 중간에서 받아 변환해 내보냄 |
| **신호(signal)** | `onSubscribe`, `onNext`, `onError`, `onComplete`, `request`, `cancel` |
| **배압(backpressure)** | 소비자가 **처리할 수 있는 만큼만 요청**해 생산 속도를 조절하는 것 |
| **선요청(prefetch)** | 연산자가 미리 n개를 요청해 두고, 일정량을 쓰면 다시 채우는 것 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**의 주문 이벤트를 실시간 집계 서버로 흘려보내는 파이프라인이 있었어요.

1. **밀어내기(push)만 있었다** — 주문 서버가 이벤트가 생기는 대로 집계 서버에 콜백을 불렀어요. 점심 피크에 초당 5,000건이 오는데 집계는 초당 1,000건밖에 못 했어요.
2. **무한 버퍼** — 그래서 큐에 쌓았어요. 큐가 무한히 커지다 **OutOfMemoryError**로 서버가 죽었어요.
3. **라이브러리마다 다른 방식** — RxJava, Akka Streams, 직접 만든 콜백이 섞여서 서로 연결할 때마다 어댑터를 새로 썼고, 속도 조절 방식도 제각각이었어요.

2015년 **Reactive Streams**는 이 둘을 해결하려고 나왔어요. ① **소비자가 요청한 만큼만 보낸다**(배압) — 넘칠 일이 없어요. ② **네 개의 작은 인터페이스**로 표준화 — 라이브러리끼리 그대로 연결돼요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 원두 공장(Publisher)과 카페(Subscriber) 사이의 **납품 계약서**(Subscription)예요.
>
> - 카페가 계약하면(**onSubscribe**) 공장은 계약서를 건네요. 아직 원두는 안 와요.
> - 카페가 "**3포대만** 보내 주세요"(**request(3)**)라고 해야 공장이 정확히 3포대를 보내요(**onNext** ×3).
> - 카페가 다 쓰면 "**2포대 더**"(**request(2)**). 창고가 작으면 조금씩, 크면 많이 주문해요. 공장은 **주문보다 많이 보내면 안 돼요** — 이게 배압이에요.
> - 공장이 더 보낼 게 없으면 "**납품 끝**"(**onComplete**), 사고가 나면 "**공장 사고**"(**onError**). 카페가 그만 받고 싶으면 **계약 해지**(**cancel**).
> - 그런데 **우유 배달**(시간마다 오는 `interval`)은 주문과 상관없이 매시간 와요. 카페 냉장고가 차면 넘쳐요(**OverflowException**). 그럴 땐 "넘치면 버린다(drop)", "가장 최근 것만 남긴다(latest)", "작은 보관함을 둔다(buffer)" 중에 정해야 해요.
>
> **비유와 실제가 다른 점**: 실제로는 공장과 카페 사이에 **중간 유통(연산자)이** 여러 단계 있고, 각 단계가 자기 창고 크기만큼 **미리 주문**(선요청)해요. 최종 카페가 3포대만 원해도 중간 단계는 256포대를 미리 주문할 수 있어요(5.2 R3).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 네 인터페이스

```java
public interface Publisher<T>   { void subscribe(Subscriber<? super T> s); }
public interface Subscriber<T>  { void onSubscribe(Subscription s); void onNext(T t);
                                  void onError(Throwable t);         void onComplete(); }
public interface Subscription   { void request(long n);              void cancel(); }
public interface Processor<T, R> extends Subscriber<T>, Publisher<R> { }
```

이게 명세의 전부예요(`org.reactivestreams`). 인터페이스는 작지만 **규칙(rule) 40여 개**가 붙어 있어요. 구현이 규칙을 지키는지는 **TCK**(호환성 테스트 키트)로 검사해요.

### 4.2 신호의 순서

> [!todo] 🎬 애니메이션 계획 — `15-02-request-n.svg`
> 왼쪽 발행자, 오른쪽 구독자. ① 구독자가 `subscribe` → 발행자가 `onSubscribe(Subscription)`를 건넴 → ② 구독자가 `request(3)` 깃발을 올리면 발행자에서 구슬 3개만 굴러오고 멈춤 → ③ 구독자가 구슬을 처리한 뒤 `request(2)` → 구슬 2개 → ④ `cancel()`로 흐름이 끊기거나, 발행자가 끝나면 `onComplete` 깃발. 발행자 쪽 구슬 상자에 구슬이 더 있어도 요청 없이는 나오지 않는 걸 강조. 아직 제작 전이라 아래 시퀀스와 설명으로 대신해요.

```mermaid
sequenceDiagram
    participant P as Publisher
    participant S as Subscriber
    S->>P: subscribe(subscriber)
    P-->>S: onSubscribe(subscription)
    S->>P: request(3)
    P-->>S: onNext(1)
    P-->>S: onNext(2)
    P-->>S: onNext(3)
    Note over P,S: 요청이 0이 되면 발행자는 멈춰요
    S->>P: request(2)
    P-->>S: onNext(4)
    P-->>S: onNext(5)
    S->>P: cancel()  (또는 P → onComplete / onError)
```

중요한 규칙 몇 가지:
- `onNext`는 **요청한 총량을 넘을 수 없어요**(Rule 1.1). 이게 배압 보장이에요.
- 신호는 **순서대로, 겹치지 않게**(직렬로) 와요(Rule 1.3). `onNext`가 두 스레드에서 동시에 오지 않아요.
- `onComplete`·`onError`는 **딱 한 번, 마지막에**(Rule 1.7). 둘 중 하나만.
- `request(n)`의 n은 **양수**여야 해요. 0 이하면 발행자가 `onError(IllegalArgumentException)`로 알려야 해요(Rule 3.9). `request(Long.MAX_VALUE)`는 "**무제한**"이라는 뜻이에요(Rule 3.17). 단 Reactor는 내부 구독자(`CoreSubscriber`, `BaseSubscriber` 포함)에겐 일부 규칙을 **완화**해서, `request(0)`을 무시하고 디버그 로그만 남겨요. 일반 `org.reactivestreams.Subscriber`는 엄격 모드로 감싸 규칙대로 `onError`를 보내요(5.2 직접 해보기 1).
- `null`은 보낼 수 없어요(Rule 2.13).

### 4.3 배압 = 소비자 주도(pull)

리액티브는 "push"처럼 보이지만, Reactive Streams의 실제 모델은 **"요청이 있는 만큼만 push"예요**. 소비자가 느리면 요청을 늦추고, 생산자는 그만큼 기다려요. 그래서 중간에 **무한 큐가 필요 없어요**.

하지만 실무에서 우리가 `subscribe()`를 부르면 Reactor는 기본으로 **`request(Long.MAX_VALUE)`(무제한)를** 보내요(5.2 R2). 소비자가 충분히 빠르다고 보는 거예요. 진짜 배압은 **연산자 사이**에서 일어나요.

| 연산자 | 위로(upstream) 보내는 요청 | 5.2 |
|---|---|---|
| `subscribe()` / `block*()` | 무제한(`Long.MAX_VALUE`) | R2 |
| `publishOn(scheduler)` | 처음 **256**, 75%(192)를 쓰면 192씩 다시 | R3 |
| `limitRate(10)` | 처음 **10**, 이후 **8**씩(75% 소비 시 보충) | R4 |
| `concatMap(f, 1)` | 안쪽이 끝날 때마다 **1** | O1 |
| `flatMap(f)` | 동시성 256개까지 | ([[15-04_Reactor_연산자\|15-04]]) |

256은 Reactor의 `Queues.SMALL_BUFFER_SIZE` 기본값이에요(`reactor.bufferSize.small` 시스템 속성으로 변경). `limitRate`는 "아래가 무제한으로 요청해도 위로는 조금씩만" 요청하게 만드는 도구예요. DB에서 많은 행을 읽을 때 한 번에 다 가져오지 않게 할 때 써요.

### 4.4 배압을 못 따르는 소스와 전략

`Flux.interval`(시간마다 신호), 마우스·센서 이벤트, 외부 메시지 브로커 푸시처럼 **소비자가 늦춰 달라고 해도 늦출 수 없는** 소스가 있어요. 요청이 없는데 값이 생기면 Reactor는 **`OverflowException`을** 내요(5.2 O1). 그 앞에 전략을 둬요.

| 전략 | 동작 | 5.2 (200틱, 소비자 10ms/개) | 쓰는 곳 |
|---|---|---|---|
| (없음) | 요청 없으면 오류 | `OverflowException: Could not emit tick 2…` | 잃으면 안 되는데 늦출 수 없다 → 설계 재검토 |
| `onBackpressureDrop()` | 요청 없을 때 온 값은 **버림**(콜백으로 알림) | 받은 21개, 버린 179개 | 손실 허용(지표 샘플링) |
| `onBackpressureLatest()` | **가장 최신 값 하나만** 보관 | 받은 22개, 마지막 값 199 | 최신 상태만 중요(현재 위치·가격) |
| `onBackpressureBuffer(n)` | n개까지 쌓고, 넘치면 오류(또는 지정 정책) | 20개 넘자 `OverflowException` | 잠깐의 폭주를 흡수 |
| `onBackpressureBuffer()` (무제한) | 끝없이 쌓음 | — | **OOM 위험**(2절 사고) |

### 4.5 JDK `Flow`와 구현체들

- **JDK 9 `java.util.concurrent.Flow`**: Reactive Streams 네 인터페이스를 **같은 의미로** JDK에 넣은 것(`Flow.Publisher` 등). JDK엔 구현 하나(`SubmissionPublisher`)만 있고, 연산자는 없어요.
- **Reactor**(스프링이 쓰는 구현), **RxJava 3**, Akka Streams, Mutiny 등은 `org.reactivestreams` 인터페이스를 구현해 **서로 그대로 연결**돼요. Reactor의 `Flux`도 `org.reactivestreams.Publisher`예요(5.3 A).
- JDK `Flow`와는 `JdkFlowAdapter`(Reactor) 같은 어댑터로 오가요.

---

## 5. 🟡 코드로 보기

### 5.1 JDK `Flow`로 손수 만든 구독자

```java
try (SubmissionPublisher<String> pub = new SubmissionPublisher<>(ForkJoinPool.commonPool(), 4)) {   // 버퍼 4
    pub.subscribe(new Flow.Subscriber<>() {
        Flow.Subscription s; int got;
        public void onSubscribe(Flow.Subscription s) { this.s = s; s.request(2); }       // ① 처음 2개
        public void onNext(String item) { if (++got % 2 == 0) s.request(2); }              // ② 2개 쓰면 2개 더
        public void onError(Throwable t) { … }
        public void onComplete() { … }
    });
    for (String c : List.of("아메리카노", "라떼", "모카", "바닐라라떼", "콜드브루")) pub.submit(c);   // ③
}
```

```
// 결과 (JDK 21, 비동기라 순서는 실행마다 조금 달라요)
[onSubscribe, request(2), onNext(아메리카노),
 submit(아메리카노) 남은 지연=1, submit(라떼) 남은 지연=1, submit(모카) 남은 지연=2,
 submit(바닐라라떼) 남은 지연=3, submit(콜드브루) 남은 지연=4,
 onNext(라떼), request(2), onNext(모카), onNext(바닐라라떼), request(2), onNext(콜드브루), onComplete]
```

③ `submit`이 돌려준 "남은 지연"은 **보냈지만 아직 소비되지 않은 개수**예요. 구독자가 2개씩만 요청하니 지연이 쌓였어요. 버퍼(4)가 차면 `submit`이 **블로킹**해서 생산자를 멈춰요. JDK의 `SubmissionPublisher`는 배압을 이렇게 "생산자 쪽 블로킹"으로 구현해요. Reactor 같은 라이브러리는 블로킹 없이 **요청 수를 추적**해 처리해요.

### 5.2 Reactor의 요청 흐름 — 실행해 보기

```java
Flux.range(1, 10)
    .doOnRequest(n -> log.add("request(" + n + ")"))
    .subscribe(new BaseSubscriber<Integer>() {
        int count;
        @Override protected void hookOnSubscribe(Subscription s) { request(3); }       // ① 3개만
        @Override protected void hookOnNext(Integer v) {
            if (++count == 3) request(2);                                              // ② 2개 더
            if (count == 5) cancel();                                                  // ③ 그만
        }
    });

Flux.range(1, 3).doOnRequest(requested::add).subscribe();                               // ④ 기본 subscribe
Flux.range(1, 1000).doOnRequest(up::add).publishOn(Schedulers.single()).blockLast();    // ⑤
Flux.range(1, 100).doOnRequest(lr::add).limitRate(10).blockLast();                      // ⑥
```

```
// 결과 (Reactor 3.8.7)
R1 = [request(3), onNext 1, onNext 2, onNext 3, --쉬었다가--, request(2), onNext 4, onNext 5, cancel(), onCancel]
R2 subscribe() 기본 요청 = [9223372036854775807] (Long.MAX_VALUE=true)
R3 publishOn 위쪽 요청 = 처음 256, 이후 [192, 192, 192] … (총 6번)
R4 limitRate(10) 위쪽 요청 = [10, 8, 8, 8, 8] … (총 13번)
```

- **R1**: 범위는 1~10인데 요청한 5개만 왔고, `cancel()` 뒤엔 더 오지 않아요. `onComplete`도 오지 않아요(취소는 완료가 아니에요).
- **R2**: 그냥 `subscribe()`하면 **무제한 요청**. "배압이 있는 줄 알았는데 다 밀려온다"의 정체예요.
- **R3**: `publishOn`은 다른 스레드로 넘기기 위한 **큐(256)를** 두고, 75%를 소비할 때마다 **192씩** 다시 채워요. 아래가 무제한이어도 위로는 이렇게 끊어서 요청해요.
- **R4**: `limitRate(10)`으로 위쪽 요청을 **10, 이후 8씩**으로 줄였어요.

### 5.3 배압을 못 따르는 소스 — 실행해 보기

```java
Flux.interval(Duration.ofMillis(1)).take(200)                                    // 1ms마다 틱
    .concatMap(i -> Mono.delay(Duration.ofMillis(10)).thenReturn(i), 1)          // 10ms 걸리는 소비자, 1개씩 요청
    .blockLast();

Flux.interval(Duration.ofMillis(1)).take(200).onBackpressureDrop(x -> dropped.incrementAndGet())   …
Flux.interval(Duration.ofMillis(1)).take(200).onBackpressureLatest()                                …
Flux.interval(Duration.ofMillis(1)).take(200).onBackpressureBuffer(20)                              …
```

```
// 결과 (Reactor 3.8.7)
O1 전략 없음              = OverflowException: Could not emit tick 2 due to lack of requests
                           (interval doesn't support small downstream requests that replenish slower than the ticks)
O2 onBackpressureDrop     = 받은 21개 [0, 1, 11, 21, 31]… 버린 179개
O3 onBackpressureLatest   = 받은 22개, 마지막 199
O4 onBackpressureBuffer(20) = OverflowException: The receiver is overrun by more signals than expected (bounded queue...)
A  Flux → JDK Flow.Publisher → Flux = [1, 2, 3] / Flux는 org.reactivestreams.Publisher? true
```

- **O1**: 시계는 늦출 수 없어요. 요청이 없을 때 틱이 생기자 바로 오류.
- **O2**: 처리 중에 온 틱은 버리고, 요청이 생긴 순간의 틱부터 받아요(0, 1, 11, 21…). 버린 개수를 콜백으로 셀 수 있어요.
- **O3**: 마지막(199)은 반드시 받아요. "최신 상태"가 중요한 곳에 맞아요.
- **O4**: 20개 보관함으로는 200ms 동안의 폭주를 다 못 담아 결국 오류. 버퍼는 **잠깐의** 폭주용이에요.

> [!example] 🧪 직접 해보기
> 1. 5.2 R1에서 `request(3)` 대신 `request(0)`을 해 보세요. `BaseSubscriber`에선 **아무 일도 일어나지 않아요**(Reactor가 `CoreSubscriber`에 완화 규칙 적용, 디버그 로그 "Negative request"). 같은 걸 일반 `org.reactivestreams.Subscriber`로 하면 `onError IllegalArgumentException: §3.9 violated: positive request amount required but it was 0`이 와요(실행 확인).
> 2. 5.2 R3에서 `-Dreactor.bufferSize.small=32`로 실행해 처음 요청이 32로 바뀌는지 확인해요.
> 3. 5.3 O4의 버퍼를 `onBackpressureBuffer(20, x -> {}, BufferOverflowStrategy.DROP_OLDEST)`로 바꿔 보세요. 오류 대신 가장 오래된 값을 버려요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Reactor를 쓰면 자동으로 배압이 걸려 느린 소비자가 보호된다"
> **왜 그렇게 생각하기 쉬울까?** 배압이 Reactive Streams의 핵심이라고 배우니까요.
> ✅ **사실**: `subscribe()`는 기본으로 **무제한**을 요청해요(R2). 배압이 실제로 작동하려면 소비 쪽이 요청을 조절(`BaseSubscriber`, `limitRate`, `concatMap`의 동시성 등)하거나, 경계(HTTP·DB 드라이버·메시지 브로커)가 배압을 지원해야 해요. 그리고 **시간 기반 소스**는 아예 배압을 따를 수 없어 전략이 필요해요(5.3).

> [!failure] ❌ 오해 2: "배압 = 버퍼"
> **왜 그렇게 생각하기 쉬울까?** 넘치는 걸 막으려면 쌓아 두면 될 것 같아요.
> ✅ **사실**: 배압은 **"덜 보내게 하는 것"**(요청 기반 흐름 제어)이고, 버퍼는 배압을 못 쓸 때의 **완충 장치**예요. 무한 버퍼는 2절의 OOM으로 가는 길이에요. 버퍼는 크기를 정하고 넘쳤을 때의 정책을 정해요(O4).

> [!failure] ❌ 오해 3: "`Flow`(JDK)가 있으니 Reactor가 필요 없다"
> **왜 그렇게 생각하기 쉬울까?** 같은 인터페이스가 JDK에 들어왔으니까요.
> ✅ **사실**: `Flow`는 **인터페이스(계약)뿐이고**, 실무에 필요한 수백 개의 연산자(변환·조합·재시도·스케줄링)는 없어요. JDK 구현 `SubmissionPublisher`도 단순한 생산자 하나예요. 인터페이스는 표준으로, 연산자는 Reactor·RxJava로 써요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 무제한 버퍼로 "해결"
> **증상**: `OverflowException`이 나서 `onBackpressureBuffer()`(무제한)를 붙였더니 며칠 뒤 메모리 부족.
> **원인**: 생산이 소비보다 **지속적으로** 빠르면 버퍼는 시간 문제일 뿐이에요.
> **해결**: 원인을 먼저 봐요. 늦출 수 있는 소스면 요청을 조절, 없으면 drop/latest/샘플링(`sample`), 또는 소비자를 늘려요. 버퍼는 **크기 제한 + 넘침 정책**과 함께.

> [!warning] ⚠️ 함정 2: 규칙을 어기는 직접 구현
> **증상**: `Publisher`를 직접 구현했더니 가끔 `onNext`가 두 스레드에서 동시에 와서 상태가 깨졌어요.
> **원인**: 명세의 직렬 신호(Rule 1.3)·요청 수 추적 규칙을 지키지 않았어요.
> **해결**: `Publisher`를 직접 구현하지 말고 `Flux.create`·`Flux.generate`·`Sinks`([[15-03_Mono와_Flux|15-03]]) 같은 **검증된 생성기**를 써요. 꼭 직접 만들면 TCK로 검사해요.

**베스트 프랙티스**

- **경계에서 배압을 이어 주기** — R2DBC·WebClient·Kafka(리액티브) 같은 배압 지원 드라이버.
- **시간·외부 푸시 소스엔 전략을 명시** — drop/latest/bounded buffer.
- **큰 결과는 `limitRate`로 끊어 요청**, 로그로 `doOnRequest`를 확인.
- **`Publisher` 직접 구현 금지** — 생성 연산자·`Sinks` 사용.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스로 확인 1 — Reactor의 선요청 (펼치기)
> - `publishOn`의 기본 prefetch는 `Queues.SMALL_BUFFER_SIZE`(기본 256, `reactor.bufferSize.small`), 보충 기준(limit)은 prefetch의 75%(`Operators.unboundedOrLimit`) → 192(5.2 R3).
> - `limitRate(n)`은 `publishOn(Schedulers.immediate(), n)`과 같은 원리로, 보충량을 `n − n/4`(10 → 8)로 계산해요(R4).
> - `Flux.interval`은 요청이 0일 때 틱이 오면 `Exceptions.failWithOverflow("Could not emit tick … due to lack of requests …")`(O1).
>
> 📁 `reactor-core` 3.8.7 — `FluxPublishOn`, `FluxInterval`, `reactor.util.concurrent.Queues`

> [!info]- 🔬 명세로 확인 2 — 꼭 알아 둘 규칙 (펼치기)
> - **1.1** 발행자가 보내는 `onNext` 총수는 구독자가 요청한 총수 이하.
> - **1.3** `onSubscribe`·`onNext`·`onError`·`onComplete`는 직렬로(동시 호출 금지).
> - **1.7** `onError`·`onComplete` 뒤엔 신호 없음.
> - **2.13** `null` 신호 금지(`NullPointerException`).
> - **3.9** `request(n ≤ 0)`이면 `onError(IllegalArgumentException)`. Reactor `Operators.validate(n)`는 `CoreSubscriber` 경로에선 `reportBadRequest`(디버그 로그)만 하고 무시해요.
> - **3.17** 누적 요청이 `Long.MAX_VALUE`면 "무제한"으로 취급.
>
> 📁 Reactive Streams Specification 1.0.4 (JVM)

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 사건 | 의미 |
> |---|---|---|
> | 2013 | Netflix RxJava (Rx.NET 포팅) | JVM 리액티브 연산자 |
> | 2015 | **Reactive Streams 1.0** (Netflix · Pivotal · Lightbend · Red Hat 등) | 배압 계약 표준화 |
> | 2016 | Reactor 3, RxJava 2 — Reactive Streams 기반 재작성 | 서로 호환 |
> | 2017 | **JDK 9 `Flow`** | 명세가 JDK에 |
> | 2017 | Spring 5 WebFlux (Reactor 기반) | 스프링 리액티브 |
> | 2022 | Reactive Streams 1.0.4 | 현재 버전 |
> | 2025 | Reactor 2025.0 (core 3.8) | 이 장의 기준 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 네 인터페이스: **Publisher · Subscriber · Subscription(request/cancel) · Processor**.
> - 신호: `onSubscribe → request(n) → onNext* → onComplete | onError`, 직렬, 끝은 한 번.
> - **배압 = 요청한 만큼만** 보내기(소비자 주도). `subscribe()` 기본은 무제한, 진짜 조절은 연산자 선요청(256/192, `limitRate`).
> - 늦출 수 없는 소스엔 **drop · latest · bounded buffer**, 무제한 버퍼 금지.
> - JDK `Flow` = 같은 계약, 연산자는 Reactor·RxJava.
> - 🔑 **한 문장 암기**: "**주문한 만큼만 납품 — 시계처럼 멈출 수 없는 납품엔 버릴지, 최신만 둘지, 작은 창고를 둘지 정하라.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[15-01_왜_리액티브인가|15-01 논블로킹]]
- 이 장을 기반으로 하는 개념: [[15-03_Mono와_Flux|15-03 Mono·Flux]] → [[15-04_Reactor_연산자|15-04 연산자(flatMap 동시성)]] → [[15-12_R2DBC와_리액티브_데이터|15-12 DB까지 배압]] → [[15-13_SSE_WebSocket_RSocket|15-13 스트리밍]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 다음 코드가 출력하는 요청 로그는?

```java
Flux.range(1, 50).doOnRequest(n -> System.out.print(n + " "))
    .limitRate(20).take(5).blockLast();
```

> [!success]- 정답과 해설
> **`20`**(한 번, 실행 확인). `take(5)`가 아래에서 5개만 필요하지만, `limitRate(20)`이 위로 20을 요청하고, 5개를 받으면 `take`가 취소해서 보충 요청이 일어나기 전에 끝나요. (`take`는 아래 요청을 5로 제한하지만 `limitRate`가 위로 보내는 양은 자기 규칙을 따라요.)

**문제 2. (버그 찾기)** 주문 이벤트를 받아 DB에 저장하는 코드예요. 운영에서 메모리가 계속 늘어요. 원인은?

```java
orderEventsFromBroker()                     // 브로커가 밀어주는 이벤트 (배압 미지원)
    .onBackpressureBuffer()                 // OverflowException 때문에 추가
    .flatMap(e -> repository.save(e))       // 저장이 생산보다 느림
    .subscribe();
```

> [!success]- 정답과 해설
> **무제한 버퍼**예요(함정 1). 저장이 생산보다 지속적으로 느리니 버퍼가 끝없이 커져요. 해결: 브로커의 배압 지원 클라이언트(요청만큼 가져오기)를 쓰거나, 저장 동시성을 늘리고(`flatMap(…, n)`), 그래도 안 되면 크기 제한 버퍼 + 넘침 정책(오래된 것 버리기·브로커로 되돌리기)이나 소비자 확장을 검토해요.

**문제 3. (설계 선택)** 각 소스에 맞는 전략은? ⓐ 배압 그대로(요청 조절) ⓑ drop ⓒ latest ⓓ bounded buffer
- (A) 배달 기사의 현재 GPS 위치를 1초마다 받아 지도에 표시
- (B) DB에서 100만 행을 읽어 파일로 내보내기
- (C) 초당 수천 건의 클릭 로그를 샘플링해 대시보드에 표시
- (D) 10초에 한 번 정도 짧게 몰리는 결제 웹훅

> [!success]- 정답과 해설
> (A) **ⓒ latest** — 최신 위치만 의미 있어요. (B) **ⓐ** — R2DBC는 배압을 지원하니 `limitRate`로 끊어 읽어요. (C) **ⓑ drop**(또는 `sample`) — 손실 허용. (D) **ⓓ bounded buffer** — 잠깐의 폭주를 흡수(웹훅은 잃으면 안 되니 넘칠 땐 재시도 요청 응답).

---

## 12. 🎤 면접 질문

> [!question]- Q. 배압(backpressure)이 무엇이고 Reactive Streams는 어떻게 구현하나요?
> 생산자가 소비자보다 빠를 때 소비자가 감당할 수 있는 만큼만 받도록 흐름을 제어하는 것입니다. Reactive Streams에서는 구독 시 받은 `Subscription`으로 소비자가 `request(n)`을 보내고, 발행자는 요청된 총량을 넘겨 `onNext`를 보낼 수 없습니다. 그래서 중간에 무한 버퍼 없이 속도가 맞춰집니다. 다만 Reactor의 `subscribe()`는 기본으로 무제한을 요청하고, 실제 조절은 `publishOn`·`limitRate` 같은 연산자의 선요청이나 배압을 지원하는 드라이버에서 일어납니다.
>
> ↳ **꼬리 질문**: 배압을 따를 수 없는 소스는요? → `interval`이나 외부 푸시처럼 늦출 수 없는 소스는 요청이 없으면 `OverflowException`이 나므로 `onBackpressureDrop`·`Latest`·크기 제한 `Buffer` 중 의미에 맞는 전략을 둡니다. 무제한 버퍼는 메모리 고갈로 이어집니다.

> [!question]- Q. Reactive Streams와 JDK `Flow`, Reactor의 관계는요?
> Reactive Streams는 Publisher·Subscriber·Subscription·Processor 네 인터페이스와 규칙으로 된 비동기 스트림의 배압 표준이고, JDK 9의 `Flow`는 같은 인터페이스를 JDK에 넣은 것입니다. Reactor와 RxJava는 이 계약을 구현하면서 수많은 연산자를 제공하는 라이브러리라 서로 그대로 연결되고, JDK `Flow`와는 어댑터로 오갑니다.

---

## ✅ 셀프 체크

- [ ] 네 인터페이스와 각 메서드의 역할을 설명할 수 있다
- [ ] 신호 순서와 핵심 규칙(요청 총량, 직렬, 한 번의 종료, request 양수)을 말할 수 있다
- [ ] `subscribe()` 기본 무제한 요청과 연산자 선요청(256/192, `limitRate`)을 로그로 확인할 수 있다
- [ ] 배압을 못 따르는 소스에 drop · latest · bounded buffer를 고를 수 있다
- [ ] JDK `Flow`, Reactor, RxJava의 관계를 안다

## 📚 참고 자료

- [Reactive Streams Specification 1.0.4](https://github.com/reactive-streams/reactive-streams-jvm/blob/v1.0.4/README.md) · [JDK 21 `java.util.concurrent.Flow`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/Flow.html)
- [Reactor Reference — Backpressure and ways to reshape requests](https://projectreactor.io/docs/core/release/reference/coreFeatures/flux.html) · [Which operator do I need?](https://projectreactor.io/docs/core/release/reference/apdx-operatorChoice.html)
- 실행 확인: JDK `SubmissionPublisher` + 직접 구현 구독자(J), Reactor `BaseSubscriber` 요청·취소, 기본 무제한 요청, `publishOn`·`limitRate` 선요청(R1~R4), `interval` 오버플로와 drop·latest·buffer(O1~O4), `JdkFlowAdapter`(A) — Reactor 3.8.7 · JDK 21

---

⬅️ 이전: [[15-01_왜_리액티브인가|15-01 왜 리액티브인가]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-03_Mono와_Flux|15-03 Project Reactor]]
