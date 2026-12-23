---
id: "26-05"
title: 리액티브(Reactor·WebFlux) vs 가상 스레드
part: "[[26-00_자바_생태계_지도]]"
level: 3
since: ""
checked_jdk: 25
status: review
prereq: ["[[26-04_Spring_Boot와_최신_JVM_기능]]", "[[14-19_리액티브_스트림과_Flow_API]]", "[[14-06_CompletableFuture_완전_정복]]", "[[14-15_가상_스레드]]", "[[14-17_구조적_동시성]]"]
aliases: [리액티브 프로그래밍, reactive programming, 리액티브 스트림, Reactive Streams, Project Reactor, 리액터, Flux, Mono, Spring WebFlux, 웹플럭스, Netty, 이벤트 루프, 배압, backpressure, request(n), SubmissionPublisher, Flow API, R2DBC, RxJava, 논블로킹, 콜백 지옥, 가상 스레드 vs 리액티브]
tags: [java/ecosystem, java/concurrency, level/3, interview]
---

# 26-05. 리액티브(Reactor·WebFlux) vs 가상 스레드 — 스레드를 아끼는 두 갈래

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(26-04) 가상 스레드가 블로킹 코드를 그대로 둔 채 "기다리는 스레드"의 비용을 없앤다는 걸 봤어요. 그 전에 자바 생태계가 같은 문제를 푼 방법이 **리액티브 프로그래밍**이에요. 스레드를 막지 않는 논블로킹 I/O 위에서, 데이터를 흐름(스트림)으로 보고 연산자를 이어 붙이며, 소비자가 감당할 만큼만 받는 **배압**까지 규약으로 정했어요. Spring WebFlux와 Project Reactor가 대표예요. 이 노트는 JDK의 `Flow` API로 배압을 직접 재 보고, 같은 일을 콜백 조합과 가상 스레드로 각각 써서 무엇이 같고 무엇이 다른지 비교해요.
> **이 노트**에서는 빠른 생산자 1000개 항목을 1ms씩 걸리는 소비자에게 보냈어요. 배압이 없는 무제한 큐는 생산자가 0\~1ms에 끝나는 대신 처리 못 한 항목이 **999개** 쌓였고, `Flow`의 `submit`은 버퍼 16칸을 넘기지 않으려고 생산자가 **1127\~1143ms** 기다렸어요. `offer`는 넘치는 **982\~983개를 버렸어요**. 가상 스레드 + 블로킹 큐 16칸도 같은 배압을 줬어요. 요청 1000개 × 서비스 3개(각 30ms)는 논블로킹 콜백 조합이 **49\~66ms**, 가상 스레드도 세 호출을 동시에 하면 **63\~67ms**, 순서대로 하면 **105\~120ms**, 플랫폼 풀 200은 **504\~536ms**였어요. 예외가 나자 가상 스레드는 `reserveStock → checkout → handleBlocking` 호출 경로가 스택에 남았지만, 콜백 조합은 **람다 두 개**만 남았어요.
> **다음**은 같은 JVM 위의 다른 언어들이에요: [[26-06_JVM_언어들|26-06 JVM 언어들]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **리액티브는 "스레드가 기다리지 않게" 코드를 콜백과 연산자의 사슬로 바꾸는 방식이고, 가상 스레드는 "기다려도 싸게" 런타임을 바꾸는 방식이에요. 둘 다 적은 OS 스레드로 많은 동시 요청을 처리하지만, 리액티브는 배압·스트리밍·조합 연산자를 규약으로 주는 대신 코드 모양과 디버깅이 바뀌고, 가상 스레드는 평범한 블로킹 코드와 스택 트레이스를 지키는 대신 배압과 동시성 제한을 직접 챙겨야 해요.**

> [!tip] 🏭 자바 공장 비유 — 컨베이어와 번호표
> - **리액티브** = 작업자가 기다리지 않는 **컨베이어 공장**. 작업자는 "부품이 오면 이걸 해라"는 **작업 카드**(콜백·연산자)만 붙여 두고 다른 일을 해요. 컨베이어 끝의 포장 담당이 "지금 2개만 보내"라고 **신호**(request(n))를 보내면 앞 공정은 그만큼만 흘려요(배압, ①).
> - **가상 스레드** = 26-04의 번호표 담당자. 각자 평소처럼 "주문 → 기다림 → 포장"을 **순서대로** 하고, 기다리는 동안 자리를 비워요. 앞 공정이 너무 빠르면 **크기가 정해진 선반**(블로킹 큐)이 차서 자연히 멈춰요(① 마지막 줄).
>
> **비유가 깨지는 지점**: 컨베이어 공장에서 사고가 나면 "누가 이 부품을 올렸는지" 추적이 어려워요. 작업 카드는 남지만 **카드를 붙인 사람의 동선**(호출 스택)은 남지 않기 때문이에요(③). 반대로 번호표 공장은 각자의 동선이 남지만, "선반 크기를 정하는 일"을 잊으면 배압이 사라져요.

## 2. 배압 — 소비자가 감당할 만큼만

```text
① 빠른 생산자(항목 1000개) → 느린 소비자(항목마다 1ms) — 버퍼 16칸                              (실측, 세 번: 범위는 아래 글)
  Flow + submit(차면 생산자가 기다림)             생산자 1143 ms · 소비자 1162 ms | 처리 1000 · 버림   0 | 쌓인 최대   17개
  Flow + offer(차면 버림)                    생산자    2 ms · 소비자   20 ms | 처리   17 · 버림 983 | 쌓인 최대   17개
  배압 없음(무제한 큐)                           생산자    0 ms · 소비자 1126 ms | 처리 1000 · 버림   0 | 쌓인 최대  999개
  가상 스레드 + 블로킹 큐 16칸(put)                생산자 1263 ms · 소비자 1284 ms | 처리 1000 · 버림   0 | 쌓인 최대   16개
```

```java
pub.subscribe(new Flow.Subscriber<>() {
    Flow.Subscription s;
    public void onSubscribe(Flow.Subscription s) { this.s = s; s.request(1); }   // 처음엔 1개만 달라고
    public void onNext(Integer item) { work(item); s.request(1); }               // 하나 처리하면 하나 더
    public void onError(Throwable t) { }
    public void onComplete() { }
});
pub.submit(item);                                          // 버퍼(16)가 차면 생산자가 기다려요
pub.offer(item, (sub, it) -> { dropped++; return false; }); // 차면 버림 처리기를 불러요
```

- **문제: 빠른 쪽이 느린 쪽을 덮쳐요.** 배압이 없으면 생산자는 1000개를 0~1ms에 다 밀어 넣고 끝났지만, 소비자가 못 처리한 항목이 메모리에 **999개**까지 쌓였어요. 실제 서비스에서는 메시지 브로커에서 읽는 속도가 DB에 쓰는 속도보다 빠를 때, 이 큐가 힙을 다 먹고 `OutOfMemoryError`로 끝나요(16장).
- **리액티브 스트림의 답: 받을 만큼만 요청.** Reactive Streams 규약(2015)과 이를 그대로 옮긴 JDK 9의 `java.util.concurrent.Flow`(JEP 266)는 구독자가 `request(n)`으로 **받을 수 있는 개수**를 알리고, 발행자는 그보다 많이 보내지 않게 정했어요(14-19). 구독자가 1개씩 요청하자 `SubmissionPublisher`는 버퍼 16칸(+ 전달 중 1개, 그래서 "쌓인 최대 17")을 넘기지 않았어요. 그다음은 정책이에요. `submit`은 버퍼가 차면 **생산자를 기다리게** 해서 1000개를 모두 처리했고(생산자 1127\~1143ms), `offer`는 **버리는** 쪽을 골라 17\~18개만 처리하고 982\~983개를 버렸어요. 실시간 시세처럼 최신 값만 중요하면 버리기, 주문처럼 하나도 잃으면 안 되면 기다리기예요.
- **가상 스레드의 답: 크기가 정해진 블로킹 큐.** 같은 문제를 가상 스레드로 풀면, 생산자가 `ArrayBlockingQueue(16).put()`을 부르다 큐가 차면 **그냥 막혀요**. 막힌 가상 스레드는 캐리어를 내놓으니 비용이 거의 없고, 결과는 `submit`과 같은 배압이었어요(쌓인 최대 16, 생산자 1233~1264ms). 다만 이건 **같은 JVM 안**의 이야기예요. 네트워크 너머(클라이언트 ↔ 서버, 서버 ↔ DB)까지 "얼마만큼 보내라"를 전파하는 건 리액티브 규약과 그것을 지원하는 프로토콜·드라이버(Reactor Netty, R2DBC, RSocket)가 잘하는 영역이에요.
- **Reactor에서는 연산자로.** Project Reactor의 `Flux`는 `limitRate(n)`(위로 요청을 n개씩), `onBackpressureDrop()`(버리기), `onBackpressureBuffer(크기)`(정해진 만큼 쌓기), `onBackpressureLatest()`(최신만) 같은 연산자로 이 정책을 고르게 해요. 진짜 Reactor로 돌리면 정책에 따라 처리한 개수와 **마지막 값**이 달라져요(④).

**핵심 정리** — 배압 없으면 쌓이고(실측 999개), `Flow`는 `request(n)`만큼만 보내며 `submit`은 기다리기(실측 1000개 처리), `offer`는 버리기(실측 982~983개 버림). 가상 스레드는 크기가 정해진 블로킹 큐로 같은 배압(실측 쌓인 최대 16). 네트워크 너머까지 배압을 전파하는 건 리액티브 쪽의 강점이에요.

## 3. 같은 일, 세 가지 코드

```text
② 요청 1000개 × 서비스 3개(각 30ms) 호출 후 합치기                                               (실측, 세 번: 범위는 아래 글)
  콜백 조합(CompletableFuture, 논블로킹)        66 ms | 합계 검산 6000 | OS 스레드 최고   11개
  가상 스레드, 순서대로 블로킹 호출                  105 ms | 합계 검산 6000 | OS 스레드 최고   11개
  가상 스레드, 세 호출을 동시에(fork)               67 ms | 합계 검산 6000 | OS 스레드 최고   11개
  플랫폼 스레드 풀 200, 순서대로 블로킹              536 ms | 합계 검산 6000 | OS 스레드 최고  211개
```

```java
// (가) 논블로킹 콜백 조합 — 스레드를 막지 않고 '완료되면 할 일'을 이어 붙여요
callAsync(1).thenCombine(callAsync(2), Integer::sum).thenCombine(callAsync(3), Integer::sum);

// (나) 가상 스레드 — 평범한 블로킹 코드. 순서대로면 30 + 30 + 30ms
int total = callBlocking(1) + callBlocking(2) + callBlocking(3);

// (다) 가상 스레드 + 동시 호출 — 동시에 하려면 직접 갈라야 해요(JDK 25에선 구조적 동시성이 프리뷰)
var a = ex.submit(() -> callBlocking(1)); var b = ex.submit(() -> callBlocking(2)); var c = ex.submit(() -> callBlocking(3));
int total = a.get() + b.get() + c.get();
```

```java
// Spring WebFlux + Reactor로 쓰면(실제로 돌린 전체 코드는 real/의 WebfluxLab.java, 결과는 ⑥)
@GetMapping("/checkout/{id}")
Mono<Receipt> checkout(@PathVariable String id) {
    return Mono.zip(stock.reserve(id), price.quote(id), coupon.find(id))     // 세 호출을 동시에
               .map(t -> Receipt.of(t.getT1(), t.getT2(), t.getT3()))
               .timeout(Duration.ofSeconds(2))
               .onErrorResume(StockException.class, e -> Mono.just(Receipt.soldOut(id)));
}
```

②의 콜백 조합은 JDK의 `CompletableFuture`와 논블로킹 타이머(30ms 뒤 결과를 채우는 `ScheduledExecutorService`)로 리액티브의 구조를 흉내 낸 거예요. 진짜 Reactor와 WebFlux로 돌린 결과는 더 깊이의 ④~⑦에 있어요.
- **처리량은 비슷해요.** 논블로킹 콜백 조합은 스레드를 막지 않고 1000개 요청의 3000개 호출을 타이머 스레드 하나가 완료시켜 **49\~66ms**였어요. 가상 스레드도 세 호출을 동시에 하면 **63\~67ms**로 비슷했고, OS 스레드는 둘 다 11개였어요. 플랫폼 풀 200은 블로킹 때문에 **504\~536ms**, OS 스레드 211개였어요(26-04와 같은 이유). "리액티브여야 많은 동시 요청을 견딘다"는 말은 가상 스레드 이후로는 더 이상 맞지 않아요.
- **동시성은 어느 쪽이든 표현해야 해요.** 가상 스레드로 **순서대로** 쓰면 요청마다 90ms라 105\~120ms였어요. 동시에 할 수 있는 호출은 직접 갈라야(fork) 63\~67ms가 돼요. 리액티브는 `zip`·`flatMap`으로 동시성을 연산자에 담고, 가상 스레드는 실행기나 구조적 동시성(`StructuredTaskScope`, JDK 25 기준 프리뷰, 14-17)으로 담아요. **기다림을 싸게 만드는 것**과 **동시에 하는 것**은 다른 문제예요.
- **코드 모양이 달라요.** 리액티브 코드는 `Mono`·`Flux`를 반환하고, 반복문·`try/catch`·`if` 대신 `flatMap`·`onErrorResume`·`filter` 같은 연산자를 써요. 한 곳이 리액티브면 호출하는 쪽도 리액티브여야 이득이 있어서(블로킹 JDBC 하나가 끼면 이벤트 루프가 막혀요) 라이브러리 전체가 리액티브 버전이어야 해요(R2DBC, 리액티브 Redis·Kafka 클라이언트). 가상 스레드는 기존 JDBC·`RestClient`·`synchronized` 코드를 그대로 써요(JDK 24+, 26-04).

**핵심 정리** — 처리량·OS 스레드 수는 논블로킹 콜백과 가상 스레드가 비슷(실측 49\~66ms vs 63\~67ms, 둘 다 11개), 플랫폼 풀은 막힘(실측 504\~536ms). 동시 호출은 어느 방식이든 명시해야 함(실측 순서대로 105\~120ms). 리액티브는 연산자·리액티브 라이브러리 생태계가 필요하고, 가상 스레드는 기존 블로킹 코드를 그대로.

## 4. 디버깅과 운영 — 스택 트레이스가 말해 주는 것

```text
③ 서비스가 예외를 던지면 — 스택 트레이스의 위쪽 프레임(우리 코드 메서드만 표시)                   (실측, 세 번 같음)
  콜백 조합: [람다(in stackTraces), 람다(in callAsync)] | 전체 프레임 10개
  가상 스레드: [reserveStock, checkout, handleBlocking, 람다(in stackTraces)] | 전체 프레임 7개
```

- **누가 불렀는지가 남는가.** 가상 스레드에서 난 예외는 `reserveStock → checkout → handleBlocking` 순서로 **호출 경로**가 스택에 그대로 남았어요. 평범한 메서드 호출이니까요. 콜백 조합은 예외가 **타이머 스레드**에서 콜백을 실행하다 났기 때문에, 스택에는 콜백 람다와 실행기 내부 프레임만 있고 "어느 요청 처리 코드가 이 사슬을 만들었는지"(`handleReactive`)는 없어요. Reactor는 이를 보완하려고 `checkpoint()` 연산자, 조립 시점 추적(`Hooks.onOperatorDebug()`, 비용이 커서 운영에선 주의), 빌드 시점에 추적 정보를 넣는 `reactor-tools` 같은 도구를 둬요.
- **스레드 덤프·프로파일러·로그 문맥.** 가상 스레드는 `jcmd <pid> Thread.dump_to_file -format=json`으로 가상 스레드까지 덤프되고(14-16), 프로파일러의 호출 트리도 평소처럼 읽혀요. 리액티브는 일이 여러 스레드로 옮겨 다녀 `ThreadLocal` 기반 MDC·보안 문맥이 끊기기 쉬워서, Reactor의 `Context`와 문맥 전파 라이브러리로 따로 옮겨 줘요. 26-02의 "현재 스레드 = 현재 요청" 가정이 리액티브에서는 성립하지 않아요.
- **이벤트 루프를 막지 마세요.** WebFlux의 Netty는 CPU 수 정도의 이벤트 루프 스레드로 모든 연결을 처리해요. 그 스레드에서 블로킹 호출(JDBC, `Thread.sleep`, 파일 I/O) 하나가 돌면 **그 루프의 모든 요청이 멈춰요**. 진짜 WebFlux에서 100ms짜리 블로킹 요청 100개가 도는 동안, 상관없는 `/ping`이 **4\~12ms에서 2.4\~3.0초**로 늘었어요(⑦). 블로킹이 꼭 필요하면 `subscribeOn(Schedulers.boundedElastic())`로 별도 스레드로 보내고, 테스트에서 BlockHound 같은 도구로 이벤트 루프 블로킹을 잡아요.

**핵심 정리** — 가상 스레드는 호출 경로가 스택에 남고(실측 `reserveStock → checkout → handleBlocking`), 콜백 조합은 람다만 남음(실측). 리액티브는 `checkpoint`·디버그 훅·`Context`로 보완해야 하고, 이벤트 루프에서 블로킹은 금지(`boundedElastic`으로 격리).

## 5. 무엇을 고를까

| 상황 | 추천 | 이유 |
|---|---|---|
| 일반적인 요청-응답 API, JDBC·기존 라이브러리 사용 | Spring MVC + 가상 스레드(JDK 24+) | 코드·디버깅이 단순, 기존 생태계 그대로 |
| 끝없는 데이터 스트림(SSE·WebSocket·시세·로그 꼬리 따기) | WebFlux + Reactor | 스트림이 기본 단위, 배압·취소가 규약에 있음 |
| 네트워크 너머까지 배압이 필요(대용량 업·다운로드, 브로커 소비) | 리액티브 드라이버(R2DBC·Reactor Kafka 등) | `request(n)`이 프로토콜까지 전파 |
| 여러 비동기 소스를 시간 제한·재시도·병합으로 엮기 | Reactor 연산자, 또는 가상 스레드 + 구조적 동시성 | 연산자 표현력 vs 평범한 코드, 팀 숙련도로 결정 |
| 이미 WebFlux로 잘 돌아가는 시스템 | 유지 | 바꾸는 비용이 이득보다 큼, WebFlux는 Spring 7에서도 지원 |

- **둘은 함께 쓸 수도 있어요.** WebFlux 앱에서 피할 수 없는 블로킹 호출을 가상 스레드 기반 스케줄러로 보내거나, MVC + 가상 스레드 앱에서 스트리밍 엔드포인트 하나만 `Flux`로 내보내는 식이에요. Spring Framework 7.0도 MVC와 WebFlux를 모두 지원하고, API 버전 관리 같은 새 기능을 두 쪽에 함께 넣었어요.
- **팀이 읽을 수 있는 코드인가.** 리액티브의 가장 큰 비용은 성능이 아니라 **학습과 유지보수**예요. 연산자 수십 개, 구독 시점과 조립 시점의 차이, 핫·콜드 발행자, 스케줄러 전환을 팀 전체가 알아야 해요. 가상 스레드가 나온 뒤로 "동시 요청이 많아서" 만으로는 리액티브를 고를 이유가 약해졌어요.

**핵심 정리** — 요청-응답 + 기존 라이브러리 = MVC + 가상 스레드, 스트림·네트워크 배압·풍부한 비동기 조합 = 리액티브. 잘 돌던 WebFlux는 유지, 둘을 섞어 쓸 수도 있음. 결정의 큰 축은 성능보다 코드 복잡도와 팀 숙련도.

> [!example]- 🔮 예측해 보기: WebFlux로 만든 API에서, 한 핸들러가 `Mono.fromCallable(() -> jdbcTemplate.queryForObject(...))`로 JDBC를 불렀어요. 부하가 적을 땐 괜찮았는데, 트래픽이 늘자 **그 API와 상관없는 다른 엔드포인트들까지** 응답이 몇 초씩 늦어졌어요. 왜일까요? (클릭해서 정답 확인)
> **정답**: `fromCallable`은 구독한 스레드에서 그대로 실행돼요. 따로 `subscribeOn`을 주지 않았으니 JDBC 호출이 **Netty 이벤트 루프 스레드**에서 블로킹으로 돌았어요. 이벤트 루프는 CPU 수 정도뿐이고 각 루프가 수많은 연결을 맡고 있어서, 루프 하나가 DB 응답을 기다리는 동안 그 루프에 묶인 **모든 연결**의 요청 처리가 멈춰요. 트래픽이 늘수록 루프들이 모두 DB 대기에 붙잡혀 상관없는 엔드포인트까지 느려졌어요. 해결은 ① `.subscribeOn(Schedulers.boundedElastic())`로 블로킹 호출을 별도 스레드 풀로 격리하거나, ② R2DBC 같은 논블로킹 드라이버로 바꾸거나, ③ 블로킹 라이브러리가 대부분이라면 MVC + 가상 스레드가 더 맞는 선택일 수 있어요.
> **흔한 오해**: "`Mono`로 감싸면 논블로킹이 된다" — 감싸는 건 **모양**일 뿐이에요. 안의 코드가 스레드를 막으면, 그 스레드가 이벤트 루프인 순간 피해가 가장 커요.
> **더 생각해 보기**: 같은 JDBC 호출을 MVC + 가상 스레드에서 하면 왜 이런 전파가 생기지 않을까요?(26-04 ①)

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 리액티브 = 논블로킹 + 연산자 사슬 + 배압 규약, 가상 스레드 = 블로킹 코드 그대로 + 싼 기다림
> 2. 배압 없으면 쌓임(실측 999개), `Flow`는 `request(n)`만큼만(`submit` 기다림·`offer` 버림, 실측)
> 3. 가상 스레드는 크기 정한 블로킹 큐로 같은 배압(실측 16), 네트워크 너머 배압은 리액티브 강점
> 4. 처리량은 비슷(실측 콜백 49\~66ms·가상 스레드 동시 호출 63\~67ms·플랫폼 풀 504\~536ms)
> 5. 동시 호출은 어느 쪽이든 명시(`zip`·`flatMap` vs fork·구조적 동시성), 순서대로 쓰면 느림(실측 105~120ms)
> 6. 가상 스레드는 호출 경로가 스택에 남음, 리액티브는 람다만(실측) → `checkpoint`·`Context`로 보완
> 7. 이벤트 루프에서 블로킹 금지, 요청-응답 + 기존 라이브러리면 MVC + 가상 스레드가 기본값

## 7. ✅ 스스로 설명해 보기

- [ ] 배압이 무엇이고, 없으면 어떤 일이 생기는지 설명할 수 있다
- [ ] `Flow`의 `request(n)`과 `SubmissionPublisher`의 `submit`·`offer` 차이를 말할 수 있다
- [ ] 리액티브와 가상 스레드가 같은 처리량을 내면서도 코드·디버깅이 어떻게 다른지 설명할 수 있다
- [ ] WebFlux에서 이벤트 루프를 막으면 안 되는 이유와 대처법을 말할 수 있다
- [ ] 상황에 따라 MVC + 가상 스레드와 WebFlux 중 하나를 고르고 이유를 댈 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. 리액티브 스트림에서 구독자는 `request(n)`으로 받을 수 있는 개수를 알리고, 발행자는 그보다 많이 보내지 않는다
> B. 가상 스레드를 쓰면 배압이 자동으로 생기므로 큐 크기를 정할 필요가 없다
> C. `Mono`로 감싼 JDBC 호출도 `subscribeOn` 없이 이벤트 루프에서 돌면 그 루프의 다른 요청을 막는다
> D. 가상 스레드로 서비스 세 개를 순서대로 호출하면, 리액티브의 `zip`처럼 자동으로 동시에 실행된다
> E. 블로킹 코드에서 난 예외는 호출 경로가 스택 트레이스에 남지만, 콜백 사슬에서 난 예외는 사슬을 만든 코드가 스택에 없을 수 있다
> **정답**: A, C, E
> **해설**: B — 배압은 **크기가 정해진** 블로킹 큐를 쓸 때 생겨요. 무제한 큐면 가상 스레드여도 쌓여요(실측 999개). D — 순서대로 쓰면 순서대로 기다려요(실측 105~120ms). 동시에 하려면 직접 갈라야 해요.

> [!example]- 🧩 퀴즈 2: JDK 25에서 `java Quiz.java`로 실행해요. 출력 세 줄은? (`Runnable::run`이라 전달은 호출한 스레드에서 바로 일어나요) (클릭해서 정답 확인)
> ```java
> import java.util.ArrayList;
> import java.util.List;
> import java.util.concurrent.Flow;
> import java.util.concurrent.SubmissionPublisher;
>
> public class Quiz {
>     public static void main(String[] args) {
>         System.out.println(new SubmissionPublisher<Integer>(Runnable::run, 3).getMaxBufferCapacity() + " " + Flow.defaultBufferSize());
>
>         List<String> log = new ArrayList<>();
>         Flow.Subscription[] sub = new Flow.Subscription[1];
>         SubmissionPublisher<Integer> pub = new SubmissionPublisher<>(Runnable::run, 2);
>         pub.subscribe(new Flow.Subscriber<>() {
>             public void onSubscribe(Flow.Subscription s) { sub[0] = s; s.request(1); }
>             public void onNext(Integer i) { log.add("n" + i); }
>             public void onError(Throwable t) { log.add("e"); }
>             public void onComplete() { log.add("c"); }
>         });
>         for (int i = 1; i <= 5; i++) pub.offer(i, (s, item) -> { log.add("drop" + item); return false; });
>         System.out.println(log);
>
>         log.clear();
>         sub[0].request(10);
>         pub.close();
>         System.out.println(log);
>     }
> }
> ```
> **정답**:
> ```text
> 4 256
> [n1, drop4, drop5]
> [n2, n3, c]
> ```
> **해설**: ① 버퍼 크기는 **2의 거듭제곱으로 올림**돼서 3을 주면 4예요. 기본 버퍼는 `Flow.defaultBufferSize()` = 256이에요. ② 구독자가 처음에 1개만 요청했으니 `n1`만 전달되고, 2와 3은 버퍼(2칸)에 들어가요. 4와 5는 버퍼가 차서 `offer`가 버림 처리기를 불렀어요(`false`를 돌려 재시도하지 않음). ③ 10개를 더 요청하자 버퍼에 있던 2와 3이 전달되고, `close()`는 남은 항목을 다 전달한 뒤 `onComplete`를 보내요. 버려진 4·5는 돌아오지 않아요. 기본 세 번과 Serial·Parallel·ZGC·`-Xint`, JDK 21에서도 같았어요.

> [!success] ➡️ 다음 노트
> [[26-06_JVM_언어들|26-06 JVM 언어들]] — Kotlin·Scala·Groovy·Clojure가 같은 클래스 파일과 JVM을 어떻게 쓰는지, 작은 언어 하나를 직접 만들어 인터프리터와 바이트코드 생성(ClassFile API + 숨은 클래스)으로 돌려 보며 비교해요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(Reactive Streams 네 인터페이스와 규칙, 조립과 구독, 이벤트 루프, 콜백과 가상 스레드가 같은 처리량을 내는 이유) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/26-05/` (`ReactiveLab.java` — ① `SubmissionPublisher`의 `submit`·`offer`, 무제한 큐, 가상 스레드 + 블로킹 큐로 배압 비교, ② 논블로킹 타이머로 만든 가짜 서비스를 `CompletableFuture`로 조합 vs 가상 스레드(순서대로·동시에) vs 플랫폼 풀 200, ③ 예외의 스택 트레이스 비교 / 퀴즈 확인 `quiz/Quiz.java`). **진짜 Reactor·WebFlux**는 `real/`에 있어요(`WebfluxLab.java` ④~⑦, 메이븐 필요).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/26-05
> java -Dstdout.encoding=UTF-8 ReactiveLab.java
> java quiz/Quiz.java
> cd real && mvn -q compile exec:exec      # 진짜 Reactor·WebFlux
> ```
> **변형 과제**
> 1. ①의 구독자가 처음에 `request(Long.MAX_VALUE)`를 하게 바꿔 보세요. `submit`과 `offer`의 결과가 어떻게 바뀌나요? "무제한 요청"이 왜 배압을 끄는 것과 같을까요?
> 2. ②의 가상 스레드 동시 호출을 `StructuredTaskScope`(JDK 25 프리뷰, `--enable-preview --source 25`)로 바꾸고, 세 호출 중 하나가 예외를 던지면 나머지가 취소되는지 확인해 보세요(14-17).
> 3. ③의 콜백 사슬에 `.whenComplete((v, e) -> ...)`로 "이 사슬을 만든 요청 ID"를 직접 로그에 남겨 보세요. 리액티브에서 문맥을 들고 다니는 일이 왜 따로 필요한지 느껴 보세요.

#### 진짜 Reactor와 WebFlux로 다시

Spring Boot 4.2.1의 WebFlux(Reactor, Netty 서버)로 본편의 주장을 하나씩 확인했어요.

```text
④ Reactor의 배압 연산자 — 1ms마다 하나씩 쏟아지는 뜨거운 소스 500개, 소비자는 항목마다 5ms
  아무것도 안 함               → 처리 8개, 마지막 값 7, 버림 처리기 0번 | OverflowException: Could not emit tick 8 due to lack of requests (interval doesn't support small downstream requests that replenish slower than the ticks)
  onBackpressureDrop()        → 처리 104개, 마지막 값 498, 버림 처리기 396번 | 정상 종료
  onBackpressureLatest()      → 처리 105개, 마지막 값 499, 버림 처리기 0번 | 정상 종료
  onBackpressureBuffer(50)    → 처리 63개, 마지막 값 62, 버림 처리기 0번 | OverflowException: The receiver is overrun by more signals than expected (bounded queue...)
  차가운 소스 + limitRate(10) → 위로 올라간 request(n) [10, 8, 8, 8, 8] … 모두 13번
```

- **시계는 기다려 주지 않아요.** 1ms마다 값을 내는 뜨거운 소스에 느린 소비자를 붙이고 아무 정책도 안 고르면, 9번째 값에서 **오류로 끝나요**. 정책을 고르지 않는 것도 선택이고, 그 결과가 `OverflowException`이에요.
- **버리기와 최신만의 차이는 마지막 값이에요.** 둘 다 약 100개를 처리했지만 `Latest`는 늘 마지막 값 499로 끝나요. `Drop`은 498처럼 조금 모자랄 수 있어요. 화면에 현재 시세를 보여 줄 때 이 차이가 중요해요.
- **버퍼는 시간을 벌 뿐이에요.** 50칸을 주자 63개까지 버티다 결국 넘쳤어요. 계속 느린 소비자는 버퍼로 고칠 수 없어요.
- **`limitRate(10)`은 나눠서 달라고 해요.** 처음에 10개, 그다음부터 75%인 8개씩 미리 요청했어요. 소스가 기다릴 줄 아는 차가운 소스일 때만 통하는 방법이에요.

```text
⑤ 조립과 구독, 스택 트레이스, Context
  구독 전 실행 0번, 두 번 구독 뒤 실행 2번 | cache()를 붙이면 1번
  그냥 실패         → 우리 메서드 [lambda$reserveStock$0]
  checkpoint("재고") → *__checkpoint ⇢ 재고 확인
  Context 읽기      → 요청 A-17 / boundedElastic
  ThreadLocal 읽기  → 요청 null
```

- **조립은 실행이 아니에요.** 만들기만 하면 0번, 두 번 구독하면 2번 실행돼요. 결과를 나눠 쓰려면 `cache()`를 붙여요.
- **스택에는 람다만, `checkpoint`는 이름을 남겨요.** 람다가 들어 있던 메서드 이름은 보이지만 **누가 불렀는지**는 없어요. `checkpoint("재고 확인")`을 달자 예외에 그 이름이 붙었어요.
- **`ThreadLocal`은 끊기고 `Context`는 따라가요.** 스레드가 바뀌자 `ThreadLocal`은 `null`, `Context`는 `A-17`이었어요.

```text
⑥ 본문의 WebFlux 컨트롤러 — 세 서비스 각 30ms, CPU 4개
  /checkout/1        → 200 {"id":"1","total":1100}
  /checkout/sold-out → 200 {"id":"sold-out","total":-1}  ← onErrorResume
  /checkout/slow     → 500  ← timeout(1초)은 났지만, onErrorResume은 StockException만 받아서 500
  동시에 300번       → {200=300} 응답 52~206ms(가운데 143ms) | 요청을 받은 스레드 [reactor-http-epoll-1, reactor-http-epoll-2, reactor-http-epoll-3, reactor-http-epoll-4]
```

- **세 호출이 동시에 나가요.** 각각 30ms인데 요청 300개가 이벤트 루프 스레드 4개로 약 0.2초에 끝났어요.
- **오류 처리는 적은 것만 해요.** 품절은 `onErrorResume`이 받아 200으로 바꿨지만, 시간 초과는 다른 예외라 그대로 500이 됐어요. `timeout`을 달았다면 `TimeoutException`도 어떻게 답할지 정해 두세요.

```text
⑦ 이벤트 루프를 막으면 — 100ms 블로킹 요청 100개가 도는 동안 상관없는 /ping
  /blocking 100개 → {200=100} 응답 105~3184ms(가운데 1338ms) | 그동안 /ping 20개 → {200=20} 응답 2421~3043ms(가운데 2428ms) | 블로킹이 돈 스레드 [reactor-http-epoll-N]
  /isolated 100개 → {200=100} 응답 108~314ms(가운데 211ms) | 그동안 /ping 20개 → {200=20} 응답 4~12ms(가운데 8ms) | 블로킹이 돈 스레드 [boundedElastic-N]
```

- **범인은 막힌 이벤트 루프예요.** `/blocking`은 100ms짜리 일을 이벤트 루프 4개에서 차례로 해서 3초가 넘게 걸렸고, 아무 잘못 없는 `/ping`까지 2.4초 넘게 기다렸어요. `subscribeOn(Schedulers.boundedElastic())` 한 줄로 격리하자 `/ping`은 4~12ms로 돌아왔어요.

### 🔬 내부 동작

#### Reactive Streams의 네 인터페이스와 규칙

`Publisher`(구독을 받음), `Subscriber`(`onSubscribe`·`onNext`·`onError`·`onComplete`), `Subscription`(`request(n)`·`cancel()`), `Processor`(둘 다)가 전부예요. JDK의 `Flow`는 이 네 개를 중첩 인터페이스로 그대로 옮겼어요. 중요한 건 인터페이스보다 **규칙**이에요. `onNext`는 요청한 개수를 넘지 않고, 신호는 순서대로(동시에 겹치지 않게) 오고, `onError`나 `onComplete` 뒤에는 아무 신호도 없고, `request`는 `onNext` 안에서 불러도 재귀가 무한히 깊어지지 않게 처리해야 해요. 직접 `Publisher`를 구현하면 이 규칙을 지키기가 생각보다 어려워서, 실무에서는 Reactor·RxJava·`SubmissionPublisher` 같은 검증된 구현을 써요(규칙 검증용 TCK도 있어요).

#### 조립과 구독

Reactor에서 `Flux.range(1, 10).map(...).filter(...)`는 **아무 일도 하지 않아요**. 연산자 객체를 이어 붙인 설계도(조립)일 뿐이고, 누군가 `subscribe()`해야 그때 위로 `request(n)`이 올라가고 아래로 데이터가 흘러요(차가운 발행자). 그래서 같은 `Mono`를 두 번 구독하면 HTTP 호출도 두 번 일어나요. 반대로 시세 피드처럼 구독과 상관없이 흐르는 뜨거운 발행자도 있어요. 이 "구독해야 시작" 성질이 스트림 API(10장)의 지연 평가와 닮았지만, 리액티브는 시간과 비동기가 더해져요.

#### 이벤트 루프

Netty의 이벤트 루프는 `Selector` 하나로 수많은 연결의 읽기·쓰기 준비를 지켜보다가, 준비된 연결의 처리기를 **같은 스레드에서** 차례로 실행해요(22-06). 처리기가 빨리 돌려주기만 하면 스레드 몇 개로 수만 연결을 감당하지만, 하나가 오래 붙잡으면 루프 전체가 멈춰요(🔮). WebFlux는 HTTP 요청을 이 루프에서 받아 `Mono`·`Flux` 사슬을 구독하고, DB·외부 호출도 논블로킹 클라이언트로 하면 결과가 도착할 때 다시 루프에서 이어 실행해요.

#### 콜백과 가상 스레드가 같은 처리량을 내는 이유

둘 다 결국 "기다리는 동안 OS 스레드를 쓰지 않는다"는 같은 일을 해요. 콜백 방식은 **프로그래머가** 기다림 뒤에 할 일을 콜백 객체로 떼어 힙에 두고, 가상 스레드는 **JVM이** 기다림 지점의 스택 프레임을 continuation으로 떼어 힙에 둬요(26-04 🔬). 힙에 남는 것의 모양만 다르고, 스레드를 놓아주는 원리는 같아요. 그래서 처리량은 비슷하고(②), 차이는 코드 모양과 스택 트레이스(③)에서 나요.

### 🕰️ 버전별 변화

| 시기 | 변화 |
|---|---|
| 2013~2014 | RxJava(넷플릭스), Reactive Manifesto, 리액티브 라이브러리 확산 |
| 2015 | Reactive Streams 1.0 규약(배압이 있는 비동기 스트림의 공통 인터페이스) |
| JDK 8 (2014) | `CompletableFuture` — JDK 표준 비동기 조합 |
| JDK 9 (2017) | `java.util.concurrent.Flow`·`SubmissionPublisher`(JEP 266) |
| 2017 | Spring Framework 5: WebFlux, Project Reactor 3 기반 |
| 2019~ | R2DBC(리액티브 관계형 DB 드라이버) 규약 |
| JDK 21 (2023) | 가상 스레드 정식 — "많은 동시 요청 = 리액티브" 공식이 흔들림 |
| JDK 24 · 25 (2025) | `synchronized` 고정 해결(JEP 491), `ScopedValue` 정식(JEP 506), 구조적 동시성 프리뷰 계속 |
| 2025-11 | Reactor 2025.0(reactor-core 3.8), Spring Framework 7.0에서도 WebFlux 지원 |

### 🔁 다른 언어로 치면

- **JavaScript(Node.js)**: 언어 전체가 이벤트 루프 하나 위에 있어서 처음부터 논블로킹이에요. `Promise`·`async/await`가 `CompletableFuture`와 같은 자리이고, RxJS가 Reactor와 같은 자리예요. 이벤트 루프를 막으면 안 된다는 규칙도 같아요.
- **Kotlin**: 코루틴의 `suspend` 함수는 "블로킹처럼 보이는 논블로킹"이라 가상 스레드와 리액티브 사이에 있어요. `Flow`(Kotlin의 것)는 배압을 일시 중단으로 표현해요. Spring은 코루틴과 WebFlux를 함께 지원해요.
- **C#/.NET**: `async/await`와 `IAsyncEnumerable`이 기본이고, Rx.NET이 리액티브 확장의 원조 격이에요. 함수에 `async`가 번지는 "색깔" 문제는 자바 리액티브의 `Mono` 전파와 비슷해요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "가상 스레드가 나왔으니 리액티브는 끝났다"
> **사실**: 많은 동시 요청을 적은 스레드로 처리하는 이유로는 가상 스레드가 더 단순해졌지만, 끝없는 스트림, 네트워크 너머의 배압, 시간·재시도·병합이 얽힌 비동기 조합은 리액티브가 여전히 강해요. Spring 7도 WebFlux를 지원해요.

> [!bug] 🙅 흔한 오해: "리액티브가 블로킹보다 항상 빠르다"
> **사실**: 실측처럼 처리량은 같은 원리(스레드를 놓아줌)로 비슷하고, 요청 하나의 지연은 연산자 오버헤드 때문에 리액티브가 약간 더 클 수도 있어요. 리액티브의 이득은 "적은 자원으로 많은 동시성"과 "배압"이지, 개별 요청의 속도가 아니에요.

> [!bug] 🙅 흔한 오해: "`subscribe()`를 안 해도 `Mono`를 만들면 실행된다"
> **사실**: 리액티브 사슬은 구독해야 시작해요. WebFlux 컨트롤러가 `Mono`를 반환하면 프레임워크가 구독해 주지만, 서비스 안에서 `repository.save(x)`의 `Mono`를 반환하지도 구독하지도 않고 버리면 **저장이 일어나지 않아요**.

### 🏭 20년차 실무 노트

- **신규는 MVC + 가상 스레드부터.** 요청-응답 위주의 신규 서비스는 JDK 25 + Spring MVC + 가상 스레드로 시작하고, 스트리밍이 필요한 엔드포인트만 따로 리액티브로 둬요. 팀 전원이 리액티브에 익숙하지 않다면 특히요.
- **WebFlux 운영의 세 가지.** ① BlockHound를 테스트에 넣어 이벤트 루프 블로킹을 빌드에서 잡기, ② `checkpoint("이름")`을 사슬의 경계마다 달아 장애 때 위치 찾기, ③ 요청 ID·사용자 같은 문맥은 Reactor `Context`와 문맥 전파 설정으로 로그에 이어 붙이기.
- **배압 정책은 업무 결정이에요.** "넘치면 버릴까, 기다릴까, 최신만 둘까"는 기술이 아니라 업무 질문이에요(시세는 최신만, 결제는 하나도 버리면 안 됨). 정책을 코드 주석과 운영 문서에 남겨 두고, 버린 개수는 메트릭으로 내보내요.

> [!danger] 🔥 실무 사고 — 알림 서버가 매일 밤 OOM으로 죽었어요
> **증상**: 메시지 브로커에서 이벤트를 읽어 푸시 알림을 보내는 서버가, 야간 대량 발송 때마다 힙이 가득 차 `OutOfMemoryError`로 재시작했어요. 낮에는 멀쩡했어요.
> **원인**: 소비 코드가 브로커에서 받은 이벤트를 `Flux`로 만들고, 바로 `publishOn` + 무제한 버퍼(`onBackpressureBuffer()` 크기 지정 없음)를 거쳐 외부 푸시 API로 보내고 있었어요. 푸시 API가 초당 처리 한도에 걸려 느려지자, 위쪽은 계속 받고 아래쪽은 못 내보내 버퍼가 끝없이 커졌어요(①의 "배압 없음"과 같은 모양). 배압 연산자를 썼지만 **크기를 정하지 않아** 실제로는 배압이 없었던 거예요.
> **해결**: 버퍼 크기를 정하고(`onBackpressureBuffer(10_000, 넘치면 실패 처리)`), `limitRate`로 브로커 쪽 요청량을 푸시 API 처리량에 맞췄어요. 푸시 API 호출에는 동시 실행 수 제한(`flatMap(…, 동시성 32)`)을 걸었어요. 넘친 이벤트는 재시도 큐로 보내고 그 개수를 대시보드에 올렸어요.
> **교훈**: 배압은 "연산자를 쓴다"가 아니라 **"어딘가에 크기 제한이 있다"예요**. 무제한 버퍼는 배압이 아니라 OOM 예약이에요. 리액티브든 가상 스레드든, 생산자와 소비자 사이에 정해진 크기와 넘칠 때의 정책을 두세요.

### 🎤 면접 포인트

> [!question]- Q. 리액티브 프로그래밍과 가상 스레드를 비교하고, 어떤 상황에서 무엇을 고를지 설명해 주세요.
> **답변 뼈대**: 둘 다 기다리는 동안 OS 스레드를 쓰지 않아 적은 스레드로 많은 동시 요청을 처리한다는 점은 같습니다. 리액티브는 논블로킹 I/O 위에서 콜백과 연산자 사슬로 코드를 쓰고, 구독자가 `request(n)`으로 받을 만큼만 요청하는 배압을 규약으로 갖고 있어 스트리밍과 네트워크 너머의 흐름 제어, 시간 제한·재시도·병합 같은 비동기 조합에 강합니다. 대신 코드 모양이 달라지고, 모든 라이브러리가 논블로킹이어야 하며, 예외의 스택 트레이스에 호출 경로가 남지 않아 디버깅과 문맥 전파가 어렵고, 이벤트 루프에서 블로킹하면 전체가 멈춥니다. 가상 스레드는 블로킹 코드를 그대로 쓰면서 JVM이 기다림 지점에서 스택을 떼어 두기 때문에 기존 JDBC 같은 라이브러리와 스택 트레이스, 디버거를 그대로 쓸 수 있습니다. 다만 배압과 동시성 제한은 크기가 정해진 큐나 세마포어로 직접 챙겨야 합니다. 그래서 일반적인 요청-응답 서비스는 MVC와 가상 스레드를, 끝없는 스트림이나 엔드투엔드 배압이 필요한 곳은 WebFlux와 Reactor를 고릅니다.
> **꼬리 질문** → "배압이 무엇이고 왜 필요한가요?" → 생산자가 소비자보다 빠를 때 그 차이가 버퍼에 쌓여 메모리를 고갈시키지 않도록, 소비자가 감당할 만큼만 받도록 흐름을 조절하는 것입니다. 넘칠 때 기다릴지, 버릴지, 최신 값만 둘지는 업무에 따라 정하고, 무제한 버퍼는 배압이 아닙니다.

### 🔗 근거

- 실행 확인(JDK 25.0.5.1, Spring Boot 4.2.1 WebFlux, CPU 4개): `real/`의 `web/WebfluxLab.java`(④~⑦, 세 번 실행. 처리 개수는 몇 개, 시간은 실행마다 달랐고 순서와 결론은 같음)
- 실행 확인(JDK 25.0.4.1): `ReactiveLab.java`(① `submit` 생산자 1127\~1143ms·1000개 처리, `offer` 17\~18개 처리·982\~983개 버림, 무제한 큐 999개 쌓임, 가상 스레드 + 블로킹 큐 쌓인 최대 16; ② 콜백 조합 49\~66ms, 가상 스레드 순서대로 105\~120ms·동시 63\~67ms, 플랫폼 풀 200 504\~536ms·OS 스레드 211개; ③ 스택 트레이스 비교; 세 번 실행), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint`, JDK 21에서도 동일)
- Reactive Streams 1.0 명세(reactive-streams.org), JEP 266(`Flow`), JEP 444·491·505·506, `java.util.concurrent.SubmissionPublisher` API 문서
- 2026-10-30 확인: [Reactor 릴리스](https://github.com/reactor/reactor/releases), [Reactor 2025.0 소식](https://www.infoq.com/news/2025/11/java-news-roundup-nov03-2025), [Spring Framework 7 — WebFlux 문서](https://docs.spring.io/spring-framework/reference/web-reactive.html), [Spring 7·Boot 4 소식(MVC·WebFlux API 버전 관리)](https://www.infoq.com/news/2025/11/spring-7-spring-boot-4)
