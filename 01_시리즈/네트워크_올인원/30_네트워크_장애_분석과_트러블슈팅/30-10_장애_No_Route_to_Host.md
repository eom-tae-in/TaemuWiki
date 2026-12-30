---
id: 30-10
title: 장애 No Route to Host
part: "30 네트워크 장애 분석과 트러블슈팅"
status: 초안
verified: 2026-12-25
lab: true
tags: [network]
aliases: [No route to host, NoRouteToHostException, Network is unreachable, EHOSTUNREACH, docker0 대역 충돌]
---

# 30-10. 장애 No Route to Host

**어제까지 되던 사내 DB가, Docker를 깐 뒤 이 서버에서만 "길이 없다"고 나와요. 왜일까요?**

> **한 문장 답**: Docker가 만든 안쪽 네트워크의 주소가 사내 DB의 주소와 겹쳐서, 서버가 **바깥으로 안 내보내고 자기 안에서** 찾기 때문이에요.

![[네트워크_30-10_대표.svg]]

**기억할 세 줄**

1. 3초쯤 걸리면 마지막 구간에서 **상대의 MAC 주소를 못 찾은** 거예요.
2. 바로 나면 **방화벽이나 라우터가 "못 간다"고 답한** 거예요.
3. `ip route get 주소`가 **어느 문으로 나가는지** 알려 줘요.

## 0. 학습 정보

- **목표**: "못 간다"고 말한 이를 찾고, 길 목록과 이웃의 문제를 갈라요.
- **선행 지식**: [[04-06_ARP의_동작_원리|04-06 ARP의 동작 원리]], [[05-10_라우터와_기본_게이트웨이|05-10 라우터와 기본 게이트웨이]], [[24-02_ip_명령어|24-02 ip 명령어]]
- **난이도**: 보통
- **관련 장**: [[06-02_최장_접두사_일치|06-02 최장 접두사 일치]], [[25-02_Docker_네트워크_드라이버|25-02 Docker 네트워크 드라이버]], [[30-06_장애_Connection_Timeout|30-06 장애 Connection Timeout]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:---:|:---:|:---:|:---:|:---:|
| 경로와 이웃 해석 | 4 | 3 | 5 | 3 | 3 |

## 1. 한 문장 정의

**No Route to Host**는 가는 길의 누군가가 "그 컴퓨터까지 못 간다"고 알려 온 장애예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 택배 기사의 연락
> 기사가 동네까지 가서 "101호가 없어요"라고 연락해요. 몇 번 불러 보고 나서 알려 주는 거라 시간이 조금 걸려요. 경비실이 "출입 금지"라고 막으면 바로 연락이 와요.

**비유와 다른 점**: 기사는 까닭을 말해 줘요. 자바의 글은 둘 다 `No route to host`예요. **걸린 시간**으로 갈라야 해요.

## 4. 핵심 개념

### 4.1 발생 상황

배치 서버에 Docker를 깔았어요. 그날 밤부터 사내 DB(172.17.3.20)에 못 붙어요. 다른 서버에서는 잘 돼요. 방화벽 담당자는 "바꾼 것이 없어요"라고 해요.

### 4.2 누가 무엇을 보나요

| 누가 | 보는 것 |
|---|---|
| 손님 | 아침에 정산이 안 되어 있어요 |
| 배치 앱 | 3초 뒤 `No route to host` |
| DB, 방화벽 | 그 서버에서 온 패킷이 하나도 없어요 |

### 4.3 예상 로그

```text
java.net.NoRouteToHostException: No route to host (connect failed)   3,093ms
```

비슷하지만 다른 글이 있어요. 이것은 **내 서버의 길 목록에 아예 없다**는 뜻이고, 패킷을 만들지도 않아요.

```text
java.net.SocketException: Network is unreachable (connect failed)        0ms
```

### 4.4 원인은 하나가 아니에요

![[네트워크_30-10_말한_이.svg]]

| 원인 | 왜 | 단서 |
|---|---|---|
| 대역이 겹침 | Docker의 `172.17.0.0/16`이 더 좁은 길이라 이겨요 | `ip route get`에 `dev docker0` |
| 상대가 꺼짐, 없는 주소 | 같은 네트워크에서 아무도 자기라고 안 해요 | `ip neigh`에 `FAILED` |
| 방화벽이 거절함 | "관리자가 막았다"는 ICMP도 같은 글이 돼요 | 0초. `tcpdump icmp`에 보여요 |
| 라우터에 길이 없음 | 라우터가 ICMP로 알려요 | 0초. 보낸 이가 라우터 |

RHEL 계열의 `firewalld`는 안 연 포트를 버리지 않고 "관리자가 막았다"고 답해요. 그래서 방화벽인데도 "길이 없다"로 보여요.

AWS의 VPC에서는 없는 주소를 불러도 답이 안 와서 대개 시간 초과예요. 온프레미스와 같은 고장인데 글이 달라요.

## 6. 내부 동작 원리

### 6.1 먼저 볼 것

1. 걸린 시간이 0초인지 3초인지 봐요.
2. 다른 서버에서는 되는지 봐요. 되면 **이 서버의 길 목록**이에요.
3. `ip route get`으로 나가는 문을 봐요.

### 6.2 명령과 지표

| 확인 | 명령 | 고장일 때 |
|---|---|---|
| 나가는 문 | `ip route get 172.17.3.20` | `dev docker0` |
| 이웃을 찾았나 | `ip neigh show 172.17.3.20` | `FAILED`, `INCOMPLETE` |
| 누가 못 간다고 했나 | `tcpdump -n icmp` | 보낸 이의 주소와 까닭 |
| 겹치는 대역 | `ip route`, `docker network inspect` | 사내 대역과 같은 숫자 |

**지표**: ICMP `Destination Unreachable`을 받은 수(`nstat -az IcmpInDestUnreachs`)예요.

### 6.3 좁혀 가기

1. 3초가 걸려요. 거절이 아니라 **이웃을 못 찾은** 거예요.
2. 그런데 DB는 다른 네트워크에 있어요. 이웃을 찾을 일이 아니에요.
3. `ip route get`이 `dev docker0`이라고 해요. 서버가 DB를 **자기 안의 컨테이너**로 알고 있어요.
4. Docker의 대역을 바꾸니 `via 10.0.10.1 dev eth0`이 돼요.

## 7. 시각화

**걸린 시간으로 가르기**

```mermaid
flowchart TB
    A{"걸린 시간은?"}
    A -- "3초쯤" --> B{"나가는 문이<br/>맞나요?"}
    A -- "0초" --> C{"ICMP를<br/>받았나요?"}
    B -- 아니요 --> D["대역이 겹침<br/>docker0, VPN"]
    B -- 예 --> E["상대가 꺼짐<br/>없는 주소"]
    C -- 예 --> F["보낸 이를 봐요<br/>방화벽, 라우터"]
    C -- 아니요 --> G["내 길 목록에<br/>없어요"]
```

## 13. 장애 상황과 해결 방법

### 13.1 지금 할 일

- 급하면 그 주소만 바른 문으로 보내요. `ip route add 172.17.3.20/32 via 10.0.10.1`이에요. 더 좁은 길이 이겨요([[06-02_최장_접두사_일치|06-02 최장 접두사 일치]]). 다시 켜면 사라져요.
- 상대가 꺼진 것이면 대기 서버로 바꿔요.

### 13.2 근본 해결

- `/etc/docker/daemon.json`에서 `bip`와 `default-address-pools`를 회사가 안 쓰는 대역으로 정해요.
- VPN, 다른 VPC, 쿠버네티스까지 넣은 **주소 대역 표**를 하나 만들어요.

### 13.3 다시 안 나게

- Docker를 까는 스크립트에 대역 설정을 함께 넣어요.
- 새 서버마다 중요한 상대의 `ip route get` 결과를 확인해요.

### 13.4 하면 안 되는 것

| 하기 쉬운 것 | 왜 안 되나 |
|---|---|
| `docker0`를 지워요 | Docker가 다시 켜질 때 또 만들어요 |
| 방화벽부터 열어요 | 패킷이 서버 밖으로 나간 적이 없어요 |
| 기본 게이트웨이를 다시 넣어요 | 겹친 대역이 더 좁아서 그대로 이겨요 |

## 14. 자주 하는 오해

- **"길이 없다니 라우팅 문제예요."** 길은 맞는데 상대가 꺼졌거나 방화벽이 막아도 같은 글이에요.
- **"`ping`이 안 되니 꺼졌어요."** 겹친 대역이라면 `ping`도 `docker0`로 가요. 엉뚱한 곳을 두드린 거예요.

## 15. 실습

**환경**: [[30-01_네트워크_장애_분석_절차|30-01 네트워크 장애 분석 절차]]의 상자예요.

**준비**

```bash
cd _examples/30-01 && . ./lib.sh && up30; door pay
```

**없는 주소: 라우터가 찾다가 3초쯤 뒤에 알려 줘요.**

```bash
ask http://198.51.100.99:8080/ connect=5000
on gw ip neigh show 198.51.100.99
```

**대역이 겹치면: 사내 DB로 갈 것이 `docker0`로 나가요.** 지우면 `eth0`으로 돌아와요.

```bash
on app ip link add docker0 type bridge
on app ip addr add 172.17.0.1/16 dev docker0; on app ip link set docker0 up
on app ip route get 172.17.3.20; ask http://172.17.3.20:3306/ connect=5000
on app ip link del docker0; on app ip route get 172.17.3.20
```

**방화벽이 답하면: 같은 글인데 바로 나요.**

```bash
drop tcp dport 8080 reject with icmp type admin-prohibited
ask http://198.51.100.77:8080/; heal
```

**길 목록에 없으면: `Network is unreachable`이에요.**

```bash
on app ip route del default; ask http://198.51.100.77:8080/
on app ip route add default via 10.0.10.1
```

**정리**: `down30`

## 16. 핵심 요약

- 3초면 이웃, 0초면 누군가의 답이에요.
- `ip route get`으로 나가는 문부터 봐요.
- Docker와 VPN의 대역을 회사의 대역과 나눠요.

**실무에서 특히**: 이 서버에서만 안 되면 방화벽보다 길 목록이 먼저예요.

## 17. 이해도 검증

1. **(객관식)** `ip route get 172.17.3.20`이 `dev docker0`이에요. 실제 DB는 사내 다른 건물에 있어요. 원인은? ① DB가 꺼짐 ② 대역이 겹침 ③ 방화벽 ④ DNS
2. **(단답형)** `ip neigh`의 어떤 상태가 "이웃을 못 찾았다"는 뜻인가요?
3. **(동작 원리)** 없는 주소를 부르면 왜 바로가 아니라 3초쯤 뒤에 실패하나요?
4. **(서술형)** `Network is unreachable`과 `No route to host`의 차이를 쓰세요.
5. **(장애 분석)** 새로 깐 Rocky Linux의 8080만 `No route to host`가 0초에 나요. 앱은 `0.0.0.0:8080`에 떠 있어요. 무엇을 보겠어요?
6. **(응용)** 회사의 대역이 `10.0.0.0/8`과 `172.16.0.0/12`를 모두 써요. Docker의 대역을 어디로 정하겠어요?

> [!success]- 정답과 해설
> 1. **`dev docker0`로 나가는 길**: 대역이 겹쳤어요. 서버가 DB를 자기 안의 컨테이너로 알아요.
> 2. **못 찾은 이웃**: `FAILED`예요. 찾는 중이면 `INCOMPLETE`예요.
> 3. **3초의 까닭**: 마지막 구간의 장비가 "이 주소 누구세요?"를 1초 간격으로 세 번 묻고, 답이 없어야 포기해요.
> 4. **두 글의 차이**: `Network is unreachable`은 내 길 목록에 갈 곳이 없어 패킷도 안 만든 거예요. `No route to host`는 가다가 "못 간다"는 답을 받았거나 이웃을 못 찾은 거예요.
> 5. **Rocky Linux의 8080**: `firewalld`예요. 안 연 포트에 "관리자가 막았다"고 답해서 이 글이 돼요. `firewall-cmd --list-all`로 봐요.
> 6. **Docker의 대역**: 남은 사설 대역인 `192.168.0.0/16`에서 회사와 VPN이 안 쓰는 부분을 정해요. 재택근무자의 집 공유기 대역과도 겹치는지 봐요.

## 18. 예상 기술 면접 질문

**Q1. 특정 서버에서만 `No route to host`가 나요. 어떻게 하나요?**

- 답변: 다른 서버에서는 되니 상대는 살아 있어요. `ip route get`으로 이 서버가 어느 문으로 내보내는지 봐요. Docker나 VPN이 만든 대역이 더 좁아서 이긴 경우가 많아요. 문이 맞으면 `ip neigh`와 ICMP를 봐서 이웃인지 방화벽인지 갈라요.
- 꼬리 질문: 방화벽인데 왜 "길이 없다"고 나오나요? (관리자가 막았다는 ICMP를 Linux가 같은 오류 번호로 바꿔요)

## 19. 참고 자료

2026-12-25에 확인했어요. 글과 시간은 Linux 6.18과 JDK 25로 실습 상자에서 본 값이에요. `firewalld`는 직접 켜지 않았고, 같은 ICMP를 돌려주는 규칙으로 봤어요. 발생 상황은 설명을 위해 만든 이야기예요.

- [connect(2)](https://man7.org/linux/man-pages/man2/connect.2.html): `ENETUNREACH`의 뜻
- [RFC 1812](https://www.rfc-editor.org/rfc/rfc1812): 라우터가 보내는 ICMP의 까닭 번호. 13번은 관리자가 막음
- [firewalld의 nftables 소스](https://raw.githubusercontent.com/firewalld/firewalld/main/src/firewall/core/nftables.py): 허용하지 않은 것을 `admin-prohibited`로 거절하는 규칙
