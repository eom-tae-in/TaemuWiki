---
id: "09-13"
title: "Backlog와 SYN Cookies"
part: "09 TCP 완전 정복"
status: 초안
verified: 2026-12-26
lab: "Docker 29.10, Linux 6.18, ss, nstat, JDK 25"
tags: [network]
aliases: [backlog, SYN queue, accept queue, SYN cookies, SYN flood, somaxconn, ListenOverflows]
---

# 09-13. Backlog와 SYN Cookies

**접속이 몰리면 일부 사용자만 연결이 1초, 3초씩 늦어요. 서버의 응답 시간은 정상인데 왜 그럴까요?**

> **한 문장 답**: 악수를 마친 연결은 프로그램이 꺼내 갈 때까지 **줄을 서는데**, 줄이 꽉 차면 커널이 새 연결 요청을 **조용히 버려서**예요. 손님은 1초 뒤에 다시 두드려요.

![[네트워크_09-13_대표.svg]]

**기억할 세 줄**

1. 줄의 한도는 **프로그램이 준 backlog와 커널의 `somaxconn` 중 작은 값**이에요. 자바의 기본은 50이에요.
2. 줄이 차도 Linux는 거절하지 않아요. 그래서 오류가 아니라 **늦은 연결**로 보여요.
3. **SYN Cookies**는 악수 중인 연결이 넘칠 때, 서버가 아무것도 기억하지 않고 진짜 손님을 가려내는 비상 수단이에요.

## 0. 학습 정보

- **목표**
  - 연결이 `accept`되기까지 지나는 두 대기 장소를 구별해요.
  - Accept Queue가 찼을 때 클라이언트에게 무엇이 보이는지 설명해요.
  - SYN flood에 대비한 방어 수단과 SYN Cookies의 원리를 방어자의 눈으로 말해요.
- **선행 지식**: [[09-03_3-Way_Handshake|09-03 3-Way Handshake]], [[09-06_TCP_상태_기계|09-06 TCP 상태 기계]]
- **난이도**: 보통
- **관련 장**: [[08-07_파일_디스크립터와_동시_접속_한계|08-07 파일 디스크립터와 동시 접속 한계]], [[18-06_Tomcat_설정과_동시_접속|18-06 Tomcat 설정과 동시 접속]], [[28-06_DDoS_방어|28-06 DDoS 방어]], [[30-06_장애_Connection_Timeout|30-06 장애 Connection Timeout]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| SYN Queue와 Accept Queue | 4 | 4 | 5 | 4 | 5 |
| backlog 설정 | 2 | 5 | 5 | 3 | 5 |
| SYN Cookies | 4 | 1 | 4 | 3 | 3 |

## 1. 한 문장 정의

- **backlog는** 커널이 악수를 끝내고 **프로그램이 `accept`로 꺼내 가기를 기다리는 연결**을 몇 개까지 줄 세울지 정하는 값이에요.
- **SYN Cookies는** 악수가 끝나지 않은 연결의 줄이 넘칠 때, 서버가 **아무것도 기억하지 않고도** 진짜 손님을 가려내는 방어 방법이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 식당 입구
> - 전화로 "지금 가요"라고 한 사람의 명단이 있어요. 아직 도착하지 않았어요. **SYN Queue**예요.
> - 도착해서 입구의 의자에 앉은 사람들이 있어요. 종업원이 자리로 안내하기를 기다려요. **Accept Queue**예요.
> - 의자가 꽉 차면 새로 온 사람은 문 앞에서 돌아서요.
> - 장난 전화가 수만 통 오면 명단이 가득 차 진짜 손님을 못 적어요. 이때 식당이 "명단에 적지 않고, 암호가 적힌 쪽지를 문자로 보낼게요. 오실 때 보여 주세요"라고 해요. **SYN Cookies**예요.

**비유와 다른 점**: 의자에 앉은 손님은 이미 **"연결됐다"고 알고 있어요.** 주문(데이터)까지 할 수 있어요. 종업원이 아직 안 봤을 뿐이에요.

## 3. 등장 배경

서버 프로그램은 `accept`를 한 번 부르고 처리하느라 잠깐 바쁠 수 있어요. 그 사이에 온 손님을 거절하면 안 되니 커널이 대신 받아 줄을 세워요. 줄이 끝없이 길면 메모리가 넘치고, 너무 오래 기다린 손님은 어차피 떠나니 **길이에 한도**가 필요해요. 그것이 backlog예요.

1996년 무렵부터 이 구조를 노린 **SYN flood** 공격이 알려졌어요. 출발지 주소를 속인 SYN만 잔뜩 오면, 서버는 오지 않을 ACK를 기다리며 기록을 쌓아요. 회선을 가득 채우지 않아도 **줄이 가득 차** 정상 손님이 못 들어와요. RFC 4987이 여러 방어 방법을 정리했고, SYN Cookies가 그중 하나예요.

## 4. 핵심 개념

### 4.1 기다리는 곳은 둘이에요

| 이름 | 들어 있는 것 | 상태 | 나가는 때 |
|---|---|---|---|
| SYN Queue | SYN을 받고 SYN+ACK를 보낸 요청 | SYN_RECV | 세 번째 ACK가 오면 |
| Accept Queue | 악수가 끝난 연결 | ESTABLISHED | 프로그램이 `accept`하면 |

"SYN Queue"는 이해를 돕는 이름이에요. 지금의 Linux에서는 따로 있는 줄이 아니라 전체 연결 표에 섞여 있고, **개수만** 세요.

### 4.2 한도는 작은 쪽이 이겨요

![[네트워크_09-13_한도.svg]]

`listen(1000)`을 불러도 `somaxconn`이 128이면 실제 한도는 128이에요. 반대로 커널의 값만 올리고 프로그램의 값을 그대로 둬도 **아무것도 바뀌지 않아요.**

| 값 | 기본값 | 어디 |
|---|---|---|
| `net.core.somaxconn` | 4096 (Linux 5.4 전에는 128) | 커널 |
| 자바 `new ServerSocket(port)` | **50** | 코드 |
| Tomcat `acceptCount` | 100 | `server.tomcat.accept-count` |
| Nginx `listen … backlog=` | Linux에서 511 | 설정 |

> [!note]- 더 깊이: 한도보다 하나 더 들어가요
> Linux 6.18의 소스를 보면 두 줄 모두 이 한도와 비교해요. 비교가 "크면"이라서, 실제로는 **한도 + 1개**까지 들어가요. backlog 3이면 4개예요.
>
> `net.ipv4.tcp_max_syn_backlog`는 SYN Cookies를 껐을 때 주로 쓰이는 값이에요. 쿠키가 켜져 있으면(기본) 줄이 찬 뒤에는 쿠키로 넘어가요.

### 4.3 줄이 차면 거절하지 않고 조용히 버려요

![[네트워크_09-13_늦은연결.svg]]

실습에서 잰 손님 하나의 모습이에요. 커널이 SYN을 1초마다 다시 보내다가, 자리가 난 뒤에야 연결됐어요.

- **왜 거절하지 않나요?** 대개 짧은 몰림이라 곧 자리가 나기 때문이에요. 버리면 손님의 커널이 알아서 다시 보내요. RST로 거절하면 손님이 바로 실패해요.
- 세 번째 ACK도 같은 이유로 버려요. 손님은 이미 연결됐다고 믿고, 서버는 SYN+ACK를 다시 보내다가 자리가 나면 연결을 완성해요.
- `tcp_abort_on_overflow=1`로 바꾸면 거절하지만, 커널 문서는 손님에게 해가 된다며 권하지 않아요.

**깨지는 때**: 자리가 끝내 안 나면 손님에게는 "거절"이 아니라 **"연결 제한 시간 초과"로** 보여요. 방화벽이 막은 것과 증상이 같아서 헷갈려요.

### 4.4 SYN flood는 여러 겹으로 막아요

| 겹 | 하는 일 |
|---|---|
| 앞단의 서비스(CDN, 클라우드의 DDoS 방어) | 규모가 큰 공격을 서버에 닿기 전에 흡수해요 |
| L4 로드밸런서, 방화벽의 SYN 프록시 | 악수를 대신 끝낸 연결만 뒤로 넘겨요 |
| **SYN Cookies** | 줄이 차면 기억 없이 응답해요 |
| 재시도 줄이기(`tcp_synack_retries`) | 오지 않을 손님을 덜 기다려요 |
| 통신사의 출발지 주소 확인(BCP 38) | 속인 주소의 패킷이 처음부터 나가지 못하게 해요 |

### 4.5 SYN Cookies는 기억할 것을 손님에게 들려 보내요

![[네트워크_09-13_쿠키.svg]]

서버가 보내는 SYN+ACK의 초기 순서 번호를 아무 숫자나 쓰지 않고 **계산해서** 만들어요. 재료는 양쪽의 주소와 포트, 시각, 비밀 키, 그리고 클라이언트의 MSS예요. 진짜 손님의 ACK에는 그 번호 + 1이 들어 있으니, 같은 계산을 다시 해서 맞춰 보면 돼요. 주소를 속인 SYN에는 ACK가 오지 않고, 서버에는 **아무것도 남지 않아요.**

**깨지는 때**: 대가가 있어서 평소에는 쓰지 않고 **줄이 찼을 때만** 써요(`tcp_syncookies=1`).

- 번호 안에 담을 자리가 좁아서 MSS는 네 가지 값(536, 1300, 1440, 1460) 중 가까운 것으로 줄여 담아요.
- 창 배율과 SACK은 담을 곳이 없어서, Linux는 **타임스탬프의 아래 6비트**에 숨겨 되살려요. 클라이언트가 타임스탬프를 쓰지 않으면 이 옵션들을 잃어요.
- SYN+ACK가 사라져도 서버는 기억이 없어 다시 보내지 않아요.

커널 문서는 정상 손님이 많아 줄이 차는 것을 쿠키로 버티지 말고, 원인을 고치라고 해요.

## 5. 내부 구조

`ss -lnt`가 보여 주는 두 숫자는 **듣는 소켓이냐 연결된 소켓이냐에 따라** 뜻이 달라요.

| 칸 | 듣는 소켓(LISTEN) | 연결된 소켓(ESTAB) |
|---|---|---|
| Recv-Q | Accept Queue에 있는 연결 **수** | 안 읽은 **바이트** |
| Send-Q | Accept Queue의 **한도** | 확인 못 받은 **바이트** |

버릴 때마다 커널의 횟수가 올라요. Accept Queue가 차서 버리면 `ListenOverflows`와 `ListenDrops`가 함께 1씩 늘어요. SYN을 버릴 때도, 세 번째 ACK를 버릴 때도 같아요.

## 6. 내부 동작 원리

backlog가 1인 서버가 잠시 `accept`를 못 부르고 있어요. 손님 셋이 0.4초 간격으로 와요.

![[네트워크_09-13_세손님.svg]]

1. 손님 1과 손님 2는 바로 연결돼 Accept Queue에 들어가요. 한도 1에 하나 더, 2개까지 들어가요.
2. 둘은 데이터까지 보내요. 커널이 받아 ACK해요. 프로그램은 아직 모르는데 `Recv-Q`에 7바이트씩 있어요.
3. 손님 3의 SYN은 버려져요. 손님 3은 `SYN_SENT`에서 1초마다 다시 보내요.
4. 프로그램이 `accept`를 불러 자리가 나요.
5. 손님 3의 다음 재전송이 받아들여져요. 손님 3은 **5초 넘게 걸려서** 성공했다고 느껴요.

**값을 넣으면**: 초당 새 연결이 200개인 서버가 GC로 1초 멈추면 200개가 줄을 서요. 자바의 기본 50이면 약 150개의 SYN이 버려져 1초 뒤에 다시 와요.

**깨지는 때**: 줄을 늘려도 **처리 속도는 늘지 않아요.** 계속 넘친다면 뒤의 손님은 줄에서 제한 시간을 넘겨 떠나고, 서버는 떠난 손님의 요청까지 처리해요.

## 7. 시각화

```mermaid
flowchart TB
    S["SYN"] --> Q{"악수 중인 수가<br/>한도를 넘나요?"}
    Q -->|아니요| R["기록 만들기<br/>SYN_RECV"]
    Q -->|예| K["SYN Cookie로 답함<br/>기록 없음"]
    R --> A["ACK 도착"]
    K --> V["ACK의 번호를<br/>계산해 확인"]
    A --> P{"Accept Queue에<br/>자리가 있나요?"}
    V --> P
    P -->|있어요| E["ESTABLISHED<br/>accept를 기다림"]
    P -->|없어요| D["버림<br/>ListenOverflows +1"]
    E --> X["프로그램이 accept"]
```

## 8. 실제 데이터 예시

**backlog 3, `accept`를 부르지 않는 서버**에 7번 연결했어요. 연결 제한은 1.5초예요. 한도 3에 하나 더, 4개까지 연결되고 나머지는 시간 초과예요.

```text
4번째: 연결 성공 (0ms)
5번째: 실패: Connect timed out (1502ms)
```

그때 듣는 소켓은 4개가 기다리고 한도는 3이라고 보여요.

```text
State  Recv-Q Send-Q Local Address:Port
LISTEN 4      3          127.0.0.1:9400
```

`ListenOverflows`는 6이었어요. 실패한 셋의 처음 SYN과 1초 뒤 재전송을 더한 수예요.

**왕복 50ms인 실습망에서 줄이 찬 서버**의 `ss`예요. 앞서 온 두 손님은 ESTAB이고, 보낸 7바이트가 커널에서 프로그램을 기다려요.

```text
LISTEN 2  1   0.0.0.0:9401
ESTAB  7  0   10.99.0.80:9401  10.99.0.10:54120
ESTAB  7  0   10.99.0.80:9401  10.99.0.10:54106
```

> [!quote]- 원본: 손님 3의 SYN 캡처
> 여섯 번째 SYN에야 답이 왔어요. 처음부터 5.17초 뒤예요.
>
> ```text
> 00.862834 a.54136 > b.9401: Flags [S]
> 01.885699 a.54136 > b.9401: Flags [S]
> 02.909671 a.54136 > b.9401: Flags [S]
> 03.933671 a.54136 > b.9401: Flags [S]
> 04.957709 a.54136 > b.9401: Flags [S]
> 05.981689 a.54136 > b.9401: Flags [S]
> 06.033109 b.9401 > a.54136: Flags [S.]
> ```

## 9. 실제 코드 및 설정 예시

**자바에서 backlog 정하기**: 포트 다음의 값이에요. 안 주면 50이에요.

```java
var server = new ServerSocket(8080, 1024);
```

**Spring Boot와 Tomcat**: `accept-count`가 커널의 Accept Queue 한도로 전달돼요.

```yaml
server:
  tomcat:
    accept-count: 100
    max-connections: 8192
    threads:
      max: 200
```

Tomcat은 `max-connections`까지는 계속 `accept`해요. 그 수를 넘어야 커널의 줄이 쌓여요([[18-06_Tomcat_설정과_동시_접속|18-06 Tomcat 설정과 동시 접속]]).

**지금 넘치고 있는지 보기**: 줄의 길이와 한도, 넘친 횟수예요. 횟수는 켠 뒤로 쌓인 값이라 두 번 재서 늘었는지 봐요.

```bash
ss -lnt
nstat -az TcpExtListenOverflows TcpExtListenDrops
```

**쿠키를 보낸 적이 있는지 보기**

```bash
nstat -az TcpExtSyncookiesSent TcpExtSyncookiesRecv \
  TcpExtTCPReqQFullDoCookies
sudo dmesg | grep -i 'SYN flooding'
```

**커널의 한도 올리기**: 프로그램의 값도 함께 올려야 해요.

```bash
sudo sysctl -w net.core.somaxconn=8192
```

컨테이너에서 `somaxconn`은 **네트워크 네임스페이스마다** 따로예요. 호스트에서 바꿔도 컨테이너에는 적용되지 않을 수 있어서 `docker run --sysctl`이나 Pod의 `securityContext.sysctls`로 줘요.

## 10. 장점과 단점

| 선택 | 장점 | 단점 |
|---|---|---|
| backlog 크게 | 순간적으로 몰려도 버리지 않아요 | 늦게 처리되는 손님이 많아져요. 이미 떠난 손님의 일까지 해요 |
| backlog 작게 | 과부하가 빨리 드러나요 | 짧은 몰림에도 연결이 늦어져요 |
| SYN Cookies | 줄이 차도 진짜 손님을 받아요 | 옵션 일부를 잃을 수 있고 SYN+ACK를 다시 보내지 못해요 |
| `tcp_abort_on_overflow` | 클라이언트가 바로 알아요 | 곧 자리가 날 상황에서도 실패시켜요 |

줄을 늘리는 것은 **처리 속도를 늘리지 않아요.** 짧은 몰림에는 도움이 되지만, 계속 넘치면 처리 능력을 늘려야 해요.

## 11. 관련 기술과 비교

| 클라이언트에 보이는 것 | Accept Queue 넘침 | 포트가 닫힘 | 방화벽이 버림 |
|---|---|---|---|
| 돌아오는 것 | 없음(가끔 늦게 성공) | RST | 없음 |
| 메시지 | 늦은 성공 또는 연결 제한 초과 | `Connection refused` | 연결 제한 초과 |
| 서버의 증거 | `ListenOverflows` 증가 | `TcpOutRsts` 증가 | 서버에 SYN이 안 보임 |
| 모두에게 똑같나요 | 일부만 실패 | 모두 실패 | 규칙에 걸린 쪽만 모두 실패 |

## 12. 실제 서비스 적용 사례

- **배포 직후나 이벤트 시작**에 연결이 한꺼번에 몰려요. JVM은 처음에 느려서 `accept`도 늦어져요. 준비가 된 뒤에 트래픽을 받게 하고(readiness), backlog에 여유를 둬요.
- **LB가 앞에 있으면** 서버가 보는 새 연결은 LB가 만드는 것뿐이에요. LB가 연결을 재사용하면 backlog가 찰 일이 크게 줄어요.
- **긴 GC**로 1초 멈추면, 그동안 온 연결이 모두 줄에 쌓여요. 초당 새 연결이 200개면 200개가 필요한데 자바의 기본 50은 금방 넘쳐요.
- 외부에 바로 열린 서버라면 클라우드의 DDoS 방어를 켜 두고, `tcp_syncookies`는 기본값 1을 그대로 둬요([[28-06_DDoS_방어|28-06 DDoS 방어]]).

## 13. 장애 상황과 해결 방법

### 13.1 이벤트가 시작되면 접속만 1초에서 3초 늦어요

**상황**: 점심 이벤트가 시작되면 사용자의 일부가 "접속이 늦다"고 해요. 서버의 응답 시간 지표는 정상이에요.

- **원인**: 직접 만든 TCP 서버가 `new ServerSocket(port)`로 backlog 50을 쓰고 있었어요. 순간적으로 넘친 SYN이 버려져 1초 뒤에야 다시 왔어요. 서버의 지표는 **`accept`한 뒤부터** 재기 때문에 정상으로 보였어요.
- **임시 해결**: 인스턴스를 늘려 연결을 나눠요.
- **근본 해결**: 코드의 backlog를 1024로 올리고, `somaxconn`이 그보다 큰지 확인해요. `accept`하는 스레드가 다른 일(TLS 악수, 로그 쓰기)을 하지 않고 바로 다음 `accept`를 부르게 해요.
- **재발 방지**: `ListenOverflows`를 지표로 두고 0보다 커지면 알림을 받아요. 부하 테스트에서 **클라이언트가 잰 연결 시간**을 함께 봐요.

**확인**: 이벤트 동안 1초마다 줄의 길이와 넘친 횟수를 봐요. 7070은 내 포트로 바꿔요.

```bash
while sleep 1; do
  date +%T; ss -lnt 'sport = :7070' | tail -1
  nstat TcpExtListenOverflows TcpExtListenDrops | tail -2
done
```

- `nstat`(옵션 없이)는 **지난번 부른 뒤로 늘어난 값**을 보여요.
- Recv-Q가 Send-Q에 닿고 `ListenOverflows`가 늘면 확정이에요.

## 14. 자주 하는 오해

| 오해 | 사실 |
|---|---|
| backlog는 동시 접속자 수의 한도다 | `accept`를 기다리는 연결의 수예요. 이미 꺼낸 연결은 세지 않아요 |
| `somaxconn`만 올리면 된다 | 프로그램의 값과 비교해 작은 쪽이 쓰여요 |
| 줄이 차면 `Connection refused`가 난다 | Linux는 조용히 버려서 늦어지거나 제한 시간이 초과돼요. 자바 문서에는 "refused"라고 적혀 있지만 실제 동작은 운영체제가 정해요 |
| `accept`하지 않으면 데이터를 못 보낸다 | 커널이 연결을 끝내고 데이터도 받아 둬요 |
| SYN Cookies는 늘 켜서 쓰는 성능 기능이다 | 줄이 찼을 때의 비상 수단이에요 |
| SYN flood는 대역폭을 채우는 공격이다 | 서버의 **기록할 자리**를 노려요. 회선이 한가해도 막혀요 |

## 15. 실습

> [!example] Accept Queue를 넘치게 해서 증상 보기
> - **목적**: 줄이 찼을 때 손님과 서버에 각각 무엇이 보이는지, 악수가 끝나지 않은 연결이 어떻게 생겼는지 봐요. 모두 내 컨테이너 안에서만 해요.
> - **환경**: Docker, [[09-01_TCP가_해결하는_문제|09-01 TCP가 해결하는 문제]]의 실습망
> - **파일**: `_examples/09-13/Backlog.java`

**준비**

```bash
cd _examples/09-01 && docker compose up -d && . ./lib.sh
sh link.sh reset "delay 25"
```

**backlog 3에 7번 연결하기**: 네 번은 성공, 세 번은 1.5초 뒤 실패, 넘친 횟수는 6이에요.

```bash
$B nstat -n
docker compose exec java-b java /ex/09-13/Backlog.java 3 7
$B nstat -az TcpExtListenOverflows TcpExtListenDrops
```

**늦게 연결되는 손님 보기**: 듣는 프로그램을 7초 멈춰 두고 셋이 연결해요. 세 번째 손님의 SYN이 1초마다 다시 나가다가 6초쯤에 답을 받아요.

```bash
docker compose exec -d b sh -c '
  socat TCP4-LISTEN:9401,backlog=1,fork,reuseaddr EXEC:cat & p=$!
  sleep 0.5; kill -STOP $p; sleep 7; kill -CONT $p; sleep 6; kill $p'
sleep 1; cap 11 'tcp port 9401 and tcp[tcpflags] & tcp-syn != 0'
for n in 1 2 3; do
  docker compose exec -d a \
    sh -c "(echo hello$n; sleep 8) | nc -N 10.99.0.80 9401"
done
sleep 1; $B ss -tan 'sport = :9401'; sleep 10; show
```

**악수가 끝나지 않은 연결 보기**: 세 번째 ACK를 잃게 해요. 서버는 SYN-RECV인데 클라이언트는 ESTAB이에요.

```bash
docker compose exec -d b socat TCP4-LISTEN:8080,fork,reuseaddr EXEC:cat
sh link.sh "dropacka 1"
docker compose exec -d a \
  sh -c '(sleep 3; echo x) | nc -N 10.99.0.80 8080'; sleep 0.5
$B ss -tano 'sport = :8080'; $A ss -tan 'dport = :8080'
```

**SYN Cookies로도 정상 연결이 되는지 보기**: 값 2는 늘 쿠키를 쓰는 시험용이에요. `hi`가 돌아오고 보낸 수와 받은 수가 1이에요.

```bash
docker run --rm --sysctl net.ipv4.tcp_syncookies=2 netlab:1 sh -c '
  socat TCP4-LISTEN:7000,fork,reuseaddr EXEC:cat & sleep 0.5
  echo hi | nc -N 127.0.0.1 7000
  nstat -az TcpExtSyncookiesSent TcpExtSyncookiesRecv'
```

**바꿔 보기**: `Backlog.java`의 첫 값을 0이나 10으로 바꿔 몇 번까지 연결되는지 봐요.

**치우기**: `docker compose down`

**실패할 때 확인할 것**

- `Backlog.java`는 자바 이미지에 `ss`가 없어서 `ss`의 결과를 비워 둬요. 같은 네트워크를 쓰는 b에서 `$B ss -lnt`로 봐요.
- 악수가 끝나지 않은 연결이 바로 ESTAB이 되면, 데이터를 곧바로 보내 그 ACK로 악수가 끝난 거예요. `sleep 3`이 있는지 봐요.

## 16. 핵심 요약

- 악수 중인 연결과, 악수를 마치고 `accept`를 기다리는 연결은 다른 곳에 있어요.
- 한도는 **프로그램의 backlog와 `somaxconn` 중 작은 값**이에요. 자바의 기본은 50이에요.
- 넘치면 조용히 버려서, 클라이언트에는 **1초 단위로 늦은 연결**로 보여요.
- SYN Cookies는 줄이 찼을 때 기억 없이 진짜 손님을 가려내는 비상 수단이에요.

- 실무에서 특히: 직접 `ServerSocket`을 만들면 backlog를 꼭 정해요.
- 면접에서 특히: 두 줄의 상태(SYN_RECV, ESTABLISHED)를 짝지어 말해요.
- 장애 분석에서 특히: `ss -lnt`의 Recv-Q와 `ListenOverflows`를 봐요.

## 17. 이해도 검증

**객관식**

1. `ss -lnt`에서 LISTEN 줄의 Send-Q가 뜻하는 것은? (가) 보내지 못한 바이트 (나) Accept Queue의 한도 (다) 연결된 손님의 수 (라) SYN의 수

**단답형**

2. `new ServerSocket(8080)`의 backlog는 얼마인가요?
3. 악수가 끝났지만 `accept`되지 않은 연결의 상태는?

**계산**

4. `listen(fd, 1000)`을 불렀고 `somaxconn`은 128이에요. 실제 한도는 얼마이고, 몇 개까지 기다릴 수 있나요?
5. 초당 새 연결이 300개인 서버가 GC로 0.8초 멈춰요. 버리지 않으려면 backlog가 최소 몇이어야 하나요?

**서술형**

6. Linux가 줄이 찼을 때 RST로 거절하지 않고 조용히 버리는 이유는 무엇인가요?

**동작 원리**

7. SYN Cookies를 쓰면 서버가 기억하지 않아도 되는 이유를 설명해 보세요.

**장애 분석**

8. 클라이언트의 연결 시간이 0.05초와 1.05초로 갈려요. 네트워크 유실과 Accept Queue 넘침을 어떻게 구별하나요?

**설계**

9. backlog를 10만으로 하자는 제안이 있어요. 어떤 문제가 있을까요?

> [!success]- 정답과 해설
> - **LISTEN 줄의 Send-Q**: (나)예요. Recv-Q는 지금 기다리는 연결의 수예요. 연결된 소켓에서와 뜻이 달라요.
> - **자바의 기본 backlog**: 50이에요.
> - **`accept`되지 않은 연결의 상태**: ESTABLISHED예요. 클라이언트도 연결됐다고 봐요.
> - **실제 한도**: min(1000, 128) = 128이에요. 비교 방식 때문에 129개까지 들어가요.
> - **0.8초 멈추는 서버**: 300 × 0.8 = 240개예요. 여유를 두면 512쯤으로 잡아요. (자바의 기본 50이면 약 190개의 SYN이 버려져 1초 뒤에 다시 와요.)
> - **조용히 버리는 이유**: 대개 짧은 몰림이라 곧 자리가 나기 때문이에요. 버리면 클라이언트의 커널이 알아서 다시 보내고, 프로그램은 실패를 모르고 지나가요. RST로 거절하면 바로 오류가 돼요.
> - **기억하지 않아도 되는 이유**: 필요한 정보(양쪽의 주소와 포트, 시각, MSS)와 비밀 키로 계산한 값을 초기 순서 번호로 보내요. 진짜 손님의 ACK에는 그 값 + 1이 들어 있어서, 다시 계산해 맞춰 보면 돼요. 저장할 것이 없어요.
> - **유실과 넘침의 구별**: 서버에서 `ListenOverflows`가 늘면 넘침이에요. 서버의 캡처에 SYN이 도착했는데 답이 없으면 넘침, SYN 자체가 도착하지 않았으면 길에서의 유실이에요.
> - **backlog 10만**: 줄이 길면 앞의 손님을 처리하는 동안 뒤의 손님은 이미 제한 시간이 지나 떠나요. 서버는 떠난 손님의 요청까지 처리하느라 더 느려져요. 메모리도 더 써요. 순간적인 몰림의 크기로 계산해 정하고, 계속 넘치면 처리 능력을 늘려야 해요.

## 18. 예상 기술 면접 질문

**Q1. listen의 backlog는 무엇인가요?**

- 답변: 3-way handshake를 마치고 애플리케이션이 accept하기를 기다리는 연결의 최대 수예요. 실제 값은 애플리케이션이 준 값과 somaxconn 중 작은 쪽이에요. 동시 접속자 수의 제한은 아니에요.
- 꼬리 질문: 넘치면 어떻게 되나요? (Linux는 SYN이나 마지막 ACK를 버려서, 클라이언트가 재전송하며 늦어지거나 타임아웃돼요.)

**Q2. SYN Queue와 Accept Queue의 차이는 무엇인가요?**

- 답변: SYN Queue는 SYN을 받고 마지막 ACK를 기다리는 SYN_RECV 상태의 요청이고, Accept Queue는 handshake가 끝난 ESTABLISHED 연결이에요. 앞은 네트워크를, 뒤는 애플리케이션을 기다려요.
- 꼬리 질문: Accept Queue가 계속 차 있다면 원인은요? (애플리케이션이 accept를 제때 못 부르는 거예요.)

**Q3. SYN flood는 무엇이고 어떻게 방어하나요?**

- 답변: 완료되지 않는 연결 요청으로 서버의 대기 자원을 고갈시키는 공격이에요. 앞단의 DDoS 방어 서비스나 SYN 프록시로 흡수하고, 서버에서는 SYN Cookies로 상태를 저장하지 않고 응답하며, 재전송 횟수를 조절해요.
- 꼬리 질문: SYN Cookies의 단점은요? (옵션을 담을 자리가 좁고, SYN+ACK를 재전송할 수 없어요.)

**Q4. 서버 지표는 정상인데 사용자가 접속이 느리다고 하면 무엇을 보나요?**

- 답변: 서버의 응답 시간은 accept 이후만 측정하므로, 그 전의 대기를 확인해요. `ss -lnt`의 Recv-Q와 ListenOverflows, 클라이언트 쪽에서 잰 연결 시간을 봐요.
- 꼬리 질문: 정확히 1초씩 늦다면요? (SYN이 버려지고 재전송된 흔적이에요.)

## 19. 참고 자료

2026-12-23에 확인했어요.

- [RFC 4987: TCP SYN Flooding Attacks and Common Mitigations](https://www.rfc-editor.org/rfc/rfc4987.txt): 소진되는 자원과 방어 방법, SYN Cookies의 한계(정보 문서)
- [Linux 6.18 ip-sysctl](https://raw.githubusercontent.com/torvalds/linux/v6.18/Documentation/networking/ip-sysctl.rst): `somaxconn`, `tcp_max_syn_backlog`, `tcp_syncookies`, `tcp_abort_on_overflow`
- [Linux 6.18 net/ipv4/tcp_input.c](https://raw.githubusercontent.com/torvalds/linux/v6.18/net/ipv4/tcp_input.c): SYN을 받을 때의 한도 검사와 쿠키 전환
- [Linux 6.18 net/ipv4/syncookies.c](https://raw.githubusercontent.com/torvalds/linux/v6.18/net/ipv4/syncookies.c): MSS 표와 타임스탬프에 옵션을 담는 방법
- [ServerSocket (Java SE 25)](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/net/ServerSocket.html): backlog 기본값 50, 뜻은 구현에 따라 다르다는 설명
- [Tomcat 11 HTTP Connector](https://tomcat.apache.org/tomcat-11.0-doc/config/http.html): `acceptCount` 100, `maxConnections` 8192
- [nginx ngx_http_core_module](https://nginx.org/en/docs/http/ngx_http_core_module.html): `listen`의 `backlog` 기본값
- `_examples/09-13/Backlog.java`: Accept Queue 넘침(직접 실행)
