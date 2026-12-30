---
id: "25-06"
title: "Docker와 방화벽 규칙"
part: "25 Docker 네트워크"
status: 초안
verified: 2026-12-25
lab: "Docker 29.10.2, Ubuntu 24.04(커널 6.18), ufw 0.36.2, nftables 1.0.9"
tags: [network]
aliases: [ufw와 Docker, DOCKER-USER, ufw가 안 먹어요, firewall-backend, 도커 방화벽]
---

# 25-06. Docker와 방화벽 규칙

**서버의 방화벽(`ufw`)에서 22번만 열어 두었어요. 그런데 컨테이너의 80번에 바깥에서 접속이 돼요. 왜일까요?**

> **한 문장 답**: 컨테이너로 가는 요청은 **방화벽 도구가 지키는 문으로 들어오지 않아요.** 옆문으로 가고, 그 문은 Docker가 이미 열어 두었어요.

![[네트워크_25-06_대표.svg]]

**기억할 세 줄**

1. `-p`로 연 포트는 `ufw deny`로 못 막아요.
2. 막고 싶으면 처음부터 좁게 열거나(`127.0.0.1:`), `DOCKER-USER`에 규칙을 넣어요.
3. `iptables -F`로 규칙을 비우면 Docker의 규칙도 사라져요.

## 0. 학습 정보

- **목표**
  - 컨테이너로 가는 패킷이 어느 문을 지나는지 말해요.
  - `DOCKER-USER`에 "우리 회사만" 규칙을 바르게 넣어요.
  - 새 nftables 방식에서 무엇이 달라지는지 알아요.
- **선행 지식**: [[24-10_Netfilter와_iptables와_nftables|24-10 Netfilter와 iptables와 nftables]], [[24-11_conntrack|24-11 conntrack]], [[25-03_포트_매핑과_Docker_NAT|25-03 포트 매핑과 Docker NAT]]
- **난이도**: 어려움
- **관련 장**: [[07-07_NAT와_방화벽의_차이|07-07 NAT와 방화벽의 차이]], [[26-09_NetworkPolicy와_Egress|26-09 NetworkPolicy와 Egress]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| ufw를 비켜 가는 까닭 | 3 | 4 | 5 | 3 | 5 |
| DOCKER-USER | 2 | 2 | 5 | 2 | 4 |
| 규칙을 비웠을 때 | 2 | 2 | 5 | 1 | 5 |
| nftables 방식 | 2 | 1 | 4 | 1 | 3 |

## 1. 한 문장 정의

- **DOCKER-USER는** Docker가 자기 규칙보다 먼저 보게 비워 둔, 우리가 규칙을 넣는 자리예요.
- **ufw는** Ubuntu에서 방화벽 규칙을 쉬운 말로 적게 해 주는 도구예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 정문의 경비원과 택배 전용 통로
> 경비원은 정문에서 이름을 확인해요. 그런데 택배는 옆 통로로 각 방에 바로 가요. 경비원에게 "아무도 들이지 마"라고 해도 택배는 계속 와요. 통로에 따로 안내문을 붙여야 해요.

**비유와 다른 점**: 통로도 같은 커널이 지켜요. 규칙을 적는 **자리와 차례**가 다를 뿐이에요. 경비원의 능력이 모자란 것이 아니에요.

## 3. 등장 배경

Docker는 컨테이너를 켤 때마다 규칙을 스스로 넣어요. 편하지만 서버 관리자의 도구와 **같은 표를 함께** 쓰게 됐어요.

처음에는 관리자가 규칙을 넣을 자리가 없었어요. 그래서 Docker가 늘 맨 먼저 보는 `DOCKER-USER`를 만들어 두고, 여기는 건드리지 않기로 했어요.

## 4. 핵심 개념

### 4.1 받는 곳이 바뀌면 지나는 문도 바뀌어요

패킷이 서버에 오면 먼저 받는 주소가 바뀌어요([[25-03_포트_매핑과_Docker_NAT|25-03 포트 매핑과 Docker NAT]]). 그 다음에 커널이 문을 골라요.

| 받는 곳 | 문 | `ufw deny incoming` |
|---|---|---|
| 서버 자신(9000) | `INPUT` | 막혀요 |
| 컨테이너(80 → 172.17.0.2:8080) | `FORWARD` | **안 막혀요** |

`ufw status`에는 22번만 적혀 있으니 화면만 보면 막힌 것 같아요. **바깥에서 불러 봐야** 알아요.

### 4.2 Docker가 먼저 허락하면 뒤의 규칙은 안 봐요

![[네트워크_25-06_차례.svg]]

ufw도 `FORWARD`에 규칙을 넣어요. 그런데 차례가 Docker 뒤예요. iptables는 **먼저 맞은 규칙에서 끝나요**([[24-10_Netfilter와_iptables와_nftables|24-10 Netfilter와 iptables와 nftables]]). Docker가 "통과"라고 하면 ufw의 규칙은 읽히지도 않아요.

우리 규칙이 먼저 오는 자리가 `DOCKER-USER`예요.

### 4.3 DOCKER-USER에 적을 때의 함정 두 가지

회사(203.0.113.0/24)만 들어오게 하는 규칙이에요. `eth0`은 바깥 카드의 이름이에요.

```bash
iptables -I DOCKER-USER -i eth0 ! -s 203.0.113.0/24 -j DROP
```

**첫 함정은 포트예요.** `-p 80:8080`으로 열었을 때 80을 막으려고 했어요.

| 적은 것 | 손님은 |
|---|---|
| `--dport 80` | **그대로 들어와요** |
| `--dport 8080` | 막혀요 |
| `-m conntrack --ctorigdstport 80` | 막혀요 |

여기 왔을 때는 이미 8080으로 바뀐 뒤라서 80을 가진 패킷이 없어요. 바깥의 포트로 적으려면 연결 추적 표의 **원래 포트**(`--ctorigdstport`)를 봐요.

**둘째 함정은 답장이에요.** 위의 규칙만 넣으면 컨테이너가 바깥 API를 불렀을 때 **돌아오는 답도** 버려요. 답을 보낸 곳은 회사가 아니니까요. 이미 맺은 연결은 먼저 통과시켜요.

```text
-A DOCKER-USER -m conntrack --ctstate RELATED,ESTABLISHED -j RETURN
-A DOCKER-USER ! -s 203.0.113.0/24 -i eth0 -j DROP
```

### 4.4 규칙을 비우면 이상한 모양으로 반쯤 돼요

`iptables -F`와 `iptables -t nat -F`는 Docker의 규칙까지 지워요.

| 무엇이 | 비운 뒤 |
|---|---|
| 바깥에서 80으로 | 돼요. 그런데 앱이 보는 주소가 **모두 172.17.0.1** |
| ufw를 켜 둔 서버라면 | 시간 초과 |
| 컨테이너에서 바깥으로 | 답이 안 와요 |

규칙이 없으니 요청이 서버의 `docker-proxy`로 가서예요([[25-03_포트_매핑과_Docker_NAT|25-03 포트 매핑과 Docker NAT]]). "사이트는 되는데 접속 제한이 이상해요"로 나타나요.

Docker를 다시 켜면 Docker의 규칙이 돌아와요. **`DOCKER-USER`의 규칙은 안 돌아와요.** 우리가 넣은 것이니까요. 서버를 껐다 켤 때도 같아요.

### 4.5 nftables 방식에서는 ufw도 통과해야 해요

![[네트워크_25-06_두_방식.svg]]

Docker 29부터 `--firewall-backend=nftables`를 고를 수 있어요. 아직 **실험 기능**이에요. Docker가 iptables의 표에 끼어들지 않고 자기 표를 따로 만들어요.

nftables에서는 표마다 문이 따로예요. 한 표가 "통과"라고 해도 **다른 표의 문이 남아 있어요.** 그래서 ufw를 켜면 컨테이너로 오는 요청도, 컨테이너가 나가는 요청도 막혀요.

| 하고 싶은 것 | iptables 방식 | nftables 방식 |
|---|---|---|
| 내 규칙의 자리 | `DOCKER-USER` | 없음. **내 표를 따로** 만들어요 |
| ufw로 막기 | 안 돼요 | 돼요 |
| ufw에서 허락하기 | 필요 없음 | `ufw route allow … port 8080` |

> [!note]- 더 깊이: nftables에서 회사만 들어오게 하는 표
> 차례를 `filter - 1`로 적어 Docker의 표보다 먼저 봐요. `ct state new`라서 답장은 안 걸려요.
>
> ```text
> table ip my-guard {
>   chain forward {
>     type filter hook forward priority filter - 1; policy accept;
>     iifname "eth0" ct state new ip saddr != 203.0.113.0/24 drop
>   }
> }
> ```
>
> Docker의 표(`ip docker-bridges`)는 고치지 않아요. Docker가 언제든 다시 써요.

## 5. 내부 구조

iptables 방식에서 `FORWARD`에 붙은 순서예요.

| 차례대로 | 누가 적나 | 하는 일 |
|---|---|---|
| `DOCKER-USER` | 우리 | 처음에는 비어 있어요 |
| `DOCKER-FORWARD` | Docker | 연 포트와 이어진 연결을 통과시켜요 |
| `ufw-before-forward`와 나머지 | ufw | Docker와 상관없는 전달만 여기까지 와요 |
| 정책 `DROP` | Docker나 ufw | 아무 데도 안 맞은 것을 버려요 |

정책이 `DROP`인 것은 좋은 일이에요. 서버가 아무 패킷이나 넘겨주는 라우터가 되지 않게 해요.

## 6. 내부 동작 원리

회사 밖의 192.0.2.77이 `198.51.100.20:80`을 불렀어요. 위의 두 규칙이 있어요.

1. `PREROUTING`에서 받는 곳이 172.17.0.2:8080으로 바뀌어요.
2. 서버의 것이 아니니 `FORWARD`로 가요. ufw의 `INPUT` 규칙은 안 지나요.
3. `DOCKER-USER`의 "이어진 연결인가요?"에 안 맞아요. 처음 온 SYN이에요.
4. "eth0으로 왔고 회사가 아닌가요?"에 맞아서 버려요.
5. 192.0.2.77은 답을 못 받고 시간 초과가 돼요.

## 7. 시각화

연 포트를 어떻게 좁힐지 고르는 길이에요.

```mermaid
flowchart TB
    A{"컨테이너만<br>쓰나요?"} -->|"네"| A1["-p를 지워요"]
    A -->|"아니요"| B{"이 서버에서만<br>쓰나요?"}
    B -->|"네"| B1["-p 127.0.0.1:포트:포트"]
    B -->|"아니요"| C{"누구나<br>써도 되나요?"}
    C -->|"네"| C1["-p 포트:포트"]
    C -->|"정한 곳만"| D["클라우드의 규칙으로 막고<br>DOCKER-USER로 한 번 더"]
```

## 8. 실제 데이터 예시

ufw로 22번만 열고 바깥에서 불렀어요.

| 부른 포트 | iptables 방식 | nftables 방식 |
|---|---|---|
| 9000(서버의 프로그램) | 시간 초과 | 시간 초과 |
| 80(컨테이너) | **200** | 시간 초과 |

요청 하나를 보낸 뒤 세어 본 패킷이에요. `INPUT`에는 하나도 안 왔어요.

```text
Chain INPUT (policy DROP 0 packets, 0 bytes)
    0     0 ufw-before-input
Chain FORWARD (policy DROP 0 packets, 0 bytes)
   12   910 DOCKER-USER
   12   910 DOCKER-FORWARD
    0     0 ufw-before-forward
```

## 9. 실제 코드 및 설정 예시

**설정: 서버를 켤 때마다 규칙을 다시 넣어요(`/etc/systemd/system/docker-user.service`).** Docker를 다시 켜면 이것도 다시 돌아요. 이 파일은 실행해 보지 않았어요.

```ini
[Unit]
After=docker.service
PartOf=docker.service

[Service]
Type=oneshot
RemainAfterExit=yes
ExecStart=/usr/local/sbin/docker-user.sh

[Install]
WantedBy=docker.service
```

**설정: 넣는 스크립트예요.** `eth0`과 대역을 바꿔요. 먼저 비우고 넣으니 여러 번 돌려도 겹치지 않아요.

```bash
#!/bin/sh
set -e
iptables -F DOCKER-USER
iptables -A DOCKER-USER -m conntrack --ctstate ESTABLISHED,RELATED -j RETURN
iptables -A DOCKER-USER -i eth0 ! -s 203.0.113.0/24 -j DROP
```

**명령: 몇 개나 걸렸는지 봐요.** 숫자가 안 늘면 규칙이 안 맞는 것이에요.

```bash
sudo iptables -L DOCKER-USER -v -n
```

**명령: 지금 어느 방식인지 봐요.**

```bash
docker info | grep 'Firewall Backend'
```

## 10. 장점과 단점

연 포트를 좁히는 네 가지예요.

| | 좋은 점 | 나쁜 점 |
|---|---|---|
| `127.0.0.1:`로 열기 | 가장 단순해요 | 바깥에서 쓸 수 없어요 |
| 클라우드의 규칙 | 서버에 닿기 전에 막아요 | 같은 망 안의 서버끼리는 따로 봐야 해요 |
| `DOCKER-USER` | 서버마다 자세히 정해요 | 서버를 껐다 켜면 다시 넣어야 해요 |
| 앞에 nginx 두기 | 이름과 경로로도 나눠요 | nginx도 돌봐야 해요 |

## 11. 관련 기술과 비교

| | ufw(Ubuntu) | firewalld(RHEL 계열) | 클라우드의 보안 그룹 |
|---|---|---|---|
| 지키는 자리 | 서버의 커널 | 서버의 커널 | 서버 바깥 |
| `-p`로 연 포트 | iptables 방식이면 못 막아요 | Docker가 `docker` 구역을 만들어 허락해요 | **막아요** |
| Docker를 아나 | 몰라요 | 이어서 동작해요 | 상관없어요 |

## 12. 실제 서비스 적용 사례

- **클라우드의 서버**: 보안 그룹에서 80과 443만 열어요. `-p`로 실수해도 바깥에서는 안 닿아요.
- **바깥 방화벽이 없는 서버**: 임대 서버나 사무실의 서버예요. `daemon.json`의 기본 주소를 `127.0.0.1`로 바꾸고 `DOCKER-USER`를 함께 써요.
- **관리 화면**: `127.0.0.1:`로 열고 SSH 터널이나 VPN으로 들어가요.

## 13. 장애 상황과 해결 방법

### 13.1 방화벽으로 막은 DB에 모르는 주소가 접속해요

**상황**: `ufw status`에 3306이 없는데 DB의 기록에 모르는 주소의 로그인 시도가 있어요.

**원인**: DB 컨테이너가 `-p 3306:3306`이에요. ufw를 비켜 가요.

**확인**: 다른 망의 컴퓨터에서 `nc -zv 서버 3306`을 해 봐요. 서버 안에서 하는 확인은 소용없어요.

**임시 해결**: 클라우드의 규칙이나 `DOCKER-USER`로 바로 막아요. **근본 해결**: `-p`를 지우거나 `127.0.0.1:`을 붙여 다시 켜요. 들어온 흔적이 있으면 비밀번호를 바꾸고 자료를 살펴요. **재발 방지**: 바깥에서 열린 포트를 훑는 검사를 자기 서버에 날마다 돌려요.

### 13.2 DOCKER-USER에 규칙을 넣은 뒤 결제가 안 돼요

**상황**: 회사만 들어오게 막은 뒤로 api 컨테이너가 바깥 결제사를 못 불러요. 모두 시간 초과예요.

**원인**: 결제사의 답장이 "회사가 아닌 곳에서 eth0으로 온 것"에 걸려요.

**확인**: `iptables -L DOCKER-USER -v -n`에서 결제를 부를 때마다 `DROP`의 수가 늘어요.

**임시 해결**: 이어진 연결을 통과시키는 규칙을 맨 앞에 넣어요. **근본 해결**: 두 규칙을 한 스크립트로 묶어요. **재발 방지**: 규칙을 바꾼 뒤 들어오는 것과 **나가는 것**을 모두 시험해요.

### 13.3 보안 점검 뒤 모든 손님이 한 주소로 보여요

**상황**: 점검하던 사람이 규칙을 비웠다가 다시 넣었어요. 사이트는 열리는데 로그의 손님이 모두 172.17.0.1이에요.

**원인**: `nat` 표가 비어 요청이 `docker-proxy`로 가요.

**확인**: `iptables -t nat -S DOCKER`에 `DNAT`이 없어요.

**임시 해결**: `systemctl restart docker`로 규칙을 되살려요. 컨테이너도 함께 다시 켜지니 손님이 적을 때 해요. **근본 해결**: 점검 순서에서 `-F`를 빼고, 자기가 넣은 줄만 지워요. **재발 방지**: `DNAT` 규칙의 수를 지켜보고 0이 되면 알려요.

## 14. 자주 하는 오해

- **"ufw가 고장 났어요."** 자기 문은 잘 지켜요. 컨테이너로 가는 길이 그 문을 안 지나요.
- **"`iptables: false`로 끄면 깔끔해요."** Docker의 문서가 말려요. 포트 열기와 바깥으로 나가기를 모두 손으로 해야 해요.
- **"`DOCKER` 체인에 넣으면 돼요."** 컨테이너를 켜고 끌 때 Docker가 고쳐 써요. `DOCKER-USER`에 넣어요.
- **"`127.0.0.1:`로 열었어도 `DOCKER-USER`가 필요해요."** 바깥에서 오는 것은 이미 거절돼요.
- **"컨테이너끼리의 접속도 `DOCKER-USER`로 막는 것이 좋아요."** 네트워크를 나누는 편이 쉬워요([[25-05_Docker_DNS와_Compose_네트워크|25-05 Docker DNS와 Compose 네트워크]]).

## 15. 실습

**환경**: [[25-01_컨테이너_네트워크의_원리|25-01 컨테이너 네트워크의 원리]]의 상자에 ufw를 더했어요. 진짜 내 컴퓨터의 방화벽은 안 바뀌어요. `visit 포트 [주소]`는 바깥에서 불러 보는 짧은 이름이에요. 회사 사람은 203.0.113.10, 모르는 사람은 192.0.2.77이에요.

**준비: 컨테이너 web(80)과 서버의 프로그램(9000)을 켜요.** 처음에는 둘 다 돼요.

```bash
cd _examples/25-06 && . ./more.sh && box
visit 80; visit 9000
```

**ufw 켜기: 9000은 막히고 80은 그대로 들어와요.**

```bash
wall; server ufw status; visit 9000; visit 80
```

**세어 보기: `INPUT`은 0개, `DOCKER-USER`는 12개예요.**

```bash
server iptables -Z; visit 80; server iptables -L INPUT -v -n | head -3
server iptables -L FORWARD -v -n | head -5
```

**포트의 함정: 80으로 적으면 안 막히고 8080으로 적으면 막혀요.**

```bash
rule -i eth0 -p tcp --dport 80 -j DROP; visit 80; unrule
rule -i eth0 -p tcp --dport 8080 -j DROP; visit 80; unrule
rule -i eth0 -p tcp -m conntrack --ctorigdstport 80 -j DROP; visit 80; unrule
```

**답장의 함정: 회사만 허락했더니 나가는 요청도 멈춰요. 한 줄을 더하면 돼요.**

```bash
rule -i eth0 ! -s 203.0.113.0/24 -j DROP
visit 80; visit 80 192.0.2.77; out
rule -m conntrack --ctstate ESTABLISHED,RELATED -j RETURN
out; visit 80 192.0.2.77; rules
```

**규칙 비우기: ufw 없는 새 상자에서 비우면, 되기는 하는데 손님의 주소가 바뀌어요.**

```bash
box; guest curl -sS http://198.51.100.20/
server iptables -F; server iptables -t nat -F
guest curl -sS http://198.51.100.20/
```

**nftables 방식: ufw를 켜면 컨테이너도 막혀요. 허락하면 회사만 들어와요.**

```bash
box --firewall-backend=nftables; wall; visit 80
server ufw route allow proto tcp from 203.0.113.0/24 to any port 8080
visit 80; visit 80 192.0.2.77
server nft list table ip docker-bridges | grep dnat
```

**정리**: `down`

## 16. 핵심 요약

- 컨테이너로 가는 요청은 `INPUT`이 아니라 `FORWARD`를 지나요.
- iptables 방식에서는 Docker의 허락이 먼저라 ufw가 못 막아요.
- `DOCKER-USER`에서는 바뀐 뒤의 포트가 보여요. 이어진 연결을 먼저 통과시켜요.
- 실무에서 특히: 서버 바깥의 규칙(보안 그룹)을 첫 방패로 써요.
- 면접에서 특히: DNAT가 먼저라서 지나는 체인이 달라진다고 말해요.
- 장애 분석에서 특히: 규칙 옆의 숫자가 느는지 봐요.

## 17. 이해도 검증

1. **(객관식)** `-p 80:8080`으로 연 컨테이너로 가는 패킷이 지나는 체인은?
   ① INPUT ② FORWARD ③ OUTPUT ④ 어디도 안 지남
2. **(단답형)** 우리가 넣는 규칙을 Docker가 먼저 보게 비워 둔 체인의 이름은?
3. **(단답형)** `DOCKER-USER`에서 바깥의 원래 포트로 거르려면 쓰는 옵션은?
4. **(계산)** 서버에 `-p 80:8080`, `-p 127.0.0.1:3306:3306`, `-p 6379:6379`가 있고 ufw는 22만 열었어요. 다른 방화벽이 없으면 바깥에서 닿는 포트는 SSH까지 몇 개인가요? iptables 방식이에요.
5. **(계산)** `DOCKER-USER`의 `DROP`이 10분 동안 5,400개 늘었어요. 1초에 몇 개를 버렸나요?
6. **(서술형)** "회사만 허락" 규칙 앞에 이어진 연결을 통과시키는 규칙이 있어야 하는 까닭은요?
7. **(동작 원리)** nftables 방식에서는 ufw가 컨테이너로 가는 요청을 막을 수 있는 까닭은요?
8. **(장애 분석)** 규칙을 정리한 뒤 사이트는 되는데 로그의 손님이 모두 172.17.0.1이에요. 무엇이 사라졌고 어떻게 되살리나요?
9. **(설계)** 보안 그룹이 없는 임대 서버에 사이트(80, 443)와 관리 화면(9090)을 컨테이너로 올려요. 관리 화면은 회사(203.0.113.0/24)만 써요. 어떻게 열겠어요?

> [!success]- 정답과 해설
> 1. **지나는 체인**: FORWARD예요. 받는 곳이 컨테이너로 바뀐 뒤라 서버의 것이 아니에요.
> 2. **우리의 자리**: `DOCKER-USER`예요.
> 3. **원래 포트**: `-m conntrack --ctorigdstport`예요.
> 4. **닿는 포트의 수**: 22, 80, 6379로 3개예요. 3306은 `127.0.0.1:`이라 안 돼요.
> 5. **1초에 버린 수**: 5,400 ÷ 600 = 9개예요.
> 6. **답장이 걸리지 않게**: 컨테이너가 바깥을 불렀을 때 돌아오는 답도 바깥 카드로 들어와요. 보낸 곳이 회사가 아니니 규칙에 걸려 버려져요.
> 7. **문이 따로인 까닭**: nftables는 같은 자리의 체인을 표마다 따로 돌아요. Docker의 표가 통과시켜도 ufw의 표가 버릴 수 있어요.
> 8. **사라진 규칙**: `nat` 표의 `DNAT`이에요. 요청이 `docker-proxy`로 가서 주소가 가려졌어요. Docker를 다시 켜면 규칙이 돌아와요. `DOCKER-USER`에 넣었던 것은 다시 넣어야 해요.
> 9. **임대 서버**: 80과 443은 nginx 컨테이너만 모두에게 열어요. 관리 화면은 `127.0.0.1:9090:9090`으로 열고 SSH 터널이나 VPN으로 들어가는 것이 가장 단순해요. 꼭 바로 열어야 하면 `DOCKER-USER`에 이어진 연결 통과와 "9090은 회사만"을 넣고, 켤 때마다 다시 넣게 해요. 바깥에서 열린 포트를 확인해요.

## 18. 예상 기술 면접 질문

**Q1. ufw로 포트를 막았는데 도커 컨테이너의 포트에 접속되는 이유는 무엇인가요?**

- 답변: 도커가 PREROUTING에서 목적지를 컨테이너 주소로 바꾸기 때문에 패킷은 INPUT이 아니라 FORWARD 체인을 지나요. ufw의 incoming 규칙은 INPUT에 있어서 적용되지 않고, FORWARD에서도 도커의 허용 규칙이 먼저 평가돼요. 막으려면 127.0.0.1에만 게시하거나 DOCKER-USER 체인 또는 클라우드 보안 그룹을 써요.
- 꼬리 질문: DOCKER-USER에서 호스트 포트로 필터링하면요? (DNAT 이후라 컨테이너 포트가 보여요. 원래 포트는 conntrack의 `--ctorigdstport`로 확인해요.)

**Q2. 운영 서버에서 iptables 규칙을 초기화하면 도커에 어떤 영향이 있나요?**

- 답변: DNAT와 MASQUERADE, 포워딩 허용 규칙이 함께 지워져요. 외부 요청이 docker-proxy를 거치면서 클라이언트 IP가 가려지거나 막히고, 컨테이너의 외부 통신이 끊겨요. 도커 데몬을 재시작하면 도커의 규칙은 다시 만들어져요.
- 꼬리 질문: 직접 넣은 DOCKER-USER 규칙은요? (복구되지 않아요. 부팅과 재시작 때 다시 넣는 장치가 필요해요.)

## 19. 참고 자료

2026-12-25에 확인했어요. ufw를 켠 뒤의 결과와 패킷 수, `DOCKER-USER`의 두 함정, 규칙을 비운 뒤와 Docker를 다시 켠 뒤, nftables 방식에서 ufw가 막는 것과 `my-guard` 표는 상자에서 직접 봤어요. firewalld는 문서로만 봤고, 9절의 systemd 파일은 실행해 보지 않았어요. 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Docker Docs: Packet filtering and firewalls](https://docs.docker.com/engine/network/packet-filtering-firewalls/): ufw와 어긋나는 까닭, firewalld, `iptables: false`를 말리는 까닭
- [Docker Docs: Docker with iptables](https://docs.docker.com/engine/network/firewall-iptables/): `DOCKER-USER`와 `--ctorigdstport`
- [Docker Docs: Docker with nftables](https://docs.docker.com/engine/network/firewall-nftables/): 실험 기능, 자기 표, `DOCKER-USER`가 없는 것
