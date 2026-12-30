---
id: "09-14"
title: "RST와 Broken Pipe와 타임아웃"
part: "09 TCP 완전 정복"
status: 초안
verified: 2026-12-26
lab: "Docker 29.10, Linux 6.18, tcpdump, JDK 25"
tags: [network]
aliases: [RST, Connection reset, Connection refused, Broken pipe, Read timed out, ECONNRESET, EPIPE, SO_LINGER]
---

# 09-14. RST와 Broken Pipe와 타임아웃

**로그에 `Connection refused`, `Connection reset`, `Broken pipe`, `timed out`이 섞여 나와요. 무엇이 다르고, 다시 시도해도 될까요?**

> **한 문장 답**: **상대에게서 끊으라는 신호(RST)가 왔는지, 아무것도 안 왔는지**, 그리고 그것이 **연결할 때였는지 연결된 뒤였는지**로 갈려요. 연결할 때의 오류만 안심하고 다시 시도할 수 있어요.

![[네트워크_09-14_대표.svg]]

**기억할 세 줄**

1. RST는 "그런 연결은 없어"라는 강제 종료예요. **누군가 보낸 것**이지 네트워크 품질 문제가 아니에요.
2. `write`가 성공해도 상대가 받은 것이 아니에요. 오류는 **그다음 호출**에서 나와요.
3. 읽기 타임아웃은 `read` 한 번의 시간이에요. 정하지 않으면 **영원히** 기다려요.

## 0. 학습 정보

- **목표**
  - `Connection refused`, `Connection reset`, `Broken pipe`, `timed out`이 각각 무슨 일의 결과인지 구별해요.
  - 오류 문장만 보고 **누가 무엇을 보냈는지, 혹은 아무것도 오지 않았는지** 말해요.
  - 각 오류에서 다시 시도해도 되는지 판단해요.
- **선행 지식**: [[09-03_3-Way_Handshake|09-03 3-Way Handshake]], [[09-05_연결_종료와_Half_Close|09-05 연결 종료와 Half Close]], [[09-09_재전송과_RTO|09-09 재전송과 RTO]]
- **난이도**: 보통
- **관련 장**: [[09-15_TCP_Keepalive|09-15 TCP Keepalive]], [[18-09_타임아웃의_종류|18-09 타임아웃의 종류]], [[22-02_응답을_받지_못한_요청|22-02 응답을 받지 못한 요청]], [[30-05_장애_Connection_Refused|30-05 장애 Connection Refused]], [[30-08_장애_Connection_Reset|30-08 장애 Connection Reset]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| Connection Reset | 4 | 5 | 5 | 5 | 5 |
| Broken Pipe | 3 | 5 | 4 | 4 | 5 |
| TCP Timeout | 4 | 5 | 5 | 5 | 5 |

## 1. 한 문장 정의

- **RST(Reset)는** "이 연결은 없어. 지금 끝내"라는 **일방적인 강제 종료** 신호예요.
- **Connection reset은** 상대나 중간 장비가 보낸 RST를 받았을 때의 오류예요.
- **Broken pipe는** 이미 끊어진 것을 **내 커널이 알고 있는** 연결에 또 쓰려고 할 때의 오류예요.
- **timed out은** 정해 둔 시간 동안 **아무 답도 오지 않아서** 내가 포기한 거예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 전화 통화
> - 없는 번호에 걸면 "없는 번호입니다"가 바로 나와요. **Connection refused**예요.
> - 통화 중에 상대가 말없이 뚝 끊어요. **Connection reset**이에요.
> - 이미 끊긴 줄 알면서 수화기에 대고 계속 말해요. 전화기가 "끊겼어요"라고 알려 줘요. **Broken pipe**예요.
> - 전화는 연결돼 있는데 상대가 아무 말이 없어요. 30초를 기다리다 내가 끊어요. **Read timed out**이에요.

**비유와 다른 점**: 전화는 끊기면 바로 "뚜뚜" 소리가 나요. TCP는 상대가 **전원이 꺼진 채 사라지면** 아무 소리도 나지 않아요. 내가 말을 걸어 봐야 알아요([[09-15_TCP_Keepalive|09-15 TCP Keepalive]]).

## 3. 등장 배경

TCP는 정상으로 끝낼 때 FIN을 주고받아요([[09-05_연결_종료와_Half_Close|09-05 연결 종료와 Half Close]]). 하지만 정상으로 끝낼 수 없는 때가 있어요.

- 듣는 프로그램이 없는 포트에 SYN이 왔어요.
- 재부팅한 서버에 옛 연결의 데이터가 와요. 서버는 그 연결을 몰라요.
- 받을 프로그램이 사라졌는데 데이터가 남았어요. "잘 받았다"고 하면 거짓말이에요.

모두 **"너는 연결이 있다고 믿지만 나는 아니야"라는** 상황이에요. 그대로 두면 상대가 영원히 기다려요. 그래서 바로 알려 주는 RST가 필요해요.

## 4. 핵심 개념

### 4.1 RST는 "나는 그 연결을 몰라"일 때 나와요

| 상황 | 누가 보내나 | 받은 쪽에 보이는 것 |
|---|---|---|
| 듣는 프로그램이 없는 포트에 SYN | 서버의 커널 | `Connection refused` |
| 연결 기록이 없는데 데이터가 옴(재부팅 등) | 받은 쪽의 커널 | `Connection reset` |
| **읽지 않은 데이터가 있는데** 닫거나 프로세스가 죽음 | 닫은 쪽의 커널 | `Connection reset` |
| 다 닫은 뒤에 데이터가 더 옴 | 닫은 쪽의 커널 | `Connection reset`이나 `Broken pipe` |
| `SO_LINGER`를 0으로 하고 닫음 | 닫은 쪽의 커널 | `Connection reset` |
| 유휴 시간이 지난 연결을 다시 씀 | LB, NAT 장비, 방화벽(제품에 따라) | `Connection reset` |
| 정책으로 끊음 | 방화벽, IPS | `Connection reset`이나 `refused` |

RST에는 답이 없어요. ACK도, TIME_WAIT도 없이 양쪽의 연결이 바로 사라져요.

> [!note]- 더 깊이: 아무 RST나 믿지는 않아요
> RFC 5961은 순서 번호가 **지금 기다리는 번호와 정확히 같을 때만** 바로 끊게 해요. 창 안이지만 딱 맞지 않으면 확인용 ACK를 보내 진짜인지 물어요. 남의 연결을 끊으려고 RST를 지어내는 것을 어렵게 하려는 거예요.
>
> 닫힌 포트에 대한 RST는 `[R.]`, 곧 RST에 ACK가 함께 있어요. 순서 번호는 0이고 확인 번호가 `내 번호 + 1`이라서, 받은 쪽이 **내 SYN에 대한 답이 맞다**고 확인할 수 있어요.

### 4.2 오류는 한 박자 늦게 와요

![[네트워크_09-14_한박자.svg]]

첫 `write`는 **성공해요.** 커널의 버퍼에 넣는 것뿐이니까요. 그 데이터를 받은 상대가 RST를 보내고, 내 커널이 연결을 지운 뒤에야 오류가 나요. 그래서 "쓰기가 성공했으니 상대가 받았다"는 **틀린 말**이에요.

`reset`과 `broken pipe`는 같은 일의 앞뒤예요.

- 데이터를 기다리던 `read`가 RST를 만나면 `Connection reset`(ECONNRESET)이에요.
- 이미 끝난 연결에 `write`하면 `Broken pipe`(EPIPE)예요.

### 4.3 타임아웃은 네트워크가 아니라 내가 정해요

상대가 조용할 때 TCP가 "실패"라고 알려 주지는 않아요. 누군가 시계를 봐야 해요.

| 이름 | 무엇을 기다리다 포기하나 | 정하지 않으면(Linux, 자바의 블로킹 소켓) |
|---|---|---|
| 연결 타임아웃 | SYN+ACK | 커널이 포기할 때까지. 실습에서 약 133초 |
| 읽기 타임아웃 | 다음 데이터 조각 | **무한정** |
| 쓰기 | 송신 버퍼의 빈자리 | 제한 없음. 자바의 `write`에는 타임아웃 설정이 없어요 |
| 재전송 포기 | 보낸 데이터의 ACK | `tcp_retries2`. 대략 15분 이상 |

![[네트워크_09-14_조각.svg]]

**깨지는 때**: 읽기 타임아웃은 **응답 전체의 시간이 아니에요.** `read` 한 번이 기다리는 시간이에요. 5초로 두어도 4초마다 한 조각씩 오면 끝나지 않아요. 전체 시간을 제한하려면 따로 세야 해요([[18-09_타임아웃의_종류|18-09 타임아웃의 종류]]).

### 4.4 다시 시도해도 되는 것은 연결할 때의 오류예요

| 오류 | 요청이 서버에서 처리됐을까 | 다시 시도 |
|---|---|---|
| `Connection refused` | 아니요 | 안전해요(잠깐 쉬고) |
| 연결 타임아웃 | 요청을 보내기 전이니 아니요 | 안전해요 |
| `Connection reset` | **몰라요** | 멱등한 요청만 |
| `Broken pipe` | **몰라요** | 멱등한 요청만 |
| 읽기 타임아웃 | **몰라요.** 지금도 처리 중일 수 있어요 | 멱등한 요청만 |

멱등(idempotent)은 여러 번 해도 결과가 같은 것을 말해요. 결제처럼 그렇지 않은 요청은 멱등 키가 필요해요([[21-10_API_멱등성과_Idempotency_Key|21-10 API 멱등성과 Idempotency Key]], [[22-02_응답을_받지_못한_요청|22-02 응답을 받지 못한 요청]]).

## 5. 내부 구조

커널이 돌려주는 오류 번호와 자바의 예외예요.

| Linux errno | 뜻 | 자바의 예외와 문장 |
|---|---|---|
| ECONNREFUSED | SYN에 RST가 옴 | `ConnectException: Connection refused` |
| ETIMEDOUT | 커널이 재전송을 포기함 | `ConnectException` 또는 `SocketException: Connection timed out` |
| (커널 오류 아님) | 자바가 정한 연결 시간이 지남 | `SocketTimeoutException: Connect timed out` |
| (커널 오류 아님) | 자바가 정한 읽기 시간이 지남 | `SocketTimeoutException: Read timed out` |
| ECONNRESET | RST를 받음 | `SocketException: Connection reset` |
| EPIPE | 끝난 연결에 씀 | `SocketException: Broken pipe` |
| EHOSTUNREACH | 가는 길이 없음([[30-10_장애_No_Route_to_Host\|30-10 장애 No Route to Host]]) | `NoRouteToHostException: No route to host` |

`Connection timed out`과 `Connect timed out`은 **비슷하게 생겼지만 다른 일**이에요. `Connection`은 커널이 포기한 것(약 2분), `Connect`는 내 설정이 포기한 것(몇 초)이에요.

## 6. 내부 동작 원리

프로세스가 갑자기 죽으면(`kill -9`) 커널이 열린 소켓을 모두 닫아요. 이때 **읽지 않은 데이터가 남았는지**에 따라 상대가 보는 것이 달라요.

![[네트워크_09-14_강제종료.svg]]

- 데이터가 남아 있으면 "네가 보낸 것을 아무도 읽지 않았다"는 사실을 알려야 해서 RST예요.
- 비어 있으면 평소처럼 FIN이에요. HTTP 클라이언트는 응답을 다 받기 전에 `-1`을 만나면 "응답이 도중에 끝났다"는 자기만의 오류로 바꿔 던져요.

그래서 **서버를 강제로 죽이면 클라이언트마다 다른 오류**가 보여요. 요청이 아직 안 읽힌 쪽은 reset, 읽힌 쪽은 "예상치 못한 끝"이에요. 원인은 하나예요.

## 7. 시각화

```mermaid
flowchart TB
    A["오류가 났어요"] --> B{"무엇이 왔나요?"}
    B -->|"RST가 바로"| C{"언제였나요?"}
    B -->|"아무것도 안 옴"| D{"언제였나요?"}
    C -->|"연결할 때"| E["refused<br/>포트가 닫힘"]
    C -->|"연결된 뒤"| F["reset, broken pipe<br/>상대나 장비가 끊음"]
    D -->|"연결할 때"| G["connect timeout<br/>방화벽, 경로, 꽉 찬 줄"]
    D -->|"연결된 뒤"| H["read timeout<br/>느리거나 사라짐"]
```

## 8. 실제 데이터 예시

**refused와 timeout은 걸리는 시간부터 달라요.** 왕복 50ms인 실습망에서 쟀어요.

![[네트워크_09-14_시간.svg]]

닫힌 포트는 왕복 한 번 만에 RST가 와요. 없는 주소는 답이 없어서, 커널이 SYN을 열한 번 보내고 133초에 포기했어요([[09-03_3-Way_Handshake|09-03 3-Way Handshake]]).

```text
00.000000 a > b: Flags [S],  seq 1342432153
00.051070 b > a: Flags [R.], seq 0, ack 1342432154
```

**`Resets.java`가 만든 오류**예요. 모두 `127.0.0.1`에서 했어요.

| 만든 상황 | 자바에서 나온 것 |
|---|---|
| 아무도 듣지 않는 포트에 연결 | `ConnectException: Connection refused (connect failed)`, 1ms |
| 상대가 `SO_LINGER` 0으로 닫음 | `read`: `SocketException: Connection reset` |
| 상대가 정상적으로 닫은 뒤에 계속 씀 | 첫 `write` 정상, 다음 `write`는 `SocketException: Broken pipe` |
| 상대가 살아 있지만 답하지 않음 | `read`: `SocketTimeoutException: Read timed out`, 500ms |
| 내가 닫은 소켓을 씀 | `write`: `SocketException: Socket is closed` |
| 상대가 받은 데이터를 읽지 않고 닫음 | `read`가 **-1**(정상 종료로 보임) |

`(connect failed)`는 JDK 버전에 따라 붙지 않기도 해요. 로그를 찾을 때는 `Connection refused`까지만 써요.

> [!note]- 더 깊이: 읽지 않고 닫았는데 왜 reset이 아니라 -1인가요
> 읽지 않은 데이터가 있으니 reset일 것 같은데 `-1`이 나왔어요. 캡처를 보면 **FIN이 먼저 가고 RST가 뒤따랐어요.** 자바의 `close`가 소켓을 닫기 전에 보내는 방향을 먼저 끝내는 것으로 보여요(캡처로 짐작한 거예요). 클라이언트는 FIN을 먼저 봐서 "정상 종료"로 읽었어요. 같은 상황도 언어와 순서에 따라 다르게 보여요.

**읽지 않은 데이터가 있는 프로세스를 `kill -9`로 죽이면** FIN 없이 바로 RST였어요. 커널은 데이터를 받아 확인해 줬지만 프로그램은 읽지 않았어요.

```text
00.999919 a > b: Flags [P.], seq 1:4, ack 1, length 3
01.051205 b > a: Flags [.],  ack 4
02.812940 b > a: Flags [R.], seq 1, ack 4
```

## 9. 실제 코드 및 설정 예시

**자바에서 오류를 나누어 잡기**: 연결은 1초, `read` 한 번은 3초까지 기다려요. 주소와 시간은 내 값으로 바꿔요.

```java
var s = new Socket();
s.connect(new InetSocketAddress("10.0.20.40", 3306), 1_000);
s.setSoTimeout(3_000);
try {
    // 요청하고 읽기
} catch (ConnectException e) {
    // refused. 서버가 떠 있나, 포트가 맞나. 다시 시도해도 안전해요
} catch (SocketTimeoutException e) {
    // 연결 단계인지 읽기 단계인지 문장을 함께 기록해요
} catch (SocketException e) {
    // reset, broken pipe. 멱등할 때만 다시 시도해요
}
```

`ConnectException`은 `SocketException`의 하위 클래스라서 **먼저** 잡아야 해요.

**누가 RST를 보냈는지 잡기**: 8080과 `eth0`은 내 값으로 바꿔요.

```bash
sudo tcpdump -ni eth0 'tcp[tcpflags] & tcp-rst != 0 and port 8080'
```

누가 보냈는지 모를 때는 **TTL**을 봐요(`tcpdump -v`). 서버의 평소 패킷은 TTL이 52인데 RST만 63이면, 중간 장비가 서버인 척 보낸 거예요([[05-08_TTL과_ICMP|05-08 TTL과 ICMP]]).

**RST의 횟수 보기**

```bash
nstat -az TcpOutRsts TcpEstabResets TcpExtTCPAbortOnData \
  TcpExtTCPAbortOnClose TcpExtTCPAbortOnTimeout
```

- `TcpExtTCPAbortOnClose`: 읽지 않은 데이터가 있는데 닫아서 RST를 보낸 수
- `TcpExtTCPAbortOnTimeout`: 재전송이나 확인을 포기하고 끊은 수

## 10. 장점과 단점

| 끊는 방법 | 장점 | 단점 |
|---|---|---|
| FIN | 남은 데이터를 다 전해요 | 절차가 길고 TIME_WAIT가 남아요 |
| RST(`SO_LINGER` 0) | 바로 끝나고 자원이 남지 않아요 | **보내던 데이터를 버려요.** 상대는 오류로 느껴요 |

TIME_WAIT를 없애려고 `SO_LINGER` 0을 쓰는 것은 위험해요. 응답의 끝부분이 사라질 수 있어요. 망가진 연결이나 응답하지 않는 상대를 정리할 때만 써요. Nginx의 `reset_timedout_connection`이 그런 용도예요(기본은 꺼짐).

## 11. 관련 기술과 비교

| 기준 | refused | reset | broken pipe | connect timeout | read timeout |
|---|---|---|---|---|---|
| 단계 | 연결 | 연결 뒤 | 연결 뒤 | 연결 | 연결 뒤 |
| 받은 것 | RST | RST | RST(이미 받음) | 없음 | 없음 |
| 걸린 시간 | 왕복 한 번 | 바로 | 0ms | 설정값 | 설정값 |
| 먼저 의심할 곳 | 서버가 꺼짐, 포트 | 유휴 시간, 재시작 | 상대가 먼저 떠남 | 방화벽, 경로 | 느린 처리 |

## 12. 실제 서비스 적용 사례

- **서버 로그의 `Broken pipe`는** 대부분 클라이언트가 먼저 떠난 거예요. 사용자가 새로고침을 했거나, 앞의 LB가 타임아웃으로 끊었어요. Tomcat에서는 `ClientAbortException`으로 보여요. 한두 건이면 정상이지만 **같은 시간(예: 60초)에 몰리면** 앞단의 타임아웃보다 처리가 느린 거예요.
- **커넥션 풀에서 꺼낸 첫 요청의 `Connection reset`은** 상대가 유휴 연결을 먼저 닫은 거예요. 클라이언트의 유휴 시간을 서버보다 **짧게** 해요([[18-08_HTTP_커넥션_풀|18-08 HTTP 커넥션 풀]]).
- **배포 중의 reset**은 요청을 처리하던 프로세스를 바로 죽여서예요. 우아한 종료를 켜요([[18-11_Graceful_Shutdown|18-11 Graceful Shutdown]]).
- 타임아웃은 연결과 읽기를 **따로** 정해요. 같은 데이터센터라면 연결은 1초 안팎이면 충분하고, 읽기는 그 API의 느린 응답(p99)을 보고 정해요.

## 13. 장애 상황과 해결 방법

### 13.1 트래픽이 적은 새벽에만 Connection reset이 나요

**상황**: 결제 서버를 부르는 API에서 하루 수십 건 `Connection reset`이 나요. 새벽에 몰려요.

- **원인**: HTTP 클라이언트의 풀은 유휴 연결을 5분 동안 두는데, 결제 서버 앞의 LB는 60초가 지나면 연결을 지워요. 요청이 뜸한 새벽에는 60초 넘게 쉰 연결이 많아요. 그 연결로 요청을 보내면 LB가 RST로 답해요.
- **임시 해결**: 풀의 유휴 시간을 30초로 줄여요.
- **근본 해결**: 유휴 시간을 "클라이언트 < LB < 서버" 순서로 맞춰요. 풀이 연결을 주기 전에 살아 있는지 보게 해요. 결제 요청에는 멱등 키를 넣어 다시 시도할 수 있게 해요.
- **재발 방지**: 연동하는 곳마다 유휴 시간을 표로 적어 둬요. 오류를 refused, reset, connect timeout, read timeout으로 **나누어** 세요. 하나로 합쳐 "네트워크 오류"라고 세면 원인을 못 찾아요.

**확인**

- 오류가 난 요청과 **그 연결의 직전 사용 시각**의 차이를 봐요. 60초가 넘는 것만 실패해요.
- 캡처에서 순서를 봐요. 긴 침묵, 내 데이터, 왕복 한 번 뒤의 RST예요.
- RST가 오기 전에 FIN이 왔는지 봐요. FIN이 와 있었다면 닫힌 연결을 풀이 모르고 준 거예요.

## 14. 자주 하는 오해

| 오해 | 사실 |
|---|---|
| `write`가 성공했으니 상대가 받았다 | 내 커널의 버퍼에 들어간 거예요 |
| `Connection reset`은 네트워크 품질 문제다 | 누군가 RST를 **보낸** 거예요. 유실이면 재전송이나 타임아웃이 돼요 |
| `Broken pipe`는 서버의 버그다 | 대개 상대가 먼저 떠난 결과예요 |
| 읽기 타임아웃 10초면 요청은 10초 안에 끝난다 | `read` 한 번의 시간이에요. 전체는 더 길 수 있어요 |
| 타임아웃이 났으니 서버는 처리하지 않았다 | 처리하고 있거나 끝냈을 수 있어요 |
| `Connection timed out`과 `Connect timed out`은 같다 | `Connection`은 커널이, `Connect`는 내 설정이 포기한 거예요 |

## 15. 실습

> [!example] 오류를 직접 만들고 패킷과 짝짓기
> - **목적**: 자바의 예외 문장과 실제로 오간 패킷을 이어 봐요.
> - **환경**: JDK 25, Docker, [[09-01_TCP가_해결하는_문제|09-01 TCP가 해결하는 문제]]의 실습망
> - **파일**: `_examples/09-14/Resets.java`

**내 컴퓨터 안에서 여섯 가지 상황 만들기**

```bash
java _examples/09-14/Resets.java
```

**닫힌 포트**: `Connection refused`가 0.05초 만에 나와요. 왕복 한 번이에요.

```bash
cd _examples/09-01 && docker compose up -d && . ./lib.sh
sh link.sh reset "delay 25"
cap 3 'port 8099'
$A bash -c 'time nc -v -w 5 10.99.0.80 8099'; sleep 3; show
```

**읽지 않은 데이터를 남긴 채 강제로 죽이기**: 내가 띄운 `nc`를 잠깐 멈춰 데이터를 못 읽게 한 뒤 죽여요. Recv-Q에 3바이트가 남아 있고, FIN 없이 RST가 가요.

```bash
docker compose exec -d b \
  sh -c 'nc -l 8081 > /dev/null & echo $! > /tmp/p; wait'; sleep 0.5
cap 7 'port 8081'
docker compose exec -d a \
  sh -c '(sleep 1; echo hi; sleep 5) | nc 10.99.0.80 8081'
sleep 0.5; $B sh -c 'kill -STOP $(cat /tmp/p)'; sleep 2
$B sh -c 'ss -tan "sport = :8081"; kill -9 $(cat /tmp/p)'
sleep 5; show; $B nstat -az TcpExtTCPAbortOnClose
```

**바꿔 보기**: `kill -STOP`을 빼고 다시 하면 데이터를 다 읽은 뒤라서 RST가 아니라 FIN이 보여요.

**치우기**: `docker compose down`

**실패할 때 확인할 것**

- `nc`에서 `Connection refused`가 아니라 시간 초과가 나오면 `link` 컨테이너가 떠 있는지, `sh link.sh reset`을 했는지 봐요.
- 강제로 죽였는데 RST가 아니라 FIN이 보이면 읽지 않은 데이터가 없었던 거예요. `ss`의 Recv-Q가 0인지 봐요.

## 16. 핵심 요약

- RST는 "그런 연결은 없다"는 강제 종료예요. **무언가 왔다**는 뜻이에요. 타임아웃은 **아무것도 오지 않았다**는 뜻이에요.
- reset은 RST를 처음 안 호출, broken pipe는 그다음의 쓰기예요.
- 쓰기의 성공은 전달의 증거가 아니에요.
- refused와 연결 타임아웃은 다시 시도해도 안전하고, 나머지는 멱등할 때만이에요.

- 실무에서 특히: 유휴 시간을 "클라이언트 < LB < 서버"로 맞춰요.
- 면접에서 특히: 네 오류를 "무엇이 왔나, 언제였나"로 나눠 설명해요.
- 장애 분석에서 특히: RST를 **누가** 보냈는지 캡처와 TTL로 확인해요.

## 17. 이해도 검증

**객관식**

1. 서버 컴퓨터는 켜져 있지만 애플리케이션이 꺼져 있을 때 클라이언트가 보는 오류는? (가) Read timed out (나) Connection refused (다) Broken pipe (라) No route to host
2. 요청이 서버에서 처리되지 않았다고 확신할 수 있는 것은? (가) Connection reset (나) Read timed out (다) Connection refused (라) Broken pipe

**단답형**

3. 자바에서 읽기 타임아웃을 정하는 메서드는?
4. 읽지 않은 데이터가 있는 소켓을 Linux에서 닫으면 상대에게 무엇이 가나요?

**계산**

5. 읽기 타임아웃이 5초예요. 서버가 4초마다 한 조각씩 10조각을 보내요. 타임아웃이 나나요? 전체는 몇 초인가요?

**서술형**

6. 서버가 닫은 연결에 두 번 쓸 때, 처음은 성공하고 다음에 `Broken pipe`가 나는 이유를 설명해 보세요.

**동작 원리**

7. 닫힌 포트의 RST에 ACK 번호가 들어 있는 이유는 무엇일까요?

**장애 분석**

8. 서버 로그에 `Broken pipe`가 요청 시작 뒤 정확히 60초마다 나와요. 무엇을 의심하나요?

**설계**

9. 주문 API를 부르는 클라이언트의 재시도 규칙을 오류별로 정해 보세요.

> [!success]- 정답과 해설
> - **애플리케이션만 꺼진 서버**: (나)예요. 커널이 살아 있어 RST로 답해요. 컴퓨터가 꺼졌다면 아무 답도 없어서 연결 타임아웃이에요.
> - **처리되지 않았다고 확신할 수 있는 것**: (다)예요. 연결이 만들어지지 않아 요청을 보낸 적이 없어요. 나머지는 처리됐을 수도 있어요.
> - **읽기 타임아웃 메서드**: `Socket.setSoTimeout(밀리초)`이에요.
> - **읽지 않은 데이터가 있는 소켓**: RST예요. (자바처럼 `close` 전에 FIN을 먼저 보내면 FIN 뒤에 RST가 가요.)
> - **4초마다 오는 조각**: 나지 않아요. 조각 사이가 4초라 5초를 넘지 않아요. 전체는 4 × 10 = 40초예요. 읽기 타임아웃이 전체 시간을 막아 주지 않는다는 예예요.
> - **닫힌 연결에 두 번 쓰기**: 첫 `write`는 송신 버퍼에 들어가 성공해요. 그 데이터를 받은 서버가 RST를 보내고, 내 커널이 연결을 지워요. 다음 `write`는 이미 끝난 연결이라 바로 EPIPE가 돼요.
> - **RST의 ACK 번호**: 내 SYN에 대한 진짜 답인지 확인하게 하려고요. 연결 중인 쪽은 확인 번호가 자기 번호 + 1인 RST만 받아들여요. 엉뚱한 RST로 연결이 막히는 것을 줄여요.
> - **60초마다 나는 Broken pipe**: 앞단(LB, 프록시, 클라이언트)의 60초 타임아웃이에요. 앞단이 포기하고 끊은 뒤에 서버가 응답을 쓰려다 실패한 거예요. 60초 넘게 걸리는 요청을 찾아 빠르게 하거나 비동기로 바꿔요.
> - **주문 API의 재시도 규칙**: refused와 연결 타임아웃은 짧게 쉬고 몇 번 다시 시도해요. reset, broken pipe, 읽기 타임아웃은 조회라면 다시 시도하고, 주문은 **멱등 키**가 있을 때만 같은 키로 다시 시도해요. 없으면 주문 상태를 먼저 조회해요. 모두 횟수의 한도와 백오프를 둬요.

## 18. 예상 기술 면접 질문

**Q1. Connection refused와 Connection timed out의 차이는 무엇인가요?**

- 답변: refused는 SYN에 대해 RST를 받은 것으로, 호스트는 살아 있고 그 포트에서 듣는 프로세스가 없다는 뜻이에요. timed out은 SYN에 아무 응답이 없는 것으로, 방화벽의 차단이나 경로 문제, 호스트 다운, Accept Queue 넘침을 의심해요.
- 꼬리 질문: 방화벽이 막았는데 refused가 나올 수도 있나요? (네. 버리지 않고 RST로 거절하게 설정하면 그래요.)

**Q2. Connection reset과 Broken pipe는 어떻게 다른가요?**

- 답변: 둘 다 연결이 비정상적으로 끝난 것이에요. reset은 RST를 받은 사실을 읽기나 쓰기에서 알게 된 것이고, broken pipe는 이미 끝난 것으로 커널이 알고 있는 연결에 쓴 것이에요. 상대가 닫은 뒤 첫 쓰기는 성공하고 그다음 쓰기에서 broken pipe가 나요.
- 꼬리 질문: 서버 로그의 broken pipe는 누구 탓인가요? (대개 클라이언트나 LB가 먼저 끊은 거예요. 왜 먼저 끊었는지, 처리 시간을 봐요.)

**Q3. 읽기 타임아웃이 났을 때 재시도해도 되나요?**

- 답변: 서버가 처리했는지 알 수 없으므로 멱등한 요청만 재시도해요. 멱등하지 않은 요청은 멱등 키를 쓰거나 상태를 조회한 뒤 결정해요.
- 꼬리 질문: 연결 타임아웃은요? (요청을 보내기 전이라 다시 시도해도 돼요.)

**Q4. 가끔 발생하는 Connection reset의 흔한 원인은 무엇인가요?**

- 답변: 커넥션 풀이 상대나 중간 장비가 이미 닫은 유휴 연결을 재사용하는 경우예요. 클라이언트의 유휴 타임아웃을 상대보다 짧게 설정해 해결해요.
- 꼬리 질문: 어떻게 증명하나요? (실패한 요청의 직전 유휴 시간을 재고, 캡처에서 긴 침묵 뒤의 RST를 확인해요.)

## 19. 참고 자료

2026-12-23에 확인했어요.

- [RFC 9293: Transmission Control Protocol (TCP)](https://www.rfc-editor.org/rfc/rfc9293.txt): 3.5.2절 RST를 만드는 규칙
- [RFC 5961: Improving TCP's Robustness to Blind In-Window Attacks](https://www.rfc-editor.org/rfc/rfc5961.txt): 3.2절 RST를 받을 때의 순서 번호 검사
- [Linux 6.18 net/ipv4/tcp.c](https://raw.githubusercontent.com/torvalds/linux/v6.18/net/ipv4/tcp.c): 읽지 않은 데이터가 있거나 `SO_LINGER`가 0일 때의 `close`
- [nginx ngx_http_core_module](https://nginx.org/en/docs/http/ngx_http_core_module.html): `reset_timedout_connection`
- `_examples/09-14/Resets.java`: 상황별 예외(직접 실행)
