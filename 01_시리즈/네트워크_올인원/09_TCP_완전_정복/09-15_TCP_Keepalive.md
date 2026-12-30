---
id: "09-15"
title: "TCP Keepalive"
part: "09 TCP 완전 정복"
status: 초안
verified: 2026-12-26
lab: "Docker 29.10, Linux 6.18, tcpdump, ss, JDK 25"
tags: [network]
aliases: [TCP keepalive, SO_KEEPALIVE, TCP_USER_TIMEOUT, tcp_keepalive_time, 죽은 연결 감지]
---

# 09-15. TCP Keepalive

**DB가 쿼리를 12분 만에 끝냈는데, 배치는 다음 날까지 결과를 기다리고 있어요. 오류도 없어요. 왜 모를까요?**

> **한 문장 답**: 조용한 TCP 연결에는 **아무 패킷도 오가지 않아서** 상대가 사라져도 알 방법이 없어요. **keepalive**는 커널이 가끔 "듣고 있어?"라고 물어서 이것을 알아내요.

![[네트워크_09-15_대표.svg]]

**기억할 세 줄**

1. 기본으로 **꺼져 있고**, 켜도 2시간이 지나야 묻기 시작해요. 켜고, 숫자도 줄여야 해요.
2. 답하는 것은 상대의 **커널**이에요. 프로그램이 멈춘 것은 못 찾아요.
3. 보낸 데이터가 확인되지 않은 동안에는 쉬어요. 그래서 **읽기 타임아웃**도 함께 필요해요.

## 0. 학습 정보

- **목표**
  - 조용한 연결의 상대가 죽었는지 TCP가 스스로 알지 못하는 이유를 설명해요.
  - keepalive의 세 숫자로 알아채는 데 걸리는 시간을 계산해요.
  - keepalive, `TCP_USER_TIMEOUT`, 애플리케이션의 하트비트 중 무엇을 쓸지 골라요.
- **선행 지식**: [[07-03_연결_추적|07-03 연결 추적]], [[09-05_연결_종료와_Half_Close|09-05 연결 종료와 Half Close]], [[09-09_재전송과_RTO|09-09 재전송과 RTO]]
- **난이도**: 보통
- **관련 장**: [[12-09_HTTP_연결_관리|12-09 HTTP 연결 관리]], [[18-10_HikariCP와_네트워크_연결|18-10 HikariCP와 네트워크 연결]], [[19-04_WebSocket_연결_유지와_종료|19-04 WebSocket 연결 유지와 종료]], [[27-11_ALB와_NLB의_Target_Group|27-11 ALB와 NLB의 Target Group]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 죽은 연결 감지 | 4 | 5 | 5 | 4 | 5 |
| TCP_USER_TIMEOUT | 3 | 3 | 4 | 2 | 4 |

## 1. 한 문장 정의

- **TCP keepalive는** 오래 조용한 연결에 커널이 **빈 확인 패킷**을 보내, 상대가 아직 살아 있는지 물어보는 기능이에요.
- **`TCP_USER_TIMEOUT`은** 보낸 데이터가 확인되지 않은 채 얼마나 지나면 연결을 포기할지 정하는 값이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 긴 통화의 침묵
> 친구와 통화하다가 둘 다 각자 일을 해요. 10분째 조용해요. 전화가 끊긴 걸까요, 그냥 말이 없는 걸까요? 조용한 것만으로는 몰라요.
>
> 그래서 가끔 "듣고 있어?"라고 물어요. "응"이 오면 안심하고, 세 번 물어도 답이 없으면 끊어요. keepalive가 이것이에요.

**비유와 다른 점**: "응"은 친구가 아니라 **친구의 전화기가 자동으로** 답해요. 전화기(커널)가 멀쩡하면 친구(프로그램)가 쓰러져 있어도 "응"이 와요.

## 3. 등장 배경

TCP 연결은 두 컴퓨터의 **기억**이에요. 회선을 붙잡고 있는 것이 아니에요. 주고받을 것이 없으면 패킷도 없어요. 잠깐 길이 끊겼다 이어져도 연결이 살아 있게 하려고 처음부터 그렇게 설계했어요.

대신 문제가 생겨요. 상대의 전원이 나가거나 가운데 방화벽이 기록을 지워도 **아무 패킷도 오지 않아** 알 수 없어요. 서버에는 이런 유령 연결이 쌓이고, 데이터를 기다리는 스레드는 영원히 기다려요.

keepalive는 이를 위한 선택 기능이에요. RFC 9293은 **기본으로 꺼 두어야 하고**, 간격의 기본값은 **2시간 이상**이어야 한다고 정해요. 멀쩡한 연결을 잠깐의 장애 때문에 끊을 수 있고, 쓸데없는 패킷이 늘기 때문이에요. 이 신중한 기본값이 오늘날에는 너무 느려서, 실무에서는 줄여 써요.

## 4. 핵심 개념

### 4.1 세 숫자가 알아채는 시간을 정해요

![[네트워크_09-15_시간.svg]]

| Linux 설정 | 소켓 옵션 | 뜻 | 기본값 |
|---|---|---|--:|
| `tcp_keepalive_time` | `TCP_KEEPIDLE` | 조용한 지 얼마나 되면 묻기 시작하나 | 7,200초 |
| `tcp_keepalive_intvl` | `TCP_KEEPINTVL` | 답이 없으면 몇 초 뒤에 다시 묻나 | 75초 |
| `tcp_keepalive_probes` | `TCP_KEEPCNT` | 몇 번 답이 없으면 끊나 | 9번 |

**값을 넣으면**: 알아채는 시간 = 시작 시간 + 간격 × 횟수예요. 기본값이면 7,200 + 75 × 9 = 7,875초, **2시간 11분 15초**예요. 60초, 10초, 3번으로 줄이면 60 + 10 × 3 = 90초예요.

**깨지는 때**: **소켓마다 켜야** 해요(`SO_KEEPALIVE`). 커널의 숫자만 줄이면, 켜지 않은 소켓에는 아무 효과가 없어요.

### 4.2 가운데 장비의 기억도 살려 둬요

![[네트워크_09-15_유휴.svg]]

NAT, 방화벽, LB는 오래 조용한 연결의 기록을 지워요. 확인 패킷이 지나가면 그 시계가 다시 시작돼요. 죽은 연결을 찾는 것보다 **이 이유로 더 자주** 써요.

**깨지는 때**: 장비의 유휴 시간보다 **짧은 간격**이어야 해요. AWS NAT Gateway의 350초([[07-08_클라우드_NAT와_포트_고갈|07-08 클라우드 NAT와 포트 고갈]])보다 기본 7,200초가 훨씬 길어서, 켜기만 하고 숫자를 안 줄이면 소용없어요.

### 4.3 요청을 보낸 직후에 사라지면 keepalive가 쉬어요

![[네트워크_09-15_빈틈.svg]]

시작 30초, 간격 10초, 3번으로 켠 연결이에요. **보낸 데이터가 아직 확인되지 않은 동안에는 keepalive가 쉬고** 재전송 타이머가 일해요. 재전송은 `tcp_retries2`를 다 쓸 때까지, 대략 15분 이상 가요. 이 빈틈을 막는 것이 `TCP_USER_TIMEOUT`과 읽기 타임아웃이에요.

### 4.4 TCP_USER_TIMEOUT은 재전송을 포기할 시간을 정해요

보낸 데이터가 확인되지 않은 채 이 시간(밀리초)이 지나면 연결을 끊고 `ETIMEDOUT`을 돌려줘요. 기본값 0은 "커널의 재전송 규칙을 따라요"예요. keepalive와 함께 쓰면 **몇 번 물었는지 대신 이 시간으로** 끊을 때를 정해요.

**깨지는 때**: 자바의 표준 API에는 이 옵션이 없어요. JDK 25의 `ExtendedSocketOptions`에는 keepalive의 세 옵션과 `TCP_QUICKACK` 등만 있어요. Netty의 epoll 전송이나 Nginx, Envoy 같은 프로그램에서 쓸 수 있어요. 자바의 블로킹 소켓에서는 읽기 타임아웃이 그 역할을 대신해요.

### 4.5 HTTP Keep-Alive는 이름만 비슷해요

| | TCP keepalive | HTTP Keep-Alive |
|---|---|---|
| 하는 일 | 상대가 살아 있는지 물어요 | 요청이 끝나도 연결을 닫지 않고 다시 써요([[12-09_HTTP_연결_관리\|12-09 HTTP 연결 관리]]) |
| 누가 하나 | 커널 | HTTP 서버와 클라이언트 |

## 5. 내부 구조

확인 패킷은 새 데이터가 아니에요. **이미 확인받은 번호**를 담은 길이 0의 패킷이에요. 6번까지 확인받아 다음 번호가 7이라면, 확인 패킷에는 6을 적어요.

상대의 TCP는 "이미 받은 번호인데?"라며 규칙대로 **ACK로 답해요**(`ack 7`). 그래서 상대가 keepalive를 몰라도 되고, 한쪽만 켜도 일해요.

| 상대 | 답 | 결과 |
|---|---|---|
| 살아 있음 | ACK | 시계를 처음부터 다시 |
| 재부팅해서 연결을 모름 | RST | 바로 끊음(`Connection reset`) |
| 꺼짐, 길이 끊김 | 없음 | 횟수를 채운 뒤 끊음(`Connection timed out`) |
| 커널은 살아 있고 **프로그램이 멈춤** | ACK | **살아 있다고 봐요** |

## 6. 내부 동작 원리

시작 5초, 간격 2초, 3번으로 정한 연결의 선을 뽑았어요. 시각은 실습에서 잰 값이에요.

![[네트워크_09-15_확인.svg]]

1. 선이 뽑혀도 양쪽 모두 몰라요. 상태는 ESTABLISHED예요.
2. 조용한 지 5초가 되자 첫 확인 패킷을 보내요. 답이 없어 2초마다 다시 물어요.
3. 세 번 모두 답이 없으면 커널이 RST를 한 번 보내고(닿지 않아요) 연결을 지워요.
4. `read`를 기다리던 스레드가 `Connection timed out`으로 깨어나요.

**값을 넣으면**: 5 + 2 × 3 = 11초예요. 잰 값 11.2초와 맞아요.

## 7. 시각화

상대가 사라졌을 때 **누가 언제 알아채는지**예요.

```mermaid
flowchart TB
    A["상대가 사라짐"] --> B{"확인 안 된<br/>보낸 데이터가 있나요?"}
    B -->|있어요| C["재전송이 포기할 때<br/>약 15분, 또는<br/>TCP_USER_TIMEOUT"]
    B -->|없어요| D{"keepalive를<br/>켰나요?"}
    D -->|켰어요| E["시작 + 간격 × 횟수"]
    D -->|껐어요| F{"읽기 타임아웃이<br/>있나요?"}
    F -->|있어요| G["그 시간이 지나면"]
    F -->|없어요| H["영원히 모름"]
```

## 8. 실제 데이터 예시

**`KeepAlive.java`로 잰 결과**예요. 왕복 50ms인 길에서 연결 약 2.5초 뒤에 선을 끊었어요.

| 설정 | 결과 |
|---|---|
| keepalive 켬(5초, 2초, 3번) | 11.2초 뒤 `SocketException: Connection timed out` |
| keepalive 끔, 읽기 제한 20초 | 20.0초 뒤 `SocketTimeoutException: Read timed out` |

끈 쪽은 읽기 제한이 없었다면 **영원히** 기다렸을 거예요. 확인 패킷은 하나도 없었어요.

**켜져 있는지는 `ss`로 봐요.** `timer:(keepalive,…)`가 있어야 켜진 거예요.

```text
$ ss -tno dst 10.99.0.80
ESTAB 0 0 10.99.0.10:60588 10.99.0.80:8080 timer:(keepalive,3.352ms,0)
```

끝의 0은 답을 못 받은 확인의 수예요. 시간에 붙은 `ms`는 이 버전의 `ss`가 초를 소수로 적을 때도 붙여서 헷갈려요. 여기서는 약 3.4초예요.

**`TCP_USER_TIMEOUT`을 5초로** 하고, 선을 뽑은 뒤 데이터를 보냈어요. 보낸 뒤 5초를 조금 넘겨 `Connection timed out`으로 포기했어요. 이 옵션이 없었다면 15분쯤 걸려요.

> [!quote]- 원본: 두 실험의 캡처
> keepalive의 확인 세 번과 포기예요.
>
> ```text
> 00.051607 a > b: Flags [.],  ack 1, length 0          연결됨
> 05.177835 a > b: Flags [.],  ack 1, length 0          확인
> 07.193830 a > b: Flags [.],  ack 1, length 0          확인
> 09.209882 a > b: Flags [.],  ack 1, length 0          확인
> 11.225892 a > b: Flags [R.], seq 1, ack 1, length 0   포기
> ```
>
> `TCP_USER_TIMEOUT` 5초의 전송과 재전송이에요.
>
> ```text
> 03.000001 a > b: Flags [P.], seq 1:4, length 3        전송
> 03.271652 a > b: Flags [P.], seq 1:4, length 3        재전송
> 03.559636 a > b: Flags [P.], seq 1:4, length 3        재전송
> 04.103621 a > b: Flags [P.], seq 1:4, length 3        재전송
> 05.191640 a > b: Flags [P.], seq 1:4, length 3        재전송
> 07.527587 a > b: Flags [P.], seq 1:4, length 3        재전송
> ```

## 9. 실제 코드 및 설정 예시

**자바의 소켓**: `setKeepAlive(true)`를 빼면 나머지가 소용없어요. 60초 조용하면 10초마다 세 번 물어 90초에 끊어요.

```java
import jdk.net.ExtendedSocketOptions;

socket.setKeepAlive(true);
socket.setOption(ExtendedSocketOptions.TCP_KEEPIDLE, 60);
socket.setOption(ExtendedSocketOptions.TCP_KEEPINTERVAL, 10);
socket.setOption(ExtendedSocketOptions.TCP_KEEPCOUNT, 3);
```

이 옵션은 운영체제가 지원할 때만 돼요. `socket.supportedOptions()`로 확인해요.

**Linux 전체의 기본값**: keepalive를 켠 소켓에만 적용돼요. 네트워크 네임스페이스마다 따로라서, 컨테이너는 `docker run --sysctl net.ipv4.tcp_keepalive_time=60`처럼 줘요.

```bash
sudo sysctl -w net.ipv4.tcp_keepalive_time=60 \
  net.ipv4.tcp_keepalive_intvl=10 net.ipv4.tcp_keepalive_probes=3
```

**JDBC 드라이버의 기본값**(확인한 문서)

| 설정 | 기본값 |
|---|---|
| PostgreSQL JDBC `tcpKeepAlive` | `false` |
| MySQL Connector/J `tcpKeepAlive` | `true` |
| 두 드라이버의 `socketTimeout` | 0(제한 없음) |

**Spring Boot와 HikariCP**: PostgreSQL을 쓸 때예요. 주소는 내 것으로 바꿔요. 쉬는 연결을 2분마다 확인하고, 25분이 지난 연결은 새것으로 바꿔요.

```yaml
spring:
  datasource:
    url: jdbc:postgresql://10.0.20.40/app?tcpKeepAlive=true&socketTimeout=30
    hikari:
      keepalive-time: 120000
      max-lifetime: 1500000
```

- 드라이버가 켜 줘도 **시작 시간은 운영체제의 7,200초**예요. 운영체제의 값도 함께 줄여야 효과가 있어요.
- HikariCP의 `keepalive-time`은 TCP keepalive가 아니에요. 쉬는 연결을 꺼내 **DB에 실제로 말을 걸어 보는** 애플리케이션 수준의 확인이에요.

**Nginx의 듣는 소켓**: 시작 60초, 간격 10초, 3번이에요.

```nginx
listen 443 ssl so_keepalive=60s:10s:3;
```

## 10. 장점과 단점

- **장점**: 프로그램을 고치지 않아도 돼요. 커널이 해서 부담이 작아요. 가운데 장비의 기록도 살려 둬요.
- **단점**: 프로그램이 멈춘 것은 못 찾아요. 프록시가 사이에 있으면 **프록시까지만** 확인해요. 짧게 잡으면 잠깐의 네트워크 장애에 멀쩡한 연결을 끊어요. 휴대폰에서는 배터리를 써요.

## 11. 관련 기술과 비교

| 기준 | TCP keepalive | `TCP_USER_TIMEOUT` | 읽기 타임아웃 | 애플리케이션 하트비트 |
|---|---|---|---|---|
| 누가 하나 | 커널 | 커널 | 커널과 라이브러리 | 내 프로그램 |
| 일하는 때 | 조용할 때 | 보낸 것이 확인 안 될 때 | 읽기를 기다릴 때 | 늘 |
| 멈춘 프로그램을 찾나 | 아니요 | 아니요 | 네 | 네 |
| 프록시 너머까지 확인 | 아니요 | 아니요 | 네 | 네 |
| 유휴 시계를 되돌리나 | TCP를 보는 장비만 | 아니요 | 아니요 | 데이터로 세는 것만(제품마다 달라요) |
| 예 | DB 연결 | 로드밸런서, 메시지 브로커 | HTTP 호출 | WebSocket ping, HTTP/2 PING, gRPC keepalive |

유휴 시계 칸을 조심해요. NAT나 L4 장비는 TCP 패킷만 보니 keepalive로 충분해요.

하지만 **ALB 같은 L7 로드밸런서는 데이터**가 오가야 유휴 시계를 되돌려요. TCP keepalive 패킷에는 데이터가 없어요.

AWS 문서도 Classic Load Balancer에서 TCP keepalive가 끊김을 막지 못한다고 적고, ALB에서는 HTTP/2 PING조차 시계를 되돌리지 않는다고 적어요. WebSocket이 60초마다 끊긴다면 WebSocket ping을 보내야 해요([[19-04_WebSocket_연결_유지와_종료|19-04 WebSocket 연결 유지와 종료]], [[27-11_ALB와_NLB의_Target_Group|27-11 ALB와 NLB의 Target Group]]).

## 12. 실제 서비스 적용 사례

- **DB 커넥션 풀**: 풀의 확인(HikariCP `keepalive-time`)과 드라이버의 `tcpKeepAlive`를 함께 켜요. 풀의 확인은 쉬는 연결을, 드라이버의 keepalive는 **긴 쿼리를 기다리는 연결**을 지켜요. 쿼리 중에는 풀이 끼어들 수 없으니까요.
- **HTTP 서버와 클라이언트의 짧은 요청**: keepalive보다 타임아웃과 유휴 시간의 순서가 먼저예요([[09-14_RST와_Broken_Pipe와_타임아웃|09-14 RST와 Broken Pipe와 타임아웃]]).
- **Kafka, Redis의 오래 사는 연결**: 자체 하트비트나 요청 타임아웃이 있어요. 구독만 하는 Redis 연결처럼 듣기만 하는 연결은 keepalive가 꼭 필요해요.
- 값을 고를 때: 가장 짧은 유휴 시간을 찾고, 시작 시간을 그 **절반 이하**로 해요. 유휴 시간이 350초면 120초쯤이에요.

## 13. 장애 상황과 해결 방법

### 13.1 새벽 배치가 오류도 없이 멈춰 있어요

**상황**: 매일 새벽의 정산 배치가 가끔 끝나지 않아요. 오류도 없이 스레드가 멈춰 있어요. DB에서는 쿼리가 12분 만에 끝났어요.

- **원인**: 쿼리가 도는 12분 동안 배치와 DB 사이에는 패킷이 없었어요. 가운데 방화벽이 유휴 10분이 지난 연결의 기록을 지웠어요. DB가 보낸 결과는 방화벽에서 버려졌고, 배치는 `read`에서 영원히 기다려요. `socketTimeout`은 0(제한 없음)이고 keepalive는 꺼져 있었어요.
- **임시 해결**: 배치를 다시 시작해요. 정산이 두 번 되지 않는지 먼저 확인해요.
- **근본 해결**: 드라이버의 keepalive를 켜고 시작 시간을 2분으로 줄여요. `socketTimeout`을 가장 긴 쿼리보다 넉넉히(예: 30분) 둬서, 무슨 일이 있어도 영원히 기다리지는 않게 해요.
- **재발 방지**: 배치마다 최대 실행 시간을 두고 넘으면 알림을 받아요. 네트워크를 바꿀 때 유휴 시간을 확인 항목에 넣어요.

**확인**: 스레드가 소켓 읽기에서 멈췄는지, 연결은 ESTAB인데 타이머가 없는지 봐요.

```bash
jcmd <pid> Thread.print | grep -A 8 'socketRead\|NioSocketImpl.*park'
ss -tno dst 10.0.20.40
```

DB 쪽에 그 연결이 없거나 재전송 중이면 가운데에서 끊긴 거예요.

## 14. 자주 하는 오해

| 오해 | 사실 |
|---|---|
| TCP는 상대가 죽으면 바로 안다 | 조용하면 몰라요. 보내 보거나 물어봐야 해요 |
| `sysctl`로 줄이면 모든 연결에 적용된다 | `SO_KEEPALIVE`를 켠 소켓에만 적용돼요 |
| 켜기만 하면 안전하다 | 기본 시작 시간이 2시간이에요 |
| keepalive가 답을 받으면 서비스가 정상이다 | 커널이 답한 거예요. 프로그램은 멈춰 있을 수 있어요 |
| keepalive를 60초로 하면 어떤 장애도 60초면 안다 | 보낸 데이터가 남아 있으면 재전송 규칙을 따라 훨씬 오래 걸려요 |
| HTTP Keep-Alive의 다른 이름이다 | HTTP Keep-Alive는 연결을 다시 쓰는 기능이에요 |

## 15. 실습

> [!example] 선이 뽑힌 연결을 얼마 만에 알아채는지 재기
> - **목적**: keepalive를 켠 것, 끈 것, `TCP_USER_TIMEOUT`을 준 것이 각각 언제 포기하는지 봐요.
> - **환경**: Docker, [[09-01_TCP가_해결하는_문제|09-01 TCP가 해결하는 문제]]의 실습망. `java-a`는 a와 네트워크를 함께 쓰는 자바 컨테이너예요
> - **파일**: `_examples/09-15/KeepAlive.java`

**준비**

```bash
cd _examples/09-01 && docker compose up -d && . ./lib.sh
sh link.sh reset "delay 25"
docker compose exec -d b socat TCP4-LISTEN:8080,fork,reuseaddr EXEC:cat
```

**켠 것**: 연결된 뒤 선을 뽑아요. 11.2초 뒤 `Connection timed out`이 나와요.

```bash
cap 16 'port 8080'; (sleep 3; sh link.sh "cut 1") &
docker compose exec java-a \
  java /ex/09-15/KeepAlive.java 10.99.0.80 8080 on
sleep 3; show; sh link.sh reset "delay 25"
```

**끈 것**: 읽기 제한 20초를 채우고서야 `Read timed out`이 나와요.

```bash
(sleep 3; sh link.sh "cut 1") &
docker compose exec java-a \
  java /ex/09-15/KeepAlive.java 10.99.0.80 8080 off 20
sh link.sh reset "delay 25"
```

**`TCP_USER_TIMEOUT` 5초**: 3초에 보냈으니 시작하고 8초에서 9초 사이에 `Connection timed out`이 나와요. 6은 TCP, 18은 이 옵션의 번호예요.

```bash
(sleep 1; sh link.sh "cut 1") &
$A sh -c 'date +%T; (sleep 3; echo hi; sleep 12) |
  socat - TCP4:10.99.0.80:8080,setsockopt-int=6:18:5000'
sh link.sh reset "delay 25"
```

**바꿔 보기**: `KeepAlive.java`의 세 숫자를 바꾸고, 몇 초에 끊길지 먼저 계산한 뒤 재 봐요.

**치우기**: `docker compose down`

**실패할 때 확인할 것**

- 켠 실험이 바로 `Connection refused`로 끝나면 b의 `socat`이 떠 있는지 `$B ss -lnt`로 봐요.
- 끊기지 않고 계속 기다리면 `link.sh`의 답에 "선 뽑힘"이 있는지 봐요. `"cut 1"`처럼 숫자 1까지 써야 해요.

## 16. 핵심 요약

- 조용한 TCP 연결은 상대가 사라져도 몰라요. keepalive가 대신 물어봐요.
- 알아채는 시간은 **시작 + 간격 × 횟수**예요. Linux 기본은 2시간 11분 15초예요.
- 소켓마다 켜야 하고, 숫자도 줄여야 해요.
- 보낸 데이터가 남아 있을 때는 일하지 않아요. `TCP_USER_TIMEOUT`이나 읽기 타임아웃이 필요해요.
- 프로그램이 멈춘 것과 프록시 너머는 하트비트로 확인해요.

- 실무에서 특히: 가장 짧은 유휴 시간을 찾아 그 절반 이하로 맞춰요.
- 면접에서 특히: HTTP Keep-Alive와의 차이, 기본값이 2시간인 것을 말해요.
- 장애 분석에서 특히: `ss -tno`에 `timer:(keepalive`가 있는지 봐요.

## 17. 이해도 검증

**객관식**

1. TCP keepalive가 찾을 수 **없는** 것은? (가) 상대의 전원이 나감 (나) 상대가 재부팅함 (다) 상대 프로그램이 교착 상태로 멈춤 (라) 케이블이 뽑힘

**단답형**

2. Linux에서 keepalive의 시작 시간 기본값은?
3. `ss`에서 keepalive가 켜졌는지 보는 옵션과 표시는?

**계산**

4. 시작 30초, 간격 10초, 횟수 5번이면 끊긴 것을 몇 초 만에 아나요?
5. 유휴 시간 350초의 NAT를 지나요. 시작 시간을 400초로 했어요. 어떻게 되나요?

**서술형**

6. 확인 패킷에 이미 지난 순서 번호를 쓰는 이유는 무엇인가요?

**동작 원리**

7. keepalive를 60초 안에 끊도록 했는데, 요청을 보낸 직후 서버가 꺼지자 15분을 기다렸어요. 왜인가요?

**장애 분석**

8. ALB 뒤의 WebSocket이 60초마다 끊겨요. 서버에서 TCP keepalive를 20초로 켰는데 그대로예요. 왜이고 어떻게 고치나요?

**설계**

9. 하루 한 번 40분짜리 쿼리를 도는 배치의 연결을 어떻게 설정할지 정해 보세요.

> [!success]- 정답과 해설
> - **keepalive가 못 찾는 것**: (다)예요. 커널이 대신 ACK하므로 살아 있다고 봐요.
> - **시작 시간의 기본값**: 7,200초(2시간)예요.
> - **`ss`로 보는 법**: `ss -tno`이고 `timer:(keepalive,…)`예요.
> - **30초, 10초, 5번**: 30 + 10 × 5 = 80초예요. 마지막 통신 뒤부터 세요.
> - **400초로 정한 시작 시간**: 350초에 NAT가 먼저 기록을 지워요. 400초의 확인 패킷은 기록이 없는 상태로 도착해 RST를 받거나 버려져요. 연결은 끊겨요. 350초보다 짧아야 해요.
> - **지난 순서 번호를 쓰는 이유**: 새 데이터로 보이지 않으면서 상대가 반드시 ACK하게 만들려고요. 받은 쪽 프로그램에는 아무것도 전달되지 않아요. 상대가 keepalive를 몰라도 돼요.
> - **15분을 기다린 이유**: 확인받지 못한 데이터가 있는 동안에는 keepalive가 쉬고 재전송 타이머가 일해요. 재전송은 `tcp_retries2`(기본 15)를 다 쓸 때까지 가요. `TCP_USER_TIMEOUT`이나 읽기 타임아웃을 둬야 해요.
> - **ALB 뒤의 WebSocket**: TCP keepalive는 서버와 ALB의 커널 사이에서 끝나고, ALB의 유휴 시계는 실제로 오간 데이터만 봐요. keepalive 패킷에는 데이터가 없어요. WebSocket ping을 30초마다 보내거나 ALB의 유휴 시간을 늘려요.
> - **40분짜리 쿼리**: TCP keepalive를 켜고 시작 120초, 간격 10초, 3번쯤으로 해서 가운데 장비의 기록을 살려요. `socketTimeout`은 1시간처럼 쿼리보다 길게 둬요. 배치 자체의 최대 실행 시간도 둬요. 가능하면 쿼리를 나눠요.

## 18. 예상 기술 면접 질문

**Q1. TCP keepalive와 HTTP Keep-Alive의 차이는 무엇인가요?**

- 답변: TCP keepalive는 커널이 유휴 연결에 확인 패킷을 보내 상대의 생존을 확인하는 전송 계층의 기능이고, HTTP Keep-Alive는 하나의 TCP 연결로 여러 요청을 처리하는 연결 재사용이에요.
- 꼬리 질문: HTTP Keep-Alive로 쉬는 연결의 상대가 죽으면요? (다음 요청을 보내야 알아요. 그래서 유휴 시간을 짧게 두거나 확인해요.)

**Q2. 상대 서버의 전원이 나가면 클라이언트는 언제 아나요?**

- 답변: 아무 데이터도 보내지 않으면 스스로는 몰라요. 데이터를 보낸 상태면 재전송이 한도에 이를 때까지, Linux 기본으로 15분 이상 걸릴 수 있어요. 그래서 keepalive, TCP_USER_TIMEOUT, 읽기 타임아웃을 둬요.
- 꼬리 질문: 프로세스만 죽었다면요? (커널이 FIN이나 RST를 보내서 바로 알아요.)

**Q3. keepalive를 켰는데도 유휴 연결이 끊긴다면 무엇을 확인하나요?**

- 답변: 시작 시간이 중간 장비의 유휴 시간보다 짧은지, 해당 소켓에 실제로 켜졌는지, L7 프록시라서 TCP 패킷으로는 유휴 시간이 갱신되지 않는지 확인해요.
- 꼬리 질문: 소켓에 켜졌는지는 어떻게 보나요? (`ss -tno`의 keepalive 타이머예요.)

**Q4. 애플리케이션 하트비트가 따로 필요한 이유는 무엇인가요?**

- 답변: TCP keepalive는 상대 커널까지만 확인해요. 프로세스가 멈췄거나 프록시 뒤의 서버가 죽은 것은 알 수 없으므로, 애플리케이션이 직접 응답하는 확인이 필요해요.
- 꼬리 질문: 예를 들면요? (WebSocket ping/pong, HTTP/2 PING, Kafka 컨슈머의 하트비트예요.)

## 19. 참고 자료

2026-12-23에 확인했어요.

- [RFC 9293: Transmission Control Protocol (TCP)](https://www.rfc-editor.org/rfc/rfc9293.txt): 3.8.4절 keepalive는 선택 기능이고 기본은 꺼짐, 간격은 2시간 이상
- [RFC 5482: TCP User Timeout Option](https://www.rfc-editor.org/rfc/rfc5482.txt): 사용자 타임아웃의 뜻
- [tcp(7)](https://man7.org/linux/man-pages/man7/tcp.7.html): `TCP_KEEPIDLE`, `TCP_KEEPINTVL`, `TCP_KEEPCNT`, `TCP_USER_TIMEOUT`
- [Linux 6.18 net/ipv4/tcp_timer.c](https://raw.githubusercontent.com/torvalds/linux/v6.18/net/ipv4/tcp_timer.c): 보낸 데이터가 남아 있으면 확인을 건너뛰는 것
- [jdk.net.ExtendedSocketOptions (Java SE 25)](https://docs.oracle.com/en/java/javase/25/docs/api/jdk.net/jdk/net/ExtendedSocketOptions.html): 자바에서 쓸 수 있는 옵션
- [PostgreSQL JDBC: Initializing the Driver](https://jdbc.postgresql.org/documentation/use/), [MySQL Connector/J: Networking](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-networking.html): `tcpKeepAlive`, `socketTimeout`의 기본값
- [HikariCP README](https://github.com/brettwooldridge/HikariCP): `keepaliveTime`(기본 120,000ms, 쉬는 연결만)
- [nginx ngx_http_core_module](https://nginx.org/en/docs/http/ngx_http_core_module.html): `so_keepalive`
- [Application Load Balancer 속성](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/edit-load-balancer-attributes.html), [Classic Load Balancer 유휴 시간](https://docs.aws.amazon.com/elasticloadbalancing/latest/classic/config-idle-timeout.html): 유휴 시간 60초, HTTP/2 PING과 TCP keepalive의 취급
- `_examples/09-15/KeepAlive.java`: 알아채는 시간(직접 실행)
