---
id: "19-01"
title: "Polling과 Long Polling"
part: "19 실시간 통신"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, JDK 25, Spring Boot 4.2.1(Tomcat 11.0.30), nginx 1.29.8, Node 24"
tags: [network]
aliases: [폴링, 롱 폴링, Short Polling, Long Polling, DeferredResult, 커서, 비동기 요청, async timeout]
---

# 19-01. Polling과 Long Polling

**서버는 먼저 말을 걸 수 없는데, 주문이 배달됐다는 소식을 손님은 어떻게 바로 알까요?**

> **한 문장 답**: 손님이 미리 물어 두고, 서버는 소식이 생길 때까지 **답을 미뤄요.**

![[네트워크_19-01_대표.svg]]

**기억할 세 줄**

1. 자주 묻기는 간격만큼 늦고, 물음의 대부분이 헛걸음이에요.
2. 답을 미루면 덜 묻고도 바로 알아요. 대신 연결을 오래 쥐어요.
3. "몇 번까지 받았어요"를 함께 말해야 소식이 빠지지 않아요.

## 0. 학습 정보

- **목표**
  - 두 방식의 요청 수와 늦는 시간을 계산해요.
  - 소식이 빠지지 않는 Long Polling을 스프링으로 만들어요.
  - 기다림의 한도를 앱, 프록시, 손님 사이에서 맞게 정해요.
- **선행 지식**: [[12-01_HTTP의_등장_배경과_특징|12-01 HTTP의 등장 배경과 특징]], [[12-09_HTTP_연결_관리|12-09 HTTP 연결 관리]], [[18-05_요청당_스레드와_이벤트_루프와_가상_스레드|18-05 요청당 스레드와 이벤트 루프와 가상 스레드]]
- **난이도**: 보통
- **관련 장**: [[19-02_Server-Sent_Events|19-02 Server-Sent Events]], [[19-10_메시지_유실과_중복과_Backpressure|19-10 메시지 유실과 중복과 Backpressure]], [[18-09_타임아웃의_종류|18-09 타임아웃의 종류]], [[23-05_Kafka의_통신_구조|23-05 Kafka의 통신 구조]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| Short Polling | 2 | 4 | 3 | 4 | 3 |
| Long Polling | 3 | 4 | 3 | 5 | 4 |
| 번호로 이어 받기 | 3 | 5 | 1 | 4 | 5 |

## 1. 한 문장 정의

- **Short Polling(짧은 폴링)은** 정해진 간격마다 "새 소식 있어요?"라고 묻는 방식이에요. 서버는 있든 없든 바로 답해요.
- **Long Polling(긴 폴링)은** 같은 물음에 소식이 생기거나 정한 시간이 지날 때까지 답을 미루는 방식이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 식당의 대기 손님
> - "제 차례예요?"를 5분마다 물으러 가요. 대부분 "아직이요"예요. Short Polling이에요.
> - 카운터 앞에 서서 이름이 불릴 때까지 기다려요. Long Polling이에요.

**비유와 다른 점**은 카운터의 자리예요. 사람은 서 있으면 자리를 차지하지만, 잘 만든 서버에서 기다리는 손님은 소켓 하나와 메모리 조금만 써요. 잘못 만들면 정말로 자리(스레드)를 차지해요.

## 3. 등장 배경

HTTP는 손님의 요청이 있어야 답을 보낼 수 있어요. 초기의 웹 메일과 채팅은 화면을 통째로 다시 불러 새 글을 확인했어요.

자바스크립트로 뒤에서 요청할 수 있게 되자 답을 미루는 꾀가 널리 쓰였어요. 2011년의 RFC 6202가 그 방법과 문제를 정리했어요. 지금은 SSE와 WebSocket이 있지만, **평범한 HTTP만으로 되는** Long Polling은 여러 시스템의 바탕으로 남아 있어요.

## 4. 핵심 개념

### 4.1 자주 물으면 낭비, 드물게 물으면 늦어요

60초 동안 소식 셋을 기다린 세 손님이에요.

| 방식 | 요청 | 빈 답 | 오간 바이트 | 늦게 안 시간(평균) |
|---|--:|--:|--:|--:|
| 1초마다 | 60 | 57 | 16,127 | 474ms |
| 5초마다 | 12 | 9 | 3,503 | 2,052ms |
| Long Polling | 4 | 0 | 1,365 | 19ms |

늦는 시간은 평균으로 **간격의 절반이에요.** 늦지 않으려고 간격을 줄이면 요청이 그만큼 늘어요. 둘을 함께 줄일 수는 없어요.

### 4.2 답을 미루면 둘 다 줄어요

![[네트워크_19-01_답을_미루기.svg]]

요청은 소식이 있을 때만 새로 생기고, 소식은 이미 열린 길로 곧바로 나가요.

**정확히 말하면** 늘 한 번의 편도만큼만 늦는 것은 아니에요. 방금 답을 받은 손님이 다시 묻기 전에 생긴 소식은 그 물음이 도착할 때까지 기다려요. RFC 6202는 최악을 **편도 세 번**(답, 다시 물음, 답)으로 봐요. 소식이 쉴 새 없이 나오면 Short Polling과 다를 바가 없어져요.

### 4.3 번호로 물어야 빠지지 않아요

![[네트워크_19-01_빠진_소식.svg]]

답이 가고 다시 물음이 오는 사이에는 **기다리는 손님이 없어요.** 그때 생긴 소식은 받을 이가 없어 사라져요.

![[네트워크_19-01_번호.svg]]

소식마다 하나씩 커지는 번호를 붙이고, 손님은 **마지막으로 받은 번호를** 함께 보내요. 서버는 그 뒤의 소식이 이미 있으면 미루지 않고 바로 줘요.

답이 가던 중에 연결이 끊겨도 괜찮아요. 손님은 못 받았으니 같은 번호로 다시 물어요. 이 번호를 **커서**(cursor, 어디까지 읽었는지의 표시)라고 불러요.

### 4.4 기다리는 동안 스레드는 돌려줘요

![[네트워크_19-01_스레드.svg]]

스레드를 붙잡고 기다리게 만들면 손님 200명에서 Tomcat의 작업 스레드가 바닥나요. 소식과 상관없는 요청까지 **전부** 멈춰요.

스프링에서는 `DeferredResult`를 돌려줘요. "답은 나중에 넣을게요"라는 빈 상자예요. 스레드는 곧바로 풀려나고, 소식이 생긴 순간 상자를 채우면 답이 나가요.

가상 스레드를 켜면 붙잡고 기다리는 코드도 0.03초였어요. 기다리는 스레드가 값싸지기 때문이에요([[18-05_요청당_스레드와_이벤트_루프와_가상_스레드|18-05 요청당 스레드와 이벤트 루프와 가상 스레드]]).

### 4.5 기다림의 한도는 앱이 가장 짧아야 해요

앱이 먼저 "아직 없어요"(204)라고 답해야 해요. 중간의 장비가 먼저 지치면 손님은 오류를 받아요.

| 누가 | 한도 | 먼저 끝나면 |
|---|--:|---|
| 앱 | 25초 | 204, 손님이 조용히 다시 물어요 |
| 손님의 코드 | 35초 | 끊긴 것으로 보고 다시 물어요 |
| nginx(`proxy_read_timeout`) | 60초(기본) | 504, 오류로 기록돼요 |
| AWS ALB의 유휴 시간 | 60초(기본) | 504, 오류로 기록돼요 |

RFC 6202는 120초도 되는 경우가 있지만 **30초가 더 안전하다고** 해요.

## 5. 내부 구조

서버가 들고 있는 것은 둘이에요.

| 이름 | 담긴 것 | 언제 줄어드나 |
|---|---|---|
| 소식 목록 | 번호와 내용 | 모두가 받았거나 보관 기간이 지났을 때 |
| 기다리는 손님 목록 | 마지막 번호와 빈 답 상자 | 답했을 때, 시간이 지났을 때 |

예제는 둘 다 앱의 메모리에 있어요. 실제 서비스에서는 **소식 목록을 DB나 Redis에** 둬요. 앱을 다시 켜면 번호가 1로 돌아가서, 1번까지 받았다고 말한 손님이 새 1번을 놓쳤어요.

앱이 여러 대면 손님이 기다리는 서버와 소식이 생긴 서버가 달라요. 서버끼리 알려 주는 방법은 [[19-09_다중_서버의_WebSocket|19-09 다중 서버의 WebSocket]]에서 다뤄요.

> [!note]- 더 깊이: 기다리던 손님이 떠나면 서버는 언제 알까
> 바로 알지 못해요. 서블릿 규격에는 손님이 떠난 것을 알려 주는 기능이 없다고 스프링 문서가 밝혀요. 답을 쓰려다 실패할 때나 한도가 지났을 때 알게 돼요.
>
> 그래서 "답을 보냈으니 받았겠지"라고 소식을 지우면 안 돼요. 손님이 다음 번호로 물어 온 때가 **받았다는 증거예요.**

## 6. 내부 동작 원리

3번까지 받은 손님이 4번 소식을 받기까지예요.

1. 손님이 `GET /news/wait?after=3`을 보내요.
2. 앱이 목록에서 그다음 소식을 찾아요. 있으면 바로 답하고 끝나요.
3. 없으면 `DeferredResult`를 만들어 기다리는 목록에 넣고 돌려줘요.
4. 작업 스레드는 풀로 돌아가고, 연결은 열린 채 남아요.
5. 다른 요청이 4번 소식을 저장해요. 앱이 기다리는 목록에서 이 손님을 찾아 상자를 채워요.
6. Tomcat이 스레드를 하나 꺼내 JSON을 쓰고 답을 끝내요.
7. 손님은 받자마자 `after=4`로 다시 물어요.

확인과 목록에 넣기는 **한 덩어리로** 해야 해요. 확인한 뒤 넣기 전에 소식이 생기면 그 손님은 이미 생긴 소식을 25초나 기다려요. 예제는 `synchronized`로 묶었어요.

## 7. 시각화

```mermaid
sequenceDiagram
    participant C as 손님
    participant N as nginx
    participant A as 앱
    participant D as 소식 목록
    C->>N: GET /news/wait?after=3
    N->>A: 그대로 전달
    A->>D: 3번 뒤가 있나?
    D-->>A: 없음
    Note over A: 답을 미루고 스레드는 반납
    D->>A: 4번 소식 생김
    A-->>C: 200, 4번
    C->>A: GET /news/wait?after=4
    Note over A: 25초 동안 소식 없음
    A-->>C: 204
    C->>A: GET /news/wait?after=4
```

## 8. 실제 데이터 예시

소식이 없을 때와 있을 때의 실제 답이에요. 헤더가 대부분이라 빈 답도 공짜가 아니에요.

**소식이 없을 때**: 본문이 없는 204예요.
```http
HTTP/1.1 204 
Date: Thu, 24 Dec 2026 09:34:45 GMT
```

**소식이 있을 때**: 다음에 물을 번호가 본문에 있어요.

```http
HTTP/1.1 200 
Content-Type: application/json
Transfer-Encoding: chunked
Date: Thu, 24 Dec 2026 09:35:49 GMT

{"no":3,"text":"delivered","at":1798104930187}
```

`at`은 소식이 생긴 때예요. 받은 때에서 빼면 얼마나 늦었는지 알 수 있어요.

**계산(요청 수)**: 손님 1만 명이 화면을 켜 두었어요.

- 3초마다 묻기: 10,000 ÷ 3 = **초당 3,333건**, 평균 1.5초 늦어요.
- 25초까지 미루기: 소식이 없으면 10,000 ÷ 25 = **초당 400건**이고 바로 알아요. 대신 연결 1만 개가 늘 열려 있어요.

## 9. 실제 코드 및 설정 예시

**코드: 스프링의 Long Polling.** 넘겨받은 번호 뒤가 있으면 바로, 없으면 미뤄요.

```java
static final ResponseEntity<News> NOTHING = ResponseEntity.noContent().build();

@GetMapping("/news/wait")
synchronized DeferredResult<ResponseEntity<News>> later(
        @RequestParam int after) {
    var reply = new DeferredResult<ResponseEntity<News>>(25_000L, NOTHING);
    if (all.size() > after) {                       // 이미 있어요
        reply.setResult(ResponseEntity.ok(all.get(after)));
        return reply;
    }
    var me = new Waiter(after, reply);
    waiting.add(me);
    reply.onCompletion(() -> {                      // 답했거나 시간이 지났어요
        synchronized (this) { waiting.remove(me); }
    });
    return reply;
}
```

`25_000L`은 기다릴 시간, `NOTHING`은 그때 대신 줄 답이에요. 대신 줄 답을 안 정하면 스프링이 **503을** 줘요.

**코드: 브라우저의 손님.** 실패하면 1초에서 3초 사이를 쉬어요.

```javascript
let last = 0;                                   // 마지막으로 받은 번호
while (true) {
  try {
    const r = await fetch(`${site}/news/wait?after=${last}`,
      { signal: AbortSignal.timeout(35_000) });   // 앱의 25초보다 길게
    if (r.status === 204) continue;             // 소식 없음, 곧바로 다시
    if (!r.ok) throw new Error(r.status);
    const news = await r.json();
    last = news.no;
    console.log(news.no, news.text);
  } catch (e) {
    await sleep(1000 + Math.random() * 2000);   // 한꺼번에 몰리지 않게
  }
}
```

**설정: nginx의 한도.** 앱의 25초보다 넉넉해야 해요.

```nginx
location /news/wait {
    proxy_pass http://app;
    proxy_read_timeout 60s;   # 바꿀 값: 앱이 미루는 시간의 두 배쯤
}
```

## 10. 장점과 단점

| 방식 | 장점 | 단점 |
|---|---|---|
| Short Polling | 가장 단순해요. 캐시와 로드밸런서가 그대로 통해요 | 간격만큼 늦고 헛걸음이 많아요 |
| Long Polling | 바로 알아요. 평범한 HTTP라 막히는 곳이 거의 없어요 | 연결이 오래 열려 있고, 답마다 헤더가 다시 가요 |

소식이 한꺼번에 모두에게 가면 답을 받은 손님이 **모두 동시에** 다시 물어요. 1만 명에게 공지 하나를 보내면 바로 요청 1만 건이 와요.

## 11. 관련 기술과 비교

| 기준 | Short Polling | Long Polling | SSE | WebSocket |
|---|---|---|---|---|
| 늦는 시간 | 간격의 절반 | 편도 한 번에서 세 번 | 편도 한 번 | 편도 한 번 |
| 소식 하나의 부담 | 요청과 답 전체 | 요청과 답 전체 | 몇십 바이트 | 몇 바이트에서 몇십 바이트 |
| 방향 | 손님이 물음 | 손님이 물음 | 서버에서 손님으로 | 양쪽 |
| 어울리는 곳 | 1분에 한 번이면 되는 상태 | 드문 소식, 서버끼리 | 알림, 진행률 | 채팅, 게임 |

## 12. 실제 서비스 적용 사례

- **Amazon SQS**: 기본은 바로 답하고, 대기 시간을 주면 **최대 20초** 미뤄요. AWS는 빈 답이 줄어 비용이 준다고 설명해요.
- **Kafka 소비자**: 읽을 것이 모자라면 브로커가 최대 500ms(`fetch.max.wait.ms`의 기본값) 답을 미뤄요. 번호 역할은 오프셋(offset)이 해요.
- **Telegram 봇**: `getUpdates`에 다음 번호(`offset`)와 기다릴 초(`timeout`)를 함께 보내요. 받은 번호보다 하나 큰 값을 보내는 것이 받았다는 확인이에요.
- **결제 결과 화면**: 몇 초면 끝나는 일이라 1초마다 묻기로 충분해요. 단순한 쪽이 이겨요.

## 13. 장애 상황과 해결 방법

### 13.1 가만히 둔 화면에서 60초마다 504가 나요

**상황**: 소식이 뜸한 밤에만 504가 쌓여요. 앱의 로그에는 오류가 없어요.

**원인**: 앱이 답을 미루는 시간이 nginx의 60초보다 길어요. nginx가 먼저 포기했어요.

**확인**: 걸린 시간이 한도와 **똑같아요.** 한도를 5초로 줄인 실습에서는 5.007초에 504가 왔고, nginx에 이 줄이 남았어요.

```text
upstream timed out (110: Connection timed out) while reading response header
```

**임시 해결**: nginx의 한도를 늘려요. **근본 해결**: 앱이 25초쯤에 204로 답하게 해요. **재발 방지**: 앱, 손님, 프록시의 한도를 한 표에 적고 함께 바꿔요.

### 13.2 알림이 가끔 하나씩 빠져요

**상황**: 주문이 몰리는 시간에만 "배달 시작"을 못 받은 손님이 있어요.

**원인**: 번호 없이 "다음 소식"만 물어서, 답과 다시 묻기 사이에 생긴 소식이 사라졌어요.

**확인**: 빠진 소식의 시각이 바로 앞 소식과 수십 ms 안에 붙어 있어요.

**임시 해결**: 화면을 열 때마다 전체 상태를 한 번 읽어요. **근본 해결**: 번호를 붙이고 `after`로 물어요. **재발 방지**: 소식을 1,000건 잇달아 내보내 모두 받는지 시험해요.

### 13.3 알림 화면을 늘렸더니 모든 API가 멈췄어요

**상황**: CPU는 한가한데 로그인까지 20초씩 걸려요.

**원인**: 기다리는 코드가 스레드를 붙잡아 Tomcat의 200개가 다 찼어요.

**확인**: `jstack`에 같은 메서드에서 기다리는 스레드가 200개 있어요.

**임시 해결**: 알림 주소를 막거나 간격을 둔 Short Polling으로 돌려요. **근본 해결**: `DeferredResult`로 바꾸거나 가상 스레드를 켜요. **재발 방지**: 쓰고 있는 작업 스레드의 비율에 알림을 걸어요.

## 14. 자주 하는 오해

- **"Long Polling은 낡아서 쓰면 안 된다."** SQS와 Kafka가 지금도 이 방식이에요. 프록시가 WebSocket을 막는 곳의 대비책이기도 해요.
- **"답을 미루면 서버의 부하가 는다."** 요청 수는 줄어요. 느는 것은 열려 있는 연결과 메모리예요.
- **"빈 답이면 실패다."** 204는 정상이에요. 오류로 세면 지표가 쓸모없어져요.
- **"`setInterval`로 1초마다 물으면 1초마다 간다."** 숨긴 탭에서는 브라우저가 타이머를 늦춰요. 크롬은 5분 넘게 숨긴 탭의 타이머를 1분에 한 번으로 묶어요.
- **"25초를 정하면 정확히 25초에 끝난다."** Tomcat은 1초마다 한 번씩 확인해요. 2초로 정한 실험은 2.8초에 끝났어요.

## 15. 실습

**환경**: Docker. [[17-01_사용자_공간과_커널_공간|17-01 사용자 공간과 커널 공간]]의 상자에서 소식 앱을 켜고 손님을 붙여요.

**준비: 앱을 만들고 켜요.**

```bash
cd _examples/17-01
docker run --rm -v "$PWD/../19-01/live:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
. ./lib.sh && up
live() { box bash /ex/19-01/live.sh "$@"; }
live
```

**세 방식 견주기: 60초 동안 요청이 60번, 12번, 4번이에요.**

```bash
box java /ex/19-01/Watch.java
```

**번호의 힘: 번호 없이 물으면 1,000건 가운데 절반쯤 놓쳐요.** 놓치는 수는 할 때마다 달라요.

```bash
box java /ex/19-01/Miss.java "번호 없이"
box java /ex/19-01/Miss.java 번호로
```

**스레드 붙잡기: 다른 손님이 20초 넘게 기다려요.** 답을 미루면 0.1초 안이에요.

```bash
live; box java /ex/19-01/Crowd.java /news/hold
live; box java /ex/19-01/Crowd.java /news/wait
```

**가상 스레드: 붙잡는 코드 그대로도 괜찮아요.**

```bash
live --spring.threads.virtual.enabled=true
box java /ex/19-01/Crowd.java /news/hold
```

**프록시가 먼저 지치면: 5초에 504가 와요.**

```bash
docker run -d --rm --name front --network container:soclab \
  -v "$PWD/../19-01/nginx.conf:/etc/nginx/nginx.conf:ro" nginx:1.29.8
sleep 1; box curl -s -o /dev/null -w '%{http_code} %{time_total}초\n' \
  "localhost:8090/news/wait?after=100"
```

**정리**: `docker rm -f front; down`

## 16. 핵심 요약

- Short Polling은 간격의 절반만큼 늦고, 간격을 줄이면 요청이 늘어요.
- Long Polling은 소식이 생길 때까지 답을 미뤄 늦음과 요청을 함께 줄여요.
- 번호로 물어야 답과 물음 사이의 소식이 빠지지 않아요.
- 스레드는 돌려주고, 앱의 한도를 프록시보다 짧게 해요.

- 실무에서 특히: 1초쯤 늦어도 되면 Short Polling이 가장 싸고 튼튼해요.
- 면접에서 특히: 소식이 빠지는 틈과 번호로 막는 법까지 말해요.
- 장애 분석에서 특히: 504의 걸린 시간이 설정한 한도와 똑같은지 봐요.

## 17. 이해도 검증

1. **(객관식)** 소식이 아주 잦을 때 Long Polling은 무엇과 비슷해지나요?
   ① WebSocket ② 쉬지 않는 Short Polling ③ SSE ④ 푸시 알림
2. **(단답형)** 스프링에서 답을 나중에 넣는 빈 상자의 이름은?
3. **(단답형)** 손님이 마지막으로 받은 자리를 나타내는 값을 무엇이라고 부르나요?
4. **(계산)** 손님 6,000명이 4초마다 물어요. 초당 요청 수와 평균으로 늦는 시간은?
5. **(계산)** 같은 손님이 30초까지 미루는 Long Polling으로 바꿨고 소식이 없어요. 초당 요청 수는?
6. **(서술형)** 번호 없이 물으면 소식이 빠지는 까닭은?
7. **(동작 원리)** 소식이 이미 있는지 확인하는 일과 기다리는 목록에 넣는 일을 묶어야 하는 까닭은?
8. **(장애 분석)** Long Polling 화면을 200명 넘게 열면 다른 API까지 느려져요. 무엇을 확인하나요?
9. **(설계)** 관리자 화면에 새 주문을 보여 줘요. 관리자는 5명이고 3초쯤 늦어도 돼요. 무엇을 고르나요?

> [!success]- 정답과 해설
> 1. **잦은 소식**: 쉬지 않는 Short Polling과 같아져요. 물을 때마다 답이 있어 미룰 일이 없어요.
> 2. **빈 상자**: `DeferredResult`예요.
> 3. **마지막 자리**: 커서예요. Kafka에서는 오프셋이라고 불러요.
> 4. **4초 간격**: 6,000 ÷ 4 = 초당 1,500건, 평균 2초 늦어요.
> 5. **30초까지 미루기**: 6,000 ÷ 30 = 초당 200건이에요.
> 6. **빠지는 까닭**: 답을 받은 손님이 다시 물을 때까지 기다리는 손님이 없는 틈이 생겨요. 그때의 소식은 줄 곳이 없고, 다시 물었을 때는 이미 지나간 소식이라 아무도 몰라요.
> 7. **묶는 까닭**: "없음"을 확인한 뒤 목록에 넣기 전에 소식이 생기면, 알림을 보낼 때 이 손님이 목록에 없어요. 한도가 다 될 때까지 기다리게 돼요.
> 8. **다른 API가 느린 까닭**: 스레드를 붙잡고 기다리는지 `jstack`으로 봐요. 같은 메서드에서 200개가 기다리면 `DeferredResult`로 바꿔요.
> 9. **관리자 화면**: 5초마다 묻는 Short Polling이면 평균 2.5초 늦고 초당 1건이에요. 가장 단순해서 고장 날 곳이 적어요.

## 18. 예상 기술 면접 질문

**Q1. Polling과 Long Polling의 차이를 설명해 주세요.**

- 답변: Polling은 정해진 간격으로 묻고 서버가 바로 답해요. 간격의 절반만큼 늦고 빈 답이 많아요. Long Polling은 소식이 생기거나 한도가 될 때까지 답을 미뤄서, 요청이 줄고 바로 알 수 있어요. 대신 연결을 오래 쥐어요.
- 꼬리 질문: 소식이 빠지지 않게 하려면요? (소식에 번호를 붙이고 마지막으로 받은 번호를 함께 물어요.)

**Q2. 스프링으로 Long Polling을 만들 때 무엇을 조심해야 하나요?**

- 답변: 기다리는 동안 작업 스레드를 붙잡으면 안 돼요. `DeferredResult`로 스레드를 돌려주거나 가상 스레드를 써요. 그리고 앱의 한도를 로드밸런서와 프록시의 유휴 시간보다 짧게 해서 504 대신 204로 끝내요.
- 꼬리 질문: 서버가 여러 대면요? (소식 목록을 DB나 Redis에 두고, 서버끼리 새 소식을 알려 줘야 해요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 요청 수, 늦은 시간, 빠진 소식, 스레드, 504는 같은 컴퓨터 안에서 직접 본 값이에요. SQS, Kafka, Telegram, ALB와 브라우저의 타이머는 문서와 소스로만 봤어요.

- [RFC 6202: Known Issues and Best Practices for the Use of Long Polling and Streaming in Bidirectional HTTP](https://www.rfc-editor.org/rfc/rfc6202): 늦는 시간의 최악, 30초가 안전하다는 권고
- [Spring Framework: Asynchronous Requests](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-async.html): `DeferredResult`, 스레드 반납, 떠난 손님을 알 수 없음
- [AbstractProtocol.java (Tomcat 11)](https://github.com/apache/tomcat/blob/11.0.x/java/org/apache/coyote/AbstractProtocol.java): 비동기 요청의 한도를 1초마다 확인
- [Amazon SQS short and long polling](https://docs.aws.amazon.com/AWSSimpleQueueService/latest/SQSDeveloperGuide/sqs-short-and-long-polling.html): 최대 20초, 빈 답과 비용
- [AWS: Application Load Balancers](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/application-load-balancers.html): 유휴 시간의 기본 60초
- [ConsumerConfig.java (Apache Kafka)](https://github.com/apache/kafka/blob/trunk/clients/src/main/java/org/apache/kafka/clients/consumer/ConsumerConfig.java): `fetch.max.wait.ms`의 기본 500
- [Telegram Bot API: getUpdates](https://core.telegram.org/bots/api): `offset`과 `timeout`
- [MDN: Window setTimeout()](https://developer.mozilla.org/en-US/docs/Web/API/Window/setTimeout): 숨긴 탭의 타이머
