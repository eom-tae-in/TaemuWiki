---
id: "27-03"
title: "라우팅 테이블과 Internet Gateway"
part: "27 AWS 클라우드 네트워크"
status: 초안
verified: 2026-12-25
lab: "작은 AWS(moto 5.2.7, AWS CLI 1.46), Ubuntu 24.04의 네트워크 공간"
tags: [network]
aliases: [인터넷 게이트웨이, IGW, VPC 라우팅 테이블, 기본 라우팅 테이블, blackhole 경로, 출발지·목적지 검사, 게이트웨이 라우팅 테이블]
---

# 27-03. 라우팅 테이블과 Internet Gateway

**서버에 공인 주소까지 붙였는데 왜 밖에서 접속이 안 될까요?**

> **한 문장 답**: 요청은 들어왔어요. 그 서버가 **밖으로 답을 보낼 길**을 몰라서 답이 못 나갔어요.

![[네트워크_27-03_대표.svg]]

**기억할 세 줄**

1. 인터넷과 통하려면 **길, 공인 주소, 보안 그룹의 허락**이 모두 있어야 해요.
2. 맞는 줄이 여럿이면 **가장 좁은 대역**이 이겨요.
3. 테이블을 안 붙인 서브넷은 말없이 **기본 테이블**을 따라요.

## 0. 학습 정보

- **목표**
  - 라우팅 테이블을 읽고 패킷이 어디로 갈지 맞혀요.
  - 인터넷과 안 통할 때 길, 주소, 허락 가운데 무엇이 빠졌는지 찾아요.
  - 두 서버 사이에 방화벽을 끼울 때 필요한 설정을 말해요.
- **선행 지식**: [[06-02_최장_접두사_일치|06-02 최장 접두사 일치]], [[07-01_NAT의_등장_배경과_종류|07-01 NAT의 등장 배경과 종류]], [[27-02_VPC와_서브넷_설계|27-02 VPC와 서브넷 설계]]
- **난이도**: 보통
- **관련 장**: [[06-09_ECMP와_비대칭_라우팅과_정책_라우팅|06-09 ECMP와 비대칭 라우팅과 정책 라우팅]], [[07-07_NAT와_방화벽의_차이|07-07 NAT와 방화벽의 차이]], [[27-04_NAT_Gateway|27-04 NAT Gateway]], [[27-06_Security_Group과_Network_ACL|27-06 Security Group과 Network ACL]], [[27-07_VPC_Peering과_Transit_Gateway|27-07 VPC Peering과 Transit Gateway]], [[27-08_VPC_Endpoint와_PrivateLink|27-08 VPC Endpoint와 PrivateLink]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 가장 좁은 길이 이김 | 5 | 3 | 5 | 4 | 5 |
| 인터넷 게이트웨이의 1:1 NAT | 4 | 4 | 5 | 5 | 4 |
| 기본 테이블 | 2 | 3 | 5 | 3 | 5 |
| 중간 장비 끼우기 | 3 | 1 | 4 | 2 | 3 |

## 1. 한 문장 정의

- **라우팅 테이블은** "이 대역은 저기로"를 적은 표예요. 서브넷마다 하나를 따라요.
- **인터넷 게이트웨이(Internet Gateway, IGW)는** VPC와 인터넷을 잇고, 공인 주소와 사설 주소를 하나씩 짝지어 바꿔 주는 문이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 층마다 붙은 안내판과 정문
> 건물의 층마다 안내판(라우팅 테이블)이 있어요. "거리로 가려면 정문으로"가 적힌 층의 사람만 나갈 수 있어요. 정문의 직원(인터넷 게이트웨이)은 직원 번호를 바깥에서 부르는 이름표로 바꿔 줘요. 이름표가 없는 직원은 정문까지 와도 못 나가요.

**비유와 다른 점**: 손님이 **들어올 때도 답은 안내판을 다시 봐요.** 들어온 문을 기억했다가 그리로 나가지 않아요. 안내판에 없으면 답이 사라져요.

## 3. 등장 배경

회사 건물에서는 라우터 한 대에 모든 길을 적었어요. 그 장비가 고장 나면 모두 끊기고, 서버를 옮기면 길을 다시 적어야 했어요.

VPC에는 고장 날 라우터가 없어요. 서버가 놓인 물리 서버마다 표를 들고 있다가 그 자리에서 결정해요. 우리는 **표만 적어요.** 인터넷 게이트웨이도 한 대의 장비가 아니라서 용량이나 고장을 따로 걱정하지 않아요. AWS도 "대역폭의 제약이 되지 않는다"고 적어요.

## 4. 핵심 개념

### 4.1 가장 좁은 대역이 이겨요

![[네트워크_27-03_포개진_길.svg]]

줄의 순서는 상관없어요. 맞는 줄 가운데 **앞자리가 가장 긴 것**을 골라요([[06-02_최장_접두사_일치|06-02 최장 접두사 일치]]).

- `local`은 VPC 대역 전체라서, 밖을 향한 `0.0.0.0/0`보다 늘 이겨요. VPC 안의 통신이 실수로 밖으로 나가지 않아요.
- 같은 대역이 둘이면 **손으로 적은 것**이 VPN 등에서 저절로 배운 것을 이겨요.

### 4.2 인터넷과 통하는 조건은 셋이에요

퍼블릭 서브넷에 서버 `10.0.0.60`을 새로 두고 하나씩 빼 봤어요.

| 길 | 공인 주소 | 밖으로 부르기 | 멈춘 자리 |
|:-:|:-:|---|---|
| 있음 | **없음** | 안 됨 | 인터넷 게이트웨이 |
| **없음** | 있음 | 안 됨 | 서브넷의 라우팅 테이블 |
| 있음 | 있음 | 됨 | |

셋째 조건은 보안 그룹이에요. 밖에서 **들어오는** 것은 기본으로 막혀 있어요([[27-06_Security_Group과_Network_ACL|27-06 Security Group과 Network ACL]]).

세 가지 모두 증상은 똑같은 **침묵**이에요. AWS는 "길이 없다"는 답을 보내 주지 않아요. 그래서 증상이 아니라 설정을 차례로 봐야 해요.

### 4.3 서버는 자기 공인 주소를 몰라요

![[네트워크_27-03_짝짓기.svg]]

서버 안에서 `ip addr`를 치면 `10.0.0.50`만 보여요. 공인 주소는 인터넷 게이트웨이가 들고 있는 **짝의 표**에만 있어요. NAT Gateway처럼 여럿이 주소 하나를 나눠 쓰는 것이 아니라 1:1이라서, 포트를 바꾸지 않고 **밖에서 먼저 들어올 수도** 있어요.

**조심할 것**: 서버가 스스로를 공인 주소로 광고해야 하는 프로그램(Kafka의 `advertised.listeners` 등)은 공인 주소를 따로 적어 줘야 해요.

### 4.4 안 붙인 서브넷은 기본 테이블을 따라요

VPC를 만들면 **기본 라우팅 테이블**(main route table)이 하나 생겨요. 서브넷을 새로 만들고 아무 테이블도 안 붙이면 이것을 따라요.

새 서브넷에 배치 서버를 두니 DB에는 닿는데 인터넷에는 못 나갔어요. 기본 테이블에 `local`만 있어서예요. 앱과 같은 테이블을 붙이자 바로 나갔어요.

반대가 더 위험해요. 누군가 기본 테이블에 인터넷 게이트웨이를 적으면, 그 뒤로 만드는 서브넷이 **모두 퍼블릭**이 돼요. 그래서 기본 테이블에는 `local`만 두고, 서브넷마다 테이블을 꼭 붙여요.

### 4.5 가리키던 것이 사라지면 `blackhole`이 돼요

NAT Gateway를 지워도 그것을 가리키던 줄은 남아요. 상태만 바뀌어요.

```text
10.0.0.0/16   local        active
0.0.0.0/0     nat-918d…    blackhole
```

`blackhole`은 **길은 있는데 끝이 없다**는 뜻이에요. 패킷은 조용히 버려져요. 다음으로 넓은 줄로 넘어가지 않아요. 좁은 줄이 이긴 뒤에 버려지거든요.

### 4.6 두 서버 사이에 방화벽을 끼울 수 있어요

![[네트워크_27-03_거치기.svg]]

`local`보다 좁은 `10.0.20.0/24`를 앱의 테이블에 적고 방화벽의 네트워크 카드를 가리키면, 앱이 DB로 보내는 것이 방화벽을 거쳐요. 실제로 해 보니 **네 가지**가 모두 맞아야 했어요.

- **출발지·목적지 검사를 꺼요.** AWS는 카드가 자기 주소가 아닌 패킷을 다루면 버려요. 방화벽은 남의 패킷을 옮기니 꺼야 해요.
- **방화벽 안에서 IP 포워딩을 켜요.**
- **DB의 보안 그룹에 앱의 주소 대역을 적어요.** 앱의 보안 그룹을 적은 규칙은 중간에 장비가 끼면 안 맞아요.
- **돌아오는 길도 방화벽으로 적어요.** 안 적으면 답은 `local`로 바로 가서, 방화벽이 연결의 반쪽만 봐요.

> [!note]- 더 깊이: 인터넷에서 들어오는 길도 방화벽으로 돌리기
> 라우팅 테이블을 서브넷이 아니라 **인터넷 게이트웨이에** 붙일 수도 있어요(게이트웨이 라우팅 테이블). 밖에서 들어온 패킷이 서버로 가기 전에 방화벽의 카드로 먼저 가요. 갈 수 있는 곳은 `local`, 네트워크 카드, Gateway Load Balancer 엔드포인트뿐이고, VPC 밖의 대역은 적을 수 없어요. 답도 같은 방화벽을 지나야 해서 서버 서브넷의 `0.0.0.0/0`도 방화벽을 가리켜요.

## 5. 내부 구조

테이블의 한 줄은 **대역과 갈 곳**이에요. 갈 곳에 따라 쓰임이 달라요.

| 갈 곳 | 아이디 | 언제 | 자세히 |
|---|---|---|---|
| VPC 안 | `local` | 늘 있어요 | 이 장 |
| 인터넷 게이트웨이 | `igw-` | 퍼블릭 서브넷 | 이 장 |
| NAT Gateway | `nat-` | 프라이빗에서 나가기 | [[27-04_NAT_Gateway\|27-04 NAT Gateway]] |
| 다른 VPC | `pcx-`, `tgw-` | VPC 잇기 | [[27-07_VPC_Peering과_Transit_Gateway\|27-07 VPC Peering과 Transit Gateway]] |
| S3, DynamoDB | `vpce-` | 인터넷을 안 거치기 | [[27-08_VPC_Endpoint와_PrivateLink\|27-08 VPC Endpoint와 PrivateLink]] |
| 회사 | `vgw-` | VPN, 전용선 | [[27-09_VPN과_Direct_Connect\|27-09 VPN과 Direct Connect]] |
| 네트워크 카드 | `eni-` | 방화벽 끼우기 | 이 장 |

테이블 하나에 손으로 적을 수 있는 줄은 500개예요(늘려 달라고 하면 1,000개).

IPv4와 IPv6는 따로 봐요. `0.0.0.0/0`을 적어도 IPv6는 안 나가고 `::/0`을 따로 적어야 해요.

## 6. 내부 동작 원리

손님이 `198.51.100.20`으로 접속할 때예요.

1. 인터넷의 라우터들이 AWS의 공인 대역까지 가져와요.
2. 인터넷 게이트웨이가 받는 곳을 `10.0.0.50`으로 바꿔요.
3. 로드밸런서의 보안 그룹이 443을 허락했는지 봐요. 허락하면 넣어 줘요.
4. 로드밸런서가 답을 만들어요. 받는 곳은 손님의 `203.0.113.10`이에요.
5. 그 서브넷의 라우팅 테이블을 봐요. `0.0.0.0/0`이 인터넷 게이트웨이를 가리키면 그리로 가요. **없으면 여기서 버려져요.**
6. 인터넷 게이트웨이가 보낸 곳을 `198.51.100.20`으로 되돌려 내보내요.

들어올 때는 서브넷의 테이블을 보지 않아요. 나갈 때만 봐요. 그래서 "요청은 왔는데 답이 없는" 반쪽 상태가 생겨요.

## 7. 시각화

인터넷과 안 통할 때 차례로 보는 순서예요.

```mermaid
flowchart TB
    A{"서브넷의 테이블에<br>0.0.0.0/0이 있나요?"}
    A -->|"없음"| A1["기본 테이블을 따르는지<br>보고 길을 적어요"]
    A -->|"blackhole"| A2["가리키던 것이<br>지워졌어요"]
    A -->|"NAT Gateway"| A3["나가기만 돼요<br>들어오는 것은 안 돼요"]
    A -->|"인터넷 게이트웨이"| B{"서버에 공인<br>주소가 있나요?"}
    B -->|"없음"| B1["Elastic IP를 붙이거나<br>NAT로 바꿔요"]
    B -->|"있음"| C["보안 그룹과 ACL,<br>프로그램의 포트를 봐요"]
```

## 8. 실제 데이터 예시

우리 서비스의 테이블 넷이에요. `local`은 모두에 있어서 뺐어요.

| 테이블 | 붙은 서브넷 | `0.0.0.0/0` |
|---|---|---|
| `pub-rt` | `pub-a`, `pub-c` | `igw-…` |
| `app-a-rt` | `app-a` | `nat-…` (AZ a) |
| `app-c-rt` | `app-c` | `nat-…` (AZ c) |
| `data-rt` | `data-a`, `data-c` | 없음 |

앱의 테이블이 둘인 까닭은 **AZ마다 자기 NAT Gateway**를 쓰려고예요. 퍼블릭은 인터넷 게이트웨이가 하나뿐이라 함께 써도 돼요.

같은 연결을 손님과 로드밸런서에서 함께 떴어요. 받는 곳만 달라요.

```text
손님        203.0.113.10.37886 > 198.51.100.20.80: Flags [S]
로드밸런서   203.0.113.10.37886 > 10.0.0.50.80:     Flags [S]
```

**계산(어느 줄이 이길까요)**: 테이블에 `10.0.0.0/16 local`, `10.0.20.0/24 방화벽`, `0.0.0.0/0 NAT`가 있어요.

```text
10.0.20.40    셋 다 맞음        /24가 가장 김    방화벽
10.0.21.40    /16과 /0이 맞음    /16이 김        local
10.1.0.5      /0만 맞음                        NAT Gateway
```

`10.1.0.5`가 다른 VPC의 주소라면 피어링 줄을 깜빡한 거예요. 그 요청은 NAT Gateway로 나가서 사라져요.

## 9. 실제 코드 및 설정 예시

**명령: 퍼블릭 서브넷을 만드는 네 단계예요.** 아이디는 앞 명령의 결과로 바꿔요.

```bash
aws ec2 create-internet-gateway
aws ec2 attach-internet-gateway --internet-gateway-id igw-… --vpc-id vpc-…
aws ec2 create-route --route-table-id rtb-… \
  --destination-cidr-block 0.0.0.0/0 --gateway-id igw-…
aws ec2 associate-route-table --route-table-id rtb-… --subnet-id subnet-…
```

**명령: 끝이 사라진 길을 찾아요.** 아무것도 안 나와야 정상이에요.

```bash
aws ec2 describe-route-tables --filters Name=route.state,Values=blackhole \
  --query 'RouteTables[].RouteTableId'
```

**명령: 서브넷이 따르는 테이블을 봐요.** 빈 결과면 기본 테이블을 따르는 거예요.

```bash
aws ec2 describe-route-tables \
  --filters Name=association.subnet-id,Values=subnet-… \
  --query 'RouteTables[].Routes'
```

**설정: 계정의 VPC를 인터넷에서 통째로 막아요(VPC Block Public Access).** 실행하지 않은 예시예요. 누가 실수로 게이트웨이를 적어도 밖에서 못 들어와요.

```bash
aws ec2 modify-vpc-block-public-access-options \
  --internet-gateway-block-mode block-ingress
```

`block-ingress`는 들어오는 것만, `block-bidirectional`은 양쪽을 막아요. 로드밸런서가 있는 서브넷은 예외로 빼 둬야 하니, 켜기 전에 예외 목록부터 만들어요.

## 10. 장점과 단점

| 방식 | 좋은 점 | 나쁜 점 |
|---|---|---|
| 서버에 공인 주소와 IGW | 단순하고 NAT 요금이 없어요 | 서버가 인터넷에 바로 보여요 |
| 로드밸런서만 공개 | 드러나는 곳이 하나예요 | 앱이 나갈 때 NAT가 필요해요 |
| 방화벽 끼우기 | 오가는 것을 검사해요 | 길을 짝 맞추기 어렵고 병목이 돼요 |

## 11. 관련 기술과 비교

| | 인터넷 게이트웨이 | NAT Gateway |
|---|---|---|
| 주소 | 서버마다 공인 주소 하나 | 여럿이 하나를 나눠 써요 |
| 밖에서 먼저 들어오기 | 돼요 | 안 돼요 |
| 포트 | 그대로 | 바꿔요 |
| 있는 곳 | VPC에 하나 | 존 단위는 AZ마다 |
| 요금 | 없음(전송 요금은 따로) | 시간과 처리량 |

집의 공유기는 두 일을 섞어 해요. 평소에는 NAT Gateway처럼 나눠 쓰고, 포트 포워딩을 적은 것만 밖에서 들어오게 해요([[07-04_포트_포워딩과_Hairpin_NAT|07-04 포트 포워딩과 Hairpin NAT]]).

## 12. 실제 서비스 적용 사례

- **흔한 웹 서비스**: 퍼블릭에는 로드밸런서와 NAT Gateway만 두고, 앱과 DB에는 공인 주소를 안 줘요.
- **게임 서버, 음성 통화**: 손님이 서버와 바로 UDP를 주고받아야 해서 서버마다 공인 주소를 줘요.
- **금융권의 검사 장비**: 나가는 것을 검사용 VPC의 방화벽으로 모아요. AWS Network Firewall도 라우팅 테이블로 끼워 넣어요.

## 13. 장애 상황과 해결 방법

### 13.1 새 서브넷의 서버만 밖으로 못 나가요

**상황**: AZ를 하나 늘리고 서브넷을 만들었어요. 거기 뜬 앱만 결제에 실패해요.

**원인**: 테이블을 안 붙여서 `local`만 있는 기본 테이블을 따랐어요.

**확인**: 서브넷 아이디로 테이블을 찾아요. 빈 결과가 나오면 기본 테이블이에요.

**임시 해결**: 옆 서브넷과 같은 테이블을 붙여요. 바로 먹혀요. **근본 해결**: 서브넷과 테이블을 한 묶음으로 만드는 코드로 바꿔요. **재발 방지**: 테이블이 안 붙은 서브넷이 생기면 알려 주는 점검을 걸어요.

### 13.2 NAT Gateway를 바꾼 뒤 한쪽만 끊겼어요

**상황**: 안 쓰는 줄 알고 NAT Gateway 하나를 지웠어요. 앱의 절반이 밖으로 못 나가요.

**원인**: AZ c의 테이블이 지운 것을 가리키고 있었어요. 그 줄이 `blackhole`이 됐어요.

**확인**: `route.state=blackhole`로 찾아요.

**임시 해결**: 그 줄을 살아 있는 NAT Gateway로 바꿔요(`replace-route`). **근본 해결**: AZ c에 새로 만들고 다시 가리키게 해요. **재발 방지**: 지우기 전에 그 아이디를 가리키는 테이블을 먼저 찾아요.

### 13.3 방화벽을 끼웠더니 연결이 가끔 끊겨요

**상황**: 앱과 DB 사이에 방화벽을 넣은 뒤로 큰 조회가 중간에 멈춰요.

**원인**: 앱의 테이블만 고쳤어요. 답은 `local`로 바로 가서 방화벽이 한쪽만 봤고, 이상한 연결로 여겨 끊었어요.

**확인**: 방화벽의 흐름 로그에 앱에서 DB로 가는 줄만 있어요.

**임시 해결**: 끼운 길을 빼요. **근본 해결**: 데이터 서브넷의 테이블에도 앱 대역을 방화벽으로 적어요. AZ마다 방화벽이 따로면 같은 AZ의 것을 가리켜요. **재발 방지**: 길을 바꿀 때 가는 길과 오는 길을 함께 적은 표로 검토해요.

## 14. 자주 하는 오해

- **"인터넷 게이트웨이를 붙이면 인터넷이 돼요."** 붙이기만 하면 아무 일도 없어요. 테이블에 길을 적어야 해요.
- **"들어온 요청의 답은 들어온 문으로 나가요."** 답도 테이블을 다시 봐요.
- **"줄을 위에 적으면 먼저 봐요."** 순서는 없어요. 네트워크 ACL의 번호와 헷갈리기 쉬워요.
- **"`blackhole`이면 다음 줄로 넘어가요."** 거기서 버려져요.
- **"게이트웨이가 한 대라 병목이 될 거예요."** 한 대의 장비가 아니에요. 병목은 서버의 대역폭이나 NAT Gateway에서 생겨요.

## 15. 실습

**환경**: [[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]]의 작은 AWS예요.

**준비: 우리 VPC에 새 서버 `web`을 퍼블릭 서브넷에 두어요.** 공인 주소는 아직 없어요. `Serve` 태그는 이 서버가 여는 포트예요.

```bash
cd _examples/27-01 && . ./lib.sh && up && shop
aws ec2 create-network-interface --subnet-id $(of pub-a) \
  --groups $(of lb-sg) --private-ip-address 10.0.0.60 \
  $(tagged network-interface web) --query NetworkInterface.PrivateIpAddress
aws ec2 create-tags --resources $(of web) --tags Key=Serve,Value=80
```

**길만 있을 때: 인터넷 게이트웨이에서 막혀요.** 공인 주소의 짝이 없어서예요.

```bash
on web curl -s -m 1 pay.example.net; why
```

**주소 붙이기: 나가고 들어오는데, 서버는 사설 주소만 알아요.**

```bash
A=$(aws ec2 allocate-address --query AllocationId --output text)
aws ec2 associate-address --allocation-id $A --query AssociationId \
  --network-interface-id $(of web)
on web curl -s -m 1 pay.example.net; on guest curl -s -m 1 198.51.100.100
on web ip -br a show eth0
```

**길 지우기: 손님의 요청은 서버까지 오고 답이 못 나가요.** `10.0.0.60:80 >`으로 시작하는 줄이 그 답이에요.

```bash
clear_logs
aws ec2 delete-route --route-table-id $(of pub-rt) \
  --destination-cidr-block 0.0.0.0/0
on guest curl -s -m 1 198.51.100.100; why
aws ec2 create-route --route-table-id $(of pub-rt) --query Return \
  --destination-cidr-block 0.0.0.0/0 --gateway-id $(of shop-igw)
```

**새 서브넷: DB에는 닿고 밖으로는 못 나가요. 테이블을 붙이면 바로 나가요.**

```bash
aws ec2 create-subnet --vpc-id $(of shop) --cidr-block 10.0.50.0/24 \
  --availability-zone ap-northeast-2a $(tagged subnet new-a) \
  --query Subnet.CidrBlock
aws ec2 create-network-interface --subnet-id $(of new-a) \
  --groups $(of app-sg) $(tagged network-interface batch) \
  --query NetworkInterface.PrivateIpAddress
clear_logs
on batch curl -s -m 1 db:3306; on batch curl -s -m 1 pay.example.net; why
aws ec2 associate-route-table --route-table-id $(of app-a-rt) \
  --subnet-id $(of new-a) --query AssociationState.State
on batch curl -s -m 1 pay.example.net
```

**방화벽 끼우기: 앱에서 데이터 서브넷으로 가는 길을 `fw`로 돌려요.**

```bash
aws ec2 create-subnet --vpc-id $(of shop) --cidr-block 10.0.60.0/24 \
  --availability-zone ap-northeast-2a $(tagged subnet fw-a) \
  --query Subnet.CidrBlock
aws ec2 create-security-group --group-name fw-sg --description fw \
  --vpc-id $(of shop) --query GroupId
aws ec2 authorize-security-group-ingress --group-id $(of fw-sg) \
  --protocol=-1 --cidr 10.0.0.0/16 --query Return
aws ec2 create-network-interface --subnet-id $(of fw-a) \
  --groups $(of fw-sg) $(tagged network-interface fw) \
  --query NetworkInterface.PrivateIpAddress
aws ec2 create-route --route-table-id $(of app-a-rt) --query Return \
  --destination-cidr-block 10.0.20.0/24 --network-interface-id $(of fw)
```

**차례로 풀기: 처음에는 방화벽 카드의 검사가, 그다음에는 DB의 보안 그룹이 막아요.** 대역으로 허락하면 통해요.

```bash
clear_logs; on app-a curl -s -m 1 db:3306; why
aws ec2 modify-network-interface-attribute --no-source-dest-check \
  --network-interface-id $(of fw)
clear_logs; on app-a curl -s -m 1 db:3306; why
aws ec2 authorize-security-group-ingress --group-id $(of data-sg) \
  --protocol tcp --port 3306 --cidr 10.0.10.0/24 --query Return
on app-a curl -s -m 1 db:3306
```

**오는 길 맞추기: 고치기 전에는 방화벽이 가는 것만, 고친 뒤에는 양쪽을 봐요.**

```bash
clear_logs; on app-a curl -s -o /dev/null db:3306; flows fw
aws ec2 create-route --route-table-id $(of data-rt) --query Return \
  --destination-cidr-block 10.0.10.0/24 --network-interface-id $(of fw)
clear_logs; on app-a curl -s -o /dev/null db:3306; flows fw
```

**NAT Gateway 지우기: 길의 상태가 `blackhole`이 되고 앱이 못 나가요.**

```bash
aws ec2 delete-nat-gateway --nat-gateway-id $(of nat-a)
aws ec2 describe-route-tables --route-table-ids $(of app-a-rt) \
  --query 'RouteTables[0].Routes[].[DestinationCidrBlock,State]' \
  --output text
clear_logs; on app-a curl -s -m 1 pay.example.net; why
```

**정리**: `down`

## 16. 핵심 요약

- 라우팅 테이블은 서브넷을 나가는 패킷이 봐요. 가장 좁은 대역이 이기고, 줄의 순서는 상관없어요.
- 인터넷 게이트웨이는 공인 주소와 사설 주소를 1:1로 바꿔요. 서버는 자기 공인 주소를 몰라요.
- 길이 없거나 주소가 없어도 증상은 똑같은 침묵이에요.
- 실무에서 특히: 기본 테이블에는 `local`만 남기고 서브넷마다 테이블을 붙여요.
- 면접에서 특히: 퍼블릭 서브넷의 서버가 인터넷과 통하는 세 조건을 빠짐없이 말해요.
- 장애 분석에서 특히: 서브넷이 실제로 따르는 테이블과 `blackhole`을 먼저 봐요.

## 17. 이해도 검증

1. **(객관식)** 라우팅 테이블을 따로 안 붙인 서브넷은 어떻게 되나요?
   ① 통신이 모두 막혀요 ② 기본 테이블을 따라요 ③ 옆 서브넷의 것을 따라요 ④ 인터넷만 돼요
2. **(단답형)** 서버 안에서 `ip addr`를 쳤을 때 Elastic IP가 안 보이는 까닭은?
3. **(단답형)** 방화벽 역할을 하는 서버에서 꺼야 하는 AWS의 검사는?
4. **(계산)** `10.0.0.0/16 local`, `10.0.0.0/8 tgw`, `10.0.20.128/25 eni`, `0.0.0.0/0 igw`가 있어요. `10.0.20.40`, `10.5.0.1`, `8.8.8.8`은 각각 어디로 가나요?
5. **(계산)** 존 단위 NAT Gateway를 쓰는 앱 서브넷이 AZ 셋에 있어요. 퍼블릭, 앱, 격리된 데이터 서브넷에 필요한 라우팅 테이블은 적어도 몇 개인가요?
6. **(서술형)** 밖에서 온 요청이 서버까지 닿았는데 손님은 시간 초과를 봐요. 라우팅 테이블로 설명해 보세요.
7. **(동작 원리)** 인터넷 게이트웨이는 밖에서 먼저 들어올 수 있고 NAT Gateway는 안 되는 까닭은요?
8. **(장애 분석)** 모든 서브넷이 멀쩡하다가 VPC에 피어링을 추가한 뒤 특정 대역만 인터넷에서 끊겼어요. 무엇을 의심하나요?
9. **(설계)** 운영자의 실수로 DB 서브넷이 퍼블릭이 되는 일을 막는 장치를 두 겹 이상 적어 보세요.

> [!success]- 정답과 해설
> 1. **안 붙인 서브넷**: 기본 테이블을 따라요.
> 2. **안 보이는 Elastic IP**: 인터넷 게이트웨이가 짝을 들고 바꿔 줘요. 서버의 카드에는 사설 주소만 있어요.
> 3. **방화벽에서 끌 검사**: 출발지·목적지 검사(source/destination check)예요.
> 4. **이기는 줄**: `10.0.20.40`은 `/25`가 `.128`부터라 안 맞고 `/16`이 이겨서 `local`이에요. `10.5.0.1`은 `/8`이라 Transit Gateway, `8.8.8.8`은 인터넷 게이트웨이예요.
> 5. **필요한 테이블**: 퍼블릭 1개, 앱은 AZ마다 다른 NAT Gateway를 가리키니 3개, 데이터 1개로 모두 5개예요.
> 6. **답이 못 나간 요청**: 들어올 때는 서브넷의 테이블을 안 봐서 닿았어요. 답을 보낼 때는 손님의 주소로 가는 길을 테이블에서 찾아야 하는데, `0.0.0.0/0`이 없으면 버려져요.
> 7. **먼저 들어오기**: 인터넷 게이트웨이는 공인 주소마다 사설 주소가 하나라 누구에게 줄지 늘 알아요. NAT Gateway는 여럿이 주소 하나를 써서, 안에서 먼저 나간 기록이 없으면 누구에게 줄지 몰라요.
> 8. **좁은 줄이 가로챔**: 피어링 줄의 대역을 너무 넓게 적었거나 공인 대역을 적었을 거예요. 그 대역으로 가는 패킷이 `0.0.0.0/0`보다 좁은 피어링 줄로 가 버려요.
> 9. **실수를 막는 겹**: 기본 테이블에 `local`만 두기, DB 서브넷에 전용 테이블 붙이기, DB에 공인 주소를 안 주기, 보안 그룹에 앱만 적기, VPC Block Public Access 켜기, 테이블이 바뀌면 알리기예요.

## 18. 예상 기술 면접 질문

**Q1. EC2에 퍼블릭 IP가 있는데 인터넷과 통신이 안 돼요. 무엇을 확인하나요?**

- 답변: 먼저 서브넷이 실제로 연결된 라우팅 테이블에 `0.0.0.0/0`이 인터넷 게이트웨이를 가리키는지, 상태가 `active`인지 봐요. 명시적으로 연결한 테이블이 없으면 메인 테이블을 따르니 거기를 봐야 해요. 다음은 보안 그룹의 인바운드와 네트워크 ACL의 양방향이에요. ACL은 상태를 기억하지 않아 임시 포트로 나가는 응답까지 허용해야 해요. 마지막으로 프로세스가 `0.0.0.0`에서 듣는지와 OS 방화벽을 봐요.
- 꼬리 질문: 흐름 로그로 무엇을 구분할 수 있나요? (REJECT가 있으면 보안 그룹이나 ACL이 막은 것이고, ACCEPT만 있는데 응답이 없으면 프로세스나 경로를 봐요.)

**Q2. 인터넷 게이트웨이와 NAT Gateway의 차이는 무엇인가요?**

- 답변: 인터넷 게이트웨이는 VPC에 붙는 관리형 구성 요소로, 공인 IP를 가진 자원에 1:1 NAT을 해서 양방향 연결을 가능하게 해요. NAT Gateway는 퍼블릭 서브넷에 놓여 프라이빗 자원들의 주소와 포트를 바꿔 나가는 연결만 가능하게 하고, 그 트래픽은 다시 인터넷 게이트웨이로 나가요. 앞의 것은 시간당 요금이 없고 뒤의 것은 시간과 처리량 요금이 있어요.
- 꼬리 질문: IPv6에서는 나가기만 허용하려면 무엇을 쓰나요? (NAT 대신 송신 전용 인터넷 게이트웨이(egress-only internet gateway)를 써요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 막힌 자리, 양쪽에서 본 주소, 방화벽을 끼울 때 필요한 설정은 작은 AWS에서 직접 봤어요. 출발지·목적지 검사와 `blackhole`은 AWS의 문서대로 흉내 낸 것이에요. `blackhole`에서 더 넓은 줄로 넘어가지 않는다는 말은 그대로 적은 AWS 문장을 못 찾아서, 가장 긴 앞자리가 이긴다는 규칙에서 끌어낸 거예요. **진짜 계정에서는 실행하지 않았어요.** 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Amazon VPC: Enable internet access using internet gateways](https://docs.aws.amazon.com/vpc/latest/userguide/VPC_Internet_Gateway.html): 1:1 NAT, 대역폭의 제약이 없음, 요금
- [Amazon VPC: Subnet route tables](https://docs.aws.amazon.com/vpc/latest/userguide/subnet-route-tables.html): 기본 테이블, `local`, 더 좁은 길을 적을 때의 조건
- [Amazon VPC: Route priority](https://docs.aws.amazon.com/vpc/latest/userguide/route-tables-priority.html): 가장 긴 앞자리, 손으로 적은 길이 먼저
- [Amazon VPC: Gateway route tables](https://docs.aws.amazon.com/vpc/latest/userguide/gateway-route-tables.html): 게이트웨이에 붙이는 테이블과 한계
- [Amazon VPC: Example routing options](https://docs.aws.amazon.com/vpc/latest/userguide/route-table-options.html): 중간 장비의 검사를 끄라는 안내
- [Amazon EC2 API: Route](https://docs.aws.amazon.com/AWSEC2/latest/APIReference/API_Route.html): `active`와 `blackhole`
- [Amazon VPC: Block public access to VPCs and subnets](https://docs.aws.amazon.com/vpc/latest/userguide/security-vpc-bpa.html): 계정에서 인터넷을 통째로 막기
- [Amazon VPC quotas](https://docs.aws.amazon.com/vpc/latest/userguide/amazon-vpc-limits.html): 테이블마다 500줄
