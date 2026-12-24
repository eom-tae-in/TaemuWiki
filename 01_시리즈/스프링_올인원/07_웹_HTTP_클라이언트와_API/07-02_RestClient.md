---
id: "07-02"
title: "RestClient 완전 정복"
part: "07 HTTP 클라이언트와 다양한 API 스타일"
track: "웹"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-11-05
versions: "Spring Framework 7.0 · Spring Boot 4.1 (예제는 Boot 4.1.1 · JDK 21에서 실행 확인)"
tags: [spring, spring/web]
---

# 07-02. RestClient 완전 정복

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 동기 HTTP 호출을 깔끔하게 하려면?
>
> 이 장을 마치면,
> - `create()`·`builder()`·Boot `RestClient.Builder`·`create(restTemplate)` 중 상황에 맞는 생성 방법을 **고를 수 있어요**
> - URI 템플릿·헤더·`body`로 요청을 만들고 `body`·`toEntity`·`toBodilessEntity`·`exchange`로 응답을 **받을 수 있어요**
> - 기본 예외 계층과 `onStatus`·`defaultStatusHandler`의 적용 순서를 알고 PG 오류를 도메인 예외로 **바꿀 수 있어요**
> - 인터셉터·요청 초기화기·메시지 컨버터·API 버전 삽입을 한곳에 **설정할 수 있어요**
> - `MockRestServiceServer`로 네트워크 없이 클라이언트를 **테스트할 수 있어요**
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[07-01_HTTP_클라이언트_지도|07-01 HTTP 클라이언트 지도]], [[06-06_HttpMessageConverter|06-06 HttpMessageConverter]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: `RestClient`는 **메서드 → 주소 → 헤더·본문 → `retrieve()` → 받을 모양** 순서로 요청을 한 줄에 조립하는 동기 HTTP 클라이언트예요. 4xx·5xx는 기본으로 예외가 되고 `onStatus`로 우리 도메인 예외로 바꿔요. 주소·헤더·인터셉터·버전 같은 공통 설정은 빌더에 한 번만 적어요.

🗺 **지금 어디쯤?** `웹` › `07 HTTP 클라이언트와 다양한 API 스타일` › **RestClient 완전 정복** — 앞 장의 지도에서 동기 MVC 앱의 주력이 RestClient임을 봤어요. 이 장에서는 Spring Café의 결제 클라이언트를 RestClient로 만들고 테스트해요. 다음 장에서는 같은 클라이언트를 **인터페이스 선언만으로** 만드는 HTTP 인터페이스를 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **RestClient** | 스프링 6.1의 동기 HTTP 클라이언트. 메서드를 이어 붙이는 **플루언트(fluent)** 방식으로 요청을 만들어요 |
| **빌더(Builder)** | 클라이언트를 만들기 전에 기본 주소·헤더·인터셉터 같은 **공통 설정**을 담는 객체. 다 만든 `RestClient`는 여러 스레드가 함께 써도 안전해요 |
| **URI 템플릿** | `/v1/payments/{id}`처럼 빈칸이 있는 주소. 값을 채울 때 스프링이 **인코딩**까지 해요 |
| **retrieve / exchange** | 응답을 정해진 방식으로 꺼내기(오류 상태는 예외) / 원시 응답을 받아 **직접** 처리하기 |
| **상태 처리기(status handler)** | "이 상태 코드면 이렇게 한다"는 규칙. 요청별 `onStatus`, 클라이언트 전체 `defaultStatusHandler` |
| **인터셉터(`ClientHttpRequestInterceptor`)** | 나가는 요청과 돌아오는 응답을 **감싸는** 코드. 로그·인증·서명에 써요 |
| **요청 초기화기(`ClientHttpRequestInitializer`)** | 요청 객체가 만들어진 **직후** 헤더 등을 채우는 가벼운 콜백. 본문을 메모리에 모으지 않아요 |

결제 대행사(PG)는 [[07-01_HTTP_클라이언트_지도|07-01]]의 용어 표를 따라요.

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**는 6.1 전까지 PG를 `RestTemplate`으로 불렀어요. 승인·목록·조회 세 호출만 짜도 모양이 제각각이에요.

```java
// RestTemplate 시절 (읽기용 예시)
HttpHeaders headers = new HttpHeaders();
headers.set("API-Version", "1.0");
var entity = new HttpEntity<>(new ApproveRequest("order-1", 4500), headers);       // ① 헤더 하나에 포장
Payment approved = restTemplate.postForObject(pgUrl + "/v1/payments", entity, Payment.class);

ResponseEntity<List<Payment>> list = restTemplate.exchange(                        // ② 제네릭이면 exchange
        pgUrl + "/v1/payments?orderId={id}", HttpMethod.GET, new HttpEntity<>(headers),
        new ParameterizedTypeReference<List<Payment>>() {}, "order-1");

try {
    restTemplate.getForObject(pgUrl + "/v1/payments/{id}", Payment.class, "pay-9999");
} catch (HttpClientErrorException.NotFound e) { /* ③ 상태별 처리는 호출마다 try/catch */ }
```

1. **헤더 하나에 포장** — ① `postForObject`에는 헤더 자리가 없어 `HttpEntity`로 감싸야 해요.
2. **메서드 고르기 퀴즈** — ② HTTP 메서드 × 반환 모양(`ForObject`·`ForEntity`·`exchange`)마다 메서드가 달라, 요구가 조금 바뀌어도 갈아타요.
3. **오류 처리가 양극단** — ③ 템플릿 전체의 `ResponseErrorHandler` 하나 아니면 호출마다 `try/catch`예요. "이 호출의 409만 거절"을 둘 자리가 없어요.

**해결 아이디어**: WebClient(5.0)의 플루언트 API를 **동기**로 가져와 요청과 상태별 처리를 한 줄의 흐름에 두고, 엔진(요청 팩토리·컨버터·인터셉터)은 RestTemplate 것을 그대로 쓰자. 그렇게 6.1에서 **RestClient**가 나왔어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> RestClient는 [[07-01_HTTP_클라이언트_지도|07-01]]에서 본 대외 연락 담당 직원의 **새 전화기**예요. 개통할 때(빌더) PG 번호를 **단축 번호**로 저장하고(`baseUrl`), 매번 "강남점입니다"로 시작하는 **첫인사**(`defaultHeader`)와 **통화 기록 장치**(인터셉터)를 달아 둬요. 통화할 때는 번호 → 용건 → 답 듣기를 차례로 해요(`post()` → `uri` → `body` → `retrieve()`). 용건은 **통역사**(`HttpMessageConverter`)가 PG의 언어(JSON)로 옮겨요.
>
> 답이 "안 돼요"면 기본 규칙은 "바로 매니저에게 보고"(예외)예요. **응대 매뉴얼**(`onStatus`)에 "한도 초과(409)면 다른 카드를 권한다"가 있으면 그대로 하고, 매뉴얼로 안 되는 통화는 직접 판단해요(`exchange`). 신입 연습엔 대본대로 답하는 **모의 통화 상담원**(`MockRestServiceServer`)이 있어요.
>
> **비유와 실제가 다른 점**: 전화는 번호를 누르면 걸리지만, RestClient는 `retrieve()`까지 써도 **아무것도 안 보내요**. "어떤 모양으로 받을지"(`body()` 등)를 말해야 그제야 걸려요(오해 1). 응대 매뉴얼은 **처음 맞는 한 줄만** 적용되고, 그 줄이 "보고하라"(예외)고 하지 않으면 직원은 오류 답변을 정상 답변처럼 받아 적으려 해요(함정 2).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 만드는 네 가지 방법

| 방법 | 언제 | 무엇이 들어 있나 |
|---|---|---|
| `RestClient.create()` · `create(baseUrl)` | 학습, Boot 밖의 짧은 코드 | 클래스패스로 고른 HTTP 라이브러리 + 기본 컨버터 |
| `RestClient.builder() … build()` | Boot 밖에서 설정이 필요할 때 | 위 + 내가 적은 설정 |
| Boot `RestClient.Builder` 빈 주입 | **Boot 앱의 기본** | Boot가 고른 라이브러리·`spring.http.clients.*` 설정, `spring.jackson.*`이 반영된 컨버터, 관측, 모든 `RestClientCustomizer` |
| `RestClient.create(restTemplate)` · `builder(restTemplate)` | RestTemplate에서 옮길 때 | 템플릿의 요청 팩토리·컨버터·인터셉터·초기화기·에러 핸들러·(바꿨다면) URI 핸들러 |

Boot의 빌더는 **프로토타입**이라 주입받을 때마다 새것이에요([[07-01_HTTP_클라이언트_지도|07-01]] 오해 3). 하지만 빌더는 **상태를 가진** 객체라, 한 빌더로 클라이언트 두 개를 만들면 설정이 뒤로 새요(함정 4). 앱 전체 설정은 `RestClientCustomizer` 빈, API별 설정은 주입받은 빌더에 적어요. `RestClient.create()`는 Boot 설정·커스터마이저를 **하나도** 받지 않아요.

### 4.2 요청 한 번의 흐름

```mermaid
flowchart LR
    A["① get() · uri()<br>템플릿 확장·인코딩"] --> B["② 헤더 · API 버전"]
    B --> C["③ 요청 생성<br>+ 초기화기"]
    C --> D["④ body → 컨버터<br>JSON 쓰기"]
    D --> E["⑤ 인터셉터 체인<br>→ 실제 전송"]
    E --> F{"⑥ 상태 처리기"}
    F -->|"오류 → 예외"| X["RestClientResponseException 등"]
    F -->|"통과"| G["⑦ 컨버터<br>JSON → 객체"]
```

①② 빈칸을 채워 인코딩한 주소에 기본 헤더 + 요청 헤더 + API 버전을 얹어요. ③ 요청 팩토리가 요청 객체를 만들자마자 **초기화기**가 돌아요. ④⑦ 본문은 [[06-06_HttpMessageConverter|06-06]]과 같은 컨버터들(클라이언트용 목록)이 쓰고 읽어요. ⑤ 인터셉터는 등록 순서대로 감싸요. ⑥ 상태 처리기가 오류 응답을 예외로 바꿔요.

이 모든 일은 `body()`·`toEntity()` 같은 **마지막 호출**에서 한꺼번에 일어나요. `retrieve()`는 받을 방법을 고를 준비만 해요.

### 4.3 응답 받기 — 마지막 호출 여섯 가지

| 마지막 호출 | 돌려주는 것 | 쓰는 곳 |
|---|---|---|
| `retrieve().body(Payment.class)` | 본문 객체 (본문이 없으면 `null`) | 대부분의 조회 |
| `retrieve().body(new ParameterizedTypeReference<List<Payment>>() {})` | 제네릭 타입 본문 | 목록 |
| `retrieve().requiredBody(…)` (7.0.4) | 본문, 없으면 예외 | `null` 불허 |
| `retrieve().toEntity(Payment.class)` | `ResponseEntity` — 상태·헤더·본문 | 응답 헤더가 필요할 때 |
| `retrieve().toBodilessEntity()` | `ResponseEntity<Void>` — 상태·헤더 | 본문이 필요 없을 때 |
| `exchange((request, response) -> …)` | 함수가 돌려준 값. **상태 처리기 미적용** | 상태마다 다르게 읽을 때 |

### 4.4 오류 처리 — 예외 계층과 처리기 순서

```text
RestClientException
├─ ResourceAccessException            연결 실패·타임아웃 같은 I/O 오류 (응답 없음)
├─ UnknownContentTypeException        응답을 읽을 컨버터가 없음
└─ RestClientResponseException        응답 상태가 오류 — 상태·헤더·본문을 가짐
   ├─ HttpClientErrorException        4xx → BadRequest · NotFound · Conflict · TooManyRequests …
   ├─ HttpServerErrorException        5xx → InternalServerError · ServiceUnavailable …
   └─ UnknownHttpStatusCodeException  그 밖의 코드
```

`retrieve()`의 상태 처리기는 **① 요청별 `onStatus` → ② 빌더의 `defaultStatusHandler` → ③ 기본 처리기**(`isError()`면 위 예외) 순서로 서고(같은 단계는 등록 순), **처음 맞는 하나만** 실행돼요. 그래서 "이 호출의 409만 따로", "모든 5xx는 장애 예외로", "나머지는 기본 예외"를 겹쳐 써요. 예외의 `getResponseBodyAs(PgError.class)`는 오류 본문을 컨버터로 읽어 줘요(6.0).

---

## 5. 🟡 코드로 보기

> `package`·`import`는 생략했어요. 상대는 JDK `HttpServer`로 만든 **로컬 PG 목업**(코드 생략)이에요. `GET /v1/payments/pay-1001`은 200 결제 JSON + `X-PG-Trace` 헤더, `pay-503`은 503, 그 밖의 id는 404예요. `POST /v1/payments`는 금액 ≤ 0이면 400, 100,000원 초과면 409, 주문 `order-503`이면 503, 그 외엔 승인이에요. 오류 본문은 `application/problem+json`의 `{"title","status","detail"}`이에요([[06-08_응답_만들기와_ProblemDetail|06-08]]).

### 5.1 최소 예제 — `RestClient.create()`

```java
record Payment(String paymentId, String status, int amount) {}
record ApproveRequest(String orderId, int amount) {}
record PgError(String title, int status, String detail) {}

RestClient client = RestClient.create(pg.baseUrl());                       // ① pg = 로컬 PG 목업

Payment payment = client.get()
        .uri("/v1/payments/{id}", "pay-1001")                              // ②
        .retrieve()
        .body(Payment.class);                                              // ③
ResponseEntity<Payment> entity = client.get().uri("/v1/payments/{id}", "pay-1001")
        .retrieve().toEntity(Payment.class);                               // ④
List<Payment> list = client.get()
        .uri(b -> b.path("/v1/payments").queryParam("orderId", "order-1").build())
        .retrieve().body(new ParameterizedTypeReference<>() {});          // ⑤
ResponseEntity<Void> approved = client.post().uri("/v1/payments")
        .body(new ApproveRequest("order-1", 4500))                         // ⑥
        .retrieve().toBodilessEntity();

for (String id : List.of("pay-9999", "pay-503")) {
    try {
        client.get().uri("/v1/payments/{id}", id).retrieve().body(Payment.class);
    } catch (RestClientResponseException ex) {                             // ⑦
        System.out.println(ex.getClass().getName() + ": " + ex.getMessage());
        System.out.println("  detail = " + ex.getResponseBodyAs(PgError.class).detail());
    }
}
// 값: payment = Payment[paymentId=pay-1001, status=APPROVED, amount=4500]
//     entity = 200 OK, X-PG-Trace=t-77 · list = 2건 · approved = 200 OK
// 출력:
// …HttpClientErrorException$NotFound: 404 Not Found: "{"title":"Not Found","status":404,"detail":"결제 pay-9999를 찾을 수 없어요"}"
//   detail = 결제 pay-9999를 찾을 수 없어요
// …HttpServerErrorException$ServiceUnavailable: 503 Service Unavailable: "{"title":…,"detail":"정기 점검 중이에요"}"
//   detail = 정기 점검 중이에요
```

① 다른 HTTP 라이브러리가 없어 JDK `HttpClient`로 나가요. ② 빈칸은 순서대로(`Map`이면 이름으로) 채워요.
③④ `body`는 본문만, `toEntity`는 상태·헤더까지 줘요.
⑤ 쿼리가 늘면 `UriBuilder` 함수가 읽기 좋아요. 제네릭 목록은 `ParameterizedTypeReference`로 받아요(오해 3).
⑥ 객체는 Jackson 컨버터가 JSON과 `Content-Type`을 정해요.
⑦ 예외 메시지는 `상태 + 이유 + 본문 전체`예요. 본문은 `getResponseBodyAs()`로 다시 읽어요.

### 5.2 실무 예제 — Spring Café 결제 클라이언트

PG 호출을 클래스 하나에 모으고, HTTP 세부 사항은 그 안에 가둬요. 서비스는 `Payment`와 도메인 예외만 알아요.

```java
@Component
public class PaymentClient {
    private final RestClient restClient;
    private final JsonMapper jsonMapper;
    private final AtomicLong sequence = new AtomicLong();

    public PaymentClient(RestClient.Builder builder, @Value("${pg.base-url}") String baseUrl, JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
        this.restClient = builder
                .baseUrl(baseUrl)                                                   // ①
                .apiVersionInserter(ApiVersionInserter.useHeader("API-Version"))     // ②
                .defaultApiVersion("1.0")
                .requestInitializer(request -> request.getHeaders()                  // ③
                        .set("X-Request-Id", "req-" + sequence.incrementAndGet()))
                .defaultStatusHandler(HttpStatusCode::is5xxServerError, (request, response) -> {  // ④
                    throw new PaymentUnavailableException("PG 응답 " + response.getStatusCode().value());
                })
                .build();
    }

    public Payment approve(String orderId, int amount) {
        return restClient.post()
                .uri("/v1/payments")
                .body(new ApproveRequest(orderId, amount))
                .retrieve()
                .onStatus(status -> status.isSameCodeAs(HttpStatus.CONFLICT), (request, response) -> {  // ⑤
                    PgError error = jsonMapper.readValue(response.getBody(), PgError.class);
                    throw new PaymentRejectedException(error.detail());
                })
                .body(Payment.class);
    }

    public Optional<Payment> find(String paymentId) {
        return restClient.get()
                .uri("/v1/payments/{id}", paymentId)
                .exchange((request, response) -> {                                   // ⑥
                    if (response.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND)) return Optional.empty();
                    if (response.getStatusCode().isError()) throw response.createException();
                    return Optional.ofNullable(response.bodyTo(Payment.class));
                });
    }
}

public class LoggingInterceptor implements ClientHttpRequestInterceptor {
    private static final Logger log = LoggerFactory.getLogger("cafe.http");

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        long start = System.nanoTime();
        ClientHttpResponse response = execution.execute(request, body);              // ⑦
        log.info("{} {} → {} ({}ms, 요청 {}B, id={})", request.getMethod(), request.getURI().getPath(),
                response.getStatusCode().value(), (System.nanoTime() - start) / 1_000_000,
                body.length, request.getHeaders().getFirst("X-Request-Id"));
        return response;
    }
}

// @SpringBootApplication 클래스에
@Bean
RestClientCustomizer loggingCustomizer() {                                           // ⑧
    return builder -> builder.requestInterceptor(new LoggingInterceptor());
}
```

```text
실행 (러너가 승인 · 한도 초과 · 점검 중 · 없는 결제를 차례로 호출):
   [PG] POST /v1/payments API-Version=1.0 X-Request-Id=req-1 {"orderId":"order-1","amount":4500}   ← 목업 로그
INFO cafe.http : POST /v1/payments → 200 (50ms, 요청 35B, id=req-1)
승인 → Payment[paymentId=pay-1001, status=APPROVED, amount=4500]
INFO cafe.http : POST /v1/payments → 409 (3ms, 요청 37B, id=req-2)
거절 → 1회 한도 100,000원을 넘었어요
INFO cafe.http : POST /v1/payments → 503 (2ms, 요청 37B, id=req-3)
장애 → PG 응답 503
INFO cafe.http : GET /v1/payments/pay-9999 → 404 (3ms, 요청 0B, id=req-4)
조회 → Optional.empty
```

① 주소는 설정에서 받아요. 타임아웃은 Boot가 `spring.http.clients.*`로 넣어요([[07-04_클라이언트_실전_설정|07-04]]).
② 7.0의 **API 버전 삽입**이에요. 요청마다 `.apiVersion("2.0")`으로 바꿀 수 있어요. Boot는 서버 버저닝 설정([[06-16_API_버저닝|06-16]])을 클라이언트에 옮겨 주지 않아 직접 적어요.
③ **초기화기**는 요청 객체가 생기자마자 불려 추적 ID를 붙여요. 본문이 필요 없는 값엔 인터셉터보다 가벼워요(연습 문제 3).
④ 이 클라이언트의 **모든** 호출에서 5xx를 장애 예외로 바꿔요. 서킷 브레이커가 이 예외를 기준으로 삼을 수 있어요([[20-07_서킷_브레이커|20-07]]).
⑤ 승인의 409만 **거절**로 바꿔요. 처리기는 원시 응답을 받아서 `JsonMapper`로 직접 읽었어요. 400은 처리기가 없어 기본 `HttpClientErrorException$BadRequest`예요.
⑥ "없음"은 오류가 아니라 **값**이라 `exchange`로 받았어요. `exchange`는 상태 처리기를 거치지 않아 503이면 ④가 아니라 `createException()`(7.0)의 `HttpServerErrorException`이 나가요(오해 2).
⑦ `execute()`가 다음 인터셉터나 실제 전송을 불러요. 서버 쪽 인터셉터와 비교는 [[06-11_필터_인터셉터_AOP|06-11]].
⑧ `RestClientCustomizer`는 Boot가 만드는 **모든** 빌더에 적용돼서 다른 외부 API 클라이언트도 같은 로그를 남겨요.

### 5.3 메시지 컨버터 — PG 전용 JSON 규칙

PG가 `payment_id`처럼 **snake_case**로 답한다면(목업의 `pay-2001`), 그 클라이언트만 전용 매퍼를 써요.

```java
JsonMapper pgMapper = JsonMapper.builder()
        .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE).build();
RestClient snake = RestClient.builder().baseUrl(pg.baseUrl())
        .configureMessageConverters(converters -> converters
                .registerDefaults()                                                  // ① 7.0에선 꼭
                .withJsonConverter(new JacksonJsonHttpMessageConverter(pgMapper)))   // ② JSON만 교체
        .build();
// pay-2001을 읽은 결과: RestClient.create(…) → Payment[paymentId=null, status=APPROVED, amount=5000]
//                      snake              → Payment[paymentId=pay-2001, status=APPROVED, amount=5000]
```

① 7.0의 `configureMessageConverters`는 **빈** 목록에서 시작해요. 이 줄을 빼면 JSON 컨버터가 사라져요(함정 1).
② 나머지는 두고 JSON만 바꿔요. 기본 매퍼는 모르는 필드 `payment_id`를 **조용히 무시**해 `paymentId=null`이었어요. Boot 앱 전체의 클라이언트 컨버터는 `ClientHttpMessageConvertersCustomizer` 빈으로 바꿔요.

### 5.4 테스트 — `MockRestServiceServer`

```java
class PaymentClientTest {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();    // ① build() 전에 묶기
    PaymentClient payments = new PaymentClient(builder, "https://pg.example", JsonMapper.builder().build());

    @Test
    void 승인되면_결제를_돌려준다() {
        server.expect(requestTo("https://pg.example/v1/payments"))                   // ②
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("API-Version", "1.0"))
                .andExpect(jsonPath("$.amount").value(4500))
                .andRespond(withSuccess("""
                        {"paymentId":"pay-1001","status":"APPROVED","amount":4500}""", MediaType.APPLICATION_JSON));

        assertThat(payments.approve("order-1", 4500).status()).isEqualTo("APPROVED");
        server.verify();                                                              // ③
    }
    // 409 → withStatus(CONFLICT)+problem 본문 → PaymentRejectedException,
    // 503 → withServiceUnavailable() → PaymentUnavailableException 테스트도 같은 모양
}
// 출력 (mvn test): Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS
```

① `bindTo`는 빌더의 **요청 팩토리를 가짜로 바꿔요**. 그래서 클라이언트를 `build()`하기 **전에** 불러야 해요(연습 문제 2). 7.0.7부터는 `createServer(builder)`로 줄여 써요.
② 주소·메서드·헤더·JSON 본문을 검증하고 응답을 정해요. 기대는 기본으로 **선언 순서대로** 와야 해요(`ignoreExpectOrder(true)`로 풀어요).
③ 기대한 요청이 다 왔는지 확인해요. 빠지면 `Further request(s) expected leaving 1 unsatisfied expectation(s).`예요.

Boot의 `@RestClientTest`는 이 서버를 Boot 빌더에 자동으로 묶는 슬라이스 테스트예요([[11-04_SpringBootTest와_슬라이스_테스트|11-04]]). `PaymentClient`를 쓰는 서비스는 클라이언트를 가짜로 바꿔 시험해요([[11-05_테스트_대역_MockitoBean|11-05]]).

> [!example] 🧪 직접 해보기
> 1. 5.2의 `find()`를 `retrieve().body(Payment.class)`로 바꾸고 `pay-9999`를 조회해 보세요. `Optional.empty` 대신 `HttpClientErrorException$NotFound`가 나요.
> 2. 5.3의 `registerDefaults()`를 지워 보세요. (실행 결과 함정 1의 `UnknownContentTypeException`)
> 3. 5.4의 ① 줄을 `payments` 필드 **아래로** 옮겨 보세요(연습 문제 2).

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`retrieve()`를 부르면 요청이 나간다"
> **왜 그렇게 생각하기 쉬울까?** 이름이 "가져오다"이고, 6.2 전에는 실제로 그렇게 동작했어요.
> ✅ **사실**: `retrieve()`는 `ResponseSpec`만 돌려주고 끝이에요. `client.get().uri(…).retrieve();`만 실행하니 목업 PG의 요청 수가 **0**이었어요(실행 확인). 레퍼런스도 "Calling `retrieve()` by itself is a no-op"이라고 해요. 응답이 필요 없는 호출도 `toBodilessEntity()`로 끝내요.

> [!failure] ❌ 오해 2: "`defaultStatusHandler`는 그 클라이언트의 모든 호출에 걸린다"
> **왜 그렇게 생각하기 쉬울까?** 빌더에 "기본"으로 달았으니까요.
> ✅ **사실**: 상태 처리기는 **`retrieve()` 경로에만** 있어요. 5.2의 `find()`는 `exchange`라 503이 `PaymentUnavailableException`이 아니라 `HttpServerErrorException$ServiceUnavailable`로 나갔어요(실행 확인). 레퍼런스: "Status handlers are not applied when use `exchange()`".

> [!failure] ❌ 오해 3: "`body(List.class)`면 `List<Payment>`를 받는다"
> **왜 그렇게 생각하기 쉬울까?** 변수 타입을 `List<Payment>`로 적으면 컴파일이 되니까요.
> ✅ **사실**: 제네릭 정보는 실행 중에 사라져 컨버터는 "그냥 `List`"로 읽고 원소를 `LinkedHashMap`으로 만들어요. 꺼내는 순간 `ClassCastException: class java.util.LinkedHashMap cannot be cast to class cafe.Payment`였어요(실행 확인). `ParameterizedTypeReference`로 원소 타입까지 넘겨요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 컨버터 하나 추가했더니 JSON을 못 읽는다
> **증상**: `configureMessageConverters(c -> c.addCustomConverter(new StringHttpMessageConverter()))`를 넣자 `UnknownContentTypeException: … no suitable HttpMessageConverter found for response type [class cafe.Payment] …`이에요(실행 확인).
> **원인**: 7.0의 이 메서드는 **빈 빌더**에서 시작해 기본 컨버터가 등록되지 않아요(8장 🔬 1).
> **해결**: `registerDefaults()`를 먼저 불러요(5.3). Boot의 빌더는 Boot가 이미 기본값을 등록해 괜찮고, 7.1부터는 항상 기본값에서 출발해요.

> [!warning] ⚠️ 함정 2: 로그만 남기는 `onStatus`가 엉뚱한 예외를 낸다
> **증상**: `onStatus(HttpStatusCode::is4xxClientError, (req, res) -> log…)`로 로그만 남겼더니 404에서 `RestClientException: Error while extracting response for type [cafe.Payment] and content type [application/problem+json]`이 나요(실행 확인).
> **원인**: 맞는 처리기가 **예외를 안 던지면** 오류로 보지 않아요. 기본 처리기를 건너뛰고 오류 본문을 `Payment`로 읽다가 `amount`가 없어 실패했어요. 필드가 모두 객체 타입이면 예외도 없이 **빈 `Payment`가** 와요.
> **해결**: 처리기는 반드시 던져요. 오류를 값으로 바꾸려면 `exchange`를 써요(5.2 ⑥).

> [!warning] ⚠️ 함정 3: 응답 로그 인터셉터를 넣었더니 본문이 `null`
> **증상**: 응답 본문을 찍는 인터셉터를 달자 `body(Payment.class)`가 조용히 `null`이에요(실행 확인).
> **원인**: 응답 본문은 **한 번만** 읽히는 스트림이에요. 인터셉터가 다 읽어서 컨버터는 빈 본문을 보고 `null`을 돌려줘요.
> **해결**: 7.0의 `bufferContent((uri, method) -> true)`로 버퍼링하면 두 번 읽어요(실행 확인). 6.x에선 `BufferingClientHttpRequestFactory`로 감싸요. 메모리를 쓰니 운영 로그는 상태·시간만 남겨요.

> [!warning] ⚠️ 함정 4: 같은 빌더로 만든 두 번째 클라이언트에 첫 번째 헤더가 붙는다
> **증상**: 빌더 하나로 `a = builder.defaultHeader("X-Request-Id", "for-A").build()`, `b = builder.build()`를 만들자 `b`에도 `for-A`가 실려요(실행 확인).
> **원인**: 빌더는 **상태를 가진** 객체예요. Boot 레퍼런스: "Any change on the builder is reflected in all clients subsequently created with it".
> **해결**: 클라이언트마다 `builder.clone()`을 쓰거나 `a.mutate()`로 갈라져 나와요(실행 확인: `clone()` 후 헤더를 지우니 `null`, `mutate()`로 바꾸니 `for-D`).

**베스트 프랙티스**

- **외부 API마다 클라이언트 클래스 하나** — HTTP 세부를 가두고 도메인 값·예외만 내보내요. 엔드포인트가 많아지면 [[07-03_HTTP_인터페이스_클라이언트|07-03]]의 인터페이스로.
- **Boot 빌더를 주입받기** — 라이브러리·타임아웃·관측이 따라와요. 공통은 `RestClientCustomizer`, API별은 빌더에.
- **바꿀 상태만 처리기로** — 기본 예외 메시지엔 **응답 본문 전체**가 들어가니(5.1 ⑦) 카드 정보 같은 값이 로그에 남지 않게 마스킹해요.
- **타임아웃·재시도·서킷 브레이커는 따로** — 장애를 막는 설정은 [[07-04_클라이언트_실전_설정|07-04]]에서 다뤄요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Framework 7.0.9 · Boot 4.1.1 소스**로 "만들기 → 보내기 → 받기"를 따라가요.

> [!info]- 🔬 소스 코드로 확인 1 — 만들기: 빌더와 Boot 자동 구성 (펼치기)
> **Framework** `DefaultRestClientBuilder#build()`
> - `initRequestFactory()`: 팩토리를 안 줬으면 `HttpComponents…` → `Jetty…` → `Reactor…` → `Jdk…` → `Simple…` 순으로 찾아요.
> - `initUriBuilderFactory()`: `new DefaultUriBuilderFactory(baseUrl)`, 인코딩 `TEMPLATE_AND_VALUES`(RestTemplate은 하위 호환으로 `URI_COMPONENT`).
> - `initMessageConverters()`: `messageConverters == null && convertersConfigurer == null`일 때만 `registerDefaults()`(함정 1의 근거).
> - `mutate()`는 `DefaultRestClient`가 들고 있는 빌더 복사본으로 `new DefaultRestClientBuilder(this.builder)`예요.
> - `DefaultRestClientBuilder(RestTemplate)`는 에러 핸들러를 `StatusHandler.fromErrorHandler()`로 바꿔 넣고, 인터셉팅 팩토리는 벗겨 안쪽 팩토리만 가져와요.
>
> **Boot** `RestClientAutoConfiguration`(모듈 `spring-boot-restclient`)
> - `restClientBuilder()`는 `@Scope(SCOPE_PROTOTYPE)`이고, `RestClientBuilderConfigurer#configure()`가 `ClientHttpRequestFactoryBuilder.detect().build(HttpClientSettings)`로 팩토리를 넣은 뒤 `RestClientCustomizer`들을 `orderedStream()` 순서로 적용해요.
> - `HttpMessageConvertersRestClientCustomizer`(`@Order(LOWEST_PRECEDENCE)`)를 거쳐 `DefaultClientHttpMessageConvertersCustomizer`가 `registerDefaults()` + `HttpMessageConverter` 빈 추가를 해요. 관측은 `RestClientObservationAutoConfiguration`의 커스터마이저가 넣어요([[16-04_Observation과_분산_추적|16-04]]).
>
> 📁 `spring-web/.../web/client/DefaultRestClientBuilder.java` / `spring-boot-restclient/.../autoconfigure/RestClientAutoConfiguration.java`, `RestClientBuilderConfigurer.java`, `HttpMessageConvertersRestClientCustomizer.java`

> [!info]- 🔬 소스 코드로 확인 2 — 보내기: `exchangeInternal()` (펼치기)
> `retrieve()`는 `new DefaultResponseSpec(this)`만 돌려줘요. `body()` 등이 `exchange()`를 부를 때 `DefaultRequestBodyUriSpec#exchangeInternal()`이 돌아요(핵심 줄만).
> ```java
> uri = initUri();                                  // 쿼리·경로 방식 버전은 URI에
> HttpHeaders headers = initHeaders();              // 기본 + 요청 헤더 + 헤더 방식 버전
> ClientHttpRequest clientRequest = createRequest(uri);   // 팩토리 → 초기화기
> clientRequest.getHeaders().addAll(headers);       // 요청 헤더는 초기화기 '뒤'에
> observation = HTTP_CLIENT_EXCHANGES.observation(…).start();
> this.body.writeTo(clientRequest);                 // 컨버터로 본문 쓰기
> clientResponse = clientRequest.execute();         // 인터셉터 체인 → 전송
> T result = exchangeFunction.exchange(clientRequest, convertibleWrapper);
> // IOException → ResourceAccessException, finally → observation.stop()·응답 닫기
> ```
> - `createRequest()`는 인터셉터가 있으면 `InterceptingClientHttpRequestFactory`를 만들어 캐시하고, 이어서 `initializers.forEach(i -> i.initialize(request))`예요.
> - `InterceptingClientHttpRequest`는 본문을 `byte[]`로 모은 뒤 `reduce(ClientHttpRequestInterceptor::andThen)`(7.0)으로 체인을 만들어요. **먼저 등록한 인터셉터가 바깥**이고, 관측이 체인을 감싸요.
>
> 📁 `spring-web/.../web/client/DefaultRestClient.java`, `spring-web/.../http/client/InterceptingClientHttpRequest.java`, `ClientHttpRequestInterceptor.java`, `ClientHttpRequestInitializer.java`

> [!info]- 🔬 소스 코드로 확인 3 — 받기: 상태 처리기와 본문 읽기 (펼치기)
> - `DefaultResponseSpec` 생성자: `addAll(defaultStatusHandlers)` → `add(StatusHandler.createDefaultStatusHandler(converters))`. `onStatusInternal()`은 `size() - defaultStatusHandlerCount` 자리에 끼워 요청별 처리기가 **항상 앞**이고, `applyStatusHandlers()`는 처음 `test()`가 참인 처리기 하나만 `handle()`하고 `return`해요.
> - `readWithMessageConverters()`: 상태 처리기 콜백 → 본문이 없거나 비면 `null`(함정 3) → 컨버터 순회 → 못 찾으면 `UnknownContentTypeException`. `IOException`·`HttpMessageNotReadableException`은 `RestClientException("Error while extracting response …")`로 감싸요(함정 2).
> - `StatusHandler#createException()`: 메시지는 `상태 이유: 본문`, 본문은 **잘리지 않아요**(`formatValue(body, -1, true)`). `HttpClientErrorException.create()`가 `NotFound` 같은 하위 클래스를 골라요.
> - `exchange`의 `bodyTo()`는 콜백이 빈 람다(`() -> {}`)라 처리기를 거치지 않아요(오해 2).
>
> 📁 `spring-web/.../web/client/DefaultRestClient.java`, `StatusHandler.java`, `HttpClientErrorException.java`, `RestClientResponseException.java`

> [!info]- 🔬 설계 의도 — 왜 이렇게 만들었을까 (펼치기)
> - **엔진은 그대로, 모양만 새로**: RestTemplate과 같은 팩토리·컨버터·인터셉터라 `create(restTemplate)` 한 줄로 옮겨요.
> - **마지막 호출에서 실행**: WebClient처럼 받을 모양이 정해져야 보내요. 6.2에서 `retrieve()` 단독을 no-op으로 바꾼 것도 관측 범위가 열린 채 남던 문제 때문이에요(6.2 릴리스 노트).
> - **겹쳐 쓰는 처리기**: 요청별 → 클라이언트별 → 기본 중 첫 매치라 좁은 규칙이 넓은 규칙을 덮어요. 대신 던지지 않는 처리기는 오류를 삼키는 구멍이 돼요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 |
> |---|---|
> | **Spring 6.1** (2023-11) | `RestClient`, `create(restTemplate)`, `MockRestServiceServer.bindTo(RestClient.Builder)` |
> | Boot 3.2 | `RestClient.Builder` 자동 구성, `RestClientCustomizer`(패키지 `org.springframework.boot.web.client`), `RestClientBuilderConfigurer` |
> | Spring 6.2 | `retrieve()` 단독은 no-op(그 전엔 바로 전송), `create(URI)`, 기본 쿠키 · 6.2.6 `exchangeForRequiredValue` |
> | **Spring 7.0** | API 버전 삽입, `configureMessageConverters`(`messageConverters(…)`는 `forRemoval`), `bufferContent`, `createException()`, 인터셉터 `andThen`, 422는 `UnprocessableContent` · 7.0.4 `requiredBody` · 7.0.7 `createServer(builder)` |
> | **Boot 4.0** | 모듈 `spring-boot-restclient`, 스타터 `spring-boot-starter-restclient`(+`-test`), `RestClientCustomizer`가 `org.springframework.boot.restclient`로 이동, Boot 3의 `spring.http.client.*`는 `spring.http.clients.*`로 바뀜(옛 이름은 바인딩 안 됨) |
> | Spring 7.1 (2026-11) | `RestTemplate` `@Deprecated(forRemoval)`, `configureMessageConverters`가 기본 컨버터에서 출발(함정 1 해소), 멀티파트 응답 읽기 |
>
> 뼈대(`메서드 → uri → retrieve → body`)는 6.1 그대로이고, 변화는 **실행 시점**(6.2)·**설정 방식**(7.0)·**새 기능**(버전·버퍼링)에 몰려 있어요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - Boot 앱은 **`RestClient.Builder`를 주입**받아 API별로 만들고, 공통은 `RestClientCustomizer`, 옮기는 중이면 `create(restTemplate)`.
> - `get()/post()` → `uri` → 헤더·`body` → `retrieve()` → `body`·`toEntity`·`toBodilessEntity`. **마지막 호출에서** 보내요.
> - 처리기는 `onStatus` → `defaultStatusHandler` → 기본 중 **처음 맞는 하나**, 반드시 던지기. `exchange`는 처리기 없음.
> - 고정 값은 기본 헤더, 요청마다 값은 초기화기, 본문·응답이 필요하면 인터셉터(본문을 읽으면 `bufferContent`).
> - 테스트는 `bindTo(builder)`를 `build()` **전에**.
> - 🔑 **한 문장 암기**: "**번호 누르고, 용건 말하고, 받을 모양을 말해야 전화가 걸린다. 답이 '안 돼요'면 매뉴얼 첫 줄대로.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[07-01_HTTP_클라이언트_지도|07-01 클라이언트 지도]], [[06-06_HttpMessageConverter|06-06 메시지 컨버터]], [[06-16_API_버저닝|06-16 서버 쪽 버저닝]], [[06-08_응답_만들기와_ProblemDetail|06-08 problem+json]], [[01-09_HTTP_핵심|01-09 HTTP 상태 코드]]
- 이 장을 기반으로 하는 개념: [[07-03_HTTP_인터페이스_클라이언트|07-03 HTTP 인터페이스]] → [[07-04_클라이언트_실전_설정|07-04 타임아웃·재시도·풀]] → [[20-07_서킷_브레이커|20-07 서킷 브레이커]] · [[11-04_SpringBootTest와_슬라이스_테스트|11-04 @RestClientTest]] · [[15-11_WebClient_심화|15-11 WebClient]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5장의 목업 PG에 아래 코드를 돌리면 세 줄은 각각 무엇을 출력할까요?

```java
RestClient client = RestClient.builder().baseUrl(pg.baseUrl())
        .defaultStatusHandler(HttpStatusCode::isError, (req, res) -> {
            throw new IllegalStateException("기본 " + res.getStatusCode().value());
        })
        .build();
for (String id : new String[] {"pay-9999", "pay-503"}) {       // 404, 503
    try {
        client.get().uri("/v1/payments/{id}", id).retrieve()
                .onStatus(s -> s.value() == 404, (req, res) -> { throw new NoSuchElementException("요청별 404"); })
                .body(Payment.class);
    } catch (RuntimeException ex) { System.out.println(id + " → " + ex.getClass().getSimpleName() + ": " + ex.getMessage()); }
}
System.out.println("exchange → " + client.get().uri("/v1/payments/{id}", "pay-9999")
        .exchange((req, res) -> res.getStatusCode().value()));
```

> [!success]- 정답과 해설
> ```text
> pay-9999 → NoSuchElementException: 요청별 404
> pay-503 → IllegalStateException: 기본 503
> exchange → 404
> ```
> (실행 확인) 404는 요청별 `onStatus`가 **먼저** 맞아 뒤로 가지 않아요. 503은 `defaultStatusHandler`가 잡아서 `HttpServerErrorException`도 안 나요. `exchange`는 처리기 없이 404를 **값**으로 돌려줘요.

**문제 2. (버그 찾기)** 동료의 테스트가 가짜 응답 대신 `ResourceAccessException: I/O error on POST request for "http://127.0.0.1:9/v1/payments": null`로 실패해요. 왜일까요?

```java
RestClient.Builder builder = RestClient.builder();
PaymentClient payments = new PaymentClient(builder, "http://127.0.0.1:9", JsonMapper.builder().build());
MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
server.expect(requestTo("http://127.0.0.1:9/v1/payments")).andRespond(withSuccess(/* 승인 JSON */));
payments.approve("order-1", 4500);
```

> [!success]- 정답과 해설
> `PaymentClient` 생성자가 `builder.build()`를 **먼저** 불러 진짜 팩토리(JDK `HttpClient`)로 클라이언트를 만들었어요. `bindTo`는 그 **뒤에** 빌더만 바꿔서 이미 만든 클라이언트는 실제 네트워크로 나가요. `server.verify()`도 `… 0 request(s) executed.`로 실패해요(둘 다 실행 확인). `bindTo`를 생성자 **위로** 올려요(5.4 ①).

**문제 3. (설계 선택)** PG 요청마다 아래를 붙이려 해요. 기본 헤더 · 요청 초기화기 · 인터셉터 중 무엇이 맞을까요?
- (A) 고정 가맹점 키 `X-Merchant-Id: cafe-01`
- (B) 요청마다 새로 만드는 추적 ID
- (C) 요청 **본문**으로 계산한 HMAC 서명 헤더

> [!success]- 정답과 해설
> **(A) `defaultHeader`** — 안 바뀌는 값엔 가장 단순한 게 맞아요. **(B) `requestInitializer`** — 요청마다 불리고 본문이 필요 없어요(5.2 ③). 인터셉터도 되지만 본문을 메모리에 모으는 비용이 생겨요. **(C) 인터셉터** — 본문(`byte[]`)을 받는 곳은 인터셉터뿐이에요. 다른 인터셉터가 서명 뒤에 본문을 바꾸지 않게 **마지막에** 등록해요(먼저 등록한 것이 바깥, 8장 🔬 2).

---

## 12. 🎤 면접 질문

> [!question]- Q. RestClient와 RestTemplate은 무엇이 다르고, 어떻게 옮기나요?
> 둘 다 동기 클라이언트이고 요청 팩토리·컨버터·인터셉터가 같습니다. 차이는 API 모양으로, RestTemplate은 HTTP 메서드 × 반환 모양마다 메서드가 있는 템플릿이고 RestClient는 단계별로 조립하는 플루언트 API라 헤더·상태별 처리를 호출 안에 넣기 쉽습니다. `RestClient.create(restTemplate)`로 설정을 가져와 호출 코드부터 바꾸고, 그다음 생성 설정을 Boot 빌더와 커스터마이저로 옮깁니다.
>
> ↳ **꼬리 질문**: `create(restTemplate)`은 무엇을 가져오나요? → 요청 팩토리, 컨버터, 인터셉터, 초기화기, 에러 핸들러(상태 처리기로 변환), 바꾼 경우의 URI 핸들러, 관측 설정입니다.

> [!question]- Q. `retrieve()`와 `exchange()`의 차이는요?
> `retrieve()`는 상태 처리기를 적용해 4xx·5xx를 예외로 바꾸고 정해진 방식으로 꺼냅니다. `exchange()`는 원시 응답을 함수에 넘겨 직접 처리하게 하고 상태 처리기를 적용하지 않습니다. "404면 빈 값"처럼 오류 상태를 값으로 바꿀 때 맞습니다.
>
> ↳ **꼬리 질문**: `retrieve()`만 부르면 요청이 나가나요? → 6.2부터는 아닙니다. `body()`·`toEntity()`·`toBodilessEntity()` 같은 마지막 호출이 있어야 보냅니다.

> [!question]- Q. RestClient에서 오류 응답은 어떻게 처리하나요?
> 기본으로 4xx는 `HttpClientErrorException`, 5xx는 `HttpServerErrorException`이고, 둘 다 상태·헤더·본문을 가진 `RestClientResponseException`의 자식입니다. 요청별 `onStatus`, 빌더의 `defaultStatusHandler`로 바꾸며, 요청별 → 클라이언트별 → 기본 순으로 처음 맞는 하나만 실행됩니다. 연결 실패·타임아웃은 응답이 없어 `ResourceAccessException`입니다.
>
> ↳ **꼬리 질문**: 처리기가 예외를 던지지 않으면? → 오류 본문을 요청한 타입으로 읽으려 해서 파싱 예외나 빈 객체가 나옵니다. 값으로 바꾸려면 `exchange()`를 씁니다.

> [!question]- Q. 외부 API 클라이언트는 어떻게 테스트하나요?
> `MockRestServiceServer.bindTo(builder)`로 빌더의 요청 팩토리를 가짜로 바꾸고, 기대 요청과 응답을 선언한 뒤 `verify()`로 확인합니다. 네트워크 없이 성공·4xx·5xx를 재현해 도메인 예외 변환까지 검증합니다. Boot에서는 `@RestClientTest`가 자동 구성해 줍니다.
>
> ↳ **꼬리 질문**: 가짜 서버가 안 먹히는 흔한 원인은? → `bindTo`보다 `build()`를 먼저 해서 클라이언트가 진짜 팩토리를 가진 경우입니다.

---

## ✅ 셀프 체크

- [ ] 네 가지 생성 방법의 차이를 말하고, 빌더를 재사용할 때 `clone()`·`mutate()`를 쓸 수 있다
- [ ] URI 템플릿·헤더·`body`로 요청을 만들고 `body`·`toEntity`·`toBodilessEntity`·`exchange` 중 맞는 것을 고를 수 있다
- [ ] `onStatus` → `defaultStatusHandler` → 기본 처리기 순서로 결과를 예측하고 PG 오류를 도메인 예외로 바꿀 수 있다
- [ ] 기본 헤더·초기화기·인터셉터·`configureMessageConverters`·`apiVersionInserter`를 용도에 맞게 설정할 수 있다
- [ ] `MockRestServiceServer`로 성공·4xx·5xx 테스트를 쓰고 바인딩 순서 버그를 찾을 수 있다

## 📚 참고 자료

- [Spring Framework Reference — REST Clients: RestClient](https://docs.spring.io/spring-framework/reference/integration/rest-clients.html) · [Client testing (MockRestServiceServer)](https://docs.spring.io/spring-framework/reference/testing/spring-mvc-test-client.html) — 확인 2026-11-05
- [Spring Boot Reference — Calling REST Services: RestClient](https://docs.spring.io/spring-boot/reference/io/rest-client.html) · [Testing: Auto-configured REST Clients](https://docs.spring.io/spring-boot/reference/testing/spring-boot-applications.html) — 확인 2026-11-05
- Spring Framework 6.1~7.1 · Spring Boot 3.2 릴리스 노트, Boot 4.0 마이그레이션 가이드·설정 변경 기록(위키) — 확인 2026-11-05
- 소스 대조: `spring-framework` v7.0.9 — `RestClient`, `DefaultRestClient`, `DefaultRestClientBuilder`, `StatusHandler`, 예외 계층, `ApiVersionInserter`, `DefaultHttpMessageConverters`, `InterceptingClientHttpRequest`, `ClientHttpRequestInterceptor`·`Initializer`, `MockRestServiceServer` / `spring-boot` v4.1.1 — `RestClientAutoConfiguration`, `RestClientBuilderConfigurer`, `HttpMessageConvertersRestClientCustomizer`, `DefaultClientHttpMessageConvertersCustomizer`, `RestClientCustomizer` (v3.2.0과 비교)
- 실행 확인: 5.1\~5.4(테스트 3개 통과), 오해 1\~3, 함정 1\~4, 연습 문제 1·2 (Boot 4.1.1 · JDK 21)

---

⬅️ 이전: [[07-01_HTTP_클라이언트_지도|07-01 HTTP 클라이언트 지도]] · 🗺 [[07-00_HTTP_클라이언트와_API_개요|파트 지도]] · ➡️ 다음: [[07-03_HTTP_인터페이스_클라이언트|07-03 HTTP 인터페이스 클라이언트]]
