---
id: "15-09"
title: "WebFlux 아키텍처"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 심화
status: 완료
animation: 계획
star: true
verified: 2026-11-11
versions: "Spring Framework 7.0 · Spring Boot 4.1 · Reactor Netty 1.3"
tags: [spring, spring/reactive, spring/web]
---

# 15-09. WebFlux 아키텍처

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 요청 하나가 WebFlux 안에서 어떤 길을 지나 응답이 될까? MVC와 무엇이 같고 무엇이 다를까?
>
> 이 장을 마치면,
> - **`HttpHandler` → `WebHandler`(예외 처리 · `WebFilter`) → `DispatcherHandler`로** 이어지는 계층을 그릴 수 있어요
> - `DispatcherHandler`의 **HandlerMapping · HandlerAdapter · HandlerResultHandler** 흐름을 MVC `DispatcherServlet`과 1:1로 비교할 수 있어요
> - 같은 앱이 **Netty와 Tomcat** 위에서 모두 도는 이유(서버 어댑터)를 설명할 수 있어요
> - Netty 이벤트 루프가 **연결을 스레드에 고정**해 나눠 맡는 모습을 실행 결과로 보여줄 수 있어요
> - **코덱**(`Encoder`/`Decoder`)과 메모리 한도(256KB), Boot 4의 **`spring.http.codecs.*`** 이름 변경을 알아요
>
> ⏱ 45분 · 난이도 🔴 심화 · 선수 지식: [[15-01_왜_리액티브인가|15-01 이벤트 루프]], [[15-05_스케줄러와_스레드|15-05 스레드]] · MVC는 [[06-02_DispatcherServlet_흐름|06-02 DispatcherServlet]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-11)

> **한 줄 요약**: WebFlux는 서버(Netty·Tomcat·Jetty)를 **`HttpHandler`라는** 아주 얇은 계약 뒤에 숨기고, 그 위에 **`WebHandler` 체인**(예외 처리 → `WebFilter` → `DispatcherHandler`)을 쌓아요. `DispatcherHandler`는 MVC의 `DispatcherServlet`과 같은 역할로 **매핑 → 어댑터 → 결과 처리**를 하지만, 전부 **`Mono`로 이어진 논블로킹 파이프라인**이에요. Netty에선 **연결 하나가 이벤트 루프 스레드 하나에 고정**되고, 요청·응답 본문은 메시지 컨버터 대신 **코덱**이 스트림으로 읽고 써요.

🗺 **지금 어디쯤?** `리액티브` › `15 리액티브` › **WebFlux 아키텍처** — Reactor(15-01~15-08)를 다 봤으니 이제 그 위의 웹 프레임워크예요. 다음 장 [[15-10_WebFlux_컨트롤러와_함수형|15-10]]에서 이 구조 위에 컨트롤러와 라우터를 써요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **`HttpHandler`** | `Mono<Void> handle(요청, 응답)` 메서드 하나뿐인 **서버 추상화**. 서버별 어댑터가 이걸 불러요 |
| **`ServerWebExchange`** | 요청 + 응답 + 속성 + 세션을 묶은 객체. MVC의 `HttpServletRequest/Response` 쌍에 해당 |
| **`WebHandler` · `WebFilter`** | 교환(exchange)을 처리하는 핸들러와 그 앞의 필터. MVC의 Servlet · Filter에 해당 |
| **`DispatcherHandler`** | WebFlux의 **프런트 컨트롤러**. MVC의 `DispatcherServlet` |
| **코덱(Encoder/Decoder)** | 바이트 스트림 ↔ 객체 변환기. `HttpMessageReader`/`Writer`로 감싸 써요. MVC의 `HttpMessageConverter`에 해당 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**가 주문 알림 서버를 처음 리액티브로 만들 땐 Netty를 직접 썼어요.

```java
// Netty 직접: ChannelHandler에서 바이트를 읽고, URL을 직접 파싱하고, JSON을 직접 변환
public void channelRead(ChannelHandlerContext ctx, Object msg) { … if (uri.startsWith("/orders/")) … }
```

1. **웹 프레임워크가 없었다** — 라우팅, 경로 변수, JSON 변환, 검증, 예외 → HTTP 상태 매핑을 모두 손으로 했어요.
2. **서버에 묶였다** — Netty API로 짠 코드는 Tomcat으로 옮길 수 없었어요.
3. **MVC 경험을 못 살렸다** — 팀은 `@RestController`·필터·`@ExceptionHandler`에 익숙했는데, 전혀 다른 모델을 배워야 했어요.

WebFlux는 **서버를 `HttpHandler` 뒤로 숨기고**, MVC와 **같은 모양의 프로그래밍 모델**(`@RestController`, 필터, 예외 처리)을 **논블로킹 파이프라인 위에** 다시 만들었어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> - **서버(Netty/Tomcat)** = **건물과 출입문**. 어떤 건물이든 출입문에 **표준 주문 창구(`HttpHandler`)만** 달면 카페가 영업할 수 있어요.
> - **`WebHandler` 체인** = 창구 뒤의 **줄**: 사고 처리 담당(`WebExceptionHandler`) → 검문대들(`WebFilter`) → **주문 배분 매니저(`DispatcherHandler`)**.
> - **매니저의 세 단계** = ① 이 주문은 **누가 맡나**(HandlerMapping) ② 그 사람과 **어떻게 일하나**(HandlerAdapter) ③ 나온 결과를 **어떻게 포장하나**(HandlerResultHandler).
> - **이벤트 루프** = 홀 담당 직원 4명이 **테이블을 나눠 맡는** 방식. 한 테이블(연결)은 끝까지 같은 직원이 맡아요.
> - **코덱** = 주문서·영수증 **번역기**. 한 번에 다 읽지 않고 흘러오는 대로 번역할 수 있지만, 한 장으로 모아야 할 땐 **최대 크기(256KB)가** 있어요.
>
> **비유와 실제가 다른 점**: 매니저는 일을 "기다렸다 받는" 게 아니라 **`Mono` 파이프라인을 조립해 돌려주고** 바로 다음 이벤트로 가요. 실제 실행은 그 `Mono`가 구독될 때 일어나요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 계층 — 서버에서 컨트롤러까지

```mermaid
flowchart TB
  S["서버: Reactor Netty · Tomcat · Jetty"] --> A["서버 어댑터<br>ReactorHttpHandlerAdapter · TomcatHttpHandlerAdapter · JettyCoreHttpHandlerAdapter"]
  A --> H["HttpHandler = HttpWebHandlerAdapter<br>ServerWebExchange 생성 · 세션 · 코덱 · 관측"]
  H --> E["ExceptionHandlingWebHandler<br>WebExceptionHandler들"]
  E --> F["FilteringWebHandler<br>WebFilter 체인"]
  F --> D["DispatcherHandler"]
  D --> M["HandlerMapping"] --> AD["HandlerAdapter"] --> R["HandlerResultHandler"]
```

- 이 조립은 `WebHttpHandlerBuilder.applicationContext(ctx).build()`가 해요: `FilteringWebHandler(DispatcherHandler, 필터들)` → `ExceptionHandlingWebHandler` → `HttpWebHandlerAdapter`(5.1 A0: Boot의 `HttpHandler` 빈 = `HttpWebHandlerAdapter`).
- **스프링 부트 없이도** `RouterFunctions.toHttpHandler(라우터)` + `ReactorHttpHandlerAdapter` + `HttpServer.create().handle(…)`로 바로 띄울 수 있어요(5.4 H1). 계층이 분리돼 있다는 증거예요.

### 4.2 `DispatcherHandler` — MVC와 1:1 비교

```java
// DispatcherHandler#handle (Spring Framework 7.0.9)
return Flux.fromIterable(this.handlerMappings)
        .concatMap(mapping -> mapping.getHandler(exchange))   // ① 순서대로 매핑에 물어봄
        .next()                                               //    첫 번째 찾은 핸들러
        .switchIfEmpty(createNotFoundError())                 //    없으면 404
        .onErrorResume(ex -> handleResultMono(exchange, Mono.error(ex)))
        .flatMap(handler -> handleRequestWith(exchange, handler));   // ② 어댑터 실행 → ③ 결과 처리
```

5.1에서 Boot 기본 구성:

| 단계 | 구성(순서대로) |
|---|---|
| HandlerMapping | `RouterFunctionMapping` → `RequestMappingHandlerMapping` → `SimpleUrlHandlerMapping`(정적 리소스) |
| HandlerAdapter | `WebSocketHandlerAdapter`, `RequestMappingHandlerAdapter`, `HandlerFunctionAdapter`, `SimpleHandlerAdapter` |
| HandlerResultHandler | `ResponseEntityResultHandler`, `ServerResponseResultHandler`, `ResponseBodyResultHandler`, `ViewResolutionResultHandler` |

| | Spring MVC | Spring WebFlux |
|---|---|---|
| 프런트 컨트롤러 | `DispatcherServlet` | `DispatcherHandler` |
| 요청 표현 | `HttpServletRequest/Response` | `ServerWebExchange` |
| 필터 | Servlet `Filter`, `HandlerInterceptor` | `WebFilter` (인터셉터 없음) |
| 매핑 → 실행 | HandlerMapping → HandlerAdapter → (반환값 처리기) | HandlerMapping → HandlerAdapter → **HandlerResultHandler** |
| 본문 변환 | `HttpMessageConverter`(블로킹 `InputStream`) | **코덱**(`Decoder`/`Encoder`, `Flux<DataBuffer>`) |
| 예외 처리 | `HandlerExceptionResolver` | `WebExceptionHandler`, `@ExceptionHandler` |
| 요청 범위 저장 | `RequestContextHolder`(ThreadLocal) | exchange 속성, Reactor Context([[15-07_Context와_컨텍스트_전파\|15-07]]) |
| 서버 | 서블릿 컨테이너 | Netty, Tomcat·Jetty(서블릿/네이티브 어댑터) |

5.2의 요청 흐름: `① WebFilter(first) → ② WebFilter(second) → ③ @GetMapping 메서드 → ④ 반환값 → ⑥ WebFilter(first) 끝 onComplete`. 함수형 라우트(`/fn/menu`)도 **같은 필터 체인**을 지나요. 없는 경로는 `SimpleUrlHandlerMapping`의 정적 리소스 핸들러(`ResourceWebHandler`)가 받았다가 **404**로 끝나요.

### 4.3 서버 어댑터 — 같은 앱, 다른 서버

- `spring-boot-starter-webflux`는 기본으로 **Reactor Netty**를 써요(5.1 A0: `NettyWebServer`).
- Netty 자동 구성을 빼면 Tomcat 위에서도 돌아요(5.3 S1: `TomcatWebServer`, 스레드 `http-nio-…-exec-1`). 이때도 **WebFlux의 논블로킹 모델은 유지**되지만, 서블릿 비동기 I/O를 거치고 스레드 모델이 Tomcat 방식이에요.
- Spring Framework 7.0에서 `spring-web`의 리액티브 서버 어댑터는 `ReactorHttpHandlerAdapter` · `TomcatHttpHandlerAdapter` · `ServletHttpHandlerAdapter` · `JettyCoreHttpHandlerAdapter`예요. 6.2에 있던 **`UndertowHttpHandlerAdapter`와 서블릿 기반 `JettyHttpHandlerAdapter`는 7.0에서 빠졌어요**.

### 4.4 Netty 이벤트 루프 — 연결은 스레드에 고정된다

> [!todo] 🎬 애니메이션 계획 — `15-09-event-loop-connections.svg`
> 왼쪽에 연결 6개(손님 테이블), 오른쪽에 이벤트 루프 스레드 4개(`epoll-1`~`4`). 연결이 들어올 때마다 루프에 **차례로 배정**되는 선이 그려지고(1→4, 2→2, 3→3, 4→1, 5→4, 6→2), 각 연결에서 요청 3개가 오면 **항상 같은 루프**가 짧게 깜빡이며 처리해요. 한 루프가 블로킹(빨강)되면 그 루프에 묶인 연결 전부가 멈추는 장면으로 [[15-05_스케줄러와_스레드|15-05]]와 이어져요. 아직 제작 전이라 아래 5.5 결과로 대신해요.

- Reactor Netty의 I/O 스레드 수는 기본 **`max(CPU 수, 4)`**(`reactor.netty.ioWorkerCount`). CPU 4개인 실험 환경에선 4개(`reactor-http-epoll-1`~`4`). 리눅스에선 epoll 네이티브 전송을 써서 이름이 `epoll`, 아니면 `nio`예요.
- 새 연결은 루프에 **돌아가며 배정**되고, 그 연결의 모든 I/O 이벤트는 **그 루프 스레드 하나**가 처리해요(5.5: 연결 1의 요청 3개 → 모두 `epoll-4`, 연결 2 → 모두 `epoll-2` …).
- 그래서 한 루프가 블로킹되면 **그 루프에 배정된 모든 연결**이 멈춰요([[15-05_스케줄러와_스레드|15-05]] 5.4).

### 4.5 코덱과 메모리 한도

- 본문은 `Flux<DataBuffer>`로 흘러오고, **`HttpMessageReader`/`Writer`가** 코덱을 감싸 객체로 바꿔요. Boot 기본 읽기 코덱 13개: `ByteArray` · `ByteBuffer` · `DataBuffer` · `NettyByteBuf` · `Resource` · `String` · 폼 · 멀티파트 3종 · **`JacksonJsonDecoder`**(Jackson 3) · `Jaxb2XmlDecoder` · `String`(전체 텍스트)(5.1 C1).
- `Flux<T>`로 받으면 **스트리밍**으로 디코딩하지만, `String`·단일 객체(`Mono<T>`)로 받으려면 본문을 **메모리에 모아야** 해요. 그 한도가 **256KB**(`AbstractDataBufferDecoder.maxInMemorySize = 256 * 1024`).
- 넘으면 `DataBufferLimitException` → **413 Content Too Large**(5.1 C3, `ContentTooLargeException`, 7.0 신설).
- 한도 변경: **Boot 4는 `spring.http.codecs.max-in-memory-size`**(C5: 1MB로 바꾸자 200). Boot 3의 **`spring.codec.max-in-memory-size`는 Boot 4에서 인식되지 않아요**(C4: 여전히 413). 코드로는 `WebFluxConfigurer#configureHttpMessageCodecs`에서 `configurer.defaultCodecs().maxInMemorySize(…)`.

---

## 5. 🟡 코드로 보기

> 실험 공통: Spring Boot 4.1.1 · Spring Framework 7.0.9 · Reactor Netty 1.3.7 · JDK 21, CPU 4개. 앱에는 `WebFilter` 두 개(`@Order(1)` first, `@Order(2)` second), `@RestController`, `RouterFunction`이 있어요.

### 5.1 구성 들여다보기 — 실행해 보기

```java
DispatcherHandler dh = ctx.getBean(DispatcherHandler.class);
dh.getHandlerMappings();                                    // A1
// handlerAdapters · resultHandlers는 리플렉션으로 확인(A2·A3)
ctx.getBean(ServerCodecConfigurer.class).getReaders();       // C1
```

```
A0 웹 서버 = NettyWebServer / HttpHandler 빈 = HttpWebHandlerAdapter
A1 HandlerMapping 순서 = [RouterFunctionMapping, RequestMappingHandlerMapping, SimpleUrlHandlerMapping]
A2 HandlerAdapter = [WebSocketHandlerAdapter, RequestMappingHandlerAdapter, HandlerFunctionAdapter, SimpleHandlerAdapter]
A3 HandlerResultHandler = [ResponseEntityResultHandler, ServerResponseResultHandler, ResponseBodyResultHandler, ViewResolutionResultHandler]
A4 WebFilter 빈 = [first, second]
C1 읽기 코덱(HttpMessageReader) 13개 = [DecoderHttpMessageReader(ByteArrayDecoder), …(ByteBufferDecoder), …(DataBufferDecoder),
   …(NettyByteBufDecoder), ResourceHttpMessageReader(ResourceDecoder), …(StringDecoder), FormHttpMessageReader,
   DefaultPartHttpMessageReader, MultipartHttpMessageReader, PartEventHttpMessageReader, …(JacksonJsonDecoder),
   …(Jaxb2XmlDecoder), …(StringDecoder)]
C2 쓰기 코덱(HttpMessageWriter) 13개
C3 300KB 본문(기본 한도) = 413 {"path":"/echo","status":413,"error":"Content Too Large",…}
C4 spring.codec.max-in-memory-size=1MB(Boot 3 이름) = 413
C5 spring.http.codecs.max-in-memory-size=1MB(Boot 4 이름) = 200 받은 크기 307200
```

### 5.2 요청 흐름 — 실행해 보기

```java
@Bean @Order(1) WebFilter first() {
    return (ex, chain) -> { TRACE.add("① WebFilter(first) 들어감 @" + th());
        return chain.filter(ex).doFinally(s -> TRACE.add("⑥ WebFilter(first) 끝 " + s + " / 매칭 핸들러=" + handlerOf(ex))); };
}
@GetMapping("/menu") Mono<String> menu() { TRACE.add("③ @GetMapping 메서드 @" + th()); return Mono.just("메뉴")…; }
RouterFunctions.route().GET("/fn/menu", req -> …ServerResponse.ok().bodyValue("함수형 메뉴")).build();
```

```
F1 /menu = [① WebFilter(first) 들어감 @reactor-http-epoll-2, ② WebFilter(second) 들어감, ③ @GetMapping 메서드 @reactor-http-epoll-2,
            ④ 반환값 생성, ⑥ WebFilter(first) 끝 onComplete / 매칭 핸들러=HandlerMethod]
F2 /fn/menu = [① … @reactor-http-epoll-3, ② …, ③ HandlerFunction @reactor-http-epoll-3, ⑥ … onComplete / 매칭 핸들러=HandlerFunction(람다)]
F3 /nope 상태=404 = [① …, ② …, ⑥ WebFilter(first) 끝 onError / 매칭 핸들러=ResourceWebHandler]
```

`doFinally`가 컨트롤러 **뒤에** 찍힌 것에 주목하세요. 필터는 `chain.filter(ex)`가 돌려준 `Mono`에 연산자를 붙이는 방식이라, "이후 처리"도 파이프라인으로 표현해요(MVC 필터의 `chain.doFilter` 뒤 코드와 같은 자리).

### 5.3 같은 앱을 Tomcat에서 — 실행해 보기

```
--spring.autoconfigure.exclude=org.springframework.boot.reactor.netty.autoconfigure.NettyReactiveWebServerAutoConfiguration
S1 Netty 제외 → 웹 서버 = TomcatWebServer / 같은 컨트롤러가 도는 스레드 = http-nio-auto-1-exec-1
```

### 5.4 스프링 부트 없이 `HttpHandler` — 실행해 보기

```java
RouterFunction<ServerResponse> route = RouterFunctions.route()
    .GET("/hello", r -> ServerResponse.ok().bodyValue("스프링 부트 없이 @" + th())).build();
HttpHandler handler = RouterFunctions.toHttpHandler(route);
DisposableServer server = HttpServer.create().port(0).handle(new ReactorHttpHandlerAdapter(handler)).bindNow();
```

```
H1 HttpHandler + Reactor Netty 직접 = 스프링 부트 없이 @reactor-http-epoll-2 / HttpHandler = HttpWebHandlerAdapter
```

### 5.5 이벤트 루프와 연결 — 실행해 보기

```java
// 소켓 하나(연결 하나)로 GET /where 를 3번 보내고, 응답(처리한 스레드 이름)을 모음
for (int c = 1; c <= 6; c++) System.out.println("연결 " + c + " → " + overOneConnection(port, 3));
```

```
E1 연결 1 → [reactor-http-epoll-4, reactor-http-epoll-4, reactor-http-epoll-4]
E1 연결 2 → [reactor-http-epoll-2, reactor-http-epoll-2, reactor-http-epoll-2]
E1 연결 3 → [reactor-http-epoll-3, reactor-http-epoll-3, reactor-http-epoll-3]
E1 연결 4 → [reactor-http-epoll-1, reactor-http-epoll-1, reactor-http-epoll-1]
E1 연결 5 → [reactor-http-epoll-4, reactor-http-epoll-4, reactor-http-epoll-4]
E1 연결 6 → [reactor-http-epoll-2, reactor-http-epoll-2, reactor-http-epoll-2]
```

### 5.6 ☕ Spring Café 실무 — 계층별로 어디에 무엇을 두나

```java
@Configuration
class CafeWebConfig implements WebFluxConfigurer {
    @Override public void configureHttpMessageCodecs(ServerCodecConfigurer c) {
        c.defaultCodecs().maxInMemorySize(1024 * 1024);                    // ① 큰 주문서 업로드 허용(1MB)
    }
    @Bean @Order(-1) WebFilter requestLog() {                                // ② 모든 요청: 필터
        return (ex, chain) -> {
            long t0 = System.nanoTime();
            return chain.filter(ex).doFinally(s -> log.info("{} {} {}ms", ex.getRequest().getPath(),
                ex.getResponse().getStatusCode(), (System.nanoTime() - t0) / 1_000_000));
        };
    }
}
@RestControllerAdvice class CafeErrors {                                     // ③ 컨트롤러 예외: @ExceptionHandler (15-10)
    @ExceptionHandler(SoldOutException.class) ProblemDetail soldOut(SoldOutException e) { … }
}
```

① 본문 크기 한도는 코덱에서(또는 `spring.http.codecs.max-in-memory-size`). ② 공통 로깅·추적 ID·인증은 `WebFilter`. ③ 컨트롤러 예외는 `@ExceptionHandler`, 필터 단계 예외까지 잡으려면 `WebExceptionHandler`([[15-10_WebFlux_컨트롤러와_함수형|15-10]]). (`SoldOutException` 등은 설명용이라 이 블록은 실행하지 않았어요.)

> [!example] 🧪 직접 해보기
> 1. 5.2의 `first` 필터 `@Order`를 `second`보다 크게 바꾸고 흐름 순서를 확인하세요.
> 2. `-Dreactor.netty.ioWorkerCount=2`로 실행해 5.5에서 연결이 두 스레드에만 배정되는지 보세요.
> 3. `@RequestBody Flux<String>`(줄 단위 스트림)으로 300KB를 받으면 413이 나는지 확인하세요. 모으지 않으면 한도에 걸리지 않아요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "WebFlux = Netty"
> **왜 그렇게 생각하기 쉬울까?** 기본 서버가 Netty고, 스레드 이름도 `reactor-http-…`니까요.
> ✅ **사실**: WebFlux는 `HttpHandler` 위의 프레임워크라 Tomcat·Jetty에서도 돌아요(5.3). 반대로 Netty는 WebFlux 없이도 쓰여요(5.4는 Boot 없이 Reactor Netty만).

> [!failure] ❌ 오해 2: "WebFlux에도 `HandlerInterceptor`가 있다"
> **왜 그렇게 생각하기 쉬울까?** MVC와 구조가 거의 같으니까요.
> ✅ **사실**: WebFlux는 인터셉터가 없고 **`WebFilter`로** 해요. 매칭된 핸들러가 필요하면 필터의 `doFinally`/이후 단계에서 exchange 속성(`BEST_MATCHING_HANDLER_ATTRIBUTE`)을 읽어요(5.2).

> [!failure] ❌ 오해 3: "Boot 3에서 쓰던 `spring.codec.max-in-memory-size`를 그대로 쓰면 된다"
> **왜 그렇게 생각하기 쉬울까?** 오류 없이 시작되니까요.
> ✅ **사실**: Boot 4에선 **`spring.http.codecs.max-in-memory-size`예요**. 옛 이름은 조용히 무시돼 여전히 413이에요(C4·C5).

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 큰 JSON 업로드가 413
> **증상**: 메뉴 일괄 등록 API가 300KB부터 413 Content Too Large.
> **원인**: 단일 객체로 받으면 본문을 메모리에 모으는데, 기본 한도 256KB.
> **해결**: 꼭 필요한 만큼 한도를 올리거나(`spring.http.codecs.max-in-memory-size`), `Flux<T>`(NDJSON)로 **스트리밍** 수신. 한도를 무작정 키우면 동시 업로드 시 메모리가 위험해요.

> [!warning] ⚠️ 함정 2: WebFlux와 MVC 스타터를 같이 넣고 MVC로 뜸
> **증상**: WebFlux 코드인데 스레드가 `http-nio-…`이고 `Mono` 반환이 서블릿 비동기로 처리돼요.
> **원인**: 두 스타터가 모두 있으면 Boot는 **서블릿(MVC) 앱**으로 시작해요.
> **해결**: 하나만 두거나 `spring.main.web-application-type=reactive`를 명시. (이 장 실험도 그래서 명시했어요.)

> [!warning] ⚠️ 함정 3: 필터에서 이후 처리를 동기 코드로
> **증상**: 응답 시간 로그가 항상 0ms예요.
> **원인**: `chain.filter(ex)` 호출 **직후** 시간을 쟀어요. 그 시점엔 파이프라인을 **조립만** 했을 뿐 실행 전이에요.
> **해결**: `chain.filter(ex).doFinally(…)`처럼 **연산자로** 이후 처리를 붙여요(5.2·5.6).

**베스트 프랙티스**

- 계층을 기억: **서버 어댑터 → `HttpHandler` → 예외 처리 → `WebFilter` → `DispatcherHandler`**.
- 공통 처리는 `WebFilter`, 이후 처리는 `doFinally`/`then` 연산자로.
- 본문 크기·코덱 설정은 Boot 4 이름(`spring.http.codecs.*`)으로.
- 이벤트 루프 수는 기본값(`max(CPU, 4)`)을 믿고, 블로킹은 루프 밖으로([[15-05_스케줄러와_스레드|15-05]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스로 확인 1 — `HttpHandler` 조립과 디스패치 (펼치기)
> - `WebHttpHandlerBuilder#build()`: `new FilteringWebHandler(webHandler, filters)` → `new ExceptionHandlingWebHandler(decorated, exceptionHandlers)` → `new HttpWebHandlerAdapter(decorated)` + 세션 관리자 · 코덱 · 로케일 · forwarded 헤더 · 관측 설정.
> - `DispatcherHandler#handle`: CORS 프리플라이트 처리 → `Flux.fromIterable(handlerMappings).concatMap(getHandler).next()` → 없으면 `ResponseStatusException(NOT_FOUND)` → `handleRequestWith`(어댑터 → 결과 처리기). 어댑터 중 `DispatchExceptionHandler`(예: `RequestMappingHandlerAdapter`)가 `@ExceptionHandler`를 처리해요.
>
> 📁 `spring-web` 7.0.9 `WebHttpHandlerBuilder`, `spring-webflux` 7.0.9 `DispatcherHandler`

> [!info]- 🔬 소스로 확인 2 — 본문 한도와 413 (펼치기)
> - `AbstractDataBufferDecoder`: `maxInMemorySize = 256 * 1024`. 모아야 하는 디코딩(`decodeToMono`)에서 넘으면 `DataBufferLimitException`.
> - `AbstractMessageReaderArgumentResolver#handleReadError`: `DataBufferLimitException` → **`ContentTooLargeException`**(413, `@since 7.0`), `DecodingException` → `ServerWebInputException`(400). 6.2의 `PayloadTooLargeException`은 7.0에서 deprecated.
> - Boot 4.1 설정 메타데이터: `spring-boot-http-codec` 모듈의 `spring.http.codecs.max-in-memory-size`. Boot 3.5 `spring-boot-autoconfigure`에는 `spring.codec.max-in-memory-size`가 있고 4.1 메타데이터에는 없어요.
>
> 📁 `spring-core` 7.0.9 `AbstractDataBufferDecoder`, `spring-webflux` 7.0.9 `AbstractMessageReaderArgumentResolver`, `spring-web` 7.0.9 `ContentTooLargeException` · `PayloadTooLargeException`, Boot 3.5.0 · 4.1.1 설정 메타데이터

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Spring Framework 5.0 (2017) | **WebFlux 도입**: `HttpHandler`, `DispatcherHandler`, 함수형 라우터 | MVC와 나란한 두 번째 웹 스택 |
> | 5.x~6.x | Netty · Undertow · Tomcat · Jetty 어댑터 | |
> | 6.2 (2024) | `PayloadTooLargeException`(413) | |
> | **7.0 (2025)** | **Undertow 어댑터 제거, 서블릿 기반 `JettyHttpHandlerAdapter` 제거**(`JettyCoreHttpHandlerAdapter`만), `ContentTooLargeException`, Jackson 3 코덱(`JacksonJsonDecoder`) | 서버 선택지 정리 |
> | **Spring Boot 4.0** | 코덱 속성 `spring.codec.*` → **`spring.http.codecs.*`**, 모듈 분리(`spring-boot-webflux`, `spring-boot-reactor-netty`, `spring-boot-http-codec`) | 자동 구성 클래스 위치도 바뀜 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **서버 어댑터 → `HttpHandler`(`HttpWebHandlerAdapter`) → `WebExceptionHandler` → `WebFilter` → `DispatcherHandler`**.
> - `DispatcherHandler` = MVC `DispatcherServlet`: **Mapping → Adapter → ResultHandler**, 전부 `Mono` 파이프라인.
> - 기본 매핑 순서: **함수형 라우터 → `@RequestMapping` → 정적 리소스**.
> - Netty 이벤트 루프 `max(CPU, 4)`개, **연결은 루프 하나에 고정**.
> - 코덱 한도 **256KB → 413**, Boot 4는 **`spring.http.codecs.max-in-memory-size`**.
> - 🔑 **한 문장 암기**: "**어느 건물이든 표준 창구(HttpHandler)만 달면 영업 — 줄은 사고처리 → 검문대(WebFilter) → 배분 매니저(DispatcherHandler), 테이블은 끝까지 같은 직원(이벤트 루프)이.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[15-01_왜_리액티브인가|15-01 이벤트 루프]], [[06-02_DispatcherServlet_흐름|06-02 DispatcherServlet]], [[15-05_스케줄러와_스레드|15-05 루프 블로킹]]
- 이 장을 기반으로 하는 개념: [[15-10_WebFlux_컨트롤러와_함수형|15-10 컨트롤러·라우터·예외 처리]] → [[15-11_WebClient_심화|15-11 WebClient]] → [[15-14_리액티브_보안|15-14 WebFilter 기반 보안]]

---

## 11. 🏋️ 연습 문제

**문제 1. (흐름 예측)** `RouterFunction`이 `GET /menu`를, `@RestController`도 `@GetMapping("/menu")`를 가지고 있어요. Boot 기본 구성에서 어느 쪽이 응답할까요?

> [!success]- 정답과 해설
> **`RouterFunction`**. 기본 HandlerMapping 순서가 `RouterFunctionMapping` → `RequestMappingHandlerMapping`이고(A1), `DispatcherHandler`는 `concatMap(…).next()`로 **처음 찾은 핸들러**를 써요. 같은 경로를 두 방식으로 정의하지 않도록 해요.

**문제 2. (버그 찾기)** 이 필터의 문제는?

```java
@Bean WebFilter timing() {
    return (ex, chain) -> {
        long t0 = System.nanoTime();
        Mono<Void> result = chain.filter(ex);
        log.info("{}ms", (System.nanoTime() - t0) / 1_000_000);       // 항상 0ms
        return result;
    };
}
```

> [!success]- 정답과 해설
> `chain.filter(ex)`는 **파이프라인을 조립해 돌려줄 뿐** 아직 실행 전이에요. 로그가 실행 전에 찍혀요. `return chain.filter(ex).doFinally(s -> log.info(…))`처럼 연산자로 붙여요(5.2·함정 3).

**문제 3. (설계 선택)** CSV 주문 파일(최대 20MB)을 업로드받아 줄마다 처리해야 해요. 어떻게 받을까요? (A) `@RequestBody String` + 한도 20MB (B) `@RequestBody Flux<String>` 또는 `Flux<DataBuffer>`로 스트리밍 (C) 멀티파트로 받고 `Part#content()` 스트림 처리

> [!success]- 정답과 해설
> **(B) 또는 (C)**. 한 번에 모으지 않으니 256KB 한도에 걸리지 않고 메모리도 일정해요. (A)는 동시 업로드 수 × 20MB 메모리를 쓰고, 한도를 키워야 해요. 파일 업로드 UI라면 (C)가 자연스러워요.

---

## 12. 🎤 면접 질문

> [!question]- Q. WebFlux의 요청 처리 흐름을 MVC와 비교해 설명해 주세요.
> 서버 어댑터가 서버별 요청을 `HttpHandler`로 넘기면, `HttpWebHandlerAdapter`가 `ServerWebExchange`를 만들고 `WebExceptionHandler` → `WebFilter` 체인 → `DispatcherHandler` 순으로 처리합니다. `DispatcherHandler`는 MVC의 `DispatcherServlet`처럼 HandlerMapping으로 핸들러를 찾고, HandlerAdapter로 실행하고, HandlerResultHandler로 반환값을 응답에 씁니다. 차이는 전 과정이 `Mono` 파이프라인으로 연결된 논블로킹이라는 점, 인터셉터 대신 `WebFilter`, 메시지 컨버터 대신 스트리밍 코덱, ThreadLocal 대신 exchange 속성과 Reactor Context를 쓴다는 점입니다.
>
> ↳ **꼬리 질문**: Netty의 이벤트 루프는 요청을 어떻게 나눠 처리하나요? → Reactor Netty는 기본적으로 `max(CPU, 4)`개의 루프 스레드를 두고, 새 연결을 루프에 차례로 배정합니다. 한 연결의 이벤트는 항상 같은 루프가 처리하므로 루프 하나가 블로킹되면 그 루프의 모든 연결이 멈춥니다.

> [!question]- Q. WebFlux에서 413 Content Too Large는 왜 나나요?
> 단일 객체나 `String`으로 본문을 받으면 코덱이 본문을 메모리에 모으는데, 기본 한도가 256KB라 넘으면 `DataBufferLimitException`이 나고 7.0에선 `ContentTooLargeException`(413)으로 바뀝니다. Boot 4에서는 `spring.http.codecs.max-in-memory-size`로 한도를 바꾸거나, 큰 본문은 `Flux`로 스트리밍해 받습니다.

---

## ✅ 셀프 체크

- [ ] 서버 어댑터부터 컨트롤러까지 계층을 그릴 수 있다
- [ ] `DispatcherHandler`의 세 단계와 기본 구성 순서를 말할 수 있다
- [ ] MVC와 WebFlux의 대응 개념(필터·인터셉터·컨버터·코덱·예외 처리)을 비교할 수 있다
- [ ] 이벤트 루프가 연결을 스레드에 고정하는 방식과 그 결과를 설명할 수 있다
- [ ] 코덱 메모리 한도와 Boot 4 속성 이름을 안다

## 📚 참고 자료

- [Spring Framework Reference — WebFlux: Overview · Reactive Core · DispatcherHandler](https://docs.spring.io/spring-framework/reference/web/webflux.html)
- [Reactor Netty Reference — HTTP Server](https://projectreactor.io/docs/netty/release/reference/http-server.html)
- 소스 대조: `spring-webflux` 7.0.9 `DispatcherHandler` · `AbstractMessageReaderArgumentResolver`, `spring-web` 7.0.9 `WebHttpHandlerBuilder` · `http.server.reactive` 어댑터 목록 · `ContentTooLargeException`, `spring-web` 6.2.0 jar의 어댑터 목록, `spring-core` 7.0.9 `AbstractDataBufferDecoder`, `reactor-netty-core` 1.3.7 `LoopResources`, Boot 3.5.0 · 4.1.1 설정 메타데이터
- 실행 확인: 연습 문제 1(같은 경로면 `RouterFunction`이 응답), 구성(A0~A4), 요청 흐름(F1~F3), 코덱과 한도(C1~C5), Tomcat 위 WebFlux(S1), Boot 없는 HttpHandler(H1), 연결별 이벤트 루프(E1) — Boot 4.1.1 · JDK 21
- 실행하지 않은 것: Jetty 위 WebFlux, 5.6 설정 예시, 🧪 1~3

---

⬅️ 이전: [[15-08_리액티브_테스트와_디버깅|15-08 리액티브 테스트와 디버깅]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-10_WebFlux_컨트롤러와_함수형|15-10 WebFlux 컨트롤러와 함수형 엔드포인트]]
