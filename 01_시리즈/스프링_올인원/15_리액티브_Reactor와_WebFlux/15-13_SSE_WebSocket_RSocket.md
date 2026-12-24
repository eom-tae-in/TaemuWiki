---
id: "15-13"
title: "SSE · WebSocket · RSocket"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 심화
status: 완료
animation: 없음
star: false
verified: 2026-11-11
versions: "Spring Framework 7.0 · Spring Boot 4.1 · RSocket Java 1.1"
tags: [spring, spring/reactive, spring/web]
---

# 15-13. SSE · WebSocket · RSocket

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 서버가 먼저 보내야 하는 실시간 통신은 무엇으로 만들고, 셋은 어떻게 고를까?
>
> 이 장을 마치면,
> - `Flux` + **`Sinks`로** 여러 구독자에게 실시간 이벤트를 보내는 **SSE**를 만들고, `Last-Event-ID`·하트비트의 역할을 설명할 수 있어요
> - WebFlux **`WebSocketHandler`로** 에코·채팅(브로드캐스트)을 만들 수 있어요
> - **RSocket**의 4가지 상호작용(요청-응답 · 보내고 잊기 · 요청-스트림 · 채널)을 `@MessageMapping`으로 만들고 호출할 수 있어요
> - 클라이언트의 `take`·`limitRate`가 **네트워크 너머 서버의 `request(n)`이** 되는 것을 실행 결과로 보여줄 수 있어요
> - 상황별로 SSE · WebSocket · RSocket을 고를 수 있어요
>
> ⏱ 45분 · 난이도 🔴 심화 · 선수 지식: [[15-02_Reactive_Streams와_배압|15-02 배압]], [[15-03_Mono와_Flux|15-03 Sinks·Hot]], [[15-10_WebFlux_컨트롤러와_함수형|15-10 스트리밍 응답]] · MVC는 [[06-18_WebSocket과_STOMP|06-18 WebSocket과 STOMP]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-11)

> **한 줄 요약**: **SSE**는 HTTP 응답 하나를 열어 두고 **서버 → 클라이언트 한 방향**으로 이벤트를 흘려요(`Flux<ServerSentEvent>`). **WebSocket**은 연결 하나로 **양방향 메시지**를 주고받지만, 메시지 의미·배압·재연결은 직접 정해야 해요. **RSocket**은 그 위에 **4가지 상호작용 모델과 프레임 단위 배압(`REQUEST_N`)을** 표준으로 얹은 프로토콜이라, 클라이언트의 `take(3)`이 **서버의 `request(n)`으로** 전달돼요. 브라우저 알림은 SSE, 양방향 채팅은 WebSocket, 서비스 간 리액티브 통신은 RSocket이 기본 선택이에요.

🗺 **지금 어디쯤?** `리액티브` › `15 리액티브` › **SSE · WebSocket · RSocket** — [[15-10_WebFlux_컨트롤러와_함수형|15-10]]에서 `Flux`를 SSE로 내보내 봤죠. 이번엔 끝없는 실시간 스트림과 양방향 통신이에요. 다음 장 [[15-14_리액티브_보안|15-14]]에서 이 엔드포인트들을 보호해요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **SSE** | Server-Sent Events. `text/event-stream` 응답으로 서버가 이벤트를 계속 보내는 HTML 표준. 브라우저는 `EventSource` |
| **WebSocket** | HTTP 업그레이드로 연 **양방향** 메시지 채널(RFC 6455) |
| **RSocket** | TCP·WebSocket 위의 **리액티브 스트림 프로토콜**. 4가지 상호작용과 `REQUEST_N` 배압 |
| **`Sinks.Many`** | 코드에서 직접 신호를 밀어 넣는 **핫 발행자**([[15-03_Mono와_Flux\|15-03]]). 브로드캐스트에 써요 |
| **하트비트** | 데이터가 없을 때 보내는 빈 신호(주석 이벤트·ping). 연결 유지·끊김 감지용 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 주방 디스플레이는 새 주문을 보려고 **1초마다 폴링**했어요.

```javascript
setInterval(() => fetch('/orders/new').then(r => r.json()).then(render), 1000);
```

1. **늦고 낭비** — 주문은 최대 1초 늦게 보였고, 주문이 없을 때도 매장 수백 곳이 초당 수백 번 요청했어요.
2. **양방향이 필요해졌다** — 손님 앱과 바리스타가 "샷 추가 가능?" 같은 대화를 하려니 요청-응답으로는 어색했어요.
3. **서비스 간 스트림의 속도 문제** — 주문 서버가 정산 서버에 이벤트를 HTTP로 밀어 넣자, 정산 서버가 느려질 때 **멈추라고 말할 방법이 없었어요**.

SSE는 1을, WebSocket은 2를, RSocket은 3(네트워크 너머 배압)을 풀어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> - **폴링** = 손님이 1초마다 "제 커피 나왔어요?" 묻기.
> - **SSE** = **진동벨**. 서버(카운터)가 준비되면 울려요. 손님은 말할 수 없고 받기만. 벨이 꺼졌다 켜지면 "**마지막으로 받은 번호(Last-Event-ID)**"를 알려 이어받아요.
> - **WebSocket** = **무전기**. 양쪽이 아무 때나 말해요. 대신 "무슨 말을 어떤 형식으로"는 둘이 정해야 해요.
> - **RSocket** = **규칙이 정해진 무전 프로토콜**. "질문-답", "통보(답 없음)", "목록 보내 줘", "서로 계속 주고받기" 네 가지 대화 방식과 "**지금 3개만 보내 줘**"라는 속도 조절 신호가 표준이에요.
>
> **비유와 실제가 다른 점**: SSE·WebSocket에도 TCP 수준의 흐름 제어는 있어요. 다만 앱이 "몇 개만"이라고 **원소 단위로** 말할 수 있는 건 RSocket이에요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 SSE — `Flux` + `Sinks`로 브로드캐스트

```java
static final Sinks.Many<String> ORDERS = Sinks.many().multicast().directBestEffort();   // 주문이 생기면 tryEmitNext

@GetMapping(path = "/orders/live", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
Flux<ServerSentEvent<String>> live(@RequestHeader(name = "Last-Event-ID", required = false) String lastId) {
    Flux<ServerSentEvent<String>> orders = ORDERS.asFlux()
        .map(o -> ServerSentEvent.builder(o).id(번호(o)).event("order").build());
    Flux<ServerSentEvent<String>> heartbeat = Flux.interval(Duration.ofMillis(300))
        .map(i -> ServerSentEvent.<String>builder().comment("keep-alive").build());
    return Flux.merge(orders, heartbeat).doOnCancel(() -> log.info("연결 끊김"));
}
```

5.1 결과:
- 두 구독자가 같은 주문 42·43·44를 받았어요(멀티캐스트). 구독자 A는 **주석 이벤트(하트비트)도** 받았고, B는 데이터만 걸렀어요.
- 두 번째 구독자가 보낸 `Last-Event-ID: 41`이 서버에 도착했어요. **이어보내기는 자동이 아니에요** — 서버가 그 번호 이후를 저장소에서 꺼내 앞에 붙여야 해요(`Flux.concat(놓친것(lastId), 실시간)`).
- `directBestEffort`는 **구독자가 없으면 버려요**(`FAIL_ZERO_SUBSCRIBER`). 놓치면 안 되는 이벤트는 DB·메시지 브로커에 저장하고 SSE는 "알림 통로"로만 써요.
- **끊김 감지**: 클라이언트가 정상적으로 끊으면 하트비트가 있든 없든 서버는 **10ms 만에** `cancel`을 받았어요(5.1 E5). 하트비트가 필요한 이유는 다른 데 있어요 — **프록시·로드밸런서의 유휴 타임아웃**(데이터가 없으면 연결을 끊음)을 막고, FIN 없이 사라진 연결(네트워크 단절)을 **쓰기 실패로** 알아채기 위해서예요(이 환경에선 재현하지 않았어요).

### 4.2 WebSocket — `WebSocketHandler`

```java
@Bean HandlerMapping wsMapping() {
    Map<String, WebSocketHandler> map = Map.of(
        "/ws/echo", session -> session.send(session.receive().map(m -> session.textMessage("echo:" + m.getPayloadAsText()))),
        "/ws/chat", session -> {
            Mono<Void> in  = session.receive().map(WebSocketMessage::getPayloadAsText)
                                .doOnNext(t -> CHAT.tryEmitNext(이름(session) + ": " + t)).then();
            Mono<Void> out = session.send(CHAT.asFlux().map(session::textMessage));
            return Mono.zip(in, out).then();                      // 둘 다 끝날 때까지 세션 유지
        });
    return new SimpleUrlHandlerMapping(map, -1);                   // 어노테이션 컨트롤러보다 먼저
}
```

- 핸들러는 `Mono<Void> handle(WebSocketSession)` 하나. **`receive()`(들어오는 `Flux`)와 `send(Publisher)`(나가는 흐름)을** 조합해요. 반환한 `Mono`가 끝나면 세션이 닫혀요.
- 5.2: 에코 `[echo:라떼, echo:모카]`, 채팅은 두 사용자가 **서로의 메시지를 모두** 받았어요(`[kim: 라떼 하나요, lee: 저는 모카요]`).
- `WebSocketMessage`의 페이로드는 `DataBuffer`예요. `getPayloadAsText()`처럼 **바로 소비**하고, 나중에 쓰려면 `retain()`해야 해요(안 그러면 해제된 버퍼).
- 서버 업그레이드 전략은 서버별(`ReactorNettyRequestUpgradeStrategy`, Tomcat용 `StandardWebSocketUpgradeStrategy`, Jetty). 클라이언트는 `ReactorNettyWebSocketClient`.
- WebSocket 위에 **메시지 규약(STOMP)까지** 쓰는 MVC 방식은 [[06-18_WebSocket과_STOMP|06-18]]. WebFlux에는 STOMP 브로커 지원이 없어서 규약은 직접 정하거나 RSocket을 써요.

### 4.3 RSocket — 4가지 상호작용

```java
@Controller
class BaristaRSocket {
    @MessageMapping("menu.{name}") Mono<String> menu(@DestinationVariable String name) { … }   // 요청-응답
    @MessageMapping("order.log")   Mono<Void> log(String msg) { … }                           // 보내고 잊기
    @MessageMapping("menu.stream") Flux<String> stream() { … }                                // 요청-스트림
    @MessageMapping("chat")        Flux<String> chat(Flux<String> in) { … }                    // 채널(양방향 스트림)
}
// 클라이언트
RSocketRequester req = builder.tcp("127.0.0.1", port);         // Boot의 RSocketRequester.Builder
req.route("menu.{name}", "라떼").retrieveMono(String.class);    // 요청-응답
req.route("order.log").data("주문 7번 접수").send();             // 보내고 잊기
req.route("menu.stream").retrieveFlux(String.class);            // 요청-스트림
req.route("chat").data(Flux.just("라떼", "모카")).retrieveFlux(String.class);   // 채널
```

| 상호작용 | 요청 | 응답 | 5.3 |
|---|---|---|---|
| request-response | 1 | 1 | `라떼 5000원` |
| fire-and-forget | 1 | 없음 | `send()` 1ms에 완료, 서버는 받음 |
| request-stream | 1 | N | 아래 배압 표 |
| request-channel | N | N | `[바리스타: 라떼 접수, 바리스타: 모카 접수, 바리스타: 녹차 접수]` |

- Boot: `spring-boot-starter-rsocket` + `spring.rsocket.server.port`(TCP) 또는 `spring.rsocket.server.transport=websocket` + `mapping-path`(WebFlux 서버에 얹기).
- 인터페이스로 선언하는 클라이언트 `@RSocketExchange`(6.0+)도 있어요([[07-03_HTTP_인터페이스_클라이언트|07-03]]의 RSocket판).

### 4.4 배압이 네트워크를 넘어가는 원리

서버의 `stream()`(1,000개)에 `doOnRequest`를 달고, 클라이언트 쪽 소비 방식을 바꿔 봤어요(5.3).

| 클라이언트 | 서버가 받은 `request(n)` | 결과 |
|---|---|---|
| `take(3)` | `1`, `2`, 그리고 **cancel** | 3개만 만들고 멈춤 |
| `limitRate(5).take(12)` | `1`, `4`, `4`, `4`, **cancel** | 5개 단위로(75%마다 보충) 12개 |
| `collectList()`(무제한) | `1`, `9223372036854775806` | 사실상 무제한 → 1,000개 |

- 클라이언트의 Reactor `request(n)`이 RSocket **`REQUEST_N` 프레임**(첫 요청은 `REQUEST_STREAM` 프레임 안의 초기 n)으로 바뀌어 서버로 가고, 서버의 `Flux` 구독자가 그만큼만 `request`해요. `cancel`도 `CANCEL` 프레임으로 전달돼요. [[15-02_Reactive_Streams와_배압|15-02]]의 배압이 **프로세스 경계를 넘은** 거예요.
- SSE·WebSocket은 이런 원소 단위 신호가 없어요. 느린 클라이언트가 있으면 TCP 버퍼가 차고 서버의 쓰기가 늦어지는 **TCP 흐름 제어**만 있어서, 서버는 "몇 개 보낼지"를 모른 채 버퍼링하거나 버려야 해요(`onBackpressureDrop`·`onBackpressureLatest`).

### 4.5 고르는 기준

| | SSE | WebSocket | RSocket |
|---|---|---|---|
| 방향 | 서버 → 클라이언트 | 양방향 | 양방향 + 4가지 모델 |
| 전송 | 평범한 HTTP(프록시·인증·HTTP/2 친화) | HTTP 업그레이드 후 별도 프로토콜 | TCP · WebSocket |
| 메시지 규약 | 이벤트(`id`·`event`·`data`) | 없음(직접 정의 또는 STOMP) | 라우트 + 메타데이터 |
| 재연결 | 브라우저 `EventSource` 자동 + `Last-Event-ID` | 직접 | resume 기능(설정) |
| 원소 단위 배압 | ✗ | ✗ | ✅ `REQUEST_N` |
| 대표 용도 | 알림·대시보드·진행률·LLM 토큰 스트림 | 채팅·협업 편집·게임 | 서비스 간 스트림, 모바일-서버 양방향 |

---

## 5. 🟡 코드로 보기

> 실험 공통: Spring Boot 4.1.1(WebFlux + `spring-boot-starter-rsocket`) · RSocket Java 1.1.5 · Reactor Netty 1.3.7 · JDK 21. HTTP는 임의 포트, RSocket은 TCP 별도 포트.

### 5.1 SSE — 실행해 보기

```java
var typ = new ParameterizedTypeReference<ServerSentEvent<String>>() {};
c.get().uri("/orders/live").retrieve().bodyToFlux(typ).subscribe(…);                                   // A
c.get().uri("/orders/live").header("Last-Event-ID", "41").retrieve().bodyToFlux(typ)
    .filter(e -> e.data() != null).subscribe(…);                                                       // B
for (int i = 42; i <= 44; i++) ORDERS.tryEmitNext("주문" + i);
```

```
E1 구독자 A(heartbeat 포함) = [(comment keep-alive), order#42 주문42, order#43 주문43, order#44 주문44, (comment keep-alive)]
E2 구독자 B(데이터만) = [주문42, 주문43, 주문44]
E3 서버 로그 = [SSE 구독 시작 Last-Event-ID=null, SSE 구독 시작 Last-Event-ID=41, SSE 클라이언트 연결 끊김 감지(cancel)]
E4 구독자 없는 directBestEffort에 emit = FAIL_ZERO_SUBSCRIBER
E5 /orders/live (하트비트 있음) 클라이언트 dispose 뒤 서버 감지 = 10ms
E5 /orders/quiet(하트비트 없음) 클라이언트 dispose 뒤 서버 감지 = 10ms
```

### 5.2 WebSocket — 실행해 보기

```java
ReactorNettyWebSocketClient client = new ReactorNettyWebSocketClient();
client.execute(URI.create("ws://127.0.0.1:" + port + "/ws/echo"), session ->
    session.send(Flux.just("라떼", "모카").map(session::textMessage))
        .thenMany(session.receive().map(WebSocketMessage::getPayloadAsText).take(2).doOnNext(got::add)).then());   // W1
client.execute(URI.create("ws://…/ws/chat?kim"), s ->
    s.send(Mono.delay(Duration.ofMillis(300)).thenReturn(s.textMessage("라떼 하나요")))
     .and(s.receive().map(WebSocketMessage::getPayloadAsText).doOnNext(kim::add)));                                 // W2 (lee도 같은 방식)
```

```
W1 echo = [echo:라떼, echo:모카]
W2 채팅 브로드캐스트: 김이 받은 것 = [kim: 라떼 하나요, lee: 저는 모카요] / 이가 받은 것 = [kim: 라떼 하나요, lee: 저는 모카요]
```

### 5.3 RSocket과 네트워크 배압 — 실행해 보기

```java
@MessageMapping("menu.stream") Flux<String> stream() {
    return Flux.range(1, 1000).map(i -> "메뉴" + i)
        .doOnRequest(n -> log("서버가 받은 request(" + n + ")")).doOnCancel(() -> log("서버: cancel 받음"));
}
req.route("menu.stream").retrieveFlux(String.class).take(3);                  // R3
req.route("menu.stream").retrieveFlux(String.class).limitRate(5).take(12);    // R4
req.route("menu.stream").retrieveFlux(String.class).collectList();            // R5
```

```
R1 request-response = 라떼 5000원
R2 fire-and-forget send() 완료 1ms / 서버 = [fire-and-forget 받음: 주문 7번 접수]
R3 request-stream take(3) = [메뉴1, 메뉴2, 메뉴3] / 서버 = [서버가 받은 request(1), 서버가 받은 request(2), 서버: cancel 받음]
R4 request-stream limitRate(5).take(12) = 12개 / 서버 = [request(1), request(4), request(4), request(4), 서버: cancel 받음]
R5 request-stream 전부(collectList) = 1000개 / 서버 = [request(1), request(9223372036854775806)]
R6 request-channel = [바리스타: 라떼 접수, 바리스타: 모카 접수, 바리스타: 녹차 접수]
```

### 5.4 ☕ Spring Café 실무 — 주방 디스플레이 SSE

```java
@RestController
class KitchenStream {
    private final Sinks.Many<OrderEvent> sink = Sinks.many().multicast().directBestEffort();

    @EventListener void on(OrderPlaced e) { sink.tryEmitNext(OrderEvent.from(e)); }                 // ① 도메인 이벤트 → 싱크

    @GetMapping(path = "/kitchen/{store}/orders", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    Flux<ServerSentEvent<OrderEvent>> stream(@PathVariable long store,
                                             @RequestHeader(name = "Last-Event-ID", required = false) Long lastId) {
        Flux<OrderEvent> missed = lastId == null ? Flux.empty() : orders.findAfter(store, lastId);  // ② 놓친 것 먼저
        Flux<OrderEvent> live = sink.asFlux().filter(e -> e.store() == store)
            .onBackpressureLatest();                                                                 // ③ 느린 화면은 최신만
        Flux<ServerSentEvent<OrderEvent>> data = Flux.concat(missed, live)
            .map(e -> ServerSentEvent.builder(e).id(String.valueOf(e.id())).event("order").build());
        Flux<ServerSentEvent<OrderEvent>> ping = Flux.interval(Duration.ofSeconds(15))
            .map(i -> ServerSentEvent.<OrderEvent>builder().comment("ping").build());                 // ④ 프록시 유휴 타임아웃 방지
        return Flux.merge(data, ping);
    }
}
```

① 주문 저장 이벤트를 싱크로. ② `Last-Event-ID` 이후를 DB에서 먼저 보내 **놓친 주문 없이** 이어받기(끊긴 사이 `live`에 온 것과 겹칠 수 있으니 `id`로 중복 제거). ③ 화면이 느리면 최신 상태만. ④ 15초 하트비트. 서버가 여러 대면 싱크는 서버마다 따로라, 브로커(Redis Pub/Sub·Kafka)에서 받아 싱크로 넣어요([[17-00_메시징과_이벤트_개요|17부]]). (`orders.findAfter` 등은 설명용이라 이 블록은 실행하지 않았어요.)

> [!example] 🧪 직접 해보기
> 1. 5.1의 싱크를 `Sinks.many().replay().limit(10)`으로 바꾸고, 늦게 구독한 클라이언트가 최근 10개를 받는지 보세요.
> 2. 5.3 R3에서 `take(3)` 대신 `limitRate(2)`를 넣고 서버의 `request(n)` 순서를 예측해 확인하세요.
> 3. 5.2 채팅 핸들러의 `Mono.zip(in, out)`을 `in`만 반환하도록 바꾸면 메시지를 받을 수 있는지 확인하세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "SSE는 `Last-Event-ID`로 놓친 이벤트를 알아서 다시 보내 준다"
> **왜 그렇게 생각하기 쉬울까?** 브라우저가 재연결할 때 자동으로 그 헤더를 보내니까요.
> ✅ **사실**: 헤더는 **도착만** 해요(E3: `Last-Event-ID=41`). 그 이후 이벤트를 찾아 보내는 건 서버 코드의 몫이고, 그러려면 이벤트가 어딘가 저장돼 있어야 해요.

> [!failure] ❌ 오해 2: "WebSocket이면 배압도 된다"
> **왜 그렇게 생각하기 쉬울까?** WebFlux의 `session.receive()`가 `Flux`니까요.
> ✅ **사실**: 앱 사이에 "몇 개만"이라는 프로토콜 신호가 없어요. 느린 상대에게는 TCP 흐름 제어만 작동하고, 서버는 버퍼링·버리기 전략을 직접 정해야 해요. 원소 단위 배압이 프로토콜에 있는 건 RSocket(R3~R5)이에요.

> [!failure] ❌ 오해 3: "하트비트가 없으면 서버는 클라이언트가 떠난 걸 모른다"
> **왜 그렇게 생각하기 쉬울까?** 하트비트를 "생존 확인"으로만 생각하니까요.
> ✅ **사실**: 정상 종료(FIN)는 하트비트 없이도 바로 감지돼요(E5: 10ms). 하트비트는 **프록시 유휴 타임아웃**을 막고, FIN 없이 끊긴 연결을 **쓰기 시도로** 발견하기 위해 필요해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 프록시 뒤에서 SSE가 1분마다 끊김
> **증상**: 로컬에선 괜찮은데 운영(Nginx·ALB 뒤)에서 주문이 없을 때 연결이 끊기고 재연결이 반복돼요.
> **원인**: 프록시의 유휴 타임아웃(예: 60초)이 데이터 없는 연결을 닫아요. 버퍼링 설정이면 이벤트가 모였다가 한꺼번에 가기도 해요.
> **해결**: 타임아웃보다 짧은 **하트비트**(주석 이벤트), 프록시 버퍼링 끄기(예: `X-Accel-Buffering: no`), 프록시 읽기 타임아웃 늘리기.

> [!warning] ⚠️ 함정 2: 서버 여러 대에서 일부만 알림을 받음
> **증상**: 매장 화면 절반만 새 주문을 받아요.
> **원인**: `Sinks`는 **JVM 안의** 발행자예요. 주문을 처리한 서버에 연결된 화면만 받았어요.
> **해결**: 이벤트를 **브로커**(Redis Pub/Sub, Kafka)로 보내고 모든 서버가 구독해 각자의 싱크로 넣어요.

> [!warning] ⚠️ 함정 3: 빠른 생산자 + 느린 WebSocket 클라이언트
> **증상**: 일부 느린 모바일 클라이언트 때문에 서버 메모리가 계속 늘었어요.
> **원인**: 앱 수준 배압 없이 모든 메시지를 보내려 해 버퍼가 쌓였어요.
> **해결**: 클라이언트별 `onBackpressureLatest`·`onBackpressureDrop`·`sample`로 정책을 정하고, 원소 단위 흐름 제어가 필요하면 RSocket.

**베스트 프랙티스**

- **한 방향 알림 = SSE**(HTTP라 인증·프록시·HTTP/2 친화), 양방향 = WebSocket, 서비스 간 리액티브 스트림 = RSocket.
- 이벤트는 **저장소·브로커가 진실의 원천**, SSE/WebSocket은 전달 통로. `id` + `Last-Event-ID`로 이어받기.
- 하트비트로 프록시 타임아웃 대비, `doOnCancel`/`doFinally`로 구독 정리.
- 느린 소비자 정책(`onBackpressure*`)을 명시.
- 보안: SSE는 일반 HTTP 인증, WebSocket은 **핸드셰이크 시점**에 인증, RSocket은 setup 메타데이터 인증([[15-14_리액티브_보안|15-14]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스로 확인 1 — WebFlux의 SSE와 WebSocket (펼치기)
> - SSE는 `ServerSentEventHttpMessageWriter`가 `Flux` 원소마다 `id:`·`event:`·`data:`·`:comment` 줄을 쓰고 **원소마다 flush**해요. `Flux<String>`이어도 `text/event-stream`이면 `data:` 이벤트로 감싸요([[15-10_WebFlux_컨트롤러와_함수형|15-10]] S).
> - WebSocket은 `WebSocketHandlerAdapter`(15-09의 HandlerAdapter 목록 첫 번째)가 `HandshakeWebSocketService`로 업그레이드를 처리하고, 서버별 `RequestUpgradeStrategy`(`ReactorNettyRequestUpgradeStrategy` · `StandardWebSocketUpgradeStrategy` · `JettyCoreRequestUpgradeStrategy` 등)가 실제 업그레이드를 해요.
>
> 📁 `spring-web` 7.0.9 `ServerSentEventHttpMessageWriter`, `spring-webflux` 7.0.9 `org.springframework.web.reactive.socket.server.upgrade`

> [!info]- 🔬 소스로 확인 2 — RSocket 지원 (펼치기)
> - `RSocketRequester`는 `@since 5.2`, `RSocketRequester.Builder`의 `tcp(…)`·`websocket(…)` 같은 연결 메서드는 5.3에 추가되고 옛 `connectTcp`는 `@Deprecated(since = "5.3")`. `@RSocketExchange`(인터페이스 클라이언트)는 `@since 6.0`.
> - `@MessageMapping` 메서드는 `RSocketMessageHandler`가 라우트로 찾고, 반환 타입·파라미터(`Mono`/`Flux`)로 상호작용 모델을 정해요(파라미터가 `Flux`면 채널, 반환이 `Flux`면 스트림, `Mono<Void>`+요청 하나면 fire-and-forget 또는 request-response).
> - RSocket Java(`rsocket-core` 1.1.5)에는 `FrameType`·`RequestNFrameCodec` 등 프레임 코덱이 있고, Reactor 구독자의 `request(n)`이 `REQUEST_N` 프레임으로 인코딩돼요(R3~R5).
>
> 📁 `spring-messaging` 7.0.9 `RSocketRequester` · `service.RSocketExchange`, `rsocket-core` 1.1.5 `io.rsocket.frame`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | 2011 | WebSocket RFC 6455, SSE(HTML5 `EventSource`) | 브라우저 실시간 통신 표준 |
> | Spring Framework 5.0 (2017) | WebFlux `Flux` SSE, `WebSocketHandler` | 리액티브 실시간 엔드포인트 |
> | 5.2 (2019) · Boot 2.2 | **RSocket 지원**(`RSocketRequester`, `@MessageMapping`), `spring-boot-starter-rsocket` | |
> | RSocket Java 1.0 (2020-05) | 프로토콜 1.0 구현 GA | |
> | 5.3 (2020) | `RSocketRequester.Builder#tcp`·`websocket` | `connectTcp` deprecated |
> | 6.0 (2022) | `@RSocketExchange` 인터페이스 클라이언트 | |
> | 2025~2026 | RSocket Java 1.1.5(2025-02), Boot 4.1에도 `spring-boot-starter-rsocket` | 이 장의 기준 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **SSE** = `Flux<ServerSentEvent>`, 한 방향, `id` + `Last-Event-ID`(이어보내기는 서버 몫), 하트비트는 프록시 대비.
> - **WebSocket** = `receive()` + `send()` 조합, 양방향, 규약·배압은 직접.
> - **RSocket** = 요청-응답 · 보내고 잊기 · 스트림 · 채널, **`take`/`limitRate` → 서버의 `request(n)`**.
> - 브로드캐스트는 `Sinks`, 서버가 여러 대면 브로커.
> - 🔑 **한 문장 암기**: "**알림은 진동벨(SSE), 대화는 무전기(WebSocket), 규칙 있는 무전과 '3개만 보내'는 RSocket.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[15-02_Reactive_Streams와_배압|15-02 배압]], [[15-03_Mono와_Flux|15-03 Sinks]], [[15-10_WebFlux_컨트롤러와_함수형|15-10 스트리밍 응답]]
- 이 장을 기반으로 하는 개념: [[15-14_리액티브_보안|15-14 실시간 엔드포인트 보안]] → [[17-00_메시징과_이벤트_개요|17부 메시징(브로커)]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 서버 `stream()`이 5.3과 같을 때, 서버가 받는 `request(n)` 순서는?
- (a) `retrieveFlux(String.class).take(1)`
- (b) `retrieveFlux(String.class).limitRate(10).take(20)`

> [!success]- 정답과 해설
> (a) `request(1)` 다음 **cancel** — 첫 원소를 받자마자 `take(1)`이 취소해요.
> (b) `request(1)`, `request(9)`, `request(8)`, `request(8)`, **cancel** — 처음 10개를 1 + 9로 나눠 요청하고(RSocket 첫 프레임이 1개), 75%(8개) 소비마다 8개씩 보충, 20개째에서 취소. R4(`limitRate(5)` → 1, 4, 4, 4)와 같은 규칙이에요(실행 확인).

**문제 2. (버그 찾기)** 문제 세 가지는?

```java
static final Sinks.Many<String> sink = Sinks.many().unicast().onBackpressureBuffer();     // ①

@GetMapping(path = "/notice", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
Flux<String> notice() { return sink.asFlux(); }

void publish(String msg) { sink.tryEmitNext(msg); }                                       // ② 여러 서버 중 한 대에서 호출
// ③ 하트비트 없음, Nginx proxy_read_timeout 60s
```

> [!success]- 정답과 해설
> ① **`unicast`는 구독자 하나만** 허용해요. 두 번째 화면은 오류를 받아요. `multicast()`(또는 `replay()`)로.
> ② **싱크는 JVM 로컬** — 다른 서버에 붙은 화면은 못 받아요. 브로커로 팬아웃.
> ③ **유휴 60초에 프록시가 끊음** — 공지가 드물면 계속 끊겨요. 30초 이하 하트비트(주석 이벤트).

**문제 3. (설계 선택)** 다음에 SSE · WebSocket · RSocket 중 무엇을 고를까요?
- (A) 관리자 대시보드의 실시간 매출 그래프
- (B) 손님과 바리스타의 1:1 채팅
- (C) 주문 서비스 → 정산 서비스로 초당 수천 건 이벤트 스트림, 정산 쪽이 가끔 느려짐

> [!success]- 정답과 해설
> (A) **SSE** — 한 방향, HTTP 인증·프록시 그대로. (B) **WebSocket** — 양방향 대화(규약은 간단한 JSON). (C) **RSocket**(request-stream/channel) — 정산 쪽이 `request(n)`으로 속도를 조절할 수 있어요. 메시지 유실 방지·재처리가 더 중요하면 Kafka 같은 브로커가 더 맞을 수 있어요.

---

## 12. 🎤 면접 질문

> [!question]- Q. SSE와 WebSocket의 차이와 선택 기준은요?
> SSE는 일반 HTTP 응답을 열어 두고 서버에서 클라이언트로만 이벤트를 보내는 방식이라 프록시·인증·HTTP/2와 잘 맞고, 브라우저 `EventSource`가 재연결과 `Last-Event-ID`를 지원합니다. WebSocket은 HTTP 업그레이드 후 양방향 메시지 채널이라 채팅처럼 클라이언트도 자주 보내는 경우에 맞지만 메시지 규약과 재연결을 직접 설계해야 합니다. 알림·대시보드는 SSE, 대화형은 WebSocket을 기본으로 고릅니다.
>
> ↳ **꼬리 질문**: RSocket은 무엇이 다른가요? → TCP나 WebSocket 위에서 요청-응답, 보내고 잊기, 요청-스트림, 채널 네 가지 상호작용을 표준으로 제공하고, Reactive Streams의 `request(n)`을 `REQUEST_N` 프레임으로 전달해 네트워크 너머까지 배압이 이어집니다. 실험에서 클라이언트 `take(3)`이 서버에 `request(1)`, `request(2)`, `cancel`로 도착했습니다.

> [!question]- Q. 실시간 알림 서버를 여러 대로 확장하면 무엇을 바꿔야 하나요?
> `Sinks` 같은 인메모리 발행자는 서버마다 따로라, 이벤트를 Redis Pub/Sub이나 Kafka 같은 브로커로 발행하고 모든 서버가 구독해 자기에게 연결된 클라이언트에 보냅니다. 재연결 시 놓친 이벤트를 주려면 이벤트를 저장하고 `Last-Event-ID` 이후를 조회해 앞에 붙입니다.

---

## ✅ 셀프 체크

- [ ] `Sinks`와 `ServerSentEvent`로 브로드캐스트 SSE를 만들 수 있다
- [ ] `Last-Event-ID`와 하트비트의 실제 역할을 설명할 수 있다
- [ ] `WebSocketHandler`로 에코·채팅을 만들 수 있다
- [ ] RSocket 4가지 상호작용과 `REQUEST_N` 배압을 설명할 수 있다
- [ ] 상황별로 SSE · WebSocket · RSocket을 고를 수 있다

## 📚 참고 자료

- [Spring Framework Reference — WebFlux: WebSockets · RSocket](https://docs.spring.io/spring-framework/reference/web/webflux-websocket.html) · [RSocket](https://docs.spring.io/spring-framework/reference/rsocket.html)
- [HTML Living Standard — Server-sent events](https://html.spec.whatwg.org/multipage/server-sent-events.html) · [RSocket 프로토콜](https://rsocket.io/about/protocol)
- 소스 대조: `spring-messaging` 7.0.9 `RSocketRequester`(`@since`·`@Deprecated`) · `RSocketExchange`(`@since 6.0`), `spring-webflux` 7.0.9 `socket.server.upgrade` 클래스 목록, `rsocket-core` 1.1.5 `io.rsocket.frame`, Maven Central(`spring-boot-starter-rsocket` 2.2.0~4.1.x, rsocket-core 1.0.0 2020-05 · 1.1.5 2025-02)
- 실행 확인: SSE 멀티캐스트·하트비트·Last-Event-ID·끊김 감지(E1\~E5), WebSocket 에코·채팅(W1·W2), RSocket 4가지 상호작용과 `request(n)` 전달(R1\~R6) — Boot 4.1.1 · JDK 21
- 연습 문제 1 실행 확인: (a) `[request(1), cancel]`, (b) `[request(1), request(9), request(8), request(8), cancel]`
- 실행하지 않은 것: 프록시 유휴 타임아웃·FIN 없는 단절, 5.4 실무 코드, 🧪 1~3, RSocket resume·WebSocket 전송

---

⬅️ 이전: [[15-12_R2DBC와_리액티브_데이터|15-12 R2DBC와 리액티브 데이터 접근]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-14_리액티브_보안|15-14 리액티브 보안]]
