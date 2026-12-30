---
id: "17-11"
title: "macOS와 다른 운영체제의 차이"
part: "17 소켓과 운영체제 네트워크"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Linux 6.18, JDK 25"
tags: [network]
aliases: [macOS 네트워크, kqueue, IOCP, BSD, WinSock, Docker Desktop 네트워크, 오류 번호, errno]
---

# 17-11. macOS와 다른 운영체제의 차이

**내 맥에서는 되는데 서버에서는 왜 다르게 움직일까요?**

> **한 문장 답**: 소켓을 쓰는 방법은 거의 같지만, **기본값과 도구와 오류 번호**가 운영체제마다 다르거든요. 서버가 리눅스라면 리눅스에서 확인해야 해요.

![[네트워크_17-11_대표.svg]]

**기억할 세 줄**

1. 자바 코드는 그대로 돌아요. 달라지는 것은 **한계와 숫자**예요.
2. 맥의 Docker는 **리눅스 가상 머신** 안에서 돌아요. 컨테이너의 IP로는 맥에서 못 붙어요.
3. 오류는 번호가 아니라 **이름**으로 찾아요.

## 0. 학습 정보

- **목표**
  - 맥에서 본 결과가 서버에서도 맞는지 판단해요.
  - 리눅스 명령을 맥과 윈도우의 명령으로 바꿔 써요.
  - 맥의 Docker에서 컨테이너에 닿는 길을 설명해요.
- **선행 지식**: [[17-06_입출력_다중화와_epoll|17-06 입출력 다중화와 epoll]], [[17-10_연결_한계와_커널_설정|17-10 연결 한계와 커널 설정]]
- **난이도**: 쉬움
- **관련 장**: [[00-04_네트워크_실습_환경_준비|00-04 네트워크 실습 환경 준비]], [[08-05_포트_바인딩과_재사용|08-05 포트 바인딩과 재사용]], [[24-04_ss와_netstat와_lsof|24-04 ss와 netstat와 lsof]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 운영체제마다 다른 기본값 | 3 | 3 | 3 | 2 | 3 |
| 맥의 Docker 구조 | 2 | 5 | 3 | 2 | 4 |
| 명령과 오류 번호 | 1 | 4 | 3 | 1 | 4 |

## 1. 한 문장 정의

**운영체제의 네트워크 차이는** 같은 TCP/IP 약속을 지키면서도 **커널이 정하는 부분**, 곧 이벤트 알림 방식, 한도의 기본값, 진단 도구가 서로 다른 것을 말해요.

## 2. 쉽게 이해하기

> [!tip] 비유: 나라마다 다른 도로
> - 자동차(자바 코드)는 어디서나 달려요. 신호등의 뜻(TCP)도 같아요.
> - 제한 속도(기본값)와 표지판의 글(명령, 오류 번호)이 달라요.

**비유와 다른 점**은 내 차 안에 다른 나라가 들어올 수 있다는 거예요. 맥에서 Docker를 켜면 맥 안에 리눅스가 하나 더 생겨요. 그 안에서는 리눅스의 규칙을 따라요.

## 3. 등장 배경

소켓은 BSD라는 유닉스에서 나왔고, 맥의 커널은 그 BSD의 네트워크 코드를 물려받았어요. 리눅스는 같은 사용법에 맞춰 **새로** 만들었어요. 윈도우는 비슷한 이름의 WinSock을 따로 만들었어요. 그래서 `socket`, `bind`, `connect`는 셋 다 있지만 그 밖의 것은 갈라졌어요.

## 4. 핵심 개념

### 4.1 자바가 차이를 대신 메워요

`Selector`를 열면 JDK가 운영체제에 맞는 것을 골라요. 코드는 한 줄도 안 바뀌어요.

| 운영체제 | JDK 25가 고르는 것 | 속의 도구 |
|---|---|---|
| 리눅스 | `EPollSelectorProvider` | epoll |
| 맥 | `KQueueSelectorProvider` | kqueue |
| 윈도우 | `WEPollSelectorProvider` | IOCP의 장치로 epoll을 흉내 낸 wepoll |

**자바가 못 메우는 것은** 한도와 시간이에요. 받는 줄의 길이, 포트의 개수, TIME_WAIT의 시간은 커널의 것이에요.

### 4.2 맥의 Docker는 리눅스예요

![[네트워크_17-11_가상_머신.svg]]

컨테이너는 리눅스 커널의 기능이라 맥에서 바로 못 돌아요. Docker Desktop이 가상 머신을 켜고 그 안에서 돌려요. 그래서 이 시리즈의 실습은 맥에서도 **리눅스의 결과**가 나와요.

컨테이너의 IP는 가상 머신 안에만 있어요. 맥에서는 `-p`로 연 포트로만 닿아요. 거꾸로 컨테이너에서 맥의 프로그램을 부를 때는 `host.docker.internal`이라는 이름을 써요.

### 4.3 오류의 번호가 달라요

| 이름 | 뜻 | 리눅스 | 맥 | 윈도우 |
|---|---|---:|---:|---:|
| `EADDRINUSE` | 이미 쓰는 주소 | 98 | 48 | 10048 |
| `EADDRNOTAVAIL` | 쓸 수 없는 주소 | 99 | 49 | 10049 |
| `ECONNRESET` | 상대가 끊음 | 104 | 54 | 10054 |
| `ETIMEDOUT` | 시간 초과 | 110 | 60 | 10060 |
| `ECONNREFUSED` | 거부됨 | 111 | 61 | 10061 |
| `EHOSTUNREACH` | 길이 없음 | 113 | 65 | 10065 |

로그에 `[Errno 48]`만 있으면 맥에서 난 `Address already in use`예요. 리눅스의 48번을 찾으면 엉뚱한 뜻이 나와요.

### 4.4 같은 부하인데 맥에서만, 서버에서만 터져요

![[네트워크_17-11_초당_연결.svg]]

끝난 연결의 포트는 TIME_WAIT 동안 못 써요. 포트의 개수를 그 시간으로 나눈 값이에요.

| 운영체제 | 포트 | 묶이는 시간 | 어디서 확인했나 |
|---|---:|---:|---|
| 리눅스 | 28,232 | 60초 | 커널 소스와 실습 |
| 맥 | 16,384 | 30초 | xnu 소스의 MSL 15초 × 2 |
| 윈도우 | 16,384 | 240초 | Microsoft 문서의 기본값 |

받는 줄의 상한도 맥은 128, 리눅스는 4,096이에요. 부하 테스트를 맥에서 하면 **서버가 아니라 내 맥의 한도**를 재기 쉬워요.

## 5. 내부 구조

| 항목 | 리눅스 | 맥 | 윈도우 |
|---|---|---|---|
| 많은 소켓 지켜보기 | epoll | kqueue | IOCP |
| 완료를 알리는 방식 | io_uring | 없음 | IOCP |
| 받는 줄의 상한 | 4,096 | 128 | 문서에 숫자가 없음 |
| 새 프로세스의 FD | 1,024부터 | 256부터 | 세는 방식이 다름 |
| 설정을 보는 곳 | `/proc/sys`, `sysctl` | `sysctl` | `netsh`, PowerShell |
| `sendfile`의 순서 | 받는 쪽, 파일 | 파일, 받는 쪽 | `TransmitFile` |

**kqueue는** 맥과 FreeBSD의 알림 도구예요. 소켓뿐 아니라 파일의 변화, 타이머, 프로세스의 종료도 한곳에서 들어요.

> [!note]- 더 깊이: `SO_REUSEADDR`의 뜻이 윈도우에서는 달라요
> 리눅스와 맥에서는 TIME_WAIT가 남은 포트를 다시 열게 해 줘요. 누가 듣고 있는 포트는 못 뺏어요.
> 윈도우에서는 **다른 프로그램이 쓰는 포트에도 억지로** 붙을 수 있게 해요. 어느 쪽이 손님을 받을지 정해지지 않아요. 그래서 Microsoft는 서버에 `SO_EXCLUSIVEADDRUSE`를 켜라고 해요.

## 6. 내부 동작 원리

맥의 터미널에서 `curl localhost:8080`을 하면 컨테이너까지 이렇게 가요.

1. `docker run -p 8080:8080`을 하면 Docker Desktop의 프로그램이 **맥의** 8080을 열어요.
2. `curl`은 맥의 커널에서 그 프로그램에 연결돼요.
3. 그 프로그램이 내용을 가상 머신 안으로 넘겨요.
4. 가상 머신의 리눅스가 컨테이너의 주소로 보내요.
5. 컨테이너의 앱은 손님의 주소를 맥이 아니라 **중간의 주소**로 봐요.

연결이 중간에서 한 번 끊겼다 이어지니, 맥에서 `tcpdump`를 해도 컨테이너가 받은 패킷과 똑같지 않아요. 컨테이너의 패킷은 **컨테이너 안에서** 잡아요.

## 7. 시각화

```mermaid
flowchart TB
    Q{"무엇이 궁금한가요?"}
    Q -->|"내 코드가 맞는지"| A["맥에서 바로 실행"]
    Q -->|"한도, 시간, 성능"| B["리눅스 컨테이너 안에서"]
    Q -->|"서버의 커널 설정"| C["진짜 서버나 노드에서"]
    B --> D["가상 머신의 값이에요<br>서버와 다를 수 있어요"]
```

## 8. 실제 데이터 예시

`Here.java`를 리눅스 컨테이너에서 돌린 결과예요. 같은 파일을 맥에서 `java Here.java`로 돌리면 줄마다 견줄 수 있어요.

```text
운영체제     Linux 6.18.44-fc-v5705
지켜보는 도구 EPollSelectorProvider
임시 포트    32771에서 60998 사이(3,000번 받아 봤어요)
받는 줄      4097명까지, 그다음은 Connect timed out
닫힌 문      Connection refused
```

**계산**: 맥의 임시 포트는 49152에서 65535까지예요. 65,535 − 49,152 + 1 = 16,384개이고, 30초로 나누면 초당 546개예요. 윈도우는 개수가 같아도 240초라서 68개예요.

## 9. 실제 코드 및 설정 예시

**명령: 같은 일을 하는 명령들.** 맥과 윈도우의 것은 문서로만 확인했어요.

| 하고 싶은 일 | 리눅스 | 맥 |
|---|---|---|
| 8080을 여는 프로그램 | `ss -ltnp` | `lsof -nP -iTCP:8080 -sTCP:LISTEN` |
| 모든 TCP 연결 | `ss -tan` | `netstat -an -p tcp` |
| 내 IP 주소 | `ip addr` | `ifconfig` |
| 그 주소로 가는 길 | `ip route get 주소` | `route -n get 주소` |
| DNS 설정 | `resolvectl status` | `scutil --dns` |

| 윈도우에서 하고 싶은 일 | 명령(PowerShell) |
|---|---|
| 포트를 여는 프로그램의 번호 | `netstat -ano` |
| 모든 TCP 연결 | `Get-NetTCPConnection` |
| 내 IP 주소와 DNS 설정 | `ipconfig /all` |
| 거쳐 가는 곳 | `tracert 주소` |
| 임시 포트 범위 | `netsh int ipv4 show dynamicport tcp` |

`tracert`는 ICMP로, 맥과 리눅스의 `traceroute`는 기본으로 UDP로 알아봐요. 방화벽이 한쪽만 막으면 **결과가 달라요.**

**설정: 어느 운영체제에서나 같은 Compose.** 리눅스에는 `host.docker.internal`이 저절로 없어서 한 줄을 더해요.

```yaml
services:
  shop:
    image: shop
    ports: ["8080:8080"]
    extra_hosts: ["host.docker.internal:host-gateway"]   # 리눅스에서도 되게
```

## 10. 장점과 단점

| 맥에서 개발할 때 좋은 점 | 조심할 점 |
|---|---|
| 자바 코드가 그대로 돌아요 | 한도와 시간이 서버와 달라요 |
| 유닉스 명령이 대부분 있어요 | 이름은 같아도 옵션이 다른 명령이 있어요 |
| Docker로 리눅스를 곁에 둬요 | 가상 머신을 거쳐 느리고, 주소가 달라져요 |

## 11. 관련 기술과 비교

| 기준 | epoll | kqueue | IOCP |
|---|---|---|---|
| 알려 주는 것 | 준비됨 | 준비됨 | 끝남 |
| 한 번에 여러 등록 | 하나씩 | 여러 개를 한 번에 | 소켓마다 연결 |
| 소켓이 아닌 것 | 따로 만든 FD로 | 파일, 타이머, 프로세스 | 파일 |
| 알림을 한 번만 | `EPOLLET` | `EV_CLEAR` | 언제나 한 번 |

IOCP는 끝난 뒤에 알려 줘서 구조가 가장 달라요. 준비와 완료의 차이는 [[17-07_io_uring과_Proactor|17-07 io_uring과 Proactor]]에 있어요.

## 12. 실제 서비스 적용 사례

- **Netty**: 운영체제에 맞는 모듈을 골라 써요. 리눅스용 epoll, 맥용 kqueue가 따로 있어요.
- **CI**: 맥에서 만들고 리눅스 러너에서 시험해요. 포트와 시간에 기대는 시험은 여기서만 깨지기도 해요.
- **부하 테스트**: 리눅스 서버 몇 대에서 쏴요. 노트북 한 대로는 보내는 쪽이 먼저 바닥나요.

## 13. 장애 상황과 해결 방법

### 13.1 맥에서 컨테이너의 IP로 접속이 안 돼요

**상황**: `docker inspect`로 본 172.28.75.10에 맥에서 `curl`을 하면 답이 없어요. 리눅스를 쓰는 동료는 돼요.

**원인**: 그 주소는 가상 머신 안에만 있어요. 맥은 가는 길을 몰라요.

**확인**: 같은 네트워크의 다른 컨테이너에서는 돼요.

**임시 해결**: `docker exec`로 컨테이너 안에서 `curl`해요. **근본 해결**: `-p 8080:8080`으로 열고 `localhost:8080`을 써요. **재발 방지**: 문서와 스크립트에 컨테이너의 IP를 적지 않아요. 이름과 연 포트로 적어요.

### 13.2 맥에서 부하 테스트를 하면 중간부터 모두 실패해요

**상황**: 초당 1,000개씩 새 연결을 만들면 처음 16초는 되다가 `Can't assign requested address`가 쏟아져요.

**원인**: 맥의 임시 포트 16,384개를 다 썼어요. 16,384 ÷ 1,000 = 16.4초예요. 서버의 문제가 아니에요.

**확인**: `netstat -an -p tcp`에서 TIME_WAIT가 16,000개쯤이에요. 서버 쪽 CPU는 한가해요.

**임시 해결**: 연결을 다시 쓰도록 keep-alive를 켜요. **근본 해결**: 서버와 비슷한 리눅스에서, 여러 대로 나눠 쏴요. **재발 방지**: 부하 도구의 오류와 서버의 오류를 나눠서 봐요.

### 13.3 CI에서만 `Address already in use`예요

**상황**: 맥에서는 늘 통과하는 시험이 리눅스 CI에서 가끔 깨져요. 시험은 40000번 포트를 고정해 써요.

**원인**: 40000은 리눅스의 임시 포트 범위(32768에서 60999) **안**이에요. 다른 연결이 우연히 먼저 받아 갔어요. 맥의 범위는 49152부터라 안 겹쳐요.

**확인**: 실패한 순간 `ss -tan`에 40000을 쓰는 다른 연결이 있어요.

**임시 해결**: 32768보다 작은 번호로 바꿔요. **근본 해결**: 0번으로 열어 빈 포트를 받아 써요. 스프링 부트는 `webEnvironment = RANDOM_PORT`예요. **재발 방지**: 시험에 포트를 고정하지 않아요.

## 14. 자주 하는 오해

- **"맥도 유닉스니까 리눅스와 같다."** 명령은 비슷해도 커널이 달라요. `/proc`도 `ss`도 없어요.
- **"맥의 Docker에서 잰 성능이 서버의 성능이다."** 가상 머신과 포트를 넘겨주는 프로그램을 거친 값이에요.
- **"맥에서 `sysctl`을 바꾸면 컨테이너에도 먹는다."** 맥의 커널과 가상 머신의 커널은 다른 것이에요.
- **"`host.docker.internal`은 어디서나 된다."** Docker Desktop이 넣어 주는 이름이에요. 리눅스 서버에는 직접 적어야 해요.

## 15. 실습

**환경**: Docker. [[17-01_사용자_공간과_커널_공간|17-01 사용자 공간과 커널 공간]]의 상자를 써요. 맥이나 윈도우에 JDK 25가 있으면 바깥에서도 돌려 견줘요.

**준비: 상자를 켜요.**

```bash
cd _examples/17-01 && . ./lib.sh && up
```

**리눅스의 값: epoll, 32768에서 60999 사이의 포트, 받는 줄 4,097명이에요.**

```bash
box java /ex/17-11/Here.java
```

**내 컴퓨터의 값: 맥이면 `KQueueSelectorProvider`와 49152부터의 포트가 나와야 해요.** 맥에서 직접 돌려 보지는 못했어요. 위와 다른 줄을 찾아보세요.

```bash
java ../17-11/Here.java
```

**오류 번호: 리눅스의 연결 거부는 111이에요.** 맥의 터미널에서 `box`를 빼고 돌리면 61이에요.

```bash
box python3 -c "import errno; print(errno.ECONNREFUSED)"
```

**정리**: `down`

## 16. 핵심 요약

- 소켓의 사용법은 같고 기본값, 도구, 오류 번호가 달라요.
- 맥의 Docker는 리눅스 가상 머신 안이라 컨테이너의 IP로 못 닿아요.
- 한도와 성능은 서버와 같은 운영체제에서 재요.

- 실무에서 특히: 시험에 고정 포트를 쓰지 않아요.
- 면접에서 특히: epoll, kqueue는 준비를, IOCP는 완료를 알려요.
- 장애 분석에서 특히: 오류 번호를 볼 때 어느 운영체제의 로그인지 먼저 봐요.

## 17. 이해도 검증

1. **(객관식)** 맥에서 `Selector`를 열면 JDK가 속에서 쓰는 도구는?
   ① epoll ② kqueue ③ IOCP ④ io_uring
2. **(단답형)** Docker Desktop의 컨테이너에서 맥의 프로그램을 부를 때 쓰는 이름은?
3. **(단답형)** 맥에서 8080을 열고 있는 프로그램을 찾는 명령은?
4. **(계산)** 임시 포트 16,384개, TIME_WAIT 30초인 맥에서 같은 상대에게 초당 800개씩 새 연결을 만들면 몇 초 뒤에 바닥나나요?
5. **(계산)** 리눅스에서 TIME_WAIT 60초일 때 초당 400개를 계속 만들면 포트는 몇 개가 묶이나요? 바닥나나요?
6. **(서술형)** 맥에서 컨테이너의 IP로 접속이 안 되는 까닭은?
7. **(동작 원리)** `curl localhost:8080`이 맥에서 컨테이너까지 가는 길을 적어 보세요.
8. **(장애 분석)** 로그에 `OSError: [Errno 54]`만 있어요. 무엇을 뜻하고, 어느 운영체제인가요?
9. **(설계)** 팀에 맥, 윈도우, 리눅스 사용자가 섞여 있어요. 모두 같은 결과를 보게 개발 환경을 어떻게 정하나요?

> [!success]- 정답과 해설
> 1. **맥의 도구**: kqueue예요.
> 2. **맥을 부르는 이름**: `host.docker.internal`이에요.
> 3. **프로그램 찾기**: `lsof -nP -iTCP:8080 -sTCP:LISTEN`이에요.
> 4. **바닥나는 때**: 16,384 ÷ 800 = 20.5초예요. 30초가 지나야 처음 것이 돌아오니 그 전에 바닥나요.
> 5. **묶이는 포트**: 400 × 60 = 24,000개예요. 28,232개보다 적어서 버텨요.
> 6. **못 닿는 까닭**: 컨테이너의 네트워크는 Docker Desktop의 리눅스 가상 머신 안에 있어요. 맥의 라우팅 표에는 그 주소로 가는 길이 없어요.
> 7. **컨테이너까지의 길**: 맥의 8080을 연 Docker Desktop이 연결을 받아요. 내용을 가상 머신으로 넘기고, 그 안의 리눅스가 컨테이너의 8080으로 보내요.
> 8. **54번**: 맥의 `ECONNRESET`이에요. 상대가 연결을 강제로 끊었어요. 리눅스라면 104예요.
> 9. **섞인 팀의 환경**: DB와 캐시는 Compose로 띄우고 연 포트로만 붙어요. `host.docker.internal`은 `extra_hosts`로 어디서나 되게 해요. 포트에 기대는 시험은 빈 포트를 받아 쓰고, 합치기 전에 리눅스 CI를 꼭 통과하게 해요. 성능은 서버와 같은 환경에서만 재요.

## 18. 예상 기술 면접 질문

**Q1. epoll, kqueue, IOCP의 차이는 무엇인가요?**

- 답변: epoll은 리눅스, kqueue는 맥과 FreeBSD의 것이고 둘 다 준비됐다고 알려 줘요. kqueue는 파일의 변화와 타이머까지 한곳에서 들어요. IOCP는 윈도우의 것이고 다 읽었다고 알려 줘요. 자바는 `Selector`로 이 차이를 가려 줘요.
- 꼬리 질문: 자바는 윈도우에서 어떻게 준비를 알려 주나요? (JDK 17부터 wepoll이라는 방식으로 epoll처럼 보이게 해요.)

**Q2. 로컬에서는 되는데 서버에서 안 되면 네트워크에서 무엇을 의심하나요?**

- 답변: 로컬의 `localhost`가 서버에서는 다른 곳을 가리키는지, 연 포트와 방화벽이 다른지 봐요. 운영체제의 한도도 봐요. 포트 범위, 받는 줄, FD가 달라요. 컨테이너라면 맥에서는 가상 머신을 거친다는 점도 달라요.
- 꼬리 질문: 어떻게 줄이나요? (같은 이미지로 돌리고, 리눅스 CI에서 시험하고, 고정 포트를 쓰지 않아요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 리눅스의 값은 직접 봤어요. **맥과 윈도우에서는 돌려 보지 못했고**, 소스와 공식 문서의 값이에요. 버전에 따라 다를 수 있으니 위의 명령으로 확인하세요.

- [Apple xnu: errno.h](https://github.com/apple-oss-distributions/xnu/blob/main/bsd/sys/errno.h): 맥의 오류 번호
- [Apple xnu: in.h](https://github.com/apple-oss-distributions/xnu/blob/main/bsd/netinet/in.h): 임시 포트 49152~65535
- [Apple xnu: tcp_timer.h](https://github.com/apple-oss-distributions/xnu/blob/main/bsd/netinet/tcp_timer.h): MSL 15초
- [Apple xnu: socket.h](https://github.com/apple-oss-distributions/xnu/blob/main/bsd/sys/socket.h): `SOMAXCONN` 128
- [Apple xnu: param.h](https://github.com/apple-oss-distributions/xnu/blob/main/bsd/sys/param.h): `NOFILE` 256
- [Apple xnu: kqueue(2)](https://github.com/apple-oss-distributions/xnu/blob/main/bsd/man/man2/kqueue.2): 들을 수 있는 것, `EV_CLEAR`
- [Apple network_cmds: traceroute(8)](https://github.com/apple-oss-distributions/network_cmds/blob/main/traceroute.tproj/traceroute.8): 보내는 방식
- [OpenJDK 25: 운영체제별 DefaultSelectorProvider](https://github.com/openjdk/jdk/tree/jdk-25+36/src/java.base): 고르는 도구
- [Microsoft: 임시 포트 범위](https://learn.microsoft.com/en-us/troubleshoot/windows-server/networking/default-dynamic-port-range-tcpip-chang): 49152~65535
- [Microsoft: 포트 고갈 문제 해결](https://learn.microsoft.com/en-us/troubleshoot/windows-client/networking/tcp-ip-port-exhaustion-troubleshooting): 4분
- [Microsoft: SO_REUSEADDR와 SO_EXCLUSIVEADDRUSE](https://learn.microsoft.com/en-us/windows/win32/winsock/using-so-reuseaddr-and-so-exclusiveaddruse): 윈도우에서의 뜻
- [Microsoft: tracert](https://learn.microsoft.com/en-us/windows-server/administration/windows-commands/tracert): ICMP를 씀
- [Docker: Networking how-tos on Docker Desktop](https://docs.docker.com/desktop/features/networking/networking-how-tos/): 컨테이너의 IP로 못 닿음, `host.docker.internal`
- [Docker CLI: docker container run](https://github.com/docker/cli/blob/master/docs/reference/commandline/container_run.md): `host-gateway`
