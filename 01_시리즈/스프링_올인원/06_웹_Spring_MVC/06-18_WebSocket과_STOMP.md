---
id: "06-18"
title: "WebSocket과 STOMP"
part: "06 Spring Web MVC"
track: "웹"
type: chapter
level: 실무
status: 완료
animation: 계획
star: false
verified: 2026-11-05
versions: "Spring Framework 7.0 · Spring Boot 4.1 (예제는 Boot 4.1.1 · JDK 21에서 실행 확인)"
tags: [spring, spring/web]
---

# 06-18. WebSocket과 STOMP

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 실시간 양방향 통신(채팅·주문 알림)을 스프링으로 만들려면?
>
> 이 장을 마치면,
> - 폴링·롱폴링·SSE·WebSocket의 차이를 말하고 상황에 맞는 방식을 **고를 수 있어요**
> - HTTP `Upgrade` 핸드셰이크(101)와 저수준 `WebSocketHandler` API를 **설명할 수 있어요**
> - `/app`·`/topic`·`/queue`·`/user` 목적지를 나누고 `@MessageMapping`·`@SendTo`·`SimpMessagingTemplate`으로 주문 알림판을 **만들 수 있어요**
> - 핸드셰이크 인증·`ChannelInterceptor`·메시지 인가와 하트비트·메시지 크기 제한을 **설정할 수 있어요**
> - 서버가 여러 대일 때 사라지는 메시지를 외부 브로커 릴레이로 **고칠 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[01-09_HTTP_핵심|01-09 HTTP 핵심]], [[06-15_비동기_요청_처리|06-15 비동기 요청 처리(SSE)]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: WebSocket은 HTTP 요청 한 번을 `101 Switching Protocols`로 바꿔 연결 하나로 양쪽이 **아무 때나** 말하게 해요. 그 위에 STOMP를 얹으면 "목적지"와 "구독"이 생겨, 스프링이 `/app`은 컨트롤러로, `/topic`·`/queue`는 브로커로 보내 구독자 모두에게 퍼뜨려요.

🗺 **지금 어디쯤?** `웹` › `06 Spring Web MVC` › **WebSocket과 STOMP** — 앞 장에서 함수로 라우팅하는 함수형 엔드포인트를 봤어요. 이 장은 **연결을 열어 둔 채 양쪽이 말하는** 통신을 다뤄요(서버 → 브라우저 한 방향 푸시인 SSE는 [[06-15_비동기_요청_처리|06-15]]). 다음 장에서는 HTTP로 돌아와 **REST API 설계**를 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **WebSocket** | TCP 연결 하나로 양쪽이 **동시에, 아무 때나** 메시지를 보내는(전이중, full-duplex) 프로토콜. RFC 6455, `ws://`·`wss://` |
| **핸드셰이크(handshake)** | WebSocket을 여는 첫 HTTP 요청. `Upgrade: websocket`을 보내고 `101 Switching Protocols`를 받으면 WebSocket이 돼요 |
| **서브프로토콜(sub-protocol)** | WebSocket 위 메시지의 **모양과 뜻**을 정한 약속. `Sec-WebSocket-Protocol`로 골라요 |
| **STOMP** | Simple Text Oriented Messaging Protocol. `CONNECT`·`SUBSCRIBE`·`SEND`·`MESSAGE` 명령과 헤더로 된 **텍스트 프레임** 규약 |
| **목적지(destination)** | 메시지의 주제이자 받을 곳을 나타내는 문자열. 예: `/topic/orders` |
| **메시지 브로커(message broker)** | 구독 명단을 들고 목적지에 온 메시지를 **구독자 모두에게** 나눠 주는 중개자 |
| **심플 브로커 / 브로커 릴레이** | 스프링 안의 메모리 브로커 / RabbitMQ 같은 **외부 브로커**로 중계하는 방식 |
| **사용자 목적지(user destination)** | `/user/…` 목적지. **그 사용자의 세션 전용** 목적지로 바뀌어요 |
| **하트비트(heartbeat)** | 보낼 게 없어도 "살아 있어요"를 주고받아 **죽은 연결**을 찾는 신호 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ Spring Café에는 픽업대 **전광판**, 바리스타의 **주문 처리 앱**, 손님의 **내 주문** 화면이 있어요. 바리스타가 "7번 READY"를 누르면 전광판과 7번 손님에게 **바로** 떠야 해요.

| 방식 | 어떻게 | 방향 | 한계 |
|---|---|---|---|
| **폴링** | 몇 초마다 "바뀐 거 있어요?" | 클라이언트 → 서버 | 주기만큼 늦고 대부분 "없어요" |
| **롱폴링** | 바뀔 때까지 응답을 붙잡음(`DeferredResult`) | 클라이언트 → 서버 | 응답 한 번마다 다시 요청 |
| **SSE** | 응답 하나로 이벤트를 여러 번(`SseEmitter`) | **서버 → 클라이언트만** | 보내기는 별도 HTTP 요청 |
| **WebSocket** | 연결 하나로 양쪽이 아무 때나 | **양방향** | 프록시 설정 필요, 메시지 의미는 직접 |

롱폴링과 SSE는 [[06-15_비동기_요청_처리|06-15]]에서 만들었어요. 서버가 **알리기만** 하면 SSE로 충분하지만, 바리스타 앱이 상태 변경마다 POST를 따로 보내고 손님과 채팅까지 하려면 두 갈래를 엮어야 해요. 레퍼런스도 "낮은 지연·높은 빈도·많은 양이 **함께**"일 때 WebSocket을 권해요.

그런데 WebSocket은 **바이트를 나르는 파이프**일 뿐이에요. "전광판과 7번 손님만 받아라" 같은 규칙이 없어서, 메시지 형식·세션 목록·구독자 맵·방송 반복문을 프로젝트마다 다시 짜요(5.1).

**해결 아이디어**: 메시지 형식은 표준 **STOMP**에, 구독과 배달은 **브로커**에 맡기자. 스프링이 STOMP 프레임을 `Message`로 바꿔 **`@MessageMapping` 컨트롤러**로 보내 주니, HTTP 컨트롤러처럼 실시간 기능을 짤 수 있어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> WebSocket은 카운터와 테이블 사이에 깐 **인터폰**이에요. "인터폰으로 바꿔도 될까요?"(핸드셰이크)에 승낙(101)을 받으면, 그 뒤로는 **양쪽 누구든 먼저** 말해요. 혼란을 막으려고 **무전 규칙**(STOMP)을 정해요. "채널 `/topic/orders` 듣겠습니다"(SUBSCRIBE), "주방, 7번 READY로 바꿔 주세요"(SEND).
> - `/app/…`은 **주방 담당자**(`@MessageMapping` 컨트롤러)에게 가요.
> - `/topic/…`은 **방송실**(브로커)이 채널별 청취자 명단을 보고 **모두에게** 내보내요([[03-03_애플리케이션_이벤트|03-03]]의 '매장 방송'이 손님 휴대폰까지 닿는 셈).
> - `/user/…`는 그 손님의 **개인 진동벨**로만 가요.
> - 지점(서버)이 여럿이면 본사 **중앙 방송국**(RabbitMQ, 브로커 릴레이)이 모든 지점에 같은 방송을 내보내요.
>
> **비유와 실제가 다른 점**: 인터폰은 끊기면 바로 알지만, WebSocket은 조용히 끊기면 **하트비트 없이는 모를** 수 있어요. 방송실 명단은 **서버 메모리**에만 있어 재시작하면 사라지고 클라이언트가 다시 구독해야 해요. 심플 브로커는 저장하지 않아 **구독 전에 나간 방송은 못 들어요**.

---

## 4. 🟢 핵심 개념과 동작 원리

> [!todo] 🎬 애니메이션 계획 — `06-18-stomp-broadcast.svg`
> 클라이언트들이 브로커의 토픽을 구독하고, 한 메시지가 구독자 모두에게 퍼지는 장면이에요. 아래 단계 설명이 그림의 각 장면과 1:1로 대응해요.

5.2의 실행을 따라가요. 전광판·손님(taein)·바리스타가 접속해 있어요.

1. **핸드셰이크** — 각 클라이언트가 `GET /ws`에 `Upgrade: websocket`을 붙여 보내고 `101`을 받아요. 연결이 열린 채 남아요.
2. **CONNECT** — STOMP `CONNECT`를 보내면 서버가 `CONNECTED`(사용자 이름·하트비트 간격)로 답해요.
3. **구독** — 전광판과 taein의 `SUBSCRIBE /topic/orders`가 `clientInboundChannel`을 지나 **브로커**에 닿고, 브로커가 명단에 두 세션을 적어요.
4. **SEND** — 바리스타가 `SEND /app/orders/7/status`를 보내요. `/app`이니 **컨트롤러**로 가서, `/app`을 뗀 `@MessageMapping("/orders/{orderId}/status")`가 실행돼요.
5. **브로커로 발행** — 반환값이 `@SendTo("/topic/orders")` 메시지가 되어 `brokerChannel`로 브로커에 들어가요.
6. **모두에게 퍼짐** — 브로커가 구독자마다 `MESSAGE` 프레임을 `clientOutboundChannel`로 내보내요. **한 번 보낸 메시지가 구독자 수만큼** 퍼져요.

```mermaid
flowchart LR
    C["클라이언트들<br>(WebSocket 세션)"] -->|"SEND · SUBSCRIBE"| IN["clientInboundChannel"]
    IN -->|"/app/**"| CTRL["@MessageMapping<br>컨트롤러"]
    IN -->|"/topic/** · /queue/**"| B["브로커<br>(심플 또는 릴레이)"]
    IN -->|"/user/**"| U["UserDestination<br>MessageHandler"]
    CTRL -->|"@SendTo · SimpMessagingTemplate"| BC["brokerChannel"]
    U --> BC --> B
    B -->|"MESSAGE"| OUT["clientOutboundChannel"] --> C
```

### 4.1 핸드셰이크 — HTTP에서 WebSocket으로

5.2의 앱에 `curl`로 핸드셰이크만 보냈어요(키는 RFC 6455의 예시 값).

```text
$ curl -i -N -H 'Connection: Upgrade' -H 'Upgrade: websocket' -H 'Sec-WebSocket-Version: 13' \
       -H 'Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==' -H 'Sec-WebSocket-Protocol: v12.stomp' localhost:8080/ws
HTTP/1.1 101                                                  ← ①
Upgrade: websocket
Connection: upgrade
Sec-WebSocket-Accept: s3pPLMBiTxaQ9kYGzzhZRbK+xOo=            ← ②
Sec-WebSocket-Protocol: v12.stomp                             ← ③
$ curl -i localhost:8080/ws                                   ← ④ 그냥 GET
HTTP/1.1 400
Can "Upgrade" only to "WebSocket".
$ curl -i … -H 'Origin: https://evil.example' localhost:8080/ws   ← ⑤ 다른 출처
HTTP/1.1 403
```

① 응답이 끝나지 않고 연결이 열린 채 남아, 이 위로 WebSocket 프레임이 오가요.
② `Base64(SHA-1(키 + 고정 GUID))`로, 진짜 WebSocket 서버인지 확인하는 값이에요.
③ 클라이언트가 제안한 서브프로토콜 중 서버가 고른 것이에요.
④ 핸드셰이크 헤더가 없으면 400이에요. 주소창에 `/ws`를 치면 이 글자가 보여요.
⑤ 기본은 **같은 출처만** 받아요. 다른 출처는 `setAllowedOriginPatterns(…)`로 열고, CORS 필터([[06-12_CORS|06-12]])가 아니라 핸드셰이크 인터셉터가 검사해요.

### 4.2 목적지 네 가지

| 접두사 | 처리 | 뜻 | 설정 |
|---|---|---|---|
| `/app/**` | `@MessageMapping` 컨트롤러 | 서버에 일을 시켜요 | `setApplicationDestinationPrefixes("/app")` |
| `/topic/**` | 브로커 | 1:N 방송(관례) | `enableSimpleBroker("/topic", "/queue")` |
| `/queue/**` | 브로커 | 1:1(관례). **심플 브로커에선 `/topic`과 똑같아요** | 〃 |
| `/user/**` | `UserDestinationMessageHandler` | 사용자 세션 전용 목적지로 바꿔 브로커에 넘겨요 | 기본 `/user/` |

서버 코드는 HTTP 컨트롤러·`@EventListener`·스케줄러 어디서든 `SimpMessagingTemplate`으로 브로커에 보낼 수 있어요.

### 4.3 하트비트와 메시지 크기 제한

- **하트비트** — CONNECT의 `heart-beat:cx,cy`와 서버 값으로 간격을 정해요(심플 브로커는 `TaskScheduler` 필요). 서버 `10000,10000`, 클라이언트 `5000,5000`에 클라이언트가 침묵하자, 서버가 12.9·22.9·32.9초에 `\n`을 보내고 **32.9초에 연결을 닫았어요**. 한도는 `max(5000, 10000) × 3 = 30초`예요(🔬 3).
- **크기 제한은 두 겹** — STOMP 프레임 상한은 `setMessageSizeLimit`(기본 64KB), WebSocket 메시지 하나의 상한은 서버 엔진 설정(레퍼런스 기준 톰캣 8KB)이에요. 스프링은 STOMP 세션의 엔진 상한을 최소 16KB+256으로 올려요. 상한 16KB에 20KB 프레임을 보냈어요.

| 보낸 방법 | 결과 |
|---|---|
| WebSocket 메시지 **1개**(20KB) | 톰캣이 닫음: `1009` "The decoded text message was too big…" |
| 10KB 메시지 **2개**로 나눠서 | 스프링이 잇다가 `ERROR` "The configured STOMP buffer size limit of 16384 bytes has been exceeded" → `1002` |

> [!info]- 💡 잠깐, SockJS는 아직 써야 하나요?
> **SockJS**는 WebSocket이 막힌 환경에서 HTTP 스트리밍·롱폴링으로 **흉내 내는** 프로토콜이에요. `addEndpoint("/ws").withSockJS()`로 켜고, 7.0.9에도 서버·자바 클라이언트가 그대로 있어요(7.0.7에 `RestClientXhrTransport` 추가). 이제 모든 브라우저가 WebSocket을 지원하니 남은 이유는 **`Upgrade`를 막거나 조용한 연결을 끊는 프록시**예요. 순수 WebSocket으로 시작하고 그런 프록시 뒤에서 실패가 관측될 때 검토해요. 브라우저 STOMP 클라이언트는 `@stomp/stompjs`가 권장돼요.

---

## 5. 🟡 코드로 보기

> `package`·`import`는 생략했어요. 의존성은 `spring-boot-starter-websocket` 하나예요(MVC·톰캣 포함). Boot 4.1.1 · Tomcat 11.0.24 · JDK 21에서 실행했고 포트는 8080으로 바꿔 적었어요.

### 5.1 최소 예제 — 저수준 `WebSocketHandler`

픽업 벨이에요. 누가 보내면 접속한 모두에게 "딩동!"을 붙여 돌려줘요.

```java
@Configuration
@EnableWebSocket                                                  // ①
public class BellConfig implements WebSocketConfigurer {
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(new PickupBellHandler(), "/bell");
    }
}

public class PickupBellHandler extends TextWebSocketHandler {
    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();   // ② 명단도 직접

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.put(session.getId(), new ConcurrentWebSocketSessionDecorator(session, 5_000, 64 * 1024)); // ③
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
        var bell = new TextMessage("딩동! " + message.getPayload());
        for (WebSocketSession s : sessions.values()) s.sendMessage(bell);                  // ④ 방송도 직접
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session.getId());
    }
}
// 출력 (JDK java.net.http.WebSocket 클라이언트 2개, 바리스타가 "7번 주문 나왔어요" 전송):
// [바리스타] <<< 딩동! 7번 주문 나왔어요
// [전광판] <<< 딩동! 7번 주문 나왔어요
```

① Boot는 WebSocket을 자동으로 켜지 않아요. `@EnableWebSocket`이 `/bell`용 핸들러 매핑을 등록해요.
② 접속자 명단도, 닫힌 세션 정리도 **우리 몫**이에요.
③ 표준 세션은 **두 스레드가 동시에 보내면 안 돼요**. 데코레이터가 보내기를 한 줄로 세우고, 5초·64KB 넘게 밀리면 세션을 닫아요.
④ "7번 손님에게만"을 하려면 또 규칙을 만들어야 해요. 그래서 채팅·알림은 STOMP로 가고, 게임 좌표처럼 형식이 단순하고 빠른 스트림만 저수준 API로 충분해요.

### 5.2 Spring Café — STOMP 주문 알림판

```java
public enum OrderStatus { RECEIVED, BREWING, READY }          // 06-15와 같은 이벤트
public record OrderEvent(long orderId, OrderStatus status) {}
public record StatusChange(OrderStatus status) {}

@Configuration
@EnableWebSocketMessageBroker                                           // ①
public class StompConfig implements WebSocketMessageBrokerConfigurer {
    private final TaskScheduler heartbeatScheduler;

    StompConfig(@Lazy TaskScheduler messageBrokerTaskScheduler) {       // ②
        this.heartbeatScheduler = messageBrokerTaskScheduler;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws");                                     // 핸드셰이크 URL
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.setApplicationDestinationPrefixes("/app");
        registry.enableSimpleBroker("/topic", "/queue")
                .setHeartbeatValue(new long[] {10_000, 10_000})
                .setTaskScheduler(heartbeatScheduler);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new StompAuthInterceptor());           // ③
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        registration.setMessageSizeLimit(16 * 1024);                     // ④
    }
}

public class StompAuthInterceptor implements ChannelInterceptor {
    private static final Map<String, String> TOKENS =                   // 예제용 가짜 토큰
            Map.of("Bearer token-taein", "taein", "Bearer token-barista", "barista");

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        var accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            String name = TOKENS.get(accessor.getFirstNativeHeader("Authorization"));
            if (name == null) throw new MessageDeliveryException("유효하지 않은 토큰");
            accessor.setUser(() -> name);                               // ③ 세션의 사용자(Principal)로 기억
        }
        return message;
    }
}

@Controller
public class OrderBoardController {
    private final OrderNotifier notifier;                               // (생성자 생략)

    @MessageMapping("/orders/{orderId}/status")                         // ⑤ SEND /app/orders/7/status
    @SendTo("/topic/orders")                                            // ⑥
    public OrderEvent changeStatus(@DestinationVariable long orderId, StatusChange change, Principal barista) {
        if (!"barista".equals(barista.getName())) throw new IllegalStateException("바리스타만 상태를 바꿀 수 있어요");
        var event = new OrderEvent(orderId, change.status());
        notifier.notifyOwner(event);
        return event;
    }

    @MessageExceptionHandler
    @SendToUser("/queue/errors")                                        // ⑦ 보낸 사람에게만
    public String handle(IllegalStateException e) { return e.getMessage(); }
}

@Service
public class OrderNotifier {
    private final SimpMessagingTemplate messaging;                     // (생성자 생략)
    private final Map<Long, String> owners = Map.of(7L, "taein");       // 주문 → 회원 (예제용)

    public void notifyOwner(OrderEvent e) {
        if (e.status() == OrderStatus.READY)
            messaging.convertAndSendToUser(owners.get(e.orderId()), "/queue/orders", e);   // ⑧
    }

    public void broadcast(OrderEvent e) { messaging.convertAndSend("/topic/orders", e); } // ⑨
}
```

① 채널 3개·브로커·컨트롤러 처리기·템플릿을 등록해요. 브라우저는 `new StompJs.Client({ brokerURL: 'ws://…/ws' })`로 붙어요.
② 스프링의 `messageBrokerTaskScheduler`를 하트비트에 써요. 순환 참조를 피하려고 `@Lazy`예요(레퍼런스).
③ CONNECT에서 한 번 인증하면 세션의 모든 메시지에 사용자가 붙어요. 잘못된 토큰이면 `ERROR message:유효하지 않은 토큰`을 받고 연결이 닫혀요(1002). 실무라면 JWT를 검증해요([[14-02_JWT_인증_구현|14-02]]).
④ 큰 데이터는 싣지 말고 ID만 보내요.
⑤ `@DestinationVariable`은 목적지 변수를, 본문은 JSON → 레코드로, `Principal`은 ③의 사용자를 받아요.
⑥ `@SendTo`가 없으면 `/topic` + `/orders/7/status`가 목적지예요(문제 1).
⑦ MVC의 `@ExceptionHandler`([[06-10_예외_처리_전략|06-10]])와 같은 역할이에요.
⑧ `/user/taein/queue/orders`로 보내면 taein의 **세션별** 목적지로 바뀌어요. 받는 쪽은 `/user/queue/orders`를 구독해요.
⑨ `POST /orders/{id}/status/{s}`를 받는 `@RestController`(생략)도 이걸로 알려요(함정 1).

스프링 STOMP 클라이언트(5.3)로 taein·barista를 접속시키고, barista가 BREWING·READY를, taein이 READY를 보냈어요.

```text
[taein] 알림판(/topic/orders) ← OrderEvent[orderId=7, status=BREWING]
[taein] 내 주문(/user/queue/orders) ← OrderEvent[orderId=7, status=READY]      ← ⓐ
[taein] 알림판(/topic/orders) ← OrderEvent[orderId=7, status=READY]
[taein] 오류(/user/queue/errors) ← 바리스타만 상태를 바꿀 수 있어요
```

ⓐ "내 주문"이 먼저 왔어요. `notifyOwner()`는 메서드 **안에서**, `@SendTo`는 **끝난 뒤** 보내서예요. 목적지가 다르면 순서를 기대하지 마세요(컨트롤러 스레드는 `clientInboundChannel-N`).

JDK `java.net.http.WebSocket`으로 프레임을 직접 보내 보면 STOMP가 정말 텍스트예요(한 줄로 접었고, `^@`는 프레임 끝의 NUL).

```text
>>> CONNECT | accept-version:1.2 | Authorization:Bearer token-taein | heart-beat:0,0
<<< CONNECTED | version:1.2 | heart-beat:10000,10000 | user-name:taein
>>> SUBSCRIBE | id:sub-1 | destination:/user/queue/orders        (그 뒤 POST …/orders/7/status/READY)
<<< MESSAGE | destination:/user/queue/orders | content-type:application/json | subscription:sub-1
    | message-id:98f6a71e-…-1 | content-length:30 | | {"orderId":7,"status":"READY"}^@
```

### 5.3 자바 클라이언트 — `WebSocketStompClient`

위 결과의 클라이언트는 `new WebSocketStompClient(new StandardWebSocketClient())`에 변환기를 정하고 `connectAsync(url, 핸드셰이크 헤더, CONNECT 헤더, 핸들러)`로 연결해 `session.subscribe(목적지, StompFrameHandler)`로 구독해요. 처음엔 `JacksonJsonMessageConverter`만 넣었더니 오류 메시지가 **조용히 안 떴어요**. 서버가 `String`을 `text/plain;charset=UTF-8`로 보냈거든요(🔬 1). `StringMessageConverter`를 더한 `CompositeMessageConverter`로 고쳤어요. 브라우저 `WebSocket` API는 핸드셰이크에 헤더를 못 실어서 토큰을 CONNECT 헤더에 넣어요.

### 5.4 인증과 인가 — 핸드셰이크에서, 그리고 메시지마다

모든 STOMP 세션은 **HTTP 핸드셰이크**로 시작하니 기본은 "HTTP에서 하던 인증 그대로"예요. Spring Security가 핸드셰이크를 인증하면 그 `Principal`이 **모든 메시지**에 붙어요. 쿠키 세션이 없으면 5.2처럼 CONNECT 헤더를 `ChannelInterceptor`로 검증해요. 메시지별 인가는 Security 7.1의 `@EnableWebSocketSecurity`로 하고, 판정관 구조는 [[13-06_인가_아키텍처|13-06]]과 같아요.

```java
@Configuration
@EnableWebSocketSecurity                                                    // ①
public class WebSocketSecurityConfig {
    @Bean
    AuthorizationManager<Message<?>> messageAuthorizationManager(
            MessageMatcherDelegatingAuthorizationManager.Builder messages) {
        return messages
                .nullDestMatcher().authenticated()                          // CONNECT처럼 목적지 없는 프레임
                .simpDestMatchers("/app/**").hasRole("BARISTA")             // ②
                .simpSubscribeDestMatchers("/topic/orders", "/user/queue/**").authenticated()
                .simpTypeMatchers(SimpMessageType.MESSAGE, SimpMessageType.SUBSCRIBE).denyAll() // ③
                .anyMessage().denyAll()
                .build();
    }
}
```

HTTP Basic 인증(taein, barista)과 `spring-security-messaging`을 더해 실행했어요.

| 시도 | 결과 |
|---|---|
| 인증 없이 핸드셰이크 | `401` |
| taein CONNECT (CSRF 토큰 없음) | `ERROR` → 종료. 원인 `InvalidCsrfTokenException`(함정 3) |
| CSRF 검사를 바꾼 뒤 taein CONNECT | `CONNECTED user-name:taein`(핸드셰이크의 사용자) |
| taein · barista `SEND /app/…` | `ERROR` → 종료(1002) · 통과해 `/topic/orders`로 `MESSAGE` |
| barista `SUBSCRIBE /queue/orders-user1234` | `ERROR` → 종료 |

① 들어오는 채널에 `SecurityContextChannelInterceptor` → CSRF → `AuthorizationChannelInterceptor`를 끼워요(나가는 채널은 검사 안 함). 판정관 빈이 없으면 "모든 메시지 인증 필요"예요.
② 역할 확인을 컨트롤러 `if`에서 설정으로 옮겼어요.
③ 브로커 접두사로 직접 오는 SEND와 남의 세션 큐 구독을 막아요(함정 2). 거부 하나가 **연결 전체를 끊어요**.

**세션**은 HTTP 세션(로그인)·WebSocket 세션(연결)·STOMP 세션(CONNECT ~ DISCONNECT) 세 겹이에요. 연결 중 HTTP 세션이 만료될 수 있어 Spring Session의 WebSocket 연동을 쓰기도 해요([[13-05_Spring_Session|13-05]]). 접속·종료는 `SessionConnectedEvent`·`SessionDisconnectEvent`, 접속자 조회는 `SimpUserRegistry`, 세션별 빈은 websocket 스코프([[02-10_빈_스코프|02-10]])예요.

> [!example] 🧪 직접 해보기
> 1. JDK `HttpClient.newHttpClient().newWebSocketBuilder()`로 5.2의 프레임을 보내되 `heart-beat`를 `5000,5000`으로 바꿔 가만히 두세요. 약 30초 뒤 닫혀요(4.3).
> 2. 손님 토큰으로 `SEND destination:/topic/orders`를 보내 보세요. 컨트롤러의 바리스타 확인이 소용없어요(함정 2).

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "실시간이면 WebSocket이 SSE보다 항상 낫다"
> **왜 그렇게 생각하기 쉬울까?** 양방향이 기능이 더 많아 보이니까요.
> ✅ **사실**: 서버 → 브라우저 알림만이면 SSE가 더 단순해요. 평범한 HTTP라 프록시·인증·로깅이 그대로 통하고, `EventSource`가 재연결과 `Last-Event-ID`까지 해 줘요([[06-15_비동기_요청_처리|06-15]]).

> [!failure] ❌ 오해 2: "`/queue`로 보내면 한 명에게만 간다"
> **왜 그렇게 생각하기 쉬울까?** 메시징에서 queue는 보통 1:1이니까요.
> ✅ **사실**: 심플 브로커에게 `/topic`과 `/queue`는 **이름일 뿐**이에요(레퍼런스 NOTE). 두 명이 `/queue/orders`를 구독하면 둘 다 받아요. 개인 메시지는 `/user` 접두사로 보내야 `/queue/orders-user{세션ID}`처럼 세션마다 목적지가 달라져요.

> [!failure] ❌ 오해 3: "STOMP CONNECT의 `login`·`passcode`로 인증하면 된다"
> **왜 그렇게 생각하기 쉬울까?** STOMP 명세에 그 헤더가 있으니까요.
> ✅ **사실**: 그 헤더는 STOMP over TCP용이에요. 스프링은 WebSocket 위에서 이를 **기본으로 무시**하고, 릴레이는 설정된 `clientLogin`·`clientPasscode`로 **덮어써요**. 인증은 핸드셰이크에서 하거나 CONNECT 헤더를 `ChannelInterceptor`가 검증해 `setUser()`해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 서버를 2대로 늘렸더니 알림이 절반만 온다
> **증상**: taein은 서버 A에 붙었는데, 바리스타 요청이 B로 가면 알림이 안 떠요.
> **원인**: 심플 브로커의 구독 명단은 **그 서버 메모리**에만 있어요. A에 구독하고 A·B 각각에 `POST …/status/READY`를 보냈어요.
>
> | 브로커 | A로 POST | B로 POST |
> |---|---|---|
> | 심플 브로커 | `/topic` ✅ · `/user` ✅ | **둘 다 안 옴** |
> | RabbitMQ 릴레이 | ✅ · ✅ | `/topic` ✅ · `/user` **안 옴** |
> | 릴레이 + 사용자 방송 2줄 | ✅ · ✅ | ✅ · ✅ |
>
> **해결**: RabbitMQ(4.4, `rabbitmq_stomp` 플러그인) 릴레이를 켜요. `reactor-netty-core` 의존성이 필요해요.
> ```java
> registry.enableStompBrokerRelay("/topic", "/queue")
>         .setRelayHost("localhost").setRelayPort(61613)              // STOMP 포트
>         .setUserDestinationBroadcast("/topic/unresolved-user")       // 내 서버에 없는 사용자 → 다른 서버로
>         .setUserRegistryBroadcast("/topic/user-registry");          // 서버끼리 접속자 명단 공유
> ```
> `/user` 목적지는 **보내는 서버**가 자기 `SimpUserRegistry`에서 세션을 찾아요. B는 A의 taein을 모르니 방송 설정이 없으면 사라져요. 로드밸런서는 `Upgrade` 헤더를 넘기고 유휴 타임아웃을 하트비트보다 길게 둬요.

> [!warning] ⚠️ 함정 2: 손님이 전광판에 가짜 "READY"를 띄웠다
> **증상**: 컨트롤러에서 바리스타만 허용했는데 전광판에 READY가 떴어요.
> **원인**: 손님 앱이 `SEND destination:/topic/orders`로 **브로커에 직접** 보냈어요. 실행해 보니 `/app` 쪽은 거절됐지만, `/topic` 쪽은 컨트롤러 없이 모든 구독자에게 `{"orderId":7,"status":"READY"}`가 갔어요.
> **해결**: 클라이언트 SEND는 `/app/**`만 허용하고 브로커 접두사의 `MESSAGE`를 막아요(5.4 ③). Security가 없으면 `ChannelInterceptor`에서 거절해요.

> [!warning] ⚠️ 함정 3: Security를 켰더니 CONNECT가 `ERROR`로 끝난다
> **증상**: 로그인한 사용자도 연결 직후 끊기고, 기본 로그엔 아무것도 없어요.
> **원인**: `@EnableWebSocketSecurity`는 CONNECT에 **CSRF 토큰**을 요구해요. 브라우저는 WebSocket에 동일 출처 정책을 적용하지 않아, 다른 사이트가 사용자 쿠키로 연결하는 공격을 막으려는 거예요. 직접 만든 토큰 인터셉터가 Security보다 **뒤에** 있어도 사용자가 없어 거부돼요.
> **해결**: 브라우저 앱은 `CsrfToken`을 받아 CONNECT 헤더에 넣어요([[13-09_CSRF_CORS_보안헤더|13-09]]). 쿠키 없는 토큰 클라이언트는 7.1.1 소스 기준 `csrfChannelInterceptor`라는 이름의 `ChannelInterceptor` 빈으로 바꿀 수 있어요(실행 확인, 레퍼런스는 아직 "설정 불가"). 토큰 인터셉터는 `@Order(Ordered.HIGHEST_PRECEDENCE + 99)` 설정 클래스에 둬 Security(`+ 100`)보다 앞세워요. 원인은 `org.springframework.web.socket.messaging` DEBUG 로그에 나와요.

> [!warning] ⚠️ 함정 4: RabbitMQ에 `orders-user…` 큐가 쌓인다
> **증상**: 며칠 뒤 소비자 0인 큐가 수천 개예요.
> **원인**: `/user/queue/orders`는 `/queue/orders-user{세션ID}`가 되고 RabbitMQ는 이를 **지속 큐**로 만들어요. 실험 뒤 `/topic`용 `stomp-subscription-…` 큐는 사라졌지만 `orders-user…` 큐 3개는 `auto_delete=false`, 소비자 0으로 남았어요.
> **해결**: 레퍼런스대로 `/user/exchange/amq.direct/orders`처럼 자동 삭제 큐가 생기는 목적지나 큐 만료 정책을 써요([[17-03_Spring_AMQP_RabbitMQ|17-03]]).

**베스트 프랙티스**

- **알림은 작게, 진실은 REST로** — ID와 상태만 싣고, 재연결 뒤엔 REST로 현재 상태를 다시 읽어요.
- **하트비트와 보내기 한도** — 하트비트는 프록시 유휴 타임아웃보다 짧게, 느린 클라이언트엔 `setSendTimeLimit`(기본 10초)·`setSendBufferSizeLimit`(기본 512KB)을 맞춰요.
- **채널 스레드에서 블로킹 금지** — `clientInboundChannel` 풀(코어 = CPU × 2)이 막혀요(🔬 1).

---

## 8. 🔴 깊이 파기 — 내부 구현

**Framework 7.0.9 · Boot 4.1.1 · Security 7.1.1 소스**로 따라가요.

> [!info]- 🔬 소스 코드로 확인 1 — 켜기: 채널 3개와 처리기들 (펼치기)
> - `@EnableWebSocketMessageBroker` → `@Import(DelegatingWebSocketMessageBrokerConfiguration.class)`가 모든 설정자(`WebSocketMessageBrokerConfigurer`)를 `WebSocketMessageBrokerConfigurationSupport`(← `AbstractMessageBrokerConfiguration`)의 콜백에 넘겨요.
> - 빈: 채널 3개(`ExecutorSubscribableChannel`), `simpAnnotationMethodMessageHandler`, `simpleBrokerMessageHandler`·`stompBrokerRelayMessageHandler`(안 켠 쪽은 `null`), `userDestinationMessageHandler`, `brokerMessagingTemplate`, `subProtocolWebSocketHandler`, `stompWebSocketHandlerMapping`, `messageBrokerTaskScheduler`. 컨트롤러 처리기는 `clientInboundChannel`만, 브로커·사용자 목적지 처리기는 `brokerChannel`까지 **둘 다** 구독하고 자기 접두사만 처리해요.
> - 채널 실행기는 `TaskExecutorRegistration`의 `ThreadPoolTaskExecutor`(코어 = `availableProcessors() * 2`)예요. `brokerChannel`은 실행기를 정하지 않으면 보내는 스레드에서 바로 처리해요.
> - Boot `WebSocketMessagingAutoConfiguration`은 `String`·`byte[]`·`JacksonJsonMessageConverter`(Boot `JsonMapper`)를 넣고 기본 변환기는 빼요(5.3의 `text/plain`). `applicationTaskExecutor`가 있으면 채널에 꽂지만, 위 채널 실행기가 `Executor` 빈이라 그 빈(`@ConditionalOnMissingBean(Executor.class)`)이 **안 생겨요**. 실행해 보니 기본은 `clientInboundChannel-1`, `spring.task.execution.mode=force`면 `task-1` 스레드였어요.
>
> 📁 `spring-websocket/.../WebSocketMessageBrokerConfigurationSupport.java`, `spring-messaging/.../simp/config/AbstractMessageBrokerConfiguration.java` / `spring-boot-websocket/.../WebSocketMessagingAutoConfiguration.java`, `.../task/TaskExecutorConfigurations.java`

> [!info]- 🔬 소스 코드로 확인 2 — 핸드셰이크 (펼치기)
> - `stompWebSocketHandlerMapping`이 `/ws`를 `WebSocketHttpRequestHandler`에 연결해 `DispatcherServlet`이 일반 핸들러처럼 불러요([[06-02_DispatcherServlet_흐름|06-02]]). 순서는 `applyBeforeHandshake()` → `doHandshake()` → `applyAfterHandshake()`예요.
> - 인터셉터 맨 끝엔 **항상** `OriginHandshakeInterceptor`가 붙어요(`AbstractWebSocketHandlerRegistration#getInterceptors()`). `Origin` 헤더가 없으면 같은 출처로 봐서 4.1의 `curl`이 통과했어요.
> - `AbstractHandshakeHandler#doHandshake()`: GET도 `CONNECT`(HTTP/2, RFC 8441)도 아니면 405 → `Upgrade`·`Connection`·`Sec-WebSocket-Key` 검사(400) → 버전 미지원 426 → `selectProtocol()` → `determineUser()`(요청의 `Principal`) → `StandardWebSocketUpgradeStrategy#upgrade()`(6.0+, Jakarta WebSocket 표준 API).
>
> 📁 `spring-websocket/.../server/support/WebSocketHttpRequestHandler.java`, `AbstractHandshakeHandler.java`, `OriginHandshakeInterceptor.java`

> [!info]- 🔬 소스 코드로 확인 3 — 메시지 한 통의 여정 (펼치기)
> - **들어올 때**: `SubProtocolWebSocketHandler#handleMessage()` → `StompSubProtocolHandler#handleMessageFromClient()`. 세션별 `BufferingStompDecoder`가 조각을 잇다 한도를 넘으면 `StompConversionException`(4.3), 엔진 상한은 `MINIMUM_WEBSOCKET_MESSAGE_SIZE`(16KB+256)까지 올려 둬요. `setSessionId()`·`setUser()` 뒤 `clientInboundChannel.send()`, 성공하면 `SessionConnectEvent` 등을 발행하고 예외면 `handleError()`가 `ERROR`를 보내요.
> - **브로커**: `SimpleBrokerMessageHandler#handleMessageInternal()`이 `SUBSCRIBE` → `DefaultSubscriptionRegistry#registerSubscription()`, `MESSAGE` → `sendMessageToSubscribers()` → `findSubscriptions()` → 세션마다 `clientOutboundChannel`로 보내요. `CONNECT`엔 하트비트 값을 담은 `CONNECT_ACK`를 돌려주고, 이것이 `CONNECTED` 프레임이 돼요.
> - **나갈 때**: `SubProtocolWebSocketHandler#handleMessage(Message)` → `handleMessageToClient()` → `ConcurrentWebSocketSessionDecorator`.
> - **사용자 목적지**: `convertAndSendToUser("taein", "/queue/orders", e)` → `/user/taein/queue/orders` → `UserDestinationMessageHandler` → `DefaultUserDestinationResolver#getTargetDestination()` = `actualDestination + "-user" + sessionId`. 세션을 못 찾으면 `userDestinationBroadcast`가 있을 때만 다른 서버로 넘겨요.
> - **하트비트**: `HeartbeatTask`가 읽기 한도(`max(클라이언트 cx, 서버 cy) × 3`)를 넘긴 세션을 `handleDisconnect()`해요.
>
> 📁 `spring-websocket/.../messaging/StompSubProtocolHandler.java`, `spring-messaging/.../simp/broker/SimpleBrokerMessageHandler.java`, `.../simp/user/DefaultUserDestinationResolver.java`

> [!info]- 🔬 설계 의도 — 왜 '채널'일까 (펼치기)
> - **메시징 추상화 재사용**: `Message`·`MessageChannel`·`MessageHandler`는 Spring Integration에서 와 4.0에 `spring-messaging`이 됐어요. 그래서 메시지 컨트롤러도 MVC처럼 인자 리졸버·반환값 핸들러 구조예요([[06-05_ArgumentResolver와_ReturnValueHandler|06-05]]).
> - **브로커는 갈아 끼우는 부품**: 컨트롤러와 템플릿은 `brokerChannel`에만 보내니, 뒤가 메모리든 RabbitMQ든 코드는 같아요. 들어온 하나가 나가는 여럿이 되니 Security는 들어오는 쪽만 검사해요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 |
> |---|---|
> | Spring 4.0 (2013) | `spring-websocket`·`spring-messaging`, `WebSocketHandler`, SockJS 서버, STOMP, `@MessageMapping`, 심플 브로커·릴레이 |
> | 4.1 ~ 5.1 | SockJS 자바 클라이언트, websocket 스코프 · 4.1.5 **기본 같은 출처만** · 4.2 `WebSocketStompClient` · 5.1 `timeToFirstMessage`(기본 1분) |
> | 6.0 · 6.1 | Jakarta WebSocket 2.1 표준 업그레이드(`StandardWebSocketUpgradeStrategy`) · `preserveReceiveOrder`, SpEL `selector` 헤더 기본 꺼짐 |
> | **7.0** | WebSocket 2.2 기준(톰캣 11+), Undertow 전용 클래스 제거, Jackson 3 `JacksonJsonMessageConverter`, `@WebSocketScope` · 7.0.7 `RestClientXhrTransport` |
> | Boot 3.3 · **4.0** | `AsyncTaskExecutor`를 STOMP 채널에 등록(🔬 1 조건 주의) · `spring-boot-websocket` 모듈과 스타터 |
> | Security 5.8 → 7 | `@EnableWebSocketSecurity` + `AuthorizationManager<Message<?>>`. 옛 `AbstractSecurityWebSocketMessageBrokerConfigurer`는 7.1.1에 없어요 |
>
> 프로그래밍 모델은 4.0 이후 거의 그대로이고 변화는 기준선·보안 기본값·실행기에 몰려 있어요. WebFlux 쪽은 [[15-13_SSE_WebSocket_RSocket|15-13]]에서 봐요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 단방향 알림이면 SSE, **양방향·고빈도**면 WebSocket. 핸드셰이크는 HTTP `Upgrade` → `101`.
> - `WebSocketHandler`는 파이프만 줘요. 구독·방송이 필요하면 **STOMP + 브로커**.
> - `/app` → 컨트롤러, `/topic`·`/queue` → 브로커, `/user` → 세션 전용 목적지. 어디서든 `SimpMessagingTemplate`.
> - 인증은 연결 때 한 번, 인가는 메시지마다. 브로커 접두사로 오는 SEND는 막아요.
> - 서버가 여러 대면 → 브로커 릴레이 + 사용자 방송 설정.
> - 🔑 **한 문장 암기**: "**인터폰을 깔고(101), 무전 규칙(STOMP)으로 말하고, 방송실(브로커)이 모두에게 전한다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[01-09_HTTP_핵심|01-09 HTTP]] · [[06-02_DispatcherServlet_흐름|06-02 핸드셰이크가 지나는 길]] · [[06-15_비동기_요청_처리|06-15 롱폴링·SSE]] · [[03-03_애플리케이션_이벤트|03-03 이벤트]]
- 이 장을 기반으로 하는 개념: [[13-06_인가_아키텍처|13-06 메시지 인가]] · [[17-03_Spring_AMQP_RabbitMQ|17-03 RabbitMQ]] → [[15-13_SSE_WebSocket_RSocket|15-13 리액티브 WebSocket]] → [[06-21_웹서버_스레드_모델과_성능|06-21 연결 수와 스레드]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.2의 `changeStatus()`에서 `@SendTo`를 지웠어요. 전광판은 `/topic/orders`, 관리자 화면은 `/topic/orders/7/status`를 구독 중이에요. 바리스타가 `SEND /app/orders/7/status`를 보내면 누가 받을까요?

> [!success]- 정답과 해설
> **관리자 화면만** 받아요. `@SendTo`가 없으면 `SendToMethodReturnValueHandler`가 `/topic`에 `/app`을 뗀 목적지(`/orders/7/status`)를 붙여요(소스 대조).

**문제 2. (버그 찾기)** 손님 앱이 `/user/queue/orders`를 구독했는데 알림이 오지 않아요.

```java
messaging.convertAndSendToUser("taein", "/user/queue/orders", event);
```

> [!success]- 정답과 해설
> `convertAndSendToUser()`는 `/user/{이름}`을 **스스로** 붙여요. 목적지가 `/user/taein/user/queue/orders`가 되어 taein이 구독한 `/queue/orders-user{세션ID}`와 어긋나요. 실행해 보니 DEBUG 로그에서 브로커가 처리한 MESSAGE는 `/topic/orders` 하나뿐이었어요. `"/queue/orders"`처럼 **`/user` 없이** 줘요.

**문제 3. (설계 선택)** 서버 4대에서 각각 무엇으로 만들까요? (A) 하루 몇 번 바뀌는 메뉴판 가격 (B) 서버가 알리기만 하는 픽업대 전광판 (C) 손님 ↔ 바리스타 채팅 + 주문 상태

> [!success]- 정답과 해설
> **(A) 일반 HTTP + 캐시**예요. 실시간일 이유가 없어요. **(B) SSE**가 가장 단순하지만, 4대라 상태 변경을 모든 서버에 퍼뜨릴 브로커가 필요해요([[06-15_비동기_요청_처리|06-15]] 함정 3). **(C) WebSocket + STOMP + 브로커 릴레이**예요. 양방향·주문별 구독·`/user` 개인 메시지가 필요하고, 흩어진 연결을 RabbitMQ가 이어요.

---

## 12. 🎤 면접 질문

> [!question]- Q. WebSocket 연결은 어떻게 맺어지나요?
> HTTP GET에 `Upgrade: websocket`, `Connection: Upgrade`, `Sec-WebSocket-Key`, `Sec-WebSocket-Version: 13`을 보내면 서버가 `101`과 키로 계산한 `Sec-WebSocket-Accept`를 돌려주고, 그 뒤 같은 TCP 연결로 프레임을 양방향으로 주고받습니다. HTTP로 시작하니 80·443 포트와 기존 인증을 재사용합니다.
>
> ↳ **꼬리 질문**: 프록시 뒤에서 끊긴다면? → `Upgrade`를 막거나 유휴 연결을 끊는 프록시예요. 설정과 하트비트로 풀고, 안 되면 SockJS를 검토합니다.

> [!question]- Q. 순수 WebSocket 대신 STOMP를 쓰는 이유는요?
> WebSocket은 메시지 의미를 정하지 않아 목적지·구독·형식을 직접 만들어야 합니다. STOMP는 이를 `SEND`·`SUBSCRIBE`·`MESSAGE`와 `destination`으로 표준화하고, 스프링은 `@MessageMapping` 컨트롤러와 브로커로 잇습니다. 외부 브로커도 STOMP를 말해 확장해도 코드가 그대로입니다.
>
> ↳ **꼬리 질문**: `/app`과 `/topic`의 차이는? → `/app`은 컨트롤러로 가는 요청, `/topic`은 브로커의 방송 목적지예요. 클라이언트의 `/topic` 직접 SEND는 컨트롤러를 우회하니 막습니다.

> [!question]- Q. 서버를 여러 대로 늘리면 WebSocket 알림은 어떻게 하나요?
> 심플 브로커의 구독 명단은 서버 메모리에만 있어 다른 서버의 구독자에게 못 보냅니다. `enableStompBrokerRelay()`로 RabbitMQ 같은 외부 브로커에 중계하고, 사용자 목적지를 위해 `userDestinationBroadcast`·`userRegistryBroadcast`도 설정합니다.
>
> ↳ **꼬리 질문**: 외부 브로커 없이는? → Redis Pub/Sub 등으로 서버끼리 이벤트를 퍼뜨리고 각 서버가 자기 브로커로 보내요.

> [!question]- Q. WebSocket 인증·인가는 어떻게 하나요?
> 핸드셰이크의 HTTP 인증 `Principal`이 모든 메시지에 붙습니다. 쿠키가 없으면 CONNECT 헤더의 토큰을 `ChannelInterceptor`에서 검증해 `setUser()`합니다. 인가는 `@EnableWebSocketSecurity`와 `AuthorizationManager<Message<?>>`로 목적지·메시지 타입별 규칙을 둡니다.
>
> ↳ **꼬리 질문**: CSRF가 왜 필요한가요? → 브라우저는 WebSocket에 동일 출처 정책을 적용하지 않아 악성 사이트가 사용자 쿠키로 연결할 수 있어서, Origin 검사와 CONNECT의 CSRF 토큰으로 막습니다.

---

## ✅ 셀프 체크

- [ ] 폴링·롱폴링·SSE·WebSocket의 방향·지연·비용을 비교하고 요구에 맞는 방식을 고를 수 있다
- [ ] `101` 핸드셰이크 헤더를 설명하고 `@EnableWebSocket` + `WebSocketHandler`로 최소 서버를 만들 수 있다
- [ ] `/app`·`/topic`·`/queue`·`/user` 흐름을 그리고 `@MessageMapping`·`@SendTo`·`SimpMessagingTemplate`으로 알림판을 만들 수 있다
- [ ] 핸드셰이크 인증·CONNECT `ChannelInterceptor`·`@EnableWebSocketSecurity`와 하트비트·크기 제한을 설정할 수 있다
- [ ] 다중 서버에서 메시지가 사라지는 원인을 설명하고 브로커 릴레이·사용자 방송으로 고칠 수 있다

## 📚 참고 자료

- [Spring Framework Reference — WebSockets](https://docs.spring.io/spring-framework/reference/web/websocket.html) — 확인 2026-11-05
- [Spring Boot Reference — WebSockets](https://docs.spring.io/spring-boot/reference/messaging/websockets.html) — 확인 2026-11-05
- [Spring Security Reference — WebSocket Security](https://docs.spring.io/spring-security/reference/servlet/integrations/websocket.html) — 확인 2026-11-05
- [RFC 6455](https://www.rfc-editor.org/rfc/rfc6455) · [STOMP 1.2](https://stomp.github.io/stomp-specification-1.2.html)
- 소스 대조: `spring-framework` v7.0.9 — 🔬 1~3의 📁 클래스, `SimpMessagingTemplate`, `SendToMethodReturnValueHandler`, `@since` 태그, 위키 릴리스 노트 / `spring-boot` v4.1.1 — `WebSocketMessagingAutoConfiguration`, 위키 3.3·4.0 릴리스 노트 / `spring-security` 7.1.1 — `WebSocketMessageBrokerSecurityConfiguration`, `MessageMatcherDelegatingAuthorizationManager`
- 실행 확인: 4.1·4.3, 5.1~5.4, 함정 1(서버 2대, Docker RabbitMQ 4.4)~4, 🔬 1 채널 스레드, 문제 2 (Boot 4.1.1 · Tomcat 11.0.24 · Security 7.1.1 · JDK 21). 문제 1은 소스 대조

---

⬅️ 이전: [[06-17_함수형_엔드포인트|06-17 함수형 엔드포인트]] · 🗺 [[06-00_Spring_MVC_개요|파트 지도]] · ➡️ 다음: [[06-19_REST_API_설계_실전|06-19 REST API 설계 실전과 HATEOAS]]
