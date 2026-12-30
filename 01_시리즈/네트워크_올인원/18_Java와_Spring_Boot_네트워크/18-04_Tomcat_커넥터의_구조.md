---
id: "18-04"
title: "Tomcat 커넥터의 구조"
part: "18 Java와 Spring Boot 네트워크"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Linux 6.18, JDK 25, Spring Boot 4.2.1(Tomcat 11.0.30)"
tags: [network]
aliases: [Tomcat, 톰캣, Servlet, 서블릿, Acceptor, Poller, Worker Thread, 작업 스레드, NioEndpoint, Coyote, Catalina, 커넥터, http-nio-8080-exec]
---

# 18-04. Tomcat 커넥터의 구조

**스프링 앱의 `http-nio-8080-exec-1`은 무엇이고, 그 앞에서는 누가 일했을까요?**

> **한 문장 답**: 연결을 받는 스레드 하나, 말하기를 기다리는 스레드 하나, 요청을 처리하는 스레드 여럿이 나눠 일해요. `exec`가 **처리하는** 스레드예요.

![[네트워크_18-04_대표.svg]]

**기억할 세 줄**

1. 조용한 연결은 `Poller`가 맡아서 작업 스레드를 안 써요.
2. 요청이 시작되면 **답을 다 쓸 때까지** 작업 스레드 하나를 써요.
3. 본문을 천천히 보내는 손님과 답을 천천히 받는 손님은 작업 스레드를 붙잡아요.

## 0. 학습 정보

- **목표**
  - `Acceptor`, `Poller`, 작업 스레드의 일을 나눠 말해요.
  - 어떤 손님이 스레드를 붙잡는지 가려요.
  - 스레드 덤프에서 스레드가 멈춘 자리를 읽어요.
- **선행 지식**: [[17-06_입출력_다중화와_epoll|17-06 입출력 다중화와 epoll]], [[18-02_Java_NIO와_Selector|18-02 Java NIO와 Selector]]
- **난이도**: 보통
- **관련 장**: [[18-05_요청당_스레드와_이벤트_루프와_가상_스레드|18-05 요청당 스레드와 이벤트 루프와 가상 스레드]], [[18-06_Tomcat_설정과_동시_접속|18-06 Tomcat 설정과 동시 접속]], [[18-12_요청이_Controller에_도달하기까지|18-12 요청이 Controller에 도달하기까지]], [[20-09_Nginx와_Apache와_HAProxy와_Envoy|20-09 Nginx와 Apache와 HAProxy와 Envoy]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 세 스레드의 역할 | 3 | 5 | 3 | 5 | 5 |
| 느린 손님과 스레드 | 3 | 5 | 4 | 4 | 5 |
| 서블릿과 `DispatcherServlet` | 1 | 5 | 1 | 5 | 3 |

## 1. 한 문장 정의

- **커넥터(Connector)는** Tomcat에서 소켓을 맡아 바이트를 HTTP 요청으로 바꾸는 부분이에요.
- **서블릿(Servlet)은** 요청 하나를 받아 답을 쓰는 자바 객체의 표준 모양이에요. 스프링 MVC 전체가 `DispatcherServlet`이라는 서블릿 하나예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 병원
> - 접수(`Acceptor`)는 들어온 사람에게 번호를 줘요.
> - 대기실 직원(`Poller`)은 앉아 있는 사람 가운데 **준비된 사람만** 불러요.
> - 진료실(작업 스레드)은 한 번에 한 사람이에요. 방 수가 동시에 볼 수 있는 수예요.

**비유와 다른 점**은 진료가 끝나도 손님이 안 나간다는 거예요. 연결을 열어 둔 채 대기실로 돌아가 다음 요청을 준비해요. 그래서 연결 수와 진료실 수가 크게 달라도 돼요.

## 3. 등장 배경

예전 Tomcat(8.5판부터 없어진 BIO 커넥터)은 연결마다 스레드를 붙였어요. HTTP가 연결을 열어 두기 시작하자, **말없이 열어 둔 연결이** 스레드를 차지했어요.

NIO 커넥터는 기다리는 일만 `Selector`에 맡겼어요. 요청을 처리하는 동안은 여전히 스레드 하나예요. 개발자가 쓰는 서블릿 코드는 그대로 두고 **대기 비용만 없앤** 절충이에요.

## 4. 핵심 개념

### 4.1 요청 하나를 세 스레드가 이어받아요

![[네트워크_18-04_한_요청.svg]]

`Poller`는 말했다는 알림을 받으면 **지켜보기를 멈추고** 작업 스레드에 넘겨요. 처리하는 동안 같은 연결을 둘이 건드리지 않게 하는 거예요. 답을 보내고 나면 다시 지켜봐요.

글자를 읽고 HTTP로 푸는 일도 작업 스레드가 해요. `Poller`는 깨우기만 해요.

### 4.2 무엇을 기다리는지에 따라 스레드를 붙잡아요

![[네트워크_18-04_기다리는_곳.svg]]

**헤더를 쓰다 만 손님은** 스레드를 놓아줘요. 덜 왔으면 `Poller`에게 돌려보내고 더 오면 이어 읽어요.

**본문은 달라요.** Controller가 이미 시작됐고, `getInputStream().read()`는 **기다리는 모양**이라고 서블릿 표준이 정했어요. 돌아갈 수 없으니 스레드가 자요. 답을 쓰는 `write`도 같아요.

그래서 느린 업로드와 느린 다운로드가 스레드를 말려요. 앞의 Nginx가 본문을 다 받은 뒤 넘기는 까닭이 이거예요([[20-09_Nginx와_Apache와_HAProxy와_Envoy|20-09 Nginx와 Apache와 HAProxy와 Envoy]]).

### 4.3 작업 스레드는 겹을 지나 Controller에 닿아요

![[네트워크_18-04_겹.svg]]

모두 **같은 스레드의 함수 호출이에요.** 그래서 `ThreadLocal`에 넣은 로그인 정보가 필터에서 Controller까지 이어져요. 다른 스레드로 넘기면 끊겨요.

서블릿과 Controller는 **객체가 하나이고 스레드가 여럿이에요.** 필드에 요청마다 다른 값을 두면 섞여요.

### 4.4 스레드는 필요할 때 늘어요

켠 직후 10개(`minSpareThreads`)였고, 요청 50개가 겹치자 50개가 됐어요. 최대는 200개(`maxThreads`)예요.

**정확히 말하면** 자바의 기본 스레드 풀과 순서가 달라요. 자바 기본은 줄이 꽉 차야 스레드를 늘리는데, Tomcat은 **먼저 200개까지 늘리고** 그다음에 줄을 세워요.

## 5. 내부 구조

| 이름 | 스레드 수 | 하는 일 |
|---|:-:|---|
| `http-nio-8080-Acceptor` | 1 | 막히는 `accept`. 연결 수를 세고, 넘으면 멈춤 |
| `http-nio-8080-Poller` | 1 | `Selector`로 모든 조용한 연결을 지켜봄 |
| `http-nio-8080-exec-N` | 10에서 200 | 읽기, HTTP로 풀기, 필터, Controller, 쓰기 |
| `Catalina-utility-N` | 2 | 시간 지난 세션 치우기 같은 뒷일 |

이름의 `nio`는 입출력 방식, `8080`은 포트예요. Tomcat 안에서 소켓과 HTTP를 맡은 쪽을 Coyote, 서블릿을 맡은 쪽을 Catalina라고 불러요. 스택과 로그에 이 이름이 나와요.

> [!note]- 더 깊이: Controller까지의 실제 호출 순서
> `/inside`가 자기 스택을 거꾸로 돌려줘요. 되풀이되는 것을 줄였어요.
> - 커넥터: `NioEndpoint$SocketProcessor`, `Http11Processor.service`, `CoyoteAdapter.service`
> - 컨테이너: `StandardEngineValve`, `StandardHostValve`, `StandardContextValve`, `StandardWrapperValve`
> - 필터: `CharacterEncodingFilter`, `FormContentFilter`, `RequestContextFilter`, `WsFilter`
> - 스프링: `DispatcherServlet.doDispatch`, `RequestMappingHandlerAdapter`, `InvocableHandlerMethod`, `App.inside`

## 6. 내부 동작 원리

1. `Acceptor`가 연결 수를 하나 올려요. 최대(`maxConnections`)면 여기서 멈춰요.
2. `accept`로 소켓을 받아 안 막히게 바꾸고 `Poller`에게 줘요.
3. `Poller`가 epoll에 등록하고 기다려요.
4. 데이터가 오면 등록을 지우고, 소켓을 감싼 일을 스레드 풀에 넣어요.
5. 작업 스레드가 요청 줄과 헤더를 읽어요. 덜 왔으면 `Poller`에게 돌려주고 끝내요.
6. 다 왔으면 필터와 서블릿을 불러요. 본문은 Controller가 읽을 때 읽어요.
7. 답을 쓰고, 연결을 계속 쓸 거면 `Poller`에게 돌려줘요. 아니면 닫아요.

## 7. 시각화

```mermaid
flowchart TB
    N[새 연결] --> P[Poller가 지켜봄]
    P -->|바이트가 옴| H{헤더가 다 왔나}
    H -->|아니요| P
    H -->|예| C[필터와 Controller]
    C -->|본문이 덜 옴| W[스레드가 기다림]
    W --> C
    C -->|답을 다 씀, 연결 유지| P
    C -->|답을 다 씀, 연결 끝| E[닫음]
```

## 8. 실제 데이터 예시

9000번에 만들어 둔 창으로 본 Tomcat의 속이에요. 손님은 늘 50명이에요.

| 손님이 하는 일 | 연결 | 작업 스레드 | 바쁜 스레드 |
|---|:-:|:-:|:-:|
| 답을 받고 쉼 | 51 | 10 | **0** |
| 헤더를 쓰다 맒 | 51 | 19 | **0** |
| 본문을 쓰다 맒 | 51 | 50 | **50** |
| 20MB 답을 안 읽음 | 51 | 50 | **50** |

**계산**: 1MB 사진을 초당 100KB로 올리는 휴대폰이 있어요. 하나가 스레드를 1,000 ÷ 100 = 10초 붙잡아요. 스레드 200개면 초당 200 ÷ 10 = 20건이 한계예요. Nginx가 먼저 다 받아 0.02초 만에 넘기면 같은 200개로 초당 10,000건이에요. 그 앞에서 CPU나 DB가 먼저 막혀요.

## 9. 실제 코드 및 설정 예시

**설정: 스프링 부트에서 커넥터 다루기.** 적힌 값은 기본값이에요. 정하는 법은 [[18-06_Tomcat_설정과_동시_접속|18-06 Tomcat 설정과 동시 접속]]에서 다뤄요.

```properties
server.port=8080
server.tomcat.threads.max=200
server.tomcat.threads.min-spare=10
server.tomcat.max-connections=8192
server.tomcat.accept-count=100
```

**코드: 기다리는 동안 스레드 돌려주기.** `Callable`을 돌려주면 작업 스레드가 먼저 나가고, 일은 다른 스레드가 해요.

```java
@GetMapping("/later")
Callable<String> later(@RequestParam int ms) {
    String first = me();
    return () -> { Thread.sleep(ms);
        return "받은 스레드 " + first + ", 일한 스레드 " + me(); };
}
```

부르면 이렇게 답해요.

```text
받은 스레드 http-nio-8080-exec-20, 일한 스레드 task-1
```

일이 사라진 것이 아니라 **다른 스레드 풀로 옮겨 간** 거예요. 바깥 서버의 답을 안 막히게 기다릴 때 이득이 커요.

**설정: 본문을 다 받은 뒤 넘기기.** 앞의 Nginx에 둬요. `on`이 기본값이라, 끄지 않았는지를 봐요.

```nginx
proxy_request_buffering on;   # 업로드를 다 받고 앱에 넘겨요
proxy_buffering on;           # 앱의 답을 받아 두고 천천히 내보내요
client_max_body_size 10m;     # 바꿀 값: 허락할 가장 큰 본문
```

## 10. 장점과 단점

| 장점 | 단점 |
|---|---|
| 조용한 연결 수천 개가 공짜에 가까워요 | 동시에 처리하는 요청은 스레드 수까지예요 |
| 코드를 위에서 아래로 쓰면 돼요 | 느린 DB와 느린 손님이 스레드를 말려요 |
| `ThreadLocal`과 스택이 요청을 따라가요 | 스레드마다 메모리와 전환 값이 들어요 |

## 11. 관련 기술과 비교

| 기준 | Tomcat | Jetty | Netty(WebFlux) |
|---|---|---|---|
| 서블릿 표준 | 네 | 네 | 아니요 |
| 스프링 부트에서 | 웹 MVC의 기본 | 바꿔 끼움 | WebFlux의 기본 |
| 기다리는 연결 | `Poller` 하나 | `Selector` 몇 개 | 이벤트 루프 몇 개 |
| 요청 처리 | 작업 스레드 | 작업 스레드 | 같은 이벤트 루프 |

## 12. 실제 서비스 적용 사례

- **보통의 스프링 웹 앱**: 이 구조예요. 응답이 빠르고 DB를 쓰는 앱에는 기본값으로 충분한 때가 많아요.
- **대용량 업로드**: 본문이 앱을 안 지나게 S3에 바로 올리는 주소를 만들어 줘요. 스레드도 대역폭도 아껴요.
- **실시간 알림(SSE)**: 서블릿의 비동기 기능으로 스레드를 돌려주고 연결만 열어 둬요([[19-02_Server-Sent_Events|19-02 Server-Sent Events]]).

## 13. 장애 상황과 해결 방법

### 13.1 CPU는 한가한데 요청이 줄을 서요

**상황**: 응답이 갑자기 몇 초로 늘었어요. CPU는 10%예요.

**원인**: 작업 스레드 200개가 모두 무언가를 **기다리고** 있어요.

**확인**: `jstack`에서 `exec` 스레드가 멈춘 자리를 세요. 실습에서 본 두 자리예요.

```text
본문을 기다림
    NioSocketWrapper.fillReadBuffer … CoyoteInputStream.read … App.upload
받아 가기를 기다림
    NioSocketWrapper.doWrite … CoyoteOutputStream.write … App.big
```

DB를 기다리면 JDBC 드라이버의 읽기, DB 연결을 기다리면 `HikariPool.getConnection`이 보여요. 한가한 스레드는 `TaskQueue.take`나 `poll`에 있어요.

**임시 해결**: 느린 기능을 막거나 인스턴스를 늘려요. **근본 해결**: 기다리게 한 것을 고쳐요. 느린 손님이면 앞의 프록시가 버퍼링하게 하고, DB면 쿼리와 타임아웃을 봐요. **재발 방지**: 바쁜 스레드 수를 지표로 남기고 80%에서 알려요.

### 13.2 로그인한 사용자가 다른 사람으로 보여요

**상황**: 가끔 mina의 화면에 jun의 이름이 나와요.

**원인**: 작업 스레드를 **돌려 쓰는데** `ThreadLocal`을 안 비웠어요. 또는 Controller의 필드에 사용자를 담았어요.

**확인**: `ThreadLocal.set`을 모두 찾아 `finally`에 `remove()`가 있는지 봐요. `@Controller`와 `@Service`에 바뀌는 필드가 있는지 봐요.

**임시 해결**: 문제의 기능을 끄고 화면 캐시를 비워요. 개인정보가 보였다면 담당자에게 바로 알려요. **근본 해결**: `finally`에서 지우고, 요청의 값은 매개변수로 넘겨요. **재발 방지**: 두 사용자가 번갈아 부르는 시험을 스레드 1개로 돌려요. 늘 같은 스레드라 바로 드러나요.

## 14. 자주 하는 오해

- **"NIO 커넥터라 Controller도 안 막힌다."** 기다리는 연결만 안 막혀요. Controller는 스레드를 하나씩 써요.
- **"동시 접속 200명이 한계다."** 동시에 **처리하는 요청** 200개예요. 연결은 8,192개까지 받아요.
- **"`exec` 스레드가 200개 떠 있으면 문제다."** 한 번 늘었다가 쉬는 것일 수 있어요. **바쁜** 수를 봐요.
- **"느린 헤더 공격으로 Tomcat의 스레드가 마른다."** NIO에서는 스레드가 아니라 연결 수를 채워요. 그래도 해로워서 앞의 프록시에서 시간을 제한해요.

## 15. 실습

**환경**: Docker. [[17-01_사용자_공간과_커널_공간|17-01 사용자 공간과 커널 공간]]의 상자에서 스프링 앱을 켜요. 내 컴퓨터 안에서만 돌려요.

**준비: 앱을 만들고 켜요.**

```bash
cd _examples/17-01
docker run --rm -v "$PWD/../18-04/shop:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
. ./lib.sh && up && box bash /ex/18-04/shop.sh
```

**스레드의 이름: `exec` 10개와 `Poller`, `Acceptor`가 하나씩이에요.**

```bash
box bash -c 'jstack $(pgrep -x java) | grep -oE "^\"http-nio[^\"]*\""'
```

**한 요청: 세 스레드가 이어받아요.**

```bash
box bash /ex/18-04/trace.sh
```

**멈춰 있는 손님 50명: 쉬거나 헤더를 쓰다 만 손님은 0개, 본문을 쓰다 말거나 답을 안 읽는 손님은 50개를 붙잡아요.**

```bash
for w in idle head body read; do box java /ex/18-04/Guests.java $w; done
```

**멈춘 자리: `fillReadBuffer`가 보여요.**

```bash
box bash -c 'java /ex/18-04/Guests.java body 1500 & sleep 2.2
  jstack $(pgrep -x java | head -1) | grep -A6 "exec-4\"" | cut -c1-80'
```

**지나온 길: 커넥터에서 Controller까지의 이름이 차례로 나와요.**

```bash
box curl -s localhost:8080/inside
```

**정리**: `down`

## 16. 핵심 요약

- `Acceptor`가 받고, `Poller`가 기다리고, 작업 스레드가 처리해요.
- 조용한 연결과 덜 온 헤더는 스레드를 안 써요. 본문과 답은 써요.
- 필터부터 Controller까지는 같은 스레드의 함수 호출이에요.
- Tomcat은 스레드를 먼저 늘리고 그다음에 줄을 세워요.

- 실무에서 특히: 느린 손님은 앞의 프록시가 맡게 해요. `ThreadLocal`은 `finally`에서 비워요.
- 면접에서 특히: "NIO인데 왜 스레드가 200개인가"에 기다리는 일과 처리하는 일을 나눠 답해요.
- 장애 분석에서 특히: 바쁜 `exec` 스레드가 **어느 자리에서** 멈췄는지 세요.

## 17. 이해도 검증

1. **(객관식)** 작업 스레드를 붙잡지 않는 손님은?
   ① 답을 받고 연결만 열어 둔 손님 ② 본문을 천천히 보내는 손님 ③ 큰 답을 천천히 받는 손님 ④ 느린 쿼리를 부른 손님
2. **(단답형)** 조용한 연결을 `Selector`로 지켜보는 스레드의 이름은?
3. **(단답형)** 스프링 MVC의 모든 요청을 받는 서블릿의 이름은?
4. **(계산)** 요청 하나가 평균 50ms이고 작업 스레드가 200개예요. 이론상 초당 최대 처리량은?
5. **(계산)** 연결 3,000개 중 4%가 동시에 처리 중이에요. 바쁜 스레드는 몇 개인가요?
6. **(서술형)** 덜 온 헤더는 스레드를 안 붙잡는데 덜 온 본문은 붙잡는 까닭은?
7. **(동작 원리)** `Poller`가 작업 스레드에 소켓을 넘기기 전에 epoll에서 등록을 지우는 까닭은?
8. **(장애 분석)** 스레드 덤프에서 `exec` 200개 중 180개가 `NioSocketWrapper.doWrite`에 있어요. 무슨 일이고 무엇을 고치나요?
9. **(설계)** 휴대폰에서 평균 5MB의 사진을 올리는 기능을 만들어요. 스레드가 마르지 않게 하려면?

> [!success]- 정답과 해설
> 1. **안 붙잡는 손님**: 연결만 열어 둔 손님이에요. `Poller`가 맡아요.
> 2. **지켜보는 스레드**: `http-nio-8080-Poller`예요.
> 3. **모든 요청의 서블릿**: `DispatcherServlet`이에요.
> 4. **최대 처리량**: 200 ÷ 0.05 = 초당 4,000건이에요. CPU와 DB가 버틴다는 조건이에요.
> 5. **바쁜 스레드**: 3,000 × 0.04 = 120개예요.
> 6. **헤더와 본문**: 헤더를 읽을 때는 아직 Controller를 안 불러서 하던 일을 두고 나갈 수 있어요. 본문은 Controller가 부른 `read()` 안이라, 돌아가려면 데이터가 있어야 해요.
> 7. **등록을 지우기**: 처리하는 동안 데이터가 더 오면 또 알림이 와서, 다른 작업 스레드가 같은 연결을 함께 읽게 돼요. 끝난 뒤 다시 등록해요.
> 8. **`doWrite`에 멈춤**: 답을 받는 쪽이 느려요. 큰 답을 앱이 직접 보내고 있을 거예요. 앞의 프록시에 버퍼링을 켜고, 큰 파일은 CDN이나 S3에서 받게 하고, 답을 페이지로 나눠요.
> 9. **사진 올리기**: 앱은 짧은 시간만 쓸 수 있는 S3 업로드 주소를 만들어 주고, 사진은 휴대폰이 S3로 바로 올려요. 앱을 지나야 한다면 Nginx가 다 받은 뒤 넘기게 하고 크기를 제한해요.

## 18. 예상 기술 면접 질문

**Q1. Tomcat이 요청을 받아 Controller에 전하기까지를 설명해 주세요.**

- 답변: `Acceptor` 스레드가 연결을 받아 `Poller`에게 넘겨요. `Poller`는 `Selector`로 지켜보다가 데이터가 오면 작업 스레드에 넘겨요. 작업 스레드가 HTTP를 풀고, 필터를 지나 `DispatcherServlet`이 맞는 Controller를 불러요. 답을 쓰면 연결은 `Poller`에게 돌아가요.
- 꼬리 질문: 동시 접속이 1만이면 스레드도 1만 개인가요? (아니요. 조용한 연결은 `Poller` 하나가 맡아요. 동시에 처리하는 요청만큼만 써요.)

**Q2. Tomcat은 NIO를 쓰는데 왜 요청마다 스레드가 필요한가요?**

- 답변: 서블릿의 입출력이 기다리는 모양이고, 그 안에서 부르는 JDBC도 막히기 때문이에요. NIO는 요청과 요청 사이의 기다림만 없애 줘요.
- 꼬리 질문: 그 기다림까지 없애려면요? (WebFlux처럼 끝까지 안 막히게 짜거나, 가상 스레드로 기다리는 값을 싸게 만들어요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 스레드 이름, 시스템 콜의 순서, 붙잡힌 스레드의 수, 멈춘 자리, 호출 순서는 직접 봤어요. Jetty와 S3 업로드는 돌려 보지 않았어요.

- [Tomcat 11: The HTTP Connector](https://tomcat.apache.org/tomcat-11.0-doc/config/http.html): 스레드가 늘어나는 순서, 기본값
- [NioEndpoint.java (Tomcat 11)](https://github.com/apache/tomcat/blob/11.0.x/java/org/apache/tomcat/util/net/NioEndpoint.java): `Poller`와 `SocketProcessor`
- [Acceptor.java (Tomcat 11)](https://github.com/apache/tomcat/blob/11.0.x/java/org/apache/tomcat/util/net/Acceptor.java): 연결 수를 먼저 세고 받음
- [Nginx: ngx_http_proxy_module](https://nginx.org/en/docs/http/ngx_http_proxy_module.html): `proxy_request_buffering`, `proxy_buffering`의 기본값
