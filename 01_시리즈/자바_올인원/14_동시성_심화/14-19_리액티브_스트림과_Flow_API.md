---
id: "14-19"
title: 리액티브 스트림과 Flow API
part: "[[14-00_동시성_심화_지도]]"
level: 3
since: "9"
checked_jdk: 25
status: review
prereq: ["[[14-12_BlockingQueue와_생산자-소비자]]", "[[14-06_CompletableFuture_완전_정복]]"]
aliases: [리액티브 스트림, Reactive Streams, Flow, java.util.concurrent.Flow, Publisher, Subscriber, Subscription, Processor, SubmissionPublisher, 백프레셔, 역압, backpressure, request(n), 요청 기반, demand, onNext, onComplete, onError, Reactor, RxJava, 리액티브 프로그래밍]
tags: [java/concurrency, level/3, interview]
---

# 14-19. 리액티브 스트림과 Flow API — 받는 쪽이 속도를 정하기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 크기 제한이 있는 `BlockingQueue`는 생산자를 `put`에서 **기다리게** 해서 역압을 걸었어요(14-12). 그런데 스레드를 기다리게 하지 않고 데이터를 **밀어 주는**(push) 비동기 방식에서는 어떻게 속도를 맞출까요?
> **이 노트**는 그 표준 약속인 **리액티브 스트림**과, 자바 9가 그 약속을 그대로 담은 `java.util.concurrent.Flow`예요. 핵심은 하나예요. **받는 쪽이 `request(n)`으로 "n개까지 보내라"고 요청한 만큼만 보낸다.** 요청을 0개로 두자 데이터 5개가 대기만 했고, `request(2)`를 하자 정확히 2개가 왔어요. JDK의 구현 `SubmissionPublisher`는 1 ms씩 처리하는 구독자에 맞춰 생산자를 늦췄고(500개에 538 ms), 기다리지 않는 `offer`로 바꾸자 468개를 버렸어요.
> **다음**은 이 모든 동시성의 바닥, CPU와 캐시예요: [[14-20_하드웨어와_동시성|14-20 하드웨어와 동시성]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **리액티브 스트림은 비동기로 데이터를 흘려보내는 발행자(`Publisher`)와 받는 구독자(`Subscriber`) 사이의 약속이에요. 구독자가 `Subscription.request(n)`으로 받을 수 있는 만큼을 요청하고, 발행자는 그보다 많이 `onNext`를 보내지 않아요. 그래서 빠른 발행자가 느린 구독자를 덮치지 않는 **역압**(backpressure)이 비동기에서도 지켜져요. 자바 9의 `Flow`는 이 네 인터페이스를 표준에 넣은 것이고, Reactor·RxJava 같은 라이브러리가 그 위에서 연산자를 제공해요.**

> [!tip] 🏭 자바 공장 비유 — "몇 개 더 보내 주세요" 주문서
> 14-12의 컨베이어 벨트는 칸이 차면 **조립 직원이 손을 멈추고 기다렸어요.** 그런데 조립 라인이 여러 포장 라인에 물건을 보내는 데다, 직원이 서서 기다리는 게 아까운 공장이라면?
> 그래서 규칙을 바꿔요. 포장 라인이 조립 라인에 **주문서**를 보내요. "지금 3개 받을 수 있어요." 조립 라인은 주문서에 적힌 만큼만 보내고, 더 보내고 싶어도 다음 주문서가 올 때까지 기다려요(정확히는 쌓아 두거나, 버리거나). 포장 라인은 처리하는 대로 "2개 더요"라고 다시 주문해요. 보내는 쪽이 아니라 **받는 쪽이 흐름의 속도를 정하는** 거예요.
>
> **비유가 깨지는 지점**: 주문서는 "보내도 되는 양"만 정할 뿐, 조립 라인이 물건을 **만드는** 속도까지 막지는 못해요. 주문이 안 오는 동안 만든 물건을 어디 둘지(버퍼), 넘치면 기다릴지 버릴지는 발행자가 정해야 해요(4절). 그리고 쇼핑몰 주문처럼 사람의 클릭이 원천이면 "멈춰!"라고 할 수도 없어서, 결국 어딘가에서는 버리거나 거절해야 해요.

## 2. 네 인터페이스와 신호의 순서

```java
public final class Flow {                                  // java.util.concurrent.Flow (자바 9)
    interface Publisher<T>    { void subscribe(Subscriber<? super T> s); }
    interface Subscriber<T>   { void onSubscribe(Subscription s);
                                void onNext(T item);
                                void onError(Throwable t);
                                void onComplete(); }
    interface Subscription    { void request(long n); void cancel(); }
    interface Processor<T, R> extends Subscriber<T>, Publisher<R> { }
}
```

신호는 반드시 이 순서예요.

```
subscribe → onSubscribe(subscription) → [request(n) → onNext ≤ n개]* → onComplete 또는 onError (둘 중 하나, 한 번만)
```

- **`onSubscribe`**: 구독이 시작되면 처음 한 번. 구독자는 여기서 받은 `Subscription`으로 요청을 시작해요. **요청하지 않으면 아무것도 오지 않아요.**
- **`request(n)`**: "n개 더 받을 수 있다"는 요청이에요. 요청은 누적돼요. `request(Long.MAX_VALUE)`는 사실상 "제한 없이 보내라"예요.
- **`onNext`**: 요청한 개수를 넘지 않게, 한 번에 하나씩, 순서대로 와요. 같은 구독자에게 동시에 두 번 오지 않아요.
- **`onComplete` / `onError`**: 끝을 알리는 신호. 둘 중 하나만, 한 번만 와요. 그 뒤로는 아무 신호도 없어요.
- **`cancel()`**: 구독자가 그만 받겠다고 알려요.

요청이 흐름을 정하는 걸 직접 봤어요(실습 ②).

```
onSubscribe → [100 ms: 요청 0 → 아무것도 안 옴, 대기 5개] → onNext(1) → onNext(2) → [request(2) 뒤] → onNext(3) → onNext(4) → onNext(5) → onComplete
```

발행자가 5개를 내놓았지만 요청이 0이라 100 ms 동안 아무것도 오지 않았어요. `request(2)`에 정확히 2개, `request(10)`에 나머지 3개와 `onComplete`가 왔어요.

이 인터페이스들은 2015년 Netflix·Pivotal·Lightbend 등이 만든 **리액티브 스트림 명세**(reactive-streams.org)를 그대로 옮긴 거예요. 명세에는 "`onNext`는 요청보다 많이 보내면 안 된다", "`request`에 0 이하를 넘기면 `onError`로 알린다" 같은 규칙 40여 개와 그 준수를 검사하는 테스트 묶음(TCK)이 있어요. 서로 다른 라이브러리끼리도 이 약속만 지키면 연결돼요.

**핵심 정리** — `Publisher`·`Subscriber`·`Subscription`·`Processor` 넷. 순서: `onSubscribe` → `request(n)` → `onNext` ≤ n → `onComplete`|`onError`. 요청하지 않으면 아무것도 안 온다(5개 대기 → `request(2)`에 정확히 2개).

## 3. 역압 — 받는 쪽에 맞춰 늦추기

JDK가 주는 구현은 `SubmissionPublisher` 하나예요. 구독자마다 버퍼를 두고, 실행기(기본은 JDK 25의 `ForkJoinPool.asyncCommonPool()`)에서 구독자에게 신호를 보내요. 버퍼 32칸으로, 1 ms씩 처리하는 구독자에게 500개를 `submit`했어요(실습 ①).

```
32번째 submit 끝 3 ms · 33번째 submit 끝 7 ms · 100번째 submit 끝 81 ms · 500번째 submit 끝 538 ms
구독자 받은 수 500 · 모두 처리 576 ms
```

버퍼가 찰 때까지는 순식간에 들어갔고, 그다음부터 `submit`은 **버퍼에 자리가 날 때까지 기다렸어요.** 생산자의 속도가 구독자의 처리 속도(약 1 ms에 1개)에 맞춰졌어요. 14-12의 `BlockingQueue.put`과 같은 역압이에요. 다른 점은, 구독자가 `request`로 받을 양을 정하고, 신호는 별도 실행기에서 비동기로 간다는 거예요.

#### 기다리지 않는 발행자: `offer`

이벤트 수집처럼 생산자가 절대 막히면 안 되는 경우에는 `offer`를 써요. 넣지 못하면 **버림 처리기**(drop handler)를 부르고 바로 돌아와요(실습 ③).

```
500개 offer 끝 2 ms · 버려짐 468개 · 구독자 받은 수 32 · 모두 처리 37 ms
```

생산자는 2 ms에 끝났지만, 버퍼 32칸 이후의 468개는 버려졌어요. **역압은 "누군가는 기다리거나, 누군가는 버린다"를 선택하는 일**이에요. `offer(item, 시간, 단위, 처리기)`로 잠깐은 기다려 보고, 처리기에서 `true`를 돌려 한 번 더 시도하게 할 수도 있어요.

**핵심 정리** — `SubmissionPublisher.submit`은 구독자 버퍼가 차면 기다려 생산자를 늦춘다(500개 538 ms). `offer`는 기다리지 않고 버림 처리기를 부른다(468개 버림). 역압 = 기다릴지 버릴지의 선택.

## 4. 구독자가 여럿이면

빠른 구독자(0 ms)와 느린 구독자(2 ms) 둘에게 300개를 보냈어요(실습 ④).

```
submit 300개 끝 569 ms · 150번째 submit 시점에 빠른 구독자가 받은 수 150 · 최대 지연(estimateMaximumLag) 33
```

`SubmissionPublisher`는 모든 구독자에게 같은 항목을 보내요(방송). 느린 구독자의 버퍼가 차면 `submit`이 기다리니, **빠른 구독자도 느린 구독자의 속도로 끌려갔어요.** 빠른 구독자는 발행된 만큼 바로 받았지만(150번째에 150개), 발행 자체가 약 2 ms에 1개로 늦춰진 거예요. 한 구독자가 전체를 늦추는 게 싫다면, 느린 구독자 앞에 큐를 두고 버리게 하거나, `offer`로 느린 구독자만 버리게 하거나, 구독자마다 다른 발행자를 쓰는 설계가 필요해요.

**핵심 정리** — 방송형 발행자에서는 가장 느린 구독자가 전체 속도를 정한다(300개 569 ms). 분리가 필요하면 느린 쪽에서 버리기·버퍼·발행자 분리.

> [!example]- 🔮 예측해 보기: 두 구독자 중 A가 `onNext`에서 예외를 던지면, 같은 발행자를 구독한 B는 어떻게 될까요? (클릭해서 정답 확인)
> **정답**: A만 구독이 취소되고 `onError`를 받아요. B는 아무 영향 없이 계속 받아요(실습 ⑥).
> ```
> 구독자 A: [A:1, A:2, A.onError(IllegalStateException)]
> 구독자 B: [B:1, B:2, B:3, B:4, B:5, B.onError(발행자 종료)]
> 구독자 수 1
> ```
> **해설**: `SubmissionPublisher` 문서대로 "구독자 메서드가 예외를 던지면 그 구독은 취소돼요." A는 3에서 터지자 자기가 던진 예외로 `onError`를 받고 빠졌고, 구독자 수가 1이 됐어요. B는 1~5를 다 받은 뒤, 발행자가 `closeExceptionally`로 끝내자 그 원인으로 `onError`를 받았어요. 리액티브 스트림에서 오류는 예외로 던지는 게 아니라 **`onError` 신호로 흘러가요.** 그래서 구독자의 `onNext`에서 예외를 던지는 건 명세상 잘못된 동작이고, 오류는 스스로 처리하거나 `cancel()`해야 해요.

## 5. `Processor` — 중간 단계

`Processor<T, R>`는 위로는 구독자, 아래로는 발행자인 중간 단계예요. `SubmissionPublisher`를 상속해 만들면 간단해요(실습 ⑤).

```java
final class MapProcessor<T, R> extends SubmissionPublisher<R> implements Processor<T, R> {
    final Function<T, R> fn; Subscription up;
    MapProcessor(Function<T, R> fn) { super(ForkJoinPool.commonPool(), 32); this.fn = fn; }
    public void onSubscribe(Subscription s) { up = s; s.request(1); }
    public void onNext(T item) { submit(fn.apply(item)); up.request(1); }   // 아래가 막히면 submit이 기다리고 → 위로의 요청도 늦어짐
    public void onError(Throwable t) { closeExceptionally(t); }
    public void onComplete() { close(); }
}
```

```
발행자 → Processor(×10) → Processor(문자열) → 구독자: [<10>, <20>, <30>, <40>, <50>]
```

중간 단계가 아래쪽에 막히면 위쪽에 다음 요청을 늦게 보내니, 역압이 **사슬을 거슬러 올라가요.** 실무 라이브러리는 이런 `map`, `filter`, `flatMap`, `buffer`, `window`, `retry` 같은 연산자를 수백 개 제공해요. JDK의 `Flow`에는 연산자가 없어요. **인터페이스(약속)만 표준이고 연산자는 라이브러리 몫**이에요.

**핵심 정리** — `Processor` = 구독자이자 발행자인 중간 단계. 아래가 막히면 위로의 `request`가 늦어져 역압이 사슬을 거슬러 오른다. JDK에는 연산자가 없고 Reactor·RxJava가 제공.

## 6. 언제 쓰나 — 가상 스레드 시대의 리액티브

리액티브 프로그래밍이 널리 퍼진 이유는 두 가지였어요.

1. **스레드를 막지 않는 I/O**: 플랫폼 스레드는 비싸서, 기다리는 동안 스레드를 놓아 주는 비동기 코드가 처리량을 높였어요.
2. **흐르는 데이터의 역압과 조합**: 끝없이 들어오는 이벤트를 변환·합치기·창 나누기하며 속도를 맞추는 일.

자바 21의 **가상 스레드**(14-15)는 1번을 블로킹 코드로 해결했어요. 요청-응답형 서버 코드는 이제 `Mono`·`Flux` 사슬 없이, 위에서 아래로 읽히는 코드로 같은 처리량을 낼 수 있어요. 디버깅과 스택 트레이스도 그대로 쓸 수 있고요. 반면 2번, 즉 **스트림 자체**를 다루는 일(카프카 메시지 흐름, 웹소켓 이벤트, 센서 데이터, 서버 전송 이벤트)에는 여전히 리액티브 라이브러리의 연산자와 역압 모델이 강해요.

| 상황 | 추천 |
|---|---|
| 요청 하나에 응답 하나, I/O 대기가 많음 | 가상 스레드 + 블로킹 코드(+ 구조적 동시성 14-17) |
| 생산자·소비자 사이 단순한 역압 | 크기 제한 `BlockingQueue` + 가상 스레드(14-12) |
| 끝없는 이벤트 흐름, 변환·합치기·시간 창 | Reactor/RxJava/Akka Streams (`Flow` 호환) |
| 서로 다른 라이브러리를 연결 | `Flow` 인터페이스 / reactive-streams 어댑터 |

**핵심 정리** — 리액티브의 두 가치: 스레드를 막지 않는 I/O(→ 가상 스레드가 대체), 흐름의 역압·조합(→ 여전히 리액티브 라이브러리). 요청-응답은 가상 스레드, 이벤트 흐름은 리액티브.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 리액티브 스트림 = 비동기 흐름에서의 역압 약속, 자바 9 `Flow`에 네 인터페이스
> 2. 순서: `onSubscribe` → `request(n)` → `onNext` ≤ n → `onComplete`|`onError`(한 번)
> 3. 요청하지 않으면 아무것도 안 온다 — 받는 쪽이 속도를 정함
> 4. `SubmissionPublisher.submit`은 버퍼가 차면 기다림(역압), `offer`는 버림
> 5. 방송형은 가장 느린 구독자가 전체 속도를 정함
> 6. 오류는 던지지 않고 `onError`로 흐른다, 구독자가 던지면 그 구독만 취소
> 7. JDK엔 연산자 없음(Reactor·RxJava 몫), 요청-응답 I/O는 가상 스레드가 대체

## 8. ✅ 스스로 설명해 보기

- [ ] `Flow`의 네 인터페이스와 신호 순서를 그릴 수 있다
- [ ] `request(n)`이 역압을 만드는 원리를 설명할 수 있다
- [ ] `submit`과 `offer`의 차이를 "기다리기 vs 버리기"로 설명할 수 있다
- [ ] 구독자가 여럿일 때 느린 구독자가 미치는 영향을 말할 수 있다
- [ ] 가상 스레드가 있는 지금 리액티브 라이브러리를 쓸 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. 구독자가 `request`를 한 번도 부르지 않으면 발행자는 데이터를 보낼 수 없다
> B. `onComplete` 뒤에도 `onError`가 올 수 있다
> C. `SubmissionPublisher.submit`은 구독자 버퍼가 가득 차면 기다린다
> D. `java.util.concurrent.Flow`에는 `map`, `filter` 같은 연산자가 들어 있다
> E. 같은 구독자에게 `onNext`가 두 스레드에서 동시에 불릴 수 있다
> **정답**: A, C
> **해설**: 요청이 곧 허락이에요(A, 요청 0 → 아무것도 안 옴). 끝 신호는 둘 중 하나, 한 번만이에요(B). `submit`은 막히고 `offer`는 버려요(C). `Flow`는 인터페이스만 있어요(D). `onNext`는 순서대로 하나씩 와요(E).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> /** 1..n을 요청받은 만큼만 같은 스레드에서 보내는 아주 작은 발행자 */
> static Publisher<Integer> range(int n) {
>     return sub -> sub.onSubscribe(new Subscription() {
>         int next = 1; long demand; boolean emitting, done;
>         public void request(long k) {
>             demand += k;
>             if (emitting) return;                 // onNext 안에서 다시 request하면 바깥 반복문이 이어서 보냄
>             emitting = true;
>             while (demand > 0 && next <= n) { demand--; sub.onNext(next++); }
>             if (next > n && !done) { done = true; sub.onComplete(); }
>             emitting = false;
>         }
>         public void cancel() { next = n + 1; done = true; }
>     });
> }
>
> List<String> log = new ArrayList<>();
> range(5).subscribe(new Subscriber<>() {
>     Subscription s; int got;
>     public void onSubscribe(Subscription s) { this.s = s; log.add("S"); log.add("r2"); s.request(2); }
>     public void onNext(Integer x) {
>         log.add(String.valueOf(x));
>         if (++got % 2 == 0) { log.add("r2"); s.request(2); }
>     }
>     public void onError(Throwable t) { log.add("E"); }
>     public void onComplete() { log.add("C"); }
> });
> System.out.println(String.join(" ", log));
> ```
> **정답**: `S r2 1 2 r2 3 4 r2 5 C`
> **해설**: 구독자는 `onSubscribe`에서 2개를 요청하고, 2개를 받을 때마다 2개를 더 요청해요. 발행자는 요청만큼만 보내요. 2번째 `onNext` 안에서 부른 `request(2)`는 `emitting` 표시 때문에 바로 보내지 않고 요청 수만 늘리고, 바깥 반복문이 이어서 3, 4를 보내요. 이렇게 해야 `onNext` 안의 `request`가 재귀로 깊어지지 않아요(명세 규칙 3.3). 5까지 보낸 뒤 더 보낼 게 없으니 `onComplete`. 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[14-20_하드웨어와_동시성|14-20 하드웨어와 동시성]] — 지금까지 본 모든 도구의 바닥에 있는 캐시 줄, 거짓 공유, `@Contended`, 캐시 일관성(MESI)을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`SubmissionPublisher`의 구독자별 버퍼, 명세의 핵심 규칙, 라이브러리와의 연결) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/14-19/` (`FlowDemo.java`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/14-19
> javac -d out FlowDemo.java && java -Dstdout.encoding=UTF-8 -cp out FlowDemo     # ①~⑥ (약 2초)
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ①의 구독자를 `request(Long.MAX_VALUE)` 한 번으로 바꿔 보세요. 생산자의 `submit`은 여전히 늦춰지나요? 요청과 버퍼는 각각 무엇을 막는지 정리해 보세요.
> 2. 퀴즈 2의 발행자에서 `emitting` 검사를 빼고 `range(100_000)`을 구독해 보세요. 무슨 일이 생기나요?
> 3. 14-12의 `ArrayBlockingQueue(32)` + 가상 스레드 소비자로 ①과 같은 실험을 해 보세요. 코드 길이와 동작을 비교해 보세요.

### 🔬 내부 동작

#### `SubmissionPublisher`의 구독자별 버퍼

`SubmissionPublisher`는 구독자마다 `BufferedSubscription`이라는 내부 객체를 만들어요. 이 안에 원형 배열 버퍼(처음엔 작게 시작해 `maxBufferCapacity`까지 2배씩 커져요), 요청 수(`demand`), 그리고 실행기에서 구독자 메서드를 부르는 소비 작업(`ConsumerTask`)이 있어요. `submit`은 모든 구독자의 버퍼에 항목을 넣고, 어느 하나라도 가득 차 있으면 자리가 날 때까지 `ForkJoinPool.managedBlock`으로 기다려요(14-14). 소비 작업은 `demand`가 남아 있는 동안만 버퍼에서 꺼내 `onNext`를 불러요. 그래서 **버퍼는 생산자를 막고, 요청은 구독자에게 가는 흐름을 막아요**(변형 과제 1). 최대 버퍼 크기는 생성자 인자이고, 기본값 `Flow.defaultBufferSize()`는 256이에요.

#### 명세의 핵심 규칙 몇 가지

리액티브 스트림 명세 1.0.4는 규칙에 번호를 붙여 두었어요.

- **1.1**: 발행자가 보내는 `onNext` 수는 요청한 수의 합을 넘으면 안 돼요.
- **1.3**: 구독자에게 가는 신호는 순차적이어야 해요(동시에 두 신호 금지).
- **2.13**: 구독자의 메서드는 정상적으로 돌아와야 하고, `null`이 아닌 인자에 예외를 던지면 안 돼요 — 오류는 `onError`로 흘러야 해요.
- **3.3**: `onNext` 안에서 부른 `request`가 무한 재귀가 되지 않게 해야 해요(퀴즈 2의 `emitting` 표시).
- **3.9**: `request`에 0 이하를 넘기면 `onError(IllegalArgumentException)`으로 알려야 해요.

직접 `Publisher`를 구현하면 이 규칙을 다 지키기가 매우 어려워요. 그래서 실무에서는 라이브러리의 발행자를 쓰고, 직접 만든다면 TCK로 검사해요.

#### 라이브러리와의 연결

Reactor의 `Flux`/`Mono`, RxJava의 `Flowable`은 `org.reactivestreams` 패키지의 인터페이스를 구현해요. `Flow`와는 이름과 메서드가 같지만 패키지가 달라서, `org.reactivestreams.FlowAdapters`(reactive-streams 라이브러리)로 서로 감싸 연결해요. JDK 11의 `java.net.http.HttpClient`는 요청 본문과 응답 본문을 `Flow.Publisher<ByteBuffer>`·`Flow.Subscriber`로 다뤄서, 응답을 받는 속도를 구독자가 조절할 수 있어요(22장).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 9 | `java.util.concurrent.Flow`(`Publisher`·`Subscriber`·`Subscription`·`Processor`), `SubmissionPublisher` | JEP 266, 소스 `@since 9` |
| 11 | `HttpClient`의 본문 처리가 `Flow` 기반 | JEP 321 |
| 21 | 가상 스레드 — 요청-응답형에서 리액티브의 필요가 줄어듦 | JEP 444 |
| 25 | `SubmissionPublisher()` 기본 실행기가 `ForkJoinPool.asyncCommonPool()` | JDK 25 소스 |

### 🔁 다른 언어로 치면

- **Kotlin**: `Flow`(코루틴)는 **당겨 오는**(pull) 방식이라, 수집하는 쪽이 `suspend`로 멈추면 생산도 자연히 멈춰 역압이 공짜예요. `kotlinx-coroutines-reactive`로 리액티브 스트림과 연결해요.
- **JavaScript**: RxJS의 `Observable`은 원래 역압이 없는 밀어 주기 모델이에요. 웹 표준 `ReadableStream`은 `highWaterMark`와 `pull`로 역압을 지원해요.
- **C#**: `IObservable<T>`(Rx.NET)는 역압이 없고, `IAsyncEnumerable<T>`(`await foreach`)가 당겨 오기로 역압을 줘요.
- **Go**: 채널이 곧 역압이에요. 받는 쪽이 안 받으면 보내는 쪽이 막혀요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "리액티브로 짜면 무조건 빠르다"
> **사실**: 리액티브는 스레드를 놓아 주는 방식으로 **처리량**을 높여요. 요청 하나의 지연은 줄지 않고, 연산자 사슬 자체의 비용도 있어요. 가상 스레드가 있는 지금 요청-응답 코드라면 블로킹 스타일이 같은 처리량을 더 쉬운 코드로 내요.

> [!bug] 🙅 흔한 오해: "`request(Long.MAX_VALUE)`면 역압이 없다"
> **사실**: 구독자→발행자 방향의 제한은 없어지지만, `SubmissionPublisher`의 버퍼는 여전히 차고 `submit`은 여전히 막혀요. "무제한 요청"은 "나는 다 받을 수 있다"는 선언일 뿐, 실제 처리 속도를 바꾸지 못해요.

> [!bug] 🙅 흔한 오해: "역압이 있으면 데이터를 잃지 않는다"
> **사실**: 역압은 원천이 속도를 늦출 수 있을 때만 데이터를 지켜요. 사용자 클릭, 센서처럼 멈출 수 없는 원천은 결국 어딘가에서 버리거나 거절해야 해요(`offer`의 468개). 무엇을 버릴지 설계하는 게 역압 설계예요.

### 🏭 20년차 실무 노트

- **새 서비스라면 가상 스레드부터 고려하세요.** 웹플럭스로 짠 요청-응답 API가 디버깅과 신규 인력 교육에 비용이 큰 경우가 많아요. 자바 21 이상이면 가상 스레드 + 블로킹 클라이언트로도 같은 처리량을 낼 수 있어요. 이미 잘 돌아가는 리액티브 코드를 일부러 옮길 필요는 없어요.
- **스트리밍에는 리액티브가 여전히 강해요.** 카프카에서 읽어 변환·집계해 다른 곳으로 흘리는 일, 웹소켓으로 수만 명에게 이벤트를 밀어 주는 일에는 `buffer`, `window`, `onBackpressureDrop` 같은 연산자가 시간을 크게 아껴 줘요.
- **역압 정책을 명시하세요.** 넘칠 때 기다릴지(생산자 막기), 오래된 것을 버릴지, 새것을 버릴지, 샘플링할지를 정하고, 버린 수를 지표로 남기세요.

> [!danger] 🔥 실무 사고 — "알림 서버가 이벤트 폭주 때마다 OOM으로 죽어요"
> **증상**: 실시간 알림 서버가 대형 이벤트 날마다 메모리가 치솟아 OOM으로 재시작됐어요. 평소에는 문제없었어요.
> **원인**: 메시지 큐에서 읽은 이벤트를 리액티브 사슬로 웹소켓 구독자들에게 보냈는데, 사슬 중간에 `onBackpressureBuffer()`를 **크기 제한 없이** 붙여 두었어요. 일부 사용자의 네트워크가 느리면 그 구독자 쪽 버퍼가 끝없이 커졌어요. 역압을 "버퍼로 흡수"한다고 생각했지만, 제한 없는 버퍼는 역압을 없앤 것과 같았어요(14-12의 무제한 큐와 똑같은 문제).
> **해결**: 구독자별 버퍼에 크기 제한(256)을 두고, 넘치면 가장 오래된 알림부터 버리게(`DROP_OLDEST`) 했어요. 버린 수를 사용자별 지표로 남겨, 계속 밀리는 연결은 끊고 다시 연결하게 했어요. 메시지 큐에서 읽는 쪽에도 요청 수를 제한해 원천에 역압이 전해지게 했어요.
> **교훈**: 역압의 끝에는 "기다리기"나 "버리기"가 있어야 해요. 제한 없는 버퍼는 문제를 메모리로 미룰 뿐이에요.

### 🎤 면접 포인트

> [!question]- Q. 리액티브 스트림의 역압(backpressure)은 무엇이고 어떻게 동작하나요?
> **답변 뼈대**: 비동기로 데이터를 밀어 주는 발행자가 느린 구독자를 덮치지 않게, 구독자가 받을 수 있는 양을 요청하는 방식입니다. 자바 9의 `Flow`는 `Publisher`, `Subscriber`, `Subscription`, `Processor` 네 인터페이스로 이를 표준화했습니다. 구독이 시작되면 `onSubscribe`로 `Subscription`을 받고, 구독자가 `request(n)`으로 n개를 요청하면 발행자는 그 이하로만 `onNext`를 보내며, 끝은 `onComplete`나 `onError` 한 번으로 알립니다. 요청하지 않으면 아무것도 오지 않습니다. 발행자가 생산 속도까지 늦출 수 없을 때는 버퍼에 쌓다가 가득 차면 기다리거나 버리는 정책이 필요하고, JDK의 `SubmissionPublisher`는 `submit`이 기다리고 `offer`가 버립니다. 방송형에서는 가장 느린 구독자가 전체 속도를 정합니다.
> **꼬리 질문** → "가상 스레드가 나온 지금도 리액티브가 필요한가요?" → 요청-응답형 I/O의 처리량 문제는 가상 스레드와 블로킹 코드로 더 쉽게 풀 수 있습니다. 하지만 끝없는 이벤트 흐름을 변환·결합하고 시간 창으로 나누며 역압 정책을 적용하는 스트리밍 처리에는 리액티브 라이브러리의 연산자 모델이 여전히 유리합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어): `FlowDemo.java`(① `submit` 역압, ② 요청과 신호 순서, ③ `offer` 버림, ④ 구독자 둘, ⑤ `Processor` 사슬, ⑥ 오류), 퀴즈 2(`S r2 1 2 r2 3 4 r2 5 C`, 세 번)
- JDK 25 소스: `java/util/concurrent/Flow.java`(`@since 9`, `DEFAULT_BUFFER_SIZE = 256`), `SubmissionPublisher.java`(기본 생성자 `ForkJoinPool.asyncCommonPool()`, "If any Subscriber method throws an exception, its subscription is cancelled", `BufferedSubscription`)
- Reactive Streams 명세 1.0.4(reactive-streams.org) — 규칙 1.1, 1.3, 2.13, 3.3, 3.9
- JEP 266(More Concurrency Updates), JEP 321(HTTP Client)
