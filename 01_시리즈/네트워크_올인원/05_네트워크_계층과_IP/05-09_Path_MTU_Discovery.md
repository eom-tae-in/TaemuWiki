---
id: "05-09"
title: "Path MTU Discovery"
part: "05 네트워크 계층과 IP"
status: 초안
verified: 2026-12-26
lab: "Docker 29.10, Linux 6.18"
tags: [network]
aliases: [PMTUD, 경로 MTU 탐색, PMTU 블랙홀, PLPMTUD, MSS 클램핑]
---

# 05-09. Path MTU Discovery

**짧은 요청은 잘 되는데 큰 응답만 멈춰요. 서버 로그에는 200이라고 남아 있어요. 무엇이 문제일까요?**

> **한 문장 답**: 길 중간에 더 **좁은 링크**가 있는데 "더 작게 보내라"는 알림이 막혀서, 보내는 쪽이 같은 크기로 계속 보내고 있어요.

![[네트워크_05-09_대표.svg]]

**기억할 세 줄**

1. 한 번에 보낼 수 있는 크기는 길에서 **가장 좁은 링크**가 정해요.
2. 보내는 쪽은 일부러 큰 것을 보내 보고 **돌아온 ICMP로 배워요.**
3. ICMP를 모두 막으면 **작은 것은 되고 큰 것만 사라져요.** 이 상태를 블랙홀이라고 불러요.

## 0. 학습 정보

- **목표**
  - 보내는 쪽이 경로의 최대 크기를 알아내는 방법을 설명해요.
  - "작은 요청은 되고 큰 응답만 멈추는" 장애를 직접 만들고, 세 가지 방법으로 고쳐요.
  - ICMP를 막으면 왜 이 장애가 생기는지 설명해요.
- **선행 지식**: [[04-11_MTU와_Jumbo_Frame|04-11 MTU와 Jumbo Frame]], [[05-07_IPv4_헤더와_단편화|05-07 IPv4 헤더와 단편화]], [[05-08_TTL과_ICMP|05-08 TTL과 ICMP]]
- **난이도**: 어려움
- **관련 장**: [[09-02_TCP_헤더와_옵션|09-02 TCP 헤더와 옵션]], [[10-05_QUIC의_등장_배경과_구조|10-05 QUIC의 등장 배경과 구조]], [[26-03_Overlay와_Underlay|26-03 Overlay와 Underlay]], [[30-20_장애_MTU_불일치|30-20 장애 MTU 불일치]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| PMTUD의 동작 | 3 | 2 | 5 | 3 | 4 |
| PMTU 블랙홀 | 2 | 4 | 5 | 3 | 5 |
| PLPMTUD와 MSS 조정 | 2 | 2 | 4 | 2 | 4 |

## 1. 한 문장 정의

- **경로 MTU(Path MTU, PMTU)는** 출발지에서 목적지까지 지나는 링크의 MTU 가운데 가장 작은 값이에요.
- **PMTUD(Path MTU Discovery, 경로 MTU 탐색)는** DF를 켠 패킷을 보내고, 너무 크다는 ICMP를 받으면 크기를 줄여 경로 MTU를 찾는 방법이에요.
- **PMTU 블랙홀(PMTU black hole)은** 그 ICMP가 도착하지 않아, 큰 패킷이 계속 사라지는데 보내는 쪽이 이유를 모르는 상태예요.
- **PLPMTUD(Packetization Layer PMTUD)는** ICMP에 기대지 않고 TCP나 QUIC이 여러 크기를 시험해 찾는 방법이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 높이 제한 표지판이 없는 터널
> - 트럭이 짐을 높게 싣고 출발해요. 터널 앞의 직원이 "높이 3미터까지만 됩니다"라고 전화로 알려 줘요.
> - 기사는 짐을 낮춰 다시 와요. 그다음부터는 처음부터 3미터로 실어요.
> - 그런데 **직원의 전화선이 끊겨 있으면** 본사는 왜 배송이 안 되는지 몰라요. 작은 승용차는 잘 지나가니 길은 멀쩡해 보여요.

**비유와 다른 점**: 트럭은 돌아오지만 큰 패킷은 **그 자리에서 버려져요.** 보낸 쪽에는 "답이 없다"는 사실만 남아요.

## 3. 등장 배경

단편화는 나쁘고([[05-07_IPv4_헤더와_단편화|05-07 IPv4 헤더와 단편화]]) 경로의 MTU는 미리 알 수 없어요. 그래서 1990년의 RFC 1191이 **일부러 실패해 보고 배우는** 방법을 정했어요. IPv6는 라우터가 나누지 않으니 이 방법이 필수예요.

문제는 "안전을 위해 ICMP를 막는" 관습이었어요. 알려 주는 메시지가 막히면 이 방법은 조용히 망가져요.

| 문서 | 한 일 |
|---|---|
| RFC 4821(2007) | ICMP가 전달되지 않으면 연결이 멈춘다고 짚고, ICMP 없이 찾는 방법을 정했어요 |
| RFC 8899(2020) | 그 방법을 UDP 위의 프로토콜까지 넓혔어요. QUIC이 쓸 수 있어요 |

## 4. 핵심 개념

### 4.1 큰 것을 보내 보고, 거절당하면 줄여요

- **시작**: **첫 링크의 MTU**를 경로 MTU로 가정하고 모든 패킷에 DF(나누지 마)를 켜요.
- **거절**: 다음 링크에 못 싣는 라우터는 버리고 ICMP Type 3 Code 4를 보내요. 그 안에 **다음 링크의 MTU**를 적어요.
- **줄이기**: 보낸 쪽은 그 값으로 줄여 다시 보내요.
- **다시 키우기**: 경로가 바뀌어 더 커졌을 수도 있으니 가끔 큰 크기를 시험해요. RFC 1191은 줄인 뒤 5분 안에는 하지 말라고 해요.

IPv6에서는 ICMPv6 Type 2(Packet Too Big)가 같은 일을 해요.

### 4.2 알림이 막히면 큰 것만 멈춰요

![[네트워크_05-09_증상.svg]]

연결은 되니 방화벽 문제로 보이지 않고, 작은 것은 되니 서버 문제로 보이지 않아요. TLS 핸드셰이크도 수천 바이트짜리 인증서를 보내다 멈춰요. **"SSH 로그인은 되는데 `ls -l`을 치면 멈춘다"가** 이 장애의 유명한 모습이에요.

### 4.3 고치는 방법은 네 가지예요

| 방법 | 무엇을 바꾸나 | 장점 | 한계 |
|---|---|---|---|
| ICMP 허용 | 방화벽, 보안 그룹, ACL에서 Type 3 Code 4(IPv6는 Type 2) | 원인을 고쳐요 | 내가 관리하지 않는 구간은 못 바꿔요 |
| MSS 조정(MSS clamping) | 중간 라우터가 SYN의 MSS 값을 줄여요 | 양 끝을 안 건드려요. VPN에서 흔해요 | TCP에만 돼요 |
| 끝의 MTU 줄이기 | 서버나 컨테이너의 인터페이스 | 확실하고 단순해요 | 다른 목적지에도 작게 보내요 |
| PLPMTUD | Linux의 `tcp_mtu_probing`, QUIC | ICMP가 필요 없어요 | TCP는 몇 번 잃은 뒤에 시작해요 |

MSS는 TCP가 연결을 맺을 때 서로 알리는 "한 번에 받을 수 있는 데이터의 크기"예요([[09-02_TCP_헤더와_옵션|09-02 TCP 헤더와 옵션]]).

## 5. 내부 구조

Linux는 목적지마다 알아낸 값을 **경로 예외**로 적어 둬요. 기본 보관 시간은 10분이에요(`net.ipv4.route.mtu_expires` 600초).

```text
$ ip route get 172.28.26.20
172.28.26.20 via 172.28.24.2 dev eth0 src 172.28.24.10
    cache expires 597sec mtu 1300
```

- **TCP가 쓰는 법**: 헤더 40바이트를 뺀 만큼 데이터를 담아요. 1,300이면 1,260바이트예요. 타임스탬프 옵션을 쓰면 12바이트를 더 빼요.
- **위조를 막는 법**: 가짜 ICMP로 크기를 지나치게 줄이지 못하게 아래 한계(`net.ipv4.route.min_pmtu`, 552)를 둬요. TCP는 메시지에 담긴 순서 번호가 자기 것인지도 확인해요.

## 6. 내부 동작 원리

PC와 서버의 MTU는 1,500이고 두 라우터 사이만 1,300이에요.

### 6.1 연결을 맺을 때는 중간의 좁은 링크를 아무도 몰라요

SYN에 "나는 1,460바이트까지 받는다"(MSS)를 적어요. 양 끝이 1,500이라 서로 1,460으로 정해요. **MSS는 양 끝의 사정만 담아요.**

### 6.2 알림이 오면 한 번 만에 고쳐져요

r1은 1,500바이트를 버리고 "1,300까지만"이라는 ICMP를 보내요. PC의 커널이 1,300을 적고 크기를 줄여 **바로 다시 보내요.** 사용자는 거의 느끼지 못해요.

### 6.3 알림이 막히면 같은 크기로 되풀이해요

![[네트워크_05-09_재전송.svg]]

PC는 답이 없으니 손실이라고 생각해 **같은 1,500으로** 다시 보내요. 기다리는 시간을 두 배씩 늘리다가([[09-09_재전송과_RTO|09-09 재전송과 RTO]]) 애플리케이션의 타임아웃이 먼저 터져요.

### 6.4 TCP가 스스로 의심하게 할 수도 있어요

PLPMTUD를 켜면 되풀이되는 손실을 보고 "크기 문제일 수도 있다"고 의심해요. 훨씬 작은 크기로 보내 보고, 도착하면 조금씩 키우며 알맞은 크기를 찾아요.

## 7. 시각화

```mermaid
sequenceDiagram
    participant P as PC (MTU 1500)
    participant R as r1 (다음 링크 1300)
    participant S as 서버
    P->>S: SYN과 짧은 요청 (작아서 통과)
    P->>R: 1,500바이트, DF
    alt ICMP가 도착
        R-->>P: ICMP 3/4 "MTU 1300"
        P->>S: 1,300바이트로 다시 (성공)
    else ICMP가 막힘
        R--xP: ICMP 사라짐
        P->>R: 1,500바이트 재전송, 또 재전송
        Note over P: 멈춘 것처럼 보여요
    end
```

## 8. 실제 데이터 예시

### 8.1 정상이면 tracepath가 1,300을 배워요

r1이 알려 준 순간 `pmtu 1500`이 `pmtu 1300`으로 바뀌어요.

```text
 1?: [LOCALHOST]                      pmtu 1500
 1:  172.28.24.2                                 0.112ms
 2:  172.28.24.2                                 0.011ms pmtu 1300
 2:  172.28.25.3                                 0.073ms
 3:  172.28.26.20                                0.035ms reached
```

### 8.2 블랙홀이면 ss -ti에 1,500이 그대로 남아요

멈춘 연결을 보내는 쪽에서 봤어요.

| 볼 곳 | 해석 |
|---|---|
| `pmtu:1500` | 아직도 1,500이라고 믿어요. **블랙홀의 증거**예요 |
| `bytes_acked:1` | 데이터가 하나도 도착하지 않았어요(1은 SYN) |
| `backoff:3`, `rto:1632` | 재전송 간격이 세 번 늘어 1.6초가 됐어요 |
| `49152`(Send-Q) | 보내지 못한 데이터가 쌓였어요 |

> [!quote]- 원본: `ss -ti`에서 필요한 부분
> ```text
> 0  49152  172.28.24.10:53378  172.28.26.20:9000  timer:(on,088ms,3)
>    rto:1632 backoff:3 mss:1448 pmtu:1500 bytes_sent:28464 bytes_retrans:11584 bytes_acked:1
>    unacked:12 retrans:1/8 lost:11 notsent:32272
> ```

## 9. 실제 코드 및 설정 예시

**경로의 MTU를 찾는 명령이에요.** 보내는 데이터는 MTU에서 28(IP 20 + ICMP 8)을 뺀 값이에요. 목적지와 크기가 바꿀 값이에요.

```bash
ping -c 1 -M do -s 1472 api.example.com      # Linux
ping -c 1 -D -s 1472 api.example.com         # macOS
tracepath -n api.example.com                 # 자동으로 찾아요(Linux)
```

**TCP가 스스로 찾게 하는 설정이에요.** 0은 끔, 1은 블랙홀로 보일 때만, 2는 항상이에요.

```bash
sudo sysctl -w net.ipv4.tcp_mtu_probing=1
```

**라우터나 VPN 서버에서 MSS를 조정하는 nftables 규칙이에요.** `inet filter forward` 체인이 이미 있다고 가정해요.

```bash
nft add rule inet filter forward tcp flags syn \
  tcp option maxseg size set rt mtu
```

실습 이미지에는 nftables가 없어서 이 규칙은 실행하지 않았어요. 실습에서는 같은 효과를 `ip route`의 `advmss`로 확인해요.

**AWS 네트워크 ACL을 직접 관리한다면** 들어오고 나가는 규칙에 "사용자 지정 ICMP, Type 3(Destination Unreachable), Code 4"를 넣어요. AWS 문서가 PMTUD에 필요하다고 안내하는 규칙이에요.

## 10. 장점과 단점

| 방법 | 장점 | 단점 |
|---|---|---|
| PMTUD | 경로가 허락하는 가장 큰 크기를 빨리 찾아요 | ICMP가 도착해야 해요 |
| PLPMTUD | 중간 장비와 상관없이 돼요 | 찾는 동안 손실을 겪어요. 프로토콜이 확인 응답을 가져야 해요 |
| 처음부터 작게 | 탐색이 필요 없어요 | 헤더 비율이 늘어 대량 전송의 효율이 조금 떨어져요 |

## 11. 관련 기술과 비교

| 기준 | MSS | PMTU |
|---|---|---|
| 무엇의 한계인가 | 양 끝이 받을 수 있는 TCP 데이터 | 경로 전체에서 가장 작은 링크 |
| 어떻게 정하나 | SYN에서 서로 알려요 | 실패하며 배워요 |
| 중간의 좁은 링크를 아나 | 몰라요 | 알아요 |
| 관계 | 실제로는 둘 중 작은 쪽을 써요 | |

## 12. 실제 서비스 적용 사례

- **사내 VPN**: 터널의 헤더 때문에 경로 MTU가 1,400 안팎이 돼요. VPN 장비가 MSS를 조정해 줘요. 이 설정이 빠지면 "VPN에서만 특정 사이트가 안 열린다"가 돼요.
- **쿠버네티스 오버레이**: Pod의 MTU를 노드보다 작게(VXLAN이면 50 작게) 잡아요. 클러스터를 옮긴 뒤 큰 응답만 실패하면 여기부터 봐요([[26-03_Overlay와_Underlay|26-03 Overlay와 Underlay]]).
- **점보 프레임을 쓰는 VPC**: VPC 안은 9,001, 인터넷과 VPN은 1,500이에요. 나갈 때 PMTUD가 줄여 줘요.
- **QUIC과 HTTP/3**: 첫 패킷을 1,200바이트 이상으로 채워 보내서 그 크기가 지나가는지부터 확인해요. 못 지나는 경로라면 브라우저는 TCP의 HTTP/2로 돌아가요([[10-05_QUIC의_등장_배경과_구조|10-05 QUIC의 등장 배경과 구조]]).

## 13. 장애 상황과 해결 방법

**상황**: 협력사 API를 부르는데 짧은 조회는 되고, 큰 목록을 받을 때만 `Read timed out`이 나요. 협력사 서버 로그에는 200으로 응답했다고 남아 있어요.

- **원인**: 응답 방향의 경로 MTU가 작고, 그쪽 방화벽이 ICMP를 막아 협력사 서버가 크기를 줄이지 못해요.
- **확인**
  - `curl -o /dev/null -w '%{size_download} %{time_total}\n'`로 받은 바이트를 봐요. 0이거나 작은 값에서 멈춰요.
  - `ping -M do -s 1472`부터 줄여 가며 통과하는 크기를 찾아요. **내가 보내는 방향**의 값이니, 반대 방향은 협력사가 확인해야 해요.
  - 받는 쪽 `tcpdump`에서 작은 패킷은 오는데 큰 데이터의 순서 번호에 빈틈이 있는지 봐요.
- **임시 해결**: 내 서버의 인터페이스 MTU나 그 목적지 경로의 `advmss`를 줄여요. 내가 SYN에 작은 MSS를 적으니 **상대가 작게 보내요.** 협력사가 고칠 때까지 내 쪽만으로 풀 수 있어요.
- **근본 해결**: ICMP Type 3 Code 4를 허용하거나 VPN 장비에서 MSS를 조정해요.
- **재발 방지**: 연동 점검 목록에 "64KB 이상의 응답 받기"를 넣어요. 작은 상태 확인만으로는 찾지 못해요.

## 14. 자주 하는 오해

| 오해 | 실제 |
|---|---|
| MSS를 서로 맞추니 MTU 문제가 없다 | 양 끝만 알아요. 중간의 좁은 링크는 **알 방법이 없어요** |
| ping이 되니 MTU는 정상이다 | 작은 ping은 항상 지나가요. `-M do -s 1472`처럼 크기를 정해 보세요 |
| MTU는 양쪽 서버에서만 맞추면 된다 | 경로 전체의 가장 작은 값이 정해요. 방향마다 다를 수도 있어요 |
| ICMP를 막아도 TCP는 문제없다 | 큰 패킷이 사라져요. PLPMTUD를 켜지 않은 Linux 서버라면 멈춰요 |
| 경로 MTU는 한 번 찾으면 끝이다 | 경로가 바뀌면 달라져요. Linux는 10분 뒤 다시 확인해요 |

## 15. 실습

> [!example] 큰 전송만 멈추는 장애 만들고 고치기
> - **목적**: 블랙홀을 재현하고 세 가지 방법으로 고쳐요.
> - **환경**: Docker 29.10, Linux 6.18, `netlab:1`. 격리된 실습 네트워크만 써요.
> - **파일**: `_examples/05-01/compose.yaml`, `_examples/05-09/send.sh`(PC에서 서버로 1MB를 TCP로 보내요. 최대 15초쯤 걸려요)

**좁은 링크만 있을 때: `Frag needed (mtu = 1300)`가 나오고, 1MB 전송은 성공해요.**

```bash
cd _examples/05-01
docker compose up -d
docker compose exec r1 ip link set eth1 mtu 1300
docker compose exec r2 ip link set eth0 mtu 1300
docker compose exec pc ping -c 2 -M do -s 1400 172.28.26.20
sh ../05-09/send.sh
```

> [!quote]- 원본: ping 두 번과 전송의 결과
> ```text
> From 172.28.24.2 icmp_seq=1 Frag needed and DF set (mtu = 1300)
> ping: local error: message too long, mtu=1300
> server가 받은 바이트: 1000000
> ```

처음 ping은 라우터가 알려 줬고, 그다음은 **PC의 커널이 배운 값으로** 미리 막았어요.

**ICMP까지 막으면 작은 ping은 되는데 받은 바이트는 0이에요.** r1이 PC로 보내는 ICMP만 버리게 하고, PC가 배운 값을 지웠어요.

```bash
docker compose exec r1 ip rule add iif lo to 172.28.24.10 blackhole
docker compose exec pc sh -c 'ip link set eth0 down; ip link set eth0 up
ip route replace default via 172.28.24.2'
docker compose exec pc ping -c 1 172.28.26.20
sh ../05-09/send.sh
```

**TCP가 스스로 찾게 하면 다시 1000000이에요.** ICMP는 여전히 막혀 있어요. 몇 초 멈췄다가 풀리고 `TcpExtTCPMTUPSuccess`가 늘어요.

```bash
PROBING=1 docker compose up -d pc
sh ../05-09/send.sh
docker compose exec pc nstat -az | grep MTUP
```

**받는 쪽이 작은 MSS를 알리면 멈춤 없이 1000000이에요.** PC의 탐색은 다시 껐어요.

```bash
docker compose up -d pc
docker compose exec server ip route change default via 172.28.26.3 advmss 1260
sh ../05-09/send.sh
docker compose exec server ip route change default via 172.28.26.3
```

**보내는 쪽의 MTU를 1,300으로 줄여도 1000000이에요.**

```bash
docker compose exec pc ip link set eth0 mtu 1300
sh ../05-09/send.sh
```

**치우기**: `docker compose down`

**실패할 때 확인할 것**: ICMP를 막았는데도 성공해 버리면 PC가 1,300을 기억하는 거예요. `ip route get 172.28.26.20`에 `mtu 1300`이 남았는지 보고 `eth0`를 껐다 켜세요.

## 16. 핵심 요약

- 경로 MTU는 가장 좁은 링크가 정하고, DF와 ICMP로 배워요.
- ICMP가 막히면 작은 것은 되고 큰 것만 멈추는 블랙홀이 돼요.
- ICMP 허용, MSS 조정, MTU 줄이기, PLPMTUD로 고쳐요.
- MSS는 양 끝의 약속이라 중간의 좁은 링크를 몰라요.

- 실무에서 특히: 연동 시험에 큰 응답을 꼭 넣어요.
- 면접에서 특히: "연결은 되는데 데이터가 안 온다"의 후보로 PMTU 블랙홀을 말하고 확인 방법까지 답해요.
- 장애 분석에서 특히: `ping -M do -s 크기`와 `ss -ti`의 `pmtu`, `retrans`를 봐요.

## 17. 이해도 검증

**객관식**

1. PMTU 블랙홀에서 성공하는 것은? (가) 1MB 파일 받기 (나) TCP 3-Way Handshake (다) 큰 인증서가 오가는 TLS (라) 수백 KB의 JSON 응답
2. 중간 라우터가 SYN의 값을 고쳐 문제를 피하는 방법은? (가) NAT (나) MSS 조정 (다) Keepalive (라) ECMP

**단답형**

3. 경로에 MTU 9,001, 1,500, 1,420, 9,001인 링크가 있어요. 경로 MTU는?
4. MTU가 1,420인지 확인하려면 `ping -M do -s` 뒤에 얼마를 넣어야 하나요?

**서술형**

5. ICMP를 모두 막은 방화벽이 어떻게 장애를 만드는지 쓰세요.

**동작 원리 설명**

6. 내 서버의 `advmss`를 줄이면 **상대가 보내는** 패킷이 작아지는 이유를 설명하세요.

**장애 분석**

7. 새 VPN을 거친 뒤부터 `https://git.example.com` 접속이 TLS 단계에서 멈춰요. `nc -vz git.example.com 443`은 성공해요. 확인 순서를 쓰세요.

> [!success]- 정답과 해설
> - **블랙홀에서 성공하는 것**: (나)예요. 핸드셰이크의 패킷은 작아서 지나가요.
> - **SYN의 값을 고치는 방법**: (나)예요. MSS clamping이라고 해요.
> - **경로 MTU**: 가장 작은 값인 1,420이에요.
> - **1,420인지 확인할 크기**: 1,420 - 20 - 8 = 1,392예요. 이 크기는 되고 1,393은 안 되면 1,420이에요.
> - **ICMP를 모두 막은 방화벽**: 큰 패킷을 버린 라우터가 보낸 "더 작게 보내라"는 ICMP가 방화벽에서 버려져요. 보내는 쪽은 크기가 문제인 줄 모르고 같은 크기를 재전송하다 타임아웃이 나요. 작은 패킷은 지나가서 네트워크가 정상으로 보여 찾기 어려워요.
> - **`advmss`와 상대의 크기**: `advmss`는 내가 SYN이나 SYN-ACK에 적는 "내가 받을 수 있는 최대 크기"를 정해요. 상대는 그 값을 넘겨 보내지 않아요. 그래서 내가 고친 값이 상대의 보내는 크기를 정해요.
> - **VPN 뒤에서 멈춘 TLS**: 이 순서로 봐요.
>   - `curl -v`로 인증서를 받는 단계에서 멈추는지 확인해요.
>   - `ping -M do -s 1472`로 시작해 줄이며 통과하는 최대 크기를 찾고, VPN 인터페이스의 MTU와 비교해요.
>   - `ss -ti`에서 내가 보내는 쪽의 재전송인지, `tcpdump`에서 받는 쪽의 빈틈인지 봐요.
>   - VPN 인터페이스의 MTU를 찾은 값으로 줄여 풀리면 원인이 맞아요. VPN 장비에서 MSS 조정을 요청해요.

## 18. 예상 기술 면접 질문

**Q1. 연결은 되는데 큰 응답만 받지 못해요. 무엇을 의심하나요?**

- 답변: 경로 MTU 블랙홀을 의심해요. 핸드셰이크와 짧은 요청은 작아서 지나가고, 1,500바이트에 가까운 응답은 좁은 링크에서 버려져요. 알려 주는 ICMP가 막혀 보내는 쪽이 줄이지 못해요. 크기를 정한 ping과 `ss -ti`, 패킷 캡처로 확인하고 ICMP 허용이나 MSS 조정으로 풀어요.
- 꼬리 질문: 왜 VPN과 쿠버네티스에서 자주 나오나요? (터널이 헤더를 더해 실을 수 있는 크기가 줄기 때문이에요)

**Q2. MSS와 MTU의 차이를 설명해 주세요.**

- 답변: MTU는 링크가 실을 수 있는 IP 패킷의 최대 크기이고, MSS는 TCP 세그먼트에 담을 수 있는 데이터의 최대 크기예요. IPv4에서 옵션이 없으면 MSS는 MTU에서 40을 뺀 값이에요. MSS는 연결할 때 서로 알려 주지만 중간 링크의 MTU는 반영하지 못해서 PMTUD가 필요해요.
- 꼬리 질문: MSS가 1,460인데 실제로 1,448씩 보내는 이유는요? (타임스탬프 옵션이 12바이트를 써요)

## 19. 참고 자료

2026-12-23에 확인했어요.

- [RFC 1191: Path MTU Discovery](https://www.rfc-editor.org/rfc/rfc1191): 기본 방법, 다음 링크의 MTU를 적는 규칙, 다시 키우는 간격
- [RFC 4821: Packetization Layer Path MTU Discovery](https://www.rfc-editor.org/rfc/rfc4821): ICMP에 기대지 않는 방법
- [RFC 8899: DPLPMTUD](https://datatracker.ietf.org/doc/rfc8899/): UDP 위의 프로토콜과 1,200바이트
- [RFC 8200: IPv6 Specification](https://datatracker.ietf.org/doc/html/rfc8200): 라우터가 나누지 않는 규칙
- [Linux kernel: IP Sysctl](https://docs.kernel.org/networking/ip-sysctl.html): `tcp_mtu_probing`, `min_pmtu`, `mtu_expires`
- [Path MTU Discovery and network ACLs (Amazon VPC)](https://docs.aws.amazon.com/vpc/latest/userguide/path_mtu_discovery.html): 필요한 ICMP 규칙
- [Network MTU for your EC2 instance](https://docs.aws.amazon.com/AWSEC2/latest/WindowsGuide/network_mtu.html): VPC와 인터넷의 MTU
