---
id: "24-01"
title: "Linux 네트워크 구조"
part: "24 Linux 네트워크와 실습"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Ubuntu 24.04, iproute2 6.1, curl 8.5"
tags: [network]
aliases: [Linux 네트워크 설정, 네트워크 인터페이스, 루프백, lo, eth0, resolv.conf, nsswitch.conf, etc hosts, netplan, NetworkManager, systemd-resolved, getent]
---

# 24-01. Linux 네트워크 구조

**"이름을 못 찾았어요"라는 오류가 났어요. 정말 DNS가 문제일까요?**

> **한 문장 답**: 아닐 수 있어요. 카드가 꺼져도, 길이 없어도 같은 오류가 나요. 넷을 차례로 봐야 어디인지 알아요.

![[네트워크_24-01_대표.svg]]

**기억할 세 줄**

1. 안 될 때는 **카드부터** 차례로 봐요. 앞의 것이 없으면 뒤의 것도 안 돼요.
2. 바로 난 오류는 **내 컴퓨터가** 포기한 것이고, 몇 초 뒤의 오류는 보냈는데 답이 없는 것이에요.
3. 명령으로 바꾼 것은 다시 켜면 사라져요. 남기려면 **설정 파일에** 적어요.

## 0. 학습 정보

- **목표**
  - 리눅스가 패킷을 보내기 전에 보는 네 가지를 하나씩 확인해요.
  - 오류의 글과 걸린 시간으로 망가진 곳을 좁혀요.
  - 설정이 어디에 적혀 있고 누가 적는지 알아요.
- **선행 지식**: [[01-01_네트워크란_무엇인가|01-01 네트워크란 무엇인가]], [[05-10_라우터와_기본_게이트웨이|05-10 라우터와 기본 게이트웨이]], [[11-04_DNS_캐시의_층|11-04 DNS 캐시의 층]]
- **난이도**: 보통
- **관련 장**: [[06-01_라우팅과_포워딩|06-01 라우팅과 포워딩]], [[17-04_NIC에서_애플리케이션까지|17-04 NIC에서 애플리케이션까지]], [[24-02_ip_명령어|24-02 ip 명령어]], [[24-06_dig와_이름_해석_도구|24-06 dig와 이름 해석 도구]], [[24-13_종합_진단_실습|24-13 종합 진단 실습]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 네트워크 카드와 루프백 | 4 | 4 | 5 | 3 | 5 |
| 이름을 찾는 차례 | 3 | 5 | 5 | 4 | 5 |
| 설정이 사는 곳 | 2 | 3 | 5 | 2 | 4 |

## 1. 한 문장 정의

- **네트워크 인터페이스는**(Network Interface) 커널이 패킷을 내보내고 받는 문이에요. 진짜 카드일 수도 있고 소프트웨어일 수도 있어요.
- **루프백은**(Loopback) 자기 자신에게 보내는 문이에요. 이름은 `lo`, 주소는 `127.0.0.1`이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 편지를 보내기 전에 필요한 것
> 우체통(카드)이 있고, 보내는 사람 주소(내 IP)가 있고, 어느 우체국에 넘길지(게이트웨이) 알고, 받는 사람의 주소를 주소록(DNS)에서 찾아야 해요. 우체통이 없으면 나머지가 다 맞아도 편지는 못 떠나요.

**비유와 다른 점**: 주소록도 **편지로 물어봐요.** 그래서 우체통이 고장 나면 "주소를 못 찾았어요"라는 말을 먼저 들어요. 오류의 글에 속는 까닭이 이것이에요.

## 3. 등장 배경

앱은 `connect("api.example.com", 443)`만 불러요. 카드가 몇 개인지, 공유기의 주소가 무엇인지는 몰라요. 그것을 커널이 표로 들고 있고, 그 표를 채우는 일을 여러 프로그램이 나눠 맡아요.

앱이 몰라도 되는 만큼 오류도 **두루뭉술하게** 나와요. 그래서 표를 직접 볼 줄 알아야 해요.

## 4. 핵심 개념

### 4.1 카드에는 진짜와 가짜가 있어요

![[네트워크_24-01_카드들.svg]]

`ip -br link`를 치면 이 이름들이 나와요. 어디까지가 우리 컴퓨터의 진짜 카드인지는 이름으로 짐작해요.

| 이름 | 무엇 |
|---|---|
| `eth0`, `ens5`, `enp3s0` | 진짜 카드나 클라우드가 준 카드. `en`은 유선, `p3s0`은 꽂힌 자리 |
| `wlan0`, `wlp2s0` | 무선 |
| `br-…`, `docker0` | Docker가 만든 가상 스위치 |
| `veth…` | 컨테이너와 이어진 선의 바깥쪽 끝([[24-09_Network_Namespace와_veth와_Bridge\|24-09 Network Namespace와 veth와 Bridge]]) |
| `tun0`, `wg0` | VPN 프로그램 |

`UP`과 `LOWER_UP`은 달라요. `UP`은 **내가 켰다는** 뜻이고 `LOWER_UP`은 **선이 이어졌다는** 뜻이에요. `UP`인데 `NO-CARRIER`이면 케이블이나 상대 쪽을 봐요.

### 4.2 루프백이 꺼지면 내 주소로도 못 가요

`lo`를 끄고 두 곳에 가 봤어요.

| 간 곳 | 결과 |
|---|---|
| `127.0.0.1:9000`의 웹 서버 | 3초를 기다려도 답이 없음 |
| `192.168.0.10`(**내 카드의 주소**) | 답이 없음 |

내 주소로 가는 패킷은 카드로 안 나가고 `lo`로 돌아와요. 그래서 랜선을 뽑아도 내 주소로는 ping이 돼요. **"내 주소로 ping이 되니 카드는 멀쩡해요"는 틀린 추리예요.**

### 4.3 같은 오류가 네 곳에서 나요

한 곳씩 망가뜨리고 같은 명령을 쳤어요.

![[네트워크_24-01_같은_오류.svg]]

curl의 말은 모두 같았어요.

```text
curl: (6) Could not resolve host: api.example.com
```

**다른 것은 시간이에요.**

- **0초**: 보낼 길이 없어서 커널이 바로 거절했어요. 네트워크에는 아무것도 안 나갔어요.
- **3~6초**: 다음 기계의 MAC 주소를 물었는데 답이 없었어요. 커널은 3초를 묻고 포기해요([[04-06_ARP의_동작_원리|04-06 ARP의 동작 원리]]).
- **10초**: DNS 서버까지는 갔는데 답이 조용히 없을 때예요. 5초씩 두 번 물어요.

> [!note]- 더 깊이: DNS 서버를 여럿 적으면 몇 초인가
> 서버마다 5초씩일 것 같지만 재 보니 달랐어요. glibc는 뒤의 서버일수록 기다림을 서버 수로 나눠 줄여요.
>
> | 죽은 서버 뒤에 산 서버 | 첫 답까지 |
> |---|--:|
> | 하나 죽고 둘째가 답함 | 5초 |
> | 둘 죽고 셋째가 답함 | 8초 |
> | 둘 다 죽음 | 20초 뒤 포기 |
> | 둘 죽고 셋째가 답함, `timeout:1` | 2초 |
>
> 앱이 라이브러리를 직접 가진 언어(Go 등)는 다를 수 있어요.

### 4.4 이름은 DNS보다 파일에서 먼저 찾아요

`/etc/hosts`에 틀린 주소를 한 줄 적었더니 두 도구의 답이 갈렸어요.

| 명령 | 답 | 보는 곳 |
|---|---|---|
| `getent hosts api.example.com` | 198.51.100.**99** | **앱과 같은 차례** |
| `dig +short api.example.com` | 198.51.100.20 | DNS 서버만 |

curl은 틀린 99로 가다가 실패했어요. "dig로는 맞게 나오는데 앱은 안 돼요"의 흔한 까닭이에요. **앱이 보는 값은 `getent`로 확인해요.**

차례는 `/etc/nsswitch.conf`에 적혀 있어요. `files`가 `/etc/hosts`예요.

```text
hosts:          files dns
```

### 4.5 명령으로 바꾼 것은 잠깐만 살아요

카드를 껐다가 바로 켰어요. 그 사이에 **기본 길이 사라졌어요.**

| | 끄기 전 | 다시 켠 뒤 |
|---|---|---|
| 주소 | 192.168.0.10 | 192.168.0.10 |
| 우리 동네로 가는 길 | 있음 | 있음 |
| 기본 길(192.168.0.1) | 있음 | **없음** |

카드의 주소에서 저절로 나오는 길은 다시 생겼지만, 사람이나 프로그램이 넣은 길은 커널이 되살리지 않아요. 그래서 **기억하고 다시 넣어 주는 프로그램이** 필요해요.

| 프로그램 | 주로 쓰는 곳 | 설정 |
|---|---|---|
| NetworkManager | 데스크톱, RHEL 계열 서버 | `nmcli`, `/etc/NetworkManager/` |
| systemd-networkd | 서버, 클라우드 이미지 | `/etc/systemd/network/` |
| netplan | Ubuntu. 앞의 둘에게 **시키는** 프로그램 | `/etc/netplan/*.yaml` |

**컨테이너에는 이런 프로그램이 없어요.** Docker와 쿠버네티스가 컨테이너를 만들 때 한 번 채워 줘요.

## 5. 내부 구조

커널이 들고 있는 표와 그것을 보는 곳이에요.

| 표 | 보는 명령 | 파일로 보면 |
|---|---|---|
| 카드 | `ip link` | `/sys/class/net/` |
| 주소 | `ip addr` | |
| 길 | `ip route` | `/proc/net/route`(숫자가 16진수로 뒤집혀 있어요) |
| 이웃의 MAC | `ip neigh` | `/proc/net/arp` |
| 소켓 | `ss` | `/proc/net/tcp` |

**DNS는 이 표에 없어요.** 커널은 이름을 몰라요. 이름을 찾는 일은 앱 안에 함께 들어 있는 라이브러리(glibc)가 `/etc/resolv.conf`를 읽어서 해요. 자바의 `InetAddress`도 이 길을 거쳐요.

`/etc/resolv.conf`에 `127.0.0.53`이 적혀 있으면 systemd-resolved가 가운데에서 받는 것이에요. 진짜 서버의 주소는 `resolvectl status`로 봐요. `nameserver`는 셋까지만 쓰여요.

## 6. 내부 동작 원리

`curl https://api.example.com`을 쳤을 때, 첫 패킷이 떠나기까지예요. `strace`로 본 차례 그대로예요.

1. `/etc/nsswitch.conf`를 읽어요. 파일 먼저, 그다음 DNS예요.
2. `/etc/resolv.conf`에서 DNS 서버의 주소 `192.0.2.53`을 얻어요.
3. `/etc/hosts`를 봐요. 적혀 있으면 여기서 끝나요.
4. `192.0.2.53:53`으로 물어요. **여기서부터 커널의 표를 써요.**
5. 커널이 길의 표에서 `192.0.2.53`을 찾아요. 기본 길이라 `192.168.0.1`에게 넘겨요.
6. 이웃의 표에서 `192.168.0.1`의 MAC을 찾아요. 없으면 ARP로 물어요.
7. `eth0`으로 내보내요. 보내는 주소는 `eth0`의 `192.168.0.10`이에요.

DNS의 답을 받으면 이번에는 `198.51.100.20`으로 다섯 번째부터의 일을 되풀이해요. **DNS 질문도 똑같은 카드와 길을 쓰니,** 길이 없으면 이름부터 실패해요.

## 7. 시각화

안 될 때 보는 차례예요.

```mermaid
flowchart TB
    A{"ip -br link<br>eth0이 UP?"} -->|"아니요"| A1["케이블, 카드 켜기"]
    A -->|"네"| B{"ip -br addr<br>주소가 있나요?"}
    B -->|"아니요"| B1["DHCP, 설정 파일"]
    B -->|"네"| C{"ip route<br>default가 있나요?"}
    C -->|"아니요"| C1["게이트웨이 설정"]
    C -->|"네"| D{"서버의 주소로<br>ping이 되나요?"}
    D -->|"아니요"| D1["ip neigh로 게이트웨이,<br>그다음 바깥쪽"]
    D -->|"네"| E["getent hosts 이름<br>resolv.conf, /etc/hosts"]
```

`ping`을 막아 둔 서버도 많아요. 그때는 `ping` 대신 `curl --resolve`로 주소를 직접 줘서 견줘요([[24-05_curl과_wget|24-05 curl과 wget]]).

## 8. 실제 데이터 예시

노트북의 `ip addr show eth0`이에요.

```text
2: eth0@if3: <BROADCAST,MULTICAST,UP,LOWER_UP> mtu 1500 …
    link/ether 00:00:5e:00:53:10 brd ff:ff:ff:ff:ff:ff
    inet 192.168.0.10/24 scope global eth0
       valid_lft forever preferred_lft forever
```

| 글 | 뜻 |
|---|---|
| `eth0@if3` | 가상 선이라 반대쪽 끝이 있어요. 그쪽 번호가 3이에요 |
| `mtu 1500` | 한 번에 보내는 가장 큰 크기 |
| `link/ether` | 이 카드의 MAC 주소 |
| `/24` | 앞의 24비트가 같으면 우리 동네 |
| `scope global` | 바깥에서도 쓰는 주소. `lo`는 `scope host` |
| `valid_lft forever` | 손으로 넣은 주소. DHCP로 받았으면 **남은 초가** 나와요 |

## 9. 실제 코드 및 설정 예시

**명령: 넷을 한 번에 봐요.** 새 서버에 들어가면 먼저 치는 네 줄이에요.

```bash
ip -br link
ip -br addr
ip route
getent hosts api.example.com
```

**결과: 노트북에서.**

```text
lo      UNKNOWN  00:00:00:00:00:00 <LOOPBACK,UP,LOWER_UP>
eth0@if3  UP     00:00:5e:00:53:10 <BROADCAST,MULTICAST,UP,…>
lo      UNKNOWN  127.0.0.1/8
eth0@if3  UP     192.168.0.10/24
default via 192.168.0.1 dev eth0
192.168.0.0/24 dev eth0 proto kernel scope link src 192.168.0.10
198.51.100.20   api.example.com
```

`lo`의 `UNKNOWN`은 고장이 아니에요. 선이라는 것이 없어서 알 수 없다는 뜻이에요.

**설정: Ubuntu에서 고정 주소를 남겨요.** `/etc/netplan/60-static.yaml`이에요. 바꿀 값은 카드 이름과 세 주소예요. 컨테이너에는 netplan이 없어서 이 설정은 문서로만 확인했어요.

```yaml
network:
  version: 2
  ethernets:
    eth0:
      addresses: [192.168.0.10/24]
      routes:
        - to: default
          via: 192.168.0.1
      nameservers:
        addresses: [192.0.2.53]
```

**명령: 원격 서버라면 `apply`보다 `try`를 써요.** 120초 안에 확인을 안 누르면 옛 설정으로 돌아가요. 틀려도 서버에 못 들어가는 일이 없어요.

```bash
sudo netplan try
```

## 10. 장점과 단점

| 이름을 정하는 곳 | 좋은 점 | 나쁜 점 |
|---|---|---|
| `/etc/hosts` | DNS가 없어도 되고 바로 먹어요 | 서버마다 고쳐야 하고, **잊혀요** |
| DNS | 한 곳만 고치면 모두 바뀌어요 | 캐시가 남고, 망가지면 다 안 돼요 |

## 11. 관련 기술과 비교

| | Linux | macOS | 컨테이너, Pod |
|---|---|---|---|
| 카드 보기 | `ip link` | `ifconfig` | `ip link`(없으면 `/sys/class/net`) |
| 길 보기 | `ip route` | `netstat -rn` | `ip route` |
| DNS 설정 | `/etc/resolv.conf` | `scutil --dns` | Docker나 kubelet이 쓴 `/etc/resolv.conf` |
| 앱과 같은 이름 찾기 | `getent hosts` | `dscacheutil -q host` | `getent hosts` |
| 설정을 남기는 곳 | netplan 등 | 시스템 설정 | 이미지나 배포 파일 |

## 12. 실제 서비스 적용 사례

- **작은 이미지의 Pod**: `ip`도 `ping`도 없어요. `cat /etc/resolv.conf`, `getent hosts`는 대개 돼요. 셸조차 없으면 도구가 든 컨테이너를 붙여요(`kubectl debug`).
- **쿠버네티스의 `hostAliases`**: Pod의 `/etc/hosts`에 줄을 넣는 설정이에요. DNS보다 먼저 보이니 잊지 않게 적어 둬요.
- **사이드카와 `localhost`**: 같은 Pod의 두 컨테이너는 `lo`를 함께 써요. 그래서 `127.0.0.1`로 서로 불러요.

## 13. 장애 상황과 해결 방법

### 13.1 서버를 다시 켠 뒤 바깥으로 못 나가요

**상황**: 어제 고친 서버가 재부팅 뒤에 외부 API를 못 불러요. 같은 망의 DB는 돼요.

**원인**: 어제 `ip route add default`로만 길을 넣었어요. 다시 켜면서 사라졌어요.

**확인**: `ip route`에 `default`가 없어요. 바깥 주소로 `ping`하면 **바로** `Network is unreachable`이 나요.

**임시 해결**: 같은 명령으로 다시 넣어요. **근본 해결**: netplan 같은 설정 파일에 적어요. **재발 방지**: 손으로 고친 뒤에는 한 번 다시 켜서 남아 있는지 봐요.

### 13.2 dig는 되는데 앱만 옛 서버로 가요

**상황**: DNS를 바꿨어요. `dig`는 새 주소를 주는데 앱 하나가 옛 서버로 가요.

**원인**: 예전에 시험하느라 `/etc/hosts`에 적은 줄이 남아 있어요.

**확인**: `getent hosts 이름`과 `dig +short 이름`을 견줘요. 다르면 `/etc/hosts`예요. 같으면 앱의 이름 캐시를 봐요([[11-04_DNS_캐시의_층|11-04 DNS 캐시의 층]]).

**임시 해결**: 그 줄을 지워요. **근본 해결**: 시험에는 `curl --resolve`를 써요. **재발 방지**: 서버의 `/etc/hosts`가 바뀌면 알게 해요.

### 13.3 새 요청이 딱 5초씩 늦어요

**상황**: 어제부터 새 연결마다 늦어요. 이미 이어진 연결은 멀쩡해요.

**원인**: `resolv.conf`의 첫 DNS 서버가 죽었어요. 앱마다 5초씩 기다린 뒤에 다음 서버로 가요.

**확인**: `time getent hosts 이름`이 5초예요. `dig @첫서버 이름`은 답이 없고 `dig @둘째서버 이름`은 바로 와요.

**임시 해결**: 죽은 서버의 줄을 내려요. **근본 해결**: `options timeout:1 attempts:2`로 기다림을 줄이고, 서버마다 캐시를 둬요. **재발 방지**: DNS 서버마다 따로 답을 확인하는 알림을 둬요.

## 14. 자주 하는 오해

- **"`Could not resolve host`는 DNS 고장이에요."** 카드, 주소, 길이 없을 때도 같은 말이 나와요.
- **"`dig`가 되면 앱도 돼요."** `dig`는 `/etc/hosts`를 안 봐요.
- **"내 IP로 ping이 되니 카드가 살아 있어요."** 그 패킷은 `lo`로 돌았어요.
- **"`ip` 명령으로 바꾸면 저장돼요."** 커널의 표만 바뀌어요.
- **"`127.0.0.1`은 이 컴퓨터예요."** 컨테이너 안에서는 **그 컨테이너예요.** 옆 컨테이너도, 바깥의 컴퓨터도 아니에요.

## 15. 실습

**환경**: PART 24는 모두 이 상자를 써요. 상자 하나 안에 컴퓨터 여덟 대를 만들고 [[00-03_네트워크_공통_예시_환경|00-03 네트워크 공통 예시 환경]]의 주소를 그대로 붙여요. 상자는 바깥 네트워크와 끊겨 있어서 진짜 인터넷에는 아무것도 안 나가요.

| 이름 | 무엇 | 주소 |
|---|---|---|
| `laptop`, `phone` | 집의 기기 | 192.168.0.10, .11 |
| `router` | 공유기 | 192.168.0.1, 203.0.113.10 |
| `isp`, `dns` | 사업자와 DNS | 203.0.113.1, 192.0.2.53 |
| `cloud`, `lb`, `app` | 클라우드 | 198.51.100.1, .20, 10.0.10.87 |

**준비: 상자를 켜요.** 처음에는 이미지를 만드느라 1분쯤 걸려요. `on 이름 명령`은 그 컴퓨터에서 명령을 돌려요.

```bash
cd _examples/24-01 && . ./lib.sh && up
```

**넷을 보기: 카드, 주소, 길, 이름이 차례로 나와요.**

```bash
on laptop ip -br link; on laptop ip -br addr
on laptop ip route; on laptop getent hosts api.example.com
on laptop curl -s https://api.example.com/bikes/123
```

**길을 없애기: 0초 만에 이름부터 실패해요.** 옆 기기(`phone`)로는 돼요.

```bash
on laptop ip route del default
time on laptop curl -sS https://api.example.com/bikes/123
on laptop ping -c 1 192.168.0.11 | tail -2
on laptop ping -c 1 198.51.100.20
```

**틀린 게이트웨이: 3초를 기다리고, 이웃의 표에 `FAILED`가 남아요.**

```bash
on laptop ip route add default via 192.168.0.99
time on laptop curl -sS --resolve api.example.com:443:198.51.100.20 \
  https://api.example.com/bikes/123
on laptop ip neigh
on laptop ip route replace default via 192.168.0.1
```

**조용한 DNS: 10초 뒤에 실패해요.** `quiet`은 그 포트로 온 것을 말없이 버리게 하고 `loud`가 되돌려요.

```bash
quiet dns udp 53
time on laptop curl -sS https://api.example.com/bikes/123
loud dns
```

**`/etc/hosts`가 이겨요: `getent`와 `dig`의 답이 달라요.**

```bash
town sh -c 'echo "198.51.100.99 api.example.com" >> /etc/hosts'
on laptop getent hosts api.example.com
on laptop dig +short api.example.com
```

**루프백과 껐다 켜기: 내 주소로도 못 가고, 켜면 기본 길이 없어요.**

```bash
on laptop ip link set lo down
on laptop ping -c 1 -W 1 192.168.0.10 | tail -2
on laptop ip link set lo up
on laptop ip link set eth0 down; on laptop ip link set eth0 up
on laptop ip route
on laptop ip route add default via 192.168.0.1
```

**이름을 찾는 차례: 파일 셋을 읽고 나서 DNS로 가요.**

```bash
on laptop strace -e trace=openat,connect getent ahostsv4 \
  www.example.com 2>&1 | grep -E 'etc/(ns|res|hosts)|htons'
```

**정리**: `down`

## 16. 핵심 요약

- 카드, 주소, 길, 이름을 차례로 봐요.
- 오류의 글보다 **걸린 시간이** 더 많은 것을 말해 줘요. 0초는 내 컴퓨터, 3초는 이웃, 10초는 조용한 DNS예요.
- 앱이 보는 이름은 `getent`, DNS만 보려면 `dig`예요.
- 명령은 잠깐, 설정 파일은 오래가요.
- 실무에서 특히: 원격 서버의 주소를 바꿀 때는 `netplan try`를 써요.
- 면접에서 특히: 이름을 찾는 차례(`nsswitch`, `hosts`, `resolv.conf`)를 말할 수 있어야 해요.
- 장애 분석에서 특히: `Could not resolve host`를 보면 길부터 확인해요.

## 17. 이해도 검증

1. **(객관식)** `curl`이 0초 만에 "이름을 못 찾았어요"라고 해요. 가장 그럴듯한 것은?
   ① DNS 서버가 느려요 ② 기본 길이 없어요 ③ 서버가 꺼졌어요 ④ 인증서가 끝났어요
2. **(단답형)** 앱과 같은 차례로 이름을 찾아 주는 명령은?
3. **(단답형)** `ip link`에서 케이블이 안 이어졌을 때 보이는 말은?
4. **(계산)** `resolv.conf`에 서버가 하나이고 조용히 죽었어요. 기본 설정(5초씩 두 번)에서 앱은 몇 초 뒤에 포기하나요? `timeout:1 attempts:2`이면요?
5. **(계산)** `192.168.0.10/24`인 컴퓨터가 `192.168.1.20`으로 보내요. 이 주소는 우리 동네인가요? 패킷은 어느 MAC으로 가나요?
6. **(서술형)** 랜선을 뽑아도 내 IP로 ping이 되는 까닭은요?
7. **(동작 원리)** 카드를 껐다 켜면 `192.168.0.0/24`의 길은 돌아오는데 기본 길은 왜 안 돌아오나요?
8. **(장애 분석)** 컨테이너에서 호스트의 DB(`localhost:3306`)에 못 붙어요. 호스트에서는 돼요. 왜인가요?
9. **(설계)** 서버 100대의 DNS 서버 주소를 바꿔야 해요. 어떤 차례로 하나요?

> [!success]- 정답과 해설
> 1. **0초의 실패**: 기본 길이 없는 것이에요. DNS가 느리면 몇 초가 걸리고, 서버와 인증서는 이름을 찾은 뒤의 일이에요.
> 2. **앱과 같은 차례**: `getent hosts`예요.
> 3. **안 이어진 케이블**: `NO-CARRIER`예요.
> 4. **포기할 때까지**: 5 × 2 = 10초예요. 바꾸면 1 × 2 = 2초예요.
> 5. **다른 동네**: 앞의 24비트가 `192.168.0`과 `192.168.1`로 달라요. 게이트웨이의 MAC으로 보내요.
> 6. **내 IP로 ping**: 목적지가 내 주소면 커널이 카드로 안 내보내고 `lo`로 돌려요.
> 7. **안 돌아오는 길**: 동네로 가는 길은 주소와 `/24`에서 커널이 저절로 만들어요. 기본 길은 바깥에서 넣어 준 값이라 커널은 다시 만들 근거가 없어요.
> 8. **컨테이너의 `localhost`**: 컨테이너는 자기만의 `lo`가 있어요. `localhost`는 그 컨테이너 자신이에요. 호스트의 주소나 `host.docker.internal`을 써요.
> 9. **100대의 DNS**: 새 서버가 답하는지 `dig @새서버`로 먼저 봐요. 설정 파일을 자동화 도구로 고치되 한 대, 열 대, 나머지로 나눠요. 대마다 `getent`로 확인하고, 옛 서버는 묻는 곳이 없어질 때까지 켜 둬요.

## 18. 예상 기술 면접 질문

**Q1. 서버에서 외부 API 호출이 실패할 때 어떤 순서로 확인하나요?**

- 답변: 인터페이스 상태, IP, 라우팅, DNS 순서로 봐요. `ip -br addr`와 `ip route`로 기본 경로를 확인하고, 상대 IP로 직접 접속해 네트워크와 DNS 문제를 나눠요. 즉시 실패면 로컬 라우팅, 몇 초 뒤 실패면 응답 없음으로 좁혀요.
- 꼬리 질문: `dig`는 되는데 애플리케이션이 실패하면요? (`/etc/hosts`와 `nsswitch.conf`, 런타임의 DNS 캐시를 봐요.)

**Q2. 루프백 인터페이스는 왜 필요한가요?**

- 답변: 같은 호스트 안의 통신을 물리 장치 없이 같은 소켓 API로 하게 해 줘요. 자기 IP로 보내는 패킷도 루프백을 지나요. 외부에 열고 싶지 않은 서비스는 `127.0.0.1`에만 바인딩해요.
- 꼬리 질문: 컨테이너에서 `127.0.0.1`에 바인딩하면 어떻게 되나요? (그 컨테이너 안에서만 보여서 포트를 열어도 밖에서 못 들어와요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 오류의 글과 걸린 시간, `strace`의 차례는 직접 봤어요. netplan, NetworkManager, systemd-resolved, macOS의 명령은 문서로만 봤어요.

- [man7: resolv.conf(5)](https://man7.org/linux/man-pages/man5/resolv.conf.5.html): 서버 셋까지, 5초, 두 번
- [glibc: res_send.c](https://raw.githubusercontent.com/bminor/glibc/master/resolv/res_send.c): 뒤의 서버일수록 기다림을 나누는 곳
- [freedesktop.org: systemd-resolved.service](https://www.freedesktop.org/software/systemd/man/latest/systemd-resolved.service.html): `127.0.0.53`의 뜻
- [Ubuntu: netplan(5)](https://manpages.ubuntu.com/manpages/focal/man5/netplan.5.html): `addresses`, `routes`, `nameservers`, 뒤에서 일하는 두 프로그램
- [Netplan: tutorial](https://netplan.readthedocs.io/en/1.1.2/netplan-tutorial/): `netplan try`의 120초
