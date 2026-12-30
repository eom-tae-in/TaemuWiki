---
id: 30-11
title: 장애 Address Already in Use
part: "30 네트워크 장애 분석과 트러블슈팅"
status: 초안
verified: 2026-12-25
lab: true
tags: [network]
aliases: [Address already in use, BindException, EADDRINUSE, Port 8080 was already in use, ip_local_reserved_ports]
---

# 30-11. 장애 Address Already in Use

**포트 40000을 쓰는 프로그램을 찾아도 없는데, 왜 "이미 쓰고 있다"고 할까요?**

> **한 문장 답**: 듣는 프로그램이 아니라 **내 서버가 바깥으로 나갈 때 쓴 연결**이 그 포트를 잡고 있기 때문이에요.

![[네트워크_30-11_대표.svg]]

**기억할 세 줄**

1. `ss -ltnp`는 듣는 것만 보여 줘요. `ss -tanp`까지 봐요.
2. 서버의 포트는 **32768보다 작게** 정해요.
3. 옛 프로그램이 끝난 것을 확인하고 새것을 켜요.

## 0. 학습 정보

- **목표**: 포트를 잡은 것을 찾고, 가끔만 나는 충돌을 없애요.
- **선행 지식**: [[08-01_전송_계층과_포트_번호|08-01 전송 계층과 포트 번호]], [[08-06_임시_포트와_포트_고갈|08-06 임시 포트와 포트 고갈]]
- **난이도**: 쉬움
- **관련 장**: [[09-07_TIME_WAIT와_CLOSE_WAIT|09-07 TIME_WAIT와 CLOSE_WAIT]], [[24-04_ss와_netstat와_lsof|24-04 ss와 netstat와 lsof]], [[30-12_장애_Cannot_Assign_Requested_Address|30-12 장애 Cannot Assign Requested Address]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:---:|:---:|:---:|:---:|:---:|
| 바인딩 충돌 | 3 | 5 | 4 | 3 | 4 |

## 1. 한 문장 정의

**Address Already in Use**는 프로그램이 문을 열려는 주소와 포트를 다른 것이 이미 잡고 있어서 못 여는 장애예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 주차 자리
> 내 자리 7번에 차가 서 있어요. 옆집 차일 수도, 어제 빌려준 손님의 차일 수도, 방금 나간 차가 아직 정산 중일 수도 있어요.

**비유와 다른 점**: 주차장은 자리마다 주인이 있어요. 컴퓨터의 32768번부터 60999번까지는 **나가는 연결이 아무 데나** 서요. 내 자리로 적어 두지 않으면요.

## 4. 핵심 개념

### 4.1 발생 상황

관리용 서버의 포트를 40000으로 정했어요. 배포 100번 가운데 한두 번 "이미 쓰고 있다"며 안 켜져요. 다시 배포하면 돼서 몇 달을 그냥 넘겼어요.

### 4.2 누가 무엇을 보나요

| 누가 | 보는 것 |
|---|---|
| 손님 | 대개 몰라요. 옛 판이 계속 받아요. 한꺼번에 바꾸면 전부 안 돼요 |
| 앱 | 켜지자마자 꺼져요 |
| 배포 담당 | "다시 하니 됐어요" |

### 4.3 예상 로그

```text
java.net.BindException: Address already in use

스프링 부트
  Web server failed to start. Port 40000 was already in use.
```

`BindException`은 세 가지 글로 나와요. **예외의 이름이 같아도 까닭이 달라요.**

| 글 | 뜻 |
|---|---|
| `Address already in use` | 누가 잡고 있어요 |
| `Permission denied` | 1024보다 작은 포트를 보통 사용자가 열었어요 |
| `Cannot assign requested address` | 내 서버에 없는 주소로 열었어요([[30-12_장애_Cannot_Assign_Requested_Address\|30-12 장애 Cannot Assign Requested Address]]) |

### 4.4 원인은 하나가 아니에요

![[네트워크_30-11_범위.svg]]

| 원인 | 왜 | 단서 |
|---|---|---|
| 옛 프로그램이 안 끝남 | 마무리하는 중이거나 멈췄어요 | `ss -ltnp`에 자바가 보여요 |
| 다른 프로그램 | 개발용 서버, 다른 컨테이너 | `ss -ltnp`에 다른 이름 |
| 나가는 연결 | 커널이 골라 준 번호와 겹쳤어요 | `ss -ltnp`는 비고 `ss -tanp`에 `ESTAB` |
| 끊긴 뒤 60초 | 옵션을 안 쓴 서버가 먼저 끊었어요 | `TIME-WAIT` |
| 더 넓은 주소로 엶 | `127.0.0.1:8080`이 있으면 `0.0.0.0:8080`은 못 열어요 | 주소가 다른 같은 포트 |

자바의 서버 소켓은 Linux에서 다시 쓰기 옵션(`SO_REUSEADDR`)이 켜져 있어서 끊긴 뒤의 60초에는 잘 안 걸려요. 옵션 없이 만든 파이썬, C 프로그램에서 흔해요.

> [!note]- 더 깊이: 옵션은 두 번 다 켜야 해요
> Linux는 남아 있는 연결을 만든 옛 서버와 새 서버가 **모두** `SO_REUSEADDR`을 켰을 때만 허락해요. 실습에서 옛 서버가 옵션 없이 떴다면, 새것이 켜도 60초 동안 실패했어요. 옵션을 넣은 배포의 **첫 번째**는 여전히 실패할 수 있어요.

## 6. 내부 동작 원리

### 6.1 먼저 볼 것

1. 늘 실패하는지, 가끔인지 봐요. 가끔이면 나가는 연결이에요.
2. 포트가 32768보다 큰지 봐요.
3. 옛 프로그램이 정말 끝났는지 봐요.

### 6.2 명령과 지표

| 확인 | 명령 |
|---|---|
| 듣는 것 | `ss -ltnp 'sport = :40000'` |
| 상태와 상관없이 모두 | `ss -tanp 'sport = :40000'` |
| 컨테이너가 연 것 | `docker ps --filter publish=40000` |
| 나가는 포트의 범위 | `sysctl net.ipv4.ip_local_port_range` |

실패하고 나서 보면 이미 풀려 있을 때가 많아요. **켜는 스크립트가 실패한 그 순간에** `ss -tanp`를 남기게 해요.

**지표**: 배포에서 켜지다 꺼진 횟수, 컨테이너의 재시작 수예요.

### 6.3 좁혀 가기

1. 가끔만 나요. 다른 서버 프로그램이면 늘 나야 해요.
2. 실패할 때 남긴 `ss -ltnp`는 비었어요.
3. 같은 때의 `ss -tanp`에 `10.0.10.87:40000 → 198.51.100.77:8080 ESTAB`이 있어요.
4. 결제사를 부른 연결이 40000번을 받아 간 거예요. 포트를 9090으로 옮기니 사라져요.

## 7. 시각화

**잡고 있는 것 찾기**

```mermaid
flowchart TB
    A{"ss -ltnp에<br/>보이나요?"}
    A -- 예 --> B{"내 앱의<br/>옛 판인가요?"}
    A -- 아니요 --> C{"ss -tanp의<br/>상태는?"}
    B -- 예 --> D["끝날 때까지 기다려요<br/>멈췄으면 까닭을 남겨요"]
    B -- 아니요 --> E["포트를 나눠요"]
    C -- ESTAB --> F["나가는 연결<br/>포트를 옮기거나 예약해요"]
    C -- "TIME-WAIT" --> G["SO_REUSEADDR"]
```

## 13. 장애 상황과 해결 방법

### 13.1 지금 할 일

- 옛 프로그램이면 정상 종료(`kill`)를 보내고 기다려요. 안 끝나면 스레드 덤프를 남기고 강제로 꺼요.
- 나가는 연결이면 다시 켜 보면 대개 풀려요. 근본 해결을 꼭 이어서 해요.

### 13.2 근본 해결

- 서버의 포트를 32768보다 작은 것으로 옮겨요.
- 못 옮기면 커널에 예약해요. 나가는 연결이 그 번호를 안 골라요.

```bash
sysctl -w net.ipv4.ip_local_reserved_ports=40000
```

- 앱을 켜고 끄는 일은 systemd나 컨테이너에 맡겨요. 앞의 것이 끝나야 다음을 켜 줘요.

### 13.3 다시 안 나게

- 회사에서 쓰는 포트를 표로 적고, 32768 이상은 검토에서 막아요.
- 켜지기에 실패하면 자동으로 `ss -tanp`를 남겨요.

### 13.4 하면 안 되는 것

| 하기 쉬운 것 | 왜 안 되나 |
|---|---|
| 그 포트를 쓰는 것을 바로 `kill -9` | 나가는 연결이면 **부르던 앱**이 죽어요 |
| `SO_REUSEPORT`를 켜요 | 옛것과 새것이 함께 떠서 요청을 나눠 받아요. 고장이 숨어요 |
| 실패하면 끝없이 다시 켜요 | 옛것이 멈춘 것이면 영원히 안 풀려요 |

## 14. 자주 하는 오해

- **"`lsof -i :8080`에 없으니 비었어요."** 다른 사용자의 프로그램은 관리자 권한이 없으면 안 보여요. `TIME-WAIT`는 프로그램이 없어서 `ss`에만 보여요.
- **"포트는 하나에 하나예요."** 주소가 다르면 같은 포트를 함께 쓸 수 있어요. `127.0.0.1:8080`과 `10.0.10.87:8080`은 함께 열려요.

## 15. 실습

**환경**: [[30-01_네트워크_장애_분석_절차|30-01 네트워크 장애 분석 절차]]의 상자예요.

**준비**

```bash
cd _examples/30-01 && . ./lib.sh && up30; door pay; door app 8080
D="timeout 3 java -cp /tmp/c Door"
```

**다른 프로그램: `0.0.0.0:8080`을 두 번은 못 열어요.**

```bash
on app $D 8080 2>&1 | head -1; on app ss -Hltnp 'sport = :8080'; shut app
```

**주소가 다르면: 함께 열려요.** `0.0.0.0`은 모든 주소라서 안 돼요.

```bash
door app 8080 127.0.0.1
on app $D 8080 10.0.10.87 2>&1 | head -1; on app $D 8080 2>&1 | head -1
```

**나가는 연결: 듣는 것은 없는데 40000을 못 열어요.** 범위를 열 개로 줄여 바로 겹치게 했어요.

```bash
on app sysctl -qw net.ipv4.ip_local_port_range="40000 40009"
bg app java -cp /tmp/c Many 198.51.100.77 8080 n=5 keep=yes say=no hold=5
sleep 2; on app $D 40000 2>&1 | head -1
echo "듣는 것:"; on app ss -Hltnp 'sport = :40000'
echo "모두:"; on app ss -Htanp 'sport = :40000'
```

**예약하면: 나가는 연결이 40005부터 골라요.** 이제 40000을 열 수 있어요.

```bash
up30; door pay; on app sysctl -qw net.ipv4.ip_local_port_range="40000 40009" \
  net.ipv4.ip_local_reserved_ports=40000-40004
on app java -cp /tmp/c Many 198.51.100.77 8080 n=5
on app ss -Htan 'dport = :8080'; on app $D 40000 2>&1 | head -1
```

**끊긴 뒤 60초: 옵션이 없으면 실패, 옵션이 있으면 열려요.**

```bash
bg app python3 /ex/30-11/once.py reuse; sleep 1
on app2 timeout 2 sh -c 'echo hi | nc -w1 10.0.10.87 9000'
on app ss -Htan 'sport = :9000'; on app python3 /ex/30-11/once.py
on app timeout 2 python3 /ex/30-11/once.py reuse
```

**정리**: `down30`

## 16. 핵심 요약

- 잡은 것은 프로그램, 나가는 연결, 방금 끊은 연결의 셋이에요.
- 서버의 포트는 32768보다 작게 정해요.
- 실패한 순간의 `ss -tanp`를 남겨요.

**장애 분석에서 특히**: 가끔만 나면 나가는 연결과 겹친 거예요.

## 17. 이해도 검증

1. **(객관식)** `ss -ltnp`는 비었는데 포트 45000을 못 열어요. 볼 것은? ① DNS ② `ss -tanp`의 `ESTAB` ③ 방화벽 ④ 디스크
2. **(단답형)** Linux가 나가는 연결에 주는 포트의 기본 범위는?
3. **(동작 원리)** `127.0.0.1:8080`이 열려 있으면 `0.0.0.0:8080`을 못 여는 까닭은?
4. **(서술형)** "다시 하니 됐어요"로 넘기면 안 되는 까닭을 쓰세요.
5. **(장애 분석)** 배포 스크립트가 옛 앱에 종료 신호를 보내고 바로 새 앱을 켜요. 가끔 실패해요. 무엇을 고치겠어요?
6. **(응용)** 쿠버네티스에서는 이 장애가 드문 까닭을 쓰세요.

> [!success]- 정답과 해설
> 1. **듣는 것이 없는 45000**: `ss -tanp`의 `ESTAB`이에요. 32768과 60999 사이라 나가는 연결이 잡을 수 있어요.
> 2. **나가는 포트의 범위**: 32768부터 60999까지, 28,232개예요.
> 3. **`0.0.0.0`을 못 여는 까닭**: `0.0.0.0`은 `127.0.0.1`을 포함한 모든 주소예요. 하나라도 잡혀 있으면 겹쳐요.
> 4. **넘기면 안 되는 까닭**: 확률로 나는 고장이라 사라지지 않아요. 서버가 늘고 바깥 호출이 많아지면 더 자주 나요.
> 5. **바로 켜는 스크립트**: 옛 앱이 끝난 것(`ss`에서 사라짐)을 확인한 뒤 켜요. 기다리는 시간에 한도를 두고, 넘으면 덤프를 남겨요.
> 6. **쿠버네티스에서 드문 까닭**: Pod마다 자기 네트워크와 포트를 가져서 같은 8080끼리 안 부딪혀요. `hostNetwork`나 `hostPort`를 쓰면 다시 생겨요.

## 18. 예상 기술 면접 질문

**Q1. 포트 충돌이 났는데 그 포트를 듣는 프로세스가 없어요. 왜 그런가요?**

- 답변: 나가는 연결이 임시 포트로 그 번호를 쓰고 있을 수 있어요. `ss -tanp`로 `ESTAB`과 `TIME-WAIT`까지 봐요. 서버의 포트를 32768 아래로 옮기거나 `ip_local_reserved_ports`에 넣어요.
- 꼬리 질문: TIME_WAIT라면 어떻게 하나요? (`SO_REUSEADDR`을 켜요. 자바는 Linux에서 켜져 있어요)

## 19. 참고 자료

2026-12-25에 확인했어요. 충돌은 모두 실습 상자(Linux 6.18, JDK 25)에서 만들어 봤어요. 스프링 부트의 글은 소스에 적힌 문장이에요. 발생 상황은 설명을 위해 만든 이야기예요.

- [bind(2)](https://www.man7.org/linux/man-pages/man2/bind.2.html): `EADDRINUSE`, `EACCES`, `EADDRNOTAVAIL`의 뜻
- [socket(7)](https://man7.org/linux/man-pages/man7/socket.7.html): `SO_REUSEADDR`과 `SO_REUSEPORT`
- [Linux 6.18 ip-sysctl](https://raw.githubusercontent.com/torvalds/linux/v6.18/Documentation/networking/ip-sysctl.rst): `ip_local_port_range`의 기본값, `ip_local_reserved_ports`
- [Spring Boot 4.0 소스: PortInUseFailureAnalyzer](https://raw.githubusercontent.com/spring-projects/spring-boot/v4.0.0/module/spring-boot-web-server/src/main/java/org/springframework/boot/web/server/PortInUseFailureAnalyzer.java): 켜지다 실패할 때의 문장
