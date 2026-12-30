---
id: "18-12"
title: "요청이 Controller에 도달하기까지"
part: "18 Java와 Spring Boot 네트워크"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, JDK 25, Spring Boot 4.2.1(Tomcat 11.0.30, Spring Framework 7.1.1)"
tags: [network]
aliases: [DispatcherServlet, HandlerMapping, HandlerInterceptor, Filter, HttpMessageConverter, ProblemDetail, Access Log, 워밍업, Warm-up, ApplicationRunner]
---

# 18-12. 요청이 Controller에 도달하기까지

**손님은 400을 받았다는데, 왜 우리 앱의 로그에는 아무것도 없을까요?**

> **한 문장 답**: 요청은 여섯 자리를 차례로 지나오는데, **우리 코드보다 앞에서** 돌려보냈기 때문이에요.

![[네트워크_18-12_대표.svg]]

**기억할 세 줄**

1. 커널, Tomcat, 스프링의 세 구역을 지나요. 앞의 두 구역에는 우리 코드가 없어요.
2. 같은 400도 답의 모양(HTML, JSON)을 보면 **누가** 보냈는지 알아요.
3. 로그가 없을 때는 바깥에서 안쪽으로 한 자리씩 확인해요.

## 0. 학습 정보

- **목표**
  - 패킷이 도착해서 Controller가 불릴 때까지를 순서대로 설명해요.
  - 상태 코드와 답의 모양으로 어디서 막혔는지 찾아요.
  - 느린 곳이 커널인지, Tomcat인지, 내 코드인지 나눠 재요.
- **선행 지식**: [[17-04_NIC에서_애플리케이션까지|17-04 NIC에서 애플리케이션까지]], [[18-04_Tomcat_커넥터의_구조|18-04 Tomcat 커넥터의 구조]], [[18-06_Tomcat_설정과_동시_접속|18-06 Tomcat 설정과 동시 접속]]
- **난이도**: 어려움
- **관련 장**: [[12-14_요청_하나의_여행_2회차|12-14 요청 하나의 여행 2회차]], [[18-09_타임아웃의_종류|18-09 타임아웃의 종류]], [[18-10_HikariCP와_네트워크_연결|18-10 HikariCP와 네트워크 연결]], [[20-12_요청_하나의_여행_3회차|20-12 요청 하나의 여행 3회차]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 도착부터 Controller까지의 순서 | 4 | 5 | 3 | 5 | 5 |
| 상태 코드로 막힌 곳 찾기 | 2 | 5 | 4 | 3 | 5 |
| 켠 직후의 느린 요청 | 2 | 4 | 4 | 3 | 4 |

## 1. 한 문장 정의

- **DispatcherServlet은** 모든 요청을 받아 알맞은 Controller 메서드로 보내는, 스프링의 접수대예요.
- **필터(Filter)는** 그 앞에서, **인터셉터(HandlerInterceptor)는** 그 뒤에서 모든 요청에 같은 일을 하는 코드예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 큰 병원
> - 정문(커널)이 닫혀 있으면 들어오지도 못해요.
> - 접수(Tomcat)에서 신청서의 글씨를 못 알아보면 돌려보내요.
> - 보안 요원(필터)이 출입증을 보고, 안내 데스크(DispatcherServlet)가 어느 진료실인지 찾아요.
> - 간호사(값 채우기)가 신청서의 값을 옮겨 적고, 그제야 의사(Controller)를 만나요.

**비유와 다른 점**은 Tomcat부터는 사람이 바뀌지 않는다는 거예요. 작업 스레드 **하나가** 접수부터 진료까지 모두 해요.

## 3. 등장 배경

자바의 웹 서버와 스프링은 따로 만들어졌고, 서블릿이라는 약속으로 이어져요. Tomcat은 HTTP를 풀어 서블릿을 부르고, 스프링은 서블릿 **하나를** 등록해 놓고 그 안에서 다시 나눠요.

덕분에 우리는 메서드 한 줄만 써요. 대신 문제가 생기면 **어느 구역의 일인지** 알아야 볼 곳이 정해져요.

## 4. 핵심 개념

### 4.1 커널과 Tomcat에는 우리 코드가 없어요

| 구역 | 하는 일 | 우리가 손댈 수 있는 것 |
|---|---|---|
| 커널 | 패킷을 모아 연결과 바이트로 | 커널 설정, `accept-count` |
| Tomcat | 바이트를 요청 줄과 헤더로 | `server.tomcat.*` |
| 필터 | 모든 요청에 같은 검사 | **우리 코드**, 스프링 시큐리티 |
| 스프링 MVC | 메서드를 고르고 값을 채움 | 주소, 형식, 변환기 |
| Controller | 진짜 일 | 우리 코드 |

**정확히 말하면** 필터는 Tomcat이 부르고, 인터셉터는 스프링이 불러요. 그래서 없는 정적 파일이나 정해지지 않은 메서드 같은 요청에서도 필터는 돌고, 인터셉터는 **부를 상대를 찾은 뒤에만** 돌아요.

### 4.2 같은 400도 보낸 이가 달라요

잘못된 요청 열 가지를 보내고 어디까지 갔는지 봤어요.

| 보낸 요청 | 답 | 닿은 곳 |
|---|:-:|---|
| 주소에 `{` 글자 | 400 | Tomcat |
| `Host` 헤더 없음 | 400 | Tomcat |
| 헤더가 9,000바이트 | 400 | Tomcat |
| 필터가 막음 | 403 | 필터 |
| 안 만든 메서드(`DELETE`) | 405 | DispatcherServlet |
| 없는 주소 | 404 | 정적 파일 찾기 |
| 숫자 자리에 `abc` | 400 | 값 채우기 |
| 깨진 JSON | 400 | 값 채우기 |
| 모르는 본문 형식 | 415 | 값 채우기 |
| Controller의 예외 | 500 | Controller |

**400이 다섯이에요.** 답의 본문이 누가 보냈는지 갈라 줘요.

![[네트워크_18-12_답의_모양.svg]]

> [!quote]- 원본: 두 답의 본문
> ```text
> <!doctype html>…HTTP Status 400 – Bad Request…
> {"timestamp":"2026-12-24T09:27:30.944Z",
>  "status":400,"error":"Bad Request","path":"/bikes/abc"}
> ```
> HTML은 꾸미는 부분을 빼고 옮겼고, JSON은 한 줄을 둘로 나눴어요.

"없는 주소"는 스프링이 정적 파일을 찾는 쪽으로 넘겼다가 404를 내요. 그래서 인터셉터까지 돌았어요.

### 4.3 스프링은 느리지 않아요

![[네트워크_18-12_시간.svg]]

메서드를 고르고 값을 채우는 데 **5µs쯤이에요.** 요청 하나가 200ms 걸렸다면 까닭은 스프링이 아니라 DB, 바깥 호출, 기다림이에요.

두 스레드를 깨워 이어받는 일과 시스템 콜이 앞뒤의 시간을 차지해요. 손님이 멀리 있으면 여기에 왕복 시간이 더해져요.

### 4.4 첫 요청은 달라요

![[네트워크_18-12_첫_요청.svg]]

처음에는 클래스를 읽고, 부품을 준비하고, 바이트코드를 한 줄씩 해석해요. 자주 도는 코드는 JVM이 기계어로 바꿔서 점점 빨라져요.

배포 직후 몰린 손님이 이 느린 때를 만나요. 앱이 켜질 때 **스스로 500번 부르게** 했더니 손님의 첫 요청이 135ms에서 2.8ms로 줄었어요.

DispatcherServlet만 미리 준비하는 설정(`load-on-startup`)으로는 거의 줄지 않았어요. 시간의 대부분은 실제로 불러 봐야 준비되는 것들이에요.

## 5. 내부 구조

스프링 MVC 안에서 일을 나눠 맡은 것들이에요.

| 이름 | 하는 일 | 실패하면 |
|---|---|---|
| `HandlerMapping` | 주소와 메서드로 부를 곳 찾기 | 404, 405 |
| `HandlerInterceptor` | 부르기 앞뒤의 공통 일 | 정한 대로 |
| `HandlerMethodArgumentResolver` | `@PathVariable`, `@RequestParam` 채우기 | 400 |
| `HttpMessageConverter` | JSON을 객체로, 객체를 JSON으로 | 400, 415, 406 |
| `HandlerExceptionResolver` | 예외를 상태 코드와 본문으로 | 500 |

> [!note]- 더 깊이: 필터에서 난 예외는 왜 `@ExceptionHandler`가 못 잡나
> - `@ExceptionHandler`는 DispatcherServlet **안에서** 예외를 받아요.
> - 필터는 그 바깥이라 예외가 Tomcat으로 바로 나가요.
> - Tomcat은 오류 주소(`/error`)로 요청을 한 번 더 돌리고, 스프링 부트의 `BasicErrorController`가 JSON을 만들어요. 요청 하나가 스프링에 **두 번** 들어와요.

## 6. 내부 동작 원리

로드밸런서(10.0.0.50)가 우리 Pod(10.0.10.87:8080)에 `GET /bikes/123`을 보냈어요.

1. NIC가 패킷을 메모리에 쓰고 커널을 깨워요([[17-04_NIC에서_애플리케이션까지|17-04 NIC에서 애플리케이션까지]]).
2. 커널의 TCP가 순서를 맞춰 소켓의 수신 버퍼에 넣어요.
3. 새 연결이면 줄에 세우고, `Acceptor`가 `accept`로 데려가요([[18-06_Tomcat_설정과_동시_접속|18-06 Tomcat 설정과 동시 접속]]).
4. `Poller`의 `epoll_wait`가 깨어나 작업 스레드에 넘겨요([[18-04_Tomcat_커넥터의_구조|18-04 Tomcat 커넥터의 구조]]).
5. 작업 스레드가 `read`로 읽어 요청 줄과 헤더로 풀어요. 규칙에 어긋나면 **여기서 400이에요.**
6. 필터를 차례로 지나요.
7. DispatcherServlet이 `/bikes/{id}`와 `GET`에 맞는 메서드를 찾아요.
8. 인터셉터를 지나고, `"123"`을 `int` 123으로 바꿔요.
9. `bike(123)`이 불려요. **우리 코드예요.** DB 연결을 빌리고 돌려줘요([[18-10_HikariCP와_네트워크_연결|18-10 HikariCP와 네트워크 연결]]).
10. 돌려준 객체를 JSON으로 바꿔 `write`해요.
11. 연결은 닫지 않고 `Poller`에게 돌려줘요.

## 7. 시각화

```mermaid
flowchart LR
    subgraph K[커널]
        direction TB
        N[NIC] --> T[TCP가 순서를 맞춤] --> Q[연결의 줄, 수신 버퍼]
    end
    subgraph C[Tomcat]
        direction TB
        A[Acceptor가 받음] --> P[Poller가 지켜봄] --> W[작업 스레드가 HTTP로 풂]
    end
    subgraph S[스프링과 우리 코드]
        direction TB
        F[필터] --> D[DispatcherServlet] --> V[값 채우기] --> B[Controller]
    end
    K --> C --> S
```

## 8. 실제 데이터 예시

같은 실패가 Tomcat의 접근 로그에는 **모두** 남았어요. 상태, 걸린 시간, 요청 줄이에요.

```text
400 22642us "GET - HTTP/1.1"
400 4567us "GET /bikes/1 HTTP/1.1"
403 10821us "GET /bikes/1 HTTP/1.1"
404 112271us "GET /nope HTTP/1.1"
400 13947us "GET /bikes/abc HTTP/1.1"
```

주소 자리의 `-`는 주소를 **풀지 못했다는** 뜻이에요. `404`가 112ms나 걸린 것은 DispatcherServlet에 처음 닿은 요청이라서예요.

**계산(기다림 찾기)**: 로드밸런서가 잰 시간은 850ms, Tomcat의 접근 로그는 50ms예요. 차이 800ms는 앱이 읽기 **전의** 기다림이에요. 작업 스레드나 연결의 줄을 봐요.

## 9. 실제 코드 및 설정 예시

**설정: Tomcat의 접근 로그.** 우리 코드까지 오지 않은 요청도 남아요.

```properties
server.tomcat.accesslog.enabled=true
# 바꿀 값: 로그를 둘 폴더
server.tomcat.basedir=/var/log/shop
# %a 손님, %s 상태, %D 걸린 마이크로초, %r 요청 줄
server.tomcat.accesslog.pattern=%a %s %Dus "%r"
```

**설정: 오류의 모양을 표준으로.** 스프링 안에서 난 400과 404가 RFC 9457 모양이 돼요.

```properties
spring.mvc.problemdetails.enabled=true
```

켠 뒤의 실제 답이에요. **무엇이 틀렸는지가** 손님에게 보여요.

```json
{"detail":"Failed to convert 'id' with value: 'abc'",
 "status":400, "title":"Bad Request"}
```

**코드: 준비됐다고 알리기 전에 데우기.** `ApplicationRunner`가 끝나야 스프링 부트가 "손님을 받을 수 있음"으로 바뀌어요.

```java
@Bean ApplicationRunner warmUp() {
    return args -> {
        var http = HttpClient.newHttpClient();
        var ask = HttpRequest.newBuilder(      // 바꿀 값: 자주 쓰는 읽기 주소들
            URI.create("http://localhost:8080/bikes/1")).build();
        for (int i = 0; i < 500; i++) http.send(ask, BodyHandlers.ofString());
    };
}
```

저장이나 결제처럼 **무언가를 바꾸는 주소는** 데우는 데 쓰지 않아요.

## 10. 장점과 단점

| 겹으로 나눈 장점 | 단점 |
|---|---|
| 로그인, 기록 같은 공통 일을 한 곳에 둬요 | 어디서 막혔는지 겉으로 안 보여요 |
| Tomcat을 다른 서버로 바꿔도 Controller는 그대로예요 | 같은 400이 여러 곳에서 나와요 |
| 잘못된 요청을 우리 코드 전에 걸러요 | 앞에서 걸러진 요청은 앱 로그에 없어요 |

## 11. 관련 기술과 비교

| 기준 | 필터 | 인터셉터 | AOP |
|---|---|---|---|
| 부르는 쪽 | Tomcat | DispatcherServlet | 스프링이 감싼 객체 |
| 어느 메서드인지 아나 | 몰라요 | 알아요 | 알아요 |
| 본문을 바꿀 수 있나 | 네 | 아니요 | 인수로 받은 뒤에 |
| 알맞은 일 | 인증, 추적 번호, 압축 | 권한, 화면의 공통 값 | 트랜잭션, 재시도 |

## 12. 실제 서비스 적용 사례

- **추적 번호**: 가장 앞의 필터가 `traceparent`를 읽거나 만들어 로그에 붙여요. Tomcat이 돌려보낸 요청에는 못 붙으니 접근 로그를 따로 모아요.
- **스프링 시큐리티**: 필터 하나로 들어와 안에서 여러 단계를 거쳐요. 401과 403은 Controller도, 인터셉터도 모르는 답이에요.
- **워밍업**: 준비됐다고 답하기 전에 자주 쓰는 주소를 스스로 수백 번 불러요. 쿠버네티스에서는 준비 확인(Readiness)이 그때까지 실패하게 해요.

## 13. 장애 상황과 해결 방법

### 13.1 어떤 손님만 늘 400을 받아요

**상황**: 한 손님이 모든 화면에서 400이에요. 앱 로그에는 그 손님이 아예 없어요.

**원인**: 쿠키가 쌓여 헤더가 8KB를 넘었어요. Tomcat이 헤더를 읽다가 돌려보냈어요.

**확인**: 답의 본문이 HTML이에요. 접근 로그에 그 손님의 IP와 400이 있어요. 손님의 브라우저에서 쿠키를 지우면 돼요.

**임시 해결**: `server.max-http-request-header-size`를 16KB로 올려요. **근본 해결**: 쿠키에 큰 값을 넣지 않아요. **재발 방지**: 접근 로그의 400을 지표로 보고, 앞의 프록시와 한도를 맞춰요.

### 13.2 앱의 지표는 50ms인데 손님은 2초래요

**상황**: 앱의 응답 시간 지표는 멀쩡한데 로드밸런서의 지표만 느려요.

**원인**: 작업 스레드가 다 차서 요청이 Tomcat의 줄에서 기다렸어요. 앱의 지표는 **필터부터** 재서 그 기다림을 몰라요.

**확인**: `tomcat.threads.busy`가 최대에 붙어 있는지 봐요. 로드밸런서의 시간에서 앱의 시간을 빼요.

**임시 해결**: 앱을 늘려요. **근본 해결**: 스레드를 붙잡는 느린 호출을 찾아요([[18-09_타임아웃의_종류|18-09 타임아웃의 종류]]). **재발 방지**: 바쁜 스레드의 비율에 알림을 걸어요.

### 13.3 배포할 때마다 1분 동안 느려요

**상황**: 새 Pod가 뜬 직후 시간 초과가 몇십 건 나요.

**원인**: 준비 안 된 클래스, 빈 연결 풀, 해석으로 도는 코드가 겹쳤어요.

**확인**: 느린 요청이 모두 뜬 지 1분 안의 Pod에서 나와요.

**임시 해결**: 새 Pod에 트래픽을 천천히 늘려요. **근본 해결**: 워밍업을 마친 뒤에 준비됐다고 답해요. **재발 방지**: CPU 한도를 너무 낮게 두지 않아요. 기계어로 바꾸는 일에도 CPU가 들어요.

## 14. 자주 하는 오해

- **"앱 로그에 없으니 요청이 안 왔다."** Tomcat까지는 왔을 수 있어요. 접근 로그를 봐요.
- **"400은 손님 잘못이니 볼 필요 없다."** 쿠키가 커진 것처럼 우리가 만든 400도 있어요.
- **"404는 Controller가 없다는 뜻뿐이다."** 앞의 프록시가 주소를 바꿔 보냈을 수도 있어요. 접근 로그의 요청 줄을 봐요.
- **"`@ExceptionHandler`가 모든 예외를 잡는다."** 필터와 Tomcat의 것은 못 잡아요.
- **"인터셉터에서 인증하면 충분하다."** 부를 상대를 찾은 뒤에 돌아요. 스프링 시큐리티처럼 필터에서 막는 것이 먼저예요.

## 15. 실습

**환경**: Docker. [[17-01_사용자_공간과_커널_공간|17-01 사용자 공간과 커널 공간]]의 상자에서 어디까지 닿았는지 헤더(`X-Reached`)로 알려 주는 앱을 켜요.

**준비: 앱을 만들어요.**

```bash
cd _examples/17-01
docker run --rm -v "$PWD/../18-12/road:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
. ./lib.sh && up
```

**켠 직후: 첫 요청은 100ms를 넘고, 스스로 데운 앱은 몇 ms예요.**

```bash
box bash /ex/18-12/road.sh --warm=true
box bash /ex/18-12/road.sh
```

**어디까지 갔나: Tomcat이 돌려보낸 400 셋은 닿은 곳이 비어 있어요.**

```bash
box bash /ex/18-12/where.sh
```

**답의 모양: Tomcat은 HTML, 스프링은 JSON이에요.**

```bash
printf 'GET /bikes/{1} HTTP/1.1\r\nHost: a\r\n\r\n' |
  box nc -q 1 localhost 8080 | tail -1 | cut -c1-80
box curl -s localhost:8080/bikes/abc
```

**구간의 시간: 스프링의 몫은 몇 µs예요.** 4만 번을 보내 JVM을 데운 뒤에 재요.

```bash
box bash -c 'javac -d /tmp/r /ex/18-12/Ride.java; java -cp /tmp/r Ride'
```

**접근 로그와 오류의 표준 모양: 우리 코드에 안 닿은 요청도 남아요.**

```bash
box bash /ex/18-12/road.sh --server.tomcat.basedir=/tmp/tc \
  --server.tomcat.accesslog.enabled=true \
  '--server.tomcat.accesslog.pattern=%s %Dus "%r"' \
  --server.tomcat.accesslog.buffered=false \
  --spring.mvc.problemdetails.enabled=true
box bash /ex/18-12/where.sh > /dev/null
box bash -c 'tail /tmp/tc/logs/*; curl -s localhost:8080/bikes/abc'
```

**정리**: `down`

## 16. 핵심 요약

- 커널, Tomcat, 필터, DispatcherServlet, 값 채우기, Controller 순서로 지나요.
- 돌려보낸 자리마다 상태 코드와 답의 모양이 달라요.
- 접근 로그는 우리 코드에 안 닿은 요청까지 남겨요.
- 스프링의 몫은 몇 µs예요. 켠 직후의 첫 요청만 달라요.

- 실무에서 특히: 접근 로그와 앱 로그를 함께 모아요.
- 면접에서 특히: 커널의 줄, `Poller`, 작업 스레드, DispatcherServlet을 한 이야기로 이어요.
- 장애 분석에서 특히: 바깥이 잰 시간에서 안쪽이 잰 시간을 빼면 기다린 자리가 나와요.

## 17. 이해도 검증

1. **(객관식)** 필터의 로그에도 남지 않는 것은?
   ① 숫자 자리에 `abc`를 넣은 요청 ② `Host` 헤더가 없는 요청 ③ 안 만든 메서드로 온 요청 ④ JSON이 깨진 요청
2. **(단답형)** 모든 요청을 받아 알맞은 메서드로 보내는 스프링의 서블릿은?
3. **(단답형)** JSON을 자바 객체로 바꾸는 일을 맡은 것의 이름은?
4. **(계산)** 로드밸런서는 1,300ms, 앱의 필터는 300ms로 쟀어요. 필터 앞에서 얼마나 기다렸나요? 네트워크 왕복은 2ms예요.
5. **(계산)** 요청 하나에 스프링이 5µs를 써요. 초당 2,000건이면 CPU 하나의 몇 %인가요?
6. **(서술형)** 같은 400인데 하나는 HTML, 하나는 JSON인 까닭은?
7. **(동작 원리)** 새 연결로 온 `GET /bikes/123`이 Controller에 닿을 때까지를 스레드 이름과 함께 설명해 보세요.
8. **(장애 분석)** 새로 만든 API가 우리 컴퓨터에서는 되는데 서버에서는 405예요. 앱의 Controller 로그는 없어요. 무엇을 보나요?
9. **(설계)** 요청마다 추적 번호, 로그인 확인, 관리자 권한 확인, 트랜잭션이 필요해요. 각각 어디에 두나요?

> [!success]- 정답과 해설
> 1. **필터에 안 남는 것**: `Host` 헤더가 없는 요청이에요. Tomcat이 헤더를 풀다가 돌려보내요.
> 2. **스프링의 접수대**: DispatcherServlet이에요.
> 3. **JSON을 바꾸는 것**: `HttpMessageConverter`예요.
> 4. **앞에서 기다린 시간**: 1,300 − 300 − 2 = 998ms예요. 작업 스레드의 줄부터 봐요.
> 5. **스프링의 몫**: 2,000 × 5µs = 10,000µs = 10ms예요. 1초의 1%예요.
> 6. **모양이 다른 까닭**: 보낸 곳이 달라요. HTML은 Tomcat이 요청을 풀다 실패한 것이고, JSON은 스프링이 값을 채우다 실패한 거예요.
> 7. **스레드의 이어받기**: 커널이 악수를 마치고 줄에 세우면 `Acceptor`가 `accept`해요. `Poller`가 `epoll_wait`로 바이트를 기다리다 `exec` 스레드에 넘겨요. 그 스레드가 읽고 풀고, 필터와 DispatcherServlet을 지나 값을 채운 뒤 Controller를 불러요.
> 8. **서버에서만 405**: 주소는 있는데 그 메서드가 없다는 뜻이에요. 새 코드가 배포됐는지, 앞의 프록시가 메서드나 주소를 바꾸는지 접근 로그의 요청 줄로 확인해요.
> 9. **둘 곳**: 추적 번호와 로그인 확인은 필터, 관리자 권한은 시큐리티의 규칙이나 인터셉터, 트랜잭션은 AOP(`@Transactional`)예요.

## 18. 예상 기술 면접 질문

**Q1. HTTP 요청이 스프링 Controller에 도달하는 과정을 설명해 주세요.**

- 답변: 커널이 TCP 연결을 맺어 줄에 세우면 Tomcat의 Acceptor가 받아요. Poller가 epoll로 데이터를 기다리다 작업 스레드에 넘기고, 그 스레드가 HTTP를 풀어 필터를 지나 DispatcherServlet을 불러요. DispatcherServlet은 HandlerMapping으로 메서드를 찾고, 인터셉터를 지나 인수를 채운 뒤 Controller를 불러요. 결과는 메시지 변환기가 JSON으로 바꿔요.
- 꼬리 질문: 어디까지가 한 스레드인가요? (HTTP를 푸는 일부터 답을 쓰는 일까지 작업 스레드 하나예요. 그래서 ThreadLocal이 이어져요.)

**Q2. 필터와 인터셉터는 어떻게 다른가요?**

- 답변: 필터는 서블릿 컨테이너가 DispatcherServlet 앞에서 부르고, 인터셉터는 스프링이 부를 메서드를 찾은 뒤에 불러요. 그래서 필터는 요청과 답을 감싸 바꿀 수 있고, 인터셉터는 어느 메서드가 불리는지 알아요.
- 꼬리 질문: 필터의 예외를 `@ExceptionHandler`로 잡을 수 있나요? (아니요. DispatcherServlet 바깥이라 `/error`로 처리돼요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 열 가지 요청의 답과 닿은 곳, 구간의 시간, 첫 요청의 시간, 접근 로그는 직접 봤어요. 시간은 같은 컴퓨터 안에서 잰 값이라 실제 회선의 왕복은 들어 있지 않아요.

- [Spring Framework: DispatcherServlet](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-servlet.html): 구성 요소
- [Spring Framework: Processing](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-servlet/sequence.html): 요청을 처리하는 순서
- [Spring Boot: SpringApplication](https://docs.spring.io/spring-boot/reference/features/spring-application.html): `ApplicationRunner`가 끝난 뒤에 손님을 받을 수 있음으로 바뀜
- [AbstractAccessLogValve.java (Tomcat 11)](https://github.com/apache/tomcat/blob/11.0.x/java/org/apache/catalina/valves/AbstractAccessLogValve.java): 접근 로그의 `%D`는 마이크로초
- [AbstractHttp11Protocol.java (Tomcat 11)](https://github.com/apache/tomcat/blob/11.0.x/java/org/apache/coyote/http11/AbstractHttp11Protocol.java): 헤더의 한도 8KB
- [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457.html): HTTP API의 오류를 담는 표준 모양
