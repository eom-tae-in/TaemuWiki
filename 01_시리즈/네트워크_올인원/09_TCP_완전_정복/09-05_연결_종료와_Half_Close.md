---
id: "09-05"
title: "연결 종료와 Half Close"
part: "09 TCP 완전 정복"
status: 초안
verified: 2026-12-26
lab: "Docker 29.10, Linux 6.18, tcpdump"
tags: [network]
aliases: [4-way handshake, 연결 종료, FIN, half close, 반만 닫기, half open, 반쯤 열린 연결]
---

# 09-05. 연결 종료와 Half Close

**연결할 때는 세 번이면 됐는데, 끝낼 때는 왜 네 번까지 주고받을까요?**

> **한 문장 답**: 한쪽이 "다 보냈어요"라고 해도 **상대는 아직 보낼 것이 남았을 수 있어서**, 두 방향을 따로따로 끝내요.

![[네트워크_09-05_대표.svg]]

**기억할 세 줄**

1. 상대도 보낼 것이 없으면 답과 끝인사가 합쳐져 **세 번**으로 보여요. 정상이에요.
2. 자바의 `read`가 **-1을 돌려주면** 오류가 아니라 "상대가 다 보냈어요"예요.
3. 프로그램이 죽으면 커널이 대신 끊어 줘요. **컴퓨터가 꺼지면 아무도 알려 주지 않아요.**

## 0. 학습 정보

- **목표**
  - 연결을 끝내는 데 왜 방향마다 FIN이 필요한지 설명해요.
  - 실제 캡처에서 패킷이 4개가 아니라 3개인 이유를 말해요.
  - Half Close(반만 닫기)와 Half Open(반쯤 열림)을 구별하고, 각각의 증상을 말해요.
- **선행 지식**: [[09-03_3-Way_Handshake|09-03 3-Way Handshake]], [[09-04_데이터_전송과_순서_번호|09-04 데이터 전송과 순서 번호]]
- **난이도**: 보통
- **관련 장**: [[09-06_TCP_상태_기계|09-06 TCP 상태 기계]], [[09-07_TIME_WAIT와_CLOSE_WAIT|09-07 TIME_WAIT와 CLOSE_WAIT]], [[09-14_RST와_Broken_Pipe와_타임아웃|09-14 RST와 Broken Pipe와 타임아웃]], [[09-15_TCP_Keepalive|09-15 TCP Keepalive]], [[18-11_Graceful_Shutdown|18-11 Graceful Shutdown]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 4-Way Handshake | 5 | 4 | 3 | 5 | 4 |
| Half Close | 4 | 3 | 2 | 3 | 3 |
| Half Open | 4 | 4 | 4 | 3 | 5 |

## 1. 한 문장 정의

- **4-Way Handshake(네 번의 악수)는** 두 방향의 흐름을 **각각** FIN과 ACK로 끝내는 정상 종료 과정이에요.
- **Half Close(반만 닫기)는** 내 쪽은 다 보냈다고 알리고 **받기는 계속하는** 상태예요.
- **Half Open(반쯤 열림)은** 한쪽만 연결이 있다고 믿는 **비정상** 상태예요.

이름이 비슷하지만 하나는 기능이고 하나는 사고예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 전화를 끊는 예의
> - 가: "저는 할 말 다 했어요." (**FIN**)
> - 나: "네, 들었어요." (**ACK**) "저는 아직 하나 남았어요. 내일 3시예요."
> - 나: "이제 저도 끝이에요." (**FIN**)
> - 가: "네, 들었어요." (**ACK**)
>
> 가가 할 말을 마친 뒤부터 나도 끝낼 때까지가 **Half Close**예요. 가는 말하지 않지만 듣고 있어요.
> 갑자기 나의 전화기가 꺼졌는데 가는 아직 통화 중이라고 믿는 상황이 **Half Open**이에요.

**비유와 다른 점**: 전화는 끊기면 신호음이 들려요. TCP는 상대 컴퓨터의 전원이 꺼지면 **아무 소리도 나지 않아요.** 무언가를 보내 봐야 알아요.

## 3. 등장 배경

TCP는 양쪽이 동시에 보낼 수 있어서 방향이 둘이에요. 큰 파일을 올리는 쪽은 "파일의 끝"을 알려야 하고, 받는 쪽은 그것을 다 받은 뒤에 "저장했어요"라고 답해야 해요. 둘을 한꺼번에 끊으면 답을 받을 수 없어요.

또 "다 보냈다"는 말도 **데이터처럼 확실하게** 전달돼야 해요. FIN이 사라지면 상대는 영원히 더 기다려요. 그래서 FIN도 순서 번호를 하나 써요. 사라지면 재전송되고, 앞의 데이터가 다 도착한 뒤에만 "끝"으로 처리돼요.

## 4. 핵심 개념

### 4.1 먼저 끝낸 쪽과 나중에 끝낸 쪽이 할 일이 달라요

먼저 끝내는 쪽을 **능동 종료(active close)**, 나중에 끝내는 쪽을 **수동 종료(passive close)라고** 해요.

| 오가는 것 | 뜻 | 능동 쪽의 상태 | 수동 쪽의 상태 |
|---|---|---|---|
| 능동 쪽의 FIN | 저는 다 보냈어요 | FIN_WAIT_1 | CLOSE_WAIT |
| 수동 쪽의 ACK | 알았어요 | FIN_WAIT_2 | CLOSE_WAIT |
| 수동 쪽의 FIN | 저도 다 보냈어요 | TIME_WAIT | LAST_ACK |
| 능동 쪽의 ACK | 알았어요 | TIME_WAIT | CLOSED |

**깨지는 때**: "클라이언트가 먼저 끝낸다"고 믿으면 틀려요. **먼저 `close`를 부른 쪽**이 능동 쪽이에요. HTTP 서버가 keep-alive 시간이 지나 연결을 닫으면 TIME_WAIT도 서버에 남아요.

### 4.2 보낼 것이 없으면 세 번으로 줄어요

![[네트워크_09-05_합침.svg]]

수동 쪽의 ACK와 FIN은 방향이 같아요. 수동 쪽도 바로 닫으면 커널이 둘을 **한 패킷에** 담아요. 그래서 짧은 연결을 캡처하면 대부분 3개예요.

### 4.3 Half Close는 보내기만 끝내는 기능이에요

| 부른 것 | 나가는 것 | 그 뒤 받기 |
|---|---|---|
| `shutdownOutput()` | FIN | **계속 받을 수 있어요** |
| `close()` | FIN(또는 RST) | 못 받아요. 데이터가 오면 RST로 답해요 |

자바에서는 `socket.shutdownOutput()`, 다른 언어에서는 `shutdown(fd, SHUT_WR)`예요. "입력의 끝"을 알려야 처리를 시작하는 프로토콜, 그리고 프록시가 한쪽의 종료를 그대로 옮길 때 써요.

**깨지는 때**: HTTP/1.1은 길이로 끝을 알 수 있어서 필요 없어요. 오히려 요청을 보낸 뒤 반만 닫으면 **중간의 프록시나 서버가 "클라이언트가 떠났다"고 보고** 처리를 멈추기도 해요.

### 4.4 Half Open은 한쪽만 연결됐다고 믿는 사고예요

![[네트워크_09-05_반열림.svg]]

이런 때 생겨요.

- 상대 컴퓨터의 전원이 갑자기 꺼지거나 커널이 멈췄어요.
- 중간의 선이 끊긴 동안 한쪽이 포기했어요.
- NAT나 방화벽이 오래 조용한 연결의 기록을 지웠어요([[07-03_연결_추적|07-03 연결 추적]]).

프로세스만 죽은 것은 Half Open이 **아니에요.** 프로세스가 죽으면 커널이 소켓을 대신 닫아 FIN이나 RST를 보내 줘요. 알아채는 방법은 셋이에요.

- 데이터를 보내 봐요. 상대가 재부팅했다면 RST가 바로 와요. 여전히 꺼져 있다면 재전송이 끝날 때까지 몰라요.
- TCP keepalive를 켜요([[09-15_TCP_Keepalive|09-15 TCP Keepalive]]).
- 애플리케이션이 주기적으로 말을 걸어요(하트비트).

> [!note]- 더 깊이: 예외적으로 끝나는 네 가지
> | 상황 | 모습 |
> |---|---|
> | 양쪽이 동시에 FIN | 둘 다 FIN_WAIT_1, CLOSING을 거쳐 TIME_WAIT가 돼요 |
> | 읽지 않은 데이터가 있는데 `close` | FIN 대신 RST가 나가요([[09-14_RST와_Broken_Pipe와_타임아웃\|09-14 RST와 Broken Pipe와 타임아웃]]) |
> | `SO_LINGER` 0으로 `close` | RST가 나가요. 남은 데이터를 버려요 |
> | 상대가 FIN을 안 보냄 | FIN_WAIT_2에서 기다려요. Linux는 주인 없는 소켓이면 60초 뒤 정리해요 |

## 5. 내부 구조

![[네트워크_09-05_뒷정리.svg]]

`close()`를 부르면 프로그램은 바로 돌아오지만, 커널에는 소켓이 남아 할 일을 마저 해요. 주인 없는 소켓이라 **고아 소켓(orphan)이라고** 해요.

**깨지는 때**: `close()`가 성공했다고 데이터가 전달된 것은 아니에요. 전달을 확인하려면 `shutdownOutput()`으로 끝을 알리고, 상대의 응답이나 FIN(`read`가 -1)을 받은 뒤 `close()`해요.

## 6. 내부 동작 원리

### 6.1 Half Close로 파일을 올리고 결과를 받아요

![[네트워크_09-05_업로드.svg]]

1. 클라이언트가 데이터를 다 쓰고 `shutdownOutput()`을 불러요. 커널이 남은 데이터 뒤에 FIN을 붙여 보내요.
2. 서버의 `read`가 데이터를 다 돌려준 뒤 **-1을** 돌려줘요. "더 올 것이 없다"는 뜻이에요. 서버는 CLOSE_WAIT가 돼요.
3. 서버가 저장하고 결과를 `write`해요. 이 방향은 아직 열려 있어요.
4. 서버가 `close()`해요. FIN이 나가고 LAST_ACK가 돼요.
5. 클라이언트의 `read`가 결과를 받고, 이어서 -1을 받아요. ACK를 보내고 TIME_WAIT가 돼요.

**깨지는 때**: -1을 받고도 `close`를 잊으면 CLOSE_WAIT가 쌓여요([[09-07_TIME_WAIT와_CLOSE_WAIT|09-07 TIME_WAIT와 CLOSE_WAIT]]).

## 7. 시각화

```mermaid
sequenceDiagram
    participant A as 먼저 끝내는 쪽
    participant B as 나중에 끝내는 쪽
    Note over A,B: ESTABLISHED
    A->>B: FIN, seq=u
    Note over A: FIN_WAIT_1
    B->>A: ACK, ack=u+1
    Note over B: CLOSE_WAIT (read가 -1)
    Note over A: FIN_WAIT_2
    B->>A: 남은 데이터 (Half Close 구간)
    B->>A: FIN, seq=v
    Note over B: LAST_ACK
    A->>B: ACK, ack=v+1
    Note over A: TIME_WAIT (60초)
    Note over B: CLOSED
```

## 8. 실제 데이터 예시

**합쳐져 3개로 끝난 종료**(왕복 100ms). FIN이 번호 하나를 써서 확인 번호가 16이에요.

```text
00.801696 a > b: Flags [F.], seq 15, ack 15
00.903712 b > a: Flags [F.], seq 15, ack 16      ACK와 FIN이 한 패킷
00.903761 a > b: Flags [.],  ack 16
```

**Half Close**(왕복 100ms). a가 끝낸 뒤에도 b의 답 `7`(받은 바이트 수)이 1.2초에 도착했어요.

```text
00.101758 a > b: Flags [P.], seq 1:8, length 7   올릴 데이터
00.101779 a > b: Flags [F.], seq 8, ack 1        저는 끝
00.203111 b > a: Flags [.],  ack 8
00.244809 b > a: Flags [.],  ack 9               FIN을 확인
01.209573 b > a: Flags [P.], seq 1:3, length 2   저장했어요
01.209703 b > a: Flags [F.], seq 3, ack 9        저도 끝
01.209731 a > b: Flags [.],  ack 4
```

데이터의 ACK(0.2031)와 FIN의 ACK(0.2448)가 약 42ms 떨어져 있어요. ACK를 모아 보내려고 미룬 거예요([[09-12_Nagle과_Delayed_ACK|09-12 Nagle과 Delayed ACK]]).

**Half Open**: 연결한 뒤 b를 강제로 끄고 다시 켰어요. a의 `ss`에는 ESTAB이 있고 b에는 없어요. a가 데이터를 보낸 뒤 왕복 한 번(102ms) 만에 RST를 받고서야 알았어요.

```text
00.000000 a > b: Flags [P.], length 6
00.102203 b > a: Flags [R],  length 0
```

## 9. 실제 코드 및 설정 예시

**보낼 것은 끝났지만 응답은 받을 때**예요. 상대의 FIN까지 읽으면 `readAllBytes()`가 돌아와요.

```java
try (var s = new Socket("files.internal", 9000)) {
    Files.copy(path, s.getOutputStream());
    s.shutdownOutput();                              // 여기서 FIN이 나가요
    String result = new String(s.getInputStream().readAllBytes(), UTF_8);
}
```

자바에서 `s.getOutputStream().close()`를 부르면 **소켓 전체가 닫혀요.** 반만 닫으려면 꼭 `shutdownOutput()`이에요.

**끝나는 중인 연결**을 상태별로 봐요.

```bash
ss -tan state fin-wait-1    # FIN을 보냈지만 확인을 못 받음
ss -tan state fin-wait-2    # 상대의 FIN을 기다림
ss -tan state close-wait    # 상대는 끝냈는데 내 프로그램이 close를 안 부름
ss -tan state last-ack      # 내 FIN의 확인을 기다림
```

**주인 없는 FIN_WAIT_2를 정리하는 시간**이에요. 기본 60초예요. 이름 때문에 TIME_WAIT의 길이로 오해받지만 상관없어요. TIME_WAIT의 60초는 커널에 고정된 값이에요.

```bash
sysctl net.ipv4.tcp_fin_timeout
```

## 10. 장점과 단점

| 설계 | 장점 | 단점 |
|---|---|---|
| 방향마다 따로 끝내기 | 남은 응답을 받을 수 있어요 | 상태가 많아져 복잡해요 |
| FIN에 번호 쓰기 | 끝이 확실하게 전달돼요 | 확인을 기다려야 해요 |
| 커널이 뒷정리 | `close()`가 빨리 돌아와요 | 전달에 실패해도 프로그램이 몰라요 |
| Half Close | 끝을 길이 없이 알릴 수 있어요 | 지원하지 않거나 오해하는 중간 장비가 있어요 |

## 11. 관련 기술과 비교

| 기준 | Half Close | Half Open |
|---|---|---|
| 정상인가요 | 정상적인 기능 | 비정상 |
| 만드는 방법 | `shutdown(SHUT_WR)` | 정전, 커널 멈춤, 경로 단절 |
| 양쪽이 아는 것 | 둘 다 상태를 알아요 | 한쪽만 연결이 있다고 믿어요 |
| 끝나는 방법 | 상대가 FIN을 보내면 | 보내 보거나 keepalive로 알아내요 |

| 기준 | FIN(정상 종료) | RST(강제 종료) |
|---|---|---|
| 남은 데이터 | 다 보내고 끝내요 | 버려요 |
| 상대의 `read` | -1 | `Connection reset` 예외 |
| 확인 | ACK를 기다려요 | 확인 없음 |
| TIME_WAIT | 먼저 끝낸 쪽에 남아요 | 없어요 |

## 12. 실제 서비스 적용 사례

- **누가 먼저 끝내는지를 정하세요.** TIME_WAIT가 남는 쪽을 고르는 일이고, 동시에 끝내는 사고도 피해요. 보통 LB의 유휴 시간을 60초로 두면 서버의 keep-alive는 그보다 길게(예: 75초) 둬서 **LB가 먼저 끝내게** 해요. 반대면 서버가 끝내는 순간 LB가 새 요청을 보내 502가 생겨요([[20-06_Sticky_Session과_Connection_Draining|20-06 Sticky Session과 Connection Draining]], [[30-08_장애_Connection_Reset|30-08 장애 Connection Reset]]).
- **우아한 종료(graceful shutdown)는** 새 연결을 막고, 하던 응답을 마치고, 연결을 FIN으로 끝내는 거예요. 프로세스를 바로 죽이면 읽지 않은 요청이 있는 연결은 RST로 끝나요([[18-11_Graceful_Shutdown|18-11 Graceful Shutdown]]).
- **오래 조용한 연결**(DB 풀, WebSocket)은 Half Open이 되기 쉬워요. 풀의 최대 수명을 NAT나 LB의 유휴 시간보다 짧게 두고, 하트비트를 넣어요.

## 13. 장애 상황과 해결 방법

### 13.1 아침 첫 요청만 15분 멈췄다가 실패해요

**상황**: 밤새 요청이 없던 서비스가 아침 첫 요청에서만 멈춰요. 그다음부터는 정상이에요.

- **원인**: DB 커넥션 풀의 연결이 밤새 조용했고, 중간의 방화벽이 유휴 1시간이 지난 연결의 기록을 지웠어요. 애플리케이션 쪽은 ESTAB으로 믿는 **Half Open**이에요. 아침에 쿼리를 보내면 방화벽이 조용히 버려요. RST도 오지 않아 커널은 재전송을 되풀이하다 약 15분(`tcp_retries2=15`) 뒤에 포기해요.
- **임시 해결**: 애플리케이션을 재시작해 연결을 새로 만들어요.
- **근본 해결**: 풀의 최대 수명(HikariCP의 `maxLifetime`)과 keepalive 주기를 방화벽의 유휴 시간보다 짧게 해요. JDBC의 소켓 읽기 제한 시간도 넣어서 15분을 기다리지 않게 해요([[18-10_HikariCP와_네트워크_연결|18-10 HikariCP와 네트워크 연결]]).
- **재발 방지**: 연결이 지나는 모든 장비의 유휴 시간을 표로 적어 두고, 애플리케이션의 값이 그보다 짧은지 점검해요.

**확인**: `timer:(on,…,7)`처럼 재전송 타이머와 횟수가 보이는지 봐요. 방화벽의 TCP 유휴 시간 설정과 요청이 없던 시간도 비교해요.

```bash
ss -tano dst 10.0.20.40
ss -tin dst 10.0.20.40 | grep -oE '(lastsnd|unacked|retrans):[^ ]*'
```

DB 서버에서도 그 연결을 찾아봐요. 있지만 조용하거나, 아예 없을 수 있어요.

## 14. 자주 하는 오해

| 오해 | 사실 |
|---|---|
| 종료는 항상 패킷 4개다 | ACK와 FIN이 합쳐져 3개일 때가 많아요 |
| 클라이언트가 먼저 끝낸다 | 먼저 `close`한 쪽이에요. 서버일 때도 많아요 |
| `close()`가 끝나면 데이터가 전달된 것이다 | 커널에 맡겼을 뿐이에요. 응답을 받아야 알아요 |
| `read`의 -1은 오류다 | 상대가 다 보냈다는 정상 신호예요 |
| 상대 프로세스가 죽으면 Half Open이 된다 | 커널이 FIN이나 RST를 보내 줘요. 컴퓨터째로 사라져야 해요 |
| `tcp_fin_timeout`을 줄이면 TIME_WAIT가 줄어든다 | FIN_WAIT_2의 시간이에요. TIME_WAIT와 상관없어요 |

## 15. 실습

> [!example] Half Close와 Half Open을 만들어 비교하기
> - **목적**: 기능인 반만 닫기와 사고인 반쯤 열림이 캡처에서 어떻게 다른지 봐요.
> - **환경**: Docker, [[09-01_TCP가_해결하는_문제|09-01 TCP가 해결하는 문제]]의 실습망(왕복 100ms로 늘려요)
> - **파일**: `_examples/09-01/`

**준비**

```bash
cd _examples/09-01 && docker compose up -d && . ./lib.sh
sh link.sh reset "delay 50"
docker compose exec -d b socat TCP4-LISTEN:8080,fork,reuseaddr EXEC:cat
docker compose exec -d b sh -c 'socat -t 3 TCP4-LISTEN:8081,reuseaddr \
  SYSTEM:"cat > /tmp/up; sleep 1; wc -c < /tmp/up"'
```

**Half Close**: `nc -N`은 입력이 끝나면 FIN을 보내요. 그 뒤에도 b가 센 바이트 수 `7`이 돌아와요.

```bash
cap 4 'tcp port 8081'
$A sh -c 'echo upload | nc -N 10.99.0.80 8081'
sleep 3; show
```

**Half Open 만들기**: 연결해 두고 b를 강제로 껐다 켜요. a만 ESTAB이에요.

```bash
docker compose exec -d a sh -c \
  '(sleep 8; echo hello; sleep 2) | nc 10.99.0.80 8080'
cap 12 'tcp port 8080'
docker kill net0901-b-1 && docker start net0901-b-1
sleep 2
$A ss -tan 'dport = :8080'; $B ss -tan 'sport = :8080'
```

**Half Open을 알아채기**: 8초가 지나 `hello`를 보내면 RST가 돌아와요.

```bash
sleep 8; show
docker restart net0901-java-b-1    # b의 네트워크를 함께 써서 다시 켜 줘요
```

**바꿔 보기**: Half Close 실험에서 `-N`을 빼면 FIN이 나가지 않아 서버의 `cat`이 끝나지 않아요. `Ctrl+C`로 멈추세요.

**치우기**: `docker compose down`

**실패할 때 확인할 것**

- `7`이 안 돌아오면 `socat`에 `-t 3`이 있는지 봐요. 없으면 한쪽이 끝난 뒤 0.5초만 기다리고 닫아요.
- b를 `docker stop`으로 끄면 프로그램이 정상으로 끝나며 FIN을 보낼 수 있어요. `docker kill`을 써요.

## 16. 핵심 요약

- 방향마다 FIN과 ACK가 필요해요. 합쳐지면 3개, 따로 가면 4개예요.
- `read`의 -1은 상대의 FIN이에요. 할 일을 마치고 `close`해야 해요.
- Half Close는 "보내기만 끝"이라는 기능, Half Open은 한쪽만 믿는 사고예요.
- 프로세스가 죽으면 커널이 알려 주지만, 컴퓨터가 죽으면 아무도 알려 주지 않아요.

- 실무에서 특히: LB와 서버의 유휴 시간에 순서를 둬서 누가 먼저 끝낼지 정해요.
- 면접에서 특히: "왜 네 번인가"에 양방향 통신과 남은 데이터를 말해요.
- 장애 분석에서 특히: 오래 조용하다가 첫 요청만 멈추면 Half Open을 의심해요.

## 17. 이해도 검증

**객관식**

1. 상대가 FIN을 보냈고 앞의 데이터는 다 읽었어요. 내 `read`가 돌려주는 것은? (가) 예외 (나) 0 (다) -1 (라) 계속 기다림

**단답형**

2. 먼저 FIN을 보낸 쪽을 무엇이라고 하나요?
3. 자바에서 보내는 쪽만 닫는 메서드는 무엇인가요?

**계산**

4. 능동 종료 쪽이 seq 5,000으로 FIN(데이터 없음)을 보냈어요. 상대의 ACK에 적힌 확인 번호는 얼마인가요? FIN에 100바이트가 함께 있었다면요?

**서술형**

5. 연결은 3번에 만드는데 끝낼 때는 4번까지 필요한 이유는 무엇인가요?
6. 프로세스가 죽은 것과 컴퓨터의 전원이 꺼진 것은 상대에게 어떻게 다르게 보이나요?

**동작 원리**

7. FIN 앞의 데이터 세그먼트가 사라지고 FIN만 도착했어요. 받는 커널은 어떻게 하나요?

**장애 분석**

8. `ss`에 FIN_WAIT_2가 수천 개 있어요. 문제는 어느 쪽에 있을 가능성이 큰가요?

**설계**

9. LB의 유휴 시간이 60초예요. 뒤에 있는 서버의 keep-alive 시간을 30초로 두면 어떤 일이 생길 수 있나요?

> [!success]- 정답과 해설
> - **FIN 뒤의 `read`**: (다)예요. 정상 종료 신호예요.
> - **먼저 FIN을 보낸 쪽**: 능동 종료(active close) 쪽이에요.
> - **보내는 쪽만 닫는 메서드**: `shutdownOutput()`이에요.
> - **FIN의 확인 번호**: FIN이 번호 하나를 쓰니 5,001이에요. 100바이트가 있었다면 5,000 + 100 + 1 = 5,101이에요.
> - **네 번까지 필요한 이유**: 시작할 때는 서버의 확인과 번호를 한 패킷에 합칠 수 있어요. 끝낼 때는 한쪽이 끝냈다고 다른 쪽도 보낼 것이 없다는 보장이 없어서, ACK를 먼저 보내고 자기 FIN은 다 보낸 뒤에 따로 보내요. 보낼 것이 없으면 합쳐져 3번이 돼요.
> - **프로세스와 전원**: 프로세스가 죽으면 커널이 소켓을 닫아 FIN이나 RST가 와요. 전원이 꺼지면 아무것도 오지 않아서, 보내 보거나 keepalive가 실패할 때까지 연결된 것으로 보여요.
> - **FIN만 도착했을 때**: 앞이 비었으니 중복 ACK를 보내고 FIN을 아직 처리하지 않아요. 빠진 데이터가 채워진 뒤에 `read`가 데이터를 돌려주고, 그다음에 -1을 돌려줘요.
> - **FIN_WAIT_2 수천 개**: **상대 쪽**이에요. 나는 FIN을 보내 확인까지 받았는데 상대가 FIN을 안 보내고 있어요. 상대는 CLOSE_WAIT에 있고, 상대 프로그램이 `close`를 부르지 않고 있을 가능성이 커요.
> - **서버의 keep-alive가 더 짧을 때**: 서버가 30초에 FIN을 보내는 순간 LB가 그 연결로 새 요청을 보낼 수 있어요. 서버는 닫힌 연결이라 RST로 답하고, LB는 클라이언트에 502를 돌려줘요. 서버의 시간을 LB보다 길게 둬서 LB가 먼저 끝내게 해요.

## 18. 예상 기술 면접 질문

**Q1. 4-Way Handshake를 설명해 주세요.**

- 답변: 먼저 끝내는 쪽이 FIN을 보내고, 상대는 ACK로 확인해요. 상대가 남은 데이터를 다 보낸 뒤 자신의 FIN을 보내고, 먼저 끝낸 쪽이 ACK로 답해요. 마지막 ACK를 보낸 쪽은 TIME_WAIT 상태로 일정 시간 기다려요.
- 꼬리 질문: 캡처에서 3개만 보였다면요? (상대도 바로 닫아 ACK와 FIN이 합쳐진 거예요.)

**Q2. 왜 연결 수립은 3번인데 종료는 4번인가요?**

- 답변: 수립할 때는 서버가 확인과 자신의 SYN을 한 번에 보낼 수 있어요. 종료할 때는 한쪽이 끝내도 다른 쪽에 보낼 데이터가 남아 있을 수 있어 확인과 FIN을 나눠요. TCP가 방향마다 독립된 흐름이기 때문이에요.
- 꼬리 질문: 그 사이의 상태를 무엇이라고 하나요? (Half Close예요. 수동 쪽은 CLOSE_WAIT, 능동 쪽은 FIN_WAIT_2예요.)

**Q3. Half Open 연결은 어떻게 생기고 어떻게 찾나요?**

- 답변: 상대 호스트가 갑자기 꺼지거나 중간 장비가 연결 기록을 지우면 한쪽만 연결이 있다고 믿게 돼요. 데이터를 보내면 RST를 받거나 재전송 끝에 타임아웃이 나요. 평소에는 TCP keepalive나 애플리케이션 하트비트로 찾아요.
- 꼬리 질문: 상대 프로세스만 죽었다면요? (커널이 FIN이나 RST를 보내서 바로 알 수 있어요.)

**Q4. `close()`와 `shutdown()`의 차이는 무엇인가요?**

- 답변: `shutdown`은 연결의 한 방향이나 양방향을 끝내지만 파일 디스크립터는 남아요. 보내기만 끝내고 응답을 계속 받을 수 있어요. `close`는 디스크립터를 반납하고, 더 이상 읽을 수도 쓸 수도 없게 해요.
- 꼬리 질문: 읽지 않은 데이터가 있는데 `close`하면요? (Linux는 FIN 대신 RST를 보내요.)

## 19. 참고 자료

2026-12-23에 확인했어요.

- [RFC 9293: Transmission Control Protocol (TCP)](https://www.rfc-editor.org/rfc/rfc9293.txt): 종료 과정, half-closed와 half-open의 정의, 재부팅한 상대의 RST
- [Linux 6.18 net/ipv4/tcp.c](https://raw.githubusercontent.com/torvalds/linux/v6.18/net/ipv4/tcp.c): 읽지 않은 데이터가 있을 때 `close`가 RST를 보내는 것
- [Linux 6.18 ip-sysctl](https://raw.githubusercontent.com/torvalds/linux/v6.18/Documentation/networking/ip-sysctl.rst): `tcp_fin_timeout`이 FIN_WAIT_2의 시간이라는 설명, `tcp_max_orphans`
- `_examples/09-01/`: 3개짜리 종료, Half Close, 재부팅으로 만든 Half Open(직접 실행)
