---
id: "19-02"
title: "Server-Sent Events"
part: "19 실시간 통신"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, JDK 25, Spring Boot 4.2.1(Tomcat 11.0.30), nginx 1.29.8, Playwright 1.66.1의 크롬"
tags: [network]
aliases: [SSE, EventSource, text/event-stream, Last-Event-ID, SseEmitter, 이벤트 스트림, X-Accel-Buffering, proxy_buffering, 하트비트]
---

# 19-02. Server-Sent Events

**손님이 한 번만 물었는데, 서버가 하루 종일 소식을 보낼 수 있을까요?**

> **한 문장 답**: 네, 서버가 답을 **끝내지 않고** 소식이 생길 때마다 이어서 쓰면 돼요.

![[네트워크_19-02_대표.svg]]

**기억할 세 줄**

1. SSE는 끝나지 않는 평범한 HTTP 답이에요. 서버에서 손님으로만 흘러요.
2. 끊기면 브라우저가 **어디까지 받았는지** 말하며 스스로 다시 붙어요.
3. 다시 붙다가 502를 한 번 받으면 브라우저는 **영영 포기해요.**

## 0. 학습 정보

- **목표**
  - 소식의 글자 모양을 읽고, 스프링으로 흘려보내요.
  - 끊긴 사이의 소식을 빠짐없이 이어 줘요.
  - 프록시가 소식을 모아 두는 문제와 여섯 개 한도를 피해요.
- **선행 지식**: [[19-01_Polling과_Long_Polling|19-01 Polling과 Long Polling]], [[12-02_HTTP_메시지_구조|12-02 HTTP 메시지 구조]], [[12-09_HTTP_연결_관리|12-09 HTTP 연결 관리]]
- **난이도**: 보통
- **관련 장**: [[19-05_재연결과_백오프|19-05 재연결과 백오프]], [[19-10_메시지_유실과_중복과_Backpressure|19-10 메시지 유실과 중복과 Backpressure]], [[18-11_Graceful_Shutdown|18-11 Graceful Shutdown]], [[20-09_Nginx와_Apache와_HAProxy와_Envoy|20-09 Nginx와 Apache와 HAProxy와 Envoy]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 이벤트 스트림의 모양 | 2 | 4 | 2 | 3 | 2 |
| 스스로 다시 붙기 | 3 | 5 | 3 | 4 | 5 |
| 프록시의 버퍼 | 2 | 4 | 5 | 3 | 5 |

## 1. 한 문장 정의

**Server-Sent Events(SSE, 서버가 보내는 소식)는** 서버가 HTTP 답 하나를 열어 둔 채 정해진 글자 모양으로 소식을 이어 보내고, 브라우저의 `EventSource`가 그것을 받아 읽는 표준이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 야구 문자 중계
> 중계를 한 번 켜면 새로 고치지 않아도 한 줄씩 올라와요. 지하철에서 잠깐 끊겨도 "7회 초부터"라고 말하면 빠진 줄부터 이어 줘요.

**비유와 다른 점**은 손님이 같은 줄로 말대답을 할 수 없다는 거예요. 응원 글을 보내려면 따로 요청을 하나 더 보내야 해요.

## 3. 등장 배경

Long Polling은 소식 하나에 요청과 답이 하나씩 들어요. 소식이 잦으면 헤더가 내용보다 많아져요.

답을 끝내지 않는 꾀는 전부터 있었지만 끊김과 이어 받기를 저마다 만들어야 했어요. HTML 표준이 **글자 모양과 다시 붙는 규칙**을 정해 브라우저에 넣었어요.

요즘은 생성형 AI의 답을 한 토막씩 보여 주는 데 널리 쓰여요.

## 4. 핵심 개념

### 4.1 소식은 글자 몇 줄과 빈 줄이에요

![[네트워크_19-02_글자.svg]]

**정확히 말하면** 빈 줄이 와야 소식 하나가 끝나요. 빈 줄 전에 연결이 끊기면 그 소식은 **버려져요.** `data` 줄이 여럿이면 줄바꿈으로 이어 붙여 하나로 넘겨요.

글자만 보낼 수 있고 UTF-8로 정해져 있어요. 사진 같은 자료는 주소만 보내고 따로 받게 해요.

이 소식 하나는 39바이트였어요. Long Polling으로는 340바이트쯤 들어요.

### 4.2 끊기면 번호를 말하며 다시 붙어요

![[네트워크_19-02_다시_붙기.svg]]

`EventSource`는 마지막 `id`를 기억했다가 `Last-Event-ID` 헤더로 보내요. 서버가 그 뒤의 소식부터 보내면 빠짐이 없어요.

**이어 주는 일은 서버의 몫이에요.** 브라우저는 번호만 말해 줘요. 서버가 지난 소식을 안 갖고 있으면 그 사이의 소식은 사라져요.

쉬는 시간은 서버가 `retry:1000`처럼 정해요. 안 정하면 브라우저가 골라요. 규격은 "몇 초쯤"이라고만 해요.

### 4.3 502를 한 번 받으면 포기해요

![[네트워크_19-02_포기.svg]]

연결 자체가 안 되면 계속 다시 시도해요. 그런데 **200이 아닌 답이 오면** 규격이 포기하라고 정해 두었어요. 서버가 "그만 오세요"라고 말할 방법이기도 해요.

문제는 배포예요. 앱이 잠깐 내려간 사이 로드밸런서가 502를 주면, 그 손님의 화면은 새로 고칠 때까지 조용해요. 그래서 **포기했는지 보고 새로 여는 코드가** 필요해요.

### 4.4 중간의 프록시가 소식을 모아 둘 수 있어요

![[네트워크_19-02_모으는_프록시.svg]]

프록시는 답을 버퍼에 모았다가 보내는 편이에요. 보통의 답에는 좋지만 SSE에서는 몇 KB가 찰 때까지 소식이 갇혀요.

nginx는 1.29.7판부터 앱을 HTTP/1.1로 불러요. 이때는 기본값에서도 소식이 제때 나갔어요. 앞판의 기본값인 1.0이나 압축을 켠 곳에서는 갇혔어요. **판에 기대지 말고** 앱이 답에 `X-Accel-Buffering: no`를 붙이면 nginx가 그 답만 모으지 않아요.

### 4.5 HTTP/1.1에서는 여섯 개가 끝이에요

![[네트워크_19-02_여섯.svg]]

브라우저는 HTTP/1.1로 한 서버에 연결을 여섯 개까지만 열어요. 탭마다 SSE를 하나씩 열면 **일곱째 탭은 화면조차 안 떠요.**

HTTP/2는 연결 하나를 여럿이 나눠 써서 괜찮아요. 한 번에 나눌 수 있는 수는 서버가 정하고 nginx는 128이 기본이에요. 그래서 SSE를 쓰는 서비스는 HTTP/2부터 켜요.

## 5. 내부 구조

| 자리 | 들고 있는 것 | 사라지는 때 |
|---|---|---|
| `EventSource` | 마지막 `id`, 쉬는 시간, 상태(연결 중, 열림, 닫힘) | 탭을 닫거나 새로 고칠 때 |
| `SseEmitter` 목록 | 붙어 있는 손님의 답 | 손님이 떠난 것을 **알아챘을 때** |
| 소식 목록 | 번호와 내용 | 보관 기간이 지났을 때 |

스프링의 `SseEmitter`는 [[19-01_Polling과_Long_Polling|19-01 Polling과 Long Polling]]에서 본 빈 상자의 사촌이에요. 스레드를 돌려주고 답을 열어 두되, 상자에 **여러 번** 넣을 수 있어요.

> [!note]- 더 깊이: 떠난 손님을 알아채는 순간
> 손님이 탭을 닫아도 서버의 목록에는 그대로 있어요. 실습에서는 손님이 떠나고 1초마다 심장 박동을 보냈더니 2초쯤 뒤에 0명이 됐어요.
>
> 첫 번째로 쓴 것은 성공해요. 커널의 버퍼에 들어갔을 뿐이거든요. 그 패킷에 손님의 컴퓨터가 RST로 답하고, 두 번째로 쓸 때 `Broken pipe`가 나요([[09-14_RST와_Broken_Pipe와_타임아웃|09-14 RST와 Broken Pipe와 타임아웃]]).
>
> 그래서 소식이 없어도 주기적으로 무언가를 써야 해요. 안 쓰면 떠난 손님이 메모리에 계속 쌓여요.

## 6. 내부 동작 원리

1. 브라우저가 `Accept: text/event-stream`을 붙여 `GET /stream`을 보내요.
2. 앱이 `Content-Type: text/event-stream`으로 답을 시작해요. 길이를 모르니 청크로 보내요([[12-02_HTTP_메시지_구조|12-02 HTTP 메시지 구조]]).
3. `Last-Event-ID`가 있으면 그 뒤의 소식부터 써요.
4. 손님을 목록에 넣어요. 확인과 넣기는 한 덩어리로 해요.
5. 소식이 생기면 목록의 모두에게 써요. 쓰다가 실패한 손님은 목록에서 빼요.
6. 15초마다 `:beat` 같은 주석 한 줄을 써요.
7. 연결이 끊기면 브라우저가 `retry`만큼 쉬고 처음부터 다시 해요.

## 7. 시각화

```mermaid
stateDiagram-v2
    direction LR
    state "연결 중" as C
    state "열림" as O
    state "닫힘" as X
    [*] --> C
    C --> O: 200
    O --> C: 끊김
    C --> X: 502, 204
    O --> X: close()
```

"연결 중"에서는 붙을 때까지 되풀이해요. 닫힘에서는 **돌아오는 길이 없어서** 새 `EventSource`를 만들어야 해요.

## 8. 실제 데이터 예시

붙자마자 소식 하나를 받은 실제 답이에요. `:hi`는 앱이 인사로 넣은 주석이에요.

```http
HTTP/1.1 200 
Content-Type: text/event-stream
Transfer-Encoding: chunked

:hi
retry:1000

id:1
event:order
data: accepted
```

크롬이 끊기고 다시 붙은 기록이에요.

```text
0.0초   붙음
0.5초   1번 accepted
1.0초   끊김, 다시 붙으려는 중
2.1초   붙음
2.1초   2번 picked
2.1초   3번 arrived
```

> [!quote]- 원본: 심장 박동의 글자와 견준 nginx 설정
> ```text
> :beat
>
> ```
> ```nginx
> location / {                          # 기본값 그대로
>   proxy_pass http://127.0.0.1:8080;
> }
> location /old/ {                      # nginx 1.29.6까지의 기본값
>   proxy_pass http://127.0.0.1:8080/;
>   proxy_http_version 1.0;
> }
> location /zip/ {                      # 압축을 켠 곳
>   proxy_pass http://127.0.0.1:8080/;
>   gzip on;  gzip_types text/event-stream;  gzip_min_length 0;
> }
> ```

**계산(심장 박동의 부담)**: 손님 1만 명에게 15초마다 `:beat` 한 줄을 보내요.

- 횟수: 10,000 ÷ 15 = **초당 667번** 쓰기
- 크기: 글자 7바이트 + 청크 포장 5바이트 + TCP와 IP 헤더 52바이트 = 64바이트
- 대역폭: 667 × 64 × 8 = **초당 341,504비트**, 0.34Mbps쯤이라 부담이 거의 없어요.

## 9. 실제 코드 및 설정 예시

**코드: 스프링에서 흘려보내기.** `0L`은 한도를 없애요.

```java
@GetMapping(path = "/stream", produces = "text/event-stream")
synchronized SseEmitter stream(
        @RequestHeader(name = "Last-Event-ID", defaultValue = "0") int last)
        throws IOException {
    var guest = new SseEmitter(0L);
    guest.onCompletion(() -> guests.remove(guest));
    guest.send(SseEmitter.event().comment("hi").reconnectTime(1000));
    for (int no = last + 1; no <= all.size(); no++) send(guest, no);
    guests.add(guest);
    return guest;
}
```

**코드: 심장 박동.** 바꿀 값은 간격이에요. 중간 장비의 유휴 시간보다 짧게 해요.

```java
@Scheduled(fixedRateString = "${beat:15000}")
synchronized void beat() {
    for (var guest : guests) {
        try { guest.send(SseEmitter.event().comment("beat")); }
        catch (IOException e) { log.info("손님이 떠났어요"); }
    }
}
```

**코드: 502를 만나도 새로 여는 브라우저.** 새로 만든 `EventSource`는 번호를 잊으니 주소에 붙여요.

```javascript
let last = 0, tries = 0;          // 마지막으로 받은 번호, 잇달아 실패한 수
(function open() {
  const es = new EventSource('/stream?last=' + last);
  es.onopen = () => { tries = 0; };
  es.addEventListener('order', e => { last = e.lastEventId; show(e.data); });
  es.onerror = () => {
    if (es.readyState !== EventSource.CLOSED) return;   // 스스로 다시 붙어요
    const wait = Math.min(30_000, 1000 * 2 ** tries++);
    setTimeout(open, wait * (0.5 + Math.random() / 2)); // 몰리지 않게 섞어요
  };
})();
```

**설정: nginx.** 앱이 `X-Accel-Buffering: no`를 붙이면 `proxy_buffering`은 안 적어도 돼요.

```nginx
location /stream {
    proxy_pass http://app;
    proxy_buffering off;        # 모으지 않고 오는 대로 보내요
    proxy_read_timeout 60s;     # 바꿀 값: 심장 박동의 간격보다 길게
}
```

## 10. 장점과 단점

| 장점 | 단점 |
|---|---|
| 평범한 HTTP라 인증, 로그, 로드밸런서가 그대로 통해요 | 손님에서 서버로는 따로 요청해야 해요 |
| 다시 붙기와 번호가 브라우저에 들어 있어요 | `EventSource`는 GET만 되고 헤더를 못 붙여요 |
| 글자라서 `curl`로 바로 보여요 | 사진 같은 이진 자료는 못 보내요 |

헤더를 못 붙이니 토큰은 `Authorization` 대신 **쿠키로** 보내요. 본문이나 헤더가 꼭 필요하면 `fetch`로 받아 글자를 직접 잘라 읽어요. 이때는 다시 붙기도 직접 만들어야 해요.

## 11. 관련 기술과 비교

| 기준 | Long Polling | SSE | WebSocket |
|---|---|---|---|
| 방향 | 손님이 물음 | 서버에서 손님으로 | 양쪽 |
| 소식 하나의 크기 | 340바이트쯤 | 39바이트 | 내용 + 몇 바이트 |
| 다시 붙기 | 직접 만듦 | 브라우저가 해 줌 | 직접 만듦 |
| 자료의 종류 | 무엇이든 | UTF-8 글자 | 글자와 이진 |
| 프로토콜 | HTTP | HTTP | HTTP로 시작해 바뀜 |

**서버가 말하고 손님은 듣기만 하면** SSE가 가장 단순해요. 손님도 자주 말하면 WebSocket으로 가요.

## 12. 실제 서비스 적용 사례

- **AI의 답 흘려보내기**: 답을 만드는 대로 토막을 보내요. 질문이 길어 POST를 쓰니 `fetch`로 받는 경우가 많아요.
- **주문과 배달 알림**: 상태가 바뀔 때만 한 줄이면 충분해요.
- **배포와 빌드 진행률**: 끝나면 서버가 `done` 소식을 보내고, 화면이 `close()`를 불러요. 안 부르면 브라우저가 다시 붙어 처음부터 또 받아요.

## 13. 장애 상황과 해결 방법

### 13.1 배포한 뒤 알림이 안 온다는 문의가 늘어요

**상황**: 새로 고치면 멀쩡해져요. 오류를 낸 서버는 없어요.

**원인**: 배포 중에 502를 받은 브라우저가 다시 붙기를 포기했어요.

**확인**: 배포 시각의 접근 로그에 `/stream` 502가 있고, 붙어 있는 손님 수가 배포 전보다 줄어든 채 안 돌아와요.

**임시 해결**: 손님에게 새로 고침을 안내해요. **근본 해결**: 닫힌 것을 보고 새로 여는 코드를 넣고, 배포 때 502가 안 나게 해요([[18-11_Graceful_Shutdown|18-11 Graceful Shutdown]]). **재발 방지**: 붙어 있는 손님 수를 지표로 봐요.

### 13.2 내 컴퓨터에서는 되는데 서버에 올리면 소식이 한꺼번에 와요

**상황**: 몇 분 동안 조용하다가 수십 개가 한 번에 떠요.

**원인**: 중간의 프록시가 버퍼에 모았거나, 압축이 다음 글자를 기다렸어요.

**확인**: 안쪽부터 한 칸씩 `curl -N`으로 불러요. 앱에 직접은 바로 오고 프록시부터 늦으면 그 프록시예요. `-N`은 `curl`이 모으지 않게 해요.

**임시 해결**: 그 주소만 `proxy_buffering off`로 바꿔요. **근본 해결**: 앱이 `X-Accel-Buffering: no`를 붙이고 이 형식의 압축을 꺼요. **재발 방지**: 배포 뒤 소식이 1초 안에 닿는지 자동으로 확인해요.

### 13.3 정확히 30초마다 끊겼다 붙어요

**상황**: 앱 로그에 `AsyncRequestTimeoutException` 경고가 쌓여요.

**원인**: `new SseEmitter()`에 한도를 안 적었어요. Tomcat의 비동기 한도 30초를 따라가요.

**확인**: `curl -N`으로 붙어서 끊길 때까지 재요. 실습에서는 30.5초였어요.

**임시 해결**: 그대로도 브라우저가 다시 붙어서 번호만 제대로 이으면 소식은 안 빠져요. **근본 해결**: `new SseEmitter(0L)`처럼 한도를 직접 정하고 심장 박동을 함께 둬요. **재발 방지**: 붙어 있던 시간의 분포를 봐요. 한 값에 몰리면 누군가의 한도예요.

## 14. 자주 하는 오해

- **"SSE는 끊기면 알아서 다 이어진다."** 브라우저는 번호를 말해 줄 뿐이에요. 지난 소식을 갖고 있다가 이어 주는 것은 서버가 해요.
- **"SSE는 WebSocket의 옛날 판이다."** 둘은 다른 표준이고 지금도 함께 쓰여요. 한쪽으로만 흐르면 SSE가 더 단순해요.
- **"nginx에서는 무조건 버퍼를 꺼야 된다."** 1.29.7판부터는 기본값으로도 제때 나갔어요. 그래도 압축과 앞판 때문에 꺼 두는 편이 안전해요.
- **"손님이 떠나면 `onCompletion`이 바로 불린다."** 무언가를 써 봐야 알아요.
- **"연결이 끊기면 `onerror`에서 새로 열면 된다."** 브라우저도 다시 붙으니 연결이 **둘이** 돼요. 닫힘 상태일 때만 열어요.

## 15. 실습

**환경**: Docker. [[17-01_사용자_공간과_커널_공간|17-01 사용자 공간과 커널 공간]]의 상자에 앱을, 그 앞에 nginx를 두고 진짜 크롬으로 붙어요.

**준비: 앱을 만들고 켜요.**

```bash
cd _examples/17-01
docker run --rm -v "$PWD/../19-02/news:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
. ./lib.sh && up && . ../19-01/more.sh
app 19-02/news; front 19-02/nginx.conf
news() { box curl -s -X POST "localhost:8080/news?text=$1"; }
```

**글자 그대로 보기: 번호, 종류, 내용, 빈 줄이 보여요.**

```bash
(sleep 1; news accepted) &
box timeout 2 curl -siN localhost:8080/stream
```

**스스로 다시 붙기: 끊긴 사이의 소식 둘이 뒤따라와요.**

```bash
app 19-02/news; page 19-02/again.mjs
```

**모으는 프록시: 기본값과 버퍼를 끈 곳에만 1초마다 닿아요.**

```bash
for p in / /old/ /zip/ /good/; do echo "== $p"; app 19-02/news
  box bash /ex/19-02/arrive.sh localhost:8090${p}stream | grep 닿음; done
```

**여섯 개 한도: HTTP/1.1에서 여섯을 열면 `/hello`가 멈춰요.**

```bash
page 19-02/six.mjs
```

**502와 포기: 앱을 죽였다 살려요.** nginx를 거친 손님만 돌아오지 않아요.

```bash
page 19-02/gone.mjs & sleep 6
box pkill -9 -x java; sleep 4; app 19-02/news; wait
```

**정리**: `docker rm -f front; down`

## 16. 핵심 요약

- SSE는 끝나지 않는 HTTP 답이고, 소식은 글자 몇 줄과 빈 줄이에요.
- 브라우저가 `Last-Event-ID`로 번호를 말하면 서버가 그 뒤를 이어 줘요.
- 200이 아닌 답을 받으면 포기하니 새로 여는 코드가 필요해요.
- 프록시의 버퍼와 압축을 끄고, HTTP/2를 켜고, 심장 박동을 보내요.

- 실무에서 특히: 한도를 `0L`로 두고 15초마다 주석을 보내는 것부터 시작해요.
- 면접에서 특히: WebSocket과 견줄 때 방향, 다시 붙기, HTTP라는 점을 말해요.
- 장애 분석에서 특히: `curl -N`으로 안쪽부터 한 칸씩 불러 봐요.

## 17. 이해도 검증

1. **(객관식)** `EventSource`가 다시 붙기를 포기하는 때는?
   ① 연결이 거부될 때 ② 502를 받을 때 ③ 답이 중간에 끊길 때 ④ 와이파이가 바뀔 때
2. **(단답형)** 브라우저가 마지막 번호를 알릴 때 쓰는 헤더는?
3. **(단답형)** nginx에게 이 답은 모으지 말라고 앱이 알리는 헤더와 값은?
4. **(계산)** 소식 하나가 39바이트이고 손님 2만 명에게 1초마다 하나씩 보내요. 헤더를 빼면 초당 몇 비트인가요?
5. **(계산)** 심장 박동을 20초마다 보내고, 떠난 손님은 두 번째 쓰기에서 알아채요. 가장 늦으면 몇 초 뒤에 아나요?
6. **(서술형)** SSE를 쓰는 서비스가 HTTP/2를 켜야 하는 까닭은?
7. **(동작 원리)** 끊겼던 손님이 소식을 빠짐없이 받기까지 브라우저와 서버가 하는 일을 말해 보세요.
8. **(장애 분석)** 개발 환경에서는 바로 오는 소식이 운영에서는 몇 분씩 늦어요. 어떻게 좁혀 가나요?
9. **(설계)** 배달 추적 화면이에요. 상태는 서버가 알려 주고, 손님은 가끔 "문 앞에 놔 주세요"를 보내요. 무엇으로 만드나요?

> [!success]- 정답과 해설
> 1. **포기하는 때**: 502를 받을 때예요. 200이 아닌 답이면 규격이 포기하라고 정했어요.
> 2. **번호를 알리는 헤더**: `Last-Event-ID`예요.
> 3. **모으지 말라는 헤더**: `X-Accel-Buffering: no`예요.
> 4. **초당 비트**: 39 × 20,000 × 8 = 6,240,000비트, 6.24Mbps예요.
> 5. **알아채는 시간**: 떠난 직후 박동이 나갔다면 거의 20초 뒤가 첫 번째 쓰기, 40초 뒤가 두 번째예요. 가장 늦으면 40초예요.
> 6. **HTTP/2가 필요한 까닭**: HTTP/1.1은 한 서버에 연결 여섯 개가 한도예요. 탭마다 SSE가 하나씩 차지하면 다른 요청이 멈춰요. HTTP/2는 연결 하나를 나눠 써요.
> 7. **빠짐없이 받기**: 브라우저가 마지막 `id`를 기억하고, 쉬었다가 `Last-Event-ID`로 보내요. 서버는 보관해 둔 소식에서 그 뒤를 찾아 먼저 보내고 새 소식을 이어요.
> 8. **늦는 곳 찾기**: `curl -N`으로 앱에 직접, 다음은 nginx, 다음은 바깥 주소를 불러요. 처음 늦어지는 칸이 범인이에요. 그곳의 버퍼와 압축을 꺼요.
> 9. **배달 추적**: 상태는 SSE로 보내고, 부탁은 평범한 `POST`로 받아요. 손님이 말하는 일이 드물어 WebSocket까지는 필요 없어요.

## 18. 예상 기술 면접 질문

**Q1. SSE와 WebSocket은 언제 무엇을 쓰나요?**

- 답변: 서버가 보내고 손님은 듣기만 하면 SSE예요. 평범한 HTTP라 인증과 로드밸런서가 그대로 통하고, 다시 붙기와 번호가 브라우저에 들어 있어요. 채팅처럼 양쪽이 자주 말하거나 이진 자료를 보내면 WebSocket을 써요.
- 꼬리 질문: SSE에서 손님은 어떻게 말하나요? (따로 `POST`를 보내요. HTTP/2면 같은 연결을 나눠 써요.)

**Q2. SSE로 만든 알림이 배포할 때마다 빠져요. 어떻게 고치나요?**

- 답변: 두 가지를 봐요. 소식에 번호를 붙여 저장하고 `Last-Event-ID` 뒤부터 다시 보내는지, 그리고 502를 받아 `EventSource`가 닫힌 손님을 새로 열어 주는지예요. 새로 열 때는 시간을 섞어 한꺼번에 몰리지 않게 해요.
- 꼬리 질문: 떠난 손님은 어떻게 정리하나요? (15초쯤마다 주석을 보내요. 쓰기에 실패하면 목록에서 빼요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 글자 모양, 크롬의 다시 붙기와 포기, 여섯 개 한도, nginx가 모으는 경우, 30초 한도는 직접 봤어요. `X-Accel-Buffering: no`도 HTTP/1.0으로 부르는 nginx에서 효과를 봤어요. 다른 브라우저는 확인하지 않았어요.

- [HTML Standard: Server-sent events](https://html.spec.whatwg.org/multipage/server-sent-events.html): 글자 모양, 다시 붙기, 200이 아니면 포기
- [MDN: Using server-sent events](https://developer.mozilla.org/en-US/docs/Web/API/Server-sent_events/Using_server-sent_events): 여섯 개 한도, 주석으로 연결 지키기
- [Spring Framework: Asynchronous Requests](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-async.html): `SseEmitter`, 주기적으로 써야 떠난 손님을 앎
- [nginx: ngx_http_proxy_module](https://nginx.org/en/docs/http/ngx_http_proxy_module.html): `proxy_buffering`, `X-Accel-Buffering`, 1.29.7부터 HTTP/1.1이 기본
- [nginx: ngx_http_v2_module](https://nginx.org/en/docs/http/ngx_http_v2_module.html): 연결 하나에 나눠 쓰는 수의 기본 128
