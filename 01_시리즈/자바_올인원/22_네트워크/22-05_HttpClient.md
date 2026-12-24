---
id: "22-05"
title: HttpClient
part: "[[22-00_네트워크_지도]]"
level: 3
since: "JDK 11 (java.net.http, JEP 321)"
checked_jdk: 25
status: review
prereq: ["[[22-02_TCP_소켓_프로그래밍]]", "[[22-04_URL·URI·InetAddress]]", "[[14-06_CompletableFuture_완전_정복]]", "[[14-15_가상_스레드]]"]
aliases: [HttpClient, java.net.http, HttpRequest, HttpResponse, BodyHandlers, BodyPublishers, sendAsync, HttpURLConnection, keep-alive, 연결 재사용, 커넥션 풀, HTTP/2, h2, h2c, ALPN, 멀티플렉싱, 스트림, 프레임, HPACK, SETTINGS, WINDOW_UPDATE, HTTP/3, QUIC, JEP 517, 리다이렉트, followRedirects, connectTimeout, HttpTimeoutException, HttpConnectTimeoutException, jdk.httpclient.keepalive.timeout, restricted header]
tags: [java/network, level/3, interview]
---

# 22-05. HttpClient — 하나 만들어 오래 쓰고, 시간 제한은 꼭

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(22-01~04) HTTP가 TCP 위의 글자라는 것, 연결을 맺고 닫는 비용, 주소와 이름을 다루는 법을 봤어요. 이 노트는 그걸 다 감싸 주는 JDK 표준 HTTP 클라이언트예요.
> **이 노트**에서는 서버 쪽에서 연결 수를 세며 클라이언트를 관찰했어요. 옛 `HttpURLConnection`은 시간 제한이 **기본 무한**이었고, 응답 본문을 안 읽으면 요청 3번에 **연결 3개**를 열었어요. `HttpClient` 하나로 차례로 10번 보내면 연결은 **1개**였지만, 요청마다 클라이언트를 새로 만들면 5번에 **5개**였어요. 손으로 만든 HTTP/2 서버에 붙이자 TLS 위에서 ALPN으로 `h2`를 고르고, 요청 4개가 **TCP 연결 하나** 위의 스트림 1·3·5·7로 오갔어요. 그리고 JDK 25의 `timeout()`은 헤더까지만 지켜서, 본문이 1.5초 늦게 온 응답은 300ms 제한에도 그대로 기다렸어요. 같은 코드를 JDK 26에서 돌리자 0.3초에 끊겼고요. 마지막으로 진짜 HTTP/3 서버를 띄워, `Version.HTTP_3`를 **어디에 적느냐에 따라** 첫 요청이 HTTP/2로 가기도, HTTP/3로 가기도 하는 걸 봤어요.
> **다음**은 연결 수만 개를 스레드 몇 개로 다루는 서버 쪽 이야기예요: [[22-06_논블로킹_서버와_Netty_구조|22-06 논블로킹 서버와 Netty 구조]]
>
> **본편** 약 45분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심

## 1. 한 문장으로, 그리고 비유

> **`java.net.http.HttpClient`(JDK 11)는 HTTP/1.1과 HTTP/2(JDK 26부터 HTTP/3)를 지원하는 표준 클라이언트예요. 불변 `HttpRequest`를 만들어 `send`(동기)나 `sendAsync`(`CompletableFuture`)로 보내고, 응답 본문을 어떻게 받을지는 `BodyHandler`가 정해요. 클라이언트 하나가 연결 풀과 스레드를 가지고 있어서, 애플리케이션에 하나 만들어 오래 공유하는 게 기본이에요.**

> [!tip] 🏭 자바 공장 비유 — 공장의 배송 담당 부서
> - **`HttpClient`** = 배송 부서. 트럭(TCP 연결)과 기사(스레드)를 거느려요. 부서를 매번 새로 차리면 트럭도 매번 새로 사요(4절 실측: 연결 5개).
> - **`HttpRequest`** = 배송 의뢰서. 한 번 쓰면 고칠 수 없고(불변), 같은 의뢰서를 여러 번 보낼 수 있어요.
> - **keep-alive** = 배송을 마친 트럭이 바로 돌아가지 않고 한동안(30초) 차고에서 대기하다 다음 배송에 다시 나가는 것.
> - **HTTP/1.1** = 트럭 한 대에 **한 번에 짐 하나**. 동시에 10건이면 트럭 10대(실측).
> - **HTTP/2** = 트럭 한 대에 **칸막이 여러 개**(스트림). 의뢰 4건이 한 트럭에 섞여 실려 가요(실측).
>
> **비유가 깨지는 지점**: 진짜 트럭은 한 칸에 사고가 나도 다른 칸은 멀쩡하지만, HTTP/2는 TCP 위에 있어서 패킷 하나가 사라지면 그 트럭의 **모든 칸**이 재전송을 기다려요(앞 막힘). 그래서 HTTP/3는 트럭 자체를 UDP 위의 QUIC으로 바꿨어요(6절).

## 2. 옛날 방식 — HttpURLConnection의 함정

```text
① HttpURLConnection(JDK 1.1)의 옛 함정                                                   (실측)
  기본 시간 제한: connectTimeout=0, readTimeout=0  (0 = 무한)
  404에 getInputStream() → FileNotFoundException: /missing
    본문은 getErrorStream()에: {"error":"없어요"} (상태 404)
  요청 3번, 본문을 끝까지 읽고 close → 서버가 본 연결 1개
  요청 3번, 본문을 안 읽음         → 서버가 본 연결 3개
```

- **시간 제한이 기본 무한이에요.** 상대가 응답하지 않으면 스레드가 영원히 멈춰요. 운영 장애의 단골 원인이었어요.
- **4xx·5xx를 예외로 던져요.** 404에 `FileNotFoundException`, 500엔 `IOException`. 오류 응답의 본문은 `getErrorStream()`으로 따로 읽어야 해요.
- **연결 재사용이 본문을 다 읽었는지에 달려 있어요.** 본문을 끝까지 읽고 닫아야 연결이 keep-alive 캐시로 돌아가요. 상태 코드만 보고 버리면 매번 새 연결이에요(실측 1개 vs 3개).
- 그 밖에 HTTP/2 미지원, 동기 API뿐, `PATCH` 메서드 미지원 같은 한계로 실무에선 Apache HttpClient·OkHttp를 써 왔고, JDK 11이 표준 대안을 내놨어요.

**핵심 정리** — `HttpURLConnection`: 시간 제한 기본 무한, 4xx·5xx는 예외(본문은 `getErrorStream`), 본문을 다 읽고 닫아야 연결 재사용(실측 1개 vs 3개).

## 3. HttpClient 기본 — 상태 코드는 예외가 아니에요

```java
// 애플리케이션에 하나 — 연결 풀과 스레드를 가지고 있어요
static final HttpClient CLIENT = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(2))                       // 연결 맺기 제한 (기본: 없음)
        .followRedirects(HttpClient.Redirect.NORMAL)                  // 기본은 NEVER
        .build();

HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.example.com/orders?page=2"))
        .timeout(Duration.ofSeconds(3))                               // 응답(헤더)까지 제한 (기본: 없음)
        .header("Accept", "application/json")
        .GET()
        .build();

HttpResponse<String> res = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
if (res.statusCode() / 100 != 2) throw new ApiException(res.statusCode(), res.body());   // 상태 확인은 내 몫

// POST
HttpRequest post = HttpRequest.newBuilder(URI.create("https://api.example.com/orders"))
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(json))
        .build();
```

```text
② HttpClient(JDK 11) 기본                                                               (실측)
  기본값: version=HTTP_2, followRedirects=NEVER, connectTimeout=Optional.empty
  GET /hello → 200 HTTP_1_1 "안녕" content-type=text/plain; charset=utf-8
  GET /missing → 예외 없이 404 {"error":"없어요"}  ← 상태 코드 확인은 내 몫
  GET /old (리다이렉트 NEVER) → 302 Location=/hello
  GET /old (NORMAL) → 200 "안녕" 최종 URI 경로 /hello, 이전 응답 302
```

- **4xx·5xx도 정상 응답이에요.** 예외는 연결 실패·시간 초과 같은 **전송 오류**에만 나요. 상태 코드를 안 보면 404 본문을 정상 데이터로 처리하는 버그가 생겨요.
- **리다이렉트는 기본으로 따라가지 않아요(NEVER).** 302를 그대로 돌려줘요. `NORMAL`은 따라가되 https → http로 내려가는 건 막고, `ALWAYS`는 그것까지 따라가요. 따라갔다면 `res.uri()`가 최종 주소, `previousResponse()`가 중간 응답이에요(실측).
- **`BodyHandlers`가 본문을 받는 방법을 정해요.** `ofString()`(문자 집합은 `Content-Type`의 `charset`, 없으면 UTF-8), `ofByteArray()`, `ofFile(path)`, `ofInputStream()`(흘려 읽기 — 반드시 닫기), `ofLines()`(줄 단위 `Stream`), `discarding()`(버림). 큰 응답을 `ofString()`으로 받으면 통째로 메모리에 올라가요.
- **`version=HTTP_2`가 기본이지만** 서버가 HTTP/2를 못 하면 HTTP/1.1로 내려가요. 실측의 JDK 내장 서버는 HTTP/1.1 전용이라 `HTTP_1_1`로 왔어요.
- **JDK 21부터 `HttpClient`는 `AutoCloseable`이에요.** `close()`가 진행 중인 요청을 마치고 연결과 스레드를 정리해요. 그 전엔 닫는 방법이 없어 GC에 맡겼어요.

**핵심 정리** — 클라이언트 하나를 공유, `connectTimeout`과 요청별 `timeout`은 직접 지정(기본 없음). 4xx·5xx는 예외가 아니라 상태 코드(실측), 리다이렉트 기본 NEVER(실측 302), 본문 처리는 `BodyHandlers`.

## 4. 선 위의 바이트 — 연결 재사용, HTTP/1.1과 HTTP/2

#### 실제로 보내는 요청과 연결 수

```text
③ HttpClient가 실제로 보내는 바이트                                                      (실측)
  [기본(HTTP_2) 클라이언트가 http://로] 받은 요청 헤더:
    GET /items?page=2 HTTP/1.1
    Connection: Upgrade, HTTP2-Settings
    Host: 127.0.0.1:44617
    HTTP2-Settings: (설정 값 base64 생략)
    Upgrade: h2c
    User-Agent: Java-http-client/(JDK 버전)
    → 서버가 업그레이드를 무시하고 HTTP/1.1로 답하자 response.version() = HTTP_1_1
  [version(HTTP_1_1)] 받은 요청 헤더:
    GET /items?page=2 HTTP/1.1
    Host: 127.0.0.1:44617
    User-Agent: Java-http-client/(JDK 버전)
④ 연결 재사용 — 서버가 본 연결 수
  같은 클라이언트로 차례로 10번 → 연결 1개 (keep-alive, 유휴 30초 뒤 정리)
  동시에 10번(HTTP/1.1 서버) → 연결 10개 — HTTP/1.1은 한 연결에 한 번에 요청 하나
  요청마다 HttpClient를 새로 만들면 5번 → 연결 5개
```

- **암호화 안 한 `http://`로 HTTP/2를 쓰려고 하면** 먼저 HTTP/1.1 요청에 `Upgrade: h2c` 헤더를 붙여 "HTTP/2로 바꿔도 될까요"를 물어봐요. 서버가 `101 Switching Protocols`로 답하면 그 연결이 HTTP/2가 되고, 무시하면 HTTP/1.1로 계속해요. 실무의 HTTP/2는 거의 다 `https://`라서 다음의 ALPN 방식이에요.
- **같은 클라이언트는 연결을 다시 써요.** 차례로 10번 보내도 연결 1개예요. 유휴 연결은 `jdk.httpclient.keepalive.timeout`(기본 30초) 뒤에 닫혀요. 그래서 **클라이언트를 요청마다 만들면** 매번 TCP·TLS 연결을 새로 맺고(5번에 5개), JDK 21 이전에는 닫는 방법조차 없어 스레드까지 쌓였어요.
- **HTTP/1.1은 한 연결에 한 번에 요청 하나예요.** 응답을 받아야 다음 요청을 보낼 수 있어서, 동시에 10개를 보내면 연결도 10개였어요. JDK 클라이언트의 HTTP/1.1 연결 풀은 기본으로 개수 제한이 없어요(`jdk.httpclient.connectionPoolSize=0`).

#### HTTP/2 — 한 연결 위의 여러 스트림

JDK에는 HTTP/2 서버가 없어서, TLS 소켓 위에 프레임만 읽고 짧은 응답을 주는 미니 서버(`H2Mini`)를 만들었어요.

```text
⑤ HTTP/2 — TLS + ALPN, 한 연결 위의 여러 스트림                                            (실측)
연결 #1: TLS TLSv1.3, ALPN 협상 결과 = h2
  ← 연결 서문 24바이트: "PRI * HTTP/2.0↵↵SM↵↵"
  ← SETTINGS 스트림 0 [HEADER_TABLE_SIZE=16384, ENABLE_PUSH=0, MAX_CONCURRENT_STREAMS=0,
                       INITIAL_WINDOW_SIZE=16777216, MAX_FRAME_SIZE=16384, MAX_HEADER_LIST_SIZE=393216]
  ← WINDOW_UPDATE 스트림 0 +33488897
  ← HEADERS 스트림 1 헤더 블록(HPACK) 43바이트, END_STREAM
  → HEADERS(:status 200, 1바이트) + DATA 15바이트 스트림 1
  ← SETTINGS 스트림 0 (ACK)
  ← HEADERS 스트림 3 헤더 블록(HPACK) 42바이트, END_STREAM
  ← HEADERS 스트림 5 헤더 블록(HPACK) 42바이트, END_STREAM     (응답은 각 요청 뒤에)
  ← HEADERS 스트림 7 헤더 블록(HPACK) 42바이트, END_STREAM
  첫 응답: HTTP_2 "stream 1 응답", 이어서 동시 3개: [stream 3 응답, stream 5 응답, stream 7 응답]
  TCP 연결 수 = 1
```

- **ALPN.** TLS 핸드셰이크 안에서 "어떤 응용 프로토콜을 쓸까"를 정해요. 클라이언트가 `h2`, `http/1.1`을 제안하고 서버가 `h2`를 골랐어요. 추가 왕복이 없어요.
- **프레임.** HTTP/2는 글자 대신 9바이트 머리(길이·종류·플래그·스트림 번호)를 단 **이진 프레임**이에요. 시작은 고정된 24바이트 서문과 SETTINGS(각자의 설정). `WINDOW_UPDATE`는 흐름 제어 창을 늘리는 프레임으로, 클라이언트가 연결 전체 창을 기본 65,535에서 33,554,432바이트(32MB)로 키웠어요.
- **스트림 = 요청·응답 한 쌍.** 클라이언트가 여는 스트림은 홀수(1, 3, 5, 7…)예요. 요청 4개가 **TCP 연결 하나** 위에서 각자의 스트림으로 오갔어요. 응답이 늦은 요청이 다른 요청을 막지 않고(HTTP/1.1의 "한 번에 하나" 해결), 연결을 여러 개 맺는 비용도 없어요. 어느 요청이 어느 번호를 받을지는 실행마다 달랐어요.
- **HPACK.** 헤더는 압축돼요. 같은 요청을 HTTP/1.1 글자로 쓰면 85바이트 남짓인데 헤더 블록은 42~43바이트였어요. 자주 쓰는 헤더는 번호 표(정적 표 61개 + 연결마다 쌓이는 동적 표)로, 값은 허프만 부호로 줄여요. 서버 응답의 `:status 200`은 정적 표 8번이라 **1바이트**(`0x88`)예요.

**핵심 정리** — 같은 클라이언트는 연결을 재사용(실측 10번 → 1개), 요청마다 새 클라이언트는 매번 새 연결(5번 → 5개). HTTP/1.1은 동시 요청마다 연결(10개), HTTP/2는 ALPN으로 협상하고 한 연결 위의 스트림으로 다중화(4개 → 1개), 헤더는 HPACK으로 압축.

## 5. 시간 제한 세 가지와 비동기

```text
⑥ 시간 제한 세 가지                                                                       (실측)
  connectTimeout 300ms, 연결이 안 맺어짐 → HttpConnectTimeoutException (303 ms)
  request.timeout 300ms, 헤더가 2초 뒤 → HttpTimeoutException: request timed out (308 ms)
  request.timeout 300ms, 헤더는 바로·본문은 1.5초 뒤 → 200 "앞부분 뒷부분" (1510 ms) ← JDK 25에선 본문엔 안 걸림
⑦ 응답 200ms짜리 요청 여러 개
  차례로 5개 send()                      →  1035~1050 ms
  sendAsync 50개 + CompletableFuture     →   281~312 ms (200 응답 50개)
  가상 스레드 50개가 각자 send()          →   260~284 ms (200 응답 50개)
```

- **`connectTimeout`**(클라이언트 설정)은 TCP·TLS 연결을 맺는 시간, **`timeout`**(요청 설정)은 요청을 보내고 **응답 헤더를 받을 때까지**의 시간이에요. JDK 25까지는 헤더가 온 뒤 본문이 아무리 늦어도 이 제한이 적용되지 않아 1.5초를 다 기다렸어요(실측). JDK 26부터는 `timeout`이 본문을 읽는 시간까지 덮어요. 같은 실습(`http3/TimeoutBody.java`)을 돌리면 JDK 25는 약 1,500ms 뒤 200을 받고, JDK 26·27은 **306~319ms**에 `HttpTimeoutException: request timed out`이 나요(`ofString`·`ofInputStream` 둘 다, 실측). JDK만 올려도 느린 본문이 예외로 바뀔 수 있으니, 올리기 전에 요청별 제한 값이 본문까지 감당하는지 봐요. 그 전 버전에서 본문까지 제한하려면 `sendAsync(...).orTimeout(...)`이나 `ofInputStream()`과 읽기 감시를 함께 써요.
- **동시에 보내는 방법 두 가지가 성능은 같아요.** `sendAsync`는 `CompletableFuture`를 돌려줘 `thenApply`·`allOf`로 엮고(14-06), 가상 스레드에서는 동기 `send()`를 그냥 써도 기다리는 동안 운반 스레드를 놓아줘요(14-15). 실측에서 50개가 둘 다 약 0.3초였어요. 코드가 읽기 쉬운 쪽은 가상 스레드 + `send()`예요. 동시에 몇 개까지 보낼지는 `Semaphore` 같은 걸로 직접 제한해요. 상대 서버도 받을 수 있는 양이 있어요.

> [!example]- 🔮 예측해 보기: 주문 서비스가 외부 배송 API를 `HttpClient`로 불러요. 클라이언트는 하나를 공유하고 `connectTimeout`도 2초로 걸었어요. 어느 날 배송 API가 응답 헤더는 바로 보내고 본문을 몇 분에 걸쳐 조금씩 보내는 고장이 났어요. 주문 서비스의 요청 처리 스레드가 전부 멈춰 버렸어요. 왜일까요? (클릭해서 정답 확인)
> **정답**: `connectTimeout`은 연결을 맺는 시간만 제한해요. 연결은 이미 잘 맺어졌어요. 요청별 `timeout()`을 걸었더라도 JDK 25까지는 **응답 헤더가 올 때까지만** 지켜요(실측: 300ms 제한에도 본문이 늦은 응답은 1.5초를 다 기다림). 헤더가 바로 왔으니 본문을 읽는 `send()`는 몇 분씩 블로킹되고, 요청 처리 스레드가 하나씩 거기 묶여 결국 전부 멈췄어요. 해결은 ① 본문까지 덮는 전체 마감 시간(`sendAsync(...).orTimeout(3, SECONDS)`나 JDK 26의 새 `timeout` 의미), ② 외부 호출을 별도 동시성 한도(`Semaphore`, 격벽) 안에서 하기, ③ 실패가 이어지면 잠시 호출을 끊는 회로 차단기예요.
> **흔한 오해**: "시간 제한을 걸었으니 아무리 늦어도 그 안에 끝난다" — 어느 **구간**에 걸린 제한인지 확인해야 해요. 연결, 헤더, 본문, 전체가 다 달라요.
> **더 생각해 보기**: 가상 스레드를 쓰면 스레드가 고갈되진 않아요. 그럼 이 장애는 사라질까요? 묶여 있는 다른 자원(연결, 메모리, 상대 서버의 처리량)은요?

**핵심 정리** — `connectTimeout` = 연결 맺기, `timeout` = 응답 헤더까지(JDK 25 실측: 본문엔 안 걸림, JDK 26부터 본문까지). 동시 요청은 `sendAsync` 또는 가상 스레드 + `send()`(실측 50개 약 0.3초), 동시 개수는 직접 제한.

## 6. HTTP/3 — JDK 26

HTTP/3는 HTTP/2의 스트림과 헤더 압축을 그대로 두고, 그 아래를 TCP + TLS 대신 **UDP 위의 QUIC**으로 바꿨어요(22-03). 스트림마다 따로 재전송해서 패킷 하나가 사라져도 다른 스트림이 기다리지 않고, 연결과 암호화 핸드셰이크를 한 번에 해서 첫 요청이 빨라요. 와이파이 → LTE처럼 주소가 바뀌어도 연결 ID로 이어져요. JDK 26의 `HttpClient`가 이를 지원해요(JEP 517). 기본 버전은 여전히 HTTP/2라 직접 켜야 해요.

그런데 여기엔 닭과 달걀 문제가 있어요. HTTP/2는 TCP 연결을 맺으면서 ALPN으로 "h2 할래요?"를 물으면 됐지만, HTTP/3는 **아예 다른 길**(UDP)이라 TCP로 물어볼 수가 없어요. 그래서 "이 서버가 HTTP/3를 하는지"를 **발견**하는 방법이 따로 필요해요. 서버가 다른 버전의 응답에 `Alt-Svc: h3=":443"` 헤더를 실어 "UDP 443으로도 와요"라고 알려 주는 방식이 표준이고, 아니면 클라이언트가 **일단 UDP로 두드려 보는** 수밖에 없어요.

```java
// JDK 26 이상
HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_3).build();          // 클라이언트 전체의 선호
HttpRequest req = HttpRequest.newBuilder(URI.create("https://localhost:8443/"))
        .version(HttpClient.Version.HTTP_3)                                                       // 이 요청의 선호
        .setOption(HttpOption.H3_DISCOVERY, HttpOption.Http3DiscoveryMode.ALT_SVC)                // 발견 방식: ANY · ALT_SVC · HTTP_3_URI_ONLY
        .build();
```

JDK에는 HTTP/3 **서버**가 없어서, HTTP/1.1·2·3를 모두 하는 Caddy를 도커로 띄우고 JDK 26 클라이언트로 불렀어요.

```text
⑧ 어떻게 HTTP/3로 가나 — 같은 주소로 세 번씩                                              (실측, JDK 26. JDK 27도 같음)
  서버가 보낸 Alt-Svc 헤더 → h3=":8443"; ma=2592000
  기본 클라이언트 → [HTTP_2, HTTP_2, HTTP_2]
  클라이언트 version(HTTP_3) → [HTTP_2, HTTP_3, HTTP_3]
  요청 version(HTTP_3) → [HTTP_3, HTTP_3, HTTP_3]
  요청 version(HTTP_3) + ALT_SVC → [HTTP_2, HTTP_3, HTTP_3]
  요청 version(HTTP_3) + HTTP_3_URI_ONLY → [HTTP_3, HTTP_3, HTTP_3]
  version 없이 ALT_SVC만 → [HTTP_2, HTTP_2, HTTP_2]
  version 없이 HTTP_3_URI_ONLY만 → [HTTP_2, HTTP_2, HTTP_2]
⑨ HTTP/3가 없는 서버(TCP만 열림)로 보내면
  요청 version(HTTP_3), 발견 방식 안 정함, 1번째 → HTTP_2 (2765~2776 ms)
  요청 version(HTTP_3), 발견 방식 안 정함, 2번째 → HTTP_2 (2~3 ms)
  ALT_SVC, 1번째 → HTTP_2 (7~12 ms)
  ALT_SVC, 2번째 → HTTP_2 (1~3 ms)
  HTTP_3_URI_ONLY, 1번째 → HttpConnectTimeoutException: quic connect timeout (5006~5009 ms)
  HTTP_3_URI_ONLY, 2번째 → HttpConnectTimeoutException: quic connect timeout (5004 ms)
⑩ HTTP/3로 요청 50개를 한꺼번에
  버전별 개수 {HTTP_3=50} | 서로 다른 연결 1개 | 서버가 본 프로토콜 [proto=HTTP/3.0]
```

- **적는 자리가 의미를 바꿔요.** 클라이언트에 `HTTP_3`를 적으면 "되면 좋겠다" 정도라, 첫 요청은 HTTP/2로 가고 `Alt-Svc`를 본 **두 번째부터** HTTP/3였어요. 요청에 적으면 "이 요청은 HTTP/3 먼저"라 첫 요청부터 HTTP/3였어요(⑧).
- **`H3_DISCOVERY`만으로는 아무 일도 안 일어나요.** 발견 방식은 버전을 `HTTP_3`로 골랐을 때만 의미가 있어요. 버전 없이 옵션만 준 두 줄은 `HTTP_3_URI_ONLY`인데도 전부 HTTP/2였고, 예외도 경고도 없었어요. 쓰기 쉬운 실수라 `response.version()`을 로그에 남겨 확인해요.
- **UDP가 막혀 있으면 첫 요청이 느려요.** HTTP/3가 없는 서버에 "먼저 HTTP/3"로 보내자, 답 없는 UDP를 기다리다 **약 2.8초** 뒤에야 HTTP/2로 내려갔어요(두 번째부터는 기억해 두고 바로 HTTP/2). 이 시간은 `connectTimeout`이 더 짧으면 그만큼 줄어요(1초로 바꾸자 1,016ms). `ALT_SVC`는 서버가 알려 주기 전엔 시도하지 않아 손해가 없었고, `HTTP_3_URI_ONLY`는 내려가지 않고 `connectTimeout`(5초)에 예외로 끝났어요(⑨). 회사 방화벽이 UDP 443을 막는 곳이 많으니 **모르는 서버에는 `ALT_SVC`가** 무난해요.
- **연결 하나에 50개.** HTTP/2처럼 QUIC 연결 하나 위의 스트림 50개로 오갔어요(⑩).

**핵심 정리** — HTTP/3 = HTTP/2의 의미 + QUIC(UDP). 스트림별 재전송으로 앞 막힘이 없고 핸드셰이크가 짧음. JDK 26에서 `Version.HTTP_3`로 켜고 기본은 여전히 HTTP/2. 클라이언트에 적으면 두 번째부터, 요청에 적으면 첫 번째부터(실측). UDP가 막힌 곳엔 `ALT_SVC`(실측: 아니면 첫 요청 약 2.8초).

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `HttpURLConnection`: 시간 제한 기본 무한, 4xx·5xx는 예외, 본문을 다 읽어야 재사용(실측 1개 vs 3개)
> 2. `HttpClient`는 앱에 하나 공유(실측: 요청마다 새로 만들면 5번 → 연결 5개), JDK 21부터 `close()`
> 3. 기본값: HTTP_2, 리다이렉트 NEVER, 시간 제한 없음 → `connectTimeout` + 요청별 `timeout` 직접
> 4. 4xx·5xx는 예외 아님 — 상태 코드 확인은 내 몫(실측 404)
> 5. HTTP/1.1: 한 연결에 한 번에 하나(동시 10 → 연결 10) / HTTP/2: ALPN `h2`, 한 연결 위 스트림 1·3·5·7(실측), HPACK
> 6. `timeout`은 JDK 25까지 응답 헤더까지만(실측 1.5초 대기), JDK 26부터 본문까지(실측 0.3초에 예외)
> 7. 동시 요청: `sendAsync` 또는 가상 스레드 + `send()`(실측 50개 약 0.3초), 개수 제한은 직접
> 8. JDK 26: `Version.HTTP_3`(QUIC, UDP), 기본은 여전히 HTTP/2. 요청에 적으면 첫 요청부터, `H3_DISCOVERY`만 적으면 효과 없음(실측). UDP가 막힌 곳은 `ALT_SVC`

## 8. ✅ 스스로 설명해 보기

- [ ] `HttpURLConnection`의 함정 세 가지를 말할 수 있다
- [ ] `HttpClient`를 공유해야 하는 이유를 연결 재사용과 함께 설명할 수 있다
- [ ] HTTP/1.1과 HTTP/2의 차이를 연결 수·프레임·스트림·HPACK으로 설명할 수 있다
- [ ] ALPN과 h2c 업그레이드가 각각 무엇인지 말할 수 있다
- [ ] `connectTimeout`과 요청 `timeout`이 덮는 구간을 구별할 수 있다
- [ ] HTTP/3가 무엇을 바꿨는지 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `HttpClient`로 보낸 요청이 500을 받으면 `IOException`이 난다
> B. 같은 `HttpClient`로 차례로 보낸 요청들은 같은 TCP 연결을 다시 쓸 수 있다
> C. HTTP/2에서는 요청 여러 개가 TCP 연결 하나 위에서 동시에 오갈 수 있다
> D. `HttpClient`의 리다이렉트 기본값은 같은 사이트 안에서는 자동으로 따라가는 것이다
> E. ALPN은 TLS 핸드셰이크 안에서 HTTP/2를 쓸지 정하는 방법이다
> **정답**: B, C, E
> **해설**: 상태 코드는 예외가 아니라 `statusCode()`로 와요(A, 실측 404). 리다이렉트 기본값은 `NEVER`라 302를 그대로 돌려줘요(D, 실측).

> [!example]- 🧩 퀴즈 2: 요청을 만들기만 하고 보내지는 않아요. 출력 네 줄은? (클릭해서 정답 확인)
> ```java
> import java.net.URI;
> import java.net.http.*;
> import java.util.List;
> import java.util.Map;
>
> public class Quiz {
>     public static void main(String[] args) {
>         URI u = URI.create("https://shop.example.com/orders");
>         HttpRequest get = HttpRequest.newBuilder(u).header("X-Id", "1").header("x-id", "2").build();
>         System.out.println(get.method() + " " + get.headers().allValues("X-ID") + " " + get.timeout().isPresent() + " " + get.version().isPresent());
>
>         HttpRequest post = HttpRequest.newBuilder(u).POST(HttpRequest.BodyPublishers.ofString("안녕")).build();
>         System.out.println(post.method() + " " + post.bodyPublisher().orElseThrow().contentLength());
>
>         try {
>             HttpRequest.newBuilder(u).header("Host", "other.example.com");
>             System.out.println("허용");
>         } catch (IllegalArgumentException e) {
>             System.out.println(e.getClass().getSimpleName() + ": " + e.getMessage());
>         }
>
>         HttpHeaders h = HttpHeaders.of(Map.of("Content-Type", List.of("text/plain")), (name, value) -> true);
>         System.out.println(h.firstValue("content-type").orElse("-") + " " + h.map().keySet());
>     }
> }
> ```
> **정답**:
> ```text
> GET [1, 2] false false
> POST 6
> IllegalArgumentException: restricted header name: "Host"
> text/plain [Content-Type]
> ```
> **해설**: ① 메서드를 안 정하면 GET이에요. `header()`는 **덧붙이기**라 같은 이름(대소문자 무시)에 값 두 개가 쌓여요. 바꾸려면 `setHeader()`예요. 이름은 대소문자를 가리지 않아 `X-ID`로도 찾아요(22-01). 시간 제한과 버전은 따로 정하지 않으면 비어 있어요. 요청 버전이 비면 클라이언트의 버전을 따르고, 시간 제한이 비면 **제한 없음**이에요. ② `ofString("안녕")`은 UTF-8 바이트 6개라 `Content-Length`가 6이에요. 글자 수 2가 아니에요(22-03 퀴즈와 같은 함정). ③ `Host`, `Connection`, `Content-Length`, `Expect`, `Upgrade`는 클라이언트가 직접 관리하는 **제한된 헤더**라 설정하면 예외예요(테스트용으로만 `jdk.httpclient.allowRestrictedHeaders`로 풀 수 있어요). ④ `HttpHeaders`의 조회는 대소문자를 무시하지만, `map()`의 키는 넣은 모양 그대로예요. 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[22-06_논블로킹_서버와_Netty_구조|22-06 논블로킹 서버와 Netty 구조]] — 서버 쪽에서 연결 수만 개를 스레드 몇 개로: Selector, 이벤트 루프, 파이프라인, 그리고 가상 스레드와의 비교.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`HttpClient`의 구조: 셀렉터 스레드와 실행기, 연결 풀, HTTP/2 흐름 제어, 재시도) → 버전별 변화 → 다른 언어·라이브러리로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/22-05/` (`HttpLab.java` — ①\~⑦, `H2Mini.java` — TLS + ALPN 위의 미니 HTTP/2 서버(프레임 기록, 응답은 `:status 200` 한 바이트 + DATA), ⑤는 `keytool`로 `work/`에 이틀짜리 임시 인증서를 만들고 끝나면 지워요 / `http3/` — JDK 26 이상이 필요한 실습: `Http3Lab.java`(⑧\~⑩, Caddy를 도커로 띄우고 끝나면 지워요), `Caddyfile`, `TimeoutBody.java`(본문까지 걸리는 `timeout`, 25에서도 돌아가요) / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/22-05
> java -Dstdout.encoding=UTF-8 HttpLab.java
> java -Dstdout.encoding=UTF-8 quiz/Quiz.java
> java -Djdk.httpclient.HttpClient.log=headers,frames:all -Dstdout.encoding=UTF-8 HttpLab.java 2>&1 | less   # 클라이언트 쪽 기록
> java -Dstdout.encoding=UTF-8 http3/TimeoutBody.java       # JDK 25와 26에서 각각
> java -Dstdout.encoding=UTF-8 http3/Http3Lab.java          # JDK 26 이상 + 도커
> ```
> **변형 과제**
> 1. ④의 동시 10개를 ⑤의 HTTP/2 서버로 보내면 연결이 몇 개인가요? `H2Mini`가 SETTINGS에 `MAX_CONCURRENT_STREAMS=2`를 보내게 바꾸면 클라이언트는 어떻게 하나요?
> 2. `H2Mini`가 응답 헤더에 `content-type`을 추가하게 해 보세요. HPACK 정적 표에서 `content-type`은 31번이에요. "이름은 표에서, 값은 글자로"인 표현을 직접 만들어 보세요.
> 3. ⑦에서 동시 요청을 500개로 늘리고 `Semaphore(20)`으로 동시 실행을 20개로 제한해 보세요. 걸린 시간과 서버가 본 연결 수는 어떻게 바뀌나요?
> 4. `Caddyfile`의 8443에서 `h3`를 빼고 ⑧을 다시 돌려 보세요. `Alt-Svc` 헤더와 일곱 줄 중 어느 줄이 어떻게 바뀔까요? 돌리기 전에 ⑨를 보고 먼저 적어 보세요.

### 🔬 내부 동작

#### HttpClient의 구조

`HttpClient` 하나는 **셀렉터 스레드** 하나(NIO `Selector`로 모든 연결의 읽기·쓰기 준비를 감시, 12-10)와 **실행기**(응답 처리와 `CompletableFuture` 완료를 돌리는 스레드 풀, 기본은 내부 캐시 풀이고 `executor()`로 바꿀 수 있음)를 가져요. 소켓 입출력은 논블로킹이라 동기 `send()`도 내부에선 `sendAsync`를 부르고 결과를 기다리는 모양이에요. 가상 스레드에서 이 기다림은 운반 스레드를 붙잡지 않아요. 연결 풀은 (호스트, 포트, 프록시, TLS 여부)별로 HTTP/1.1 유휴 연결 목록과 HTTP/2 연결을 따로 관리하고, 유휴 시간이 지나면 닫아요. 요청마다 클라이언트를 만들면 이 셀렉터 스레드와 풀이 매번 새로 생겨요.

#### HTTP/2의 흐름 제어

HTTP/2는 TCP의 흐름 제어(22-02)와 별도로 **스트림마다, 연결 전체에** 창을 둬요. 받는 쪽이 `WINDOW_UPDATE`로 "이만큼 더 보내도 된다"를 알려 줘요. 실측에서 JDK 클라이언트는 스트림 창을 16MB(`INITIAL_WINDOW_SIZE`), 연결 창을 32MB로 열었어요. 본문을 `ofInputStream()`으로 받고 읽지 않으면 그 스트림의 창이 닫혀 서버가 그 스트림으로는 못 보내지만, 다른 스트림은 계속 오갈 수 있어요. 한 연결을 여러 요청이 나눠 쓰기 때문에 필요한 장치예요.

#### 재시도와 멱등성

JDK 클라이언트는 연결이 맺어지기 전 실패(예: 풀에서 꺼낸 연결이 이미 닫혀 있었음)는 한 번 자동으로 다시 시도해요(`jdk.httpclient.disableRetryConnect`로 끔). 요청을 이미 보낸 뒤의 실패는 GET처럼 **멱등한** 요청만 다시 시도하고, POST는 기본으로 재시도하지 않아요(`jdk.httpclient.enableAllMethodRetry`). 같은 주문이 두 번 들어가지 않게 하려는 거예요(22-03의 중복 문제와 같은 이야기). 응용 수준에서 재시도할 때도 같은 원칙으로, POST에는 멱등성 키를 붙여요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| JDK 1.1 (1997) | `HttpURLConnection` | |
| 5 | `setConnectTimeout`·`setReadTimeout` | |
| 9 | `jdk.incubator.http` 인큐베이터(JEP 110) | |
| 11 | `java.net.http.HttpClient` 정식, HTTP/2, WebSocket(JEP 321) | 22-07 |
| 16 | `HttpRequest.newBuilder(기존 요청, 헤더 필터)` 복사 빌더 | |
| 21 | `HttpClient`가 `AutoCloseable`(`close`·`shutdown`·`awaitTermination`) | |
| 26 | HTTP/3(JEP 517), `timeout`이 본문 읽기까지, `BodyPublishers.ofFileChannel`, 본문 없는 GET에 `Content-Length` 안 보냄 | inside.java 2026-03-04 |

### 🔁 다른 언어·라이브러리로 치면

- **OkHttp**(안드로이드·코틀린에서 흔함): 연결 풀·HTTP/2·인터셉터. 시간 제한 기본값이 10초라 JDK보다 안전한 쪽이에요.
- **Apache HttpClient 5**: 연결 풀 설정(호스트당 최대 연결 등)이 세밀하고 오래 쓰인 기업 표준이에요.
- **스프링 `RestClient`·`WebClient`**: 위 클라이언트들(JDK `HttpClient` 포함)을 감싸는 상위 API예요. 6.1의 `RestClient`는 JDK `HttpClient`를 바닥으로 쓸 수 있어요(26장).
- **JavaScript `fetch`**: 브라우저·Node 모두 4xx·5xx에 예외를 던지지 않고 `response.ok`를 보게 해요. JDK `HttpClient`와 같은 설계예요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`HttpClient`는 가벼우니 요청마다 만들어도 된다"
> **사실**: 연결 풀과 셀렉터 스레드를 가진 무거운 객체예요. 요청마다 만들면 연결을 매번 새로 맺어요(실측 5번 → 5개).

> [!bug] 🙅 흔한 오해: "HTTP/2면 무조건 빠르다"
> **사실**: 연결 하나에 몰리는 만큼, 손실이 잦은 망에선 TCP의 앞 막힘 때문에 모든 스트림이 같이 느려져요. 그래서 HTTP/3가 나왔어요.

> [!bug] 🙅 흔한 오해: "요청에 `timeout`을 걸면 응답 전체에 시간 제한이 걸린다"
> **사실**: JDK 25까지는 응답 헤더까지만이에요(실측 1.5초 대기). 본문까지는 JDK 26부터예요(실측 0.3초에 예외).

> [!bug] 🙅 흔한 오해: "`HTTP_3_URI_ONLY`를 옵션으로 줬으니 HTTP/3로 갔을 것이다"
> **사실**: 버전을 `HTTP_3`로 고르지 않으면 발견 방식 옵션은 조용히 무시돼요. 실측에서 세 번 다 HTTP/2였어요. 무엇으로 오갔는지는 `response.version()`이 알려 줘요.

### 🏭 20년차 실무 노트

- **외부 호출 클라이언트 설정 체크리스트**: 공유 인스턴스, `connectTimeout`, 요청별 `timeout`(+ JDK 25 이하면 `orTimeout`으로 전체 마감), 동시 호출 한도, 재시도 정책(멱등한 것만, 지수 백오프 + 지터), 회로 차단기, 상태 코드 처리, 로그에 소요 시간과 상태 코드.
- **연결 유휴 시간을 상대보다 짧게.** 서버·로드 밸런서가 60초 유휴 연결을 끊는데 클라이언트가 그보다 오래 들고 있으면, 끊긴 연결로 보낸 첫 요청이 실패해요(22-02의 RST). JDK 기본 30초는 대체로 안전해요.
- **응답 본문을 반드시 소비하거나 닫으세요.** `ofInputStream()`을 열고 닫지 않으면 HTTP/1.1 연결이 풀로 돌아가지 못해요. `discarding()`으로 명시적으로 버려요.
- **디버깅은 내장 로그로.** `-Djdk.httpclient.HttpClient.log=errors,requests,headers,frames:all`이 요청·헤더·HTTP/2 프레임까지 보여 줘요. 운영에선 끄고요.

> [!danger] 🔥 실무 사고 — 요청마다 새 HttpClient, 사흘 뒤 OutOfMemoryError
> **증상**: 알림 발송 서비스가 배포 후 2~3일이면 응답이 느려지다가 `OutOfMemoryError: unable to create native thread`로 죽었어요. 스레드 덤프에 `HttpClient-…-SelectorManager` 스레드가 수천 개 있었어요.
> **원인**: 발송 메서드 안에서 `HttpClient.newHttpClient()`를 매번 만들고 있었어요. JDK 17이라 `close()`가 없었고, 클라이언트마다 셀렉터 스레드와 연결 풀이 생겨 GC가 클라이언트를 수거할 때까지 남았어요. 진행 중인 연결이 클라이언트를 붙잡고 있어 수거가 늦었고, 그사이 연결도 요청마다 새로 맺어(실측: 5번 → 5개) 상대 서버의 연결 수 제한에도 걸렸어요.
> **해결**: 클라이언트를 애플리케이션 시작 때 하나만 만들어 주입했어요. 시간 제한과 동시 호출 한도를 함께 넣었고, JDK 21로 올린 뒤에는 종료 시 `close()`를 부르게 했어요. 스레드 수와 열린 연결 수를 지표로 걸었어요.
> **교훈**: `HttpClient`는 "요청"이 아니라 "배송 부서"예요. 하나 차리고 오래 써요.

### 🎤 면접 포인트

> [!question]- Q. HTTP/1.1과 HTTP/2의 차이, 그리고 자바 HttpClient를 쓸 때 주의점은?
> **답변 뼈대**: HTTP/1.1은 글자 기반이고 한 연결에서 한 번에 요청 하나만 처리해서, 동시 요청을 하려면 연결을 여러 개 맺어야 하고 앞 요청이 느리면 뒤가 막힙니다. HTTP/2는 같은 의미를 이진 프레임으로 바꾸고, 한 TCP 연결 위에 여러 스트림을 열어 요청을 섞어 보내는 다중화를 하며, 헤더를 HPACK으로 압축하고, 스트림마다 흐름 제어를 합니다. https에선 TLS 핸드셰이크 안의 ALPN으로 h2를 협상합니다. 다만 TCP 위에 있어 패킷 손실 시 모든 스트림이 기다리는 앞 막힘이 남아 있고, HTTP/3는 이를 UDP 위의 QUIC으로 해결했으며 JDK 26의 HttpClient가 지원합니다. 자바 HttpClient는 연결 풀과 스레드를 가진 무거운 객체라 애플리케이션에서 공유해야 하고, 연결과 요청 시간 제한이 기본으로 없어 직접 걸어야 하며, JDK 25까지 요청 timeout은 응답 헤더까지만 적용되므로 전체 마감 시간을 따로 둬야 합니다. 4xx와 5xx는 예외가 아니라 상태 코드로 오고 리다이렉트는 기본으로 따라가지 않습니다.
> **꼬리 질문** → "동시에 외부 API를 1000번 호출해야 한다면?" → sendAsync나 가상 스레드로 동시성을 얻되, 상대 서버의 한도를 넘지 않게 세마포어로 동시 실행 수를 제한하고, 시간 제한과 멱등한 요청에 한한 재시도, 실패가 몰리면 회로 차단기로 끊습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, 리눅스 6.18): `HttpLab.java`(① `HttpURLConnection`의 기본 시간 제한·404 `FileNotFoundException`·본문 소비에 따른 연결 수, ② `HttpClient` 기본값·404·302와 `Redirect.NORMAL`, ③ 날것의 요청 헤더 — h2c 업그레이드와 HTTP/1.1, ④ 연결 재사용 10 → 1, 동시 10 → 10, 클라이언트 매번 생성 5 → 5, ⑤ `H2Mini`로 본 TLS 1.3·ALPN `h2`·연결 서문·SETTINGS·WINDOW_UPDATE·스트림 1·3·5·7·HPACK 43/42바이트·TCP 연결 1개, ⑥ `HttpConnectTimeoutException`·`HttpTimeoutException`·본문 지연은 시간 제한 밖, ⑦ 순차 5개 약 1.04초 vs `sendAsync`·가상 스레드 50개 약 0.26~0.31초; 세 번 실행해 포트·시간·스트림 배정 말고는 같음), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- 실행 확인(2026-12-23, HTTP/3와 새 `timeout`): JDK 26.0.2.1·27.0.1.1(conda-forge 빌드), Caddy 2(도커 `caddy:2-alpine`, `tls internal`), `http3/Http3Lab.java`(⑧~⑩, 26에서 두 번·27에서 한 번, 시간 말고는 같음), `http3/TimeoutBody.java`(JDK 25.0.5.1·26·27)
- RFC 9110(HTTP 의미), RFC 9112(HTTP/1.1), RFC 9113(HTTP/2), RFC 7541(HPACK), RFC 7301(ALPN), RFC 9114(HTTP/3), RFC 9000(QUIC), JEP 110·321·517, `java.net.http` 모듈 문서(JDK 25: `jdk.httpclient.keepalive.timeout` 기본 30초, `connectionPoolSize` 0, 제한된 헤더 목록, `redirects.retrylimit` 5), inside.java "HTTP Client Updates in Java 26"(2026-03-04: HTTP/3 사용법과 발견 방식, `timeout` 범위 변경, `ofFileChannel`)
