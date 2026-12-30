---
id: "25-02"
title: "Docker 네트워크 드라이버"
part: "25 Docker 네트워크"
status: 초안
verified: 2026-12-25
lab: "Docker 29.10.2(상자 안에 둘), Ubuntu 24.04(커널 6.18), iperf3"
tags: [network]
aliases: [Docker network driver, bridge 네트워크, host 네트워크, macvlan, ipvlan, overlay, 사용자 정의 브리지, network none]
---

# 25-02. Docker 네트워크 드라이버

**`docker network create`에는 고를 수 있는 종류가 여섯 가지예요. 무엇을 골라야 할까요?**

> **한 문장 답**: 거의 늘 **직접 만든 bridge**예요. 나머지는 bridge로 안 되는 까닭이 분명할 때 하나씩 꺼내요.

![[네트워크_25-02_대표.svg]]

**기억할 세 줄**

1. 드라이버는 컨테이너를 **어디에 세울지** 정해요. 서버 뒤, 서버와 한 몸, 서버 옆, 서버 여럿에 걸쳐서예요.
2. 이름을 안 정하고 켠 기본 `bridge`에서는 컨테이너끼리 **이름으로 못 불러요.** 네트워크를 하나 만들어요.
3. `host`는 빠르라고 고르는 것이 아니에요. 칸막이를 통째로 없애는 것이에요.

## 0. 학습 정보

- **목표**
  - 여섯 가지가 컨테이너를 세우는 자리를 그려요.
  - 네트워크를 나눠서 앱끼리 못 부르게 막아요.
  - 상황에 맞는 것을 까닭과 함께 골라요.
- **선행 지식**: [[24-09_Network_Namespace와_veth와_Bridge|24-09 Network Namespace와 veth와 Bridge]], [[25-01_컨테이너_네트워크의_원리|25-01 컨테이너 네트워크의 원리]]
- **난이도**: 보통
- **관련 장**: [[25-03_포트_매핑과_Docker_NAT|25-03 포트 매핑과 Docker NAT]], [[25-05_Docker_DNS와_Compose_네트워크|25-05 Docker DNS와 Compose 네트워크]], [[25-07_Docker_Desktop과_Linux의_차이|25-07 Docker Desktop과 Linux의 차이]], [[26-03_Overlay와_Underlay|26-03 Overlay와 Underlay]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 만든 bridge와 기본 bridge | 2 | 5 | 5 | 4 | 5 |
| 네트워크로 나누기 | 2 | 4 | 5 | 3 | 4 |
| host | 3 | 3 | 4 | 3 | 4 |
| overlay | 4 | 2 | 4 | 3 | 3 |
| macvlan과 ipvlan | 3 | 1 | 3 | 1 | 2 |

## 1. 한 문장 정의

- **네트워크 드라이버(network driver)는** 컨테이너를 바깥과 잇는 방법을 담은 Docker의 부품이에요.
- **사용자 정의 브리지(user-defined bridge)는** `docker network create`로 내가 만든 bridge 네트워크예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 가게를 여는 네 가지 방법
> 건물 안쪽 사무실에 두고 안내 데스크를 거치게 하거나(bridge), 안내 데스크 자리에 앉히거나(host), 길가에 따로 가게를 내거나(macvlan), 다른 건물의 사무실과 전용 통로로 이을 수 있어요(overlay).

**비유와 다른 점**: 건물은 한 번 지으면 못 옮겨요. 컨테이너는 켜 둔 채로 네트워크를 **더 잇거나 뗄 수** 있고, 동시에 여러 곳에 이을 수도 있어요.

## 3. 등장 배경

처음의 Docker에는 스위치 하나(`docker0`)뿐이었어요. 모든 컨테이너가 한곳에 모여 서로 다 보였고, 이름으로 부르려면 `--link`를 하나하나 적었어요.

서버가 여러 대로 늘고, 옛 시스템처럼 회사망의 주소를 바로 받아야 하는 앱도 생겼어요. 그래서 잇는 방법을 부품으로 떼어 내 고르게 했어요.

## 4. 핵심 개념

### 4.1 네트워크를 만들면 이름이 생겨요

같은 앱 둘을 켜고 이름으로 불렀어요.

| 켠 곳 | `wget http://이웃:8080` |
|---|---|
| 기본 `bridge`(안 정함) | `bad address` |
| `docker network create`로 만든 것 | 답이 와요 |

만든 네트워크에는 Docker가 이름을 찾아 주는 DNS를 붙여 줘요([[25-05_Docker_DNS와_Compose_네트워크|25-05 Docker DNS와 Compose 네트워크]]). 컨테이너의 주소가 바뀌어도 이름은 그대로라 [[25-01_컨테이너_네트워크의_원리|25-01 컨테이너 네트워크의 원리]]의 문제가 사라져요.

Compose는 프로젝트마다 네트워크를 하나씩 만들어요. 그래서 Compose에서는 이름이 되고, `docker run`으로 옮기면 안 되는 일이 생겨요.

### 4.2 네트워크는 앱을 나누는 담이기도 해요

`red`와 `blue`를 만들고 앱을 나눠 켰어요.

![[네트워크_25-02_나누기.svg]]

주소를 알아도 못 가요. Docker가 **네트워크 사이의 전달을 막는 규칙**을 넣어 두거든요. 꼭 필요한 앱만 두 곳에 이어요.

```bash
docker network connect red api      # 켜 둔 채로 이어요
```

DB는 `blue`에만, 바깥에 답하는 앱은 둘 다에 두면 앞쪽의 nginx가 뚫려도 DB까지 **바로는** 못 가요.

`--internal`을 붙이면 바깥으로 나가는 길도 없어져요. 기본 경로가 없어서 `Network unreachable`이 나오고, `-p`를 적어도 바깥에서 거절돼요.

### 4.3 host는 칸막이를 없애요

`--network host`로 켜면 새 네트워크 공간을 안 만들어요. 앱이 서버의 카드와 포트를 그대로 써요.

| 달라지는 것 | 본 것 |
|---|---|
| 같은 포트를 둘이 못 써요 | `[Errno 98] Address in use` |
| `-p`가 소용없어요 | `Published ports are discarded when using host network mode` |
| `localhost`가 서버예요 | 서버의 `127.0.0.1`에만 열어 둔 것도 보여요 |

속도는 얼마나 다를까요? 손님까지 재 봤어요(세 번의 가운데 값).

| | bridge | host |
|---|--:|--:|
| 왕복 | 26마이크로초 | 17마이크로초 |
| 처리량 | 14.2Gbps | 16.0Gbps |

왕복이 0.01ms쯤 줄어요. DB 질의 하나가 1ms를 넘는 앱에서는 **안 보이는 차이**예요. 포트를 수천 개 여는 프로그램이나 초당 패킷이 아주 많은 프로그램에서만 값어치가 있어요.

### 4.4 overlay는 서버 여럿을 한 스위치처럼 이어요

서버 둘에서 컨테이너를 하나씩 켜고 이름으로 불렀더니 답이 왔어요. 두 서버 사이의 선을 떠 보면 편지 안에 편지가 있어요.

```text
10.0.10.1.51950 > 10.0.10.2.4789: VXLAN, vni 4097
  10.0.1.2.45588 > 10.0.1.4.8080: Flags [S], … mss 1410
```

바깥 줄이 **서버끼리의 주소**, 안쪽 줄이 **컨테이너끼리의 주소**예요. 이렇게 싸는 방법이 VXLAN이에요([[26-03_Overlay와_Underlay|26-03 Overlay와 Underlay]]).

싸는 데 50바이트가 들어서 컨테이너의 MTU가 **1450**으로 줄어요. 큰 것을 통째로 보내면 `message too long, mtu=1450`이에요.

**언제 깨지나**: 서버 사이의 방화벽이 셋을 열어야 해요. TCP 2377(무리 관리), TCP와 UDP 7946(서로의 소식), **UDP 4789**(싼 편지)예요. 4789만 막히면 이름은 찾는데 연결이 안 돼요.

### 4.5 macvlan은 회사망에 바로 세워요

컨테이너가 자기 MAC 주소를 가지고 서버 옆에 서요. 바깥에서는 진짜 컴퓨터 한 대로 보여요.

```text
198.51.100.20 lladdr 62:d4:4b:c1:9a:ab      ← 서버
198.51.100.50 lladdr 76:9e:56:88:f6:5d      ← 컨테이너
```

바깥의 손님은 `198.51.100.50:8080`으로 **`-p` 없이** 바로 불러요. 그런데 정작 **서버 자신은 못 불러요.** 3초 뒤 시간 초과예요. 리눅스 커널이 그렇게 정해 둔 것이에요.

클라우드에서는 거의 못 써요. 클라우드의 네트워크는 자기가 나눠 준 MAC과 IP가 아니면 버려요.

> [!note]- 더 깊이: ipvlan과 none
> **ipvlan**은 macvlan과 비슷한데 컨테이너들이 **서버와 같은 MAC**을 써요. 스위치가 포트 하나에 MAC을 몇 개까지만 받을 때 골라요. L3 방식으로 쓰면 바깥의 라우터에 길을 직접 넣어 줘야 해요. 이 상자의 커널에는 이 기능이 없어서 돌려 보지 못했어요.
>
> **none**은 `lo`만 있는 네트워크예요. 바깥과 말할 일이 없는 계산 작업이나, 믿을 수 없는 파일을 다루는 작업을 가둘 때 써요.

## 5. 내부 구조

| 드라이버 | 서버에 생기는 것 | 컨테이너의 주소 |
|---|---|---|
| bridge | 스위치(`br-…`)와 veth, NAT 규칙 | Docker가 고른 사설 대역 |
| host | 없음 | 서버의 주소 |
| none | 없음 | 없음(`lo`만) |
| overlay | 숨겨진 공간 안의 스위치와 VXLAN 카드 | 무리 전체가 나눠 쓰는 대역 |
| macvlan | 서버 카드에 붙은 가지 카드 | 회사망의 주소 |

overlay의 컨테이너에는 카드가 **둘**이에요. `eth0`은 서버 사이의 길이고, `eth1`은 바깥(인터넷)으로 나가는 bridge예요. 주소가 둘 보여도 잘못이 아니에요.

## 6. 내부 동작 원리

macvlan의 주소는 Docker가 회사의 DHCP에게 **안 물어보고** 골라요. 범위를 안 정하면 이런 일이 생겨요.

1. `--subnet 198.51.100.0/24`로 네트워크를 만들어요.
2. Docker가 그 안에서 비어 보이는 번호를 하나 줘요.
3. 그 번호를 쓰는 프린터가 이미 있어도 Docker는 몰라요.
4. 같은 주소가 둘이 되어 둘 다 됐다 안 됐다 해요([[04-07_ARP의_변형과_보안|04-07 ARP의 변형과 보안]]).

네트워크 담당에게 **빈 구간을 받아** `--ip-range`로 정해요.

## 7. 시각화

```mermaid
flowchart TB
    A{"컨테이너가 서버<br>여러 대에 있나요?"} -->|"네"| A1["쿠버네티스나<br>overlay"]
    A -->|"한 대"| B{"회사망의 주소를<br>직접 받아야 하나요?"}
    B -->|"네"| B1["macvlan<br>MAC 제한이면 ipvlan"]
    B -->|"아니요"| C{"포트가 수천 개이거나<br>서버의 카드가 필요한가요?"}
    C -->|"네"| C1["host"]
    C -->|"아니요"| D{"네트워크가<br>아예 필요 없나요?"}
    D -->|"네"| D1["none"]
    D -->|"아니요"| D2["직접 만든 bridge"]
```

## 8. 실제 데이터 예시

앱 하나를 두 네트워크에 이은 뒤의 주소예요.

```text
r1  172.18.0.2 (red)
b1  172.19.0.2 (blue)  172.18.0.4 (red)
```

`b1`에는 카드가 둘 생겼어요. `r1`은 `b1`을 172.18.0.4로 만나고, `blue`의 이웃은 172.19.0.2로 만나요. 이름은 둘 다 `b1`이에요. **부른 쪽과 같은 네트워크의 주소**를 DNS가 알려 줘요.

## 9. 실제 코드 및 설정 예시

**명령: 네트워크를 만들고 앱을 켜요.** `shop`을 프로젝트 이름으로, 비밀번호를 내 것으로 바꿔요.

```bash
docker network create shop
docker run -d --name db --network shop \
  -e MARIADB_ROOT_PASSWORD=바꿔요 mariadb:11.8
docker run -d --name api --network shop -p 8080:8080 shop-api:1.4
```

**설정: Compose로 앞과 뒤를 나눠요.** `api`만 두 곳에 있어요. `back`은 바깥으로 나가는 길이 없어요.

```yaml
services:
  nginx: { image: "nginx:1.30", networks: [front], ports: ["80:80"] }
  api:   { image: "shop-api:1.4", networks: [front, back] }
  db:    { image: "mariadb:11.8", networks: [back] }
networks:
  front:
  back: { internal: true }
```

**명령: 회사망에 바로 세워요.** 대역, 라우터, 빈 구간, 카드 이름을 우리 것으로 바꿔요.

```bash
docker network create -d macvlan -o parent=eth0 \
  --subnet 198.51.100.0/24 --gateway 198.51.100.1 \
  --ip-range 198.51.100.48/28 lan
```

## 10. 장점과 단점

| 드라이버 | 좋은 점 | 나쁜 점 |
|---|---|---|
| 만든 bridge | 이름, 나누기, 어디서나 됨 | 바깥에는 `-p`로 문을 내야 해요 |
| host | 주소 변환이 없어요 | 포트가 부딪치고 칸막이가 없어요 |
| overlay | 서버가 달라도 이름으로 불러요 | swarm이 필요하고 MTU가 줄어요 |
| macvlan | 바깥에서 바로 보여요 | 서버 자신과 못 말하고 클라우드에서 안 돼요 |

## 11. 관련 기술과 비교

| | Docker overlay | 쿠버네티스의 CNI |
|---|---|---|
| 묶는 것 | swarm | 쿠버네티스 |
| 주소를 받는 것 | 컨테이너 | Pod |
| 방법 | VXLAN | VXLAN, 라우팅, 클라우드의 주소 가운데 골라요([[26-04_CNI_구현체_비교\|26-04 CNI 구현체 비교]]) |
| 요즘 새로 고르나 | 드물어요 | 대부분 이쪽 |

## 12. 실제 서비스 적용 사례

- **개발 환경**: Compose가 만든 bridge 하나면 충분해요.
- **서버의 지표를 모으는 프로그램**: 서버의 카드를 그대로 봐야 해서 `host`로 켜요.
- **집이나 공장의 장비 연결**: 같은 망에 외치는 방송(브로드캐스트)으로 서로를 찾는 프로그램은 `macvlan`이나 `host`여야 찾아져요.

## 13. 장애 상황과 해결 방법

### 13.1 Compose에서는 되는데 docker run으로 켜면 DB를 못 찾아요

**상황**: `db`라는 이름이 `UnknownHostException`이에요.

**원인**: `docker run`에 `--network`를 안 적어 기본 `bridge`에 들어갔어요. 그곳에는 이름을 찾아 주는 DNS가 없어요.

**확인**: `docker inspect 앱`의 `Networks`가 `bridge`예요.

**임시 해결**: `docker network connect 프로젝트_default 앱`으로 이어요. **근본 해결**: 켤 때 `--network`를 적어요. **재발 방지**: 기본 `bridge`를 안 쓰는 것을 규칙으로 해요.

### 13.2 host로 바꾼 뒤 둘째 앱이 안 떠요

**상황**: 성능을 위해 `host`로 바꿨더니 한 서버에 둘을 못 띄워요.

**원인**: 둘 다 서버의 8080을 열려고 해요.

**확인**: 앱의 로그에 `Address already in use`가 있고 `ss -ltnp`에 첫 앱이 8080을 쓰고 있어요.

**임시 해결**: 둘째의 포트를 바꿔요. **근본 해결**: bridge로 돌아가고 앞에 로드밸런서를 둬요. **재발 방지**: 바꾸기 전에 우리 앱의 응답 시간에서 bridge의 몫을 재요.

### 13.3 overlay에서 이름은 찾는데 연결이 시간 초과예요

**상황**: 같은 서버의 컨테이너끼리는 되는데 다른 서버로는 안 돼요.

**원인**: 새 방화벽 규칙이 서버 사이의 UDP 4789를 막았어요. 이름의 소식은 7946으로 와서 이름은 잘 찾아요.

**확인**: 두 서버에서 `tcpdump -ni eth0 udp port 4789`를 떠요. 보낸 쪽에만 보여요.

**임시 해결**: 두 서버 사이에 UDP 4789를 열어요. **근본 해결**: 방화벽 규칙을 문서의 포트 목록과 맞춰요. **재발 방지**: 서버가 다른 컨테이너끼리의 상태 검사를 하나 둬요.

## 14. 자주 하는 오해

- **"host가 빠르니 운영에서는 host예요."** 차이는 수십 마이크로초예요. 대신 포트 충돌과 넓어진 틈을 얻어요.
- **"기본 bridge와 내가 만든 bridge는 같아요."** 이름 찾기와 나누기가 달라요.
- **"macvlan은 DHCP에서 주소를 받아요."** Docker가 골라요. 겹칠 수 있어요.
- **"internal 네트워크는 서버에서도 못 봐요."** 서버는 스위치에 붙어 있어서 바로 불러져요.
- **"overlay는 암호화돼요."** 기본은 그대로 보여요. `--opt encrypted`를 붙여야 해요.

## 15. 실습

**환경**: [[25-01_컨테이너_네트워크의_원리|25-01 컨테이너 네트워크의 원리]]의 상자예요. `two`는 Docker가 깔린 두 번째 서버를, `join`은 두 서버를 한 무리로 묶는 일을 해요. `server2 명령`은 두 번째 서버에서 돌려요.

**준비: 상자를 켜요.**

```bash
cd _examples/25-01 && . ./lib.sh && . ../25-02/more.sh && up
```

**이름: 기본 bridge에서는 `bad address`, 만든 네트워크에서는 답이 와요.**

```bash
run aa; run bb; call aa http://bb:8080/
server docker network create red > /dev/null
run r1 --network red; run r2 --network red; call r1 http://r2:8080/
```

**나누기: 다른 네트워크는 주소로도 안 되고, 이으면 이름으로 돼요.**

```bash
server docker network create blue > /dev/null; run b1 --network blue; ips b1
call r1 http://172.19.0.2:8080/
server docker network connect red b1; ips b1; call r1 http://b1:8080/
```

**host: `-p`가 버려지고, 둘째 앱은 포트가 부딪쳐 꺼져요.**

```bash
run h1 --network host
server docker run --rm --network host shop:1 2>&1 | tail -1
server docker run --rm --network host -p 9000:8080 shop:1 true
for c in aa h1; do echo "$c $(rtt $c) $(flow $c)"; done
```

**macvlan: 손님은 바로 부르고, 서버 자신은 시간 초과예요.**

```bash
server docker network create -d macvlan -o parent=eth0 \
  --subnet 198.51.100.0/24 --gateway 198.51.100.1 lan > /dev/null
run m1 --network lan --ip 198.51.100.50
guest curl -s http://198.51.100.50:8080/
server curl -sS -m 3 http://198.51.100.50:8080/
```

**overlay: 다른 서버의 `db`가 답하고, 선에는 VXLAN으로 싼 것이 지나가요.**

```bash
up; two; join
server docker network create -d overlay --attachable shopnet > /dev/null
server docker run -d --name web --network shopnet shop:1 > /dev/null
server2 docker run -d --name db -h db --network shopnet shop:1 > /dev/null
sleep 2; (server timeout 3 tcpdump -nn -c 2 -i to2 udp port 4789 2> /dev/null &)
sleep 1; call web http://db:8080/; sleep 2
```

**정리**: `down`

## 16. 핵심 요약

- bridge는 서버 뒤, host는 서버와 한 몸, macvlan은 서버 옆, overlay는 서버 여럿에 걸쳐 세워요.
- 기본 bridge에는 이름이 없어요. 네트워크를 만들어 써요.
- 네트워크를 나누면 서로 못 불러요. 필요한 앱만 두 곳에 이어요.
- 실무에서 특히: 앞쪽과 뒤쪽 네트워크를 나누고 뒤쪽은 `internal`로 해요.
- 면접에서 특히: host의 성능 이득이 작다는 것을 숫자로 말해요.
- 장애 분석에서 특히: 이름은 되고 연결만 안 되면 overlay의 UDP 4789를 봐요.

## 17. 이해도 검증

1. **(객관식)** 서버의 포트와 부딪치는 드라이버는?
   ① bridge ② host ③ overlay ④ none
2. **(단답형)** 켜 둔 컨테이너를 네트워크 하나에 더 잇는 명령은?
3. **(단답형)** overlay가 컨테이너의 패킷을 싸서 보내는 UDP 포트는?
4. **(계산)** 서버 사이의 MTU가 1500이고 VXLAN이 50바이트를 써요. 컨테이너의 MTU와, TCP와 IPv4 헤더 40바이트를 뺀 MSS는?
5. **(계산)** bridge의 왕복이 26, host가 17마이크로초예요. 요청 하나가 DB를 10번 다녀오면 host로 바꿔 얼마를 아끼나요? 응답이 40ms인 앱에서 몇 %인가요?
6. **(서술형)** DB를 `internal` 네트워크에 두면 무엇이 좋아지고 무엇이 불편해지나요?
7. **(동작 원리)** 앱을 두 네트워크에 이으면 이름 하나가 어떻게 네트워크마다 다른 주소로 풀리나요?
8. **(장애 분석)** macvlan으로 켠 앱을 다른 PC에서는 부르는데 그 서버의 nginx는 못 불러요. 까닭과 해결은요?
9. **(설계)** 서버 한 대에 고객사 셋의 앱과 DB를 따로 올려요. 네트워크를 어떻게 나누겠어요?

> [!success]- 정답과 해설
> 1. **포트가 부딪침**: host예요. 서버의 네트워크 공간을 그대로 써서예요.
> 2. **더 잇기**: `docker network connect 네트워크 컨테이너`예요.
> 3. **싼 편지의 포트**: 4789예요.
> 4. **MTU 계산**: 1500 − 50 = 1450, MSS는 1450 − 40 = 1410이에요.
> 5. **아낀 시간**: (26 − 17) × 10 = 90마이크로초 = 0.09ms예요. 40ms의 0.2%쯤이에요.
> 6. **internal의 두 얼굴**: DB가 뚫려도 바깥으로 자료를 바로 못 내보내고, 실수로 `-p`를 적어도 안 열려요. 대신 DB 컨테이너가 바깥에서 무엇을 내려받거나 백업을 바로 올릴 수 없어서 다른 길을 마련해야 해요.
> 7. **네트워크마다의 답**: Docker의 DNS는 물어본 컨테이너가 어느 네트워크에 있는지 알아요. 둘이 함께 있는 네트워크의 주소를 줘요.
> 8. **서버만 못 부름**: 커널이 서버와 macvlan 컨테이너 사이를 막아요. 앱과 nginx를 bridge 네트워크에도 함께 이어 그쪽으로 불러요.
> 9. **고객사 셋**: 고객사마다 `앞`과 `뒤` 네트워크를 만들어 모두 여섯 개예요. nginx 하나를 세 `앞`에 잇고, 앱은 자기 `앞`과 `뒤`에, DB는 자기 `뒤`에만 둬요. `뒤`는 `internal`이에요. 앱끼리는 이름도 주소도 안 닿아요.

## 18. 예상 기술 면접 질문

**Q1. 기본 bridge 네트워크와 사용자 정의 bridge 네트워크의 차이는 무엇인가요?**

- 답변: 사용자 정의 bridge는 내장 DNS로 컨테이너 이름을 해석하고, 네트워크 단위로 격리하며, 실행 중에 연결하고 분리할 수 있어요. 기본 bridge는 모든 컨테이너가 섞이고 이름 해석이 안 돼요. 그래서 실무에서는 사용자 정의 네트워크를 써요.
- 꼬리 질문: 두 사용자 정의 네트워크의 컨테이너가 IP로는 통신할 수 있나요? (Docker가 네트워크 사이의 포워딩을 차단해서 안 돼요. 양쪽에 연결해야 해요.)

**Q2. host 네트워크 모드는 언제 쓰나요?**

- 답변: NAT와 veth를 거치지 않아야 할 만큼 패킷 수가 많거나, 많은 포트를 열거나, 호스트의 인터페이스를 봐야 하는 에이전트에 써요. 격리가 없어지고 포트가 충돌하므로 일반 웹 애플리케이션에는 쓰지 않아요.
- 꼬리 질문: 성능 차이는 얼마나 되나요? (수십 마이크로초 수준이라 대부분의 API에서는 측정 오차에 묻혀요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 이름, 나누기, 포트 충돌, 속도, macvlan, 서버 둘의 overlay와 VXLAN은 상자에서 직접 봤어요. 속도는 한 컴퓨터 안에서 잰 값이라 진짜 카드에서는 달라요. ipvlan, 클라우드에서 macvlan이 막히는 것, 13.3의 막힌 4789는 문서로만 봤어요.

- [Docker Docs: Network drivers](https://docs.docker.com/engine/network/drivers/): 드라이버의 목록과 쓰임
- [Docker Docs: Bridge network driver](https://docs.docker.com/engine/network/drivers/bridge/): 기본과 사용자 정의의 차이
- [Docker Docs: Host network driver](https://docs.docker.com/engine/network/drivers/host/): 버려지는 `-p`
- [Docker Docs: Macvlan network driver](https://docs.docker.com/engine/network/drivers/macvlan/): 서버와 못 말하는 것, 클라우드
- [Docker Docs: Overlay network driver](https://docs.docker.com/engine/network/drivers/overlay/): 열어야 할 포트, 암호화
