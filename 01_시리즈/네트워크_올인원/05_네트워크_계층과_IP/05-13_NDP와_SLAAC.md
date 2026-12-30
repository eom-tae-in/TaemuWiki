---
id: "05-13"
title: "NDP와 SLAAC"
part: "05 네트워크 계층과 IP"
status: 초안
verified: 2026-12-26
lab: "JDK 25, Linux 6.8 가상 머신(RS와 RA 캡처). Docker로 바로 띄우는 길은 미실행"
tags: [network]
aliases: [NDP, SLAAC, ICMPv6, 이웃 탐색, IPv6 임시 주소]
---

# 05-13. NDP와 SLAAC

**IPv6 네트워크에 연결하면 DHCP 서버가 없어도 주소가 생겨요. 누가 정한 걸까요?**

> **한 문장 답**: 앞부분은 라우터가 알려 주고, **뒷부분은 컴퓨터가 스스로** 만들어요.

![[네트워크_05-13_대표.svg]]

**기억할 세 줄**

1. 만든 주소는 쓰기 전에 **"이 주소 쓰는 분 있나요?"** 하고 물어봐요.
2. 게이트웨이는 **라우터의 알림**으로만 알 수 있어요.
3. 이 일을 모두 ICMPv6가 해요. **ICMPv6를 막으면 IPv6가 멈춰요.**

## 0. 학습 정보

- **목표**
  - IPv6 컴퓨터가 서버의 도움 없이 주소를 만드는 과정을 순서대로 설명해요.
  - ARP가 하던 일을 NDP가 어떻게 하는지 비교해요.
  - 임시 주소 때문에 생기는 백엔드의 문제를 알고 피해요.
- **선행 지식**: [[04-06_ARP의_동작_원리|04-06 ARP의 동작 원리]], [[05-11_DHCP|05-11 DHCP]], [[05-12_IPv6_주소와_헤더|05-12 IPv6 주소와 헤더]]
- **난이도**: 보통
- **관련 장**: [[04-03_MAC_주소|04-03 MAC 주소]], [[04-07_ARP의_변형과_보안|04-07 ARP의 변형과 보안]], [[05-08_TTL과_ICMP|05-08 TTL과 ICMP]], [[05-14_IPv4와_IPv6의_공존|05-14 IPv4와 IPv6의 공존]], [[05-15_멀티캐스트와_IGMP|05-15 멀티캐스트와 IGMP]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| NDP의 다섯 메시지 | 3 | 1 | 4 | 2 | 3 |
| SLAAC로 주소 만들기 | 3 | 2 | 4 | 3 | 3 |
| 임시 주소와 추적 방지 | 2 | 4 | 3 | 2 | 3 |
| ICMPv6를 막으면 생기는 일 | 2 | 3 | 5 | 2 | 5 |

## 1. 한 문장 정의

- **ICMPv6(Internet Control Message Protocol for IPv6)는** IPv6의 오류 알림과 이웃 찾기를 맡는 프로토콜이에요.
- **NDP(Neighbor Discovery Protocol, 이웃 탐색 프로토콜)는** ICMPv6로 이웃의 MAC, 라우터, 네트워크 접두사를 알아내는 방법이에요. IPv4의 ARP, 라우터 알림, 리다이렉트를 하나로 합쳤어요.
- **SLAAC(Stateless Address Autoconfiguration, 상태 비저장 주소 자동 설정)는** 라우터가 알려 준 앞부분에 컴퓨터가 스스로 만든 뒷부분을 붙여 주소를 만드는 방법이에요. "상태 비저장"은 누가 어떤 주소를 쓰는지 **아무도 기록하지 않는다**는 뜻이에요.
- **DAD(Duplicate Address Detection, 중복 주소 검사)는** 주소를 쓰기 전에 이미 쓰는 이웃이 있는지 묻는 일이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 관리인이 없는 새 동네
> - 게시판에 "이 골목 주소는 '햇살로 1길'로 시작해요. 큰길로 나가려면 저에게 오세요"라고 적혀 있어요. 이것이 라우터의 알림(RA)이에요.
> - 이사 온 사람은 뒤에 붙일 번호를 **스스로** 정해요(SLAAC).
> - 정하기 전에 "혹시 이 번호 쓰는 분 있어요?"라고 물어요(DAD). 조용하면 써요.
> - 이웃을 찾을 때는 동네 전체에 소리치지 않고, 그 번호와 관련된 몇 사람에게만 물어요(NS).

**비유와 다른 점**: 사람은 번호를 하나 정하면 계속 쓰지만, 컴퓨터는 밖으로 나갈 때 쓰는 번호를 **매일 새로 만들어요.** 같은 번호를 쓰면 여러 웹사이트가 나를 따라다닐 수 있어서예요.

## 3. 등장 배경

ARP는 모두에게 묻고, 받은 답을 그대로 믿어요([[04-07_ARP의_변형과_보안|04-07 ARP의 변형과 보안]]). 라우터를 찾는 일과 주소를 받는 일은 DHCP 같은 별도의 프로토콜에 맡겼고요. IPv6를 만들면서 "한 링크에서 필요한 일"을 ICMPv6 하나로 모았어요.

뒤 64비트는 1,844경 가지라 **무작위로 골라도 겹칠 일이 거의 없어요.** 그래서 나눠 주는 서버 없이 스스로 정할 수 있어요. 254개뿐인 IPv4 서브넷에서는 못 하던 방법이에요.

## 4. 핵심 개념

### 4.1 메시지는 묻고 답하는 두 쌍이에요

![[네트워크_05-13_두쌍.svg]]

| 유형 | 이름 | 누가 → 누구 | IPv4에서 비슷한 것 |
|:-:|---|---|---|
| 133 | RS(라우터 요청) | 새 컴퓨터 → 모든 라우터 `ff02::2` | DHCP Discover의 일부 |
| 134 | RA(라우터 알림) | 라우터 → 모든 노드 `ff02::1` 또는 물어본 쪽 | DHCP Offer의 일부 |
| 135 | NS(이웃 요청) | 누구나 → 요청 노드 멀티캐스트 | ARP 요청 |
| 136 | NA(이웃 알림) | 주인 → 물어본 쪽 | ARP 응답 |
| 137 | 리다이렉트 | 라우터 → 컴퓨터. 더 좋은 길이 있어요 | ICMP 리다이렉트 |

**가짜를 거르는 방법**: NDP 메시지는 **홉 제한 255**로 보내고, 받는 쪽은 255가 아니면 버려요. 라우터를 하나라도 지나면 254가 되니까, 255는 **같은 링크에서 왔다는 증거**예요. 다른 네트워크의 공격자는 가짜 알림을 보낼 수 없어요. 같은 링크 안의 가짜는 이것으로 못 막아서 스위치의 RA Guard를 써요.

### 4.2 이웃을 찾을 때 모두를 깨우지 않아요

ARP는 링크의 모든 컴퓨터를 깨워요. NS는 찾는 주소의 **뒤 24비트**로 만든 멀티캐스트 그룹에만 보내요.

![[네트워크_05-13_요청노드.svg]]

컴퓨터는 자기 주소에 해당하는 그룹에 가입해 있어요. 뒤 24비트가 같은 이웃은 드물어서, 보통은 **찾는 상대만** 이 프레임을 들여다봐요.

### 4.3 라우터는 주소가 아니라 앞부분을 알려 줘요

| RA에 담긴 것 | 뜻 |
|---|---|
| 접두사 정보 | 예: `2001:db8:1:1::/64`. 스스로 주소를 만들어도 되는지(A 플래그), 유효 시간 |
| 라우터 수명 | 이 라우터를 기본 게이트웨이로 쓸 시간. 0이면 게이트웨이로 쓰지 말라는 뜻 |
| MTU | 이 링크에서 쓸 MTU |
| M 플래그 | 1이면 주소를 DHCPv6로 받아요 |
| O 플래그 | 1이면 DNS 같은 다른 설정을 DHCPv6로 받아요 |
| DNS 서버(RDNSS) | 이름 조회에 쓸 서버. 나중에 추가된 옵션이에요 |

**깨지는 때**: DHCPv6에는 게이트웨이를 알려 주는 옵션이 없어요. DHCPv6를 쓰는 네트워크도 RA를 막으면 밖으로 못 나가요.

### 4.4 뒷부분을 만드는 방법에 따라 추적당할 수 있어요

같은 노트북이 네트워크를 옮길 때 뒷부분의 끝자리예요. 색이 같으면 **같은 값**이에요.

![[네트워크_05-13_세방법.svg]]

- **MAC으로(EUI-64)**: 어디를 가도 같아서 **이동 경로를 추적할 수 있고**, MAC의 제조사까지 드러나요. 처음의 방법이고 지금은 권하지 않아요.
- **비밀값으로(RFC 7217)**: 네트워크마다 다르고 같은 네트워크에서는 늘 같아요. 서버처럼 관리가 필요한 컴퓨터에 좋아요.
- **임시 주소(RFC 8981)**: 무작위이고, 정해진 시간마다 새로 만들어요.

휴대폰과 PC는 보통 **비밀값으로 만든 주소와 임시 주소를 함께** 가지고, 밖으로 나갈 때는 임시 주소를 써요. Linux 커널 자체의 기본값은 임시 주소를 만들지 않는 것(`use_tempaddr=0`)이고, 데스크톱 배포판과 NetworkManager가 켜는 경우가 많아요.

### 4.5 주소를 바꿔도 이어지던 연결은 끊기지 않아요

임시 주소의 권장 기본값이에요. 하루가 지나면 새 주소를 만들지만 옛 주소를 바로 지우지 않아요.

![[네트워크_05-13_일생.svg]]

| 상태 | 뜻 |
|---|---|
| 임시로 정함(tentative) | 중복 검사 중이라 아직 못 써요 |
| 선호(preferred) | 새 연결에 써요 |
| 사용 자제(deprecated) | 있던 연결만 유지해요 |
| 무효(invalid) | 지워요 |

## 5. 내부 구조

커널은 ARP 테이블처럼 **이웃 캐시**를 가져요. `ip -6 neigh`로 봐요. 상태의 이름은 [[04-06_ARP의_동작_원리|04-06 ARP의 동작 원리]]에서 본 것과 같아요. 사실 그 이름이 NDP 문서에서 온 거예요.

| 상태 | 뜻 |
|---|---|
| INCOMPLETE | NS를 보내고 기다려요 |
| REACHABLE | 최근에 닿는 것을 확인했어요 |
| STALE | 오래됐어요. 다음에 쓸 때 확인해요 |
| DELAY | 써 봤어요. 상위 계층이 "잘 갔다"고 알려 주길 잠깐 기다려요 |
| PROBE | 직접 다시 물어보고 있어요 |

ARP와 달리 이 상태들이 **표준 문서에 정해져 있어요.** 이웃이 사라진 것을 알아내는 일(NUD, Neighbor Unreachability Detection)이 프로토콜의 일부예요. 라우터가 죽으면 이 검사로 알아채고 다른 라우터로 옮겨요.

## 6. 내부 동작 원리

실습에서 선을 꽂은 순간부터 캡처한 순서예요. MAC은 `00:00:5e:00:53:0a`이고, 뒷부분은 MAC으로 만든 것과 임시로 만든 것 두 개예요.

### 6.1 먼저 링크 안에서만 쓸 주소를 만들어요

| 메시지 | 출발지 → 목적지 | 내용 |
|---|---|---|
| NS | `::` → `ff02::1:ff00:530a` | `fe80::200:5eff:fe00:530a` 쓰는 분? |

아직 주소가 없어서 출발지가 `::`예요. 이 중복 검사(DAD)를 보통 한 번 보내고 1초쯤 기다려요. 답이 없으면 써요.

### 6.2 라우터에게 앞부분을 물어봐요

| 메시지 | 출발지 → 목적지 | 내용 |
|---|---|---|
| RS | `fe80::200:5eff:fe00:530a` → `ff02::2` | 라우터 있나요? |
| RA | `fe80::1` → `fe80::200:5eff:fe00:530a` | 앞부분 `2001:db8:1:1::/64`, 라우터 수명 300초, MTU 1500 |

기다리기만 해도 라우터가 가끔 RA를 보내지만, 물으면 바로 와요.

### 6.3 새로 만든 주소마다 다시 확인해요

| 메시지 | 출발지 → 목적지 | 내용 |
|---|---|---|
| NS | `::` → `ff02::1:ff00:530a` | `2001:db8:1:1:200:5eff:fe00:530a` 쓰는 분? |
| NS | `::` → `ff02::1:ff1e:4b59` | `2001:db8:1:1:9091:ec:df1e:4b59` 쓰는 분? |

이제 밖으로 나갈 수 있어요. 기본 경로는 `default via fe80::1`이에요. 게이트웨이가 **라우터의 링크 로컬 주소**라서, 라우터의 전역 주소가 바뀌어도 이 설정은 그대로예요.

## 7. 시각화

```mermaid
sequenceDiagram
    participant H as 노트북
    participant N as 같은 링크의 이웃
    participant R as 라우터
    Note over H: fe80:: 주소를 스스로 만듦
    H->>N: NS (출발지 ::) 이 주소 쓰는 분?
    Note over H: 1초쯤 조용하면 사용
    H->>R: RS (ff02::2로) 라우터 있나요?
    R->>H: RA 접두사 2001:db8:1:1::/64, 라우터 수명, MTU
    Note over H: 접두사 + 스스로 만든 64비트
    H->>N: NS 새 주소도 중복 확인
    H->>R: NS 라우터의 MAC은?
    R->>H: NA 제 MAC이에요
    Note over H,R: 이제 인터넷으로
```

## 8. 실제 데이터 예시

### 8.1 가운데가 `ff:fe`면 MAC으로 만든 주소예요

![[네트워크_05-13_변환.svg]]

뒤집는 비트는 [[04-03_MAC_주소|04-03 MAC 주소]]에서 본 **전역/로컬 비트**예요. `00`의 비트 `0000 0000`이 `0000 0010`이 되어 `02`예요.

### 8.2 인터페이스 하나에 주소가 셋이에요

실습의 노트북이에요. `temporary`가 임시 주소, `scope link`가 링크 로컬이에요.

```text
2: eth0@if2: <BROADCAST,MULTICAST,UP,LOWER_UP> mtu 1500 …
    inet6 2001:db8:1:1:9091:ec:df1e:4b59/64 scope global temporary dynamic
       valid_lft 597sec preferred_lft 597sec
    inet6 2001:db8:1:1:200:5eff:fe00:530a/64 scope global dynamic mngtmpaddr
       valid_lft 597sec preferred_lft 597sec
    inet6 fe80::200:5eff:fe00:530a/64 scope link
```

남은 시간은 실습의 라우터가 10분으로 알려 줘서 짧아요. `preferred_lft`가 0이 되면 `deprecated`라고 표시되고 새 연결에는 쓰지 않아요.

## 9. 실제 코드 및 설정 예시

### 9.1 확인 명령

```bash
ip -6 addr show dev eth0              # 주소와 남은 시간. 바꿀 값: 장치 이름
ip -6 route                           # default via fe80::… 가 보여야 해요
ip -6 neigh                           # 이웃 캐시
sysctl net.ipv6.conf.eth0.accept_ra   # RA를 받는지
sudo tcpdump -ni eth0 'icmp6'         # RS, RA, NS, NA 보기
```

### 9.2 전달을 켜는 순간 게이트웨이가 사라져요

IPv6 전달을 켜면(`net.ipv6.conf.all.forwarding=1`) 커널은 자신이 라우터라고 생각해요. **RA로 배운 기본 경로를 바로 지우고**, 그 뒤의 RA도 받지 않아요. 전달을 켜도 계속 받으려면 이렇게 해요.

```bash
sudo sysctl -w net.ipv6.conf.eth0.accept_ra=2   # 바꿀 값: 밖으로 나가는 장치
```

커널이 RA를 처리할 때의 이야기예요. systemd-networkd처럼 **RA를 직접 처리하는 도구**가 있으면 그 도구의 설정(`IPv6AcceptRA=`)을 봐야 해요.

### 9.3 방화벽에서 꼭 열어 둘 ICMPv6

| 유형 | 이름 | 막으면 |
|---|---|---|
| 133~136 | RS, RA, NS, NA | 같은 링크의 통신조차 안 돼요 |
| 2 | Packet Too Big | 큰 응답만 멈춰요([[05-09_Path_MTU_Discovery\|05-09 Path MTU Discovery]]) |
| 1, 3, 4 | 도달 불가, 시간 초과, 헤더 문제 | 원인을 모른 채 타임아웃까지 기다려요 |

"ICMP는 보안상 막는다"는 규칙을 IPv6에 그대로 옮기면 통신이 끊겨요.

## 10. 장점과 단점

| 특징 | 장점 | 단점 |
|---|---|---|
| 서버 없이 주소를 만들어요 | 단순하고, 서버 고장이 없어요 | 누가 어떤 주소를 썼는지 기록이 없어요 |
| 멀티캐스트로 물어요 | 상관없는 컴퓨터를 깨우지 않아요 | 스위치가 가입 정보를 모르면 결국 모두에게 가요([[05-15_멀티캐스트와_IGMP\|05-15 멀티캐스트와 IGMP]]) |
| 임시 주소 | 추적이 어려워요 | 허용 목록과 로그 분석이 어려워요 |
| RA를 그대로 믿어요 | 바로 연결돼요 | 가짜 RA에 속을 수 있어요. 스위치의 RA Guard로 막아요 |

## 11. 관련 기술과 비교

| 기준 | ARP + DHCP(IPv4) | NDP + SLAAC | DHCPv6 |
|---|---|---|---|
| 주소를 정하는 쪽 | 서버 | 컴퓨터 | 서버 |
| 배정 기록 | 있음 | 없음 | 있음 |
| 게이트웨이를 알려 주는 것 | DHCP | RA | RA(DHCPv6는 못 해요) |
| MAC을 묻는 방법 | 브로드캐스트 | 멀티캐스트 | NDP를 그대로 써요 |
| 실어 나르는 것 | 이더넷 / UDP | ICMPv6(IP 위) | UDP 546, 547 |
| 맞는 곳 | IPv4 전부 | 집, 카페, 모바일 | 기록이 필요한 회사, 클라우드 |

**Android**는 다른 길을 골랐어요. 주소를 하나씩 받는 DHCPv6(IA_NA) 대신, 2025년에 **접두사를 통째로 받는** DHCPv6 접두사 위임(Prefix Delegation)을 지원하겠다고 발표했어요. 휴대폰 안의 가상 머신이나 연결된 시계에도 주소를 주려면 하나로는 모자라기 때문이에요. 휴대폰이 붙는 네트워크를 DHCPv6만으로 설계하려면 지금의 지원 범위를 먼저 확인하세요.

## 12. 실제 서비스 적용 사례

- **AWS**: 인스턴스의 IPv6 주소는 AWS가 네트워크 인터페이스에 정해 주고 DHCPv6로 전달해요. 임대 시간은 DHCP 옵션 세트에서 바꿀 수 있고 기본은 140초예요. 게이트웨이는 RA로 알 수 있고, 모든 서브넷에서 같은 `fe80:ec2::1`을 직접 적어도 돼요.
- **사용자 구분**: 임시 주소 때문에 같은 사람이 내일은 다른 주소로 와요. "처음 보는 IP라서 추가 인증" 같은 규칙은 IPv6에서 매일 울려요. /64 단위로 비교하세요.
- **서버의 주소**: 서버는 임시 주소를 끄고 고정된 주소를 써요. DNS와 방화벽 규칙에 적어야 하니까요.
- **Docker**: 기본 네트워크는 IPv4만 써요. IPv6를 쓰려면 네트워크를 만들 때 켜요([[05-14_IPv4와_IPv6의_공존|05-14 IPv4와 IPv6의 공존]]).

## 13. 장애 상황과 해결 방법

### 13.1 서버에 Docker를 설치하자 IPv6 사용자만 접속이 안 돼요

**상황**: 서버 안에서 `curl https://example.com`은 잘 돼요. 밖에서 `curl -6`으로 이 서버에 접속하면 타임아웃이에요.

- **원인**: Docker는 시작할 때 IPv4와 IPv6의 전달을 켜요. 커널이 그 순간 RA로 배운 IPv6 기본 경로를 지워서, 요청은 들어와도 **답을 보낼 길이 없어요.** 서버가 밖으로 나가는 일은 IPv4로 되니 멀쩡해 보여요.
- **확인**: `ip -6 route`에 `default`가 없어요. `sysctl net.ipv6.conf.all.forwarding`이 1이고 `accept_ra`가 1이에요. 서버 안에서 `curl -6`을 하면 `Network is unreachable`이 바로 나와요.
- **임시 해결**: `accept_ra=2`로 바꿔요. 다음 RA가 오면 기본 경로가 돌아와요.
- **근본 해결**: 이 값을 `/etc/sysctl.d/`에 저장하거나, 서버라면 게이트웨이를 직접 적어요.
- **재발 방지**: 서버 점검 항목에 "IPv4와 IPv6 기본 경로가 모두 있는가"를 넣고, 밖에서 IPv6로 접속하는 검사를 따로 둬요.

## 14. 자주 하는 오해

| 오해 | 실제 |
|---|---|
| IPv6에서도 ARP를 쓴다 | 쓰지 않아요. ICMPv6의 NS와 NA가 대신해요 |
| SLAAC를 쓰면 DHCPv6를 쓸 수 없다 | 함께 쓸 수 있어요. 주소는 SLAAC, DNS는 DHCPv6인 조합도 있어요 |
| IPv6 주소에는 항상 MAC이 들어 있다 | 옛 방법이에요. 요즘 운영체제는 비밀값이나 무작위로 만들어요 |
| DHCPv6만 있으면 게이트웨이도 받는다 | 게이트웨이는 RA로만 알 수 있어요 |
| 중복 검사를 했으니 절대 겹치지 않는다 | 검사할 때 꺼져 있던 컴퓨터는 답하지 못해요. 확률이 아주 낮을 뿐이에요 |

## 15. 실습

> [!example] 주소가 저절로 생기는 순간을 캡처하기
> - **목적**: 뒷부분을 만드는 방법을 비교하고, RS와 RA로 주소가 생기는 과정을 직접 봐요.
> - **환경**: JDK 25, Docker. 캡처 실습은 **IPv6가 되는 Linux 커널**이 필요해요. 커널 6.8에서 실행했어요.
> - **파일**: `_examples/05-13/Slaac.java`, `_examples/05-13/lan.sh`, 이미지는 [[05-11_DHCP|05-11 DHCP]]의 것

### 15.1 뒤 64비트를 세 가지 방법으로 만들어 보기

**두 번 실행하면 임시 주소만 바뀌어요.** 집과 카페의 앞부분을 넣었을 때 EUI-64의 뒷부분만 똑같아요.

```bash
java _examples/05-13/Slaac.java
java _examples/05-13/Slaac.java 00:00:5e:00:53:ff      # 바꿀 값: MAC 주소
```

> [!quote]- 원본: MAC이 00:00:5e:00:53:0a일 때
> ```text
> 앞부분 2001:db8:1:1::/64
>   MAC으로(EUI-64)      2001:db8:1:1:200:5eff:fe00:530a
>   비밀값으로(RFC 7217)  2001:db8:1:1:f915:9c32:eece:9cb3
>   임시(RFC 8981)       2001:db8:1:1:2860:505c:fffc:29fe
> 앞부분 2001:db8:2:7::/64
>   MAC으로(EUI-64)      2001:db8:2:7:200:5eff:fe00:530a
>   비밀값으로(RFC 7217)  2001:db8:2:7:429c:651a:4132:c6c0
>   임시(RFC 8981)       2001:db8:2:7:5e43:ba72:28d0:5eb1
> 링크 로컬 주소           fe80::200:5eff:fe00:530a
> 요청 노드 멀티캐스트      ff02::1:ff00:530a
> 그때의 목적지 MAC        33:33:ff:00:53:0a
> ```

이 코드의 비밀값 방법은 RFC가 요구하는 조건(네트워크마다 다르고 같은 네트워크에서는 고정)을 보여 주는 예시예요. 운영체제가 쓰는 계산과 똑같지는 않아요.

### 15.2 RS와 RA를 직접 보기

**노트북(`pc`)과 라우터(`rt`)를 상자 하나 안에 만들어요.** 끝 줄의 `if_inet6`이 없다고 나오면 그 커널에는 IPv6가 없는 거예요.

```bash
docker build -t netlab-dhcp:1 _examples/05-11
docker run -d --init --name net0513 --network none --privileged \
  -v "$PWD/_examples:/ex:ro" netlab-dhcp:1 sleep infinity
docker exec net0513 ls /proc/net/if_inet6
docker exec net0513 sh /ex/05-13/lan.sh
```

**라우터 쪽에서 캡처해요.** 이 창은 켜 두어요.

```bash
docker exec -it net0513 ip netns exec rt tcpdump -vni lan icmp6
```

**다른 창에서 노트북의 선을 꽂으면 NS, RS, RA가 차례로 지나가요.** 5초 뒤에는 주소 셋과 `default via fe80::1`이 보여요.

```bash
docker exec net0513 ip -n pc link set eth0 up
sleep 5
docker exec net0513 ip -n pc -6 addr show eth0
docker exec net0513 ip -n pc -6 route
```

> [!quote]- 원본: RA 한 통
> ```text
> fe80::1 > fe80::200:5eff:fe00:530a: ICMP6, router advertisement, length 64
>     hop limit 64, Flags [none], pref medium, router lifetime 300s, …
>       prefix info option (3): 2001:db8:1:1::/64, Flags [onlink, auto],
>         valid time 600s, pref. time 600s
>       mtu option (5):  1500
>       source link-address option (1): 00:00:5e:00:53:01
> ```

**노트북에서 전달을 켜면 `default`가 바로 사라져요.**

```bash
docker exec net0513 ip netns exec pc sysctl -w net.ipv6.conf.all.forwarding=1
docker exec net0513 ip -n pc -6 route
```

**`accept_ra=2`로 바꾸고 선을 다시 꽂으면 돌아와요.**

```bash
docker exec net0513 ip netns exec pc sysctl -w net.ipv6.conf.eth0.accept_ra=2
docker exec net0513 ip -n pc link set eth0 down
docker exec net0513 ip -n pc link set eth0 up
sleep 5
docker exec net0513 ip -n pc -6 route
```

**치우기**: `docker rm -f net0513`

## 16. 핵심 요약

- NDP는 ICMPv6로 이웃의 MAC, 라우터, 접두사를 알아내요.
- 라우터가 앞 64비트를 알려 주면 컴퓨터가 뒤 64비트를 만들고, 중복을 확인한 뒤 써요.
- 게이트웨이는 RA로만 오고, 보통 `fe80::` 주소예요.
- 임시 주소는 매일 바뀌어 추적을 어렵게 해요.

- 실무에서 특히: IPv6 사용자는 주소 하나가 아니라 /64로 구분하세요.
- 면접에서 특히: "서버 없이 어떻게 주소가 겹치지 않나"에 64비트의 크기와 DAD로 답하세요.
- 장애 분석에서 특히: ICMPv6를 막았는지, IPv6 기본 경로가 있는지부터 보세요.

## 17. 이해도 검증

**객관식**

1. ARP 요청과 같은 일을 하는 NDP 메시지는? (가) RS (나) RA (다) NS (라) NA
2. NDP 메시지의 홉 제한이 255여야 하는 이유는? (가) 멀리 보내려고 (나) 같은 링크에서 왔음을 확인하려고 (다) 우선순위를 높이려고 (라) 단편화를 막으려고

**단답형**

3. 주소를 쓰기 전에 이미 쓰는 이웃이 있는지 확인하는 절차의 이름은?
4. MAC이 `02:00:00:aa:bb:cc`일 때 EUI-64로 만든 링크 로컬 주소는?

**서술형**

5. 임시 주소가 필요한 이유와, 서버에는 쓰지 않는 이유를 쓰세요.

**동작 원리 설명**

6. NS가 ARP 요청보다 이웃을 덜 방해하는 원리를 설명하세요.

**장애 분석**

7. 보안팀이 서버의 방화벽에서 ICMPv6를 모두 막았어요. 직후에는 괜찮다가 잠시 뒤 IPv6 통신이 모두 끊겼어요. 이유를 설명하세요.

> [!success]- 정답과 해설
> - **ARP 요청과 같은 일**: (다)예요. NA는 ARP 응답에 해당해요.
> - **홉 제한 255**: (나)예요. 라우터를 지나면 1씩 줄어 255일 수 없어요.
> - **확인하는 절차**: DAD(중복 주소 검사)예요.
> - **EUI-64 링크 로컬 주소**: `fe80::ff:feaa:bbcc`예요. 가운데에 `ff:fe`를 넣으면 `02 00 00 ff fe aa bb cc`이고, 첫 바이트의 비트를 뒤집으면 `00 00 00 ff fe aa bb cc`예요. `ff:fe`를 빼먹은 `fe80::aa:bbcc`가 아니에요.
> - **임시 주소**: 뒷부분이 늘 같으면 네트워크를 옮겨도 같은 기기로 알아볼 수 있어 추적당해요. 그래서 밖으로 나갈 때 자주 바뀌는 주소를 써요. 서버는 DNS, 방화벽 규칙, 모니터링에 주소를 적어야 하고 손님이 찾아와야 하니 고정된 주소가 필요해요.
> - **NS가 덜 방해하는 원리**: 찾는 주소의 뒤 24비트로 만든 멀티캐스트 그룹에 보내요. 그 그룹에는 뒤 24비트가 같은 컴퓨터만 가입하므로 대부분의 랜카드는 이 프레임을 무시하고 CPU를 깨우지 않아요. ARP의 브로드캐스트는 모두의 CPU가 확인해야 해요.
> - **ICMPv6를 막은 서버**: 이웃의 MAC이 캐시에 남아 있어서 잠시 동안은 통신돼요. 시간이 지나 다시 확인하려면 NS와 NA가 필요한데 막혀 있어서 게이트웨이의 MAC을 확인하지 못해요. RA도 못 받아 기본 경로도 수명이 끝나면 사라져요. 유형 133~136과 Packet Too Big은 열어야 해요.

## 18. 예상 기술 면접 질문

**Q1. IPv6에서는 DHCP 없이 어떻게 주소를 받나요?**

- 답변: 컴퓨터가 먼저 링크 로컬 주소를 만들고 겹치지 않는지 확인해요. 라우터에게 RS를 보내면 RA로 네트워크 접두사와 게이트웨이를 알려 줘요. 여기에 스스로 만든 64비트를 붙여 전역 주소를 만들고 다시 중복을 확인해요. 이것이 SLAAC예요.
- 꼬리 질문: DHCPv6는 언제 쓰나요? (누가 어떤 주소를 쓰는지 기록해야 하거나, 정해진 주소를 줘야 할 때요. 게이트웨이는 여전히 RA로 받아요)

**Q2. IPv6에서 IP 기반 차단이 어려운 이유는 무엇인가요?**

- 답변: 사용자가 보통 /64를 통째로 쓰고 임시 주소로 뒷부분을 계속 바꿔요. 주소 하나를 막으면 금방 피하고, 주소마다 기록하면 저장소가 넘쳐요. /64 단위로 세고, 계정이나 토큰 같은 다른 신호를 함께 써야 해요.
- 꼬리 질문: /64 하나를 막으면 다른 사람도 피해를 보나요? (집이라면 보통 가족과 손님이에요. 학교나 회사는 여러 사람이 함께 쓸 수 있으니 영구 차단보다 속도 제한이 나아요)

## 19. 참고 자료

2026-12-23에 확인했어요.

- [RFC 4861: Neighbor Discovery for IP version 6](https://datatracker.ietf.org/doc/html/rfc4861.html): 다섯 메시지, 홉 제한 255, RA의 내용, 이웃의 상태
- [RFC 4862: IPv6 Stateless Address Autoconfiguration](https://datatracker.ietf.org/doc/html/rfc4862.html): 주소를 만드는 순서, DAD, 주소의 일생
- [RFC 4291: IP Version 6 Addressing Architecture](https://datatracker.ietf.org/doc/html/rfc4291/): 요청 노드 멀티캐스트
- [RFC 8981: Temporary Address Extensions for SLAAC](https://www.rfc-editor.org/rfc/rfc8981): 임시 주소의 기본 유효 2일, 선호 1일
- [RFC 8504: IPv6 Node Requirements](https://datatracker.ietf.org/doc/html/rfc8504): SLAAC 필수, DHCPv6 권장, 고정 식별자(RFC 7217) 권장
- [Linux kernel: IP Sysctl](https://docs.kernel.org/networking/ip-sysctl.html): `accept_ra`, `forwarding`, `use_tempaddr`의 뜻과 기본값
- [Simplifying advanced networking with DHCPv6 Prefix Delegation (Android Developers Blog, 2025년 9월)](https://android-developers.googleblog.com/2025/09/simplifying-advanced-networking-with.html): Android의 접두사 위임
- [The IPv6 Subnet default gateway router now supports multiple addresses (AWS)](https://aws.amazon.com/about-aws/whats-new/2022/11/ipv6-subnet-default-gateway-router-multiple-addresses): `fe80:ec2::1`
- [Packet filtering and firewalls (Docker Docs)](https://docs.docker.com/engine/network/packet-filtering-firewalls/): Docker가 시작할 때 IPv4와 IPv6의 전달을 켜는 것
- [DHCP option set concepts (Amazon VPC)](https://docs.aws.amazon.com/vpc/latest/userguide/DHCPOptionSetConcepts.html?tag=eztoolset-20): IPv6 임대 시간
