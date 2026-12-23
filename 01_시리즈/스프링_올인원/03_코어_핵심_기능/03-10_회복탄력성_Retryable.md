---
id: "03-10"
title: "회복탄력성: @Retryable · @ConcurrencyLimit (Spring 7)"
part: "03 코어 핵심 기능 — 컨테이너가 주는 서비스"
track: "코어"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-10-22
versions: "Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/core]
---

# 03-10. 회복탄력성: @Retryable · @ConcurrencyLimit (Spring 7)

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 일시적 실패는 자동으로 재시도하고, 동시 실행 수는 제한하려면?
>
> 이 장을 마치면,
> - 재시도해도 되는 작업과 안 되는 작업을 **멱등성으로 구분할 수 있어요**
> - `@Retryable`의 `maxRetries`·`delay`·`multiplier`·`jitter`·`includes`/`excludes`로 **재시도 정책을 설계할 수 있어요**
> - `RetryTemplate`·`RetryPolicy`로 코드 블록을 재시도하고 **실패 이력을 꺼낼 수 있어요**
> - `@ConcurrencyLimit`으로 가상 스레드 환경에서 외부 자원을 **보호할 수 있어요**
> - `@Retryable`이 프록시 → `RetryTemplate`(또는 Reactor `retryWhen`)으로 바뀌는 과정을 **소스 수준에서 설명할 수 있어요**
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[03-09_비동기와_스케줄링|03-09 작업 실행과 스케줄링]], [[01-08_가상_스레드|01-08 가상 스레드]] (몰라도 읽을 수 있어요) · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-10-22)

> **한 줄 요약**: 일시적 실패는 **간격을 늘려 가며 다시**(`@Retryable`), 몰리는 호출은 **문 앞에서 줄 세우기**(`@ConcurrencyLimit`). 스프링 7은 이 둘을 코어에 넣었어요. 단, 재시도는 **여러 번 해도 결과가 같은(멱등) 작업**에만 써야 해요.

🗺 **지금 어디쯤?** `스프링 코어` › `03 코어 핵심 기능` › **회복탄력성** — 앞 장에서 일을 다른 스레드·정해진 시간에 실행하는 법을 봤어요. 이 장에서는 그 실행이 **실패하거나 몰릴 때** 버티는 법을 보고, 다음 장에서는 같은 결과를 다시 계산하지 않는 **캐시**로 넘어가요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **회복탄력성(resilience)** | 일부가 실패해도 전체가 버티고 스스로 회복하는 성질 |
| **일시적 실패(transient failure)** | 잠깐 뒤 **다시 하면(재시도, retry)** 성공할 실패. 연결 끊김, 타임아웃, `503` |
| **백오프(backoff)** | 재시도 전 기다리는 시간. **지수 백오프**는 200ms → 400ms → 800ms처럼 매번 곱해서 늘려요 |
| **지터(jitter)** | 기다리는 시간에 섞는 **무작위 오차**. 동시에 실패한 요청들이 동시에 재시도하지 않게 흩어 줘요 |
| **멱등성(idempotency)** | 같은 요청을 여러 번 해도 결과가 **한 번 한 것과 같은** 성질. 조회는 멱등, "3,500원 결제"는 보통 아니에요 |
| **동시성 제한(concurrency limit)** | 어떤 메서드를 **동시에** 실행할 수 있는 스레드 수의 상한 |
| **서킷 브레이커(circuit breaker)** | 실패가 계속되면 호출 자체를 잠시 끊는 장치 ([[20-07_서킷_브레이커\|20-07]]) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**의 결제는 외부 결제 대행사(PG) API를 불러요. 하루 수백 건 중 몇 건은 PG 쪽 일시 오류(`503`, 연결 끊김)로 실패하고, 손님이 다시 누르면 성공해요. 그래서 개발자가 재시도를 직접 짰어요.

```java
public PaymentResult pay(Order order) {
    for (int i = 0; i < 3; i++) {
        try {
            return pgClient.pay(order);                // ① 모든 예외를 재시도
        } catch (Exception e) {
            sleep(1_000);                              // ② 고정 1초
        }
    }
    throw new IllegalStateException("결제 실패");      // ③ 원래 예외는 사라짐
}
```

① "카드 한도 초과"처럼 다시 해도 소용없는 실패까지 재시도해요.
② PG가 잠깐 멈춘 순간 실패한 손님 500명이 **정확히 1초 뒤 한꺼번에** 다시 몰려, 회복 중인 PG를 또 쓰러뜨려요.
③ 원래 예외가 사라지고, 같은 코드가 메서드마다 복사돼요.

게다가 **가상 스레드**를 켰더니([[01-08_가상_스레드|01-08]]) 톰캣 스레드 풀이 막아 주던 상한이 사라져, 점심시간에 PG로 동시 호출 수천 건이 쏟아졌어요.

**해결 아이디어**: "어떤 예외를, 몇 번, 어떤 간격으로" 재시도할지는 **선언**하고, 반복 로직은 프레임워크가 맡자. 그리고 약한 자원 앞에는 **동시 실행 상한**을 걸자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 카드 단말기에 "통신 오류"가 뜨면 직원은 잠깐 기다렸다 **다시 긁어요**(재시도). 하지만 "한도 초과"면 다시 긁지 않아요(제외할 예외). 다시 긁을 때마다 조금 더 기다리고(지수 백오프), 직원마다 다시 긁는 시각을 살짝 다르게 해요(지터). 이 규칙은 **매장 규칙 담당자**(AOP 프록시)가 대신 챙겨서, 직원(빈)의 업무 코드엔 재시도 코드가 없어요.
>
> 낡은 재고 단말기는 동시에 10명만 조회할 수 있어요. 그래서 그 앞에 **번호표 10장**(`@ConcurrencyLimit(10)`)을 둬요. 11번째 손님은 표가 반납될 때까지 기다리거나(BLOCK), "지금은 안 돼요"라는 답을 받아요(REJECT).
>
> **비유와 실제가 다른 점**: 진짜 직원은 "결제는 됐는데 영수증만 안 나온" 상황을 알아채지만, 스프링 재시도는 **예외만 보고** 다시 호출해요. 그래서 멱등하지 않은 작업을 재시도하면 이중 결제가 생겨요(4.3). 그리고 번호표는 손님이 아니라 **메서드 호출**마다, 빈(프록시) 단위로 세요.

---

## 4. 🟢 핵심 개념과 동작 원리

```mermaid
sequenceDiagram
    participant O as OrderService
    participant P as 프록시 (재시도 담당)
    participant C as PaymentClient
    participant G as 결제 대행사(PG)
    O->>P: 1 pay(order)
    P->>C: 2 첫 시도
    C->>G: 결제 요청
    G-->>C: 503
    C-->>P: 예외
    Note over P: 3 재시도 대상인가? → 200ms 대기
    P->>C: 4 재시도 1 (다음 대기 400ms)
    C->>G: 결제 요청
    G-->>C: 200 OK
    P-->>O: 5 결과 반환 (실패했다면 마지막 원래 예외)
```

1. **호출은 프록시가 받아요** — `@Retryable`이 붙은 빈은 컨테이너가 프록시로 감싸 두므로, `OrderService`가 부르는 건 프록시예요.
2. **첫 시도** — 프록시가 진짜 메서드를 실행해요.
3. **판단과 대기** — 예외가 나면 `includes`/`excludes`/`predicate`로 재시도 대상인지 보고, 백오프만큼 기다려요.
4. **재시도** — 같은 인자로 다시 실행해요. 대기 시간은 `multiplier`만큼 늘어나요.
5. **결과** — 성공하면 결과를, 끝내 실패하면 **마지막 원래 예외**(예: `HttpServerErrorException`)를 호출자에게 던져요.

### 4.1 `@Retryable` 속성과 기본값

| 속성 | 기본값 | 뜻 |
|---|---|---|
| `value` / `includes` | `{}` (모든 예외) | 재시도할 예외 타입. 원인(cause) 사슬까지 검사 |
| `excludes` | `{}` | 재시도하지 않을 예외 타입 |
| `predicate` | 모두 참 | `MethodRetryPredicate` 구현 클래스. 메서드마다 하나 생성(빈 주입 가능) |
| `maxRetries` | **3** | **재시도** 횟수. 총 시도 = 1 + `maxRetries` → 기본 **4번** |
| `delay` | **1000** | 첫 재시도 전 대기(ms) |
| `multiplier` | 1.0 | 대기 시간 배수. 1.0이면 고정 간격 |
| `maxDelay` | 무제한 | 대기 시간 상한 |
| `jitter` | 0 | 대기 시간에 섞는 무작위 폭 |
| `timeout` (7.0.2+) | 0 (없음) | 첫 시도부터 모든 재시도·대기까지의 **총 시간** 상한 |
| `timeUnit` | `MILLISECONDS` | 위 숫자 속성의 단위 |

숫자 속성에는 `…String` 짝(`delayString` 등)이 있어 `${}` 설정값·SpEL·`200ms` 같은 기간 문자열을 받아요(5.2).

### 4.2 대기 시간은 이렇게 늘어나요

`@Retryable(maxRetries = 4, delay = 200, multiplier = 2, maxDelay = 1000, jitter = 50)`이고 계속 실패한다면, 내부의 `ExponentialBackOff` 계산은 이래요.

| 재시도 | 기본 간격 | 지터 적용 범위 | 비고 |
|---|---|---|---|
| 1 | 200ms | 200 ~ 250ms | 지터는 기본 `delay` **아래로는 안 내려가요** |
| 2 | 400ms | 300 ~ 500ms | 지터 폭도 `multiplier`만큼 커져요(50 → 100) |
| 3 | 800ms | 600 ~ 1000ms | 위쪽은 `maxDelay`에서 잘려요 |
| 4 | 1000ms | 750 ~ 1000ms | 간격이 `maxDelay`에 닿았어요 |

총 시도는 5번이에요. 지터 덕분에 동시에 실패한 요청들이 **서로 다른 시각에** 재시도해 PG에 한꺼번에 몰리지 않아요.

### 4.3 재시도의 전제 — 멱등성

재시도는 "실패했다"는 신호만 보고 다시 호출해요. 그런데 **타임아웃은 '실패'가 아니라 '모름'이에요**. 상대 서버는 처리를 끝냈는데 응답만 늦었을 수도 있어요. 스프링 없이 직접 확인해 볼게요.

```java
import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

public class RetryAndIdempotency {
    static class FakePg {                        // 결제 서버 흉내: 처음 두 번은 '처리는 했는데 응답 타임아웃'
        int calls, charged;
        final Set<String> keys = new HashSet<>();

        String pay(int amount, String key) {
            calls++;
            if (key != null && !keys.add(key)) return "이미 처리된 결제";      // ① 같은 키는 한 번만 처리
            charged += amount;                                               // 돈은 빠져나감
            if (calls <= 2) throw new IllegalStateException("응답 타임아웃");  // ② 응답만 유실
            return "결제 성공";
        }
    }

    // @Retryable(maxRetries = 3, delay = 100, multiplier = 2)와 같은 규칙
    static <T> T retry(Supplier<T> action, int maxRetries, long delay) throws InterruptedException {
        for (int attempt = 0; ; attempt++, delay *= 2) {
            try {
                return action.get();
            } catch (RuntimeException ex) {
                if (attempt == maxRetries) throw ex;                          // ③ 1 + maxRetries번 시도 후 포기
                System.out.printf("  %d번째 실패(%s) → %dms 후 재시도%n", attempt + 1, ex.getMessage(), delay);
                Thread.sleep(delay);                                          // ④ 100 → 200 → 400
            }
        }
    }

    public static void main(String[] args) throws InterruptedException {
        FakePg a = new FakePg();
        System.out.println("[키 없음] " + retry(() -> a.pay(3_500, null), 3, 100) + ", 청구 " + a.charged + "원");
        FakePg b = new FakePg();
        System.out.println("[키 있음] " + retry(() -> b.pay(3_500, "order-1001"), 3, 100) + ", 청구 " + b.charged + "원"); // ⑤
    }
}
// 출력 (java RetryAndIdempotency.java, JDK 21에서 실행):
//   1번째 실패(응답 타임아웃) → 100ms 후 재시도
//   2번째 실패(응답 타임아웃) → 200ms 후 재시도
// [키 없음] 결제 성공, 청구 10500원
//   1번째 실패(응답 타임아웃) → 100ms 후 재시도
// [키 있음] 이미 처리된 결제, 청구 3500원
```

① 서버가 **멱등성 키**(같은 주문이면 같은 값)를 기억해 두 번째부터는 처리하지 않아요.
② 결제는 됐는데 응답만 사라진 상황이에요. 클라이언트는 실패로 알아요.
③④ 스프링의 `maxRetries`·`multiplier = 2`와 같은 규칙이에요.
⑤ 키가 없으면 태인 님은 아메리카노 한 잔에 **10,500원**을 냈어요. 키가 있으면 3,500원이에요.

**재시도해도 되는 것**: 조회(GET), 같은 값으로 덮어쓰기(PUT), 멱등성 키를 받는 결제 API, "이미 있으면 무시"하는 저장. **조심할 것**: 키 없는 결제·포인트 적립·메일 발송, `stock = stock - 1` 같은 증감. HTTP 메서드의 멱등성은 [[01-09_HTTP_핵심|01-09]], 멱등성 키 설계는 [[19-08_API_신뢰성_설계|19-08]]에서 다뤄요.

### 4.4 `@ConcurrencyLimit` — 문 앞의 번호표

`@ConcurrencyLimit(10)`은 그 메서드를 **동시에 10개까지만** 실행하게 해요. 가상 스레드는 풀이 없어서 이런 상한이 자연스럽게 생기지 않아요(왜 그런지는 [[01-08_가상_스레드|01-08]]).

| 항목 | 동작 |
|---|---|
| 한도에 닿으면 | 기본 `BLOCK`: 자리가 날 때까지 **대기**. `policy = REJECT`(7.0.3+): 즉시 `InvocationRejectedException` |
| 메서드에 붙이면 | 그 메서드만의 카운터 |
| 클래스에 붙이면 | 그 클래스의 메서드들이 **카운터 하나를 공유** |
| 세는 단위 | 빈(프록시) 인스턴스별. 같은 클래스의 빈이 둘이면 카운터도 둘 |
| `limit` 값 | `1`: 사실상 잠금, `-1`: 무제한, `0`: 모두 거절. **생략하면 첫 호출에 `IllegalStateException`** |

`InvocationRejectedException`은 자바 표준 `RejectedExecutionException`을 상속해요.

---

## 5. 🟡 코드로 보기

> 아래 예제는 같은 패키지 안에 있다고 가정하고 `package`·`import`는 생략했어요. `@Retryable`은 **`org.springframework.resilience.annotation.Retryable`이에요**(이름이 같은 다른 타입에 주의 — 7장 함정 3).

### 5.1 최소 예제 — 켜고, 붙이기

```java
@Configuration
@EnableResilientMethods                                     // ① @Retryable·@ConcurrencyLimit 처리기 등록
public class ResilienceConfig {
}

@Component
public class PaymentClient {
    private final RestClient pgRestClient;

    public PaymentClient(RestClient pgRestClient) {
        this.pgRestClient = pgRestClient;
    }

    @Retryable(includes = {ResourceAccessException.class, HttpServerErrorException.class},  // ②
               maxRetries = 3, delay = 200, multiplier = 2, maxDelay = 1_000, jitter = 50)
    public PaymentResult pay(String orderId, int amount) {
        return pgRestClient.post().uri("/payments")
                .header("Idempotency-Key", orderId)          // ③ 같은 주문 = 같은 키
                .body(new PaymentRequest(orderId, amount))
                .retrieve()
                .body(PaymentResult.class);
    }
}

record PaymentRequest(String orderId, int amount) {}
record PaymentResult(String paymentId, String status) {}
```

① Spring Boot도 자동으로 켜 주지 않아요. 없으면 `@Retryable`은 **아무 일도 안 해요**.
② 연결 실패·타임아웃(`ResourceAccessException`)과 5xx(`HttpServerErrorException`)만 재시도해요. 4xx(`HttpClientErrorException`, 예: 카드 한도 초과)는 몇 번 해도 같으니 재시도하지 않아요.
③ 재시도의 안전장치예요. PG가 멱등성 키를 지원할 때만 결제 재시도를 켜세요. 헤더 이름은 PG 문서를 따라요.

### 5.2 실무 — 설정값으로 조절하고, 실패를 기록하기

```java
@Component
public class PaymentClient {
    // ...생성자 동일

    @ConcurrencyLimit(limitString = "${cafe.pg.max-concurrency:20}")        // ① PG 동시 호출 20건
    @Retryable(includes = {ResourceAccessException.class, HttpServerErrorException.class},
               maxRetriesString = "${cafe.pg.retry.max-retries:3}",
               delayString = "${cafe.pg.retry.delay:200ms}",                    // ② 기간 문자열
               multiplier = 2, jitter = 50,
               timeoutString = "${cafe.pg.retry.timeout:3s}")                  // ③ 총 3초 안에서만
    public PaymentResult pay(String orderId, int amount) { /* 5.1과 동일 */ }
}

@Component
public class RetryMonitor {
    private static final Logger log = LoggerFactory.getLogger(RetryMonitor.class);

    @EventListener
    public void onRetry(MethodRetryEvent event) {                            // ④ 실패마다 이벤트
        log.warn("재시도 {}: {} ({})",
                event.isRetryAborted() ? "포기" : "예정",
                event.getMethod().getName(), event.getFailure().toString());
    }
}
```

① 동시에 20건까지만 PG를 부르고 21번째부터는 기다려요. 빨리 실패시키려면 `policy = ConcurrencyLimit.ThrottlePolicy.REJECT`.
② `200ms`, `PT0.2S` 같은 기간 문자열이라 운영 중 설정으로 조절해요.
③ 첫 시도부터 잰 **총 시간**이에요. 다음 대기를 더하면 넘을 것 같으면 **미리 포기**해요.
④ 호출자는 마지막 예외만 보지만 `MethodRetryEvent`는 실패마다 발행돼요(7.0.3+). `isRetryAborted()`가 `true`면 마지막 실패예요([[03-03_애플리케이션_이벤트|03-03]]).

### 5.3 프로그래밍 방식 — `RetryTemplate`

애노테이션을 붙일 수 없는 곳(남의 라이브러리 호출, 메서드의 일부 구간, 같은 클래스 안 호출)에서는 `RetryTemplate`을 직접 써요. 가벼워서 필요할 때 만들어도 돼요.

```java
@Service
public class StockSyncService {
    private final LegacyStockApi legacyStockApi;
    private final RetryTemplate retryTemplate = new RetryTemplate(
            RetryPolicy.builder()
                    .includes(IOException.class)                        // ① 원인 사슬까지 검사
                    .maxRetries(4)
                    .delay(Duration.ofMillis(100))
                    .multiplier(2)
                    .maxDelay(Duration.ofSeconds(1))
                    .build());

    public StockSyncService(LegacyStockApi legacyStockApi) {
        this.legacyStockApi = legacyStockApi;
    }

    public int currentStock(String menuName) {
        return retryTemplate.invoke(() -> legacyStockApi.fetch(menuName));   // ② 실패 시 원래 예외
    }

    public int currentStockWithHistory(String menuName) {
        try {
            return retryTemplate.execute(() -> legacyStockApi.fetch(menuName)); // ③
        } catch (RetryException ex) {
            System.out.println("재시도 " + ex.getRetryCount() + "회 후 실패: " + ex.getExceptions());
            return -1;
        }
    }
}
```

① `fetch()`는 통신 오류를 `UncheckedIOException`으로 던진다고 가정했어요. `includes`는 원인 사슬까지 보므로 그 안의 `IOException`이 걸려요. `RetryPolicy.withMaxRetries(4)` 같은 단축 메서드도 있어요.
② `invoke(Supplier)`(7.0.3+)는 끝내 실패하면 마지막 **원래** 런타임 예외를 던져요.
③ `execute(Retryable)`은 체크 예외 `RetryException`을 던지고, 그 안에 시도별 예외 목록(`getExceptions()`)과 재시도 횟수가 있어요. `Retryable`은 `execute() throws Throwable` 하나짜리 함수형 인터페이스라 람다로 써요.

### 5.4 리액티브 메서드

```java
@Retryable(includes = WebClientRequestException.class, maxRetries = 2, delay = 200)
public Mono<PaymentResult> payReactive(String orderId, int amount) {
    return pgWebClient.post().uri("/payments")                       // ① 구독할 때 요청이 나가는 '게으른' Mono
            .header("Idempotency-Key", orderId)
            .bodyValue(new PaymentRequest(orderId, amount))
            .retrieve()
            .bodyToMono(PaymentResult.class);
}
```

반환 타입이 `Mono`·`Flux`면 스프링은 메서드를 다시 부르지 않고, 돌려받은 파이프라인에 Reactor `retryWhen(Retry.backoff(...))`을 붙여요. 재시도는 **다시 구독**하는 것이라 ①처럼 구독 때 일하는 `Mono`여야 해요(함정 4, Reactor 쪽은 [[15-06_에러_처리와_재시도|15-06]]).

> [!example] 🧪 직접 해보기
> 1. 4.3의 `RetryAndIdempotency.java`를 `java -Dstdout.encoding=UTF-8 RetryAndIdempotency.java`로 실행해 보세요.
> 2. 키 없는 쪽을 `retry(..., 1, 100)`으로 바꾸면 **예외로 끝나요**. 그래도 `a.charged`는 이미 7000원 — 실패로 보여도 돈은 나갔어요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`maxRetries = 3`이면 총 3번 호출된다"
> **왜 그렇게 생각하기 쉬울까?** Spring Retry의 `maxAttempts`는 첫 호출을 포함한 횟수였어요.
> ✅ **사실**: 스프링 7의 `maxRetries`는 **재시도만** 세요. 자바독: "total attempts = 1 initial attempt + maxRetries attempts". 기본값 3이면 최대 **4번** 호출돼요. Spring Retry에서 옮길 때 숫자를 하나 줄여야 같은 동작이에요.

> [!failure] ❌ 오해 2: "재시도는 많이 할수록 안전하다"
> **왜 그렇게 생각하기 쉬울까?** 한 번 더 하면 성공할 확률이 올라가니까요.
> ✅ **사실**: 재시도는 **부하를 곱해요**. 세 계층이 각각 4번씩 시도하면 PG는 최악에 4 × 4 × 4 = **64번** 호출을 받고, 힘든 서버의 회복을 늦춰요. 재시도는 **외부 호출에 가장 가까운 한 곳**에서만, `timeout`·지터와 함께 거세요.

> [!failure] ❌ 오해 3: "`@Retryable`이 있으면 서킷 브레이커는 필요 없다"
> **왜 그렇게 생각하기 쉬울까?** 둘 다 '장애 대응'이라는 이름으로 묶여서요.
> ✅ **사실**: 재시도는 **잠깐의 실패**를 넘기고, 서킷 브레이커는 **오래가는 장애**에서 호출을 아예 끊어 자원을 지켜요. 스프링 7 코어엔 서킷 브레이커·폴백(`@Recover` 같은 대체 메서드)이 없어요. 그건 Resilience4j(서킷 브레이커·레이트 리미터·벌크헤드·타임 리미터)와 Spring Cloud Circuit Breaker의 몫이에요([[20-07_서킷_브레이커|20-07]]).

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 트랜잭션 안에서 재시도했더니 `UnexpectedRollbackException`
> **증상**: `@Transactional`인 `placeOrder()`가 `@Retryable` + `@Transactional` 메서드를 불러요. 두 번째 시도는 성공했는데 커밋 때 "Transaction rolled back because it has been marked as rollback-only"가 나요.
> **원인**: 안쪽 메서드가 바깥 트랜잭션에 **참여**(기본 `REQUIRED`)했어요. 첫 시도의 예외로 공유 트랜잭션에 **rollback-only 표시**가 남았고, 재시도가 성공해도 지워지지 않아요.
> **해결**: 재시도는 **트랜잭션 바깥**에 두세요. 외부 API 호출은 커넥션을 쥐고 기다리지 않게 트랜잭션 밖으로 빼는 게 원칙이에요. 한 메서드에 둘 다 붙이면 재시도가 바깥에서 돌아 시도마다 새 트랜잭션이 열리지만, 그 메서드가 트랜잭션을 **시작**할 때만 그래요([[08-07_트랜잭션_전파|08-07]]).

> [!warning] ⚠️ 함정 2: 멱등하지 않은 작업을 재시도
> **증상**: PG 장애가 있던 날, 일부 손님이 **두세 번 결제**됐다는 문의가 와요.
> **원인**: 타임아웃은 "실패"가 아니라 "모름"이에요. PG는 처리했는데 응답만 늦었고, 재시도가 결제를 또 만들었어요(4.3 실행 결과).
> **해결**: 멱등성 키를 지원하는 API에만 재시도를 켜요. 아니면 재시도 대신 **결과 조회 후 판단**하거나, "결제 확인 중"으로 두고 나중에 대사(reconciliation)해요.

> [!warning] ⚠️ 함정 3: 재시도가 조용히 안 걸린다
> **증상**: 애노테이션을 붙였는데 첫 실패에서 바로 예외가 나요.
> **원인**: ⓐ `@EnableResilientMethods`가 없거나(Boot도 안 켜요), ⓑ **같은 클래스 안에서** 호출해 프록시를 안 거쳤거나([[04-06_프록시의_한계와_함정|04-06]]), ⓒ 다른 `Retryable`을 import했어요. `org.springframework.core.retry.Retryable`은 `RetryTemplate`용 함수형 인터페이스이고, `org.springframework.retry.annotation.Retryable`은 `@EnableRetry`가 필요한 옛 Spring Retry 애노테이션이에요.
> **해결**: `org.springframework.resilience.annotation.Retryable`인지 확인하고, 호출이 다른 빈을 거치게 하세요.

> [!warning] ⚠️ 함정 4: 리액티브 메서드인데 재시도가 한 번도 안 된다
> **증상**: `Mono`를 반환하는 `@Retryable` 메서드가 첫 실패에서 끝나요.
> **원인**: 재시도는 **돌려받은 `Mono`에** 붙어요. `Mono`를 만들기 **전에** 예외가 나면 감쌀 `Mono`가 없고, `Mono.just(client.payBlocking())`처럼 값을 **미리 계산**한 `Mono`는 다시 구독해도 같은 결과예요.
> **해결**: `Mono.fromCallable(() -> client.payBlocking())`, `Mono.defer(...)`, 또는 원래 게으른 `WebClient` 호출로 일을 구독 시점으로 미루세요.

**베스트 프랙티스**

- **일시적 실패만** — 연결 실패, 타임아웃, `503`, (상대가 허용하면) `429`. 4xx·검증·비즈니스 예외는 `excludes`로 빼요.
- **`timeout` + `jitter`는 기본** — 총 대기가 응답 시간 예산 안에 들어오게 하고, 재시도 시각을 흩어요.
- **한 곳에서만** — 외부 호출 클라이언트 한 겹에만 재시도를 둬요.
- **자원 앞엔 `@ConcurrencyLimit`** — 가상 스레드라면 PG·레거시 시스템 앞에 상한을 두고, 사용자 요청이면 `REJECT`로 빨리 실패시키는 것도 고려해요.
- **실패는 기록** — `MethodRetryEvent`·`RetryListener`로 재시도 횟수를 메트릭으로 남겨 "재시도로 조용히 버티는" 장애를 일찍 알아채요([[16-03_메트릭과_Micrometer|16-03]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

`@EnableResilientMethods` 한 줄과 애노테이션 하나가 어떻게 "다시 시도"가 되는지 **Framework 7.0.9 소스**로 따라가 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — 켜기와 프록시 (펼치기)
> 1. `@EnableResilientMethods`는 `@Import(ResilientMethodsConfiguration.class)`예요. 이 설정이 **`RetryAnnotationBeanPostProcessor`와** **`ConcurrencyLimitBeanPostProcessor`** 두 빈 후처리기를 등록하고, 애노테이션의 `proxyTargetClass`·`order`를 넘겨요.
> 2. 둘 다 `AbstractBeanFactoryAwareAdvisingPostProcessor`를 상속해요(`@Async` 처리기와 같은 가족, [[03-09_비동기와_스케줄링|03-09]]). 생성자는 이래요.
>    ```java
>    setBeforeExistingAdvisors(true);
>    Pointcut cpc = new AnnotationMatchingPointcut(Retryable.class, true);        // 클래스에 붙은 경우
>    Pointcut mpc = new AnnotationMatchingPointcut(null, Retryable.class, true);  // 메서드에 붙은 경우
>    this.advisor = new DefaultPointcutAdvisor(new ComposablePointcut(cpc).union(mpc), this.interceptor);
>    ```
> 3. `setBeforeExistingAdvisors(true)` 때문에, 이미 `@Transactional` 프록시가 된 빈이면 어드바이저 체인 **맨 앞(바깥)에** 끼어요. 그래서 한 메서드에 둘 다 붙이면 재시도가 트랜잭션을 감싸요(함정 1).
> 4. `order` 기본값은 `Ordered.LOWEST_PRECEDENCE - 1`("`@EnableAsync`만 빼고 일반 후처리기들 뒤")이라, `@Async`가 더 바깥에 놓여 재시도는 작업 스레드 안에서 일어나요. 프록시 종류는 7.0 전역 기본값을 따르고, 빈별로는 `@Proxyable`을 권해요([[04-03_스프링_AOP_구조|04-03]]).
>
> 📁 `spring-context/.../resilience/annotation/EnableResilientMethods.java`, `.../ResilientMethodsConfiguration.java`, `.../RetryAnnotationBeanPostProcessor.java`

> [!info]- 🔬 소스 코드로 확인 2 — 호출 한 번의 여정 (펼치기)
> `AbstractRetryInterceptor#invoke()`의 흐름이에요.
> 1. `getRetrySpec()` — 메서드, 없으면 클래스의 `@Retryable`을 `findMergedAnnotation()`으로 찾아 `MethodRetrySpec`으로 만들고 `(메서드, 클래스)` 키로 **캐시**해요. `…String` 속성은 `EmbeddedValueResolver`로 풀고 `DurationFormatterUtils.detectAndParse()`로 읽어요.
> 2. 반환 타입이 `Future` 계열이 **아니고** `ReactiveAdapterRegistry`에 어댑터가 있으면, 메서드를 한 번 실행해 결과 `Publisher`에 `retryWhen(Retry.backoff(maxRetries, delay).jitter(…).multiplier(…).maxBackoff(…).filter(…))`을 붙여요.
> 3. 그 밖(일반 메서드, `CompletableFuture` 포함)은 호출마다 `RetryPolicy.builder()…build()`와 `new RetryTemplate(retryPolicy)`를 만들고, 실패마다 `MethodRetryEvent`를 발행하는 `RetryListener`를 달아요.
> 4. 템플릿에 넘기는 작업은 `pmi.invocableClone().proceed()`예요. `MethodInvocation` 하나로는 남은 체인을 한 번만 진행할 수 있어, 시도마다 **복제본**으로 다시 진행해요(그래야 안쪽 `@Transactional`도 시도마다 적용돼요).
> 5. 끝내 실패하면 `RetryException`을 잡아 마지막 이벤트를 발행하고 **`throw ex.getCause()`** — 호출자는 원래 예외를 받아요.
>
> 📁 `spring-context/.../resilience/retry/AbstractRetryInterceptor.java`, `.../MethodRetrySpec.java`

> [!info]- 🔬 소스 코드로 확인 3 — `RetryTemplate`과 백오프 계산 (펼치기)
> `RetryTemplate#execute()`는 첫 시도가 실패하면 `retryPolicy.getBackOff().start()`로 `BackOffExecution`을 받아 이렇게 돌아요.
> ```java
> while (this.retryPolicy.shouldRetry(lastException) && ...) {
>     long sleepTime = backOffExecution.nextBackOff();
>     if (sleepTime == BackOffExecution.STOP) break;              // maxRetries 소진
>     checkIfTimeoutExceeded(timeout, startTime, sleepTime, ...); // 대기 후 초과할 것 같으면 미리 포기
>     Thread.sleep(sleepTime);
>     // retryable.execute() — 성공하면 return, 실패하면 lastException 갱신 후 continue
> }
> throw new RetryException("Retry policy for operation '%s' exhausted; aborting execution" …);
> ```
> - `RetryPolicy.Builder#build()`는 `backOff`를 직접 주지 않았으면 `ExponentialBackOff`에 `setMaxAttempts(maxRetries)`·`setInitialInterval(delay)`·`setJitter`·`setMultiplier`·`setMaxInterval(maxDelay)`를 채워요(기본 `DEFAULT_MAX_RETRIES = 3`, `DEFAULT_DELAY = 1000`).
> - 지터: `applicableJitter = jitter × (interval / initialInterval)`, 범위 `[max(interval − 지터, initialInterval), min(interval + 지터, maxInterval))` — 4.2 표의 근거예요.
> - `shouldRetry()`는 `ExceptionTypeFilter#match(throwable, true)`로 원인 사슬까지 보고 `predicate`와 AND로 묶어요.
> - `Thread.sleep()`으로 기다리므로 그동안 **호출 스레드가 묶여요**. 플랫폼 스레드 풀에서 긴 백오프는 스레드 낭비예요.
>
> 📁 `spring-core/.../core/retry/RetryTemplate.java`, `.../RetryPolicy.java`, `.../DefaultRetryPolicy.java`, `spring-core/.../util/backoff/ExponentialBackOff.java`

> [!info]- 🔬 소스 코드로 확인 4 — `@ConcurrencyLimit`의 카운터 (펼치기)
> - 인터셉터는 **프록시 객체를 키로** 하는 `IdentityHashMap`에 카운터 묶음을 두고, 메서드 애노테이션이면 메서드별, 클래스 애노테이션이면 하나를 공유해요(4.4 표).
> - 실제 제한은 1.0부터 있던 `ConcurrencyThrottleInterceptor` → `ConcurrencyThrottleSupport#beforeAccess()`예요. `ReentrantLock` + `Condition`으로 세고, 한도에 닿으면 `onLimitReached()`가 `await()`로 기다려요. `synchronized`가 아니라 가상 스레드도 캐리어 스레드를 붙잡지 않아요.
> - `REJECT`는 `onLimitReached()`를 덮어써 `InvocationRejectedException`을 던져요. 값이 `-1`보다 작으면(기본 `Integer.MIN_VALUE`) `"must be configured with a valid limit"`으로 실패해요.
>
> 📁 `spring-context/.../resilience/annotation/ConcurrencyLimitBeanPostProcessor.java`, `spring-core/.../util/ConcurrencyThrottleSupport.java`

> [!info]- 🔬 설계 의도 — 왜 '작은' 코어 재시도일까 (펼치기)
> - `@Retryable` 자바독은 "Inspired by the Spring Retry project but redesigned as a minimal core retry feature"라고 소개해요. 상태 기반 재시도·복구 메서드·서킷 브레이커는 빼고 **가장 흔한 무상태 재시도**만 넣었어요.
> - 코어에 있으니 Boot·Batch·Integration·AMQP·Kafka가 별도 의존성 없이 같은 `RetryPolicy`를 공유해요. 스프링 블로그는 이 프로젝트들이 Spring Retry에서 코어 지원으로 옮겨 가는 중이라고 밝혔어요.
> - 리액티브는 직접 구현하지 않고 Reactor `retryWhen`으로 **번역**해, 같은 애노테이션이 양쪽에서 같은 뜻을 가져요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Spring 1.0 | `ConcurrencyThrottleInterceptor` | AOP로 동시 실행 제한 (오래된 기반) |
> | Spring Retry 1.x ~ 2.0 | 별도 프로젝트 `@Retryable`·`@Recover`·`@EnableRetry`. Spring Batch·Integration 등에서 사용 | 생태계 재시도의 표준 |
> | **Spring 7.0** | `org.springframework.core.retry`(`RetryTemplate`, `RetryPolicy`), `@Retryable`·`@ConcurrencyLimit`·`@EnableResilientMethods`, 리액티브 자동 적응 | 재시도가 **프레임워크 코어**로 |
> | 7.0.2 ~ 7.0.4 | `timeout`·`RetryException#getExceptions()`(7.0.2), `MethodRetryEvent`·`REJECT`·`RetryTemplate#invoke`(7.0.3), `RetryTask`(7.0.4) | 패치마다 기능 추가 |
> | Boot 4.0 | `RetryPolicySettings` | AMQP 등 자동 구성이 코어 재시도 정책 사용 |
> | 현재 | Spring Retry 저장소: "superseded by Spring Framework 7 and is now archived" | 새 코드는 코어 기능으로 |
>
> 7.0 초기 패치 버전에서는 `timeout`·`REJECT`·`MethodRetryEvent`가 없을 수 있으니 버전을 확인하세요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **재시도는 일시적 실패에만, 멱등한 작업에만.** 타임아웃은 "실패"가 아니라 "모름"이에요.
> - `@Retryable` 기본: 모든 예외, **재시도 3번(총 4번)**, 1초 고정 간격. 실무는 `includes`/`excludes` + `multiplier` + `jitter` + `timeout`.
> - 끝내 실패하면 호출자는 **원래 예외**를 받아요. 시도별 이력은 `MethodRetryEvent`·`RetryException#getExceptions()`.
> - `@ConcurrencyLimit`은 풀이 없는 가상 스레드 시대의 번호표 — 기본 대기, `REJECT`면 즉시 거절.
> - 둘 다 **프록시**라 `@EnableResilientMethods` 필요, 내부 호출엔 안 걸려요. 재시도는 트랜잭션 **바깥**에.
> - 🔑 **한 문장 암기**: "**다시 해도 같은 일만, 간격은 늘리고 흩어서, 문 앞엔 번호표.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[04-03_스프링_AOP_구조|04-03 프록시 구조]], [[03-09_비동기와_스케줄링|03-09 @Async와 빈 후처리기]], [[01-08_가상_스레드|01-08 가상 스레드]], [[01-09_HTTP_핵심|01-09 멱등 메서드]]
- 이 장을 기반으로 하는 개념: [[07-04_클라이언트_실전_설정|07-04 HTTP 클라이언트 재시도·타임아웃]] → [[19-08_API_신뢰성_설계|19-08 멱등성 키·레이트 리밋]] → [[20-07_서킷_브레이커|20-07 서킷 브레이커]] → [[15-06_에러_처리와_재시도|15-06 Reactor 재시도]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 아래 메서드가 **항상** `ResourceAccessException`을 던진다면, `fetch()`는 총 몇 번 실행되고 시도 사이 대기 시간은 각각 얼마일까요? 호출자가 받는 예외 타입은?

```java
@Retryable(maxRetries = 2, delay = 100, multiplier = 3)
public String fetch() { ... }
```

> [!success]- 정답과 해설
> **3번**(1 + 2) 실행되고, 대기는 **100ms → 300ms**예요(지터 0이라 정확히 그 값). 끝내 실패하면 `AbstractRetryInterceptor`가 `RetryException`의 원인을 꺼내 던지므로 호출자는 **`ResourceAccessException`을** 받아요. `RetryException`을 받는 건 `RetryTemplate#execute()`를 직접 쓸 때예요.

**문제 2. (설계 선택)** 다음 중 `@Retryable`을 그대로 붙여도 안전한 것은? 안전하지 않은 것은 어떻게 바꾸면 될까요?
- (A) 메뉴 목록 조회 `GET /menus`
- (B) 멱등성 키 없이 PG에 `POST /payments`
- (C) 재고 차감 `UPDATE stock SET qty = qty - 1 WHERE menu_id = ?`
- (D) 쿠폰 발급 `INSERT` (회원·쿠폰에 유니크 제약)

> [!success]- 정답과 해설
> **(A)는** 안전해요(조회는 멱등). **(D)도** 비교적 안전해요 — 중복이면 유니크 제약 위반이 나니, 그 예외를 `excludes`에 넣고 "이미 발급됨"으로 처리해요. **(B)는** 이중 결제 위험 → 멱등성 키를 붙이거나 결과 조회로 판단해요. **(C)는** 반영된 뒤 재시도하면 두 번 깎여요 → 주문 ID별 차감 이력을 남겨 같은 주문은 한 번만 차감되게 해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 스프링 7의 `@Retryable`은 어떻게 동작하나요?
> `@EnableResilientMethods`가 등록하는 `RetryAnnotationBeanPostProcessor`가 빈을 AOP 프록시로 감쌉니다. 호출이 오면 인터셉터가 애노테이션 속성으로 `RetryPolicy`를 만들어 `RetryTemplate`으로 실행하고, 예외가 조건에 맞으면 백오프만큼 기다렸다 재시도하며, 끝내 실패하면 마지막 원래 예외를 던집니다. `Mono`·`Flux` 반환이면 Reactor `retryWhen`으로 감쌉니다. 기본은 모든 예외, 재시도 3번(총 4번), 1초 간격입니다.
>
> ↳ **꼬리 질문**: Spring Retry와 무엇이 다른가요? → 프레임워크 코어(`spring-core`·`spring-context`)에 들어온 최소 기능이라 별도 의존성이 없고, `maxRetries`가 첫 호출을 세지 않으며, `@Recover`·상태 기반 재시도·서킷 브레이커는 없습니다. Spring Retry 저장소는 Framework 7로 대체되었다며 보관(archived)됐습니다.

> [!question]- Q. 어떤 작업을 재시도하면 안 되나요?
> 멱등하지 않은 작업입니다. 타임아웃은 상대가 처리를 끝냈는지 알 수 없는 상태라, 키 없는 결제나 포인트 적립을 재시도하면 중복 처리가 생깁니다. 재시도하려면 멱등성 키로 서버가 중복을 걸러 주거나, 조회 후 판단하도록 바꿉니다. 또 4xx·검증 오류처럼 다시 해도 같은 실패, 트랜잭션에 참여 중인 메서드(rollback-only 표시가 남음)도 재시도 대상이 아닙니다.
>
> ↳ **꼬리 질문**: 지터는 왜 필요한가요? → 같은 순간 실패한 요청들이 같은 간격으로 재시도하면 회복 중인 서버에 다시 동시에 몰립니다. 무작위 오차로 재시도 시각을 흩어 부하를 분산합니다.

> [!question]- Q. `@ConcurrencyLimit`은 왜 스프링 7에 생겼나요?
> 가상 스레드는 풀 없이 만들어지므로 스레드 풀 크기가 덤으로 주던 동시 실행 상한이 사라져, DB·외부 API에 호출이 몰립니다. `@ConcurrencyLimit(n)`은 메서드 동시 실행을 n개로 제한하고, 기본은 대기, `REJECT`면 `InvocationRejectedException`으로 즉시 거절합니다. 내부는 `ReentrantLock` 기반 `ConcurrencyThrottleInterceptor`라 가상 스레드와 잘 맞습니다.
>
> ↳ **꼬리 질문**: Resilience4j와는 어떻게 나눠 쓰나요? → 코어는 재시도·동시성 제한만 제공합니다. 서킷 브레이커·레이트 리미터·폴백 같은 상태 있는 장애 격리는 Resilience4j(또는 Spring Cloud Circuit Breaker)를 씁니다.

---

## ✅ 셀프 체크

- [ ] 타임아웃이 "모름"인 이유와 멱등성 키로 이중 결제를 막는 원리를 설명할 수 있다
- [ ] 상황에 맞게 `@Retryable`의 `includes`/`excludes`·`maxRetries`·`delay`·`multiplier`·`jitter`·`timeout`을 정할 수 있다
- [ ] `RetryTemplate`의 `invoke`와 `execute` 차이를 알고 `RetryException`에서 시도 이력을 꺼낼 수 있다
- [ ] `@ConcurrencyLimit`의 BLOCK/REJECT와 메서드·클래스 단위 카운터를 구분해 자원을 보호할 수 있다
- [ ] 빈 후처리기 → 프록시 → `AbstractRetryInterceptor` → `RetryTemplate`/`retryWhen` 흐름을 소스 근거로 말할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Resilience Features](https://docs.spring.io/spring-framework/reference/core/resilience.html) — 확인 2026-10-22
- [Spring Blog — Core Spring Resilience Features: @ConcurrencyLimit, @Retryable, and RetryTemplate (2025-09-09)](https://spring.io/blog/2025/09/09/core-spring-resilience-features) — 확인 2026-10-22
- [Spring Framework 7.0 Release Notes (GitHub Wiki)](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Release-Notes) — Resilience features 절 — 확인 2026-10-22
- [Spring Retry (GitHub, archived)](https://github.com/spring-projects/spring-retry) — 확인 2026-10-22
- [Resilience4j — Getting Started](https://resilience4j.readme.io/docs/getting-started) — 확인 2026-10-22
- 소스 대조: `spring-framework` v7.0.9 — `resilience.annotation`·`resilience.retry`·`core.retry` 패키지 전체, `ExponentialBackOff`, `ConcurrencyThrottleSupport`, `AbstractAdvisingBeanPostProcessor`, `AbstractPlatformTransactionManager` / `spring-boot` v4.1.1 — `RetryPolicySettings`
- 실행 확인: `RetryAndIdempotency.java` (JDK 21)

---

⬅️ 이전: [[03-09_비동기와_스케줄링|03-09 작업 실행과 스케줄링]] · 🗺 [[03-00_코어_핵심_기능_개요|파트 지도]] · ➡️ 다음: [[03-11_캐시_추상화|03-11 캐시 추상화]]
