---
id: "19-06"
title: "STOMP와 SockJS"
part: "19 실시간 통신"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, JDK 25, Spring Boot 4.2.1, stompjs 7.5.0, sockjs-client 1.6.1, nginx 1.29.8, 크롬 161"
tags: [network]
aliases: [STOMP, SockJS, 하위 프로토콜, subprotocol, 메시지 브로커, SimpMessagingTemplate, MessageMapping, xhr-streaming, 구독, subscribe]
---

# 19-06. STOMP와 SockJS

**WebSocket은 글을 주고받기만 해요. "7번 방에 보내 줘"는 누가 알아듣나요?**

> **한 문장 답**: 메시지마다 **받을 곳을 적는 약속**을 정하면 돼요. 흔히 쓰는 약속이 STOMP예요.

![[네트워크_19-06_대표.svg]]

**기억할 세 줄**

1. STOMP는 WebSocket 위에서 "보내기, 구독, 메시지"를 구분하는 **글의 형식**이에요.
2. 스프링의 기본값은 메시지의 **순서를 지켜 주지 않아요.** 필요하면 켜요.
3. SockJS는 WebSocket이 막힌 길을 위한 우회로예요. 새로 만드는 서비스에는 대개 필요 없어요.

## 0. 학습 정보

- **목표**
  - STOMP 프레임을 눈으로 읽고 구독이 어떻게 이어지는지 설명해요.
  - 스프링으로 방이 나뉜 채팅을 만들고 구독 자격을 확인해요.
  - SockJS가 필요한지 판단해요.
- **선행 지식**: [[19-03_WebSocket_핸드셰이크와_프레임|19-03 WebSocket 핸드셰이크와 프레임]], [[19-04_WebSocket_연결_유지와_종료|19-04 WebSocket 연결 유지와 종료]], [[19-05_재연결과_백오프|19-05 재연결과 백오프]]
- **난이도**: 보통
- **관련 장**: [[19-09_다중_서버의_WebSocket|19-09 다중 서버의 WebSocket]], [[19-10_메시지_유실과_중복과_Backpressure|19-10 메시지 유실과 중복과 Backpressure]], [[15-04_토큰과_JWT|15-04 토큰과 JWT]], [[21-07_메시지_큐_기반_통신|21-07 메시지 큐 기반 통신]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| STOMP와 구독 | 2 | 4 | 2 | 3 | 3 |
| 메시지의 순서 | 3 | 5 | 2 | 4 | 5 |
| SockJS | 1 | 3 | 3 | 2 | 3 |

## 1. 한 문장 정의

- **STOMP(Simple Text Oriented Messaging Protocol)는** 메시지에 할 일과 받을 곳을 적는 글 형식의 규격이에요.
- **메시지 브로커(message broker)는** 누가 어디를 구독했는지 적어 두고 메시지를 나눠 주는 프로그램이에요.
- **SockJS는** WebSocket이 안 되는 길에서 HTTP로 같은 모양을 흉내 내는 라이브러리예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 편지 봉투
> WebSocket은 편지가 오가는 **길**이에요. 봉투에 아무것도 안 적혀 있으면 받은 사람이 뜯어서 짐작해야 해요. STOMP는 봉투에 "보냄", "받을 곳: 7번 방"을 적는 약속이에요.

**비유와 다른 점**은 봉투가 내용보다 클 수 있다는 거예요. `hi` 두 글자를 보내는 봉투가 32바이트였어요.

## 3. 등장 배경

WebSocket을 그대로 쓰면 저마다 형식을 만들어요. `{"type":"join","room":7}` 같은 것이요. 구독 목록, 오류 답장, 심장 박동도 직접 만들어야 해요.

STOMP는 원래 루비와 파이썬 같은 언어가 메시지 브로커에 쉽게 붙으려고 만든 규격이에요. 형식이 HTTP를 닮아 단순해서 WebSocket 위에도 얹게 됐어요.

## 4. 핵심 개념

### 4.1 STOMP는 글자로 된 봉투예요

![[네트워크_19-06_프레임.svg]]

큰 프레임은 WebSocket 메시지 여러 개로 나뉘기도 해요. 손님은 `CONNECT`, `SUBSCRIBE`, `SEND`를 보내고, 서버는 `CONNECTED`, `MESSAGE`, `ERROR`를 보내요.

**정확히 말하면** 받을 곳(destination)의 뜻은 규격이 정하지 않았어요. `/topic`이 여럿, `/queue`가 하나라는 것은 **관례일 뿐**이고 서버마다 달라요.

### 4.2 구독할 때 정한 번호로 짝을 찾아요

![[네트워크_19-06_구독.svg]]

연결 하나로 여러 방을 구독할 수 있어요. 어느 구독 때문에 온 메시지인지는 `subscription` 헤더로 알아요.

연결이 끊기면 서버는 **구독도 잊어요.** 다시 붙은 뒤에는 구독부터 다시 해야 해요.

### 4.3 기본값은 순서를 지키지 않아요

![[네트워크_19-06_순서.svg]]

스프링은 나가는 메시지를 여러 스레드에 나눠 맡겨요. 먼저 맡은 스레드가 늦게 끝나면 뒤집혀요. 1,000개를 한꺼번에 보낸 실습에서 13곳부터 76곳까지 뒤바뀌었어요.

`setPreservePublishOrder(true)`를 켜니 0곳이었어요. 대신 한 손님의 메시지는 앞의 것이 끝나야 다음 것이 나가요. 채팅처럼 순서가 뜻을 바꾸는 곳에서는 켜요.

### 4.4 들어올 자격은 구독할 때 봐요

브라우저의 WebSocket은 `Authorization` 헤더를 붙일 수 없어요. 그래서 토큰을 `CONNECT` 프레임의 헤더에 실어요.

연결할 때만 확인하면 부족해요. 로그인한 손님이 `/topic/rooms/boss`처럼 **남의 방 주소를 적어** 구독할 수 있으니까요. 구독 프레임마다 그 방에 들어갈 자격을 봐요.

### 4.5 SockJS는 막힌 길을 돌아가요

![[네트워크_19-06_SockJS.svg]]

받는 쪽은 끝나지 않는 응답 하나로 버티고, 보낼 때마다 POST를 새로 보내요. 우리 코드는 어느 길인지 몰라도 돼요.

**지금도 필요한가요?** 대개는 아니에요. 지금 쓰는 브라우저는 모두 WebSocket을 알고, `wss`로 암호화하면 중간의 프록시가 내용을 건드리지 못해요. SockJS의 브라우저 라이브러리도 2022년 5월의 1.6.1이 마지막 판이에요.

회사 안의 보안 장비가 암호를 풀어 보는 곳처럼, 막히는 손님이 실제로 있을 때만 써요.

## 5. 내부 구조

스프링 안에서 메시지가 지나는 곳이에요.

| 자리 | 하는 일 | 흔한 문제 |
|---|---|---|
| 들어오는 통로(`clientInboundChannel`) | 프레임을 살피고 스레드에 맡겨요 | 느린 DB 작업이 스레드를 다 차지해요 |
| `@MessageMapping` | `/app`으로 시작하는 글을 우리 코드가 받아요 | 자격 확인을 빠뜨려요 |
| 단순 브로커 | 구독 목록을 **메모리에** 두고 나눠요 | 서버가 둘이면 서로를 몰라요 |
| 나가는 통로(`clientOutboundChannel`) | 손님마다 소켓에 써요 | 느린 손님이 스레드를 붙잡아요 |

두 통로의 스레드 수는 기본값이 **CPU 수의 두 배**예요.

단순 브로커는 서버 한 대 안에서만 통해요. 받았다는 확인(ack)과 영수증(receipt)도 지원하지 않아요. 서버가 여럿이면 RabbitMQ 같은 바깥 브로커에 이어 주거나 Redis로 전해요([[19-09_다중_서버의_WebSocket|19-09 다중 서버의 WebSocket]]).

> [!note]- 더 깊이: 들어오는 순서를 지키면 생기는 일
> `setPreserveReceiveOrder(true)`는 손님이 보낸 글도 차례로 처리하게 해요. 그런데 이 설정을 켜니 **거절의 답이 사라졌어요.** 틀린 토큰으로 연결해도 `ERROR`가 오지 않고 손님은 하염없이 기다렸어요. 앱의 기록에만 오류가 남았어요.
>
> 까닭은 소스에 있어요. 이 설정은 프레임을 줄에 세우고 늘 "잘 받았다"고 답해요. 줄에서 꺼내 처리하다 난 예외는 기록만 하고 삼켜요. 스프링 프레임워크 7.1.1에서 확인했어요. 켜야 한다면 거절할 때 `ERROR` 프레임을 직접 보내고, 손님 쪽에는 연결 제한 시간을 둬요.

## 6. 내부 동작 원리

mina가 7번 방에 `hi`를 보내는 동안의 일이에요.

1. 브라우저가 WebSocket을 열고 `CONNECT`에 토큰을 실어 보내요.
2. 앱이 토큰을 확인하고 이 연결의 주인을 mina로 적어요. `CONNECTED`로 답해요.
3. 브라우저가 `/topic/rooms/7`을 구독해요. 앱이 자격을 보고 목록에 넣어요.
4. 브라우저가 `/app/rooms/7`로 `hi`를 보내요. 우리 코드가 받아 저장하고 `/topic/rooms/7`로 넘겨요.
5. 브로커가 그 방을 구독한 연결을 찾아, 연결마다 `subscription`을 채워 `MESSAGE`를 보내요.

손님이 `/topic/rooms/7`에 **바로** 보낼 수도 있어요. 그러면 우리 코드를 건너뛰어 저장도 검사도 안 돼요. 손님이 `/topic`으로 `SEND`하는 것은 막아 둬요.

## 7. 시각화

```mermaid
flowchart TB
    a["브라우저의 SEND"] --> i["들어오는 통로: 토큰과 자격 확인"]
    i -->|"/app"| c["MessageMapping: 저장, 검사"]
    i -->|"SUBSCRIBE"| b["브로커: 구독 목록"]
    c -->|"/topic"| b
    b --> o["나가는 통로: 손님마다 순서대로"]
    o --> r["구독한 브라우저들의 MESSAGE"]
```

## 8. 실제 데이터 예시

라이브러리 없이 주고받은 글자 그대로예요. 헤더는 모두 글자라 눈으로 읽혀요.

```text
SEND                              MESSAGE
destination:/app/rooms/7          destination:/topic/rooms/7
                                  content-type:application/json
hi                                subscription:s1
                                  message-id:4cecd3ca-…-0
                                  content-length:26

                                  {"who":"mina","text":"hi"}
```

**계산(봉투의 값)**: 보낸 프레임은 34바이트, 받은 프레임은 177바이트였어요. 100명이 있는 방에 한 마디를 하면 나가는 것은 177 × 100 = 17,700바이트예요. JSON만 보내면 26 × 100 = 2,600바이트예요. 초당 수천 번 보내는 게임이나 위치 정보라면 더 작은 형식을 직접 정해요.

**SockJS가 보낸 요청 수**: 글 다섯 개를 주고받을 때예요. `xhr_send` 일곱 번은 연결과 구독이 한 번씩, 글이 다섯 번이에요.

| 길 | 요청 |
|---|---|
| 앱에 직접 | `info` 1번, WebSocket 1번 |
| WebSocket이 막힌 nginx | `info` 1번, WebSocket 1번(400), `xhr_streaming` 1번, `xhr_send` 7번 |

## 9. 실제 코드 및 설정 예시

**코드: 통로와 브로커.** 실습 앱의 핵심이에요.

```java
@Configuration
@EnableWebSocketMessageBroker
class Wire implements WebSocketMessageBrokerConfigurer {
    @Override public void registerStompEndpoints(StompEndpointRegistry r) {
        r.addEndpoint("/ws");                    // 다른 출처면 setAllowedOrigins
    }
    @Override public void configureMessageBroker(MessageBrokerRegistry r) {
        r.setApplicationDestinationPrefixes("/app");
        r.enableSimpleBroker("/topic", "/queue")
         .setHeartbeatValue(new long[] {10_000, 10_000})   // 밀리초
         .setTaskScheduler(clock());             // 없으면 심장 박동이 없어요
        r.setPreservePublishOrder(true);
    }
}
```

**코드: 받아서 방에 전하기.** 보낸 사람은 손님이 적은 값이 아니라 **연결의 주인**에서 꺼내요.

```java
@MessageMapping("/rooms/{id}")
void said(@DestinationVariable String id, String text, Principal who) {
    post.convertAndSend("/topic/rooms/" + id, new Said(who.getName(), text));
}
```

**코드: 토큰과 자격 확인.** `configureClientInboundChannel`에 다는 검사예요. `rooms`와 `tokens`는 우리 서비스의 것으로 바꿔요.

```java
public Message<?> preSend(Message<?> message, MessageChannel channel) {
    var head = MessageHeaderAccessor.getAccessor(message,
            StompHeaderAccessor.class);
    if (head.getCommand() == StompCommand.CONNECT)
        head.setUser(tokens.check(head.getFirstNativeHeader("Authorization")));
    if (head.getCommand() == StompCommand.SUBSCRIBE
            && !rooms.canRead(head.getUser(), head.getDestination()))
        throw new IllegalArgumentException("들어갈 수 없는 방");
    return message;
}
```

**코드: 브라우저.** stompjs가 재연결과 심장 박동을 맡아요. 기본값은 **5초마다** 다시 붙기이고 시간을 섞지 않으니, 섞는 부분을 더해요([[19-05_재연결과_백오프|19-05 재연결과 백오프]]).

```javascript
let again = false;
const client = new StompJs.Client({
  brokerURL: 'wss://api.example.com/ws',          // 바꿀 값
  connectHeaders: { Authorization: 'Bearer ' + token },
  reconnectDelay: 1000, maxReconnectDelay: 30_000,
  reconnectTimeMode: StompJs.ReconnectionTimeMode.EXPONENTIAL,
  beforeConnect: () => new Promise(go =>
    setTimeout(go, again ? Math.random() * 3000 : 0)),
});
client.onConnect = () => {          // 다시 붙을 때마다 다시 구독해요
  again = true;
  client.subscribe('/topic/rooms/7', m => show(JSON.parse(m.body)));
};
client.onStompError = () => client.deactivate();  // 거절이면 그만둬요
client.activate();
```

## 10. 장점과 단점

| 장점 | 단점 |
|---|---|
| 방, 구독, 오류 답장의 형식이 이미 있어요 | 짧은 글에는 봉투가 더 커요 |
| 스프링이 구독과 전달을 맡아요 | 안에서 여러 스레드를 거쳐 문제를 찾기 어려워요 |
| 바깥 브로커로 넓히기 쉬워요 | 받았다는 확인과 이어받기는 단순 브로커에 없어요 |

## 11. 관련 기술과 비교

| | 직접 만든 JSON | STOMP | MQTT |
|---|---|---|---|
| 형식 | 자유 | 글자, HTTP를 닮음 | 바이트, 아주 작음 |
| 구독 | 직접 만들어요 | 있어요 | 있어요. 주소에 와일드카드 |
| 받았다는 확인 | 직접 만들어요 | 규격에 있어요. 브로커마다 달라요 | 규격에 있어요. 세 단계 |
| 어울리는 곳 | 단순하거나 아주 빠른 서비스 | 스프링의 채팅과 알림 | 기기와 센서 |

Socket.IO는 STOMP와 다른 자기만의 형식을 써요. 그래서 보통의 WebSocket 손님과는 말이 안 통해요.

## 12. 실제 서비스 적용 사례

- **채팅**: 방마다 `/topic/rooms/{id}`를 두고, 저장한 뒤에 보내요.
- **나에게만 오는 알림**: 스프링은 `/user/queue/…`를 구독하면 그 사람의 연결에만 보내 줘요. 코드는 `convertAndSendToUser`예요.
- **바깥 브로커**: 공식 문서는 단순 브로커를 시작용으로 소개하고, 서버를 늘릴 때는 STOMP를 아는 브로커에 이어 주는 방법을 권해요.

## 13. 장애 상황과 해결 방법

### 13.1 채팅의 순서가 가끔 뒤바뀌어요

**상황**: 붙여넣은 여러 줄이나 봇의 답이 가끔 거꾸로 보여요. 개발 환경에서는 안 일어나요.

**원인**: 나가는 통로의 여러 스레드가 한 손님의 글을 나눠 써요. 한가할 때는 티가 안 나요.

**확인**: 번호를 붙인 글을 한꺼번에 보내고 받은 번호를 봐요. 실습의 `burst`와 같아요.

**임시 해결**: 화면이 메시지의 번호로 다시 줄을 세워요. **근본 해결**: `setPreservePublishOrder(true)`를 켜요. **재발 방지**: 저장할 때 방마다 번호를 매겨 화면도 빠짐과 뒤바뀜을 알아채게 해요.

### 13.2 서버를 두 대로 늘렸더니 메시지가 절반만 와요

**상황**: 같은 방인데 어떤 사람의 말은 보이고 어떤 사람의 말은 안 보여요.

**원인**: 단순 브로커의 구독 목록은 서버마다 따로예요. 다른 서버에 붙은 손님에게는 안 가요.

**확인**: 두 손님이 붙은 서버를 기록에서 견줘요. 같은 서버면 되고 다르면 안 돼요.

**임시 해결**: 한 대로 줄이거나 방마다 같은 서버로 보내요. **근본 해결**: 바깥 브로커나 Redis로 서버 사이에 전해요. **재발 방지**: 시험 환경도 서버를 두 대로 둬요.

### 13.3 로그인이 풀린 손님의 화면이 "연결 중"에 멈춰요

**상황**: 토큰이 만료된 손님만 끝없이 기다려요. 앱에는 오류가 남아요.

**원인**: 거절의 `ERROR`가 손님에게 안 갔어요. 들어오는 순서를 지키는 설정이 예외를 삼켰어요.

**확인**: 개발자 도구에서 `CONNECT`를 보낸 뒤 아무 프레임도 안 오는지 봐요.

**임시 해결**: 손님 쪽에 연결 제한 시간을 둬요. stompjs의 `connectionTimeout`이에요. **근본 해결**: 거절할 때 `ERROR`를 직접 보내요. **재발 방지**: 틀린 토큰과 남의 방 구독을 자동 시험에 넣어요.

## 14. 자주 하는 오해

- **"STOMP는 WebSocket을 대신한다."** 그 위에 얹는 형식이에요. TCP 위에서도 쓰여요.
- **"`/topic`은 모두에게, `/queue`는 한 명에게 간다."** 단순 브로커에서는 둘이 똑같이 동작해요. 이름만 다른 관례예요.
- **"연결할 때 로그인을 봤으니 안전하다."** 구독할 주소는 손님이 적어요. 구독마다 자격을 봐요.
- **"SockJS는 꼭 넣어야 안전하다."** 옛 브라우저를 위한 것이었어요. 넣으면 여러 요청이 같은 서버로 가야 해서 설정이 늘어요.
- **"STOMP를 쓰면 메시지가 안 사라진다."** 끊긴 동안의 메시지는 단순 브로커가 버려요.

## 15. 실습

**환경**: Docker. [[17-01_사용자_공간과_커널_공간|17-01 사용자 공간과 커널 공간]]의 상자에서 STOMP를 손으로 말해 보고, 크롬에 진짜 라이브러리를 붙여요.

**준비: 앱과 브라우저 라이브러리를 준비해요.**

```bash
cd _examples/17-01
docker run --rm -v "$PWD/../19-06/room:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
docker run --rm -v "$PWD/../19-06/web:/w" -w /w node:24 npm i
. ./lib.sh && up && . ../19-01/more.sh
app 19-06/room
```

**구독한 방에만 오기: mina에게는 `MESSAGE`가 오고 jun은 `None`이에요.**

```bash
box python3 /ex/19-06/say.py hello
```

**남의 방 구독하기: `ERROR`가 오고 1002로 닫혀요.**

```bash
box python3 /ex/19-06/say.py secret
```

**순서: 기본값은 여러 곳이 뒤바뀌고, 설정을 켜면 0군데예요.**

```bash
box python3 /ex/19-06/say.py burst 1000
app 19-06/room --order=true
box python3 /ex/19-06/say.py burst 1000
```

**크롬의 stompjs: 틀린 토큰은 거절되고, mina는 자기 말을 받아요.** 앱을 다시 켜도 스스로 돌아와요.

```bash
page 19-06/room.mjs 14 & sleep 5
app 19-06/room; wait
```

**SockJS의 두 길: nginx 뒤에서는 `xhr_send`가 7번이에요.**

```bash
front 19-06/nginx.conf
page 19-06/sock.mjs
```

**정리**: `docker rm -f front; down`

## 16. 핵심 요약

- STOMP는 WebSocket 메시지에 할 일과 받을 곳을 적는 글자 형식이에요.
- 스프링의 단순 브로커는 서버 한 대의 메모리에서만 통해요.
- 순서는 켜야 지켜지고, 구독 자격은 구독마다 봐야 해요.
- SockJS는 WebSocket이 막힌 손님이 실제로 있을 때만 써요.

- 실무에서 특히: 손님이 `/topic`으로 바로 보내지 못하게 막아요.
- 면접에서 특히: WebSocket은 길, STOMP는 그 위의 형식이라고 나눠 말해요.
- 장애 분석에서 특히: 서버가 여럿이면 두 손님이 같은 서버에 붙었는지부터 봐요.

## 17. 이해도 검증

1. **(객관식)** STOMP가 정하지 않은 것은?
   ① 프레임의 할 일 ② 헤더와 내용의 구분 ③ `/topic`의 뜻 ④ 심장 박동의 약속
2. **(단답형)** 받은 `MESSAGE`가 어느 구독의 것인지 알려 주는 헤더는?
3. **(단답형)** 스프링에서 나가는 메시지의 순서를 지키는 설정은?
4. **(계산)** 200명이 있는 방에 177바이트짜리 `MESSAGE`를 1초에 5번 보내요. 1초에 나가는 바이트는?
5. **(계산)** 손님의 심장 박동 값이 `5000,20000`, 서버가 `10000,10000`이에요. 손님은 몇 초마다 보내나요?
6. **(서술형)** 연결할 때 로그인을 확인했는데 구독 때 또 확인하는 까닭은?
7. **(동작 원리)** WebSocket이 막힌 길에서 SockJS는 서버의 소식을 어떻게 받나요?
8. **(장애 분석)** 서버를 늘린 뒤 같은 방인데 일부 메시지만 보여요. 무엇을 의심하나요?
9. **(설계)** 1초에 10번 위치를 보내는 배달 기사 5,000명의 서비스예요. STOMP를 쓸지 정하는 기준은?

> [!success]- 정답과 해설
> 1. **정하지 않은 것**: `/topic`의 뜻이에요. 받을 곳의 이름과 뜻은 서버가 정해요.
> 2. **구독을 알려 주는 헤더**: `subscription`이에요.
> 3. **순서를 지키는 설정**: `setPreservePublishOrder(true)`예요.
> 4. **나가는 바이트**: 200 × 177 × 5 = 1초에 177,000바이트예요.
> 5. **손님의 심장 박동**: 손님이 보낼 수 있는 5초와 서버가 바라는 10초 가운데 큰 10초예요.
> 6. **구독 때 또 확인**: 받을 곳은 손님이 마음대로 적는 글자예요. 로그인한 사람도 남의 방을 적을 수 있어요.
> 7. **막힌 길에서 받기**: 끝나지 않는 HTTP 응답 하나를 열어 두고 조각으로 받아요. 그것도 안 되면 Long Polling으로 받아요.
> 8. **일부만 보임**: 단순 브로커의 구독 목록이 서버마다 따로인 것을 의심해요.
> 9. **정하는 기준**: 메시지 하나의 봉투 크기 × 1초에 50,000개를 계산해요. 100바이트의 봉투만으로 1초에 5MB예요. 방과 구독이 단순하면 작은 형식을 직접 정하는 쪽이 나아요.

## 18. 예상 기술 면접 질문

**Q1. WebSocket을 쓰면서 STOMP를 왜 더하나요?**

- 답변: WebSocket은 메시지를 주고받는 길만 줘요. 어느 방에 보내는지, 무엇을 구독하는지는 정해 주지 않아요. STOMP를 얹으면 구독, 보내기, 오류의 형식이 정해지고 스프링이 구독자에게 나눠 주는 일을 맡아요.
- 꼬리 질문: 안 쓰는 편이 나은 때는요? (짧은 메시지를 아주 자주 보낼 때요. 봉투가 내용보다 커요.)

**Q2. 스프링의 단순 브로커를 서버 여러 대에서 쓰면 어떻게 되나요?**

- 답변: 구독 목록이 각 서버의 메모리에 있어서 다른 서버에 붙은 손님에게는 메시지가 안 가요. 바깥 브로커에 이어 주거나 Redis 같은 통로로 서버 사이에 전해야 해요.
- 꼬리 질문: 로드밸런서가 같은 손님을 같은 서버로 보내면 해결되나요? (아니요. 같은 방의 두 손님이 다른 서버에 붙는 것은 그대로예요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 프레임과 순서, 거절, SockJS의 요청은 직접 봤어요. 바깥 브로커에 잇는 방법과 MQTT는 문서로만 봤어요.

- [STOMP Protocol Specification 1.2](https://stomp.github.io/stomp-specification-1.2.html): 프레임, 받을 곳의 뜻은 서버가 정함, 심장 박동 계산
- [Spring Framework: STOMP](https://docs.spring.io/spring-framework/reference/web/websocket/stomp.html): 단순 브로커의 한계, 순서, 토큰 확인, 스레드 수
- [Spring Framework: SockJS Fallback](https://docs.spring.io/spring-framework/reference/web/websocket/fallback.html): 전송 방식의 종류와 주소 모양
- [Spring Framework 7.1.1 소스: OrderedMessageChannelDecorator](https://github.com/spring-projects/spring-framework/blob/v7.1.1/spring-messaging/src/main/java/org/springframework/messaging/simp/broker/OrderedMessageChannelDecorator.java): 예외를 기록만 하는 부분
- [stompjs 7.5.0 소스](https://github.com/stomp-js/stompjs): 재연결의 기본값 5초
- [sockjs-client](https://github.com/sockjs/sockjs-client): 하는 일과 마지막 판
