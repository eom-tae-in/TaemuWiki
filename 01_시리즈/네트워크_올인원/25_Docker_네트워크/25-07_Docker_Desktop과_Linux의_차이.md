---
id: "25-07"
title: "Docker Desktop과 Linux의 차이"
part: "25 Docker 네트워크"
status: 초안
verified: 2026-12-25
lab: "Docker Desktop의 구조는 문서로 확인. 실습은 Linux 상자에서 구조만 흉내"
tags: [network]
aliases: [맥에서 도커 네트워크, docker0이 없어요, com.docker.backend, 192.168.65, Docker Desktop host network]
---

# 25-07. Docker Desktop과 Linux의 차이

**맥에서는 잘 되던 Compose 파일을 Linux 서버에 올렸더니 컨테이너가 서버의 DB에 못 붙어요. 파일은 똑같아요. 무엇이 다를까요?**

> **한 문장 답**: 맥의 Docker는 **숨은 Linux 컴퓨터** 안에서 돌고, 맥과 그 사이를 Docker의 프로그램이 이어 줘요. 서버에는 그 프로그램이 없어요.

![[네트워크_25-07_대표.svg]]

**기억할 세 줄**

1. 맥에는 `docker0`도 컨테이너로 가는 길도 없어요. `-p`로 연 문으로만 들어가요.
2. `host.docker.internal`은 맥에서 저절로 되고, Linux에서는 적어 줘야 해요.
3. 맥에서 되는 것이 서버에서도 되는지는 **Linux에서** 확인해요.

## 0. 학습 정보

- **목표**
  - 맥과 윈도우의 Docker가 네트워크를 잇는 방법을 설명해요.
  - 맥에서만 되는 것과 Linux에서만 되는 것을 구분해요.
  - 양쪽에서 모두 도는 Compose 파일을 써요.
- **선행 지식**: [[17-11_macOS와_다른_운영체제의_차이|17-11 macOS와 다른 운영체제의 차이]], [[25-03_포트_매핑과_Docker_NAT|25-03 포트 매핑과 Docker NAT]], [[25-04_컨테이너의_localhost|25-04 컨테이너의 localhost]]
- **난이도**: 보통
- **관련 장**: [[00-04_네트워크_실습_환경_준비|00-04 네트워크 실습 환경 준비]], [[25-09_컨테이너_네트워크_장애_분석|25-09 컨테이너 네트워크 장애 분석]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 가상 머신과 이어 주는 프로그램 | 3 | 4 | 3 | 2 | 3 |
| 맥에서만 되는 것 | 1 | 5 | 4 | 2 | 5 |
| 양쪽에서 도는 설정 | 1 | 5 | 4 | 1 | 4 |

## 1. 한 문장 정의

- **Docker Desktop은** 맥과 윈도우에서 가상 머신을 켜고 그 안에 Docker를 돌려 주는 프로그램이에요.
- **com.docker.backend는** 맥과 가상 머신 사이에서 연결을 받아 넘기는 Docker Desktop의 프로그램이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 해외 호텔의 통역 안내원
> 손님은 자기 말로 안내원에게 부탁해요. 안내원이 호텔 직원에게 다시 말해 줘요. 손님은 호텔 안의 내선 번호를 몰라도 되고, 직접 걸 수도 없어요.

**비유와 다른 점**: 안내원은 뜻을 옮겨요. Docker의 프로그램은 내용을 안 바꾸고 **연결만 둘로 나눠요.** 바뀌는 것은 상대방에게 보이는 주소예요.

## 3. 등장 배경

컨테이너는 Linux 커널의 기능이에요. 맥과 윈도우에는 그 커널이 없어서 Linux 가상 머신이 필요해요([[17-11_macOS와_다른_운영체제의_차이|17-11 macOS와 다른 운영체제의 차이]]).

가상 머신을 보통의 방법으로 망에 붙이면 문제가 생겼어요. 회사의 VPN이나 보안 프로그램이 **모르는 컴퓨터**의 통신으로 보고 막았어요. 그래서 가상 머신의 통신을 맥의 **보통 프로그램이 하는 통신**으로 바꿔 내보내요.

## 4. 핵심 개념

### 4.1 연결이 둘로 나뉘어요

맥에서 `localhost:8080`을 부르면 `com.docker.backend`가 연결을 받아요. 가상 머신 안에서 컨테이너로 **새 연결**을 맺고 글자를 옮겨요. 두 쪽은 주소로 이어져 있지 않고 메모리로 주고받아요.

여기서 세 가지가 나와요.

| 결과 | 까닭 |
|---|---|
| 앱의 로그에 **진짜 손님의 주소가 없어요** | 앱이 본 연결은 가상 머신 안에서 새로 맺은 것 |
| 맥의 방화벽은 `com.docker.backend`를 봐요 | 바깥과 말하는 것이 그 프로그램 |
| 앱이 죽어도 포트는 열려 보일 수 있어요 | 먼저 받는 것이 그 프로그램 |

접속 제한이나 접속한 나라를 보는 기능은 맥에서 시험해도 맞는지 알 수 없어요.

### 4.2 맥에는 컨테이너로 가는 길이 없어요

![[네트워크_25-07_되는_것.svg]]

Linux에서는 `docker0`이 내 컴퓨터에 있어서 `curl 172.17.0.2:8080`이 돼요. 맥의 `ifconfig`에는 `docker0`이 없고, 컨테이너의 주소로 `ping`도 안 돼요.

**어디서 다치나**: 컨테이너의 주소를 적은 스크립트가 Linux를 쓰는 동료에게만 돼요. 문서에는 `-p`로 연 포트만 적어요.

### 4.3 host.docker.internal의 뜻이 조금 달라요

| | Docker Desktop | Linux의 Docker |
|---|---|---|
| 이름 | 저절로 있어요 | `host-gateway`를 적어야 |
| 가리키는 곳 | 맥 | 서버의 `docker0`(172.17.0.1) |
| 맥이나 서버의 앱이 `127.0.0.1`로만 열었다면 | **돼요** | 거절([[25-04_컨테이너의_localhost\|25-04 컨테이너의 localhost]]) |

처음의 질문이 이것이에요. 맥에서는 Docker의 프로그램이 **맥 안에서** 연결을 맺으니 `127.0.0.1`로만 연 DB에도 닿아요. 서버에서는 172.17.0.1로 온 요청이라 거절이에요.

맥의 `127.0.0.1`에 닿는다는 것은 Docker 포럼의 답으로 봤어요. 공식 문서에는 조건이 안 적혀 있으니 9절의 명령으로 내 맥에서 확인해요.

### 4.4 `--network host`의 host는 누구일까요

처음에는 **가상 머신**이었어요. 맥에서 `--network host`로 켠 앱은 맥의 `localhost`에서 안 보였어요.

Docker Desktop 4.34부터는 설정에서 켜면 맥의 `localhost`와 이어져요. 그래도 Linux와 똑같지는 않아요.

| | Linux | Docker Desktop(설정을 켰을 때) |
|---|---|---|
| 되는 것 | 모두 | TCP와 UDP만 |
| 서버의 주소를 골라 열기 | 돼요 | 안 돼요 |
| 카드가 그대로 보이나 | 보여요 | 안 보여요 |

[[25-02_Docker_네트워크_드라이버|25-02 Docker 네트워크 드라이버]]의 `host` 드라이버로 성능을 재는 일은 Linux에서 해요.

### 4.5 가상 머신도 주소를 하나 차지해요

Docker Desktop은 처음 값으로 192.168.65.0/24를 써요. 컨테이너의 네트워크는 172.17.0.0/16부터예요. 회사망이나 VPN이 같은 대역을 쓰면 컨테이너에서 회사로 못 가요. 설정의 Docker subnet에서 바꿔요. 대역이 겹쳤을 때는 [[25-01_컨테이너_네트워크의_원리|25-01 컨테이너 네트워크의 원리]]에 있어요.

> [!note]- 더 깊이: 맥에서 규칙과 패킷을 보고 싶으면
> `iptables`와 `docker0`은 가상 머신 안에 있어요. 가상 머신의 네트워크로 켠 컨테이너에서 봐요.
>
> ```bash
> docker run --rm -it --network host --privileged ubuntu:24.04 bash
> apt-get update && apt-get install -y iptables iproute2 tcpdump
> iptables -t nat -S DOCKER; ip addr show docker0
> ```
>
> Linux에서는 이 명령이 내 서버의 규칙을 보여 줘요. 맥에서 실행해 보지는 않았어요. 이 시리즈의 상자는 규칙을 컨테이너 안에 모두 담아서 맥에서도 그대로 봐요.

## 5. 내부 구조

| 부품 | 있는 곳 | 하는 일 |
|---|---|---|
| `docker` 명령 | 맥 | 부탁만 해요 |
| `com.docker.backend` | 맥 | `-p`의 포트를 맥에서 열고, 컨테이너의 나가는 연결을 대신 맺어요 |
| `dockerd`, `docker0`, 규칙 | 가상 머신 | [[25-01_컨테이너_네트워크의_원리\|25-01 컨테이너 네트워크의 원리]]부터 본 것이 모두 여기 있어요 |
| `/etc/resolv.conf`의 127.0.0.11 | 컨테이너 | 모르는 이름은 맥의 DNS 설정까지 가서 찾아요 |

윈도우에서는 `com.docker.backend.exe`가 같은 일을 해요. Linux용 Docker Desktop도 있어요. 이것은 Linux에서도 가상 머신을 켜니 **맥과 같은 차이**가 생겨요.

## 6. 내부 동작 원리

컨테이너의 앱이 바깥의 `https://api.example.com`을 부를 때예요.

1. SYN이 `docker0`을 지나 가상 머신을 나가려고 해요.
2. 맥의 프로그램이 이것을 받아 들고, **맥에서** `api.example.com`으로 연결을 맺어 봐요.
3. 되면 가상 머신에 "됐어요"(SYN과 ACK)라고 답해요. 거절이면 RST를 돌려줘요.
4. 그 뒤로 두 연결 사이에서 글자를 옮겨요.

바깥에서 보면 맥의 프로그램 하나가 접속한 것이에요. VPN이 켜져 있으면 VPN으로 나가요.

## 7. 시각화

"맥에서는 되는데"를 푸는 길이에요.

```mermaid
flowchart TB
    A{"컨테이너가<br>서버의 앱을 부르나요?"} -->|"네"| A1["host-gateway를 적고<br>앱이 여는 주소를 봐요"]
    A -->|"아니요"| B{"손님의 주소를<br>쓰는 기능인가요?"}
    B -->|"네"| B1["Linux에서 시험해요"]
    B -->|"아니요"| C{"network host를<br>쓰나요?"}
    C -->|"네"| C1["-p로 바꿔요"]
    C -->|"아니요"| D["바깥에서 막는 것<br>ufw와 클라우드 규칙"]
```

## 8. 실제 데이터 예시

구조를 흉내 낸 상자에서 본 것이에요. `mac`이 맥 자리예요. 진짜 Docker Desktop의 출력은 아니에요.

| `mac`에서 부른 것 | 결과 |
|---|---|
| `curl localhost:8080` | 200. 앱이 본 주소는 172.17.0.1 |
| `ping 172.17.0.2` | `Network is unreachable` |
| `ip addr` | `lo`만 있어요 |
| 앱을 멈추고 `nc -zv 127.0.0.1 8080` | **`succeeded!`** |

앱을 멈춘 뒤 `curl`은 `Empty reply from server`예요. 이어 주는 프로그램이 연결을 받고 보니 뒤에 아무도 없어서 닫은 것이에요.

## 9. 실제 코드 및 설정 예시

**설정: 맥과 Linux에서 모두 도는 모양이에요.** `extra_hosts`는 맥에서도 해가 없어요.

```yaml
services:
  api:
    image: my-api
    ports: ["127.0.0.1:8080:8080"]     # network_mode: host 대신
    extra_hosts: ["host.docker.internal:host-gateway"]
    environment:
      DB_URL: jdbc:mariadb://host.docker.internal:3306/shop
```

**명령: 내 맥에서 확인해요.** 맥의 `127.0.0.1`로만 연 프로그램을 컨테이너에서 불러 봐요. 맥에서 실행해 보지는 못한 명령이에요.

```bash
python3 -m http.server -b 127.0.0.1 9000 &
docker run --rm curlimages/curl -sI http://host.docker.internal:9000/
```

**명령: 내 앱이 보는 손님의 주소를 봐요.** 맥에서와 Linux에서 돌려 견줘요.

```bash
docker run --rm -d --name who -p 8088:80 nginx:1.29
curl -s localhost:8088 > /dev/null; docker logs who | tail -1; docker stop who
```

## 10. 장점과 단점

| 좋은 점 | 나쁜 점 |
|---|---|
| 맥에서 Linux 이미지를 그대로 켜요 | 연결을 한 번 더 옮기니 느려요 |
| VPN과 보안 프로그램에 덜 걸려요 | 컨테이너 주소와 손님 주소를 못 봐요 |
| 맥의 규칙을 안 건드려요 | 서버와 다르게 되는 것이 있어요 |

## 11. 관련 기술과 비교

| | Linux의 Docker | Docker Desktop | 이 시리즈의 상자 |
|---|---|---|---|
| 규칙이 있는 곳 | 내 서버 | 숨은 가상 머신 | 컨테이너 안 |
| 맥에서 규칙을 보나 | | 어려워요 | **바로 봐요** |
| 서버와 같은가 | 같아요 | 조금 달라요 | 커널은 가상 머신의 것 |

## 12. 실제 서비스 적용 사례

- **팀의 개발 환경**: 맥, 윈도우, Linux가 섞여 있어요. Compose 파일에 `host-gateway`를 적고 컨테이너의 IP는 안 적어요.
- **CI**: 대부분 Linux예요. 맥에서 되고 CI에서 안 되면 위의 표부터 봐요.
- **부하 시험**: 맥에서 잰 값은 이어 주는 프로그램의 속도까지 섞여요. Linux 서버에서 재요.

## 13. 장애 상황과 해결 방법

### 13.1 서버에 올린 api가 서버의 DB에 못 붙어요

**상황**: 맥에서는 `host.docker.internal:3306`이 됐어요. 서버에서는 `UnknownHostException`이에요.

**원인**: Linux의 Docker에는 그 이름이 저절로 생기지 않아요. 이름을 넣어도 DB가 `127.0.0.1`로만 열려 있으면 다음에는 거절이에요.

**확인**: `docker compose exec api getent hosts host.docker.internal`이 비어 있어요.

**임시 해결**: `extra_hosts`에 `host-gateway`를 적고, DB가 172.17.0.1도 듣게 해요. **근본 해결**: DB도 Compose에 넣거나 따로 둔 DB의 이름을 써요. **재발 방지**: CI에서 같은 Compose 파일을 켜고 시험해요.

### 13.2 맥에서만 모든 손님이 같은 주소로 보여요

**상황**: 로그인 실패 5번이면 주소를 막는 기능을 만들었는데, 맥에서 휴대전화로 시험하면 노트북까지 막혀요.

**원인**: 앱이 보는 주소가 이어 주는 프로그램의 것이에요.

**확인**: 앱의 로그에서 서로 다른 기기의 주소가 같아요.

**임시 해결**: `X-Forwarded-For`를 손으로 넣어 시험해요. **근본 해결**: Linux에서 시험해요. **재발 방지**: 주소를 쓰는 기능은 자동 시험을 Linux의 CI에서 돌려요.

### 13.3 VPN을 켜면 맥의 컨테이너에서 회사 서버가 안 보여요

**상황**: 맥에서는 `curl`이 되는데 컨테이너에서는 시간 초과예요.

**원인**: 회사 서버의 주소가 컨테이너의 네트워크 대역 안에 있어요. 컨테이너가 이웃인 줄 알고 바깥으로 안 보내요.

**확인**: 컨테이너에서 `ip route`를 봐요. 회사의 주소가 `eth0`에 바로 붙은 대역에 들어 있어요.

**임시 해결**: 그 네트워크를 지우고 다른 대역으로 만들어요. **근본 해결**: Docker의 주소 묶음을 회사와 안 겹치는 대역으로 정해요. **재발 방지**: 회사의 대역표에 개발자 컴퓨터가 쓸 몫을 적어 둬요.

## 14. 자주 하는 오해

- **"맥의 Docker도 Linux와 똑같아요."** 컨테이너 안은 같고, 맥과 이어지는 곳이 달라요.
- **"컨테이너에 `ping`이 안 되니 고장이에요."** 맥에는 가는 길이 없어요. `-p`로 확인해요.
- **"`host.docker.internal`은 Docker의 표준 이름이에요."** Docker Desktop이 넣어 주는 이름이에요. Linux에서는 직접 적어요.
- **"Linux에 Docker Desktop을 깔면 Linux의 Docker예요."** 가상 머신을 켜니 맥과 같아요. 서버에는 Docker Engine을 깔아요.

## 15. 실습

**환경**: 맥이 없어도 되게 [[25-01_컨테이너_네트워크의_원리|25-01 컨테이너 네트워크의 원리]]의 상자로 **구조만** 흉내 내요. 상자가 가상 머신, 네트워크 공간 `mac`이 맥이에요. 둘 사이에 길은 없고 `relay.py`만 이어 줘요. 진짜 Docker Desktop의 프로그램은 아니에요.

**준비: 가상 머신, 맥, 이어 주는 프로그램을 켜요.**

```bash
cd _examples/25-07 && . ./more.sh && desktop
```

**문으로 들어가기: `localhost:8080`은 되는데 앱이 본 주소는 맥이 아니에요.**

```bash
mac curl -sS http://localhost:8080/
```

**길 찾기: 맥에는 `lo`뿐이라 컨테이너의 주소로는 못 가요.**

```bash
mac ip -br addr; mac ping -c 1 172.17.0.2
server curl -sS http://172.17.0.2:8080/      # 가상 머신 안에서는 돼요
```

**거꾸로 부르기: 맥에서 `127.0.0.1`로만 연 앱인데 컨테이너에서 돼요.** 앱이 본 주소가 `127.0.0.1`이에요.

```bash
mac ss -ltn | grep 9000
call web http://host.docker.internal:9000/
```

**속는 포트 검사: 앱을 멈춰도 포트는 열려 있대요.**

```bash
server docker stop -t 1 web > /dev/null
mac nc -zv 127.0.0.1 8080; mac curl -sS http://localhost:8080/
```

**정리**: `down`

## 16. 핵심 요약

- 맥의 Docker는 Linux 가상 머신 안에서 돌아요. `docker0`도 거기 있어요.
- 맥과 가상 머신은 프로그램이 연결을 둘로 나눠 이어 줘요.
- 그래서 컨테이너의 주소로 못 가고, 손님의 주소가 안 보이고, 맥의 `127.0.0.1`에는 닿아요.
- 실무에서 특히: Compose에 `host-gateway`를 적고 컨테이너의 IP는 안 적어요.
- 면접에서 특히: 컨테이너가 왜 맥에서 바로 못 도는지부터 말해요.
- 장애 분석에서 특히: "맥에서는 돼요"를 들으면 `host.docker.internal`부터 찾아요.

## 17. 이해도 검증

1. **(객관식)** 맥에서 Docker Desktop을 쓸 때 안 되는 것은?
   ① `localhost:8080`으로 접속 ② 컨테이너끼리 이름으로 접속 ③ 맥에서 컨테이너의 IP로 접속 ④ 컨테이너에서 인터넷 접속
2. **(단답형)** 맥에서 `-p`의 포트를 실제로 열고 있는 프로그램은?
3. **(단답형)** Linux에서 `host.docker.internal`을 쓰려고 Compose에 적는 항목은?
4. **(계산)** 맥에서 컨테이너를 부르면 TCP 연결은 이어 주는 프로그램의 앞과 뒤로 나뉘어요. 손님 200명이 연결 하나씩 맺었어요. 앞과 뒤를 더하면 몇 개인가요?
5. **(계산)** 처음 값인 192.168.65.0/24에서 쓸 수 있는 주소는 몇 개인가요?
6. **(서술형)** 접속 주소로 막는 기능을 맥에서 시험하면 안 되는 까닭은요?
7. **(동작 원리)** 맥에서 `127.0.0.1`로만 연 DB에 컨테이너가 닿을 수 있는 까닭은요?
8. **(장애 분석)** 맥에서 앱이 멈췄는데 `nc -zv localhost 8080`은 성공이에요. 왜인가요?
9. **(설계)** 맥을 쓰는 사람과 Linux를 쓰는 사람이 있는 팀의 Compose 파일에서 지킬 규칙을 세 가지 정해 봐요.

> [!success]- 정답과 해설
> 1. **안 되는 것**: 맥에서 컨테이너의 IP로 접속하는 것이에요. 맥에는 그 대역으로 가는 길이 없어요.
> 2. **문을 연 프로그램**: `com.docker.backend`예요. 윈도우는 `com.docker.backend.exe`예요.
> 3. **적는 항목**: `extra_hosts`에 `host.docker.internal:host-gateway`예요.
> 4. **연결의 수**: 200 × 2 = 400개예요.
> 5. **쓸 수 있는 주소**: 2의 8제곱에서 네트워크 주소와 브로드캐스트 주소를 빼면 256 − 2 = 254개예요.
> 6. **맥에서 시험하면 안 되는 까닭**: 앱이 보는 주소가 이어 주는 프로그램의 것이라 모든 손님이 같아 보여요. 맞게 만들었는지 알 수 없어요.
> 7. **127.0.0.1에 닿는 까닭**: 컨테이너가 보낸 것을 맥의 프로그램이 받아서, 맥 안에서 새로 연결을 맺어요. DB에게는 같은 컴퓨터의 프로그램이 부른 것이에요.
> 8. **성공인 까닭**: 포트를 연 것은 앱이 아니라 Docker의 프로그램이에요. 연결은 받아 주고, 뒤에 앱이 없으면 그때 닫아요. HTTP로 답까지 확인해요.
> 9. **팀의 규칙**: 컨테이너의 IP를 적지 않아요. `host.docker.internal`에는 늘 `host-gateway`를 함께 적어요. `network_mode: host` 대신 `ports`를 써요. 합치기 전에 Linux의 CI에서 한 번 켜 봐요.

## 18. 예상 기술 면접 질문

**Q1. macOS에서 도커 컨테이너의 IP로 직접 접근할 수 없는 이유는 무엇인가요?**

- 답변: 컨테이너는 리눅스 커널 기능이라 macOS에서는 리눅스 가상 머신 안에서 실행돼요. docker0 브리지와 컨테이너 IP는 가상 머신 안에만 있고 macOS의 라우팅 테이블에는 경로가 없어요. 포트를 게시하면 Docker Desktop의 백엔드 프로세스가 호스트에서 포트를 열고 가상 머신으로 연결을 중계해요.
- 꼬리 질문: 리눅스 서버에서는요? (브리지가 호스트에 있어서 호스트에서는 컨테이너 IP로 접근돼요.)

**Q2. 로컬에서는 되는데 리눅스 서버에서 host.docker.internal 접속이 실패해요. 원인은요?**

- 답변: 리눅스의 Docker Engine은 이 이름을 자동으로 만들지 않아서 `--add-host host.docker.internal:host-gateway`가 필요해요. 이름이 해석된 뒤에도 호스트의 서비스가 127.0.0.1에만 바인딩되어 있거나 호스트 방화벽이 막으면 실패해요.
- 꼬리 질문: 근본적으로는 어떻게 바꾸겠어요? (의존하는 서비스를 같은 도커 네트워크에 두거나 독립된 호스트 이름으로 접근하게 해요.)

## 19. 참고 자료

2026-12-25에 확인했어요. **맥과 윈도우에서 직접 실행해 보지는 못했어요.** 구조, 포트를 여는 프로그램, 안 되는 것, `host` 네트워크의 조건, 처음 값의 대역은 문서로 봤어요. 연결을 둘로 나누는 방법은 Docker의 기술 블로그로 봤고, 지금 버전의 안쪽은 달라졌을 수 있어요. 맥의 `127.0.0.1`에 닿는 것은 Docker 포럼의 답이에요. 8절과 15절은 구조를 흉내 낸 상자에서 본 것이에요. 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Docker Docs: Networking on Docker Desktop](https://docs.docker.com/desktop/features/networking/): 가상 머신과 `com.docker.backend`
- [Docker Docs: Networking how-tos on Docker Desktop](https://docs.docker.com/desktop/features/networking/networking-how-tos/): `docker0`이 없는 것, `ping`이 안 되는 것, `host.docker.internal`
- [Docker Docs: Host network driver](https://docs.docker.com/engine/network/drivers/host/): Docker Desktop에서의 조건
- [Docker Docs: Change your Docker Desktop settings](https://docs.docker.com/desktop/settings/): 처음 값의 대역
- [Docker Blog: How Docker Desktop Networking Works Under the Hood](https://www.docker.com/blog/how-docker-desktop-networking-works-under-the-hood/): 나가는 연결을 맥에서 대신 맺는 과정
- [Docker 포럼: How host.docker.internal works on Windows?](https://forums.docker.com/t/how-host-docker-internal-works-on-windows/142175): 내 컴퓨터의 `localhost`로 보내 준다는 답
