---
id: "12-07"
title: "청크 전송과 압축과 Range"
part: "12 HTTP 완전 정복"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, nginx 1.29, Spring Boot 4.2.1, curl 8.5, JDK 25, Node.js 22"
tags: [network]
aliases: [chunked, Transfer-Encoding, Content-Encoding, gzip, Brotli, br, Zstandard, zstd, Range, 206, 416, If-Range, Accept-Ranges, 이어받기, 스트리밍]
---

# 12-07. 청크 전송과 압축과 Range

**언제 끝날지 모르는 답과 너무 큰 답은 어떻게 보낼까요?**

> **한 문장 답**: 본문을 꼭 통째로 보낼 필요는 없어요. 나눠 보내고, 줄여 보내고, 필요한 부분만 보낼 수 있어요.

![[네트워크_12-07_대표.svg]]

**기억할 세 줄**

1. **청크**는 조각마다 길이를 붙여, 전체 길이를 몰라도 끝을 알려요.
2. **압축**은 글자에만 써요. JSON은 5~10분의 1로 줄지만, 사진은 그대로거나 더 커져요.
3. **이어받기**는 `Range`에 `If-Range`를 함께 써야 해요. 안 그러면 앞뒤가 다른 파일이 섞여요.

## 0. 학습 정보

- **목표**
  - 청크로 나뉜 본문을 눈으로 읽어요.
  - 어디서 무엇을 어떻게 압축할지 숫자로 정해요.
  - 답이 한꺼번에 오는 이유를 찾고, 안전하게 이어받아요.
- **선행 지식**: [[12-02_HTTP_메시지_구조|12-02 HTTP 메시지 구조]], [[12-05_HTTP_주요_헤더|12-05 HTTP 주요 헤더]], [[12-06_콘텐츠_협상과_본문_형식|12-06 콘텐츠 협상과 본문 형식]]
- **난이도**: 보통
- **관련 장**: [[12-09_HTTP_연결_관리|12-09 HTTP 연결 관리]], [[16-03_조건부_요청과_재검증|16-03 조건부 요청과 재검증]], [[16-04_Vary와_캐시_키|16-04 Vary와 캐시 키]], [[19-02_Server-Sent_Events|19-02 Server-Sent Events]], [[21-09_대용량_파일과_스트리밍|21-09 대용량 파일과 스트리밍]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 청크 전송과 스트리밍 | 3 | 5 | 4 | 4 | 5 |
| 압축 방법 고르기 | 3 | 4 | 5 | 4 | 3 |
| Range와 이어받기 | 2 | 4 | 4 | 3 | 4 |
| 압축과 비밀의 유출 | 3 | 3 | 3 | 2 | 3 |

## 1. 한 문장 정의

- **청크 전송**(chunked transfer coding)은 본문을 조각으로 나누고 조각마다 길이를 적는 HTTP/1.1의 방식이에요.
- **콘텐츠 인코딩**(content coding)은 본문을 줄여 보내고, 그 방법을 헤더에 적는 약속이에요.
- **범위 요청**(range request)은 "몇 번째 바이트부터 몇 번째까지만"을 달라는 요청이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 이삿짐
> 짐이 몇 상자인지 모르면 상자마다 번호 대신 "아직 더 있음"을 붙여 보내요. 이불은 공기를 빼서 줄여 보내고요. 지난번에 못 온 상자만 다시 보내 달라고 할 수도 있어요.

**비유와 다른 점**은 이불은 눌러도 이불이지만, 압축한 글자는 풀기 전에는 **전혀 읽을 수 없다**는 거예요. 그래서 무엇으로 줄였는지 꼭 적어야 해요.

## 3. 등장 배경

HTTP/1.0에서 본문의 길이를 모르면 **연결을 끊는 것**이 끝이라는 신호였어요. 그러면 연결을 다시 쓸 수 없고, 다 보낸 것인지 중간에 끊긴 것인지 구별할 수도 없어요. HTTP/1.1은 청크로 이 문제를 풀었어요.

압축은 느린 전화선에서 글자를 빨리 보내려고, 범위 요청은 큰 파일을 처음부터 다시 받는 일을 없애려고 생겼어요. 지금은 동영상의 건너뛰기에도 범위 요청을 써요.

## 4. 핵심 개념

### 4.1 청크: 조각 앞에 길이를 적어요

![[네트워크_12-07_청크의_모양.svg]]

길이는 **16진수**이고 줄바꿈은 세지 않아요. 받는 쪽은 `0`이 올 때까지 읽고, `0` 없이 끊겼으면 **덜 받은 것**으로 알아요.

- `Content-Length`와 함께 쓰지 않아요. 둘 다 있으면 서버마다 다르게 읽을 수 있어, 요청을 몰래 끼워 넣는 공격에 쓰여요([[12-02_HTTP_메시지_구조|12-02 HTTP 메시지 구조]]).
- 조각의 크기는 뜻이 없어요. 중간의 프록시가 합치거나 나눠도 돼요. **"조각 하나가 메시지 하나"라고 믿으면 안 돼요.**
- **HTTP/2와 HTTP/3에는 청크가 없어요.** 프레임이 원래 조각이라서요. `Transfer-Encoding`을 적으면 오히려 오류예요.

### 4.2 압축: 되풀이되는 글자를 줄여요

![[네트워크_12-07_압축의_크기.svg]]

대여소 2,000곳의 JSON 177,215바이트를 줄인 결과예요. JSON은 `"name"`, `"bikes"` 같은 이름이 줄마다 되풀이돼서 특히 잘 줄어요.

| 방법 | 이름표 | 잘 맞는 곳 |
|---|---|---|
| gzip | `gzip` | 어디서나 돼요. 기본 선택 |
| Brotli | `br` | 미리 줄여 두는 정적 파일(11단계). 모든 새 브라우저 |
| Zstandard | `zstd` | 그때그때 만드는 답. 빠르고 잘 줄어요 |

**정확히 말하면** 단계가 높다고 좋은 것이 아니에요. br 11은 br 4보다 4.7KB를 더 줄이려고 **250배 넘게** 오래 걸렸어요. 한 번 줄여 수만 번 보내는 파일에만 맞아요. 시간은 이 컨테이너에서 잰 값이라 비율만 봐요.

> [!note]- 더 깊이: 브라우저와 압축 방법
> 브라우저는 `Accept-Encoding: gzip, deflate, br, zstd`처럼 풀 수 있는 것을 적어 보내요. zstd는 Chrome 123, Firefox 126부터 되고, 사파리는 26부터 일부만 돼요(2026-12-23 기준). 서버가 여기서 고르니 옛 브라우저도 문제없어요.
>
> 두 쪽이 같은 견본(사전)을 두고 다른 부분만 보내는 `dcb`, `dcz`도 표준(RFC 9842)이 됐어요. 자바스크립트 파일의 새 판을 받을 때처럼 거의 같은 내용을 다시 보낼 때 써요.

### 4.3 Range: 필요한 바이트만 받아요

![[네트워크_12-07_일부만_받기.svg]]

첫 바이트가 **0번**이고 끝 번호까지 들어가요. 그래서 `0-7`은 여덟 바이트예요. 답은 200이 아니라 **206**(Partial Content)이고, 전체 크기를 함께 알려 줘요.

```http
HTTP/1.1 206 Partial Content
Content-Length: 8
Content-Range: bytes 0-7/1048576
```

- 서버가 할 수 있으면 평소 답에 `Accept-Ranges: bytes`를 적어요.
- 서버는 `Range`를 **무시해도 돼요.** 그때는 200과 전체가 와요. 클라이언트는 206인지 꼭 확인해야 해요.

## 5. 내부 구조

### 5.1 Transfer-Encoding은 길에, Content-Encoding은 내용에 붙어요

| | `Transfer-Encoding` | `Content-Encoding` |
|---|---|---|
| 무엇의 성질 | 이 연결에서 옮기는 방법 | 본문 자체의 모양 |
| 범위 | **옆 서버까지만** | 받는 사람까지 |
| 흔한 값 | `chunked` | `gzip`, `br`, `zstd` |
| 푸는 곳 | 프록시마다 풀고 다시 나눠요 | 브라우저나 앱 |
| 캐시에 저장되는 모양 | 푼 것 | **줄인 것 그대로** |

그래서 캐시는 gzip으로 받은 것을 gzip을 못 푸는 손님에게 줄 수 있어요. 막으려면 `Vary: Accept-Encoding`을 적어요. nginx는 `gzip_vary`가 기본으로 꺼져 있어서 적지 않아요([[16-04_Vary와_캐시_키|16-04 Vary와 캐시 키]]).

### 5.2 압축하면 잃는 것

nginx가 그때그때 줄이면 결과의 길이를 미리 몰라요. 그래서 헤더가 이렇게 바뀌어요.

| | 그대로 | gzip을 켜면 |
|---|---|---|
| 길이 | `Content-Length: 1048576` | `Transfer-Encoding: chunked` |
| ETag | `"6b2c5bf9-100000"` | `W/"6b2c5bf9-100000"`(약한 표시) |
| Range | 206 | **무시하고 200으로 전체** |

내려받기의 진행률이 안 나오는 것도 전체 길이가 없어서예요. 큰 파일은 압축하지 않거나 **미리 줄여 둔 파일**(`gzip_static`)을 줘요.

## 6. 내부 동작 원리

### 6.1 나눠 보냈는데 한꺼번에 오는 이유

![[네트워크_12-07_모아_두는_곳.svg]]

앱이 1초에 한 줄씩 만들어도 **중간의 누군가가 모으면** 손님은 끝날 때 다 받아요. 재 보니 모은 것은 두 곳이었어요.

- **앱의 `out.flush()`**: Spring Framework 7.0.6부터 `StreamingResponseBody`가 받은 스트림의 `flush()`는 기본으로 **아무 일도 하지 않아요.** 응답 객체의 `flushBuffer()`를 불러야 나가요. 예전 코드가 판을 올린 뒤 갑자기 한꺼번에 답할 수 있어요.
- **nginx의 gzip**: 잘 줄이려고 모아요. `proxy_buffering off`를 함께 적자 바로 흘려보냈어요.

"nginx의 `proxy_buffering`이 스트리밍을 막는다"는 말이 많지만, 이 실험(nginx 1.29.8, 압축 없음)에서는 켜져 있어도 한 줄씩 바로 왔어요. 다만 문서가 약속하는 동작은 아니에요. **실시간이 필요한 주소에는 끄는 것이 안전해요.** 앱이 `X-Accel-Buffering: no`를 적어도 그 답만 꺼져요.

### 6.2 이어받는 사이에 파일이 바뀌면

![[네트워크_12-07_섞인_파일.svg]]

`curl -C -`는 `Range`만 보내요. 실습에서 절반을 받은 뒤 서버의 파일을 바꾸고 이어받자, **206으로 성공했는데 파일은 깨졌어요.** 크기도 맞아서 더 찾기 어려워요.

`If-Range`에 처음 받을 때의 `ETag`를 적으면 서버가 견줘요. 그대로면 206으로 나머지를, 바뀌었으면 200으로 전체를 줘요. 압축된 답의 약한 ETag(`W/`)는 여기에 쓸 수 없어요.

## 7. 시각화

![[네트워크_12-07_고르기.svg]]

## 8. 실제 데이터 예시

1초에 한 줄씩 보내는 답의 본문을 바이트 그대로 본 것이에요. `c`가 세 번, `0`이 한 번 보여요.

```text
$ curl -s --raw http://api.example.com/live/lines | od -An -c
   c  \r  \n   1 353 262 210 354 247 270     354 244 204  \n  \r
  \n   c  \r  \n   2 353 262 210 354 247 270     354 244 204  \n
  \r  \n   c  \r  \n   3 353 262 210 354 247 270     354 244 204
  \n  \r  \n   0  \r  \n  \r  \n
```

`1번째 줄`은 숫자 1바이트, 한글 세 글자 9바이트, 빈칸 1바이트, 줄바꿈 1바이트라 12바이트예요. HTTP/1.0으로 부르면 청크 없이 `Connection: close`가 와요.

## 9. 실제 코드 및 설정 예시

**코드: 만드는 대로 흘려보내기(스프링).** 100만 줄의 CSV도 메모리에 모으지 않아요.

```java
@GetMapping(path = "/rentals.csv", produces = "text/csv;charset=UTF-8")
StreamingResponseBody csv(HttpServletResponse res) {
    return out -> {
        for (Page p = first(); p != null; p = p.next()) {
            out.write(p.toCsv().getBytes(StandardCharsets.UTF_8));
            res.flushBuffer();              // out.flush()로는 안 나가요
        }
    };
}
```

도중에 실패하면 이미 200을 보낸 뒤라 상태 코드를 못 바꿔요. 연결을 끊어 `0` 조각을 보내지 않는 것이 실패의 신호예요. 손님 쪽 `curl`은 이때 오류 18을 내요.

**설정: 압축(nginx).** 기본값은 `gzip off`이고, 켜도 `text/html`만 줄여요.

```nginx
gzip on;
gzip_types application/json text/css application/javascript image/svg+xml;
gzip_min_length 1k;       # 기본 20. 작은 것은 오히려 커져요
gzip_comp_level 5;        # 기본 1
gzip_vary on;             # 캐시가 섞이지 않게
gzip_proxied any;         # 앞에 CDN이 있으면 필요해요
```

`gzip_proxied`의 기본값은 `off`예요. 요청에 `Via` 헤더가 있으면(앞에 CDN이나 프록시가 있다는 표시) 압축하지 않아요. 실습에서도 `Via`를 붙이자 줄지 않은 답이 왔어요.

**설정: 압축(Spring Boot).** 앞에 압축해 줄 프록시가 없을 때만 켜요. 기본은 꺼짐이고 2KB부터 줄여요.

```properties
server.compression.enabled=true
```

**설정: 실시간 주소는 모으지 않아요.**

```nginx
location /live/ {
    proxy_pass http://app;
    proxy_buffering off;
}
```

**코드: 안전한 이어받기(자바).** 전체는 `_examples/12-07/Resume.java`에 있어요.

```java
var q = HttpRequest.newBuilder(uri);
if (have > 0) q.header("Range", "bytes=" + have + "-")
               .header("If-Range", etag);           // 처음 받을 때의 값
var r = client.send(q.build(), BodyHandlers.ofInputStream());
boolean rest = r.statusCode() == 206;               // 200이면 처음부터 다시
```

**주의: 자바의 `HttpClient`는 압축을 스스로 다루지 않아요.** `Accept-Encoding`을 보내지 않고, 손으로 적어 gzip을 받으면 줄어든 바이트(`1f 8b`로 시작)를 그대로 줘요. `GZIPInputStream`으로 풀어야 해요.

## 10. 장점과 단점

| 방법 | 얻는 것 | 잃는 것 |
|---|---|---|
| 청크 | 만드는 대로 보내요. 메모리를 적게 써요 | 진행률을 모르고, 도중의 실패를 상태 코드로 못 알려요 |
| 압축 | 느린 망에서 빨라지고 전송 요금이 줄어요 | CPU, 진행률, Range |
| Range | 끊긴 곳부터, 나눠서 동시에 받아요 | 파일이 바뀌는지 확인해야 해요 |

## 11. 관련 기술과 비교

| 기준 | gzip | Brotli | Zstandard |
|---|---|---|---|
| 규격 | RFC 1952 | RFC 7932 | RFC 8878 |
| 이 JSON의 크기 | 25.4KB(6단계) | 21.1KB(4단계) | 24.5KB(3단계) |
| 걸린 시간 | 1.6ms | 1.1ms | 1.2ms |
| 가장 세게 | 24.2KB, 10ms | 16.3KB, 289ms | 19.5KB, 143ms |
| nginx에 | 들어 있어요 | 따로 넣어요 | 따로 넣어요 |

파일의 내용에 따라 순서가 바뀔 수 있어요. 우리 파일로 재 보고 정해요.

## 12. 실제 서비스 적용 사례

- **동영상**: 브라우저의 `<video>`는 `Range`로 앞부분만 받고, 뒤로 건너뛰면 그 자리부터 다시 요청해요.
- **S3**: 객체를 `Range`로 나눠 여러 연결로 동시에 받으면 큰 파일이 빨라져요.
- **CDN**: CloudFront와 Cloudflare 같은 곳이 원본 대신 압축해 줘요. 그러면 원본 서버의 CPU를 아껴요.
- **AI 답변의 스트리밍**: 글자가 만들어지는 대로 보이는 화면은 SSE([[19-02_Server-Sent_Events|19-02 Server-Sent Events]])를 쓰고, 그 아래에는 청크나 HTTP/2 프레임이 있어요.

## 13. 장애 상황과 해결 방법

### 13.1 한 글자씩 나오던 답이 갑자기 한꺼번에 나와요

**상황**: 앱의 판을 올리거나 압축을 켠 뒤로, 스트리밍 화면이 멈춰 있다가 끝에 다 나와요.

**원인**: 앱의 `flush()`가 나가지 않거나, 프록시나 CDN이 모아요.

**확인**: `curl -N`으로 앱에 직접, 프록시를 거쳐, CDN을 거쳐 차례로 불러요. 처음으로 한꺼번에 오는 곳이 모으는 곳이에요.

**임시 해결**: 그 주소만 압축과 버퍼를 꺼요. **근본 해결**: 앱에서는 응답의 `flushBuffer()`를 쓰고, 실시간 주소의 설정을 따로 둬요. **재발 방지**: 첫 글자가 닿는 시간을 재는 시험을 둬요.

### 13.2 이어받은 파일이 안 열려요

**상황**: 큰 파일을 이어받았고 크기도 맞는데 압축이 풀리지 않아요.

**원인**: 사이에 서버의 파일이 새 판으로 바뀌어 앞뒤가 섞였어요.

**확인**: 해시(SHA-256)를 견줘요. 처음과 나중 응답의 `ETag`가 다른지 봐요.

**임시 해결**: 지우고 처음부터 받아요. **근본 해결**: `If-Range`를 보내고, 파일의 주소에 판 번호를 넣어 **같은 주소의 내용이 바뀌지 않게** 해요. **재발 방지**: 해시를 함께 나눠 주고 받은 뒤 확인해요.

### 13.3 압축을 켰는데 안 줄어요

**상황**: `gzip on`을 적었는데 JSON이 그대로 커요.

**원인**: `gzip_types`에 `application/json`이 없거나, 앞의 CDN이 `Via`를 붙여서 `gzip_proxied off`에 걸렸어요.

**확인**: 응답에 `Content-Encoding`이 있는지, 요청에 `Accept-Encoding`과 `Via`가 있는지 봐요.

**임시 해결과 근본 해결**: 두 설정을 고쳐요. **재발 방지**: 주요 주소의 받은 크기(`size_download`)를 배포 뒤에 재요.

## 14. 자주 하는 오해

- **"압축하면 늘 빨라진다."** 80바이트 JSON은 gzip으로 98바이트가 됐어요. JPEG, 동영상, zip은 이미 줄인 것이라 CPU만 써요.
- **"청크 하나가 메시지 하나다."** 중간에서 합쳐지고 나뉘어요. 메시지의 경계는 줄바꿈처럼 내용으로 정해요.
- **"HTTP/2에서도 chunked를 쓴다."** 쓰지 않아요. 프레임이 그 일을 해요.
- **"206이면 이어받기에 성공했다."** 파일이 그대로인지는 `If-Range`나 해시로 확인해야 해요.
- **"HTTPS니까 압축해도 비밀은 안전하다."** 길이는 숨겨지지 않아요. 공격자가 넣은 글자와 비밀이 같은 답에 함께 압축되면, 길이의 차이로 비밀을 한 글자씩 알아내는 공격(BREACH)이 있어요. 비밀이 든 답에 손님의 입력을 섞지 않고, CSRF 토큰은 매번 다르게 가려서 보내요. 스프링 시큐리티는 기본으로 그렇게 해요.

## 15. 실습

**환경**: Docker. [[12-03_HTTP_메서드와_멱등성|12-03 HTTP 메서드와 멱등성]]의 앱을 다시 써요. 그 장의 준비로 앱을 만들어 둬요.

**준비: 1MB 파일은 7자리 번호가 한 줄씩 든 글자 파일이에요.**

```bash
cd _examples/12-01 && . ./lib.sh && . ../12-03/bikes.sh && . ../12-07/parts.sh
seq -f %07g 0 131071 > ../12-07/files/map.bin
$DC up -d --force-recreate && sleep 8; F=$U/files/map.bin
```

**청크의 모양: 길이 `c`(12)가 세 번, 끝에 `0`이 와요.**

```bash
pc curl -s --raw $U/live/lines | od -An -c
```

**언제 닿나: 그대로는 0, 1, 2초이고, gzip이나 `out.flush()`는 모두 2초예요.**

```bash
when_got $U/lines
when_got $U/gz/lines
when_got "$U/live/lines?held=true"
```

**크기: 한 곳은 80에서 98로 늘고, 2,000곳은 177,215에서 35,810으로 줄어요.**

```bash
for n in 1 2000; do for p in '' gz/; do
  pc curl -so /dev/null -H 'Accept-Encoding: gzip' -w '%{size_download}\n' \
    "$U/${p}places?n=$n"
done; done
```

**압축 방법 견주기: 크기는 같고, 시간은 컴퓨터마다 달라요.**

```bash
pc curl -s $U/places > ../12-07/places.json
docker run --rm -v "$PWD/../12-07:/w:ro" node:24 node /w/sizes.js /w/places.json
```

**일부만: 206, 206, 416이에요.**

```bash
for r in 0-7 -8 1048576-; do
  pc curl -s -o /tmp/r -w '%{http_code} ' -r $r $F; pc head -c 8 /tmp/r; echo
done
```

**gzip이 켜진 주소의 Range: 200과 전체가 와요.**

```bash
head_of -H 'Accept-Encoding: gzip' -r 0-7 $U/filesgz/map.bin
```

**이어받기: 절반에서 끊고(200), 나머지를 받아요(206).** 두 해시가 같아요.

```bash
rm -rf /tmp/12-07; resume $F map 524288; resume $F map
sha256sum /tmp/12-07/map ../12-07/files/map.bin | cut -c1-12
```

**사이에 파일이 바뀌면: `If-Range` 덕분에 200으로 전체를 다시 받아요.**

```bash
rm -rf /tmp/12-07; resume $F map 524288
sleep 1; seq -f %07g 1 131072 > ../12-07/files/map.bin
resume $F map; sha256sum /tmp/12-07/map ../12-07/files/map.bin | cut -c1-12
```

**더 해 보기**: 같은 일을 `curl -r 0-524287`과 `curl -C -`로 해 보세요. 206으로 끝나지만 해시가 달라요.

**정리**: `$DC down; rm -rf /tmp/12-07`

**실패할 때 확인할 것**

- `/lines`가 404예요: 앱을 예전에 만들었어요. 다시 빌드해요.
- 이어받기가 두 번째에 "지금 1048576"인데 200이에요: 파일이 바뀐 것으로 본 거예요. 맨 처음부터 다시 해요.

## 16. 핵심 요약

- 청크의 길이는 16진수이고, 길이 0인 조각이 끝이에요.
- `Transfer-Encoding`은 옆 서버까지, `Content-Encoding`은 받는 사람까지예요.
- nginx가 바로 압축한 답은 전체 길이와 Range를 잃어요.
- 정적 파일은 미리 세게, 그때그때 만드는 답은 가볍게 줄여요.

- 실무에서 특히: `gzip_types`, `gzip_vary`, `gzip_proxied`를 함께 확인해요.
- 면접에서 특히: 길이를 모르는 본문의 끝을 HTTP/1.0, 1.1, 2가 어떻게 아는지 견줘요.
- 장애 분석에서 특히: 스트리밍이 막히면 앱부터 바깥으로 한 겹씩 불러 봐요.

## 17. 이해도 검증

1. **(객관식)** HTTP/2에서 길이를 모르는 본문의 끝을 알리는 것은?
   ① `Transfer-Encoding: chunked` ② 연결 끊기 ③ 프레임의 끝 표시(END_STREAM) ④ `Content-Length: 0`
2. **(단답형)** 청크의 길이가 `1a`예요. 몇 바이트인가요?
3. **(단답형)** 캐시가 압축한 답과 안 한 답을 따로 저장하게 하는 헤더는?
4. **(계산)** 하루 500만 번 나가는 177KB JSON을 25.4KB로 줄이면 하루에 몇 GB를 아끼나요?
5. **(계산)** 1,000바이트 파일에 `Range: bytes=900-`을 보냈어요. 몇 바이트가 오고 `Content-Range`는 무엇인가요?
6. **(서술형)** 이미지에 gzip을 켜지 않는 이유는?
7. **(동작 원리)** 스트리밍 도중 서버가 실패하면 클라이언트는 어떻게 아나요?
8. **(장애 분석)** CDN을 앞에 두자 JSON의 전송량이 5배가 됐어요. nginx 설정은 그대로예요. 왜일까요?
9. **(설계)** 2GB 앱 설치 파일을 나눠 줘요. 주소, 헤더, 검증 방법을 정해 보세요.

> [!success]- 정답과 해설
> 1. **HTTP/2의 끝**: 프레임의 END_STREAM이에요. HTTP/2에서는 chunked를 쓸 수 없어요.
> 2. **1a**: 16 + 10 = 26바이트예요.
> 3. **따로 저장**: `Vary: Accept-Encoding`이에요.
> 4. **아끼는 양**: (177 - 25.4)KB × 5,000,000 = 758,000,000KB, 곧 약 758GB예요.
> 5. **900부터 끝까지**: 900번부터 999번까지 100바이트예요. `Content-Range: bytes 900-999/1000`이에요.
> 6. **이미지와 gzip**: JPEG, PNG, WebP는 형식 안에서 이미 줄였어요. 더 줄지 않고 CPU만 쓰고, 길이와 Range를 잃어요. SVG는 글자라서 줄여요.
> 7. **도중의 실패**: 길이 0인 조각 없이 연결이 끊겨요. `Content-Length`가 있었다면 덜 온 것으로 알아요.
> 8. **CDN과 압축**: CDN이 요청에 `Via`를 붙여서 `gzip_proxied off`인 nginx가 압축을 멈췄어요. `gzip_proxied any`를 적거나 CDN의 압축을 켜요.
> 9. **설치 파일**: 주소에 판 번호를 넣어(`/app-2.3.1.pkg`) 내용이 바뀌지 않게 해요. 압축은 끄고 `Accept-Ranges`와 강한 `ETag`를 줘요. SHA-256을 따로 알려 받은 뒤 확인하게 하고, CDN에서 나눠 줘요.

## 18. 예상 기술 면접 질문

**Q1. chunked 전송은 왜 필요한가요?**

- 답변: 전체 길이를 미리 모를 때 연결을 끊지 않고 끝을 알리기 위해서예요. 조각마다 길이를 적고 길이 0인 조각으로 끝내서, 만드는 대로 보낼 수 있어요.
- 꼬리 질문: HTTP/2에서는요? (프레임이 조각이라 필요 없고, 쓰면 안 돼요.)

**Q2. Transfer-Encoding과 Content-Encoding의 차이는요?**

- 답변: 앞은 이 연결에서 옮기는 방법이라 프록시마다 바뀔 수 있고, 뒤는 본문 자체를 줄인 것이라 받는 사람까지 그대로 가요.
- 꼬리 질문: 캐시는 어느 쪽을 저장하나요? (Content-Encoding이 적용된 채로 저장해서 Vary가 필요해요.)

**Q3. API 응답에 압축을 켤지 어떻게 정하나요?**

- 답변: 응답의 크기, 형식, CPU 여유를 봐요. 1KB가 넘는 글자면 대체로 이득이에요. 앞의 프록시나 CDN 한 곳에서만 하고, 비밀과 손님의 입력이 섞인 답은 조심해요.
- 꼬리 질문: gzip과 br 중에는요? (정적 파일은 br을 미리 세게, 그때그때 만드는 답은 br이나 zstd를 가볍게, 못 푸는 손님에게는 gzip을 줘요.)

**Q4. 이어받기를 구현할 때 주의할 점은요?**

- 답변: 206인지 확인하고, If-Range에 처음의 ETag를 보내서 파일이 바뀌었으면 전체를 다시 받아요. 끝난 뒤 해시를 확인해요.
- 꼬리 질문: 서버가 200을 주면요? (Range를 무시했거나 파일이 바뀐 거예요. 이어 붙이지 말고 처음부터 써요.)

**Q5. SSE나 스트리밍이 운영에서만 한꺼번에 와요. 어디를 보나요?**

- 답변: 앱의 flush, nginx의 gzip과 proxy_buffering, CDN의 순서로 한 겹씩 불러서 처음 모으는 곳을 찾아요.
- 꼬리 질문: 개발 환경에서 안 보인 이유는요? (프록시와 압축이 없었기 때문이에요. 같은 구성으로 시험해야 해요.)

## 19. 참고 자료

2026-12-24에 확인했어요.

- [RFC 9112: HTTP/1.1](https://www.rfc-editor.org/rfc/rfc9112.html): 6절 본문의 길이, 7.1절 청크
- [RFC 9110: HTTP Semantics](https://www.rfc-editor.org/rfc/rfc9110.html): 8.4절 Content-Encoding, 13.1.5절 If-Range, 14절 Range, 17.6절 압축을 이용한 공격
- [RFC 9113: HTTP/2](https://www.rfc-editor.org/rfc/rfc9113.html): 청크를 쓸 수 없음
- [MDN: Content-Encoding](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/Content-Encoding): gzip, br, zstd, dcb, dcz의 정의와 규격
- [Can I use: zstd](https://caniuse.com/zstd): 브라우저의 지원
- [nginx: ngx_http_gzip_module](https://nginx.org/en/docs/http/ngx_http_gzip_module.html): 기본값과 BREACH 경고
- [Spring Framework 7.0.8 API: ServletServerHttpResponse](https://docs.spring.io/spring-framework/docs/7.0.8/javadoc-api/org/springframework/http/server/ServletServerHttpResponse.html): 본문 스트림의 `flush()`가 기본으로 듣지 않음
