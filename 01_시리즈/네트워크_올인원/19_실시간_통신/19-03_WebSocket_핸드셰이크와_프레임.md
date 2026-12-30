---
id: "19-03"
title: "WebSocket 핸드셰이크와 프레임"
part: "19 실시간 통신"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, JDK 25, Spring Boot 4.2.1(Tomcat 11.0.30), nginx 1.29.8, 크롬 161"
tags: [network]
aliases: [WebSocket, 웹소켓, 101 Switching Protocols, Upgrade 헤더, Sec-WebSocket-Key, 프레임, 마스킹, opcode, wss, RFC 6455, RFC 8441, 확장 CONNECT, 전이중, Origin 검사]
---

# 19-03. WebSocket 핸드셰이크와 프레임

**채팅에서는 양쪽이 아무 때나 말하는데, 묻고 답하는 HTTP로 어떻게 만들까요?**

> **한 문장 답**: HTTP로 인사한 뒤 같은 연결을 **양쪽이 자유롭게 쓰는 길로** 바꿔요.

![[네트워크_19-03_대표.svg]]

**기억할 세 줄**

1. 시작은 HTTP 요청이에요. 서버가 101로 답하는 순간부터 HTTP가 아니에요.
2. 메시지마다 앞에 2바이트에서 14바이트만 붙어요.
3. 안 열리면 십중팔구 **프록시가 Upgrade를 안 넘겼거나** 출처가 달라요.

## 0. 학습 정보

- **목표**
  - 핸드셰이크의 요청과 답을 읽고 열쇠를 직접 계산해요.
  - 프레임의 바이트를 한 칸씩 풀어요.
  - nginx 뒤에서 400과 403이 나는 까닭을 가려요.
- **선행 지식**: [[12-02_HTTP_메시지_구조|12-02 HTTP 메시지 구조]], [[09-16_메시지_경계와_Head-of-Line_Blocking|09-16 메시지 경계와 Head-of-Line Blocking]], [[14-05_동일_출처_정책|14-05 동일 출처 정책]]
- **난이도**: 어려움
- **관련 장**: [[19-04_WebSocket_연결_유지와_종료|19-04 WebSocket 연결 유지와 종료]], [[19-06_STOMP와_SockJS|19-06 STOMP와 SockJS]], [[19-09_다중_서버의_WebSocket|19-09 다중 서버의 WebSocket]], [[20-09_Nginx와_Apache와_HAProxy와_Envoy|20-09 Nginx와 Apache와 HAProxy와 Envoy]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| HTTP Upgrade | 3 | 5 | 5 | 5 | 5 |
| 프레임과 가림 | 4 | 3 | 2 | 4 | 3 |
| 출처(Origin) 검사 | 3 | 5 | 4 | 4 | 4 |
| HTTP/2와 HTTP/3 위의 WebSocket | 3 | 2 | 4 | 3 | 3 |

## 1. 한 문장 정의

- **WebSocket은** HTTP 요청으로 시작해, 같은 TCP 연결 위에서 양쪽이 언제든 메시지를 보내는 프로토콜이에요.
- **핸드셰이크(handshake)는** HTTP에서 WebSocket으로 바꾸기로 약속하는 요청과 답이에요.
- **프레임(frame)은** 메시지에 종류와 길이를 붙인 한 덩어리예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 편지에서 전화로
> 편지로 "통화할까요?"를 물어요. 상대가 "네"라고 답장하면 그때부터는 전화예요. 누가 먼저 말해도 되고, 동시에 말해도 돼요.

**비유와 다른 점**은 선이에요. 전화는 새 회선을 걸지만, WebSocket은 편지를 주고받던 **바로 그 TCP 연결을** 이어 써요. 그래서 포트도 80과 443 그대로예요.

## 3. 등장 배경

채팅과 게임은 답을 기다리지 않고 말해야 해요. Long Polling으로는 말 한마디마다 요청과 답이 오갔어요.

TCP 소켓을 브라우저에 그냥 열어 주면 아무 서버에나 아무 바이트를 보낼 수 있어 위험해요. 2011년의 RFC 6455는 **HTTP로 허락을 받고** 정해진 모양의 덩어리만 보내게 했어요.

## 4. 핵심 개념

### 4.1 HTTP로 부탁하고 101로 허락해요

![[네트워크_19-03_열쇠.svg]]

요청에는 `Connection: Upgrade`와 `Upgrade: websocket`이 있어요. "이 연결을 WebSocket으로 바꾸고 싶어요"예요. 서버가 `101 Switching Protocols`로 답하면 바뀌어요.

열쇠와 답은 **비밀이 아니에요.** 규격에 적힌 문자열(`258EAFA5-…`)을 붙여 계산하는 것이라 누구나 할 수 있어요. WebSocket을 모르는 서버나 캐시가 실수로 101 비슷한 답을 주는 것을 걸러요.

로그인 확인은 이 요청에서 해요. 쿠키가 함께 오니까요. 바뀐 뒤에는 헤더가 없어요.

### 4.2 메시지 앞에는 몇 바이트만 붙어요

![[네트워크_19-03_크기.svg]]

TCP는 바이트가 이어진 줄이라 메시지의 경계가 없어요([[09-16_메시지_경계와_Head-of-Line_Blocking|09-16 메시지 경계와 Head-of-Line Blocking]]). 프레임이 앞머리에 길이를 적어 경계를 만들어요.

![[네트워크_19-03_프레임.svg]]

이 8바이트는 진짜로 보낸 값이에요. 종류는 글자(1), 이진(2), 닫기(8), 핑(9), 퐁(10)이 있어요.

길이 칸은 7비트라 125까지 적혀요. 더 길면 126이나 127을 적고 뒤에 2바이트나 8바이트를 더 써요.

### 4.3 브라우저가 보내는 내용은 가려요

가림 열쇠 `f0 47 6d 8a`로 한 바이트씩 XOR(두 비트가 다르면 1)해요.

- `h` = 68, 68 XOR f0 = **98**
- `i` = 69, 69 XOR 47 = **2e**

열쇠가 바로 앞에 적혀 있으니 **숨기는 기능은 없어요.** 숨기는 일은 TLS(`wss://`)가 해요.

목적은 중간의 캐시를 속이지 못하게 하는 거예요. 나쁜 사이트의 코드가 HTTP 요청처럼 생긴 메시지를 보내면, WebSocket을 모르는 옛 프록시가 진짜 요청으로 읽고 가짜 답을 저장할 수 있었어요. 프레임마다 새 열쇠로 섞으면 **선 위의 모양을 고를 수 없어요.**

**정확히 말하면** 브라우저에서 서버로 가는 방향만 가려요. 가리지 않고 보냈더니 Tomcat이 1002(규칙 위반)로 연결을 닫았어요.

### 4.4 열리지 않는 까닭은 대개 넷이에요

![[네트워크_19-03_안_열리는_까닭.svg]]

`Upgrade`와 `Connection`은 **바로 옆까지만 가는** 헤더라서([[12-09_HTTP_연결_관리|12-09 HTTP 연결 관리]]) nginx가 앱에 넘기지 않아요. 직접 다시 적어 줘야 해요.

https로 온 손님이 403을 받는 것은 출처 검사 때문이에요. 브라우저는 `Origin: https://www.example.com`을 보내는데, nginx가 TLS를 풀고 http로 부르니 스프링은 **서로 다른 출처로** 봐요. 원래 https였다고 알려 줘야 해요.

### 4.5 출처 검사는 서버가 직접 해요

WebSocket에는 CORS([[14-05_동일_출처_정책|14-05 동일 출처 정책]])가 없어요. 다른 사이트의 화면도 우리 서버로 연결을 열 수 있고, **손님의 쿠키가 따라올 수 있어요.** 검사하지 않으면 남의 화면이 손님의 채팅을 읽어요. 이때 오는 값이 `Origin: https://evil.example.net` 같은 낯선 출처예요.

그래서 서버가 핸드셰이크의 `Origin`을 봐요. 스프링은 기본으로 같은 출처만 받아요. 귀찮다고 `*`로 열면 이 방어가 사라져요.

### 4.6 HTTP/2에서는 연결 하나를 나눠 쓸 수 있어요

![[네트워크_19-03_HTTP2.svg]]

HTTP/2에는 `Upgrade`가 없어요. RFC 8441이 `CONNECT` 요청에 `:protocol websocket`을 붙이는 방법을 정했고, HTTP/3에는 RFC 9220이 있어요.

서버가 이 기능을 안다고 알려야 브라우저가 써요. nginx는 1.31판까지도 이 방식을 받지 않아서, 화면을 HTTP/2로 받은 크롬이 WebSocket만 **HTTP/1.1 연결을 새로** 열었어요. 잘 되니 걱정할 일은 아니에요.

## 5. 내부 구조

핸드셰이크에 쓰는 헤더예요.

| 헤더 | 값 | 빠지면 |
|---|---|---|
| `Connection` | `Upgrade` | 보통 요청으로 봐서 400 |
| `Upgrade` | `websocket` | 400 |
| `Sec-WebSocket-Version` | `13` | 426이나 400 |
| `Sec-WebSocket-Key` | 임의의 16바이트를 Base64로 | 400 |
| `Origin` | 화면의 출처(브라우저가 붙임) | 브라우저가 아닌 손님이에요 |
| `Sec-WebSocket-Protocol` | 메시지의 약속 이름 | 없어도 돼요([[19-06_STOMP와_SockJS\|19-06 STOMP와 SockJS]]) |
| `Sec-WebSocket-Extensions` | 압축 등 | 없어도 돼요 |

> [!note]- 더 깊이: 압축은 켜는 것이 좋을까
> 크롬은 `permessage-deflate`라는 압축을 늘 제안하고, Tomcat도 받아들였어요. 비슷한 JSON이 되풀이되면 크게 줄어요.
>
> 대신 연결마다 압축에 쓸 메모리가 들어요. 연결이 수만 개이고 메시지가 짧으면 메모리와 CPU가 더 아까워요. 이때는 끄고 재서 정해요.

> [!note]- 더 깊이: 큰 메시지는 어떻게 가나
> 메시지 하나를 여러 프레임으로 나눌 수 있어요. 앞 프레임들은 끝 표시가 0이고 마지막만 1이에요. 실습에서 9,000바이트를 돌려받을 때 Tomcat은 8,192바이트에서 한 번 나눴어요. 첫 바이트가 `81`이 아니라 `01`이었어요.
>
> 큰 파일 하나가 길을 막으면 뒤의 짧은 메시지와 핑도 기다려요. 파일은 HTTP로 올리고 주소만 채팅으로 보내는 편이 나아요.

## 6. 내부 동작 원리

1. 자바스크립트가 `new WebSocket("wss://www.example.com/chat")`를 불러요.
2. 브라우저가 새 TCP 연결과 TLS를 맺고, HTTP/1.1로 업그레이드 요청을 보내요.
3. 프록시가 `Upgrade`를 다시 적어 앱에 넘겨요.
4. 스프링이 출처와 열쇠를 보고 101로 답해요.
5. Tomcat이 이 연결을 HTTP 처리에서 떼어 WebSocket 처리로 넘겨요. 요청에 쓰던 스레드는 돌아가요.
6. nginx는 101을 보고 이 연결을 **양쪽으로 바이트만 나르는 관으로** 바꿔요.
7. 어느 쪽이든 프레임을 보내요. 받을 때마다 스레드를 잠깐 빌려 `handleTextMessage`를 불러요.

## 7. 시각화

```mermaid
sequenceDiagram
    participant B as 브라우저
    participant N as nginx
    participant A as 앱
    B->>N: GET /chat, Upgrade: websocket, Origin
    N->>A: Upgrade와 X-Forwarded-Proto를 적어 전달
    Note over A: 출처가 같은지, 열쇠가 있는지
    A-->>N: 101, Sec-WebSocket-Accept
    N-->>B: 101
    Note over B,A: 여기부터 프레임만 오가요
    B->>A: 가린 프레임 "hi"
    A->>B: 안 가린 프레임 "hi"
    A->>B: 먼저 보내는 프레임
```

## 8. 실제 데이터 예시

크롬이 보낸 요청에서 중요한 줄이에요.

```http
GET /chat HTTP/1.1
Host: localhost:7000
Connection: Upgrade
Upgrade: websocket
Origin: http://localhost:8080
Sec-WebSocket-Version: 13
Sec-WebSocket-Key: 5nCvgBmpvt6k1Cx2rz6wqg==
Sec-WebSocket-Extensions: permessage-deflate; client_max_window_bits
```

앱의 답과, 이어서 오간 프레임이에요. 앱이 보낸 쪽은 안 가려서 `68 69`가 그대로 보여요.

```text
HTTP/1.1 101
Upgrade: websocket
Connection: upgrade
Sec-WebSocket-Accept: 8Kb9KGBqcRm+ywv3FukCefKNwCQ=

보낸 프레임 8바이트: 81 82 f0 47 6d 8a 98 2e
받은 프레임 4바이트: 81 02 68 69
```

> [!quote]- 원본: 그림의 열쇠를 직접 계산하기
> RFC 6455에 실린 예예요. `openssl`로 같은 답이 나와요.
> ```bash
> printf '%s%s' dGhlIHNhbXBsZSBub25jZQ== \
>   258EAFA5-E914-47DA-95CA-C5AB0DC85B11 | openssl sha1 -binary | base64
> # s3pPLMBiTxaQ9kYGzzhZRbK+xOo=
> ```

**계산(앞머리의 크기)**: 200바이트를 보내면 길이가 125를 넘어요.

- 브라우저에서 앱으로: 2 + 길이 2 + 가림 열쇠 4 = 8바이트가 붙어 **208바이트**
- 앱에서 브라우저로: 2 + 길이 2 = 4바이트가 붙어 **204바이트**

실습에서 잰 값과 같아요. TLS를 쓰면 여기에 레코드의 포장이 더 붙어요.

## 9. 실제 코드 및 설정 예시

**코드: 스프링의 채팅방.** 들어온 말을 모두에게 전해요.

```java
@EnableWebSocket
public class App extends TextWebSocketHandler implements WebSocketConfigurer {
    final Set<WebSocketSession> room = ConcurrentHashMap.newKeySet();

    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(this, "/chat")
                .setAllowedOrigins("https://www.example.com");  // 바꿀 값
    }
    public void afterConnectionEstablished(WebSocketSession me) {
        room.add(me);
    }
    public void afterConnectionClosed(WebSocketSession me, CloseStatus why) {
        room.remove(me);
    }
    protected void handleTextMessage(WebSocketSession me, TextMessage message)
            throws Exception {
        for (var guest : room)
            synchronized (guest) { guest.sendMessage(message); }
    }
}
```

`synchronized`가 필요해요. 한 손님에게 **두 스레드가 동시에 쓰면** Tomcat이 오류를 내요. 느린 손님이 모두를 붙잡는 문제는 [[19-10_메시지_유실과_중복과_Backpressure|19-10 메시지 유실과 중복과 Backpressure]]에서 고쳐요.

**설정: nginx.** `map`은 업그레이드가 아닌 보통 요청도 같은 자리에서 받게 해요.

```nginx
map $http_upgrade $connection_upgrade { default upgrade; '' close; }

location /chat {
    proxy_pass http://app;
    proxy_http_version 1.1;                        # 1.29.7부터 기본값
    proxy_set_header Upgrade $http_upgrade;
    proxy_set_header Connection $connection_upgrade;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_read_timeout 60s;       # 바꿀 값: 핑의 간격보다 길게
}
```

**설정: 앱이 그 헤더를 믿게 해요.** 앞에 우리 프록시가 **있을 때만** 켜요. 없으면 손님이 값을 꾸밀 수 있어요([[20-07_실제_클라이언트_IP_식별|20-07 실제 클라이언트 IP 식별]]).

```properties
server.request.header.forwarded.strategy=framework
```

## 10. 장점과 단점

| 장점 | 단점 |
|---|---|
| 양쪽이 아무 때나 말해요 | 다시 붙기, 번호, 살아 있는지 확인을 모두 직접 만들어요 |
| 메시지마다 몇 바이트만 붙어요 | HTTP 캐시, 상태 코드, 접근 로그가 메시지에는 안 통해요 |
| 글자와 이진을 모두 보내요 | 연결이 서버 하나에 묶여 서버를 늘리기가 어려워요 |

## 11. 관련 기술과 비교

| 기준 | WebSocket | SSE | TCP 소켓 | gRPC 스트리밍 |
|---|---|---|---|---|
| 브라우저에서 | 돼요 | 돼요 | 안 돼요 | 양방향은 안 돼요 |
| 메시지의 경계 | 프레임 | 빈 줄 | 없음 | 길이 5바이트 머리 |
| 메시지의 뜻 | 직접 정함 | 종류와 번호 | 직접 정함 | `.proto`로 정함 |
| 다시 붙기 | 직접 | 브라우저가 | 직접 | 라이브러리가 일부 |

이름이 비슷하지만 **WebSocket과 운영체제의 소켓은 다른 것이에요.** WebSocket은 TCP 소켓 위에서 도는 프로토콜이에요.

## 12. 실제 서비스 적용 사례

- **고객 상담 채팅**: 손님과 상담원이 번갈아 말하고 "입력 중"도 보내요.
- **함께 편집하는 문서**: 글자 하나마다 양쪽으로 짧은 변경이 오가요.
- **시세 화면**: 서버가 주로 말하지만, 손님이 보고 싶은 종목을 자주 바꿔서 WebSocket을 많이 골라요.

## 13. 장애 상황과 해결 방법

### 13.1 내 컴퓨터에서는 되는데 서버에 올리면 400이에요

**상황**: 브라우저의 콘솔에 연결 실패만 보이고 닫힌 번호는 1006이에요. 앱의 답은 `Can "Upgrade" only to "WebSocket".`이에요.

**원인**: nginx가 `Upgrade` 헤더를 앱에 넘기지 않았어요.

**확인**: 앱에 직접 열면 101, nginx를 거치면 400이에요. 1006은 **"번호를 못 받고 끊겼다"는** 뜻이라 까닭을 알려 주지 않아요. 상태 코드는 개발자 도구의 네트워크 칸이나 nginx 로그에서 봐요.

**임시 해결**: Long Polling이나 SSE로 돌려요. **근본 해결**: `Upgrade`와 `Connection`을 다시 적어요. **재발 방지**: 배포 뒤 101이 오는지 자동으로 확인해요.

### 13.2 https를 켠 뒤로 403이에요

**상황**: http일 때는 되던 채팅이 인증서를 붙인 뒤 안 열려요.

**원인**: 로드밸런서가 TLS를 풀고 http로 불러서, 앱이 본 주소(http)와 `Origin`(https)이 달라요.

**확인**: 요청의 `Origin`과 앱이 받은 `Host`, `X-Forwarded-Proto`를 나란히 놓고 봐요.

**임시 해결**: `setAllowedOrigins("https://www.example.com")`로 정확한 출처를 적어요. **근본 해결**: `X-Forwarded-Proto`를 넘기고 앱이 읽게 해요. **재발 방지**: 허락할 출처를 설정 파일에 환경별로 적어요. `*`는 쓰지 않아요.

### 13.3 긴 글을 보낸 손님만 끊겨요

**상황**: 짧은 말은 되는데 긴 글을 붙여 넣으면 연결이 끊겨요. 닫힌 번호는 1009예요.

**원인**: Tomcat이 받는 글 하나의 한도가 8,192바이트예요. 넘으면 연결을 닫아요.

**확인**: 9,000바이트를 보낸 실습에서 `1009 The decoded text message was too big`이 왔어요.

**임시 해결**: 화면에서 글자 수를 막아요. **근본 해결**: `me.setTextMessageSizeLimit(65536)`처럼 필요한 만큼만 올려요. **재발 방지**: 화면의 한도와 서버의 한도를 함께 정해요. 연결 수 × 한도만큼 메모리를 쓸 수 있으니 크게 올리지 않아요.

## 14. 자주 하는 오해

- **"WebSocket은 새 포트를 열어야 한다."** 80과 443을 그대로 써요.
- **"가림 덕분에 안전하다."** 열쇠가 함께 가요. 도청은 `wss://`로 막아요.
- **"WebSocket은 HTTP보다 빠르다."** 같은 TCP라 한 번 오가는 시간은 같아요. 새 연결과 헤더를 되풀이하지 않는 만큼 아껴요.
- **"CORS 설정을 하면 막힌다."** WebSocket에는 CORS가 안 걸려요. 핸드셰이크의 `Origin`을 서버가 직접 봐야 해요.
- **"보낸 메시지는 꼭 도착한다."** 연결이 살아 있는 동안만 순서와 도착을 TCP가 지켜요. 끊기는 순간 버퍼에 있던 것은 사라져요([[19-10_메시지_유실과_중복과_Backpressure|19-10 메시지 유실과 중복과 Backpressure]]).

## 15. 실습

**환경**: Docker. [[17-01_사용자_공간과_커널_공간|17-01 사용자 공간과 커널 공간]]의 상자에 채팅 앱을, 그 앞에 nginx를 둬요.

**준비: 앱을 만들고 켜요.**

```bash
cd _examples/17-01
docker run --rm -v "$PWD/../19-03/chat:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
. ./lib.sh && up && . ../19-01/more.sh
app 19-03/chat; front 19-03/nginx.conf
raw() { box python3 /ex/19-03/raw.py "$@"; }
```

**손으로 만든 핸드셰이크와 프레임: 열쇠의 답이 같고, 8바이트를 보내 4바이트를 받아요.**

```bash
raw hi
```

**가리지 않고 보내기: 1002로 닫혀요.**

```bash
raw hi 8080 --no-mask | tail -1 | tail -c 40
```

**길이 칸이 늘어나는 경우: 200바이트는 208바이트가 돼요.**

```bash
raw "$(printf 'x%.0s' {1..200})" | tail -2
```

**너무 긴 글: 1009로 닫혀요.** 한도를 올리면 돌아와요.

```bash
big=$(printf 'x%.0s' {1..9000}); raw "$big" | tail -1
app 19-03/chat --max=65536; raw "$big" | tail -1
```

**진짜 크롬으로 여섯 자리에서 열기: nginx 기본값, 다른 출처, https가 실패해요.**

```bash
app 19-03/chat; page 19-03/tabs.mjs
docker logs front 2>&1 | grep chat
```

**앱에 https를 알리면: nginx의 HTTP/2 줄도 열려요.**

```bash
app 19-03/chat --server.request.header.forwarded.strategy=framework
page 19-03/tabs.mjs | grep nginx
```

**정리**: `docker rm -f front; down`

## 16. 핵심 요약

- HTTP 요청으로 부탁하고 101을 받으면 같은 연결이 양방향 길이 돼요.
- 프레임의 앞머리는 종류와 길이예요. 브라우저가 보낸 것만 가려요.
- 가림은 비밀이 아니라 중간의 캐시를 지키려는 장치예요.
- 프록시에서는 `Upgrade`를 다시 적고, 앱에서는 출처를 검사해요.

- 실무에서 특히: 배포한 환경에서 101이 오는지부터 확인해요.
- 면접에서 특히: 핸드셰이크, 프레임, 출처 검사를 순서대로 말해요.
- 장애 분석에서 특히: 1006은 까닭이 아니에요. 상태 코드가 400인지 403인지 봐요.

## 17. 이해도 검증

1. **(객관식)** WebSocket으로 바뀌었다는 상태 코드는?
   ① 100 ② 101 ③ 200 ④ 426
2. **(단답형)** 브라우저가 보내는 프레임을 가리는 까닭은?
3. **(단답형)** HTTP/2 위에서 WebSocket을 열 때 쓰는 메서드는?
4. **(계산)** 브라우저가 100바이트 글을 보내요. 프레임은 몇 바이트인가요?
5. **(계산)** 앱이 70,000바이트를 한 프레임으로 보내요. 앞머리는 몇 바이트인가요?
6. **(서술형)** WebSocket 서버가 `Origin`을 검사해야 하는 까닭은?
7. **(동작 원리)** 첫 두 바이트가 `81 05`예요. 무엇을 알 수 있나요?
8. **(장애 분석)** 앱에 직접 열면 되는데 도메인으로 열면 403이에요. 무엇을 견주나요?
9. **(설계)** 채팅에 사진을 보내는 기능을 넣어요. 사진을 WebSocket으로 보낼까요?

> [!success]- 정답과 해설
> 1. **바뀐 상태 코드**: 101 Switching Protocols예요.
> 2. **가리는 까닭**: WebSocket을 모르는 프록시가 메시지를 HTTP 요청으로 잘못 읽고 캐시를 더럽히는 공격을 막아요.
> 3. **HTTP/2의 메서드**: `CONNECT`에 `:protocol websocket`을 붙여요.
> 4. **100바이트의 프레임**: 2 + 가림 열쇠 4 + 100 = 106바이트예요. 125까지는 길이가 7비트에 들어가요.
> 5. **70,000바이트의 앞머리**: 65,535를 넘어서 길이에 8바이트를 더 써요. 2 + 8 = 10바이트예요.
> 6. **출처를 검사하는 까닭**: CORS가 막아 주지 않아 다른 사이트의 화면도 연결을 열 수 있어요. 손님의 쿠키가 함께 오면 그 화면이 손님의 메시지를 읽고 보내요.
> 7. **`81 05`의 뜻**: 끝 표시가 1이고 종류가 글자예요. 가림 표시가 0이고 길이는 5예요. 안 가렸으니 서버가 보낸 것이에요.
> 8. **403의 원인**: `Origin`과 앱이 본 주소를 견줘요. TLS를 앞에서 풀었다면 `X-Forwarded-Proto`가 오는지, 앱이 그 헤더를 읽는지 봐요.
> 9. **사진 보내기**: 사진은 HTTP로 올리고 주소만 메시지로 보내요. 큰 메시지가 길을 막지 않고, 올리기를 다시 시도하기도 쉽고, 받을 때는 CDN을 써요.

## 18. 예상 기술 면접 질문

**Q1. WebSocket이 연결되는 과정을 설명해 주세요.**

- 답변: 브라우저가 HTTP GET에 `Upgrade: websocket`과 임의의 열쇠를 붙여 보내요. 서버는 출처를 확인하고, 열쇠로 계산한 값을 담아 101로 답해요. 그 뒤로 같은 TCP 연결에서 프레임을 양쪽이 자유롭게 보내요.
- 꼬리 질문: nginx 뒤에서는 무엇이 더 필요한가요? (`Upgrade`와 `Connection`은 한 칸만 가는 헤더라 다시 적어야 해요. 유휴 시간도 핑의 간격보다 길게 둬요.)

**Q2. HTTP 요청을 자주 보내는 것과 무엇이 다른가요?**

- 답변: 요청마다 붙던 수백 바이트의 헤더가 몇 바이트로 줄고, 서버가 먼저 말할 수 있어요. 대신 연결이 오래 살아 서버의 메모리와 배포, 서버 여러 대 사이의 전달을 따로 풀어야 해요.
- 꼬리 질문: 언제 쓰지 않나요? (서버만 말하면 SSE가, 드문 확인이면 Polling이 더 단순해요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 핸드셰이크, 프레임의 바이트, 400과 403, 1002와 1009, HTTP/2 위의 WebSocket은 직접 봤어요. HTTP/3 위의 WebSocket은 문서로만 봤어요.

- [RFC 6455: The WebSocket Protocol](https://www.rfc-editor.org/rfc/rfc6455): 열쇠의 계산, 프레임, 가리는 까닭
- [RFC 8441: Bootstrapping WebSockets with HTTP/2](https://www.rfc-editor.org/rfc/rfc8441): 확장 `CONNECT`
- [RFC 9220: Bootstrapping WebSockets with HTTP/3](https://www.rfc-editor.org/rfc/rfc9220): HTTP/3에서 같은 방법
- [Spring Framework: WebSocket API](https://docs.spring.io/spring-framework/reference/web/websocket/server.html): 기본은 같은 출처만 허락
- [nginx: WebSocket proxying](https://nginx.org/en/docs/http/websocket.html): `Upgrade`를 넘기는 설정, 60초 한도
- [ngx_http_v2.c (nginx)](https://github.com/nginx/nginx/blob/master/src/http/v2/ngx_http_v2.c): HTTP/2의 `CONNECT`를 받지 않음
