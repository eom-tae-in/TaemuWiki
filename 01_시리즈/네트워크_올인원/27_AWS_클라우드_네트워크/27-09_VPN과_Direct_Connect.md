---
id: "27-09"
title: "VPN과 Direct Connect"
part: "27 AWS 클라우드 네트워크"
status: 초안
verified: 2026-12-25
lab: "작은 AWS(moto 5.2.7, AWS CLI 1.46), Ubuntu 24.04의 네트워크 공간"
tags: [network]
aliases: [Site-to-Site VPN, Direct Connect, 전용선, 가상 프라이빗 게이트웨이, Virtual Private Gateway, 고객 게이트웨이]
---

# 27-09. VPN과 Direct Connect

**회사 사무실의 PC가 인터넷에 안 열린 DB에 어떻게 접속할까요?**

> **한 문장 답**: 인터넷 위에 **암호로 싼 통로**를 뚫거나, AWS까지 **전용 케이블**을 꽂아요.

![[네트워크_27-09_대표.svg]]

**기억할 세 줄**

1. VPN은 **오늘 만들 수 있고** 인터넷의 상태를 타요. Direct Connect는 **오래 걸리고** 일정해요.
2. VPN 안에서는 패킷이 **1,446바이트까지**예요. 이것을 잊으면 큰 응답만 멈춰요.
3. 전용선은 **암호화되지 않아요.** 그리고 하나만 꽂으면 언젠가 끊겨요.

## 0. 학습 정보

- **목표**
  - VPN과 Direct Connect를 비용, 시간, 속도로 견줘 골라요.
  - 터널 안에서 큰 패킷이 사라지는 까닭과 고치는 법을 설명해요.
  - 길이 두 개일 때 AWS가 어느 쪽을 고르는지 말해요.
- **선행 지식**: [[05-09_Path_MTU_Discovery|05-09 Path MTU Discovery]], [[06-02_최장_접두사_일치|06-02 최장 접두사 일치]], [[27-03_라우팅_테이블과_Internet_Gateway|27-03 라우팅 테이블과 Internet Gateway]]
- **난이도**: 쉬움
- **관련 장**: [[06-05_RIP와_OSPF와_IS-IS|06-05 RIP와 OSPF와 IS-IS]], [[27-07_VPC_Peering과_Transit_Gateway|27-07 VPC Peering과 Transit Gateway]], [[27-17_네트워크_비용|27-17 네트워크 비용]], [[28-05_VPN과_IPsec과_WireGuard|28-05 VPN과 IPsec과 WireGuard]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| VPN 터널 | 3 | 2 | 4 | 3 | 4 |
| Direct Connect | 1 | 1 | 4 | 2 | 3 |
| 길의 우선순위 | 3 | 1 | 4 | 2 | 4 |

## 1. 한 문장 정의

- **Site-to-Site VPN은** 회사의 라우터와 AWS 사이에 IPsec 터널 두 개를 만들어 사설 주소로 통신하게 하는 서비스예요.
- **Direct Connect는** 회사의 망과 AWS를 전용 광케이블로 잇는 서비스예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 봉인한 상자와 전용 도로
> VPN은 편지를 **봉인한 상자**에 넣어 일반 도로로 보내는 거예요. 누구나 상자는 보지만 안은 못 봐요. 도로가 막히면 늦어요. Direct Connect는 두 건물 사이에 **전용 도로**를 까는 거예요. 막히지 않지만 공사에 시간이 걸려요.

**비유와 다른 점**: 전용 도로라고 편지가 봉인되는 것은 아니에요. 전용선 위의 글자는 **그대로** 지나가요. 그리고 상자는 자리를 차지해서 안에 넣을 수 있는 편지의 크기가 줄어요.

## 3. 등장 배경

회사가 서비스를 AWS로 옮겨도 인사 시스템과 공장의 장비는 회사에 남아요. 이들이 VPC의 DB를 부르려고 DB를 인터넷에 여는 것은 위험해요. 인터넷에는 닫아 두고 **회사 망에서만** 보이게 할 길이 필요했어요.

## 4. 핵심 개념

### 4.1 터널은 패킷을 통째로 싸서 보내요

사무실 PC `172.16.1.10`이 DB `10.0.20.40`에 접속하는 순간을 **인터넷 쪽에서 엿본** 것이에요.

```text
203.0.113.200 > 198.51.100.240: ESP(spi=0x27090001,seq=0xa), length 96
198.51.100.240 > 203.0.113.200: ESP(spi=0x27090001,seq=0xa), length 96
```

바깥에는 회사 라우터와 AWS의 공인 주소만 보여요. 누가 누구에게 무엇을 보냈는지는 암호 안에 있어요. DB가 본 손님은 `172.16.1.10` 그대로예요. 암호와 열쇠는 [[28-05_VPN과_IPsec과_WireGuard|28-05 VPN과 IPsec과 WireGuard]]에서 다뤄요.

### 4.2 싸는 만큼 안쪽이 작아져요

![[네트워크_27-09_포장.svg]]

실습에서 작은 답은 바로 왔고, **1MB짜리 답은 0바이트에서 멈췄어요.** 서버는 1,500바이트에 맞춘 패킷을 보냈고, AWS의 게이트웨이가 터널에 안 들어가는 것을 **조용히** 버렸어요. 서버는 크기를 줄여야 하는 줄을 몰라요([[05-09_Path_MTU_Discovery|05-09 Path MTU Discovery]]).

회사 라우터가 TCP 연결을 맺는 순간의 "내가 받을 수 있는 크기"(MSS)를 **1,406**으로 고쳐 주면 양쪽이 처음부터 작게 보내요. 고치자 1MB가 다 왔어요.

> [!note]- 더 깊이: 1,446은 암호 방식에 따라 달라요
> AES-GCM으로 싸면 1,446바이트예요. 가운데에 NAT가 있거나 다른 방식을 쓰면 1,406까지 줄어요. AWS 문서에 방식마다 표가 있어요. TCP의 MSS는 거기서 머리 40바이트를 뺀 값이에요.

### 4.3 터널은 처음부터 두 개예요

![[네트워크_27-09_끊기.svg]]

VPN 연결 하나를 만들면 AWS 쪽 공인 주소가 둘 나와요. AWS는 터널을 점검할 때 **하나씩** 껐다 켜요. 그래서 회사 라우터에 둘 다 설정해야 해요. 하나만 설정하면 AWS의 점검 날이 장애 날이 돼요.

바꿔 타는 시간은 상대가 죽은 것을 알아채는 시간이에요. 실습의 3초는 1초마다 안부를 묻게 만든 값이고, 진짜 장비는 설정에 따라 수십 초일 수 있어요.

### 4.4 전용선은 케이블 하나로 끝나지 않아요

| | 뜻 |
|---|---|
| 로케이션 | AWS의 장비가 있는 데이터 센터. 회사에서 여기까지는 통신 사업자의 선이에요 |
| 전용 연결 | 포트 하나를 통째로. 1, 10, 100, 400 Gbps |
| 호스팅 연결 | 파트너의 포트를 나눠 써요. 50 Mbps부터 25 Gbps |
| 가상 인터페이스 | 케이블 위의 논리적인 길. 사설(VPC), 공용(S3 같은 공인 서비스), 전송(Transit Gateway) |

포트를 신청하고 AWS가 준비하는 데만 최대 72업무시간이고, 그 뒤 사업자의 공사가 남아요. **암호화는 기본이 아니에요.** 필요하면 전용선 위에 VPN을 얹거나, 되는 포트에서 MACsec을 켜요.

### 4.5 길이 둘이면 더 좁은 대역이 먼저예요

전용선과 VPN을 함께 두면 AWS는 이 순서로 골라요.

1. **더 좁은 대역**이 이겨요. 종류는 상관없어요.
2. 대역이 같으면 손으로 적은 길이 저절로 배운 길을 이겨요.
3. 둘 다 배운 길이면 Direct Connect, VPN의 고정 길, VPN이 BGP로 배운 길의 순서예요.

실습에서 둘 다 `172.16.0.0/16`일 때는 전용선으로 갔어요. VPN에만 `172.16.1.0/24`를 더하자 **전용선을 두고 VPN으로** 갔어요. 회사에서 AWS로 가는 쪽은 여전히 전용선이어서, 가는 길과 오는 길이 갈렸어요.

## 5. 내부 구조

| 부품 | 어디에 | 하는 일 |
|---|---|---|
| 고객 게이트웨이 | 회사 | 라우터나 방화벽 장비. AWS에는 그 공인 주소를 등록해요 |
| 가상 프라이빗 게이트웨이(VGW) | VPC 하나 | 터널과 전용선의 AWS 쪽 끝 |
| Transit Gateway | 리전 | 여러 VPC가 터널과 전용선을 나눠 써요 |
| 경로 전파 | 라우팅 테이블 | 회사의 대역을 저절로 적어요 |

터널 하나는 1.25 Gbps, 큰 대역폭 터널은 5 Gbps까지예요. Transit Gateway에 붙이면 터널 여러 개에 나눠 보내서 합칠 수 있어요. VGW에서는 못 해요.

## 6. 내부 동작 원리

사무실 PC가 `10.0.20.40:3306`에 접속할 때예요.

1. PC는 회사의 라우터로 보내요. 라우터는 `10.0.0.0/16`이 터널 쪽임을 알아요.
2. 라우터가 패킷을 암호로 싸서 `198.51.100.240`으로 보내요. 인터넷은 이 바깥 주소만 봐요.
3. AWS의 게이트웨이가 풀어서 VPC에 넣어요. DB의 보안 그룹이 보는 주소는 `172.16.1.10`이에요.
4. DB의 답은 **DB 서브넷의 라우팅 테이블**에서 `172.16.0.0/16 vgw`를 찾아요. 이 줄이 없으면 답이 사라져요.
5. 게이트웨이가 다시 싸서 보내고, 회사의 라우터가 풀어요.

## 7. 시각화

무엇으로 이을지 고르는 순서예요.

```mermaid
flowchart TB
    A{"누가 접속하나요?"}
    A -->|"집에서 일하는 개발자"| B["Client VPN이나<br>Session Manager"]
    A -->|"회사 망 전체"| C{"1 Gbps를 넘거나<br>지연이 일정해야 하나요?"}
    C -->|"아니요"| D["Site-to-Site VPN"]
    C -->|"네"| E["Direct Connect 둘"]
    E --> F["개통까지는 VPN,<br>그 뒤에는 VPN을 예비로"]
```

## 8. 실제 데이터 예시

저장소 서브넷의 테이블에 회사의 대역이 저절로 적힌 모습이에요. 손으로 적은 줄은 `CreateRoute`로 보여요.

```text
10.0.0.0/16      local                    CreateRouteTable
172.16.0.0/16    vgw-15cd1dcca2ea368ac    EnableVgwRoutePropagation
```

**계산(옮기는 시간)**: 회사의 DB 1TB를 AWS로 보내요. 선을 가득 쓴다고 봤을 때의 가장 짧은 시간이에요.

```text
VPN  1.25 Gbps     10^12 × 8비트 ÷ (1.25 × 10^9)  =  6,400초  ≈ 1시간 47분
전용선 10 Gbps     10^12 × 8비트 ÷ (10 × 10^9)    =    800초  ≈ 13분
```

**계산(한 달 요금)**: 오하이오의 요금이에요. VPN은 연결마다 시간당 0.05달러에 나가는 GB마다 0.09달러, 1 Gbps 전용선은 포트가 시간당 0.30달러에 GB마다 0.02달러예요. 730시간으로 봐요.

```text
한 달에 나가는 양      VPN                      전용선(1 Gbps 포트)
500GB                 36.5 + 45  =  81.5달러    219 + 10  = 229달러
5,000GB               36.5 + 450 = 486.5달러    219 + 100 = 319달러
```

여기에 회사에서 로케이션까지의 **통신 사업자 요금**이 더 붙어요. 거리와 사업자마다 다르니 견적을 받아야 알아요.

## 9. 실제 코드 및 설정 예시

**명령: VPN 연결을 만들고 회사의 대역을 배우게 해요.** `203.0.113.200`과 `172.16.0.0/16`을 회사의 것으로 바꿔요.

```bash
aws ec2 create-customer-gateway --type ipsec.1 \
  --public-ip 203.0.113.200 --bgp-asn 65000
aws ec2 create-vpn-connection --type ipsec.1 --customer-gateway-id cgw-… \
  --vpn-gateway-id vgw-… --options StaticRoutesOnly=true
aws ec2 create-vpn-connection-route --vpn-connection-id vpn-… \
  --destination-cidr-block 172.16.0.0/16
aws ec2 enable-vgw-route-propagation \
  --route-table-id rtb-데이터 --gateway-id vgw-…
```

**설정: 회사의 라우터가 리눅스라면 MSS를 고쳐 줘요.** 터널 카드의 이름 `vti1`을 바꿔요. 실행하지 않은 예시이고, 실습에서는 같은 일을 nftables로 해요.

```bash
iptables -t mangle -A FORWARD -o vti1 -p tcp \
  --tcp-flags SYN,RST SYN -j TCPMSS --set-mss 1406
```

장비별 설정 파일은 AWS 콘솔에서 내려받아요. 열쇠가 들어 있으니 저장소에 올리지 않아요.

## 10. 장점과 단점

| | 좋은 점 | 나쁜 점 |
|---|---|---|
| VPN | 싸고 바로 돼요. 늘 암호화돼요 | 인터넷이 느리면 함께 느려요. 터널마다 속도 한도가 있어요 |
| Direct Connect | 지연이 일정하고, 많이 보낼수록 GB 요금이 싸요 | 오래 걸리고, 한 곳만 두면 위험해요. 암호화가 기본이 아니에요 |

## 11. 관련 기술과 비교

| | 잇는 것 | 암호화 | 준비 | 알맞은 때 |
|---|---|---|---|---|
| Site-to-Site VPN | 회사 망과 VPC | 돼요 | 하루 안 | 1 Gbps 아래, 예비 길 |
| Direct Connect | 회사 망과 AWS | 따로 켜요 | 몇 주 이상 | 큰 전송, 일정한 지연 |
| Client VPN | 사람 한 명과 VPC | 돼요 | 하루 안 | 재택 근무 |
| Session Manager | 사람 한 명과 서버 하나 | 돼요 | 바로 | 서버 접속, 포트 하나 |
| VPC Peering | VPC와 VPC | AWS 망 안 | 바로 | 회사 망에는 못 써요 |

준비 시간 가운데 "몇 주 이상"은 문서의 값이 아니라 통신 사업자의 공사를 넣은 어림이에요.

## 12. 실제 서비스 적용 사례

- **옮기는 동안**: DB를 회사에서 AWS로 복제하는 몇 달 동안 VPN으로 잇고 끝나면 지워요.
- **공장과 매장**: 매장마다 작은 라우터로 VPN을 맺고 Transit Gateway에 모아요.
- **은행**: 서로 다른 로케이션 두 곳에 전용선을 두고 그 위에 VPN으로 암호화해요.

AWS는 1 Gbps가 넘는 전용선의 예비로 VPN 하나를 두는 것은 권하지 않아요. 전용선이 끊긴 순간 터널 하나로는 다 못 받아요.

## 13. 장애 상황과 해결 방법

### 13.1 로그인은 되는데 목록 화면만 멈춰요

**상황**: 사무실에서 VPN으로 사내 관리 화면에 들어가요. 로그인은 되는데 목록을 열면 끝없이 돌아요.

**원인**: 큰 응답이 터널의 1,446바이트에 안 들어가서 버려져요. 접속과 짧은 응답은 작아서 돼요.

**확인**: `curl`로 작은 주소와 큰 주소를 견줘요. `ping -M do -s 1418`은 되고 `-s 1419`는 안 돼요.

**임시 해결**: 회사의 라우터에서 MSS를 1,406으로 고쳐요. **근본 해결**: 장비의 설정 파일에 넣어 두 터널 모두에 적용해요. **재발 방지**: VPN을 열 때 1MB를 내려받는 시험을 넣어요.

### 13.2 AWS의 점검 날에 사무실만 끊겼어요

**상황**: 새벽에 사무실과 AWS의 통신이 몇 분 끊겼다가 돌아왔어요.

**원인**: 회사의 라우터에 터널을 하나만 설정했어요. AWS가 그 터널을 바꾸는 동안 갈 길이 없었어요.

**확인**: `describe-vpn-connections`의 `VgwTelemetry`에서 터널 하나가 늘 `DOWN`이에요.

**임시 해결**: 두 번째 터널을 설정해요. **근본 해결**: 라우터도 두 대로 해요. **재발 방지**: CloudWatch의 `TunnelState`가 1보다 작으면 알려요. 터널 하나만 죽어도 0.5가 돼요.

### 13.3 전용선을 개통했는데 여전히 느려요

**상황**: Direct Connect를 열었는데 큰 전송이 여전히 1 Gbps 근처예요.

**원인**: VPN에 적어 둔 `172.16.1.0/24`가 전용선의 `172.16.0.0/16`보다 좁아서 VPN이 이겨요.

**확인**: VPC의 라우팅 테이블에 회사의 대역이 두 줄이에요. VPN의 `TunnelDataOut`이 줄지 않아요.

**임시 해결**: VPN의 좁은 고정 길을 지워요. **근본 해결**: 두 길에 **같은 대역**을 알려요. **재발 방지**: 전용선을 일부러 끊는 훈련으로 두 길의 전환을 함께 확인해요.

## 14. 자주 하는 오해

- **"전용선이니 암호화할 필요가 없어요."** 전용선은 암호화하지 않아요. 가운데에 통신 사업자와 데이터 센터가 있어요.
- **"VPN을 이으면 VPC의 NAT Gateway로 인터넷을 쓸 수 있어요."** 가상 프라이빗 게이트웨이로는 못 써요. VPC 안의 주소까지만이에요.
- **"터널이 두 개니 2.5 Gbps예요."** 가상 프라이빗 게이트웨이는 하나만 써요. 합치려면 Transit Gateway와 BGP가 필요해요.
- **"VPN이 연결됐으니 DB에 붙어요."** 라우팅 테이블과 보안 그룹은 따로 열어요.

## 15. 실습

**환경**: [[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]]의 작은 AWS예요. 회사는 라우터 `office`(`203.0.113.200`)와 PC `desk`(`172.16.1.10`)예요. 상자의 커널에 IPsec이 없어서, 같은 모양(ESP)으로 싸는 작은 프로그램이 터널을 대신해요.

**준비: 고객 게이트웨이, 가상 프라이빗 게이트웨이, VPN 연결을 만들어요.**

```bash
cd _examples/27-01 && . ./lib.sh && up && shop
C=$(aws ec2 create-customer-gateway --type ipsec.1 --bgp-asn 65000 \
  --public-ip 203.0.113.200 --output text \
  --query CustomerGateway.CustomerGatewayId)
G=$(aws ec2 create-vpn-gateway --type ipsec.1 --output text \
  --query VpnGateway.VpnGatewayId)
aws ec2 attach-vpn-gateway --vpn-gateway-id $G --vpc-id $(of shop) \
  --query VpcAttachment.State
V=$(aws ec2 create-vpn-connection --type ipsec.1 --customer-gateway-id $C \
  --vpn-gateway-id $G --options StaticRoutesOnly=true --output text \
  --query VpnConnection.VpnConnectionId)
```

**길과 문: 회사의 대역을 적고, 테이블이 배우게 하고, DB의 보안 그룹을 열어요.** 터널은 둘 다 `UP`이에요.

```bash
aws ec2 create-vpn-connection-route --vpn-connection-id $V \
  --destination-cidr-block 172.16.0.0/16
aws ec2 enable-vgw-route-propagation --route-table-id $(of data-rt) \
  --gateway-id $G
aws ec2 describe-route-tables --route-table-ids $(of data-rt) --output text \
  --query 'RouteTables[].Routes[].[DestinationCidrBlock,GatewayId,Origin]'
aws ec2 authorize-security-group-ingress --group-id $(of data-sg) \
  --protocol -1 --cidr 172.16.0.0/16 --query Return
sleep 3; aws ec2 describe-vpn-connections --output text \
  --query 'VpnConnections[].VgwTelemetry[].[OutsideIpAddress,Status]'
```

**겉에서 보기: DB에 접속하는 동안 인터넷에는 ESP만 보여요.** 길이 36은 서로 살아 있는지 묻는 빈 신호예요.

```bash
(on world timeout 3 tcpdump -lnni office esp 2>/dev/null \
  | grep -v 'length 36' | head -4 &); sleep 1
on desk curl -s -m 2 10.0.20.40:3306; sleep 2
```

**큰 답: 작은 답은 오고 1MB는 0바이트에서 멈춰요.** 회사의 라우터에서 MSS를 고치면 다 와요.

```bash
big() { on desk curl -s -m 2 -o /dev/null -w '%{size_download}바이트\n' \
  10.0.20.40:3306/mb/1; }
big
on office nft 'table ip clamp { chain f {
  type filter hook forward priority 0
  tcp flags syn tcp option maxseg size set 1406
  }
}'
big
```

**터널 하나 끊기: 0.5초마다 보내는 `ping` 16개 가운데 몇 개가 사라지는지 봐요.** 3초쯤 뒤 두 번째 터널로 이어져요.

```bash
(on desk ping -i 0.5 -c 16 -W 0.4 10.0.20.40 | tail -2 | head -1 &)
sleep 1; tunnel 1 down; sleep 8
aws ec2 describe-vpn-connections --output text \
  --query 'VpnConnections[].VgwTelemetry[].[OutsideIpAddress,Status]'
tunnel 1 up; sleep 3
```

**두 길: 전용선을 꽂으면 그리로 가고, VPN에 더 좁은 대역을 적으면 VPN으로 돌아와요.** `dx0`이 전용선, `tun1`이 터널이에요. `dx`는 케이블을 꽂은 셈 치는 짧은 이름이에요.

```bash
back() { on vgw ip route get 172.16.1.10 | grep -o 'dev [a-z0-9]*'; }
back; dx up; back
aws ec2 create-vpn-connection-route --vpn-connection-id $V \
  --destination-cidr-block 172.16.1.0/24; sleep 1; back
dx down; on desk curl -s -m 1 10.0.20.40:3306
```

**정리**: `down`

## 16. 핵심 요약

- VPN은 싸고 빠르게 열고, Direct Connect는 크고 일정하게 보내요.
- 터널 안은 1,446바이트까지예요. MSS를 1,406으로 맞춰요.
- 터널은 둘 다 설정하고, 전용선은 다른 로케이션에 둘을 둬요.
- 실무에서 특히: 회사와 VPC의 대역이 겹치지 않는지 먼저 봐요.
- 면접에서 특히: 전용선이 암호화가 아니라는 것과, 더 좁은 대역이 이긴다는 것을 말해요.
- 장애 분석에서 특히: 큰 응답만 멈추면 MTU, 한쪽만 되면 라우팅 테이블을 봐요.

## 17. 이해도 검증

1. **(객관식)** Direct Connect의 설명으로 맞는 것은 무엇인가요?
   ① 기본으로 암호화된다 ② 인터넷을 지난다 ③ 포트와 케이블이 필요하다 ④ 몇 분이면 만든다
2. **(단답형)** AWS에 등록하는 회사 쪽 라우터를 무엇이라고 하나요?
3. **(단답형)** 라우팅 테이블이 회사의 대역을 저절로 적게 하는 기능은 무엇인가요?
4. **(계산)** 200GB의 백업을 1.25 Gbps 터널로 보내면 가장 짧게 몇 분이 걸리나요?
5. **(계산)** 터널의 MTU가 1,438바이트예요. IPv4와 TCP의 머리가 20바이트씩이면 MSS는 얼마로 맞추나요?
6. **(서술형)** 큰 응답만 멈출 때 서버가 스스로 패킷을 줄이지 못한 까닭은 무엇인가요?
7. **(동작 원리)** 전용선이 `172.16.0.0/16`, VPN이 `172.16.8.0/22`를 알려요. `172.16.9.5`와 `172.16.20.5`로 가는 패킷은 각각 어디로 가나요?
8. **(장애 분석)** 사무실에서 DB로 접속이 안 돼요. 터널은 `UP`이고 DB의 흐름 로그에는 `172.16.1.10`이 `ACCEPT`로 찍혀요. 어디를 보나요?
9. **(설계)** 공장의 장비가 초당 수십 KB를 보내고, 잠깐 끊겨도 다시 보내면 돼요. 무엇으로 이을까요?

> [!success]- 정답과 해설
> 1. **Direct Connect의 설명**: 포트와 케이블이 필요하다는 것이 맞아요.
> 2. **회사 쪽 라우터**: 고객 게이트웨이(Customer Gateway)예요.
> 3. **저절로 적기**: 경로 전파예요.
> 4. **200GB를 보내는 시간**: 200 × 10^9 × 8 ÷ (1.25 × 10^9) = 1,280초, 약 21분이에요.
> 5. **맞출 MSS**: 1,438 - 40 = 1,398바이트예요.
> 6. **줄이지 못한 까닭**: 서버는 "너무 크다"는 ICMP 답을 받아야 크기를 줄여요. AWS의 VPN은 경로 MTU 찾기를 지원하지 않아서 그 답이 오지 않았어요.
> 7. **두 목적지**: `172.16.9.5`는 `172.16.8.0/22`에 들어가서 VPN, `172.16.20.5`는 전용선으로 가요.
> 8. **DB까지는 닿았을 때**: 돌아오는 길이에요. DB 서브넷의 라우팅 테이블에 `172.16.0.0/16`이 있는지, 전파를 켰는지 봐요.
> 9. **공장 잇기**: Site-to-Site VPN이면 충분해요. 속도가 작고 다시 보낼 수 있으니 전용선의 값을 못 해요. 터널 둘을 모두 설정하고, 장비가 재시도하게 해요.

## 18. 예상 기술 면접 질문

**Q1. 온프레미스와 AWS를 연결하는 방법을 비교해 주세요.**

- 답변: 크게 Site-to-Site VPN과 Direct Connect가 있어요. VPN은 인터넷 위에 IPsec 터널을 만들어서 빠르고 싸게 시작할 수 있지만, 표준 터널당 1.25 Gbps 한도가 있고 지연이 인터넷 상태에 좌우돼요. Direct Connect는 전용 회선이라 지연이 일정하고 대역폭이 크지만 개통에 시간이 걸리고 기본으로 암호화되지 않아요. 보통 VPN으로 시작해서 필요하면 Direct Connect로 옮기고, 이중화를 위해 서로 다른 로케이션에 두 회선을 둬요.
- 꼬리 질문: Direct Connect 위에서 암호화가 필요하면요? (그 위에 IPsec VPN을 얹거나, 지원하는 연결에서 MACsec을 써요.)

**Q2. VPN으로 연결한 뒤 작은 요청은 되는데 큰 응답이 멈춰요. 왜 그런가요?**

- 답변: 캡슐화 때문에 터널의 MTU가 1,446바이트 정도로 줄어요. 서버가 1,460 MSS로 보낸 세그먼트는 터널에 안 들어가고 DF 비트 때문에 버려져요. 경로 MTU 탐색을 위한 ICMP가 돌아오지 않으면 서버는 같은 크기로 계속 재전송해요. 고객 게이트웨이에서 MSS를 1,406으로 클램핑하면 해결돼요.
- 꼬리 질문: UDP라면요? (MSS가 없으니 애플리케이션이 데이터그램을 작게 만들거나 인터페이스의 MTU를 낮춰요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 겉에서 보이는 ESP, 1MB가 멈추는 것과 MSS, 터널의 전환, 길의 우선순위는 작은 AWS에서 직접 봤어요. **터널은 IPsec이 아니라 같은 모양으로 싸는 흉내이고 IKE와 BGP가 없어요.** 전용선도 가상의 선이에요. 속도, 요금, 준비 기간은 문서로만 확인했고, **진짜 계정에서는 실행하지 않았어요.** 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [AWS Site-to-Site VPN: How it works](https://docs.aws.amazon.com/vpn/latest/s2svpn/how_it_works.html): 구성 요소, 터널 두 개
- [AWS Site-to-Site VPN: Quotas](https://docs.aws.amazon.com/vpn/latest/s2svpn/vpn-limits.html): 1.25 Gbps와 5 Gbps, MTU 1,446, 경로 MTU 찾기를 지원하지 않음
- [AWS Site-to-Site VPN: Best practices for a customer gateway device](https://docs.aws.amazon.com/vpn/latest/s2svpn/cgw-best-practice.html): 암호 방식마다 MTU와 MSS
- [AWS Site-to-Site VPN: Tunnel endpoint replacements](https://docs.aws.amazon.com/vpn/latest/s2svpn/endpoint-replacements.html): 한 번에 터널 하나씩
- [AWS Site-to-Site VPN: CloudWatch metrics](https://docs.aws.amazon.com/vpn/latest/s2svpn/monitoring-cloudwatch-vpn.html): `TunnelState`
- [AWS Site-to-Site VPN: Route priority](https://docs.aws.amazon.com/vpn/latest/s2svpn/vpn-route-priority.html): 터널을 합치는 것은 Transit Gateway에서만
- [Amazon VPC: Route priority](https://docs.aws.amazon.com/vpc/latest/userguide/route-tables-priority.html): 길을 고르는 순서
- [AWS Direct Connect: What is Direct Connect](https://docs.aws.amazon.com/directconnect/latest/UserGuide/Welcome.html): 로케이션, 가상 인터페이스
- [AWS Direct Connect: Dedicated connections](https://docs.aws.amazon.com/directconnect/latest/UserGuide/dedicated_connection.html): 포트 속도, 최대 72업무시간
- [AWS Direct Connect: Hosted connections](https://docs.aws.amazon.com/directconnect/latest/UserGuide/hosted_connection.html): 50 Mbps부터 25 Gbps
- [AWS Direct Connect: Encryption in transit](https://docs.aws.amazon.com/directconnect/latest/UserGuide/encryption-in-transit.html): 기본은 암호화하지 않음
- [AWS Direct Connect resiliency recommendations](https://aws.amazon.com/directconnect/resiliency-recommendation): 여러 로케이션, 1 Gbps가 넘으면 VPN 예비를 권하지 않음
- [AWS VPN pricing](https://aws.amazon.com/vpn/pricing/), [AWS Direct Connect pricing](https://aws.amazon.com/directconnect/pricing/pay-as-you-go/): 오하이오의 요금
- [RFC 4303: IP Encapsulating Security Payload](https://www.rfc-editor.org/rfc/rfc4303): 겉에 보이는 ESP의 모양
