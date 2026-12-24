---
id: "15-10"
title: "WebFlux 컨트롤러와 함수형 엔드포인트"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-11-11
versions: "Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/reactive, spring/web]
---

# 15-10. WebFlux 컨트롤러와 함수형 엔드포인트

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: WebFlux에서 API를 어떻게 만들고, 검증·예외·스트리밍·버전은 어떻게 다룰까?
>
> 이 장을 마치면,
> - `Mono`/`Flux`를 반환하는 **`@RestController`를** 만들고, **빈 `Mono`가 200이 되는 함정**을 피할 수 있어요
> - **`RouterFunction` · `HandlerFunction`으로** 같은 API를 함수형으로 만들고, 필터 · `onError`를 붙일 수 있어요
> - `@Valid` · `@ExceptionHandler` · **`ProblemDetail`** · **`WebExceptionHandler`의** 처리 범위를 구분할 수 있어요
> - 같은 `Flux`를 **JSON 배열 · NDJSON · SSE**로 내보낼 때 무엇이 다른지 측정값으로 설명할 수 있어요
> - Spring 7의 **API 버저닝**(`version = "1"`, `"2+"`)과 Boot 속성 `spring.webflux.apiversion.*`를 쓸 수 있어요
>
> ⏱ 45분 · 난이도 🟡 실무 · 선수 지식: [[15-09_WebFlux_아키텍처|15-09 WebFlux 아키텍처]], [[15-06_에러_처리와_재시도|15-06 에러]] · MVC는 [[06-08_응답_만들기와_ProblemDetail|06-08]] · [[06-17_함수형_엔드포인트|06-17]] · [[06-16_API_버저닝|06-16]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-11)

> **한 줄 요약**: WebFlux 컨트롤러는 MVC와 똑같이 생겼지만 **반환 타입이 `Mono`/`Flux`예요**. 프레임워크가 구독해서 응답을 써요. 같은 일을 **함수형(`RouterFunction` + `HandlerFunction`)으로도** 할 수 있고, 둘은 같은 필터 체인과 예외 처리 위에서 돌아요. 비어 있는 `Mono`는 **200 + 빈 본문**이니 `defaultIfEmpty`로 404를 정하고, 예외는 `@ExceptionHandler`(컨트롤러 안) → `WebExceptionHandler`(필터까지)로 잡고, `Flux`는 **`Accept`에 따라** JSON 배열(모아서) · NDJSON · SSE(흘려서)로 나가요.

🗺 **지금 어디쯤?** `리액티브` › `15 리액티브` › **컨트롤러와 함수형** — [[15-09_WebFlux_아키텍처|15-09]]의 `DispatcherHandler` 위에서 실제 API를 만들어요. 다음 장 [[15-11_WebClient_심화|15-11]]에서는 반대로 **호출하는 쪽**(WebClient)을 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **`HandlerFunction`** | `ServerRequest → Mono<ServerResponse>` 함수. 컨트롤러 메서드에 해당 |
| **`RouterFunction`** | 요청을 `HandlerFunction`에 연결하는 규칙(경로·메서드·헤더 조건). `@RequestMapping`에 해당 |
| **`ProblemDetail`** | RFC 9457 오류 응답 형식(`type`·`title`·`status`·`detail`·`instance`) |
| **NDJSON** | 줄마다 JSON 하나(`application/x-ndjson`). 하나씩 흘려 보낼 수 있어요 |
| **SSE** | Server-Sent Events(`text/event-stream`). `data:`·`id:`·`event:` 줄로 이벤트를 흘려 보내요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**가 WebFlux로 메뉴 API를 옮기며 겪은 일이에요.

```java
@GetMapping("/menus/{name}")
Mono<Menu> menu(@PathVariable String name) { return repo.findByName(name); }   // 없으면?
```

1. **없는 메뉴가 200** — 저장소가 빈 `Mono`를 주자 응답은 **200, 본문 없음**(5.1 M3). 앱은 "성공했는데 데이터가 없다"로 오해했어요.
2. **오류 형식이 제각각** — 검증 실패는 Boot 기본 JSON, 품절은 직접 만든 문자열, 필터에서 난 오류는 500… 클라이언트가 오류를 파싱할 수 없었어요.
3. **메뉴 목록이 다 모일 때까지 빈 화면** — `Flux<Menu>`를 반환했는데 브라우저는 마지막 항목이 나올 때까지(약 1초) 아무것도 못 받았어요(5.3: JSON 배열은 979ms에 한 번에).
4. **앱 v1과 v2가 같은 URL** — 가격 필드를 추가하자 구버전 앱이 깨졌어요.

이 장은 이 네 가지를 각각 **빈 값 처리**, **`ProblemDetail` + 예외 처리 계층**, **스트리밍 미디어 타입**, **API 버저닝**으로 풀어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> - **`@RestController`** = **메뉴판에 적힌 담당자**. "라떼 문의는 김 바리스타"처럼 어노테이션으로 연결.
> - **`RouterFunction`** = **안내 데스크 직원의 업무 수첩**. "`/fn` 으로 시작하고 JSON 원하면 → 이 함수"를 코드로 직접 적어요. 수첩 전체에 공통 규칙(필터·오류 처리)을 붙이기 쉬워요.
> - **빈 `Mono`** = 주문했는데 **빈 컵을 '완료'로 건네는 것**. "없음"이면 404라고 말해 줘야 해요.
> - **JSON 배열 vs NDJSON/SSE** = **쟁반에 다 모아 한 번에** vs **나오는 대로 한 잔씩**.
> - **API 버저닝** = 단골이 "**예전 레시피로**(v1)" 하면 그대로 만들어 주기.
>
> **비유와 실제가 다른 점**: "한 잔씩"이어도 연결은 하나예요. 서버가 `Flux` 원소마다 바로 써서(flush) 보내는 것뿐이라, 중간 프록시가 버퍼링하면 클라이언트는 여전히 한 번에 받을 수 있어요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 `Mono`/`Flux`를 반환하는 컨트롤러

| 반환 | 응답 | 5.1 |
|---|---|---|
| `Mono<T>` (값 있음) | 200 + 본문 | `{"name":"라떼","price":5000}` |
| `Mono<T>` (**비어 있음**) | **200 + 빈 본문** | `200 (본문 없음)` |
| `Mono<ResponseEntity<T>>` + `defaultIfEmpty(notFound)` | 상태·헤더 직접 | 없으면 `404` |
| `Flux<T>` | `Accept`에 따라 배열 또는 스트림(4.4) | |
| `@RequestBody Mono<T>` / `T` | 본문을 **비동기로** 디코딩 | |

- 컨트롤러 메서드는 **이벤트 루프에서** 불리고, 반환한 `Mono`를 `ResponseBodyResultHandler`가 구독해 응답을 써요([[15-09_WebFlux_아키텍처|15-09]]). 메서드 안에서 `block()`하면 안 돼요([[15-05_스케줄러와_스레드|15-05]]).
- "없으면 404"는 `Mono.justOrEmpty(…).map(ResponseEntity::ok).defaultIfEmpty(ResponseEntity.notFound().build())` 또는 `switchIfEmpty(Mono.error(new ResponseStatusException(NOT_FOUND)))`.

### 4.2 함수형 엔드포인트 — `RouterFunction` · `HandlerFunction`

```java
@Bean RouterFunction<ServerResponse> routes(MenuHandler h) {
    return RouterFunctions.route()
        .path("/fn", b -> b
            .GET("/menus/{name}", accept(MediaType.APPLICATION_JSON), h::get)     // 술어(경로 + Accept)
            .POST("/orders", h::order))
        .filter((req, next) -> { req.exchange().getResponse().getHeaders().add("X-Handled-By", "router"); return next.handle(req); })
        .onError(SoldOutException.class, (e, req) -> ServerResponse.status(CONFLICT).bodyValue("함수형 onError: " + e.getMessage()))
        .build();
}
```

| | `@RestController` | 함수형 |
|---|---|---|
| 매핑 | 어노테이션 | **코드**(`route()` 빌더, `RequestPredicates`) |
| 본문 읽기 | `@RequestBody` | `req.bodyToMono(T.class)` |
| 검증 | `@Valid` 자동 | **직접** `Validator` 호출(5.2 R3) |
| 공통 처리 | `@ControllerAdvice`, `WebFilter` | 라우터의 `filter`·`before`·`after`·`onError`, `WebFilter` |
| 장점 | 익숙함, 자동 바인딩·검증 | 라우팅이 한눈에, 리플렉션 없음, 조건 조합 자유 |

- 기본 매핑 순서는 **함수형 → `@RequestMapping` → 정적 리소스**([[15-09_WebFlux_아키텍처|15-09]] 문제 1).
- 조건이 안 맞으면(예: `Accept: text/plain`) 다음 매핑으로 넘어가 결국 **정적 리소스 404**가 돼요(5.2 R2, 406이 아님).
- ⚠️ 라우터 필터에서 **완성된 `ServerResponse`의 헤더는 바꿀 수 없어요**. `next.handle(req).doOnNext(r -> r.headers().add(…))`는 `UnsupportedOperationException` → **500**(R0). 헤더는 처리 **전에** exchange 응답에 넣거나, 핸들러에서 응답을 만들 때 넣어요.
- MVC의 함수형 엔드포인트(`WebMvc.fn`)는 같은 모양에 반환 타입만 `ServerResponse`예요([[06-17_함수형_엔드포인트|06-17]]).

### 4.3 검증과 예외 처리 — 누가 어디까지 잡나

```mermaid
flowchart LR
  F["WebFilter"] --> D["DispatcherHandler"] --> C["컨트롤러 / HandlerFunction"]
  C -- "예외" --> EH["@ExceptionHandler<br>(@ControllerAdvice)"]
  C -- "함수형 예외" --> OE["router.onError"]
  F -- "필터 예외" --> WEH["WebExceptionHandler<br>(Boot 기본: ErrorWebExceptionHandler, @Order(-1))"]
  EH -. "못 잡으면" .-> WEH
```

| 단계 | 잡는 곳 | 5.2 |
|---|---|---|
| `@Valid @RequestBody` 실패 | `WebExchangeBindException` → (기본) 400 | `{"detail":"Invalid request content.", …}` |
| 깨진 JSON | `ServerWebInputException` → 400 | `"Failed to read HTTP message"` |
| 컨트롤러의 도메인 예외 | **`@ExceptionHandler`** → `ProblemDetail` | `409 {"title":"품절","detail":"모카 품절", …}` |
| 함수형 핸들러 예외 | **`RouterFunction#onError`** | `409 함수형 onError: 모카 품절` |
| **`WebFilter`에서 난 예외** | `@ExceptionHandler`는 **못 잡음** → **`WebExceptionHandler`** | 커스텀 `@Order(-2)` 핸들러 → `403 차단됨` |

- `spring.webflux.problemdetails.enabled=true`면 Boot가 `ResponseEntityExceptionHandler`를 상속한 **`ProblemDetailsExceptionHandler`(`@Order(0)`)를** 등록해 표준 예외를 `ProblemDetail`로 바꿔요.
- ⚠️ 그래서 같은 예외(`WebExchangeBindException`)를 내 `@ControllerAdvice`에서 처리하려면 **순서를 앞으로**(`@Order(-1)`) 두거나 `ResponseEntityExceptionHandler`를 직접 상속해야 해요. 순서 없이 두면 Boot 것이 먼저 잡아 **내 핸들러가 무시돼요**(V1b → V1c에서 `errors` 필드가 나타남).
- Boot의 기본 `ErrorWebExceptionHandler`는 `@Order(-1)`이라, 그보다 먼저 처리하려면 `@Order(-2)` 이하로 등록해요.

### 4.4 스트리밍 응답 — 같은 `Flux`, 다른 `Accept`

`Flux<Menu>`(300ms 간격 3개)를 `Accept`만 바꿔 요청한 결과(5.3):

| Accept | Content-Type | 첫 데이터 도착 | 형태 |
|---|---|---|---|
| `application/json` | `application/json` | **979ms**(끝날 때 한 번에) | `[{…},{…},{…}]` 배열 하나 |
| `application/x-ndjson` | `application/x-ndjson` | **308ms** | 줄마다 JSON |
| `text/event-stream` | `text/event-stream;charset=UTF-8` | **309ms** | `data:{…}` 이벤트 |

- JSON 배열은 `[`와 `]` 사이에 모든 원소가 들어가야 하니 **다 모아서** 써요. **NDJSON·SSE는 원소마다 바로 써요**.
- SSE에 `id`·`event`·재시도 간격을 넣고 싶으면 `Flux<ServerSentEvent<T>>`(S4: `id:0⏎event:menu⏎data:{…}`). 브라우저 `EventSource`가 끊기면 `Last-Event-ID`로 이어받을 수 있어요.
- 끝없는 스트림(실시간 주문 현황)이면 SSE, 서버 간 대량 전달이면 NDJSON이 흔해요. 양방향이면 WebSocket([[15-13_SSE_WebSocket_RSocket|15-13]]).
- `WebTestClient`로 스트림을 받아 `StepVerifier`로 검증할 수 있어요(S5, [[15-08_리액티브_테스트와_디버깅|15-08]]).

### 4.5 API 버저닝 (Spring Framework 7.0)

```java
@GetMapping(path = "/menu", version = "1")  String v1() { … }
@GetMapping(path = "/menu", version = "2+") String v2() { … }   // 2 이상(기준선)
```
```properties
spring.webflux.apiversion.use.header=X-API-Version     # 헤더 · 쿼리 파라미터 · 경로 세그먼트 · 미디어 타입 파라미터 중 선택
spring.webflux.apiversion.default=1                    # 없으면 1로 (지정 안 하면 버전이 '필수')
spring.webflux.apiversion.supported=3                  # 매핑에 없는 버전도 지원 목록에
```

| 요청 | 결과(5.4) |
|---|---|
| `X-API-Version: 1` | `200 v1` |
| `X-API-Version: 2` | `200 v2+` |
| `X-API-Version: 1.5` | **400** `Invalid API version: '1.5.0'.` |
| `X-API-Version: 3` | **400** `Invalid API version: '3.0.0'.` — `2+`가 있어도 **지원 목록에 없으면 거부** |
| `supported=3` 추가 후 `3` | `200 v2+` |
| 헤더 없음 | **400** `API version is required.` |
| 헤더 없음 + `default=1` | `200 v1` |

- 지원 버전은 기본으로 **매핑에 적힌 버전들에서 자동 수집**(`detect-supported`)돼요. 그래서 `2+`라도 3은 따로 `supported`에 넣어야 해요.
- 기본값을 안 두면 **버전이 필수**가 돼요(`DefaultApiVersionStrategy`: `versionRequired = (defaultVersion == null)`). 버저닝을 켜면 **버전 없는 모든 요청**이 400이 될 수 있으니 기존 앱에 붙일 땐 `default`를 먼저 정해요.
- MVC도 같은 모델이에요([[06-16_API_버저닝|06-16]]).

---

## 5. 🟡 코드로 보기

> 실험 공통: Spring Boot 4.1.1 · Spring Framework 7.0.9 · Hibernate Validator 9.1.3 · JDK 21. `record Menu(String name, int price)`, `record OrderReq(@NotBlank String menu, @Min(1) @Max(10) int qty)`. 응답의 `timestamp`·`requestId`는 생략했어요.

### 5.1 컨트롤러 반환 — 실행해 보기

```java
@GetMapping("/{name}") Mono<ResponseEntity<Menu>> one(@PathVariable String name) {
    return Mono.justOrEmpty(MENU.get(name)).map(ResponseEntity::ok).defaultIfEmpty(ResponseEntity.notFound().build());
}
@GetMapping("/raw/{name}") Mono<Menu> raw(@PathVariable String name) { return Mono.justOrEmpty(MENU.get(name)); }
```

```
M1 Mono<ResponseEntity> 있음 = 200 {"name":"라떼","price":5000}
M2 Mono<ResponseEntity> 없음 → defaultIfEmpty(404) = 404 (본문 없음)
M3 Mono<Menu>가 비면 = 200 (본문 없음)
```

### 5.2 검증 · 예외 · 함수형 — 실행해 보기

```java
@PostMapping("/orders") Mono<String> order(@Valid @RequestBody OrderReq req) {
    if (req.menu().equals("모카")) return Mono.error(new SoldOutException("모카"));
    return Mono.just(req.menu() + " " + req.qty() + "잔 접수");
}
@RestControllerAdvice @Order(-1) class Advice {
    @ExceptionHandler(SoldOutException.class) ProblemDetail soldOut(SoldOutException e) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage()); pd.setTitle("품절"); return pd;
    }
    @ExceptionHandler(WebExchangeBindException.class) ProblemDetail invalid(WebExchangeBindException e) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "주문 내용을 확인해 주세요");
        pd.setProperty("errors", e.getFieldErrors().stream().map(f -> f.getField() + ": " + f.getDefaultMessage()).sorted().toList());
        return pd;
    }
}
@Bean @Order(-2) WebExceptionHandler blockedHandler() {                 // 필터에서 난 예외
    return (ex, err) -> err instanceof BlockedException
        ? writeText(ex, HttpStatus.FORBIDDEN, "차단됨(WebExceptionHandler)") : Mono.error(err);
}
// 함수형 핸들러의 검증
Mono<ServerResponse> order(ServerRequest req) {
    return req.bodyToMono(OrderReq.class).flatMap(o -> {
        Errors errors = new BeanPropertyBindingResult(o, "order");
        validator.validate(o, errors);
        if (errors.hasErrors()) return ServerResponse.badRequest().bodyValue(필드오류목록(errors));
        …
    });
}
```

```
V1  @Valid 실패(Boot 기본)                     = 400 {"detail":"Invalid request content.","instance":"/menus/orders","status":400,"title":"Bad Request"}
V1b @Valid 실패 + 커스텀 핸들러(순서 지정 없음)   = 400 {"detail":"Invalid request content.", …}        ← 내 핸들러가 무시됨
V1c @Valid 실패 + 커스텀 핸들러(@Order(-1))     = 400 {"detail":"주문 내용을 확인해 주세요", …,
                                                   "errors":["menu: must not be blank","qty: must be less than or equal to 10"]}
V2  @ExceptionHandler → ProblemDetail          = 409 {"detail":"모카 품절","instance":"/menus/orders","status":409,"title":"품절"}
V3  정상                                        = 200 라떼 2잔 접수
V4  깨진 JSON                                   = 400 {"detail":"Failed to read HTTP message", …}
X1  필터 예외 + 커스텀 WebExceptionHandler       = 403 차단됨(WebExceptionHandler)
R0  필터에서 완성된 ServerResponse 헤더 수정      = 500 (UnsupportedOperationException)
R1  함수형 GET                                  = 200 {"name":"라떼","price":5000} / X-Handled-By=router
R2  함수형 Accept 불일치                         = 404 {"detail":"No static resource fn/menus/%EB%9D%BC%EB%96%BC.", …}
R3  함수형 검증 실패                             = 400 ["menu: must not be blank","qty: must be greater than or equal to 1"]
R4  함수형 onError                              = 409 함수형 onError: 모카 품절
```

### 5.3 스트리밍 — 실행해 보기

```java
@GetMapping Flux<Menu> all() {
    return Flux.just(new Menu("아메리카노", 4500), new Menu("라떼", 5000), new Menu("모카", 5500)).delayElements(Duration.ofMillis(300));
}
@GetMapping("/events") Flux<ServerSentEvent<Menu>> events() {
    return all().index().map(t -> ServerSentEvent.builder(t.getT2()).id("" + t.getT1()).event("menu").build());
}
```

```
S application/json     → Content-Type=application/json 첫 줄 979ms, 끝 979ms, 줄 1개:
  [[{"name":"아메리카노","price":4500},{"name":"라떼","price":5000},{"name":"모카","price":5500}]]
S application/x-ndjson → Content-Type=application/x-ndjson 첫 줄 308ms, 끝 908ms, 줄 3개:
  [{"name":"아메리카노","price":4500}, {"name":"라떼","price":5000}, {"name":"모카","price":5500}]
S text/event-stream    → Content-Type=text/event-stream;charset=UTF-8 첫 줄 309ms, 끝 909ms, 줄 3개:
  [data:{"name":"아메리카노","price":4500}, data:{"name":"라떼","price":5000}, data:{"name":"모카","price":5500}]
S4 ServerSentEvent = id:0⏎event:menu⏎data:{"name":"아메리카노","price":4500}⏎⏎id:1⏎event:menu⏎data:{…}⏎⏎…
S5 WebTestClient + StepVerifier(NDJSON) = 통과
```

```java
// S5
FluxExchangeResult<Menu> r = client.get().uri("/menus").accept(MediaType.APPLICATION_NDJSON).exchange().returnResult(Menu.class);
StepVerifier.create(r.getResponseBody()).expectNext(new Menu("아메리카노", 4500)).expectNextCount(2).verifyComplete();
```

### 5.4 API 버저닝 — 실행해 보기

```
--spring.webflux.apiversion.use.header=X-API-Version
AV X-API-Version: 1   → 200 v1: 메뉴 이름만
AV X-API-Version: 1.5 → 400 {"detail":"Invalid API version: '1.5.0'.", …}
AV X-API-Version: 2   → 200 v2+: 메뉴 + 가격
AV X-API-Version: 3   → 400 {"detail":"Invalid API version: '3.0.0'.", …}
AV 헤더 없음           → 400 {"detail":"API version is required.", …}
AV 이상한 값 abc       → 400 {"detail":"Invalid API version: 'abc'.", …}
AV2 default=1, 헤더 없음 → 200 v1: 메뉴 이름만
AV3 supported=3 추가, X-API-Version: 3 → 200 v2+: 메뉴 + 가격
```

### 5.5 ☕ Spring Café 실무 — 주문 API 한 세트

```java
@RestController @RequestMapping("/orders")
class OrderController {
    @GetMapping("/{id}") Mono<OrderView> one(@PathVariable long id) {
        return orders.findById(id).map(OrderView::from)
            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "주문 " + id + " 없음")));   // ① 빈 값 = 404
    }
    @PostMapping Mono<ResponseEntity<OrderView>> place(@Valid @RequestBody OrderReq req) {
        return orders.place(req).map(o -> ResponseEntity.created(URI.create("/orders/" + o.id())).body(OrderView.from(o)));  // ② 201 + Location
    }
    @GetMapping(path = "/live", produces = MediaType.TEXT_EVENT_STREAM_VALUE) Flux<OrderView> live() {
        return orders.liveUpdates().map(OrderView::from);                                                     // ③ SSE
    }
}
// application.properties
// spring.webflux.problemdetails.enabled=true                                                              ④ 표준 오류 형식
// spring.webflux.apiversion.use.header=X-API-Version
// spring.webflux.apiversion.default=1                                                                     ⑤ 기존 클라이언트 보호
```

① `Mono`가 비면 **명시적으로** 404. ② 생성은 201 + `Location`. ③ `produces`로 SSE 고정. ④ 오류는 `ProblemDetail`로 통일하고, 커스텀 `@ControllerAdvice`는 `@Order`로 Boot 것보다 앞에. ⑤ 버저닝은 기본 버전부터. (`orders` 저장소 등은 설명용이라 이 블록은 실행하지 않았어요.)

> [!example] 🧪 직접 해보기
> 1. 5.3의 `all()`에 `@GetMapping(produces = MediaType.APPLICATION_NDJSON_VALUE)`를 붙이고 `Accept: application/json`으로 요청하면 무슨 상태가 오는지 확인하세요.
> 2. 5.2의 `Advice`에서 `@Order(-1)`을 지우고 V1을 다시 요청해 V1b처럼 되는지 보세요.
> 3. 버저닝을 `spring.webflux.apiversion.use.query-parameter=v`로 바꾸고 `/menu?v=2`로 요청해 보세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "값이 없는 `Mono`를 반환하면 404가 된다"
> **왜 그렇게 생각하기 쉬울까?** "없음"이니 Not Found일 것 같아요.
> ✅ **사실**: **200 + 빈 본문**이에요(M3). `defaultIfEmpty(notFound)`나 `switchIfEmpty(Mono.error(…NOT_FOUND))`로 직접 정해요.

> [!failure] ❌ 오해 2: "`@ExceptionHandler`가 모든 예외를 잡는다"
> **왜 그렇게 생각하기 쉬울까?** MVC에서 전역 예외 처리의 대명사니까요.
> ✅ **사실**: `DispatcherHandler` **안**(핸들러 실행 중) 예외만 잡아요. **`WebFilter`에서 난 예외**는 `WebExceptionHandler`가 처리해요(X1). 함수형 핸들러는 라우터의 `onError`(R4)나 `WebExceptionHandler`.

> [!failure] ❌ 오해 3: "`Flux`를 반환하면 항상 스트리밍된다"
> **왜 그렇게 생각하기 쉬울까?** `Flux`는 흐름이니까요.
> ✅ **사실**: `application/json`이면 **배열로 다 모아** 한 번에 보내요(979ms). 흘려 보내려면 **NDJSON·SSE**(308ms부터)를 요청하거나 `produces`로 고정해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 커스텀 검증 오류 형식이 적용되지 않음
> **증상**: `@ExceptionHandler(WebExchangeBindException.class)`를 만들었는데 응답은 여전히 `"Invalid request content."`.
> **원인**: `spring.webflux.problemdetails.enabled=true`로 Boot의 `ProblemDetailsExceptionHandler`(`@Order(0)`)가 먼저 잡아요(V1b).
> **해결**: 내 어드바이스에 `@Order(-1)`(V1c), 또는 `ResponseEntityExceptionHandler`를 상속한 빈을 직접 등록(그러면 Boot 것은 등록되지 않아요).

> [!warning] ⚠️ 함정 2: 라우터 필터에서 응답 헤더 수정
> **증상**: 함수형 엔드포인트 전체가 500.
> **원인**: `next.handle(req).doOnNext(r -> r.headers().add(…))` — 만들어진 `ServerResponse`의 헤더는 읽기 전용(R0).
> **해결**: 처리 전에 `req.exchange().getResponse().getHeaders()`에 넣거나, 응답 빌더 단계에서 `.header(…)`.

> [!warning] ⚠️ 함정 3: 버저닝을 켜자 모든 API가 400
> **증상**: 버전 헤더를 안 보내는 기존 앱의 모든 요청이 `API version is required.`
> **원인**: 기본 버전이 없으면 **버전이 필수**예요.
> **해결**: `spring.webflux.apiversion.default`를 먼저 정하고, 지원 버전(`supported`)을 명시해요. 버전 문자열은 `1.5` → `1.5.0`처럼 해석돼요.

**베스트 프랙티스**

- 빈 `Mono`는 **명시적으로** 404/204로.
- 오류 응답은 **`ProblemDetail`로 통일**, 커스텀 어드바이스는 `@Order`로 앞에, 필터 단계는 `WebExceptionHandler`.
- 목록은 기본 JSON, 실시간·대량은 **NDJSON/SSE**를 `produces`로 명시.
- 함수형은 라우팅을 한곳에 모으고 싶을 때, 어노테이션은 자동 바인딩·검증이 필요할 때. 섞어도 같은 경로를 겹치게 정의하지 않기.
- 테스트는 `WebTestClient` + `StepVerifier`.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스로 확인 1 — 예외 처리 순서와 Boot의 ProblemDetail 등록 (펼치기)
> - `DispatcherHandler#handleResultMono`: 어댑터 중 `DispatchExceptionHandler`(예: `RequestMappingHandlerAdapter`)가 `onErrorResume`으로 `@ExceptionHandler`를 시도해요. 여기서 처리 못 하면 바깥 `ExceptionHandlingWebHandler`의 `WebExceptionHandler` 목록으로 넘어가요([[15-09_WebFlux_아키텍처|15-09]] 계층).
> - Spring Boot `WebFluxAutoConfiguration$ProblemDetailsErrorHandlingConfiguration`: `spring.webflux.problemdetails.enabled=true`이고 `ResponseEntityExceptionHandler` 빈이 없을 때 `ProblemDetailsExceptionHandler`(`@ControllerAdvice`)를 **`@Order(0)`으로** 등록해요(4.1.1 바이트코드).
>
> 📁 `spring-webflux` 7.0.9 `DispatcherHandler` · `RequestMappingHandlerAdapter`, `spring-boot-webflux` 4.1.1 `ProblemDetailsExceptionHandler` · `WebFluxAutoConfiguration`

> [!info]- 🔬 소스로 확인 2 — API 버전 전략 (펼치기)
> - `DefaultApiVersionStrategy`(webflux `accept` 패키지, `@since 7.0`): `versionRequired = (versionRequired != null ? versionRequired : defaultVersion == null)`, 기본 버전과 "필수"는 동시에 둘 수 없어요(`Assert`). `detectSupportedVersions`가 켜져 있으면 매핑에서 찾은 버전을 지원 목록으로 써요.
> - `VersionRequestCondition`: 버전 문자열이 `+`로 끝나면 **기준선(baseline)** — 그 이상 버전과 매칭.
> - 해석기: `HeaderApiVersionResolver` · `QueryApiVersionResolver` · `PathApiVersionResolver` · `MediaTypeParamApiVersionResolver`. 오류: `MissingApiVersionException`("API version is required.") · `InvalidApiVersionException`("Invalid API version: '…'.") 모두 400.
>
> 📁 `spring-webflux` 7.0.9 `DefaultApiVersionStrategy` · `VersionRequestCondition`, `spring-web` 7.0.9 `org.springframework.web.accept`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Spring Framework 5.0 (2017) | `@RestController` + **함수형 엔드포인트**(`RouterFunctions.route(술어, 핸들러)`) | 두 가지 프로그래밍 모델 |
> | 5.1 (2018) | **`RouterFunctions.route()` 빌더** | 5.0 jar엔 없고 5.1 jar엔 있음 |
> | 6.0 (2022) | **`ProblemDetail`**(RFC 7807, 현재 9457), `ErrorResponse` | 오류 형식 표준화 |
> | Spring Boot 3.0 | `spring.webflux.problemdetails.enabled` | |
> | **7.0 (2025)** | **API 버저닝**(`version` 속성, `ApiVersionStrategy`), `ContentTooLargeException` | |
> | **Spring Boot 4.0** | `spring.webflux.apiversion.*` 속성(4.0.0 메타데이터 확인) | 설정만으로 버저닝 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 컨트롤러는 MVC 모양 + **`Mono`/`Flux` 반환**. **빈 `Mono` = 200 빈 본문**.
> - 함수형: `route().path().GET(…).filter().onError().build()`, 검증은 직접, 완성된 응답 헤더는 못 바꿈.
> - 예외: `@ExceptionHandler`(핸들러 안) → `WebExceptionHandler`(필터까지). Boot ProblemDetail 처리기는 `@Order(0)`.
> - 스트리밍: JSON 배열(모아서) vs **NDJSON·SSE(흘려서)**.
> - 버저닝: `version = "1"` / `"2+"`, `spring.webflux.apiversion.use.*` · `default` · `supported`.
> - 🔑 **한 문장 암기**: "**빈 컵은 '없음'이라고 말하고(404), 사고는 담당 구역별로(ExceptionHandler · WebExceptionHandler), 음료는 쟁반(JSON) 대신 한 잔씩(NDJSON·SSE), 단골에겐 예전 레시피(버전)로.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[15-09_WebFlux_아키텍처|15-09 계층]], [[15-06_에러_처리와_재시도|15-06 에러 연산자]], [[06-08_응답_만들기와_ProblemDetail|06-08 ProblemDetail]]
- 이 장을 기반으로 하는 개념: [[15-11_WebClient_심화|15-11 WebClient]] → [[15-13_SSE_WebSocket_RSocket|15-13 SSE·WebSocket]] → [[15-14_리액티브_보안|15-14 보안]]

---

## 11. 🏋️ 연습 문제

**문제 1. (응답 예측)** 각 요청의 상태 코드는?
- (a) `Mono<Menu>`를 반환하는 핸들러가 `Mono.empty()`를 반환
- (b) 같은 핸들러가 `Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND))`
- (c) `WebFilter`가 `Mono.error(new IllegalStateException())`를 반환, `@ExceptionHandler(IllegalStateException.class)`가 409를 주도록 있음, 다른 처리기 없음

> [!success]- 정답과 해설
> (a) **200**(빈 본문). (b) **404**. (c) **500** — 필터 예외는 `@ExceptionHandler`가 못 잡고 Boot 기본 `ErrorWebExceptionHandler`가 처리해요.

**문제 2. (버그 찾기)** 문제 세 가지는?

```java
@GetMapping("/menus")
Flux<Menu> menus() {
    List<Menu> list = repo.findAll().collectList().block();          // ①
    return Flux.fromIterable(list);
}
@GetMapping("/menus/{name}")
Mono<Menu> menu(@PathVariable String name) { return repo.findByName(name); }   // ②
@Bean RouterFunction<ServerResponse> r() {
    return route().GET("/fn/ping", q -> ok().bodyValue("pong"))
        .filter((q, next) -> next.handle(q).doOnNext(res -> res.headers().set("Cache-Control", "no-store"))).build();   // ③
}
```

> [!success]- 정답과 해설
> ① **이벤트 루프에서 `block()`** — `IllegalStateException`([[15-05_스케줄러와_스레드|15-05]] N0). `return repo.findAll();`.
> ② **없으면 200 빈 본문** — `switchIfEmpty(Mono.error(new ResponseStatusException(NOT_FOUND)))`.
> ③ **완성된 응답 헤더 수정** — `UnsupportedOperationException`으로 500(R0). `ok().header("Cache-Control", "no-store").bodyValue("pong")`나 처리 전에 exchange 헤더 설정.

**문제 3. (설계 선택)** 주방 디스플레이(브라우저)가 새 주문을 실시간으로 받아야 하고, 정산 서버는 하루치 주문 10만 건을 한 번에 가져가요. 각각 어떤 응답 형식이 좋을까요?

> [!success]- 정답과 해설
> 주방 디스플레이: **SSE**(`text/event-stream`, `Flux<ServerSentEvent<Order>>`) — 브라우저 `EventSource`로 받고, 끊기면 `Last-Event-ID`로 이어받기. 정산 서버: **NDJSON** — 서버가 모으지 않고 흘려 보내고, 받는 쪽도 `Flux<Order>`로 줄 단위 처리해 메모리가 일정해요. JSON 배열은 10만 건을 모아야 해서 양쪽 메모리 부담이 커요.

---

## 12. 🎤 면접 질문

> [!question]- Q. WebFlux의 어노테이션 컨트롤러와 함수형 엔드포인트는 어떻게 다른가요?
> 둘 다 `DispatcherHandler` 위에서 돌고 같은 `WebFilter`·코덱을 씁니다. 어노테이션 방식은 MVC와 같은 `@RequestMapping`·`@RequestBody`·`@Valid` 자동 바인딩과 검증을 제공하고, 함수형은 `RouterFunction`으로 라우팅을 코드로 조합하고 `HandlerFunction`이 `ServerRequest`를 받아 `Mono<ServerResponse>`를 돌려줍니다. 함수형은 검증을 직접 호출해야 하지만 라우팅이 한곳에 모이고 필터·`onError`를 라우터 단위로 붙이기 쉽습니다.
>
> ↳ **꼬리 질문**: WebFlux에서 예외는 어디서 처리하나요? → 핸들러 실행 중 예외는 `@ExceptionHandler`(함수형은 라우터 `onError`)로, 필터 단계를 포함한 나머지는 `WebExceptionHandler`로 처리합니다. Boot는 기본 `ErrorWebExceptionHandler`(`@Order(-1)`)와, 설정 시 `ProblemDetail`용 어드바이스(`@Order(0)`)를 등록하므로 커스텀 처리기는 순서를 앞에 둬야 합니다.

> [!question]- Q. `Flux`를 반환하면 클라이언트는 언제 데이터를 받나요?
> 미디어 타입에 따라 다릅니다. `application/json`이면 배열로 모두 모은 뒤 한 번에 쓰고, `application/x-ndjson`이나 `text/event-stream`이면 원소마다 바로 써서 클라이언트가 즉시 받습니다. 실험에서 300ms 간격 3개를 JSON으로는 979ms에, NDJSON·SSE로는 첫 원소를 308ms에 받았습니다.

---

## ✅ 셀프 체크

- [ ] `Mono`/`Flux` 반환 컨트롤러를 만들고 빈 `Mono`를 404로 바꿀 수 있다
- [ ] 같은 API를 `RouterFunction`으로 만들고 필터·`onError`를 붙일 수 있다
- [ ] `@ExceptionHandler` · `WebExceptionHandler` · Boot ProblemDetail 처리기의 범위와 순서를 설명할 수 있다
- [ ] JSON 배열 · NDJSON · SSE의 차이를 설명하고 고를 수 있다
- [ ] API 버저닝을 설정하고 400이 나는 경우를 말할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — WebFlux: Annotated Controllers · Functional Endpoints · API Versioning · Error Responses](https://docs.spring.io/spring-framework/reference/web/webflux.html)
- 소스 대조: `spring-webflux` 7.0.9 `DispatcherHandler` · `DefaultApiVersionStrategy` · `VersionRequestCondition`, `spring-web` 7.0.9 `ProblemDetail` · `org.springframework.web.accept` 예외들, `spring-boot-webflux` 4.1.1 `ProblemDetailsExceptionHandler`(바이트코드) · 설정 메타데이터(4.0.0도 비교), spring-webflux 5.0.0 · 5.1.0 jar의 `RouterFunctions.route()`
- 실행 확인: 반환 타입(M1\~M3), 검증·예외(V1\~V4, V1b, V1c, X1), 함수형(R0\~R4), 스트리밍 시간(S, S4, S5), API 버저닝(AV, AV2, AV3) — Boot 4.1.1 · JDK 21
- 연습 문제 1 실행 확인: 빈 `Mono` → 200, `ResponseStatusException(NOT_FOUND)` → 404, 같은 `IllegalStateException`이 핸들러에서 나면 `@ExceptionHandler`가 409, **필터에서 나면 500**
- 실행하지 않은 것: 5.5 주문 API(설명용), 🧪 1~3, 연습 문제 2는 위 실험 결과(M3, R0)와 15-05 N0으로 판단

---

⬅️ 이전: [[15-09_WebFlux_아키텍처|15-09 WebFlux 아키텍처]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-11_WebClient_심화|15-11 WebClient 심화]]
