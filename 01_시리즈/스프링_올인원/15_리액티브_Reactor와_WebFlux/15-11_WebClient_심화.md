---
id: "15-11"
title: "WebClient 심화"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-11-11
versions: "Spring Framework 7.0 · Spring Boot 4.1 · Reactor Netty 1.3"
tags: [spring, spring/reactive, spring/web]
---

# 15-11. WebClient 심화

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 다른 서비스를 논블로킹으로 호출할 때 오류·병렬·타임아웃·인증은 어떻게 다룰까?
>
> 이 장을 마치면,
> - Boot 4에서 **`WebClient.Builder` 빈을 쓰려면 `spring-boot-starter-webclient`가 필요**하다는 걸 알고, 커넥터·코덱 한도를 설정할 수 있어요
> - **`retrieve()`와 `exchangeToMono()`의** 차이, 4xx/5xx가 예외가 되는 규칙, `onStatus`로 도메인 예외 만들기를 할 수 있어요
> - `Mono.zip` · `flatMap(…, n)`으로 **병렬 호출**을 조합하고 시간 차이를 설명할 수 있어요
> - **연결 · 응답(읽기) · 전체** 타임아웃이 각각 무엇을 재는지, `responseTimeout`이 **스트림 원소 사이에도** 적용된다는 걸 알아요
> - `ExchangeFilterFunction`으로 로깅·인증·추적 헤더를 붙이고, MVC 앱에서 WebClient를 쓰는 의미를 `RestClient`와 비교할 수 있어요
>
> ⏱ 45분 · 난이도 🟡 실무 · 선수 지식: [[15-04_Reactor_연산자|15-04 zip·flatMap]], [[15-06_에러_처리와_재시도|15-06 retry·timeout]], [[07-02_RestClient|07-02 RestClient]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-11)

> **한 줄 요약**: WebClient는 **요청을 `Mono`/`Flux`로 돌려주는 논블로킹 HTTP 클라이언트**예요. 구독해야 요청이 나가고, `retrieve()`는 **4xx/5xx를 `WebClientResponseException`으로** 바꿔요. 여러 호출은 `Mono.zip`·`flatMap`으로 **동시에** 보내고, 타임아웃은 **연결**(`CONNECT_TIMEOUT_MILLIS`) · **읽기**(`responseTimeout`, 네트워크 읽기 사이 간격) · **전체**(`.timeout()`)를 구분해 둬요. Boot 4에서는 `spring-boot-starter-webclient`를 넣어야 `WebClient.Builder` 빈이 생기고, 공통 설정은 `spring.http.clients.*`예요.

🗺 **지금 어디쯤?** `리액티브` › `15 리액티브` › **WebClient** — [[15-10_WebFlux_컨트롤러와_함수형|15-10]]이 서버 쪽이었다면 이 장은 **부르는 쪽**이에요. 다음 장 [[15-12_R2DBC와_리액티브_데이터|15-12]]에서 DB까지 논블로킹으로 바꿔요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **커넥터(`ClientHttpConnector`)** | WebClient 아래의 실제 HTTP 엔진. 기본은 Reactor Netty(`ReactorClientHttpConnector`) |
| **`retrieve()`** | "본문만 주세요" 방식. 오류 상태는 예외로 |
| **`exchangeToMono()`** | 응답(`ClientResponse`)을 직접 받아 상태·헤더·본문을 다루는 방식 |
| **`ExchangeFilterFunction`** | 요청·응답 사이에 끼는 필터. 로깅·인증·추적에 써요 |
| **응답 타임아웃(`responseTimeout`)** | 요청을 보낸 뒤 **네트워크 읽기 사이**에 허용하는 최대 대기 시간 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 주문 화면은 메뉴(200ms) · 재고(300ms) · 포인트(250ms) 서비스를 불러 조립해요. 처음엔 `RestTemplate`으로 순서대로 불렀어요.

```java
Menu menu   = rest.getForObject(menuUrl, Menu.class);      // 200ms
Stock stock = rest.getForObject(stockUrl, Stock.class);    // 300ms
Point point = rest.getForObject(pointUrl, Point.class);    // 250ms  → 합계 750ms, 스레드는 내내 대기
```

1. **느렸다** — 서로 상관없는 세 호출을 줄 세웠어요.
2. **스레드가 묶였다** — WebFlux 서버에서 이걸 하면 이벤트 루프가 막혀요([[15-05_스케줄러와_스레드|15-05]]).
3. **한 서비스가 멈추면 같이 멈췄다** — 포인트 서비스가 응답을 안 주자 요청 스레드가 무한정 기다렸어요. 타임아웃이 없었거든요.
4. **오류 처리가 제각각** — 404·500·네트워크 오류가 서로 다른 예외로 와서 호출마다 `try-catch`를 달았어요.

WebClient는 호출을 `Mono`로 바꿔 **조합(zip)·타임아웃·재시도·필터**를 Reactor 연산자로 다루게 해 줘요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> - **WebClient** = **배달 앱 주문서**. 써 두기만 하면 아무 일도 없고(구독 전), **"주문하기"(구독)를** 눌러야 가게에 전화가 가요(5.6 L1: 만들기만 = 0회).
> - **`retrieve()`** = "음식만 받을게요. 문제 있으면 **취소 알림(예외)으로** 알려 주세요."
> - **`exchangeToMono()`** = "배달원과 **직접 만나서** 상태를 보고 받을지 정할게요."
> - **`Mono.zip`** = 메뉴·재고·포인트 가게에 **동시에 전화**. 가장 늦은 곳(300ms)만큼만 기다려요.
> - **타임아웃 세 가지** = 가게가 **전화를 안 받음**(연결) / 받았는데 **말이 끊겨 조용함**(읽기 간격) / 통화가 **전체적으로 너무 김**(전체).
> - **필터** = 모든 주문서에 **회원 번호 스티커**(인증)와 **추적 번호**를 자동으로 붙이는 기계.
>
> **비유와 실제가 다른 점**: 실제로는 전화선(커넥션)을 **풀에서 재사용**해요. 연결 타임아웃은 새 연결을 맺을 때만 걸려요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 만들기와 설정

```java
WebClient client = builder                                   // Boot의 WebClient.Builder 빈(프로토타입) 또는 WebClient.builder()
    .baseUrl("http://menu-service")
    .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
    .clientConnector(new ReactorClientHttpConnector(
        HttpClient.create()
            .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 1_000)       // 연결
            .responseTimeout(Duration.ofSeconds(2))))                  // 읽기 간격
    .codecs(c -> c.defaultCodecs().maxInMemorySize(1024 * 1024))       // 본문 모으기 한도
    .filter(logging).filter(auth)
    .build();
```

- **Boot 4**: `spring-boot-starter-webflux`만으로는 `WebClient.Builder` 빈이 **없어요**(5.5 W0: `없음`). **`spring-boot-starter-webclient`를** 넣으면 생겨요(`DefaultWebClientBuilder`). Boot 빌더에는 코덱 설정(`spring.http.codecs.*`), 관측, 그리고 **`spring.http.clients.connect-timeout` · `read-timeout`이** 적용돼요(W1: `read-timeout=500ms`로 1초 응답 → `ReadTimeoutException`).
- `spring.http.reactiveclient.*`는 **4.0.0부터 deprecated** → `spring.http.clients.*`로.
- Boot 빌더 빈은 **프로토타입**이라 주입받을 때마다 새 빌더예요. 서비스마다 `builder.baseUrl(…).build()`로 만든 `WebClient`를 **빈으로 한 번 만들어 재사용**해요(`WebClient`는 불변·스레드 안전).
- **코덱 한도**: `bodyToMono(String/객체)`는 본문을 모으므로 256KB를 넘으면 `DataBufferLimitException: Exceeded limit on max bytes to buffer : 262144`(5.4 C1). 서버 쪽과 같은 규칙이에요([[15-09_WebFlux_아키텍처|15-09]]).

### 4.2 `retrieve()` vs `exchangeToMono()`

| | `retrieve()` | `exchangeToMono(r -> …)` |
|---|---|---|
| 결과 | 본문(`bodyToMono`, `bodyToFlux`, `toEntity`) | 응답을 직접 받아 원하는 `Mono` |
| **4xx/5xx** | 기본 상태 처리기(`code >= 400` → `createException`)가 **`WebClientResponseException$NotFound` 등**으로 | 예외 없음 — 직접 분기, 원하면 `r.createError()` |
| 상태별 처리 | `onStatus(조건, r -> Mono<예외>)` | `if (r.statusCode()…)` |
| 본문 해제 | 자동 | 람다가 끝나면 자동 |
| 언제 | 대부분 | 상태·헤더에 따라 다른 타입으로 읽어야 할 때 |

5.1 결과:
- 404 → `WebClientResponseException$NotFound: 404 Not Found from GET …/status/404`, 예외에서 `getStatusCode()` · `getResponseBodyAsString()`로 **서버 오류 본문**을 꺼낼 수 있어요(B4).
- `onStatus(s -> s.value() == 404, r -> r.bodyToMono(String.class).map(b -> new NoSuchElementException(…)))` → 도메인 예외(B5).
- `exchangeToMono`로 404를 **예외 없이** "직접 처리"(B7), 필요하면 `r.createError()`로 같은 예외(B8).
- 204(본문 없음)는 **빈 `Mono`예요**(B9). `defaultIfEmpty`로 다뤄요.
- 옛 `exchange()`는 본문을 해제하지 않으면 커넥션이 새는 문제로 **5.3에서 deprecated, 7.0에서 제거**됐어요.

### 4.3 병렬 호출

| 방식 | 5.2 (메뉴 200ms, 재고 300ms / 5건 × 200ms) |
|---|---|
| `menu.flatMap(m -> stock.map(…))` (순서대로) | **517ms** |
| `Mono.zip(menu, stock)` | **306ms** |
| 5건 `flatMap` (무제한) | **214ms** |
| 5건 `flatMap(…, 2)` | **619ms** (2개씩 3번) |
| 5건 `concatMap` | **1030ms** |

- **의존이 없으면 `zip`**, 목록은 **`flatMap(…, 동시 수)`**. 상대 서비스와 **커넥션 풀**을 생각해 동시 수를 제한해요([[15-04_Reactor_연산자|15-04]] 함정 1).
- `zip`은 하나라도 비면 결과가 비고, 하나라도 실패하면 전체가 실패해요. 선택 정보는 `onErrorReturn`/`defaultIfEmpty`로 감싸서 넣어요.

### 4.4 타임아웃 세 가지

| 종류 | 설정 | 재는 것 | 5.3 |
|---|---|---|---|
| **연결** | `HttpClient.option(ChannelOption.CONNECT_TIMEOUT_MILLIS, ms)` / `spring.http.clients.connect-timeout` | TCP 연결 수립 | 이 환경에선 응답 없는 주소도 **즉시 거절**(`Connection refused`, 3ms)돼 재현 못 함 |
| **응답(읽기)** | `HttpClient.responseTimeout(d)` / `spring.http.clients.read-timeout` | 요청 후 **네트워크 읽기 사이** 간격 | 1초 응답 → `WebClientRequestException` / `ReadTimeoutException` |
| **전체** | `.timeout(d)` 연산자 | 구독부터 신호까지(연산자 위치 기준) | `TimeoutException: Did not observe any item … within 300ms` |

`responseTimeout`은 **"전체 응답 시간"이 아니라 "읽기 사이 간격"이에요**.
- NDJSON 스트림에서 원소 간격 **400ms > 300ms** → 이미 200을 받은 뒤에도 `200 OK from GET …/stream, but response failed with cause: ReadTimeoutException`(T2).
- 간격 **100ms**면 전체가 300ms를 넘지 않아도, 넘어도 계속 받아요(T3).

그래서 **긴 스트림(SSE 구독 등)에 짧은 `responseTimeout`을 걸면 끊기고**, 일반 API는 `responseTimeout`(서버 무응답 보호) + `.timeout()`(전체 상한)을 같이 둬요. 재시도와 순서는 [[15-06_에러_처리와_재시도|15-06]]의 "시도당 → 재시도 → 전체" 그대로예요.

### 4.5 필터 — 로깅 · 인증 · 추적

```java
ExchangeFilterFunction logging = (req, next) -> {
    log.info("→ {} {}", req.method(), req.url());
    return next.exchange(req).doOnNext(r -> log.info("← {}", r.statusCode()));
};
ExchangeFilterFunction auth = ExchangeFilterFunction.ofRequestProcessor(req ->
    tokens.current().map(t -> ClientRequest.from(req).headers(h -> h.setBearerAuth(t)).build()));   // 토큰을 비동기로
ExchangeFilterFunction trace = (req, next) -> Mono.deferContextual(ctx ->
    next.exchange(ClientRequest.from(req).header("X-Trace-Id", ctx.getOrDefault("traceId", "없음")).build()));
```

- **먼저 등록한 필터가 바깥**이에요. 5.4 F1 순서: `logging 요청 → auth 헤더 추가 → (trace) → 서버 → logging 응답`, 서버가 받은 헤더 `Authorization=Bearer tok-123, X-Trace-Id=req-42`.
- 추적 ID는 **Reactor Context**에서 꺼내요([[15-07_Context와_컨텍스트_전파|15-07]]). Micrometer Tracing을 쓰면 Boot 빌더가 관측을 붙여 자동 전파해요.
- OAuth2 클라이언트 토큰은 직접 만들지 말고 `ServerOAuth2AuthorizedClientExchangeFilterFunction`([[14-07_OAuth2_Client|14-07]]).
- 필터 안에서 블로킹(토큰 파일 읽기 등) 금지 — 비동기 `Mono`로.

### 4.6 MVC 앱에서 WebClient — `RestClient`와 비교

| | `RestClient` (6.1+) | `WebClient` |
|---|---|---|
| 모델 | 동기, 결과를 바로 반환 | 리액티브, `Mono`/`Flux` |
| 병렬 호출 | 스레드(가상 스레드)·`CompletableFuture` 필요 | `Mono.zip` 한 줄 |
| 스트리밍(SSE/NDJSON) | 제한적 | 자연스러움 |
| WebFlux 서버 안 | ❌ 블로킹 | ✅ |
| MVC 서버 안 | ✅ 기본 선택 | ✅ 가능 — 마지막에 `block()` |

- MVC 요청 스레드(`http-nio-…`)는 논블로킹 표시가 없어 **`block()`이 허용**돼요. 5.5 M1: MVC 컨트롤러에서 `Mono.zip(메뉴 200ms, 재고 300ms).block()` → **384ms**(순차라면 500ms+).
- 단순 호출만 하는 MVC 앱이면 **`RestClient`**([[07-02_RestClient|07-02]])가 더 단순해요. 병렬 조합·스트리밍이 필요하면 WebClient를 쓰고 끝에서 `block()`해요. JDK 21이라면 RestClient + 가상 스레드도 선택지예요([[15-16_가상_스레드_vs_리액티브|15-16]]).
- 인터페이스로 선언하는 HTTP 클라이언트(`@HttpExchange`)는 둘 다 지원해요([[07-03_HTTP_인터페이스_클라이언트|07-03]]).

---

## 5. 🟡 코드로 보기

> 실험 공통: Boot 4.1.1(WebFlux) 스텁 서버를 띄우고 `WebClient.builder().baseUrl(…)`로 호출했어요. Reactor Netty 1.3.7 · JDK 21. URL의 포트는 `{base}`로 줄였어요.

### 5.1 retrieve와 exchangeToMono — 실행해 보기

```java
c.get().uri("/menus/{n}", "라떼").retrieve().bodyToMono(Menu.class);                                      // B1
c.get().uri("/status/404").retrieve().bodyToMono(String.class);                                          // B2
c.get().uri("/status/404").retrieve()
    .onStatus(s -> s.value() == 404, r -> r.bodyToMono(String.class).map(b -> new NoSuchElementException("메뉴 없음: " + b)))
    .bodyToMono(String.class);                                                                          // B5
c.get().uri("/status/404").exchangeToMono(r -> r.statusCode().is2xxSuccessful()
    ? r.bodyToMono(String.class)
    : r.bodyToMono(String.class).map(b -> "직접 처리: " + r.statusCode() + " / " + b));                   // B7
```

```
B1 retrieve().bodyToMono(Menu) = Menu[name=라떼, price=5000]
B2 retrieve 404 = WebClientResponseException$NotFound: 404 Not Found from GET {base}/status/404
B3 retrieve 500 = WebClientResponseException$InternalServerError: 500 Internal Server Error from GET {base}/status/500
B4 예외에서 꺼낸 정보 = status=404 NOT_FOUND body=서버가 보낸 오류 본문 404
B5 onStatus로 도메인 예외 = java.util.NoSuchElementException: 메뉴 없음: 서버가 보낸 오류 본문 404
B6 retrieve().toEntity 200 = 200 OK Menu[name=모카, price=5000]
B7 exchangeToMono(상태별 분기) 404 = 직접 처리: 404 NOT_FOUND / 서버가 보낸 오류 본문 404
B8 exchangeToMono + createError() = WebClientResponseException$InternalServerError: 500 Internal Server Error from GET {base}/status/500
B9 204 응답의 bodyToMono = (비어 있음)
```

### 5.2 병렬 호출 — 실행해 보기

```java
Mono<Menu> menu = c.get().uri("/menus/라떼?delay=200").retrieve().bodyToMono(Menu.class);
Mono<Stock> stock = c.get().uri("/stock/라떼?delay=300").retrieve().bodyToMono(Stock.class);
menu.flatMap(m -> stock.map(s -> m + " + " + s));                                         // P1
Mono.zip(menu, stock);                                                                     // P2
Flux.fromIterable(names).flatMap(n -> get(n), 2);                                          // P4
```

```
P1 순서대로(flatMap) = Menu[name=라떼, price=5000] + Stock[name=라떼, count=12] (517ms)
P2 Mono.zip          = Menu[name=라떼, price=5000] + Stock[name=라떼, count=12] (306ms)
P3 5건 flatMap(무제한) = 5 (214ms)
P4 5건 flatMap(동시 2) = 5 (619ms)
P5 5건 concatMap      = 5 (1030ms)
```

### 5.3 타임아웃 — 실행해 보기

```java
WebClient rt = WebClient.builder().baseUrl(base)
    .clientConnector(new ReactorClientHttpConnector(HttpClient.create().responseTimeout(Duration.ofMillis(300)))).build();
rt.get().uri("/slow?delay=1000").retrieve().bodyToMono(String.class);                       // T1
rt.get().uri("/stream?gap=400").retrieve().bodyToFlux(String.class).collectList();          // T2 (NDJSON, "시작" 즉시 → 400ms 간격)
plain.get().uri("/slow?delay=1000").retrieve().bodyToMono(String.class).timeout(Duration.ofMillis(300));   // T4
```

```
T1 responseTimeout(300ms), 1초 걸리는 응답 = WebClientRequestException: null / cause=io.netty.handler.timeout.ReadTimeoutException
T2 responseTimeout(300ms), 스트림 원소 간격 400ms = WebClientResponseException: 200 OK from GET {base}/stream,
   but response failed with cause: io.netty.handler.timeout.ReadTimeoutException (343ms)
T3 responseTimeout(300ms), 스트림 원소 간격 100ms = [시작12] (212ms)
T4 .timeout(300ms) 연산자 = java.util.concurrent.TimeoutException: Did not observe any item or terminal signal within 300ms
   in 'Mono.flatMap ⇢ at …DefaultWebClient$DefaultResponseSpec.bodyToMono(DefaultWebClient.java:596)' … (303ms)
T6 CONNECT_TIMEOUT 500ms, 10.255.255.1:81 = WebClientRequestException: … Connection refused: /10.255.255.1:81 (3ms)   ← 이 환경 네트워크 정책
T7 닫힌 포트 127.0.0.1:1 = WebClientRequestException: … Connection refused: /127.0.0.1:1 (2ms)
```

`ReadTimeoutException`은 응답 **헤더 전**이면 `WebClientRequestException`(T1), **본문 도중**이면 `WebClientResponseException`(T2)으로 감싸져요. `retryWhen`의 `filter`에서 둘 다 고려해요.

### 5.4 코덱 · 필터 · 재시도 — 실행해 보기

```java
WebClient f = WebClient.builder().baseUrl(base).filter(logging).filter(auth).filter(trace).build();
f.get().uri("/echo-headers").retrieve().bodyToMono(String.class).contextWrite(Context.of("traceId", "req-42"));     // F1

Retry retry = Retry.backoff(3, Duration.ofMillis(100)).filter(e -> e instanceof WebClientResponseException.ServiceUnavailable);
c.get().uri("/flaky").retrieve().bodyToMono(String.class).retryWhen(retry);                                       // R1
```

```
C1 300KB 본문 bodyToMono(String) 기본 = WebClientResponseException: 200 OK from GET {base}/big, but response failed with cause:
   org.springframework.core.io.buffer.DataBufferLimitException: Exceeded limit on max bytes to buffer : 262144
C2 maxInMemorySize(1MB) = 307200
F1 필터 = 서버가 받은 헤더 [Authorization=Bearer tok-123, X-Trace-Id=req-42]
   / 순서 [logging 요청 GET /echo-headers, auth 헤더 추가, logging 응답 200 OK]
R1 503 두 번 뒤 성공 + retryWhen = 결제 성공(3번째) (453ms) / 호출 3회
R2 404는 재시도 안 함 = WebClientResponseException$NotFound: 404 Not Found from GET {base}/status/404 (6ms)
```

### 5.5 Boot 4와 MVC — 실행해 보기

```java
// MVC(Tomcat) 컨트롤러
@GetMapping("/page") String page() {
    return Mono.zip(c.get().uri("/menus/라떼?delay=200").retrieve().bodyToMono(String.class),
                    c.get().uri("/stock/라떼?delay=300").retrieve().bodyToMono(String.class))
        .map(t -> t.getT1() + " + " + t.getT2()).block();                  // MVC 요청 스레드에서 block
}
```

```
W0 WebClient.Builder 빈 (starter-webflux만)        = 없음
W0 WebClient.Builder 빈 (+ starter-webclient)      = DefaultWebClientBuilder
M1 MVC 컨트롤러에서 WebClient zip + block = {"name":"라떼","price":5000} + {"name":"라떼","count":12} @http-nio-auto-N-exec-N 384ms
W1 Boot 빌더 + spring.http.clients.read-timeout=500ms, 1초 응답 = WebClientRequestException / cause=io.netty.handler.timeout.ReadTimeoutException
```

처음엔 `read-timeout=300ms`로 실험했다가 **재고 호출(300ms)까지 타임아웃**돼 `/page`가 500이 났어요. 전역 읽기 타임아웃은 **그 빌더로 만든 모든 호출**에 걸리니, 느린 API가 섞여 있으면 클라이언트별로 따로 둬요.

### 5.6 구독해야 요청이 나간다

```
L1 Mono를 만들기만 하고 구독 안 하면 요청? = 만들기만 = 0회, block 두 번 = 2회
```

같은 `Mono`를 두 번 구독하면 **요청도 두 번** 나가요(콜드, [[15-03_Mono와_Flux|15-03]]). 결과를 재사용하려면 `cache()`.

### 5.7 ☕ Spring Café 실무 — 주문 화면 조립 클라이언트

```java
@Configuration
class ClientsConfig {
    @Bean WebClient menuClient(WebClient.Builder builder) {                         // starter-webclient 필요
        HttpClient http = HttpClient.create()
            .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 1_000)
            .responseTimeout(Duration.ofSeconds(2));
        return builder.baseUrl("http://menu-service")
            .clientConnector(new ReactorClientHttpConnector(http))
            .filter(traceFilter())
            .build();
    }
}

@Service
class OrderPageService {
    Mono<OrderPage> page(long orderId) {
        Mono<Menu> menu = menuClient.get().uri("/menus/{id}", orderId).retrieve()
            .onStatus(s -> s.value() == 404, r -> Mono.error(new MenuNotFound(orderId)))       // ① 도메인 예외
            .bodyToMono(Menu.class)
            .retryWhen(Retry.backoff(2, Duration.ofMillis(100)).filter(this::transientError)); // ② 일시 장애만
        Mono<Integer> point = pointClient.get().uri("/points/{id}", orderId).retrieve()
            .bodyToMono(Integer.class)
            .timeout(Duration.ofMillis(500))
            .onErrorReturn(0);                                                                   // ③ 선택 정보는 대체값
        return Mono.zip(menu, stock(orderId), point).map(t -> new OrderPage(t.getT1(), t.getT2(), t.getT3()))   // ④ 동시에
            .timeout(Duration.ofSeconds(3));                                                     // ⑤ 전체 상한
    }
    boolean transientError(Throwable e) {
        return e instanceof WebClientRequestException
            || (e instanceof WebClientResponseException r && r.getStatusCode().is5xxServerError());
    }
}
```

① 404는 의미 있는 예외로. ② 네트워크 오류·5xx만 재시도(4xx는 안 함, R2). ③ 없어도 되는 정보는 실패해도 화면을 그리게. ④ 의존 없는 호출은 `zip`. ⑤ 전체 상한. (서비스 주소·`MenuNotFound` 등은 설명용이라 이 블록은 실행하지 않았어요.)

> [!example] 🧪 직접 해보기
> 1. 5.2 P2의 `stock`을 `Mono.error(…)`로 바꿔 `zip` 전체가 실패하는지, `stock.onErrorReturn(…)`로 감싸면 어떻게 되는지 보세요.
> 2. 5.3 T2를 `responseTimeout(500ms)`로 바꿔 스트림이 끝까지 오는지 확인하세요.
> 3. 5.4 F1에서 `filter(auth).filter(logging)` 순서로 바꾸고 로그 순서를 비교해 보세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`webClient.get()…retrieve().bodyToMono(…)`를 호출하면 요청이 나간다"
> **왜 그렇게 생각하기 쉬울까?** `RestTemplate`·`RestClient`는 그 줄에서 바로 호출하니까요.
> ✅ **사실**: **구독해야** 나가요(L1: 0회). 반대로 같은 `Mono`를 여러 번 구독하면 여러 번 나가요.

> [!failure] ❌ 오해 2: "`responseTimeout`은 응답 전체에 걸리는 시간 제한이다"
> **왜 그렇게 생각하기 쉬울까?** 이름이 "응답 타임아웃"이니까요.
> ✅ **사실**: **네트워크 읽기 사이 간격**이에요. 스트림에선 원소 간격이 넘으면 중간에 끊기고(T2), 간격이 짧으면 오래 걸려도 계속 받아요. 전체 상한은 `.timeout()`.

> [!failure] ❌ 오해 3: "Boot 4에서도 `spring-boot-starter-webflux`면 `WebClient.Builder`를 주입받을 수 있다"
> **왜 그렇게 생각하기 쉬울까?** Boot 3까지는 그랬어요.
> ✅ **사실**: Boot 4는 자동 구성이 모듈로 나뉘어 **`spring-boot-starter-webclient`가** 있어야 해요(W0). 설정 이름도 `spring.http.clients.*`로 바뀌었어요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 타임아웃이 없어 요청이 쌓임
> **증상**: 포인트 서비스가 응답을 멈추자 주문 서버 메모리·커넥션이 계속 늘었어요.
> **원인**: WebClient(Reactor Netty)는 기본 응답 타임아웃이 없어요. 기다리는 요청이 무한정 쌓여요.
> **해결**: `responseTimeout`(또는 `spring.http.clients.read-timeout`) + `.timeout()` + 연결 타임아웃을 **모든 클라이언트에** 설정.

> [!warning] ⚠️ 함정 2: 4xx까지 재시도
> **증상**: 잘못된 카드 번호 요청을 결제사에 4번씩 보냈어요.
> **원인**: `retry(3)`이 `WebClientResponseException` 전부를 재시도.
> **해결**: `Retry.backoff(…).filter(…)`로 **네트워크 오류(`WebClientRequestException`) · 5xx · 429만**(R1·R2). 결제처럼 멱등하지 않은 호출은 멱등 키 확인 후에만.

> [!warning] ⚠️ 함정 3: 요청마다 `WebClient.builder().build()`
> **증상**: 트래픽이 늘자 연결 수와 지연이 튀었어요.
> **원인**: 호출마다 새 클라이언트·새 커넥터를 만들어 커넥션 풀을 공유하지 못했어요.
> **해결**: 서비스별 `WebClient`를 **빈으로 한 번** 만들어 재사용해요(불변·스레드 안전). 설정이 다르면 `client.mutate()`.

**베스트 프랙티스**

- Boot 4: **`spring-boot-starter-webclient`** + 서비스별 `WebClient` 빈, 공통 설정은 `spring.http.clients.*`.
- 오류는 `retrieve()` + `onStatus`로 **도메인 예외**, 복잡한 분기는 `exchangeToMono`.
- 병렬은 `zip`/`flatMap(…, n)`, 선택 정보는 `onErrorReturn`.
- **연결 · 읽기 · 전체** 타임아웃을 모두, 재시도는 일시 장애만.
- 공통 헤더·로깅·인증은 필터로, 추적 ID는 Context에서.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스로 확인 1 — 기본 상태 처리와 `exchange()` 제거 (펼치기)
> - `DefaultWebClient.DefaultResponseSpec`: `DEFAULT_STATUS_HANDLER = new StatusHandler(code -> code.value() >= 400, ClientResponse::createException)`. `onStatus`로 추가한 처리기가 **먼저** 검사되고, 마지막에 기본 처리기가 붙어요.
> - `ClientResponse#createException`은 상태별 하위 클래스(`WebClientResponseException.NotFound` 등)를 만들고 오류 본문을 담아요(B4).
> - `RequestHeadersSpec#exchange()`: 5.2.0엔 있고 deprecated 아님 → 5.3.0 · 6.0.0에선 `@Deprecated` → **7.0.9 `WebClient`에는 없음**. 대신 본문 해제를 보장하는 `exchangeToMono`/`exchangeToFlux`(5.3+).
>
> 📁 `spring-webflux` 7.0.9 `DefaultWebClient` · `WebClient`, spring-webflux 5.2.0 · 5.3.0 · 6.0.0 jar 바이트코드

> [!info]- 🔬 소스로 확인 2 — Boot 4의 클라이언트 자동 구성 (펼치기)
> - `spring-boot-webclient` 4.1.1: `WebClientAutoConfiguration`(빌더, 프로토타입), `WebClientObservationAutoConfiguration`. `spring-boot-starter-webclient`로 들어와요.
> - `spring-boot-http-client` 4.1.1 설정 메타데이터: `spring.http.clients.connect-timeout` · `read-timeout` · `reactive.connector` · `redirects` · `ssl.bundle`. `spring.http.reactiveclient.read-timeout`과 `spring.http.client.read-timeout`은 **`deprecation.since = 4.0.0`, 대체 `spring.http.clients.read-timeout`**.
> - Reactor Netty `HttpClient#responseTimeout`은 요청 전송 후 채널에 `ReadTimeoutHandler`를 달아 **읽기 이벤트 사이 간격**을 재요(T2·T3이 그 결과).
>
> 📁 `spring-boot-webclient` · `spring-boot-http-client` 4.1.1, `reactor-netty-http` 1.3.7 `HttpClient`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Spring Framework 5.0 (2017) | **WebClient** 도입 | `AsyncRestTemplate`의 후계 |
> | 5.3 (2020) | `exchangeToMono`/`exchangeToFlux` 추가, **`exchange()` deprecated** | 커넥션 누수 방지 |
> | 6.1 (2023) | 동기 **`RestClient`** 도입 | MVC 앱의 기본 선택이 RestClient로 |
> | **7.0 (2025)** | **`exchange()` 제거** | |
> | **Spring Boot 4.0** | WebClient 자동 구성이 **`spring-boot-webclient`** 모듈로, `spring.http.reactiveclient.*` → **`spring.http.clients.*`** | starter-webflux만으론 빌더 빈 없음 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **구독해야 요청**, 두 번 구독하면 두 번.
> - `retrieve()` = 4xx/5xx → `WebClientResponseException`, `onStatus`로 도메인 예외. `exchangeToMono` = 직접 분기.
> - 병렬은 `zip`(306ms vs 517ms), 목록은 `flatMap(…, n)`.
> - 타임아웃: **연결** `CONNECT_TIMEOUT_MILLIS` · **읽기 간격** `responseTimeout` · **전체** `.timeout()`.
> - 필터는 먼저 등록한 게 바깥. 추적 ID는 Context에서.
> - Boot 4: **`spring-boot-starter-webclient`** + `spring.http.clients.*`.
> - 🔑 **한 문장 암기**: "**주문서는 '주문하기'를 눌러야 전화가 가고, 세 가게엔 동시에, 안 받으면·말이 끊기면·너무 길면 각각 끊는다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[15-04_Reactor_연산자|15-04 zip·flatMap]], [[15-06_에러_처리와_재시도|15-06 retry·timeout]], [[15-07_Context와_컨텍스트_전파|15-07 Context]], [[07-02_RestClient|07-02 RestClient]]
- 이 장을 기반으로 하는 개념: [[15-14_리액티브_보안|15-14 OAuth2 WebClient 필터]] → [[15-16_가상_스레드_vs_리액티브|15-16 RestClient + 가상 스레드와 비교]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 메뉴 200ms, 재고 300ms, 포인트 250ms일 때 대략 몇 ms?
- (a) `Mono.zip(menu, stock, point)`
- (b) `menu.then(stock).then(point)`
- (c) `Mono.zip(menu, stock.timeout(Duration.ofMillis(100)).onErrorReturn(EMPTY), point)`

> [!success]- 정답과 해설
> (a) **약 300ms** — 가장 느린 재고만큼. (b) **약 750ms** — 순서대로(`then`은 앞이 끝나야 다음 구독). (c) **약 250ms** — 재고는 100ms에 대체값, 남은 것 중 가장 느린 포인트 250ms.

**문제 2. (버그 찾기)** 문제 세 가지는?

```java
@GetMapping("/orders/{id}/page")                       // WebFlux 컨트롤러
Mono<Page> page(@PathVariable long id) {
    WebClient c = WebClient.builder().baseUrl(menuUrl).build();                         // ①
    Menu m = c.get().uri("/menus/{id}", id).retrieve().bodyToMono(Menu.class).block();  // ②
    return c.get().uri("/stock/{id}", id).retrieve().bodyToMono(Stock.class)
        .retry(3)                                                                       // ③
        .map(s -> new Page(m, s));
}
```

> [!success]- 정답과 해설
> ① **요청마다 클라이언트 생성** — 빈으로 한 번 만들어 재사용(함정 3).
> ② **WebFlux 이벤트 루프에서 `block()`** — `IllegalStateException`([[15-05_스케줄러와_스레드|15-05]]). `Mono.zip(menu, stock)`으로.
> ③ **무조건 즉시 재시도 + 타임아웃 없음** — 4xx도 재시도하고, 응답이 멈추면 무한 대기. `timeout` + `retryWhen(Retry.backoff(…).filter(일시 장애))`.

**문제 3. (설계 선택)** Spring MVC로 만든 관리자 앱이 외부 API 하나를 가끔 호출해요. 병렬 호출이나 스트리밍은 없어요. WebClient와 RestClient 중 무엇을 고를까요?

> [!success]- 정답과 해설
> **RestClient**. 동기 코드가 자연스럽고 리액티브 의존이 필요 없어요. WebClient는 병렬 조합(`zip`)·스트리밍·WebFlux 서버일 때 이점이 커요. MVC에서 WebClient를 쓰면 매번 `block()`해야 하고 Reactor를 배워야 해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. WebClient의 `retrieve()`와 `exchangeToMono()` 차이는요?
> `retrieve()`는 본문만 받는 간단한 방식이고, 기본 상태 처리기가 4xx/5xx를 `WebClientResponseException`(상태별 하위 클래스)으로 바꿉니다. `onStatus`로 상태별 예외를 바꿀 수 있습니다. `exchangeToMono()`는 `ClientResponse`를 직접 받아 상태·헤더에 따라 다르게 읽을 때 쓰고, 오류도 직접 처리하거나 `createError()`로 만듭니다. 옛 `exchange()`는 본문 해제 누락으로 커넥션이 샐 수 있어 5.3에서 deprecated, 7.0에서 제거됐습니다.
>
> ↳ **꼬리 질문**: 타임아웃은 어떻게 거나요? → 연결은 `ChannelOption.CONNECT_TIMEOUT_MILLIS`, 응답 대기는 Reactor Netty `responseTimeout`(읽기 사이 간격이라 스트림 중간에도 적용), 전체 상한은 Reactor `.timeout()`으로 겁니다. Boot 4에선 `spring.http.clients.connect-timeout`·`read-timeout`으로 빌더 기본값을 줄 수 있습니다.

> [!question]- Q. MVC 앱에서 WebClient를 써도 되나요?
> 됩니다. MVC 요청 스레드는 논블로킹 스레드가 아니라 `block()`이 허용되고, 여러 호출을 `Mono.zip`으로 병렬로 보낸 뒤 마지막에 `block()`하면 순차 호출보다 빠릅니다. 다만 단순한 동기 호출이면 Spring 6.1의 `RestClient`가 더 단순하고, Boot 4에서는 `WebClient.Builder` 빈을 쓰려면 `spring-boot-starter-webclient`가 필요합니다.

---

## ✅ 셀프 체크

- [ ] Boot 4에서 WebClient 빌더를 쓰는 데 필요한 의존성과 설정 이름을 안다
- [ ] `retrieve()`·`onStatus`·`exchangeToMono()`로 오류를 다룰 수 있다
- [ ] `zip`·`flatMap(…, n)`으로 병렬 호출을 조합할 수 있다
- [ ] 연결·읽기·전체 타임아웃의 차이와 `responseTimeout`의 스트림 동작을 설명할 수 있다
- [ ] 필터로 인증·추적 헤더를 붙이고, MVC에서 WebClient와 RestClient를 고를 수 있다

## 📚 참고 자료

- [Spring Framework Reference — WebClient](https://docs.spring.io/spring-framework/reference/web/webflux-webclient.html) · [Reactor Netty — HTTP Client · Timeout Configuration](https://projectreactor.io/docs/netty/release/reference/http-client.html)
- 소스 대조: `spring-webflux` 7.0.9 `DefaultWebClient`(`onStatus`는 기본 처리기 앞에 삽입) · `WebClient`, `spring-boot-webclient` 4.1.1 `WebClientAutoConfiguration`(`@Scope("prototype")`), spring-webflux 5.2.0 · 5.3.0 · 6.0.0 jar의 `exchange()`/`exchangeToMono`, `spring-boot-webclient` · `spring-boot-http-client` 4.1.1 클래스 목록과 설정 메타데이터
- 실행 확인: retrieve·exchangeToMono(B1\~B9), 병렬(P1\~P5), 타임아웃(T1\~T7), 코덱·필터·재시도(C1·C2, F1, R1·R2), 구독 전 요청 여부(L1), Boot 빌더 유무·MVC에서 block·`spring.http.clients.read-timeout`(W0·M1·W1) — Boot 4.1.1 · Reactor Netty 1.3.7 · JDK 21
- 연습 문제 1 실행 확인: (a) 313ms · (b) 771ms · (c) 262ms(재고는 `EMPTY`)
- 실행하지 않은 것: 연결 타임아웃 자체(이 환경은 응답 없는 주소도 즉시 거절), 5.7 실무 코드, OAuth2 필터

---

⬅️ 이전: [[15-10_WebFlux_컨트롤러와_함수형|15-10 WebFlux 컨트롤러와 함수형 엔드포인트]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-12_R2DBC와_리액티브_데이터|15-12 R2DBC와 리액티브 데이터]]
