---
id: "24-10"
title: "Netfilter와 iptables와 nftables"
part: "24 Linux 네트워크와 실습"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Ubuntu 24.04(커널 6.18), iptables 1.8.10(nf_tables), nftables 1.0.9"
tags: [network]
aliases: [Netfilter, 넷필터, iptables, nftables, nft, DROP과 REJECT, INPUT FORWARD OUTPUT, 리눅스 방화벽]
---

# 24-10. Netfilter와 iptables와 nftables

**8080번을 막는 규칙을 넣었는데 요청이 계속 들어와요. 규칙이 고장 난 걸까요?**

> **한 문장 답**: 아니에요. 패킷이 **그 검문소를 지나지 않았거나**, 앞에 있는 규칙이 먼저 통과시킨 것이에요.

![[네트워크_24-10_대표.svg]]

**기억할 세 줄**

1. 서버의 앱으로 온 것은 `INPUT`, 컨테이너로 온 것은 `FORWARD`에서 막아요.
2. 규칙은 위에서부터 보고 **처음 맞는 하나**만 일해요. 맞은 패킷의 수로 확인해요.
3. 막을 때는 이미 이어진 연결과 `lo`를 먼저 허락해요. 원격이면 **되돌리기를 예약하고** 바꿔요.

## 0. 학습 정보

- **목표**
  - 패킷이 어느 검문소를 지나는지 말해요.
  - 규칙이 안 듣는 까닭을 맞은 수와 추적으로 찾아요.
  - 서버의 기본 방화벽을 안전하게 바꿔요.
- **선행 지식**: [[07-07_NAT와_방화벽의_차이|07-07 NAT와 방화벽의 차이]], [[24-09_Network_Namespace와_veth와_Bridge|24-09 Network Namespace와 veth와 Bridge]]
- **난이도**: 어려움
- **관련 장**: [[07-03_연결_추적|07-03 연결 추적]], [[07-04_포트_포워딩과_Hairpin_NAT|07-04 포트 포워딩과 Hairpin NAT]], [[24-08_tcpdump와_Wireshark|24-08 tcpdump와 Wireshark]], [[24-11_conntrack|24-11 conntrack]], [[25-06_Docker와_방화벽_규칙|25-06 Docker와 방화벽 규칙]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 지나는 차례 | 3 | 3 | 5 | 4 | 5 |
| 규칙의 순서와 기본값 | 2 | 3 | 5 | 3 | 5 |
| DROP과 REJECT | 2 | 4 | 5 | 4 | 5 |
| 두 도구의 관계 | 1 | 2 | 5 | 2 | 4 |

## 1. 한 문장 정의

- **Netfilter(넷필터)는** 패킷이 커널을 지나는 길의 다섯 곳에 검사할 자리를 둔 리눅스의 기능이에요.
- **`iptables`와 `nft`는** 그 자리에 규칙을 넣는 명령이에요. `nft`가 새 도구이고 `iptables`는 오래된 도구예요.
- **체인(chain)은** 한 자리에서 차례로 볼 규칙의 목록이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 건물의 출입문
> 직원 사무실로 가는 문(`INPUT`), 세입자의 층으로 가는 문(`FORWARD`), 나가는 문(`OUTPUT`)에 경비원이 따로 있어요. 직원 문에 "택배 금지"를 붙여도 **세입자에게 가는 택배는** 그 문을 지나지 않아요.

**비유와 다른 점**: 경비원은 사람을 기억하지만 규칙은 패킷 하나하나를 봐요. "아까 들어온 사람의 답"인지는 따로 적어 둔 표(연결 추적)를 봐야 알아요.

## 3. 등장 배경

방화벽 장비가 앞에 있어도 서버 안에서 막아야 할 때가 있어요. 같은 망의 다른 서버, 서버 안의 컨테이너는 앞의 장비를 지나지 않아요.

`iptables`는 1990년대 끝에 만들어졌어요. 규칙을 한 줄씩 차례로 보는 방식이라 수천 개가 되면 느려졌어요. 그래서 2014년의 커널 3.13부터 nftables가 들어왔어요. 지금의 Ubuntu에서 `iptables`를 치면 **안에서는 nftables로** 저장돼요.

## 4. 핵심 개념

### 4.1 INPUT에서 막아도 컨테이너로는 들어와요

서버의 9080번을 컨테이너의 80번으로 돌리는 규칙(DNAT)을 넣고, 세 가지로 막아 봤어요.

| 넣은 규칙 | 결과 | 맞은 패킷 |
|---|---|--:|
| `INPUT`에서 9080 DROP | **그대로 들어와요** | 0 |
| `FORWARD`에서 9080 DROP | **그대로 들어와요** | 0 |
| `FORWARD`에서 80 DROP | 막혀요 | 1 |

목적지는 `PREROUTING`에서 **먼저** 바뀌어요. 바뀐 목적지가 컨테이너이니 `INPUT`이 아니라 `FORWARD`로 가고, 그때는 포트도 이미 80이에요.

`ufw`로 포트를 막았는데 Docker가 연 포트는 열려 있는 일이 이래서 생겨요. Docker 문서도 둘이 **서로 맞지 않는다고** 적어요. Docker의 포트는 `DOCKER-USER`라는 체인에서 막아요([[25-06_Docker와_방화벽_규칙|25-06 Docker와 방화벽 규칙]]).

### 4.2 처음 맞는 규칙에서 끝나요

![[네트워크_24-10_순서.svg]]

`-A`는 목록의 **맨 뒤에** 더해요. 앞에 허락하는 규칙이 있으면 뒤의 규칙까지 오지 않아요. 앞에 넣으려면 `-I`를 써요.

```bash
iptables -I INPUT -p tcp --dport 8080 -j DROP      # 맨 앞에
iptables -nvL INPUT --line-numbers                 # 차례와 맞은 수
```

규칙이 듣는지는 **맞은 패킷의 수**(`pkts`)로 봐요. 요청을 보냈는데 0이면 순서나 자리가 틀린 것이에요. 끝까지 맞는 것이 없으면 체인의 기본값(`policy`)대로 해요.

### 4.3 막았는데 원래 있던 연결은 살아 있을 수 있어요

보통 맨 앞에 "이미 이어진 연결은 통과"를 둬요. 이 상태에서 8080을 막으니 새 연결은 실패했지만, **이어 둔 연결은 여섯 번 모두 200**이었어요.

```text
새 연결     curl: (28) Connection timed out
이어 둔 연결  200 200 200 200 200 200
```

HTTP keep-alive와 DB 연결 풀은 몇 시간씩 이어져 있어요. 급하게 막아야 할 때는 규칙을 앞에 넣거나, 적어 둔 연결을 지워야 해요([[24-11_conntrack|24-11 conntrack]]).

### 4.4 DROP은 말이 없고 REJECT는 바로 알려 줘요

| 막는 방법 | 손님이 겪는 것 | 걸린 시간 |
|---|---|---|
| `DROP` | `Connection timed out` | 손님의 한도까지 |
| `REJECT` | `Connection refused` | 0.2ms |

- **안쪽 서버끼리는 `REJECT`**: 잘못된 설정을 바로 알아차려요. 스레드가 몇 초씩 묶이지 않아요.
- **인터넷 쪽은 `DROP`**: 답을 안 보내니 훑는 쪽의 시간이 더 걸려요. 숨는 것은 아니에요.

`REJECT`는 앱이 없을 때의 거절과 글이 같아요. 앱이 떠 있는데 거절되면 방화벽의 `REJECT`도 의심해요.

### 4.5 기본을 막음으로 바꾸면 내가 나가는 것도 막혀요

8080만 허락하고 나머지를 버리게 했더니 이렇게 됐어요.

| 한 일 | 8080만 허락 | 두 줄을 더하면 |
|---|---|---|
| 밖에서 8080으로 | 돼요 | 돼요 |
| 서버가 밖으로 요청 | **시간 초과** | 돼요 |
| 서버가 자기에게(`127.0.0.1`) | **시간 초과** | 돼요 |

서버가 보낸 요청의 **답도 `INPUT`으로** 들어와요. 그래서 이 두 줄을 늘 맨 앞에 둬요.

```bash
iptables -A INPUT -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT
iptables -A INPUT -i lo -j ACCEPT
```

### 4.6 표가 둘이면 둘 다 통과해야 해요

![[네트워크_24-10_표_둘.svg]]

`nft`에서는 여러 프로그램이 저마다 표를 만들어요. 허락(`accept`)은 **그 체인만** 끝내고, 버림(`drop`)은 전체를 끝내요. `iptables -L`에는 다른 표가 안 보여서 "허락했는데 왜 막히지"가 돼요.

**확인은 `nft list ruleset`으로** 해요. 모든 표가 한꺼번에 나와요.

> [!note]- 더 깊이: iptables-legacy에 숨은 규칙
> 옛 방식(`iptables-legacy`)으로 넣은 규칙은 `nft list ruleset`에도, `iptables -S`에도 안 나와요. 그런데 일은 해요. 8080을 막아 두니 두 곳에 아무것도 없는데 시간 초과가 났어요.
>
> 단서는 `iptables -S`가 찍는 한 줄이에요: `# Warning: iptables-legacy tables present`. 이것이 보이면 `iptables-legacy -S`도 봐요. 두 방식을 한 서버에서 섞지 않아요.

## 5. 내부 구조

체인은 하는 일에 따라 표(table)로 나뉘어요. 같은 자리에서는 **번호가 작은 것부터** 봐요.

| 자리 | 먼저 | 나중 |
|---|---|---|
| `PREROUTING` | 연결 추적(-200) | 목적지 바꾸기 `dstnat`(-100) |
| `INPUT`, `FORWARD`, `OUTPUT` | 고쳐 쓰기 `mangle`(-150) | 거르기 `filter`(0) |
| `POSTROUTING` | 고쳐 쓰기 `mangle`(-150) | 출발지 바꾸기 `srcnat`(100) |

여기서 두 가지가 따라 나와요.

- 거르는 곳에서 보는 **목적지는 바뀐 뒤**의 것이에요. `dstnat`이 앞이라서예요.
- 거르는 곳에서 보는 **출발지는 바뀌기 전**의 것이에요. `srcnat`이 맨 뒤라서예요.

바깥에서 온 원래 포트로 막고 싶으면 연결 추적이 적어 둔 값을 봐요.

```bash
iptables -I FORWARD -p tcp -m conntrack --ctorigdstport 9080 \
  --ctdir ORIGINAL -j DROP
```

## 6. 내부 동작 원리

앱의 서버로 온 SYN 하나를 따라간 기록이에요. `nft`에는 패킷이 지난 규칙을 차례로 찍는 기능(`nftrace`)이 있어요.

```text
ip nat PREROUTING policy accept
ip filter INPUT rule tcp dport 8080 counter … drop (verdict drop)
```

1. `PREROUTING`에는 맞는 규칙이 없어 기본값대로 지나갔어요.
2. 목적지가 이 서버라 `INPUT`으로 왔어요.
3. `10.0.99.0/24`를 허락하는 앞 규칙은 출발지가 달라 넘어갔어요.
4. 8080을 버리는 규칙에 맞아 거기서 끝났어요.

규칙이 수백 개일 때 **눈으로 읽지 않고** 어디서 버려졌는지 아는 방법이에요. 켜는 법은 "실제 코드 및 설정 예시"에 있어요.

## 7. 시각화

"막았는데 들어와요"와 "열었는데 안 돼요"를 함께 푸는 길이에요.

```mermaid
flowchart TB
    A{"내 규칙의 맞은 수가<br>늘어나나요?"} -->|"네"| B["이 규칙은 일해요<br>다른 표와 답하는 길"]
    A -->|"아니요"| C{"앞의 규칙이<br>늘어나나요?"}
    C -->|"네"| D["순서. -I로 앞에"]
    C -->|"아니요"| E{"tcpdump에<br>보이나요?"}
    E -->|"아니요"| F["서버까지 안 왔어요"]
    E -->|"네"| G["다른 자리<br>FORWARD, 바뀐 포트"]
```

## 8. 실제 데이터 예시

`iptables -nvL INPUT`이 찍은 것이에요.

```text
Chain INPUT (policy ACCEPT 0 packets, 0 bytes)
 pkts bytes target  prot opt in  out  source      destination
    7   459 ACCEPT  6    --  *   *    0.0.0.0/0   0.0.0.0/0    tcp dpt:8080
    0     0 DROP    6    --  *   *    0.0.0.0/0   0.0.0.0/0    tcp dpt:8080
```

| 자리 | 뜻 |
|---|---|
| `policy ACCEPT` | 맞는 규칙이 없으면 통과예요 |
| `pkts` | 이 규칙에 맞은 패킷. 요청 하나(연결부터 끝까지)가 7개였어요 |
| `prot 6` | 6은 TCP의 번호예요. 17이면 UDP예요 |
| `in`, `out` | 들어온 카드와 나갈 카드. `*`는 아무거나 |

`-v`를 빼면 **카드와 수가 안 보여요.** `ACCEPT all anywhere anywhere`가 사실은 `lo`만 허락하는 규칙인 것을 놓치기 쉬워요. 늘 `-nv`를 붙여요.

## 9. 실제 코드 및 설정 예시

**설정: 앱 서버의 기본 방화벽이에요(`/etc/nftables.conf`).** 관리하는 곳의 대역(`203.0.113.0/24`)과 로드밸런서의 대역(`10.0.0.0/16`)을 바꿔요.

```text
flush ruleset

table inet filter {
  chain input {
    type filter hook input priority filter; policy drop;

    ct state established,related accept
    ct state invalid drop
    iif "lo" accept
    meta l4proto { icmp, ipv6-icmp } accept
    tcp dport 22 ip saddr 203.0.113.0/24 accept
    tcp dport 8080 ip saddr 10.0.0.0/16 accept
  }
}
```

- `inet`은 IPv4와 IPv6를 함께 다뤄요. `iptables`만 쓰면 IPv6는 `ip6tables`에 **따로** 적어야 해요.
- ICMP를 막으면 큰 패킷이 사라지는 문제(PMTUD)를 만들어요([[05-09_Path_MTU_Discovery|05-09 Path MTU Discovery]]).
- **`flush ruleset`은 모든 표를 지워요.** Docker나 쿠버네티스가 있는 서버에서는 그 규칙까지 사라져요. 그런 서버에서는 이 줄을 빼고 자기 표만 지우고 다시 만들어요.

**명령: 넣기 전에 문법만 검사해요.**

```bash
sudo nft -c -f /etc/nftables.conf
```

**명령: 원격에서 바꿀 때는 되돌리기를 먼저 예약해요.** 60초 안에 새 터미널로 접속되는 것을 확인하면 `kill`로 예약을 지워요.

```bash
sudo sh -c '(echo flush ruleset; nft list ruleset) > /root/before.nft'
sudo sh -c 'sleep 60; nft -f /root/before.nft' & P=$!
sudo nft -f /etc/nftables.conf
# 새 터미널에서 접속되면
sudo kill $P
```

**명령: 패킷이 지나는 규칙을 따라가요.** 8080번의 SYN에 표시를 달아요. 끝나면 표를 지워요.

```bash
sudo nft add table inet watch
sudo nft 'add chain inet watch w { type filter hook prerouting priority -350; }'
sudo nft add rule inet watch w tcp dport 8080 tcp flags syn meta nftrace set 1
sudo nft monitor trace
sudo nft delete table inet watch
```

## 10. 장점과 단점

| | 좋은 점 | 나쁜 점 |
|---|---|---|
| `iptables` | 자료가 많고 Docker와 쿠버네티스가 오래 써 왔어요 | IPv4와 IPv6가 따로예요 |
| `nft` | 한 번에 통째로 바꾸고, 묶음(`{ 80, 443 }`)과 추적이 있어요 | 문법이 낯설고 옛 글이 안 맞아요 |

## 11. 관련 기술과 비교

| | 서버의 방화벽 | 클라우드의 Security Group |
|---|---|---|
| 막는 곳 | 서버의 커널 안 | 서버에 닿기 전 |
| 서버의 `tcpdump`에 | SYN이 **보여요** | 안 보여요 |
| 순서 | 위에서부터 처음 맞는 것 | 순서 없음. 허락만 적어요 |
| 답 | `DROP`이나 `REJECT` | 말없이 버려요 |

`ufw`와 `firewalld`는 새 방화벽이 아니라 `iptables`나 `nft`의 규칙을 **대신 적어 주는** 도구예요. 하나를 골랐으면 그것으로만 바꿔요.

## 12. 실제 서비스 적용 사례

- **Docker**: 네트워크마다 전달과 주소 변환의 규칙을 넣어요. 사람이 규칙을 통째로 지우면 컨테이너의 네트워크가 끊겨요.
- **쿠버네티스의 kube-proxy**: Service의 주소를 Pod로 바꾸는 규칙을 노드마다 넣어요([[26-06_kube-proxy의_동작_방식|26-06 kube-proxy의 동작 방식]]).
- **SSH 지키기**: 22번을 관리하는 곳의 대역에만 열고, 나머지는 클라우드의 방화벽에서도 막아 두 겹으로 둬요.

## 13. 장애 상황과 해결 방법

### 13.1 방화벽을 켠 뒤 서버가 외부 API를 못 불러요

**상황**: 들어오는 요청은 받는데, 앱이 외부 API와 DNS를 부르면 모두 시간 초과예요.

**원인**: 기본을 버림으로 바꾸면서 이미 이어진 연결을 허락하지 않았어요. 답이 `INPUT`에서 버려져요.

**확인**: `tcpdump`에는 답(SYN-ACK)이 보여요. `INPUT`의 `policy DROP` 옆의 숫자가 늘어요.

**임시 해결**: `iptables -I INPUT -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT`. **근본 해결**: 그 줄과 `lo`를 설정 파일의 맨 앞에 넣어요. **재발 방지**: 방화벽을 바꾼 뒤의 점검에 **나가는 요청**도 넣어요.

### 13.2 ufw로 막은 DB가 인터넷에서 열려 있어요

**상황**: `ufw deny 3306`을 했는데 외부 점검에서 3306이 열려 있다고 나와요.

**원인**: DB를 `docker run -p 3306:3306`으로 켰어요. 이 패킷은 `FORWARD`로 가서 `ufw`가 보는 `INPUT`을 안 지나요.

**확인**: `ufw`가 만든 규칙의 맞은 수가 0이에요. `docker ps`에 `0.0.0.0:3306`이 있어요.

**임시 해결**: 클라우드의 방화벽에서 3306을 막아요. **근본 해결**: `-p 127.0.0.1:3306:3306`으로 바꾸거나 포트를 열지 않고 같은 Docker 네트워크로 이어요. **재발 방지**: 바깥에서 열린 포트를 정기적으로 확인해요. 그동안의 접속 기록도 살펴봐요.

### 13.3 방화벽을 고치다가 SSH가 끊겼어요

**상황**: 원격에서 규칙을 지우고 다시 넣는 중에 접속이 끊기고 다시 안 돼요.

**원인**: 기본이 버림인 상태에서 `iptables -F`로 규칙만 지웠어요. **기본값은 `-F`로 안 바뀌어서** 모두 버려졌어요.

**확인**: 클라우드의 콘솔(시리얼 접속)로 들어가 `iptables -S`를 보면 `-P INPUT DROP`만 있어요.

**임시 해결**: 콘솔에서 `iptables -P INPUT ACCEPT`. **근본 해결**: 한 줄씩 바꾸지 않고 파일을 통째로 `nft -f`로 바꿔요. 중간 상태가 없어요. **재발 방지**: 되돌리기를 예약한 뒤에만 바꿔요.

## 14. 자주 하는 오해

- **"`iptables`를 쓰니 nftables와 상관없어요."** Ubuntu 24.04의 `iptables`는 nftables로 저장돼요. `iptables --version`에 `(nf_tables)`가 나와요.
- **"`-L`에 없으니 규칙이 없어요."** `-L`은 `filter` 표만 보여 줘요. 주소 변환은 `-t nat`이고, 다른 표는 `nft list ruleset`이에요.
- **"`DROP`이면 서버가 안 보여요."** 다른 포트가 답하면 있는 것을 알아요. 답이 없다는 것도 "막았다"는 신호예요.
- **"ICMP는 위험하니 다 막아요."** 길의 크기를 알리는 메시지까지 막혀 큰 응답만 멈추는 장애가 나요.
- **"규칙은 저장돼요."** 명령으로 넣은 규칙은 다시 켜면 사라져요. 파일에 적고 서비스(`nftables.service`)를 켜요.

## 15. 실습

**환경**: [[24-01_Linux_네트워크_구조|24-01 Linux 네트워크 구조]]의 상자예요. 앱 서버(`10.0.10.87`)의 규칙을 바꾸고 로드밸런서에서 불러 봐요. `ipt`는 그 서버의 `iptables`, `try 8080`은 불러 보기, `rules INPUT`은 규칙마다 맞은 수예요. 내 컴퓨터의 방화벽은 안 바뀌어요.

**준비: 상자를 켜요.**

```bash
cd _examples/24-01 && . ./lib.sh && . ../24-10/more.sh && up
```

**순서: 뒤에 더한 DROP은 0개, 앞에 넣으면 막혀요.**

```bash
ipt -A INPUT -p tcp --dport 8080 -j ACCEPT
ipt -A INPUT -p tcp --dport 8080 -j DROP; try 8080; rules INPUT
ipt -I INPUT -p tcp --dport 8080 -j DROP; try 8080; ipt -F INPUT
```

**DROP과 REJECT: 1초를 꽉 채우고, 바로 거절돼요.**

```bash
for t in DROP REJECT; do
  ipt -A INPUT -p tcp --dport 8080 -j $t; echo $t; try 8080; ipt -F INPUT
done
```

**컨테이너의 포트: `FORWARD`의 80만 들어요.**

```bash
net_all; web c1; ipt -t nat -A PREROUTING -p tcp --dport 9080 \
  -j DNAT --to-destination 172.18.0.2:80
ipt -A INPUT -p tcp --dport 9080 -j DROP; try 9080; rules INPUT
ipt -A FORWARD -i eth0 -p tcp --dport 80 -j DROP; try 9080; rules FORWARD
ipt -F INPUT; ipt -F FORWARD
```

**이어 둔 연결: 새 연결은 막히고 이어 둔 것은 200이에요.**

```bash
ipt -A INPUT -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT; hold
ipt -A INPUT -p tcp --dport 8080 -j DROP; try 8080; held; ipt -F INPUT
```

**추적: 어느 규칙에서 끝났는지 나와요.**

```bash
ipt -A INPUT -s 10.0.99.0/24 -j ACCEPT
ipt -A INPUT -p tcp --dport 8080 -j DROP; trace 8080
```

**정리**: `down`

## 16. 핵심 요약

- 앱으로 온 것은 `INPUT`, 옮겨 주는 것은 `FORWARD`, 보낸 것은 `OUTPUT`이에요.
- 목적지는 거르기 전에, 출발지는 거른 뒤에 바뀌어요.
- 처음 맞는 규칙에서 끝나고, 맞는 것이 없으면 기본값이에요.
- 허락은 그 체인만 끝내고, 버림은 전체를 끝내요.
- 실무에서 특히: 문법 검사, 되돌리기 예약, 통째로 바꾸기의 차례를 지켜요.
- 면접에서 특히: `DROP`과 `REJECT`를 손님이 겪는 증상으로 설명해요.
- 장애 분석에서 특히: 규칙을 읽기 전에 맞은 수가 느는지부터 봐요.

## 17. 이해도 검증

1. **(객관식)** `docker run -p 9080:80`으로 켠 컨테이너로 가는 요청이 지나는 체인은?
   ① INPUT ② OUTPUT ③ FORWARD ④ 어느 것도 아님
2. **(단답형)** 규칙을 목록의 맨 앞에 넣는 `iptables`의 옵션은?
3. **(단답형)** 모든 표의 규칙을 한꺼번에 보는 명령은?
4. **(계산)** 규칙의 맞은 수가 10:00에 1,200, 10:05에 4,200이에요. 1분에 몇 개가 맞았나요?
5. **(계산)** 앱의 연결 한도가 3초이고 스레드가 200개예요. 방화벽이 상대 서버로 가는 것을 `DROP`하면 이 앱은 초당 몇 요청쯤에서 멈추나요?
6. **(서술형)** 기본을 버림으로 할 때 `ESTABLISHED,RELATED`를 허락해야 하는 까닭은요?
7. **(동작 원리)** `FORWARD`에서 `--dport 9080`이 맞지 않는 까닭은요?
8. **(장애 분석)** `iptables -nvL`에는 8080을 허락하는 규칙의 수가 느는데 연결이 안 돼요. 무엇을 의심하나요?
9. **(설계)** 원격 서버 30대의 방화벽을 바꿔요. 접속을 잃지 않게 절차를 정해 보세요.

> [!success]- 정답과 해설
> 1. **컨테이너로 가는 요청**: `FORWARD`예요. `PREROUTING`에서 목적지가 컨테이너로 바뀌어요.
> 2. **맨 앞에**: `-I`예요.
> 3. **모든 표**: `nft list ruleset`이에요.
> 4. **맞은 속도**: (4,200 − 1,200) ÷ 5 = 600개예요.
> 5. **묶이는 스레드**: 요청마다 스레드가 3초씩 묶이니 200 ÷ 3 ≈ 초당 67요청에서 스레드가 바닥나요. `REJECT`였다면 바로 돌아와서 묶이지 않아요.
> 6. **답의 통로**: 서버가 보낸 요청의 답도 `INPUT`으로 들어와요. 허락하지 않으면 서버가 밖을 부르는 일이 모두 시간 초과가 돼요.
> 7. **바뀐 포트**: 목적지 변환이 `PREROUTING`에서 먼저 일어나 `FORWARD`에서는 포트가 80이에요. 원래 포트는 `--ctorigdstport`로 봐요.
> 8. **허락했는데 막힘**: 다른 `nft` 표나 `iptables-legacy`의 규칙이 버렸을 수 있어요. `nft list ruleset`과 추적으로 봐요. 답이 나가는 `OUTPUT`과 앱도 확인해요.
> 9. **30대 바꾸기**: 파일을 만들어 `nft -c -f`로 검사해요. 한 대에서 되돌리기를 예약하고 바꾼 뒤, 새 접속과 들어오는 요청과 나가는 요청을 확인하고 예약을 지워요. 괜찮으면 몇 대씩 늘려요. 콘솔로 들어가는 길도 미리 확인해 둬요.

## 18. 예상 기술 면접 질문

**Q1. DROP과 REJECT의 차이와 선택 기준을 설명해 주세요.**

- 답변: DROP은 응답 없이 버려서 클라이언트가 타임아웃까지 기다리고, REJECT는 RST나 ICMP로 즉시 거절을 알려요. 내부 서비스 간에는 빠르게 실패하는 REJECT가 장애 전파와 진단에 유리하고, 외부에 노출된 구간은 DROP을 많이 써요.
- 꼬리 질문: 클라이언트에서 둘을 어떻게 구분하나요? (Connection timed out과 Connection refused로 나타나요.)

**Q2. 호스트 방화벽으로 막은 포트가 Docker 컨테이너에서는 열려 있어요. 왜 그런가요?**

- 답변: 게시된 포트는 PREROUTING에서 DNAT되어 목적지가 컨테이너로 바뀌고 FORWARD 체인을 지나요. INPUT 체인에 넣은 규칙은 적용되지 않아요. DOCKER-USER 체인에서 막거나 127.0.0.1에만 게시해요.
- 꼬리 질문: FORWARD에서 막을 때 포트는 어떤 값인가요? (변환된 컨테이너의 포트예요. 원래 포트로 막으려면 conntrack의 원본 정보를 써요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 세 자리에서 막은 결과, 순서와 맞은 수, 이어 둔 연결, `DROP`과 `REJECT`의 시간, 표 둘, 숨은 legacy 규칙, 추적, 되돌리기는 직접 봤어요. 이 상자의 커널에는 IPv6가 없어서 `inet` 표가 IPv6에도 듣는 것은 문서로만 확인했어요. `ufw`와 `firewalld`, Security Group도 돌려 보지 않았어요.

- [netfilter.org: nft(8)](https://www.netfilter.org/projects/nftables/manpage.html): 자리마다의 설명, 번호, `accept`와 `drop`의 범위, `inet`
- [Red Hat Developer: What comes after 'iptables'?](https://developers.redhat.com/blog/2016/10/28/what-comes-after-iptables-its-successor-of-course-nftables/): nftables가 나온 때와 까닭
- [Docker Docs: Packet filtering and firewalls](https://docs.docker.com/engine/network/packet-filtering-firewalls/): `ufw`와 맞지 않는 까닭
- [Docker Docs: Docker with iptables](https://docs.docker.com/engine/network/firewall-iptables/): `DOCKER-USER`, `--ctorigdstport`
