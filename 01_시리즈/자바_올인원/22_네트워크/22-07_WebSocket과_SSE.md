---
id: "22-07"
title: WebSocket과 SSE
part: "[[22-00_네트워크_지도]]"
level: 3
since: "JDK 11 (java.net.http.WebSocket)"
checked_jdk: 25
status: review
prereq: ["[[22-05_HttpClient]]", "[[22-06_논블로킹_서버와_Netty_구조]]"]
aliases: [WebSocket, 웹소켓, SSE, Server-Sent Events, EventSource, text/event-stream, Last-Event-ID, 폴링, 짧은 폴링, 긴 폴링, long polling, 서버 푸시, 실시간, Upgrade, 101 Switching Protocols, Sec-WebSocket-Key, Sec-WebSocket-Accept, 프레임, opcode, 마스킹, ping, pong, close 코드, "1000", WebSocket.Listener, request(n), 하트비트, 프록시 버퍼링]
tags: [java/network, level/3, interview]
---

# 22-07. WebSocket과 SSE — 서버가 먼저 말하는 두 가지 방법

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(22-05) HTTP는 클라이언트가 묻고 서버가 답하는 구조였어요. 그런데 주문 상태, 채팅, 주가처럼 **서버에서 먼저 일이 생기는** 경우가 있어요. 이 노트는 그걸 클라이언트에게 알리는 방법들이에요.
> **이 노트**에서는 서버에서 생긴 일 5개를 네 방식으로 받아 봤어요. 0.5초마다 묻는 **짧은 폴링**은 지연이 평균 **약 300ms**(최대 0.5초), 일이 생길 때까지 붙잡고 기다리는 **긴 폴링**은 3\~5ms였지만 요청이 5번, **SSE**는 연결 1개로 2\~3ms, **WebSocket**은 연결 1개로 약 1ms였어요. JDK의 WebSocket 클라이언트를 손으로 만든 서버에 붙여 핸드셰이크, 마스크, 조각난 메시지, ping/pong, close를 프레임 단위로 봤고, `request(1)`을 잊으면 메시지 4개 중 **1개만** 오는 것도 확인했어요. SSE는 연결이 끊기자 `Last-Event-ID: 3`으로 다시 붙어 4번부터 이어 받았어요.
> **다음**은 주고받는 데이터의 모양이에요: [[22-08_데이터_포맷과_원격_호출|22-08 데이터 포맷과 원격 호출]]
>
> **본편** 약 40분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **SSE(Server-Sent Events)는 평범한 HTTP 응답을 끝내지 않고 열어 둔 채 `text/event-stream` 형식의 글자 이벤트를 계속 흘려보내는 **서버 → 클라이언트 한 방향** 통로예요. WebSocket은 HTTP로 시작해 `101 Switching Protocols`로 연결을 넘겨받은 뒤, 같은 TCP 연결 위에서 **양방향**으로 프레임을 주고받는 별도 프로토콜이에요. 둘 다 "연결을 오래 열어 두는" 방식이라 22-06의 연결 비용 이야기가 그대로 적용돼요.**

> [!tip] 🏭 자바 공장 비유 — 본사에 소식 묻기
> - **짧은 폴링** = 지점이 30분마다 본사에 전화해 "새 소식 있어요?" 대부분 "없어요"로 끝나고, 소식이 생겨도 다음 전화 때까지 몰라요.
> - **긴 폴링** = 전화를 걸어 놓고 본사가 소식이 생길 때까지 수화기를 들고 기다리다 말해 줘요. 한 번 듣고 끊으면 다시 걸어요.
> - **SSE** = 본사의 **사내 방송**. 한 번 채널을 맞춰 두면 소식이 생길 때마다 흘러나와요. 지점은 듣기만 해요. 방송이 끊기면 "몇 번 소식까지 들었어요"라고 말하고 다시 맞춰요.
> - **WebSocket** = 본사와 지점 사이의 **무전기**. 누구든 아무 때나 말할 수 있어요.
>
> **비유가 깨지는 지점**: 무전기도 방송도 그 사이의 **중계소**(프록시·로드 밸런서)가 조용한 채널을 몰래 끊거나(유휴 시간 제한), 소식을 모아 두었다 한꺼번에 전하기도(버퍼링) 해요. 연결을 오래 여는 방식은 중간 장비와의 싸움이 절반이에요(실무 사고).

## 2. 네 방식 비교 — 지연과 요청 수

서버에서 일이 300ms부터 200ms 간격으로 5개 생기고, 클라이언트가 네 방식으로 받았어요. 지연은 "서버에서 일이 생긴 순간 → 클라이언트가 받은 순간"이에요.

```text
① 서버가 알릴 일 5개를 받는 네 방식                                                          (실측, 세 번)
  짧은 폴링(0.5초마다)  HTTP 요청·연결 3번, 받은 이벤트 5개, 지연 평균 282~314 ms · 최대 480~508 ms
  긴 폴링               HTTP 요청·연결 5번, 받은 이벤트 5개, 지연 평균 2.3~4.7 ms · 최대 3.2~7.6 ms
  SSE                  HTTP 요청·연결 1번, 받은 이벤트 5개, 지연 평균 2.2~2.9 ms · 최대 5.5~8.5 ms
  WebSocket            HTTP 요청·연결 1번, 받은 이벤트 5개, 지연 평균 1.0~1.3 ms · 최대 1.8~2.4 ms
```

| | 짧은 폴링 | 긴 폴링 | SSE | WebSocket |
|---|---|---|---|---|
| 지연 | 폴링 간격의 절반쯤(실측 약 300ms) | 거의 없음 | 거의 없음 | 거의 없음 |
| 요청 | 일이 없어도 계속 | 이벤트마다 1번 | 연결 1개 | 연결 1개 |
| 방향 | 클라 → 서버 묻기 | 클라 → 서버 묻기 | 서버 → 클라 | 양방향 |
| 형식 | 평범한 HTTP | 평범한 HTTP | HTTP 응답 + 글자 이벤트 | 별도 프로토콜(이진·글자 프레임) |
| 재연결·이어 받기 | 해당 없음 | 직접 | **표준**(`retry`, `Last-Event-ID`) | 직접 |
| 중간 장비 | 문제 없음 | 시간 제한 주의 | 버퍼링·시간 제한 주의 | 업그레이드 지원·시간 제한 주의 |

- **짧은 폴링**은 가장 단순하지만 지연이 폴링 간격에 묶이고, 아무 일이 없어도 요청이 계속 와요. 사용자 10만 명이 5초마다 물으면 초당 2만 요청이에요.
- **긴 폴링**은 지연은 없지만 이벤트마다 요청이 하나씩 새로 생겨요(5번). 이벤트가 몰리면 요청도 몰려요.
- **SSE**는 연결 하나로 계속 받아요. 평범한 HTTP라 방화벽·프록시를 대체로 그대로 지나가고, 브라우저의 `EventSource`가 끊기면 **알아서 다시 붙고 이어 받는** 기능까지 표준이에요. 대신 서버 → 클라이언트 한 방향, UTF-8 글자만이에요.
- **WebSocket**은 양방향이고 프레임 머리가 2~14바이트라 가장 가벼워요. 채팅, 협업 편집, 게임처럼 **클라이언트도 자주 보낼 때** 맞아요. 대신 재연결·이어 받기·메시지 순서 확인을 직접 만들어야 해요.

**핵심 정리** — 짧은 폴링은 지연이 간격에 묶이고(실측 약 300ms) 요청이 계속, 긴 폴링은 이벤트마다 요청, SSE·WebSocket은 연결 하나로 수 ms(실측). 서버 → 클라만이면 SSE, 양방향이면 WebSocket.

## 3. WebSocket — 핸드셰이크와 프레임

#### 핸드셰이크: HTTP로 시작해서 넘겨받기

```text
② WebSocket 핸드셰이크 — RFC 6455 본문의 예시 키                                              (실측)
  Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==  ("the sample nonce"의 base64)
  Sec-WebSocket-Accept = base64(SHA-1(키 + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11")) = s3pPLMBiTxaQ9kYGzzhZRbK+xOo=
```

클라이언트는 `GET` 요청에 `Upgrade: websocket`, `Connection: Upgrade`, `Sec-WebSocket-Version: 13`, 무작위 `Sec-WebSocket-Key`를 실어 보내요. 서버는 그 키에 고정된 GUID를 붙여 SHA-1 → base64한 값을 `Sec-WebSocket-Accept`로 돌려주며 `101 Switching Protocols`로 답해요. 이 계산은 비밀이 아니에요. "이 서버가 WebSocket을 **알고** 답했다"(평범한 HTTP 서버나 캐시가 엉뚱하게 답한 게 아니다)를 확인하는 장치예요. 101 뒤부터 같은 TCP 연결은 HTTP가 아니라 WebSocket 프레임이 오가요.

#### JDK 클라이언트 ↔ 미니 서버 — 프레임 관찰

JDK에는 WebSocket **클라이언트**(`java.net.http.WebSocket`, JDK 11)만 있고 서버는 없어서, 핸드셰이크와 프레임만 처리하는 미니 서버를 만들었어요.

```java
WebSocket ws = HttpClient.newHttpClient().newWebSocketBuilder()
        .buildAsync(URI.create("ws://127.0.0.1:8080/chat"), new WebSocket.Listener() {
            public CompletionStage<?> onText(WebSocket w, CharSequence data, boolean last) {
                System.out.println("받음: " + data);
                w.request(1);                                    // 다음 메시지 1개를 더 달라 — 잊으면 멈춰요(4절)
                return null;
            }
        }).join();
ws.sendText("hello", true);                                     // true = 메시지의 마지막 조각
ws.sendClose(WebSocket.NORMAL_CLOSURE, "bye");
```

```text
③ JDK WebSocket 클라이언트 ↔ 미니 WebSocket 서버                                             (실측)
  서버 쪽 기록:
  ← GET /chat HTTP/1.1  (upgrade: websocket, connection: Upgrade, sec-websocket-version: 13, sec-websocket-key: 무작위)
  → HTTP/1.1 101 Switching Protocols
  → [텍스트] "서버가 먼저: 공지 1" (요청 없이 서버가 보냄, 마스크 없음)
  ← [텍스트] FIN=1 MASK=1 길이=5 "hello"
  → [텍스트] "에코: HELLO"
  ← [텍스트] FIN=0 MASK=1 길이=5 "frag-"
  ← [이어짐] FIN=1 MASK=1 길이=4 "ment"
  → [텍스트] "에코: FRAG-MENT"
  ← [ping] FIN=1 MASK=1 길이=13 "살아 있니"
  → [pong] 같은 내용으로
  ← [close] FIN=1 MASK=1 길이=5 "코드 1000 "bye""
  → [close] 같은 코드로 답하고 TCP 종료
  클라이언트 쪽 기록:
  [클라] onOpen → onText "서버가 먼저: 공지 1" → onText "에코: HELLO" → onText "에코: FRAG-MENT" → onPong "살아 있니" → onClose 1000 "bye"
```

- **서버가 먼저 보낼 수 있어요.** 연결 직후 서버가 요청 없이 "공지 1"을 보냈고 클라이언트의 `onText`가 받았어요.
- **프레임 머리.** 첫 바이트는 FIN(메시지의 마지막 조각인가) + opcode(1 텍스트, 2 이진, 0 이어짐, 8 close, 9 ping, 10 pong), 둘째 바이트는 MASK 비트 + 길이(125까지는 그대로, 126이면 다음 2바이트, 127이면 다음 8바이트)예요(퀴즈 2). 그래서 작은 메시지의 머리는 2바이트(서버) 또는 6바이트(클라이언트, 마스크 키 4바이트 포함)예요. HTTP 요청마다 붙던 수백 바이트 헤더(22-05)와 비교돼요.
- **클라이언트 → 서버 프레임은 반드시 마스크해요.** 모든 `←` 프레임이 MASK=1이고, 서버 → 클라이언트는 마스크가 없어요. 무작위 4바이트로 내용을 XOR해서, 악의적인 웹페이지가 WebSocket 위에 HTTP처럼 보이는 바이트를 흘려 중간의 캐시 프록시를 속이는 공격을 막으려는 거예요. 암호화가 아니에요. 비밀은 `wss://`(TLS)로 지켜요.
- **메시지 하나를 여러 프레임으로.** `sendText("frag-", false)` + `sendText("ment", true)`는 FIN=0 텍스트 프레임 + FIN=1 이어짐 프레임으로 갔고, 서버는 둘을 합쳐 메시지 하나로 처리했어요. 큰 메시지를 메모리에 다 모으지 않고 흘려보낼 때 써요.
- **ping/pong, close.** ping을 받으면 같은 내용의 pong으로 답해야 해요(연결이 살아 있는지 확인). 닫을 땐 close 프레임에 **코드**(1000 정상, 1001 떠남, 1008 정책 위반, 1011 서버 오류)와 이유를 담아 서로 한 번씩 주고받은 뒤 TCP를 닫아요. 1006은 "close 프레임 없이 끊김"을 뜻하는, 실제로 보내지 않는 코드예요.

**핵심 정리** — WebSocket = HTTP `Upgrade` → `101` → 같은 TCP 위의 프레임. Accept = base64(SHA-1(키 + GUID))(실측 RFC 예시와 일치). 프레임 머리 2~14바이트, 클라 → 서버만 마스크(실측 MASK=1), FIN으로 조각, ping/pong, close 코드.

## 4. 흐름 제어와 SSE의 이어 받기

#### `request(n)` — 받을 만큼만 달라고 하기

```text
④ Listener에서 request(1)을 다시 부르지 않으면                                               (실측)
  서버는 4개를 보냈는데(공지 1 + 에코 3) 받은 것 1개: [서버가 먼저: 공지 1]
  request(10) 뒤 → 4개: [서버가 먼저: 공지 1, 에코: M1, M2, M3]
```

JDK의 `WebSocket.Listener`는 리액티브 스트림(14-19)처럼 **요청한 개수만큼만** 메시지를 넘겨줘요. 기본 `onOpen`이 `request(1)`을 한 번 부르니 첫 메시지는 오지만, `onText` 안에서 다시 `request(1)`을 부르지 않으면 그 뒤 메시지는 클라이언트 안에 쌓인 채 멈춰요. 처리하는 속도보다 빨리 오는 메시지에 밀려 쓰러지지 않게 하는 역압 장치예요(22-06). 또 `onText`가 `CompletionStage`를 돌려주면 그게 끝날 때까지 `data` 버퍼를 재사용하지 않아요. 비동기로 처리할 땐 그 약속을 지켜야 해요.

#### SSE — 형식과 이어 받기

```text
⑤ SSE — 이벤트 형식과 Last-Event-ID로 이어 받기                                               (실측)
  첫 연결에서 받은 날것의 줄:
    |retry: 300
    |: 주석은 콜론으로 시작해요 — 연결 유지용으로도 써요
    |
    |event: order
    |id: 1
    |data: {"no":1,
    |data: "item":"책"}
    |
  [서버] 연결 #1, Accept=text/event-stream, Last-Event-ID=null
  [클라] 이벤트 order id=1 data={"no":1,⏎"item":"책"}
  [클라] 이벤트 order id=2 …, id=3 …
  [클라] 연결이 끊김 → 300ms 뒤 Last-Event-ID=3로 다시 연결
  [서버] 연결 #2, Accept=text/event-stream, Last-Event-ID=3
  [클라] 이벤트 order id=4 …
  [클라] 이벤트 done id=5 data=끝
```

- **형식은 줄 단위 글자예요.** `필드: 값` 줄들이 모여 **빈 줄**에서 이벤트 하나가 끝나요. `data:` 줄이 여러 개면 줄바꿈으로 이어 붙여요. `event:`는 이벤트 이름(없으면 `message`), `id:`는 이어 받기 위한 번호, `retry:`는 재연결까지 기다릴 밀리초, `:`로 시작하면 주석이에요. 주석은 조용한 연결을 중간 장비가 끊지 않게 주기적으로 보내는 용도로 써요.
- **이어 받기가 표준이에요.** 클라이언트는 마지막으로 받은 `id`를 기억했다가, 끊기면 `retry` 뒤에 `Last-Event-ID` 헤더를 붙여 다시 연결하고, 서버는 그다음부터 보내요(실측: 3 → 4·5). 브라우저의 `EventSource`는 이걸 자동으로 해요. 자바에선 `HttpClient` + `BodyHandlers.ofLines()`로 직접 했어요. 서버는 최근 이벤트를 id와 함께 잠시 보관해야 이어 줄 수 있어요.
- **헤더를 바로 내보내세요.** 실습 중 JDK 내장 서버가 `sendResponseHeaders` 뒤 첫 본문을 쓸 때까지 헤더를 붙잡아 두어, 클라이언트가 연결됐는지조차 모르고 기다리는 일이 있었어요. 헤더 직후 `flush()`로 해결했어요. 프록시의 응답 버퍼링도 같은 문제를 만들어요(실무 사고).

> [!example]- 🔮 예측해 보기: 주문 알림을 SSE로 보내는 서비스가 개발 환경에선 즉시 도착하는데, 운영(앞에 nginx 프록시가 있음)에선 알림이 몇 분씩 늦다가 **한꺼번에 우르르** 도착해요. 서버 로그를 보면 이벤트는 제때 보냈어요. 무엇이 문제일까요? (클릭해서 정답 확인)
> **정답**: 중간 프록시가 응답을 **버퍼링**하고 있어요. nginx 같은 리버스 프록시는 기본으로 백엔드 응답을 일정 크기만큼 모았다가 클라이언트에 보내요. 평범한 응답엔 효율적이지만, SSE처럼 작은 이벤트를 띄엄띄엄 보내는 끝나지 않는 응답은 버퍼가 찰 때까지(또는 연결이 끝날 때까지) 클라이언트에 안 가요. 그래서 몇 분 뒤 버퍼가 차면 한꺼번에 도착해요. 응답 압축(gzip)도 같은 효과를 내요. 해결은 그 경로의 버퍼링과 압축을 끄는 거예요(nginx는 `proxy_buffering off` 또는 응답 헤더 `X-Accel-Buffering: no`, 그리고 `Cache-Control: no-cache`). 실습에서 JDK 내장 서버가 헤더를 붙잡았던 것과 같은 종류의 문제예요. 그리고 프록시의 읽기 시간 제한(기본 60초 등)보다 짧은 간격으로 주석 줄을 보내 연결을 유지해요.
> **흔한 오해**: "서버가 `flush()`했으니 클라이언트에 갔다" — 서버의 `flush()`는 **서버의 버퍼**를 비울 뿐이에요. 그 사이의 프록시·로드 밸런서·압축 계층이 다시 모을 수 있어요.
> **더 생각해 보기**: WebSocket은 이 문제가 덜해요. 왜일까요? (힌트: 101 뒤로는 프록시가 HTTP 응답으로 보지 않고 바이트를 그대로 넘겨요.)

**핵심 정리** — JDK `WebSocket.Listener`는 `request(n)`만큼만 넘겨줌(실측: 안 부르면 4개 중 1개). SSE = 빈 줄로 끝나는 `event`/`id`/`data`/`retry` 줄, 끊기면 `Last-Event-ID`로 이어 받기(실측 3 → 4). 헤더·버퍼를 바로 내보내고 중간 버퍼링을 꺼요.

## 5. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 짧은 폴링 지연 ≈ 간격의 절반(실측 약 300ms) · 긴 폴링은 이벤트마다 요청 · SSE·WebSocket은 연결 하나로 수 ms
> 2. SSE: HTTP 응답을 열어 둔 서버 → 클라 글자 이벤트, 재연결·`Last-Event-ID` 이어 받기가 표준
> 3. WebSocket: `Upgrade` → `101` → 같은 TCP 위의 양방향 프레임, Accept = base64(SHA-1(키 + GUID))
> 4. 프레임: FIN + opcode(1 텍스트, 2 이진, 0 이어짐, 8 close, 9 ping, 10 pong) + 길이(126 → 2바이트, 127 → 8바이트)
> 5. 클라 → 서버 프레임만 마스크(캐시 오염 방지, 암호화 아님 — 비밀은 `wss://`)
> 6. close 코드 1000 정상·1001 떠남·1011 서버 오류, 1006은 보내지 않는 "그냥 끊김"
> 7. JDK `WebSocket.Listener`: `request(1)`을 다시 불러야 다음 메시지(실측)
> 8. 중간 장비: 유휴 시간 제한 → 하트비트(ping, SSE 주석), 버퍼링 → 끄기

## 6. ✅ 스스로 설명해 보기

- [ ] 짧은 폴링·긴 폴링·SSE·WebSocket의 차이를 지연과 요청 수로 설명할 수 있다
- [ ] WebSocket 핸드셰이크에서 `Sec-WebSocket-Accept`가 무엇을 확인하는지 말할 수 있다
- [ ] WebSocket 프레임 머리의 구성과 마스킹의 이유를 말할 수 있다
- [ ] SSE의 이벤트 형식과 이어 받기를 설명할 수 있다
- [ ] JDK `WebSocket.Listener`의 `request(n)`이 하는 일을 말할 수 있다
- [ ] 연결을 오래 여는 방식이 프록시와 부딪치는 지점을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. SSE는 클라이언트도 같은 연결로 서버에 메시지를 보낼 수 있다
> B. WebSocket의 마스킹은 메시지 내용을 엿보지 못하게 하는 암호화다
> C. SSE 클라이언트는 끊긴 뒤 마지막으로 받은 id를 `Last-Event-ID` 헤더로 보내 이어 받을 수 있다
> D. WebSocket 연결은 HTTP 요청으로 시작한다
> E. 짧은 폴링의 알림 지연은 대략 폴링 간격에 좌우된다
> **정답**: C, D, E
> **해설**: SSE는 서버 → 클라이언트 한 방향이에요. 클라이언트가 보낼 땐 별도 HTTP 요청을 써요(A). 마스킹은 중간 캐시를 속이는 공격을 막는 장치이고 키가 프레임에 같이 실려 가서 비밀이 아니에요(B).

> [!example]- 🧩 퀴즈 2: WebSocket 프레임 머리를 직접 만들어 봐요. 출력 세 줄은? (클릭해서 정답 확인)
> ```java
> import java.io.ByteArrayOutputStream;
> import java.nio.charset.StandardCharsets;
> import java.security.MessageDigest;
> import java.util.Base64;
> import java.util.HexFormat;
>
> public class Quiz {
>     static String head(int opcode, int length) {
>         ByteArrayOutputStream f = new ByteArrayOutputStream();
>         f.write(0x80 | opcode);                                  // FIN + opcode
>         if (length < 126) f.write(length);
>         else if (length < 65536) { f.write(126); f.write(length >> 8); f.write(length); }
>         else { f.write(127); for (int i = 7; i >= 0; i--) f.write((int) ((long) length >> (8 * i))); }
>         return HexFormat.ofDelimiter(" ").formatHex(f.toByteArray());
>     }
>
>     public static void main(String[] args) throws Exception {
>         System.out.println(head(1, 2) + " | " + head(1, 200) + " | " + head(2, 70000));
>
>         byte[] close = { (byte) 0x88, 0x02, 0x03, (byte) 0xE8 };
>         System.out.println((close[0] & 0x0F) + " " + (close[1] & 0x7F) + " " + (((close[2] & 0xFF) << 8) | (close[3] & 0xFF)));
>
>         String key = "dGhlIHNhbXBsZSBub25jZQ==";
>         byte[] sha1 = MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII));
>         String accept = Base64.getEncoder().encodeToString(sha1);
>         System.out.println(sha1.length + " " + accept.length() + " " + accept);
>     }
> }
> ```
> **정답**:
> ```text
> 81 02 | 81 7e 00 c8 | 82 7f 00 00 00 00 00 01 11 70
> 8 2 1000
> 20 28 s3pPLMBiTxaQ9kYGzzhZRbK+xOo=
> ```
> **해설**: ① 첫 바이트는 FIN(0x80) + opcode라 텍스트는 `81`, 이진은 `82`예요. 길이 2는 그대로 `02`, 200은 125를 넘어 `7e`(126) 뒤에 2바이트 `00 c8`, 70000은 65535를 넘어 `7f`(127) 뒤에 8바이트 `00 00 00 00 00 01 11 70`(0x11170 = 70000)이에요. 모두 빅 엔디언(22-01)이고, 서버가 보내는 프레임이라 마스크 비트가 0이에요. ② `88`은 FIN + opcode 8(close), 길이 2, 본문 `03 e8`은 close 코드 1000(정상 종료)이에요. ③ SHA-1은 20바이트, base64는 3바이트를 4글자로 바꾸니 20바이트 → 28글자(마지막 `=` 채움 포함)예요. 값은 RFC 6455 본문의 예시와 같아요(실측 ②). 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[22-08_데이터_포맷과_원격_호출|22-08 데이터 포맷과 원격 호출]] — 이 통로들로 무엇을 실어 보낼지: JSON(Jackson의 원리), XML, Protobuf, 그리고 RMI에서 gRPC까지.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(JDK WebSocket 클라이언트의 구조, 서버 쪽 선택지, HTTP/2 위의 WebSocket과 SSE, 수평 확장) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/22-07/` (`PushLab.java` — ① 네 방식 비교, ② 핸드셰이크 계산, ③ JDK 클라이언트 ↔ 미니 서버, ④ `request(n)`, ⑤ SSE 이어 받기 / `MiniWsServer.java` — 핸드셰이크·프레임·마스크·ping·close만 하는 미니 WebSocket 서버 / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/22-07
> java -Dstdout.encoding=UTF-8 PushLab.java
> java -Dstdout.encoding=UTF-8 quiz/Quiz.java
> ```
> **변형 과제**
> 1. ①의 짧은 폴링 간격을 100ms로 줄여 보세요. 지연과 요청 수는 어떻게 바뀌나요? 사용자 10만 명이면 서버가 받는 초당 요청은요?
> 2. `MiniWsServer`가 마스크 없는 클라이언트 프레임을 받으면 연결을 1002(프로토콜 오류)로 닫게 바꿔 보세요. RFC는 서버에게 무엇을 요구하나요?
> 3. ⑤의 서버가 이벤트를 보관하지 않고 재연결 때 처음부터 다시 보내게 바꿔 보세요. 클라이언트는 중복을 어떻게 걸러야 하나요(22-03의 순서 번호와 같은 문제)?

### 🔬 내부 동작

#### JDK WebSocket 클라이언트의 구조

`newWebSocketBuilder()`는 `HttpClient`의 연결과 셀렉터 스레드(22-05)를 그대로 써요. 핸드셰이크는 HTTP/1.1 업그레이드로 하고, 101을 받으면 그 연결을 WebSocket 처리기가 넘겨받아요. 받는 쪽은 `request(n)`으로 요청한 개수만큼만 `Listener`를 부르고(실측 ④), 보내는 쪽은 `sendText`가 `CompletableFuture`를 돌려줘서 **이전 전송이 끝나기 전에 또 보내면** `IllegalStateException`이에요. 보내기도 한 번에 하나씩 이어 붙여야 해요. 마스크 키는 프레임마다 새로 뽑고, 서버가 보낸 ping에는 클라이언트 구현이 알아서 pong으로 답해요(`onPing`은 알림만 받아요).

#### 서버 쪽 선택지

JDK에는 WebSocket·SSE 서버 API가 없어요. 서버는 Jakarta WebSocket(`@ServerEndpoint`, 구현체 Tyrus·톰캣·Undertow), 스프링의 `WebSocketHandler`·STOMP, 스프링 MVC의 `SseEmitter`나 WebFlux의 `Flux<ServerSentEvent>`, Netty의 `WebSocketServerProtocolHandler`(22-06) 같은 걸로 만들어요. 연결을 오래 붙잡으니 22-06의 모델 선택이 그대로 중요해요. 가상 스레드라면 연결마다 블로킹 루프로, 이벤트 루프라면 처리기로 만들어요.

#### HTTP/2 위의 WebSocket과 SSE

HTTP/1.1에서 브라우저는 출처당 연결을 6개 정도로 제한해서, SSE를 여러 탭에서 열면 연결이 바닥나는 문제가 있었어요. HTTP/2에선 SSE도 스트림 하나라 이 제한이 사라져요(22-05). WebSocket은 HTTP/2 위에서 `CONNECT` 메서드로 스트림 하나를 여는 방법(RFC 8441)이 있지만, JDK 클라이언트를 포함해 아직 HTTP/1.1 업그레이드가 흔해요.

#### 수평 확장

연결이 서버 한 대에 묶이니, 서버가 여러 대면 "사용자 A에게 보낼 이벤트가 A가 붙은 서버에 있는가"가 문제예요. 보통 이벤트를 메시지 브로커(레디스 pub/sub, 카프카)로 모든 서버에 뿌리고, 각 서버가 자기에게 붙은 연결에만 전달해요. 배포 때 서버를 내리면 그 서버의 연결이 한꺼번에 재연결을 시도해서(재연결 폭풍) 다른 서버에 몰려요. 재연결 대기에 무작위 지연(지터)을 넣고, SSE의 `retry`도 그 용도로 써요.

### 🕰️ 버전별 변화

| 시기 | 변화 | 근거 |
|---|---|---|
| 2006 | Opera가 SSE를 처음 구현, 이후 HTML 표준(`EventSource`) | |
| 2011 | WebSocket 표준(RFC 6455) | |
| 2013 | 자바 EE 7의 WebSocket API(JSR 356) | |
| 2018 | WebSocket over HTTP/2(RFC 8441) | |
| JDK 11 (2018) | `java.net.http.WebSocket` 클라이언트(JEP 321) | 22-05 |
| JDK 21 | 가상 스레드 — 연결마다 블로킹 루프로 수만 연결을 붙잡기 | 14-15 |
| 2020~ | Jakarta EE로 패키지 이동(`jakarta.websocket`) | |

### 🔁 다른 언어로 치면

- **브라우저 JavaScript**: `new WebSocket(url)`과 `new EventSource(url)`이 표준이라 클라이언트 쪽은 가장 쉬워요. `EventSource`는 재연결·`Last-Event-ID`를 자동으로 해요.
- **Node.js**: `ws` 라이브러리, Socket.IO(WebSocket 위에 재연결·방·대체 전송을 얹은 자체 프로토콜). Socket.IO 서버엔 순수 WebSocket 클라이언트로 붙을 수 없어요.
- **Go**: `gorilla/websocket`, `nhooyr/websocket`. 연결마다 고루틴 두 개(읽기·쓰기)가 흔한 모양이에요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "실시간이면 무조건 WebSocket"
> **사실**: 서버 → 클라이언트 알림만이면 SSE가 더 단순하고, 재연결·이어 받기가 표준이며, 평범한 HTTP라 인프라를 덜 타요. 양방향이 잦을 때 WebSocket이에요.

> [!bug] 🙅 흔한 오해: "연결이 열려 있으면 살아 있는 것이다"
> **사실**: 중간 장비가 조용한 연결을 표에서 지우면 양쪽 다 모른 채 "열려 있다"고 믿어요(22-02의 반쯤 열린 연결). ping/pong이나 SSE 주석으로 주기적으로 확인해요.

> [!bug] 🙅 흔한 오해: "WebSocket 마스킹이 있으니 `ws://`도 안전하다"
> **사실**: 마스크 키는 프레임에 같이 실려 가요. 내용 보호는 `wss://`(TLS)로만 돼요.

### 🏭 20년차 실무 노트

- **인증은 연결할 때 한 번이 아니라 수명 동안.** WebSocket·SSE 연결은 몇 시간씩 살아요. 토큰이 만료되거나 권한이 바뀌어도 연결은 그대로라, 만료 시각에 서버가 닫거나 재인증 메시지를 요구해요. 브라우저의 WebSocket은 헤더를 못 붙여서 쿠키나 첫 메시지로 인증하고, 핸드셰이크 때 `Origin`을 검사해 다른 사이트가 사용자의 쿠키로 연결하는 걸 막아요(24장).
- **메시지에 순서 번호와 종류를 넣으세요.** 재연결 뒤 빠진 것을 채우고 중복을 거르려면 필요해요. SSE는 `id`가 그 자리예요.
- **연결 수를 지표로.** 서버당 열린 WebSocket·SSE 연결 수, 초당 재연결 수, 보내기 대기 바이트(22-06의 역압)를 봐요. 배포 때 연결을 천천히 흘려보내는(드레이닝) 절차도 정해 둬요.
- **중간 장비 설정을 문서로.** 로드 밸런서의 유휴 시간 제한, 프록시 버퍼링, 업그레이드 헤더 전달(`proxy_set_header Upgrade` 등)이 빠지면 개발 환경에선 되고 운영에서만 안 돼요.

> [!danger] 🔥 실무 사고 — 알림은 제때 보냈는데 몇 분 뒤 한꺼번에
> **증상**: 배달 앱의 "라이더가 출발했어요" 알림이 운영 환경에서만 3~5분씩 늦게, 여러 개가 한꺼번에 떴어요. 개발·스테이징에선 즉시 왔어요.
> **원인**: 알림은 SSE로 보냈는데, 운영에만 있는 nginx 앞단이 응답 버퍼링과 gzip 압축을 켜 두고 있었어요. 작은 이벤트들은 버퍼와 압축기 안에서 모였다가 일정 크기가 되거나 연결이 끝날 때 한꺼번에 나갔어요. 서버 로그엔 이벤트를 제때 `flush()`한 기록이 있어서 원인을 찾는 데 오래 걸렸어요. 게다가 nginx의 60초 읽기 시간 제한 때문에 조용한 연결이 1분마다 끊겨 재연결이 반복됐어요.
> **해결**: SSE 응답에 `X-Accel-Buffering: no`와 `Cache-Control: no-cache`를 붙이고 그 경로의 gzip을 껐어요. 서버가 20초마다 `: ping` 주석 줄을 보내 유휴 시간 제한에 걸리지 않게 했어요. 스테이징에 운영과 같은 프록시 설정을 넣었어요.
> **교훈**: 연결을 오래 여는 통신은 서버와 클라이언트 사이의 **모든 장비**가 그걸 이해해야 해요. 테스트 환경에 같은 중간 장비를 두세요.

### 🎤 면접 포인트

> [!question]- Q. 실시간 알림을 구현하려면 어떤 방법들이 있고, 어떻게 고르나요?
> **답변 뼈대**: 짧은 폴링은 일정 간격으로 묻는 가장 단순한 방법이지만 지연이 간격에 묶이고 일이 없어도 요청이 계속됩니다. 긴 폴링은 서버가 이벤트가 생길 때까지 응답을 붙잡아 지연은 없지만 이벤트마다 요청이 새로 생깁니다. SSE는 HTTP 응답을 끝내지 않고 text/event-stream으로 이벤트를 흘려보내는 서버에서 클라이언트로의 한 방향 통로로, 평범한 HTTP라 인프라 호환성이 좋고 재연결과 Last-Event-ID 기반 이어 받기가 표준입니다. WebSocket은 HTTP Upgrade로 시작해 같은 TCP 연결 위에서 양방향 프레임을 주고받아 채팅이나 협업처럼 클라이언트도 자주 보낼 때 맞지만, 재연결과 이어 받기는 직접 만들어야 합니다. 알림처럼 서버에서 클라이언트로만 보내면 SSE, 양방향이 잦으면 WebSocket을 고르고, 어느 쪽이든 연결을 오래 붙잡으므로 서버의 연결 모델, 프록시의 버퍼링과 유휴 시간 제한, 하트비트, 여러 서버에 이벤트를 뿌리는 브로커, 연결 수명 동안의 인증을 함께 설계합니다.
> **꼬리 질문** → "WebSocket 클라이언트 프레임은 왜 마스킹하나요?" → 악의적인 페이지가 WebSocket 위에 HTTP 요청처럼 보이는 바이트를 보내 WebSocket을 이해하지 못하는 중간 캐시 프록시를 속여 캐시를 오염시키는 공격을 막기 위해서입니다. 프레임마다 무작위 키로 XOR해서 공격자가 선 위의 바이트를 고르지 못하게 합니다. 암호화가 아니므로 기밀성은 wss로 지킵니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, 리눅스 6.18): `PushLab.java`(① 짧은 폴링·긴 폴링·SSE·WebSocket의 요청 수와 지연, 세 번, ② RFC 예시 키의 `Sec-WebSocket-Accept`, ③ JDK `WebSocket` 클라이언트와 `MiniWsServer`의 핸드셰이크·마스크·조각·ping/pong·close 1000, ④ `request(n)` 미호출 시 1개만 전달, ⑤ SSE 형식·`retry`·`Last-Event-ID` 이어 받기, 그리고 JDK 내장 서버가 헤더를 첫 본문까지 붙잡는 것과 `flush()`로 해결), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- RFC 6455(WebSocket: 핸드셰이크, 프레임, 마스킹 10.3절, close 코드), RFC 8441(HTTP/2 위의 WebSocket), WHATWG HTML 표준 "Server-sent events"(`text/event-stream`, `EventSource`, `Last-Event-ID`), `java.net.http.WebSocket`·`WebSocket.Listener` API 문서, JEP 321, JSR 356
