---
id: "27-07"
title: "VPC Peering과 Transit Gateway"
part: "27 AWS 클라우드 네트워크"
status: 초안
verified: 2026-12-25
lab: "작은 AWS(moto 5.2.7, AWS CLI 1.46), Ubuntu 24.04의 네트워크 공간"
tags: [network]
aliases: [VPC 피어링, VPC Peering, Transit Gateway, TGW, 전이 라우팅, 허브 앤 스포크]
---

# 27-07. VPC Peering과 Transit Gateway

**상점과 통계를 잇고, 통계와 도구를 이었는데 왜 상점에서 도구로는 못 갈까요?**

> **한 문장 답**: 직접 이은 둘만 통해요. **가운데 있는 쪽이 길을 빌려주지 않아요.**

![[네트워크_27-07_대표.svg]]

**기억할 세 줄**

1. 피어링은 **두 VPC만** 이어요. 건너서는 못 가요.
2. 이은 것만으로는 안 통해요. **양쪽의 라우팅 테이블**과 보안 그룹을 함께 고쳐요.
3. VPC가 많아지면 가운데에 **Transit Gateway**를 두고 모두 거기에 붙여요.

## 0. 학습 정보

- **목표**
  - 피어링을 만들고 한쪽 길만 적었을 때 어떻게 되는지 설명해요.
  - VPC의 수에 따라 피어링과 Transit Gateway 가운데 골라요.
  - Transit Gateway의 테이블로 "이 둘은 못 만나게"를 만들어요.
- **선행 지식**: [[06-02_최장_접두사_일치|06-02 최장 접두사 일치]], [[27-02_VPC와_서브넷_설계|27-02 VPC와 서브넷 설계]], [[27-03_라우팅_테이블과_Internet_Gateway|27-03 라우팅 테이블과 Internet Gateway]]
- **난이도**: 보통
- **관련 장**: [[06-01_라우팅과_포워딩|06-01 라우팅과 포워딩]], [[27-06_Security_Group과_Network_ACL|27-06 Security Group과 Network ACL]], [[27-08_VPC_Endpoint와_PrivateLink|27-08 VPC Endpoint와 PrivateLink]], [[27-09_VPN과_Direct_Connect|27-09 VPN과 Direct Connect]], [[27-17_네트워크_비용|27-17 네트워크 비용]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 건너서 못 감 | 3 | 2 | 5 | 5 | 4 |
| 양쪽 길 적기 | 4 | 2 | 5 | 3 | 5 |
| Transit Gateway의 테이블 | 3 | 1 | 4 | 3 | 3 |

## 1. 한 문장 정의

- **VPC Peering은** VPC 둘을 사설 주소로 바로 잇는 1:1 연결이에요.
- **Transit Gateway(TGW)는** 여러 VPC와 회사 망이 모두 붙는, 한 리전의 가운데 라우터예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 건물 사이의 통로와 지하 환승 광장
> 피어링은 두 건물을 잇는 **전용 통로**예요. 통로가 있는 옆 건물까지만 가요. 옆 건물을 지나 그다음 건물로 갈 수는 없어요. Transit Gateway는 모든 건물이 연결된 **환승 광장**이에요. 건물마다 통로 하나만 내면 어디든 가요.

**비유와 다른 점**: 통로를 뚫어도 **안내판(라우팅 테이블)에 적지 않으면** 아무도 못 찾아가요. 그리고 가는 사람의 안내판과 돌아오는 사람의 안내판을 따로 적어야 해요.

## 3. 등장 배경

처음에는 서비스 전체를 VPC 하나에 넣었어요. 팀과 계정이 늘면서 팀마다 VPC를 따로 만들었고, 서로의 API와 DB를 불러야 했어요. 인터넷으로 나갔다 들어오면 요금이 들고 공인 주소로 문을 열어야 해요.

**피어링**(2014년)은 두 VPC를 사설 주소로 이어 줬어요. 그런데 VPC가 여섯이면 선이 열다섯 개가 필요해요. **Transit Gateway**(2018년)는 선을 VPC마다 하나로 줄였어요.

## 4. 핵심 개념

### 4.1 이은 뒤에도 양쪽에 길을 적어요

상점(`10.0.0.0/16`)과 통계(`10.1.0.0/16`)를 잇고, 길을 하나씩 적으며 `app-a`에서 통계 서버를 불렀어요.

| 상점의 테이블 | 통계의 테이블 | 결과 |
|---|---|---|
| 없음 | 없음 | NAT Gateway로 나가서 사라져요 |
| `10.1.0.0/16` | 없음 | 요청은 닿고 **답이 못 돌아와요** |
| `10.1.0.0/16` | `10.0.0.0/16` | 돼요 |

통계 팀의 계정에서 테이블을 고쳐야 하는데 상점 팀은 그것을 볼 수 없어요. 그래서 "우리 쪽은 다 했는데 안 돼요"가 흔해요.

길을 적은 뒤에는 **보안 그룹**도 열어야 해요. 같은 리전이면 상대 VPC의 보안 그룹을 출처로 적을 수 있어요. 리전이 다르면 대역을 적어요.

### 4.2 가운데 VPC는 길을 빌려주지 않아요

상점의 테이블에 "도구로 가려면 통계와의 피어링으로"를 적어 봤어요. 통계의 테이블에도, 도구의 테이블에도 모두 적었어요. 그래도 **안 됐어요.** 통계에서 도구로는 바로 됐고요.

피어링으로 들어온 패킷은 **그 VPC 안의 주소로만** 갈 수 있어요. 그 VPC가 가진 다른 문도 빌려 쓰지 못해요.

- 상대 VPC의 인터넷 게이트웨이나 NAT Gateway로 밖에 나가기
- 상대 VPC의 VPN이나 전용선으로 회사에 가기
- 상대 VPC의 S3 게이트웨이 엔드포인트 쓰기

**대역이 겹치는 VPC끼리는 아예 못 이어요**([[27-02_VPC와_서브넷_설계|27-02 VPC와 서브넷 설계]]). 어느 쪽 `10.0.0.5`인지 정할 수 없어서예요.

### 4.3 VPC가 늘면 선이 훨씬 빨리 늘어요

![[네트워크_27-07_선의_수.svg]]

| VPC의 수 | 피어링 | Transit Gateway에 붙이기 |
|---|---|---|
| 3 | 3 | 3 |
| 6 | 15 | 6 |
| 10 | 45 | 10 |
| 30 | 435 | 30 |

VPC `n`개를 모두 이으려면 `n × (n - 1) ÷ 2`개예요. 선마다 양쪽 테이블을 고쳐야 하니 일은 그 두 배예요. VPC 하나가 가질 수 있는 피어링도 기본 50개, 늘려도 125개까지예요.

### 4.4 Transit Gateway는 길을 저절로 배워요

![[네트워크_27-07_두_테이블.svg]]

VPC를 붙이면 Transit Gateway의 테이블에 그 VPC의 대역이 **저절로** 적혀요(전파, propagation). VPC의 테이블은 여전히 손으로 적어야 해요. `10.0.0.0/8` 한 줄만 적어 두면 VPC가 늘어도 고칠 것이 없어요. 자기 VPC로 가는 것은 `local`이 더 좁아서 이겨요.

AZ마다 서브넷을 하나씩 골라 붙여요. **안 고른 AZ의 서버는 Transit Gateway에 못 가요.** 새 AZ를 더할 때 자주 빠뜨려요.

### 4.5 테이블을 나눠 못 만나게 해요

모두 이어 놓으면 개발 VPC에서 운영 DB로도 길이 생겨요. Transit Gateway의 테이블로 막아요.

- **`blackhole` 적기**: `10.2.0.0/16`을 `blackhole`로 적자 도구는 누구와도 못 통했어요. 손으로 적은 줄이 저절로 배운 줄을 이겨요.
- **테이블을 여러 개로**: 붙은 VPC마다 볼 테이블을 하나 정해요(연결, association). 개발용 테이블에는 공용 VPC의 대역만 있게 하면, 개발과 운영이 모두 공용에는 가면서 서로는 못 봐요.

> [!note]- 더 깊이: 방화벽 VPC를 가운데 둘 때의 함정
> VPC 사이의 통신을 검사용 VPC의 방화벽으로 모으면, Transit Gateway가 가는 것은 AZ a로, 오는 것은 AZ c로 보낼 수 있어요. 방화벽은 반쪽만 보고 끊어요. 검사용 VPC를 붙일 때 `ApplianceModeSupport=enable`을 켜면 한 연결이 같은 AZ로만 다녀요.

## 5. 내부 구조

| | VPC Peering | Transit Gateway |
|---|---|---|
| 모양 | 둘씩 바로 | 가운데로 모임 |
| 건너서 가기 | 안 돼요 | 돼요 |
| 대역폭 | 따로 한도가 없어요 | 붙인 것 하나, AZ마다 100 Gbps |
| 가장 큰 패킷 | 같은 리전 9,001, 다른 리전 8,500바이트 | 8,500바이트 |
| 상대의 보안 그룹 적기 | 같은 리전이면 돼요 | 들어오는 규칙에서만 돼요 |
| 회사 망 | 안 돼요 | VPN, Direct Connect를 붙여요 |
| 요금 | 만드는 것은 무료, AZ를 건너는 전송만 | 붙인 것마다 시간 요금과 처리 요금 |

Transit Gateway는 내부에 여벌이 있어서 **하나만** 만들어요. 다른 리전과는 그 리전의 Transit Gateway끼리 피어링해요.

## 6. 내부 동작 원리

`app-a`(`10.0.10.87`)가 통계 서버 `10.1.0.4`를 Transit Gateway로 부를 때예요.

1. 앱 서브넷의 테이블에서 `10.0.0.0/16 local`은 안 맞고 `10.0.0.0/8 tgw`가 맞아요.
2. AZ a에 붙여 둔 서브넷의 카드로 Transit Gateway에 들어가요.
3. Transit Gateway는 **상점이 어느 테이블을 보기로 했는지** 찾아요.
4. 그 테이블에서 `10.1.0.0/16`이 통계 VPC로 가는 줄이에요. 그리로 보내요.
5. 통계 서버의 보안 그룹이 `10.0.10.87`을 허락하는지 봐요.
6. 답은 통계의 테이블에서 `10.0.0.0/8 tgw`를 찾아 거꾸로 와요. **보낸 곳의 주소는 바뀌지 않아요.** NAT가 아니에요.

## 7. 시각화

VPC를 이을 방법을 고르는 순서예요.

```mermaid
flowchart TB
    A{"상대의 무엇이<br>필요한가요?"}
    A -->|"서비스 하나"| B["PrivateLink<br>대역이 겹쳐도 돼요"]
    A -->|"여러 서버"| C{"대역이<br>겹치나요?"}
    C -->|"네"| C1["대역을 바꾸거나<br>사설 NAT를 써요"]
    C -->|"아니요"| D{"VPC가 셋보다 많거나<br>회사 망도 잇나요?"}
    D -->|"아니요"| E["VPC Peering"]
    D -->|"네"| F["Transit Gateway"]
```

## 8. 실제 데이터 예시

세 VPC를 붙인 뒤 Transit Gateway의 테이블이에요. 손으로 적은 것이 하나도 없어요.

```text
10.0.0.0/16    propagated    active
10.1.0.0/16    propagated    active
10.2.0.0/16    propagated    active
```

`10.2.0.0/16`을 `blackhole`로 적은 뒤에는 그 줄만 이렇게 바뀌어요.

```text
10.2.0.0/16    static        blackhole
```

**계산(한 달 요금)**: VPC 여섯 개를 붙이고 VPC 사이로 한 달에 5,000GB가 오가요. 요금표의 오하이오 예시는 붙인 것마다 시간당 0.05달러, GB마다 0.02달러예요. 한 달은 730시간으로 봐요.

```text
붙인 요금     0.05 × 730시간 × 6개     =  219달러
처리 요금     0.02 × 5,000GB          =  100달러
합계                                   =  319달러
```

피어링 15개는 **붙인 요금이 없어요.** AZ를 건넌 만큼의 전송 요금만 내요. 그래서 전송량이 아주 큰 두 VPC만 피어링으로 따로 잇고 나머지는 Transit Gateway에 두기도 해요. 두 길이 다 있으면 피어링의 더 좁은 대역이 이기게 적어요.

## 9. 실제 코드 및 설정 예시

**명령: 피어링을 만들고 받아들인 뒤, 양쪽 테이블에 길을 적어요.** 계정이 다르면 받아들이는 것과 상대 테이블은 상대 계정에서 해요.

```bash
aws ec2 create-vpc-peering-connection --vpc-id vpc-상점 --peer-vpc-id vpc-통계
aws ec2 accept-vpc-peering-connection --vpc-peering-connection-id pcx-…
aws ec2 create-route --route-table-id rtb-상점 \
  --destination-cidr-block 10.1.0.0/16 --vpc-peering-connection-id pcx-…
aws ec2 create-route --route-table-id rtb-통계 \
  --destination-cidr-block 10.0.0.0/16 --vpc-peering-connection-id pcx-…
```

**설정: 상대 VPC의 이름을 사설 주소로 찾게 해요.** 안 켜면 상대 EC2의 공인 DNS 이름이 **공인 주소**로 나와서 피어링을 안 타요. 실행하지 않은 예시예요.

```bash
aws ec2 modify-vpc-peering-connection-options \
  --vpc-peering-connection-id pcx-… \
  --requester-peering-connection-options AllowDnsResolutionFromRemoteVpc=true
```

**설정: Transit Gateway를 Terraform으로 붙여요.** 실행하지 않은 예시예요. 작은 `/28` 서브넷을 AZ마다 따로 두고 거기에 붙이는 것이 AWS의 권고예요.

```hcl
resource "aws_ec2_transit_gateway_vpc_attachment" "shop" {
  transit_gateway_id = aws_ec2_transit_gateway.main.id
  vpc_id             = aws_vpc.shop.id
  subnet_ids         = [aws_subnet.tgw_a.id, aws_subnet.tgw_c.id]
}
```

## 10. 장점과 단점

| | 좋은 점 | 나쁜 점 |
|---|---|---|
| VPC Peering | 싸고 빠르고 가운데 장비가 없어요 | 늘수록 관리가 어렵고 건너서 못 가요 |
| Transit Gateway | 한 번에 붙이고 한곳에서 막아요 | 시간 요금과 처리 요금이 있어요 |

## 11. 관련 기술과 비교

| | 이어지는 범위 | 대역이 겹치면 | 상대에게 보이는 것 |
|---|---|---|---|
| VPC Peering | 두 VPC 전체 | 못 이어요 | 허락한 모든 서버 |
| Transit Gateway | 붙은 VPC 전체 | 겹친 것끼리는 안 돼요 | 허락한 모든 서버 |
| PrivateLink | 서비스 하나 | 돼요 | 그 서비스의 입구만 |
| VPC 공유 | 한 VPC의 서브넷을 여러 계정이 | 해당 없음 | 같은 VPC |

"결제 API 하나만 불러야 해요"라면 PrivateLink가 맞아요([[27-08_VPC_Endpoint와_PrivateLink|27-08 VPC Endpoint와 PrivateLink]]). 망 전체를 잇는 것은 필요한 것보다 큰 문을 여는 일이에요.

## 12. 실제 서비스 적용 사례

- **두 팀의 서비스**: 상점과 통계만 있으면 피어링 하나로 충분해요.
- **계정이 많은 회사**: 네트워크 계정에 Transit Gateway를 두고 다른 계정에 나눠 줘요. 운영, 개발, 공용의 테이블을 나눠요.
- **밖으로 나가는 길 모으기**: 여러 VPC의 `0.0.0.0/0`을 Transit Gateway로 보내고, 가운데 VPC의 NAT Gateway와 방화벽으로 내보내요. NAT Gateway의 수는 줄지만 처리 요금을 두 번 내요.

## 13. 장애 상황과 해결 방법

### 13.1 피어링은 `active`인데 시간 초과예요

**상황**: 통계 팀과 피어링을 맺었어요. 상태는 `active`인데 접속이 안 돼요.

**원인**: 통계 쪽 테이블에 상점으로 돌아가는 길이 없어요.

**확인**: 통계 서버의 흐름 로그에 요청은 `ACCEPT`로 있어요. 통계 서버에서 상점으로 먼저 걸어도 안 돼요.

**임시 해결**: 통계의 그 서브넷 테이블에 `10.0.0.0/16`을 적어요. **근본 해결**: 피어링과 양쪽 길을 한 코드에서 함께 만들어요. **재발 방지**: 서브넷마다 테이블이 다를 수 있으니, 새 서브넷을 만들 때도 같은 길을 넣는지 봐요.

### 13.2 새 AZ의 서버만 다른 VPC에 못 가요

**상황**: AZ를 하나 늘린 뒤 새 AZ의 앱에서만 통계 API가 시간 초과예요.

**원인**: Transit Gateway에 붙일 때 옛 AZ 둘의 서브넷만 골랐어요. 새 AZ의 서버는 Transit Gateway로 들어갈 자리가 없어요.

**확인**: `describe-transit-gateway-vpc-attachments`의 `SubnetIds`에 새 AZ의 서브넷이 없어요.

**임시 해결과 근본 해결**: `modify-transit-gateway-vpc-attachment`로 새 AZ의 서브넷을 더해요. **재발 방지**: AZ를 더하는 작업 목록에 서브넷, NAT Gateway, 엔드포인트, Transit Gateway를 함께 적어요.

### 13.3 피어링에서 Transit Gateway로 옮기다가 큰 응답만 멈춰요

**상황**: 피어링을 Transit Gateway로 바꾸는 중에 작은 요청은 되고 큰 응답만 멈춰요.

**원인**: 피어링은 9,001바이트까지, Transit Gateway는 8,500바이트까지예요. 한쪽은 옛 길, 한쪽은 새 길을 쓰는 동안 큰 패킷이 버려졌어요.

**확인**: `ping -M do -s 8800`이 옛 길로는 되고 새 길로는 안 돼요([[05-09_Path_MTU_Discovery|05-09 Path MTU Discovery]]).

**임시 해결**: 양쪽 테이블을 같은 때에 바꿔요. **근본 해결**: 바꾸기 전에 서버의 MTU를 8,500으로 맞춰요. **재발 방지**: 길을 바꿀 때 큰 패킷도 시험해요.

## 14. 자주 하는 오해

- **"피어링은 VPN처럼 암호화한 터널을 만들어요."** 게이트웨이도 VPN도 아니에요. VPC의 안쪽 망을 그대로 써요.
- **"A와 B, B와 C를 이으면 A와 C도 통해요."** 안 돼요. A와 C를 따로 이어요.
- **"통계 VPC의 NAT Gateway를 같이 쓰면 돈을 아껴요."** 피어링으로는 못 해요. Transit Gateway로는 되지만 처리 요금을 따져야 해요.
- **"Transit Gateway에 붙이면 길은 저절로 돼요."** Transit Gateway의 테이블만 저절로예요. VPC의 테이블은 손으로 적어요.

## 15. 실습

**환경**: [[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]]의 작은 AWS예요.

**준비: 우리 VPC 옆에 통계 팀과 도구 팀의 VPC를 만들어요.** `team`은 서버 하나가 든 VPC를 만드는 짧은 이름이에요.

```bash
cd _examples/27-01 && . ./lib.sh && up && shop
team stats 10.1.0.0/16; team tools 10.2.0.0/16
join() { local p=$(aws ec2 create-vpc-peering-connection --vpc-id $(of $1) \
    --peer-vpc-id $(of $2) --output text \
    --query VpcPeeringConnection.VpcPeeringConnectionId)
  aws ec2 accept-vpc-peering-connection --vpc-peering-connection-id $p \
    --query VpcPeeringConnection.Status.Message >&2; echo $p; }
way() { aws ec2 create-route --route-table-id $(of $1) --query Return \
  --destination-cidr-block $2 $3 $4; }
```

**한쪽 길만: 요청은 통계 서버까지 가고, 답이 못 돌아와요.** 통계의 테이블에도 적으면 돼요.

```bash
P=$(join shop stats)
way app-a-rt 10.1.0.0/16 --vpc-peering-connection-id $P
on app-a curl -s -m 1 10.1.0.4; why
way stats-rt 10.0.0.0/16 --vpc-peering-connection-id $P
on app-a curl -s -m 1 10.1.0.4
```

**건너서 가기: 길을 모두 적어도 상점에서 도구로는 못 가요.** 통계에서 도구로는 가요.

```bash
Q=$(join stats tools)
way app-a-rt 10.2.0.0/16 --vpc-peering-connection-id $P
way stats-rt 10.2.0.0/16 --vpc-peering-connection-id $Q
way tools-rt 10.0.0.0/8 --vpc-peering-connection-id $Q
on stats-1 curl -s -m 1 10.2.0.4
on app-a curl -s -m 1 10.2.0.4 || echo "건너서는 못 가요"
```

**환승 광장: 처음부터 다시, 세 VPC를 Transit Gateway에 붙여요.** VPC마다 `10.0.0.0/8` 한 줄이면 셋이 서로 통해요.

```bash
up; shop; team stats 10.1.0.0/16; team tools 10.2.0.0/16
G=$(aws ec2 create-transit-gateway --output text \
  --query TransitGateway.TransitGatewayId)
hub() { aws ec2 create-transit-gateway-vpc-attachment \
  --transit-gateway-id $G --vpc-id $(of $1) --subnet-ids $2 \
  --query TransitGatewayVpcAttachment.State; }
hub shop "$(of app-a) $(of app-c)"
hub stats $(of stats-a); hub tools $(of tools-a)
for t in app-a-rt stats-rt tools-rt; do
  way $t 10.0.0.0/8 --transit-gateway-id $G; done
on app-a curl -s -m 1 10.1.0.4; on app-a curl -s -m 1 10.2.0.4
on stats-1 curl -s -m 1 10.2.0.4
```

**못 만나게: `blackhole`을 적으면 도구만 모두와 끊겨요.** 저절로 배운 줄을 손으로 적은 줄이 이겨요.

```bash
T=$(aws ec2 describe-transit-gateway-route-tables --output text \
  --query TransitGatewayRouteTables[].TransitGatewayRouteTableId)
aws ec2 create-transit-gateway-route --transit-gateway-route-table-id $T \
  --destination-cidr-block 10.2.0.0/16 --blackhole --query Route.State
aws ec2 search-transit-gateway-routes --transit-gateway-route-table-id $T \
  --filters Name=state,Values=active,blackhole --output text \
  --query 'Routes[].[DestinationCidrBlock,Type,State]'
on app-a curl -s -m 1 10.1.0.4
on app-a curl -s -m 1 10.2.0.4 || echo "도구에는 못 가요"
```

**정리**: `down`

## 16. 핵심 요약

- 피어링은 두 VPC만 이어요. 가운데 VPC의 길과 문은 빌려 쓰지 못해요.
- 길은 양쪽에 적어요. 한쪽만 적으면 답이 못 돌아와요.
- VPC가 `n`개면 피어링은 `n × (n - 1) ÷ 2`개, Transit Gateway는 `n`개예요.
- 실무에서 특히: 이을 가능성이 있으면 처음부터 대역을 안 겹치게 잡아요.
- 면접에서 특히: 건너서 못 가는 것과, 규모에 따른 선택을 말해요.
- 장애 분석에서 특히: 상대 쪽 테이블, 새 AZ의 서브넷, MTU를 봐요.

## 17. 이해도 검증

1. **(객관식)** 피어링으로 할 수 있는 것은 무엇인가요?
   ① 상대 VPC의 NAT Gateway로 나가기 ② 상대 VPC의 서버를 사설 주소로 부르기 ③ 상대가 피어링한 다른 VPC로 가기 ④ 대역이 겹친 VPC 잇기
2. **(단답형)** Transit Gateway의 테이블이 VPC의 대역을 저절로 적는 것을 무엇이라고 하나요?
3. **(단답형)** 다른 리전의 피어링에서 보안 그룹의 출처에는 무엇을 적나요?
4. **(계산)** VPC 12개를 모두 서로 이으려면 피어링은 몇 개, 고칠 라우팅 테이블의 줄은 적어도 몇 개인가요? VPC마다 테이블은 하나로 봐요.
5. **(계산)** VPC 10개를 Transit Gateway에 붙이고 한 달에 2,000GB를 처리해요. 붙인 것마다 시간당 0.05달러, GB마다 0.02달러, 730시간이면 요금은?
6. **(서술형)** 상점의 테이블에만 길을 적었을 때 요청과 답이 각각 어떻게 되나요?
7. **(동작 원리)** VPC의 테이블에 `10.0.0.0/8 tgw`를 적어도 VPC 안의 통신이 Transit Gateway로 안 가는 까닭은요?
8. **(장애 분석)** Transit Gateway로 이은 두 VPC에서 AZ a의 서버끼리만 통하고 AZ c의 서버는 안 돼요. 무엇을 보나요?
9. **(설계)** 운영 VPC 3개, 개발 VPC 3개, 공용 VPC 1개가 있어요. 운영과 개발은 못 만나고 공용은 모두가 써야 해요. 어떻게 만들까요?

> [!success]- 정답과 해설
> 1. **피어링으로 되는 것**: 상대 VPC의 서버를 사설 주소로 부르기예요.
> 2. **저절로 적기**: 전파(propagation)예요.
> 3. **다른 리전의 출처**: 상대 VPC의 대역이에요.
> 4. **12개를 모두 잇기**: 12 × 11 ÷ 2 = 66개예요. 선마다 양쪽에 한 줄씩이라 132줄이에요.
> 5. **한 달 요금**: 0.05 × 730 × 10 = 365달러, 0.02 × 2,000 = 40달러라 405달러예요.
> 6. **한쪽 길만 있을 때**: 요청은 상대 서버에 닿아요. 답은 상대의 테이블에서 상점의 대역을 못 찾아 버려져요. 손님 쪽에서는 시간 초과예요.
> 7. **VPC 안의 통신**: `10.0.0.0/16 local`이 `/8`보다 좁아서 이겨요.
> 8. **AZ c만 안 될 때**: Transit Gateway에 붙인 서브넷 가운데 AZ c의 것이 있는지, AZ c 서브넷의 라우팅 테이블에 길이 있는지 봐요.
> 9. **나누면서 공용 쓰기**: Transit Gateway에 테이블 셋을 둬요. 운영용에는 운영 3개와 공용의 대역, 개발용에는 개발 3개와 공용의 대역, 공용용에는 7개 모두의 대역을 전파해요. 운영과 개발은 서로의 대역이 테이블에 없어 못 만나요. 보안 그룹으로 한 번 더 막아요.

## 18. 예상 기술 면접 질문

**Q1. VPC Peering과 Transit Gateway는 언제 각각 선택하나요?**

- 답변: VPC가 두세 개이고 서로 직접 통신만 필요하면 Peering이 좋아요. 시간당 요금이 없고 가운데 장비가 없어요. VPC가 늘어 연결 수가 제곱으로 늘거나, 온프레미스 VPN과 Direct Connect를 여러 VPC가 함께 써야 하거나, 경로를 중앙에서 통제해야 하면 Transit Gateway를 써요. 다만 연결마다 시간 요금과 GB당 처리 요금이 있어서, 트래픽이 아주 많은 쌍은 Peering을 함께 쓰기도 해요.
- 꼬리 질문: 특정 API 하나만 공개하면 되면요? (PrivateLink가 맞아요. 대역이 겹쳐도 되고 서비스 하나만 드러나요.)

**Q2. VPC Peering이 전이되지 않는다는 말은 무슨 뜻인가요?**

- 답변: A와 B, B와 C가 피어링돼 있어도 A에서 C로 B를 거쳐 갈 수 없다는 뜻이에요. 피어링으로 들어온 패킷은 목적지가 B의 VPC 안일 때만 전달돼요. 같은 까닭으로 B의 인터넷 게이트웨이, NAT Gateway, VPN, 게이트웨이 엔드포인트도 A가 쓸 수 없어요. A와 C를 직접 피어링하거나 Transit Gateway로 바꿔야 해요.
- 꼬리 질문: B에 프록시 서버를 두면요? (돼요. A에서 B의 프록시로, 프록시가 다시 C로 새 연결을 맺으니 두 연결이 저마다 피어링 하나만 지나요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 한쪽 길, 건너서 못 가는 것, 저절로 배운 테이블, `blackhole`은 작은 AWS에서 직접 봤어요. 그 안의 Transit Gateway는 리눅스 라우터에 AWS 문서의 규칙을 옮긴 흉내예요. **대역폭, MTU, 요금, 리전 사이의 연결은 문서로만 확인했고, 진짜 계정에서는 실행하지 않았어요.** 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Amazon VPC Peering: How it works](https://docs.aws.amazon.com/vpc/latest/peering/vpc-peering-basics.html): 건너서 못 감, 겹친 대역, 다른 문 빌려 쓰기, MTU
- [Amazon VPC Peering: What is VPC peering](https://docs.aws.amazon.com/vpc/latest/peering/what-is-vpc-peering.html): 게이트웨이도 VPN도 아님, AZ 안은 무료
- [Amazon VPC Peering: Security groups](https://docs.aws.amazon.com/vpc/latest/peering/vpc-peering-security-groups.html): 상대의 보안 그룹 적기
- [Amazon VPC Peering: Quotas](https://docs.aws.amazon.com/vpc/latest/peering/vpc-peering-connection-quotas.html): 50개와 125개
- [AWS Transit Gateway: How it works](https://docs.aws.amazon.com/vpc/latest/tgw/how-transit-gateways-work.html): 테이블, 전파, AZ, appliance mode
- [AWS Transit Gateway: Attachments](https://docs.aws.amazon.com/vpc/latest/tgw/tgw-vpc-attachments.html): 보안 그룹은 들어오는 규칙에서만
- [AWS Transit Gateway: Quotas](https://docs.aws.amazon.com/vpc/latest/tgw/transit-gateway-quotas.html): 100 Gbps, 8,500바이트
- [AWS Transit Gateway: Design best practices](https://docs.aws.amazon.com/vpc/latest/tgw/tgw-best-design-practices.html): `/28` 서브넷, 옮길 때의 MTU
- [Announcing VPC Peering](https://aws.amazon.com/about-aws/whats-new/2014/03/24/announcing-vpc-peering), [Introducing AWS Transit Gateway](https://aws.amazon.com/about-aws/whats-new/2018/11/introducing-aws-transit-gateway): 나온 때
- [AWS Transit Gateway pricing](https://aws.amazon.com/transit-gateway/pricing/): 오하이오의 요금 예시
