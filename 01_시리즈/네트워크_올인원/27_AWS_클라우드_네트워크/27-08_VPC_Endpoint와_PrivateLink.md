---
id: "27-08"
title: "VPC Endpoint와 PrivateLink"
part: "27 AWS 클라우드 네트워크"
status: 초안
verified: 2026-12-25
lab: "작은 AWS(moto 5.2.7, AWS CLI 1.46), Ubuntu 24.04의 네트워크 공간"
tags: [network]
aliases: [VPC 엔드포인트, VPC Endpoint, PrivateLink, Gateway Endpoint, Interface Endpoint, 게이트웨이 엔드포인트, 인터페이스 엔드포인트]
---

# 27-08. VPC Endpoint와 PrivateLink

**같은 서울 리전의 S3에서 파일을 읽는데 왜 NAT Gateway 요금이 나올까요?**

> **한 문장 답**: S3는 내 VPC 바깥에 있어요. **S3로 바로 가는 문을 VPC에 내면** NAT Gateway를 거치지 않아요.

![[네트워크_27-08_대표.svg]]

**기억할 세 줄**

1. S3와 DynamoDB에는 **무료** 문이 있어요. 라우팅 테이블에 한 줄이 생겨요.
2. 다른 서비스의 문은 **내 서브넷 안의 카드**예요. 보안 그룹을 열어야 하고 요금이 있어요.
3. 같은 방법으로 **다른 회사의 API 하나만** 내 VPC에 들여올 수 있어요.

## 0. 학습 정보

- **목표**
  - 게이트웨이 엔드포인트와 인터페이스 엔드포인트를 구분해서 골라요.
  - 엔드포인트를 만들 때 끊기는 것과 막히는 것을 미리 말해요.
  - VPC Peering 대신 PrivateLink를 쓸 때를 설명해요.
- **선행 지식**: [[27-03_라우팅_테이블과_Internet_Gateway|27-03 라우팅 테이블과 Internet Gateway]], [[27-04_NAT_Gateway|27-04 NAT Gateway]], [[27-06_Security_Group과_Network_ACL|27-06 Security Group과 Network ACL]]
- **난이도**: 보통
- **관련 장**: [[11-06_DNS_메시지와_암호화_전송|11-06 DNS 메시지와 암호화 전송]], [[27-07_VPC_Peering과_Transit_Gateway|27-07 VPC Peering과 Transit Gateway]], [[27-11_ALB와_NLB의_Target_Group|27-11 ALB와 NLB의 Target Group]], [[27-17_네트워크_비용|27-17 네트워크 비용]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 게이트웨이 엔드포인트 | 2 | 4 | 5 | 4 | 4 |
| 인터페이스 엔드포인트 | 2 | 4 | 5 | 4 | 5 |
| 내 서비스를 PrivateLink로 | 2 | 3 | 4 | 3 | 2 |

## 1. 한 문장 정의

**VPC Endpoint는** VPC 안의 서버가 공인 주소도 NAT Gateway도 없이 AWS 서비스나 다른 VPC의 서비스에 닿게 하는 문이에요. 그 가운데 서브넷에 카드를 만드는 방식의 바탕 기술이 **PrivateLink**예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 회사 건물과 길 건너 창고
> 창고(S3)에 물건을 가지러 갈 때마다 정문(NAT Gateway)을 지나면 무게만큼 통행료를 내요. 건물 뒤에 창고로 바로 가는 **쪽문**을 내면 통행료가 없어요. 창고 말고 다른 가게는 우리 건물 안에 **창구**를 하나 차려 줘요. 창구에는 자릿세가 있어요.

**비유와 다른 점**: 정문으로 나가도 **인터넷을 지나는 것은 아니에요.** 공인 주소를 쓰더라도 AWS 안끼리의 통신은 AWS의 망에 머물러요. 문을 내는 까닭은 요금, NAT Gateway의 한도, 그리고 "어느 문으로 왔는가"로 허락하기예요.

## 3. 등장 배경

S3, DynamoDB, Secrets Manager 같은 서비스는 VPC가 아니라 **공인 주소**에 있어요. 사설 서브넷의 서버가 부르려면 NAT Gateway를 거쳐야 했어요. 저장소가 있는 서브넷은 인터넷 길이 아예 없으니 백업을 S3에 올릴 수도 없었고요.

S3의 게이트웨이 엔드포인트(2015년)가 먼저 나왔고, PrivateLink(2017년)로 다른 서비스와 고객이 만든 서비스까지 넓어졌어요.

## 4. 핵심 개념

### 4.1 문은 두 가지예요

![[네트워크_27-08_두_문.svg]]

| | 게이트웨이 | 인터페이스(PrivateLink) |
|---|---|---|
| 되는 서비스 | S3, DynamoDB **둘뿐** | 대부분의 AWS 서비스, 다른 회사의 서비스 |
| 생기는 것 | 라우팅 테이블의 한 줄 | 고른 서브넷마다 카드와 사설 주소 |
| 바뀌는 것 | 길 | **이름의 답** |
| 보안 그룹 | 없어요 | 카드 앞에 붙어요 |
| 회사 망, 다른 VPC에서 | 못 써요 | 써요 |
| 요금 | 없어요 | 카드마다 시간 요금, GB마다 처리 요금 |

S3는 둘 다 돼요. VPC 안에서는 게이트웨이를 쓰고, 회사 망에서 전용선으로 S3를 부를 때만 인터페이스를 더해요.

### 4.2 게이트웨이 엔드포인트는 길을 바꿔요

`app-a`와 `app-c`의 테이블 가운데 `app-a` 쪽에만 엔드포인트를 붙였어요. S3가 본 손님의 주소예요.

| 부른 곳 | 붙이기 전 | 붙인 뒤 |
|---|---|---|
| `app-a` | `198.51.100.30` (NAT Gateway) | `10.0.10.87` (자기 주소) |
| `app-c` | `198.51.100.31` (NAT Gateway) | `198.51.100.31` **그대로** |
| `db` (인터넷 길이 없음) | 못 가요 | `10.0.20.40` |

이름도 코드도 그대로예요. S3의 주소 묶음(접두사 목록)이 `0.0.0.0/0`보다 좁아서 그 줄이 이겨요.

**붙이는 순간 열려 있던 S3 연결은 끊겨요.** 실습에서도 쓰던 연결이 `Connection reset by peer`로 끝났어요. 큰 업로드가 도는 시간은 피해요.

### 4.3 인터페이스 엔드포인트는 이름의 답을 바꿔요

`secretsmanager.ap-northeast-2.amazonaws.com`을 `app-a`에서 물었어요.

| | DNS의 답 | 서비스가 본 주소 |
|---|---|---|
| 만들기 전 | `192.0.2.90` | `198.51.100.30` |
| 만든 뒤 | `10.0.10.4`, `10.0.11.4` | `10.0.10.87` |

**사설 DNS**(private DNS)를 켜 두면 VPC 안에서 원래 이름이 카드의 주소로 풀려요. 코드는 고칠 것이 없어요. 대신 **VPC 전체**가 한꺼번에 새 문으로 몰려요. 그 문의 보안 그룹이 닫혀 있으면 VPC 전체의 호출이 멈춰요.

그런데 보안 그룹을 안 적으면 VPC의 **기본 보안 그룹**이 붙어요. 그것은 자기 그룹끼리만 허락해요. 실습에서도 만든 바로 그 순간부터 호출이 시간 초과가 됐어요.

### 4.4 내 서비스도 이렇게 내놓을 수 있어요

![[네트워크_27-08_한_방향.svg]]

은행 팀이 NLB(TCP를 나눠 주는 로드밸런서) 앞에 **엔드포인트 서비스**를 만들고, 상점이 자기 서브넷에 그 서비스의 카드를 만들었어요. 두 VPC의 대역이 똑같이 `10.0.0.0/16`인데도 됐어요. 상점은 자기 서브넷의 `10.0.10.4`만 부르니까요.

- **한 방향**이에요. 상점만 먼저 걸 수 있어요. 라우팅 테이블은 양쪽 다 고치지 않아요.
- 은행 서버가 본 손님은 `10.0.0.5`, **NLB의 주소**예요. 진짜 손님을 알려면 프록시 프로토콜을 켜요([[20-07_실제_클라이언트_IP_식별|20-07 실제 클라이언트 IP 식별]]).
- 은행은 요청마다 받아들일지 고를 수 있어요(acceptance).

### 4.5 문마다 허락하는 것을 정해요

엔드포인트에는 **정책**이 붙어요. 처음에는 모두 허락이에요.

- **엔드포인트의 정책**: "이 문으로는 우리 버킷만." 훔친 열쇠로 남의 버킷에 데이터를 빼돌리는 길을 막아요.
- **버킷의 정책**: "이 버킷은 이 문으로 온 것만." 열쇠가 새어도 밖에서는 못 읽어요.

IAM의 권한을 대신하지는 않아요. 모두 통과해야 돼요.

> [!note]- 더 깊이: 인터페이스 엔드포인트의 한도
> AZ마다 기본 10 Gbps이고 저절로 100 Gbps까지 늘어요. MTU는 8,500바이트예요. 더 큰 패킷은 버려져요. VPC 하나에 기본 50개까지 만들어요. `ping`에는 답하지 않으니 `nc -zv 이름 443`으로 확인해요.

## 5. 내부 구조

| 이름 | 하는 일 |
|---|---|
| 접두사 목록(`pl-…`) | S3의 공인 주소 묶음. 라우팅 테이블과 보안 그룹에 적어요 |
| 엔드포인트 카드 | 고른 서브넷의 사설 주소. AWS가 관리해서 내가 떼거나 고칠 수 없어요 |
| 리전 이름, AZ 이름 | `vpce-….서비스.리전.vpce.amazonaws.com`. 모든 카드 또는 AZ 하나의 카드로 풀려요 |
| 사설 DNS | 원래 이름을 카드의 주소로 풀어 주는, VPC에만 보이는 영역 |
| 엔드포인트 서비스 | 내놓는 쪽의 NLB와 받아들임 설정 |

사설 DNS를 쓰려면 VPC의 DNS 설정 둘(`enableDnsSupport`, `enableDnsHostnames`)이 켜져 있어야 해요.

## 6. 내부 동작 원리

**게이트웨이**: 앱이 S3의 이름을 물으면 **공인 주소**가 그대로 나와요. 패킷의 목적지가 접두사 목록에 맞아서 NAT Gateway 대신 엔드포인트로 가요. 출발지 주소가 바뀌지 않아요.

**인터페이스**: 앱이 이름을 물으면 카드의 사설 주소가 나와요. VPC 안의 통신이니 `local` 길로 가요. 카드의 보안 그룹을 지나면 PrivateLink가 서비스로 넘겨요.

둘의 차이 때문에 **NACL**의 규칙도 달라요. 게이트웨이는 S3의 공인 대역을 열어야 하고(접두사 목록은 NACL에 못 적어요), 인터페이스는 내 VPC의 대역만 열면 돼요.

## 7. 시각화

어떤 문을 낼지 고르는 순서예요.

```mermaid
flowchart TB
    A{"무엇을 부르나요?"}
    A -->|"S3, DynamoDB"| B["게이트웨이 엔드포인트<br>무료이니 늘 만들어요"]
    A -->|"다른 AWS 서비스"| C{"NAT Gateway가 없거나<br>전송량이 많나요?"}
    C -->|"네"| D["인터페이스 엔드포인트"]
    C -->|"아니요"| E["NAT Gateway로 충분해요"]
    A -->|"다른 VPC의 API 하나"| F["PrivateLink"]
```

## 8. 실제 데이터 예시

엔드포인트를 붙인 뒤 `app-a-rt`예요. 마지막 줄은 AWS가 적었고 손으로 못 지워요.

```text
10.0.0.0/16              local
0.0.0.0/0                nat-ac2a3cc32bea4b20b
pl-2597cd90793af855c     vpce-85cfc6fd29fcca7ec
```

**계산(S3)**: 이미지와 백업으로 한 달에 3,000GB를 S3와 주고받아요. NAT Gateway의 처리 요금이 GB마다 0.045달러(오하이오)예요.

```text
NAT Gateway로     3,000GB × 0.045  =  135달러
게이트웨이 엔드포인트로              =    0달러
```

**계산(다른 서비스)**: 인터페이스 엔드포인트는 카드마다 시간당 0.01달러, GB마다 0.01달러예요(요금표의 예시). AZ 두 곳에 두고 730시간이면 켜 둔 요금만 14.6달러예요.

```text
GB마다 아끼는 돈     0.045 - 0.01   =  0.035달러
본전이 되는 양       14.6 ÷ 0.035   ≈  417GB
```

비밀번호 몇 개를 읽는 Secrets Manager가 한 달에 417GB를 넘을 일은 없어요. **이런 문은 돈을 아끼려고가 아니라 NAT Gateway 없이 살려고 내요.** 로그를 많이 보내는 CloudWatch Logs나 이미지를 받는 ECR은 따져 볼 만해요.

## 9. 실제 코드 및 설정 예시

**명령: S3의 문을 내요.** 사설 서브넷의 테이블을 **빠짐없이** 적어요.

```bash
aws ec2 create-vpc-endpoint --vpc-id vpc-… \
  --service-name com.amazonaws.ap-northeast-2.s3 \
  --route-table-ids rtb-앱a rtb-앱c rtb-데이터
```

**설정: Terraform으로 서비스 여러 개의 문을 한 번에 내요.** 실행하지 않은 예시예요. `ecr.api`와 `ecr.dkr`은 컨테이너 이미지를 받을 때 둘 다 필요하고, 이미지의 층은 S3에서 오니 S3의 문도 있어야 해요.

```hcl
resource "aws_vpc_endpoint" "private" {
  for_each            = toset(["ecr.api", "ecr.dkr", "logs", "secretsmanager"])
  vpc_id              = aws_vpc.shop.id
  service_name        = "com.amazonaws.ap-northeast-2.${each.key}"
  vpc_endpoint_type   = "Interface"
  subnet_ids          = [aws_subnet.app_a.id, aws_subnet.app_c.id]
  security_group_ids  = [aws_security_group.endpoint.id]  # 앱에서 443
  private_dns_enabled = true
}
```

**설정: 버킷 정책으로 우리 문으로 온 것만 허락해요.** 실행하지 않은 예시예요. 콘솔에서 보는 것도 막히니 관리자의 길을 따로 남겨요.

```json
{ "Effect": "Deny", "Principal": "*",
  "Action": ["s3:GetObject", "s3:PutObject"],
  "Resource": "arn:aws:s3:::우리-버킷/*",
  "Condition": {
    "StringNotEquals": { "aws:sourceVpce": "vpce-1a2b3c4d" } } }
```

자바의 AWS SDK는 고칠 것이 없어요. 리전의 원래 이름을 부르니까요. 사설 DNS를 껐을 때만 `endpointOverride`에 엔드포인트의 이름을 적어요.

## 10. 장점과 단점

- **장점**
  - NAT Gateway의 요금과 포트를 아껴요.
  - 인터넷 길이 없는 서브넷에서도 AWS 서비스를 써요.
  - "어느 문으로 왔는가"로 한 번 더 허락해요.
- **단점**
  - 인터페이스는 서비스마다, AZ마다 요금이 붙어요. 서비스 열 개에 AZ 둘이면 한 달에 146달러예요.
  - VPC 전체의 이름 풀이가 바뀌어서, 설정 하나의 실수가 크게 번져요.

## 11. 관련 기술과 비교

| | 이어지는 것 | 대역이 겹치면 | 먼저 거는 쪽 | 바꾸는 곳 |
|---|---|---|---|---|
| PrivateLink | 서비스 하나 | 돼요 | 쓰는 쪽만 | 쓰는 쪽의 카드 |
| VPC Peering | VPC 전체 | 안 돼요 | 양쪽 | 양쪽 라우팅 테이블 |
| Transit Gateway | 붙은 VPC 전체 | 겹친 것끼리는 안 돼요 | 양쪽 | 양쪽 라우팅 테이블 |
| NAT Gateway | 인터넷 전체 | 상관없어요 | 안쪽만 | 서브넷의 테이블 |

## 12. 실제 서비스 적용 사례

- **인터넷 없는 서브넷의 ECS와 EKS**: `ecr.api`, `ecr.dkr`, `logs`의 인터페이스 엔드포인트와 S3의 게이트웨이 엔드포인트로 이미지를 받고 로그를 보내요.
- **DB 백업**: 저장소 서브넷의 테이블에 S3의 문만 붙여요. 인터넷 길은 여전히 없어요.
- **외부 회사의 API**: 결제나 모니터링 회사가 엔드포인트 서비스를 내놓으면, 공인 주소를 열지 않고 내 서브넷의 카드로 불러요.

## 13. 장애 상황과 해결 방법

### 13.1 엔드포인트를 만들자 모든 서버의 비밀번호 읽기가 멈췄어요

**상황**: Secrets Manager의 엔드포인트를 만들었어요. 그 직후부터 새로 뜨는 서버가 모두 시작에 실패해요. 연결 시간 초과예요.

**원인**: 보안 그룹을 안 적어서 기본 보안 그룹이 붙었어요. 사설 DNS가 켜져 있어 VPC 전체가 닫힌 문으로 갔어요.

**확인**: `dig +short`가 사설 주소를 답하고, `nc -zv 이름 443`이 시간 초과예요.

**임시 해결**: 엔드포인트의 보안 그룹에 앱에서 오는 443을 허락해요. 급하면 사설 DNS를 꺼서 NAT Gateway로 돌려요. **근본 해결**: 엔드포인트용 보안 그룹을 먼저 만들고 함께 지정해요. **재발 방지**: 새 엔드포인트는 사설 DNS를 끈 채 만들고, 전용 이름으로 시험한 뒤 켜요.

### 13.2 S3의 문을 냈는데 NAT Gateway 요금이 그대로예요

**상황**: 게이트웨이 엔드포인트를 만들고 한 달이 지났는데 처리량이 반밖에 안 줄었어요.

**원인**: AZ마다 라우팅 테이블이 다른데 하나에만 붙였어요. 다른 리전의 버킷을 읽는 것도 게이트웨이로는 안 가요.

**확인**: `describe-vpc-endpoints`의 `RouteTableIds`를 사설 서브넷의 테이블과 견줘요. S3 접근 기록의 손님 주소가 NAT Gateway의 공인 주소인 것을 찾아요.

**임시 해결과 근본 해결**: 빠진 테이블을 `modify-vpc-endpoint --add-route-table-ids`로 더해요. **재발 방지**: 테이블을 만드는 코드에서 엔드포인트도 함께 붙여요.

### 13.3 엔드포인트의 정책을 조였더니 배포가 멈췄어요

**상황**: S3 엔드포인트의 정책을 "우리 버킷만"으로 바꿨어요. 돌던 앱은 괜찮은데 새 컨테이너가 이미지를 못 받아요.

**원인**: ECR은 이미지의 층을 **AWS가 가진 S3 버킷**(`prod-리전-starport-layer-bucket`)에 둬요. 그 버킷이 막혔어요.

**확인**: 이미지 정보는 받는데 층을 내려받다가 S3의 `403`이 나와요.

**임시 해결**: 정책을 되돌려요. **근본 해결**: 그 버킷의 `s3:GetObject`를 허락에 더해요. **재발 방지**: 정책을 조이기 전에 S3 접근 기록과 CloudTrail로 어떤 버킷을 쓰는지 모아요.

## 14. 자주 하는 오해

- **"NAT Gateway로 S3에 가면 인터넷을 지나요."** AWS 안끼리는 공인 주소를 써도 AWS의 망에 머물러요. 요금과 한도가 문제예요.
- **"S3도 인터페이스로 만드는 게 더 좋아요."** VPC 안에서만 쓰면 요금만 더 내요. 게이트웨이가 무료예요.
- **"게이트웨이 엔드포인트를 만들면 피어링한 VPC도 같이 써요."** 못 써요. VPC마다 만들어요.
- **"엔드포인트가 있으면 IAM 권한은 필요 없어요."** 길만 열려요. 권한은 따로 있어야 해요.

## 15. 실습

**환경**: [[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]]의 작은 AWS예요. 상자 안의 S3와 Secrets Manager는 부른 쪽의 주소를 그대로 답하는 작은 서버예요.

**준비: S3와 Secrets Manager의 이름을 적고, 지금 어떤 주소로 보이는지 봐요.** 앱은 NAT Gateway의 주소로 보이고, `db`는 못 가요.

```bash
cd _examples/27-01 && . ./lib.sh && up && shop
S3=s3.ap-northeast-2.amazonaws.com
SM=secretsmanager.ap-northeast-2.amazonaws.com
on app-a curl -s -m 1 $S3; on app-c curl -s -m 1 $S3
on db curl -s -m 1 $S3 || echo "db는 길이 없어요"
```

**무료 문: 붙이는 순간 열려 있던 연결이 끊겨요.** 한 연결로 4초 사이에 두 번 묻는 동안 문을 내요. 그 뒤 앱과 `db`는 자기 주소로 보이고, 빠뜨린 `app-c`는 그대로예요.

```bash
(on app-a python3 /ex/27-01/twice.py 4 $S3:80 &); sleep 2
aws ec2 create-vpc-endpoint --vpc-id $(of shop) \
  --service-name com.amazonaws.ap-northeast-2.s3 \
  --route-table-ids $(of app-a-rt) $(of data-rt) \
  $(tagged vpc-endpoint s3-ep) --query VpcEndpoint.State
sleep 4
on app-a curl -s -m 1 $S3; on app-c curl -s -m 1 $S3; on db curl -s -m 1 $S3
```

**닫힌 문: 보안 그룹을 안 적고 만들면 되던 호출이 멈춰요.** 이름의 답이 사설 주소로 바뀐 것과 막은 자리를 함께 봐요.

```bash
on app-a dig +short $SM; on app-a curl -s -m 1 $SM:443; clear_logs
aws ec2 create-vpc-endpoint --vpc-id $(of shop) --vpc-endpoint-type Interface \
  --service-name com.amazonaws.ap-northeast-2.secretsmanager \
  --subnet-ids $(of app-a) $(of app-c) $(tagged vpc-endpoint sm-ep) \
  --query VpcEndpoint.Groups[].GroupName --output text
on app-a dig +short $SM
on app-a curl -s -m 1 $SM:443 || echo "멈췄어요"; why
```

**문 열기: 엔드포인트용 보안 그룹을 만들어 붙이면 다시 돼요.** 서비스에는 앱의 사설 주소가 보여요.

```bash
aws ec2 create-security-group --group-name ep-sg --description endpoint \
  --vpc-id $(of shop) --query GroupName
aws ec2 authorize-security-group-ingress --group-id $(of ep-sg) \
  --protocol tcp --port 443 --source-group $(of app-sg) --query Return
aws ec2 modify-vpc-endpoint --vpc-endpoint-id $(of sm-ep) \
  --add-security-group-ids $(of ep-sg) --query Return
on app-a curl -s -m 1 $SM:443
```

**은행 팀 쪽: 대역이 똑같은 VPC에서 NLB를 세우고 서비스로 내놓아요.** 나오는 이름이 상점에 알려 줄 서비스의 이름이에요.

```bash
team bank 10.0.0.0/16
LB=$(aws elbv2 create-load-balancer --name bank-nlb --type network \
  --scheme internal --subnets $(of bank-a) --output text \
  --query LoadBalancers[].LoadBalancerArn)
TG=$(aws elbv2 create-target-group --name bank-tg --protocol TCP --port 80 \
  --target-type ip --vpc-id $(of bank) --output text \
  --query TargetGroups[].TargetGroupArn)
aws elbv2 register-targets --target-group-arn $TG --targets Id=10.0.0.4
aws elbv2 create-listener --load-balancer-arn $LB --protocol TCP --port 443 \
  --default-actions Type=forward,TargetGroupArn=$TG --query Listeners[].Port
SVC=$(aws ec2 create-vpc-endpoint-service-configuration --output text \
  --network-load-balancer-arns $LB --no-acceptance-required \
  --query ServiceConfiguration.ServiceName); echo $SVC
```

**상점 쪽: 내 서브넷의 카드로 은행 서버를 불러요.** 은행 서버에는 NLB의 주소가 보이고, 거꾸로는 못 걸어요.

```bash
BANK=$(aws ec2 create-vpc-endpoint --vpc-id $(of shop) \
  --vpc-endpoint-type Interface --service-name $SVC \
  --subnet-ids $(of app-a) --security-group-ids $(of ep-sg) --output text \
  $(tagged vpc-endpoint bank-ep) --query VpcEndpoint.DnsEntries[].DnsName)
on app-a dig +short $BANK; on app-a curl -s -m 1 $BANK:443
on bank-1 curl -s -m 1 10.0.10.87:8080 || echo "거꾸로는 못 가요"
```

**정리**: `down`

## 16. 핵심 요약

- S3와 DynamoDB는 게이트웨이 엔드포인트가 무료예요. 사설 서브넷의 테이블마다 붙여요.
- 다른 서비스는 인터페이스 엔드포인트예요. 서브넷의 카드, 보안 그룹, 사설 DNS가 한 묶음이에요.
- PrivateLink는 서비스 하나만, 한 방향으로 이어요. 대역이 겹쳐도 돼요.
- 실무에서 특히: VPC를 만들 때 S3의 문을 함께 만들어요.
- 면접에서 특히: 길을 바꾸는 것과 이름의 답을 바꾸는 것의 차이를 말해요.
- 장애 분석에서 특히: 엔드포인트의 보안 그룹, 빠진 테이블, 정책을 봐요.

## 17. 이해도 검증

1. **(객관식)** 게이트웨이 엔드포인트로 갈 수 있는 것은 무엇인가요?
   ① Secrets Manager ② DynamoDB ③ ECR ④ 다른 회사의 API
2. **(단답형)** 인터페이스 엔드포인트를 만든 뒤에도 코드의 주소를 안 고쳐도 되게 하는 설정은 무엇인가요?
3. **(단답형)** 라우팅 테이블에서 S3의 주소 묶음을 가리키는 것은 무엇인가요?
4. **(계산)** 한 달에 8,000GB를 NAT Gateway(GB마다 0.045달러)로 S3에 올려요. 게이트웨이 엔드포인트로 바꾸면 얼마를 아끼나요?
5. **(계산)** 서비스 6개의 인터페이스 엔드포인트를 AZ 3곳에 둬요. 카드마다 시간당 0.01달러, 730시간이면 켜 둔 요금은 얼마인가요?
6. **(서술형)** S3의 게이트웨이 엔드포인트를 붙이면 S3가 보는 손님의 주소는 어떻게 바뀌나요? 버킷 정책에 NAT Gateway의 주소를 적어 뒀다면 어떻게 되나요?
7. **(동작 원리)** 게이트웨이와 인터페이스 엔드포인트에서 S3의 이름을 물은 답은 각각 어떤 주소인가요?
8. **(장애 분석)** 엔드포인트를 만든 뒤 같은 AZ의 앱은 되는데, 다른 보안 그룹을 쓰는 배치 서버만 시간 초과예요. 무엇을 보나요?
9. **(설계)** 우리 재고 API를 협력사 스무 곳의 VPC에서 부르게 하려고 해요. 협력사의 대역은 모르고, 다른 서버는 보여 주고 싶지 않아요. 어떻게 할까요?

> [!success]- 정답과 해설
> 1. **게이트웨이로 되는 것**: DynamoDB예요. S3와 이것 둘뿐이에요.
> 2. **코드를 안 고치는 설정**: 사설 DNS(private DNS)예요.
> 3. **S3의 주소 묶음**: 접두사 목록(`pl-…`)이에요.
> 4. **아끼는 돈**: 8,000 × 0.045 = 360달러예요.
> 5. **켜 둔 요금**: 6 × 3 × 0.01 × 730 = 131.4달러예요.
> 6. **손님의 주소**: NAT Gateway의 공인 주소에서 앱의 사설 주소로 바뀌어요. 공인 주소만 허락한 버킷 정책이면 `403`이 나요. 붙이기 전에 `aws:sourceVpce` 조건을 더해요.
> 7. **이름의 답**: 게이트웨이는 S3의 공인 주소 그대로, 인터페이스는 내 서브넷에 있는 카드의 사설 주소예요.
> 8. **배치 서버만 안 될 때**: 엔드포인트의 보안 그룹이 앱의 그룹만 허락하는지 봐요. 사설 DNS는 VPC 전체에 걸리니 배치 서버도 같은 문으로 가요.
> 9. **협력사에 내놓기**: NLB 앞에 엔드포인트 서비스를 만들고 협력사의 계정을 허락 목록에 적어요. 대역이 겹쳐도 되고, 재고 API만 보이고, 협력사만 먼저 걸 수 있어요. 협력사를 구분해야 하면 프록시 프로토콜 머리의 엔드포인트 아이디를 봐요.

## 18. 예상 기술 면접 질문

**Q1. Gateway Endpoint와 Interface Endpoint의 차이를 설명해 주세요.**

- 답변: Gateway Endpoint는 S3와 DynamoDB에만 있고 무료예요. 라우팅 테이블에 서비스의 접두사 목록으로 가는 경로를 추가하는 방식이라 이름은 여전히 공인 IP로 풀려요. Interface Endpoint는 PrivateLink로, 선택한 서브넷에 ENI를 만들고 프라이빗 DNS로 서비스 이름을 그 사설 IP로 풀어 줘요. 보안 그룹을 적용할 수 있고 온프레미스나 피어링된 VPC에서도 접근할 수 있지만, AZ별 시간 요금과 데이터 처리 요금이 있어요.
- 꼬리 질문: Interface Endpoint를 만든 직후 장애가 난다면요? (프라이빗 DNS 때문에 VPC 전체가 새 ENI로 가는데, 보안 그룹이 443을 막고 있는지 먼저 봐요.)

**Q2. 다른 팀의 VPC에 있는 API를 써야 해요. Peering과 PrivateLink 가운데 무엇을 고르나요?**

- 답변: API 하나만 필요하면 PrivateLink를 골라요. 서비스만 노출되고, 소비자 쪽에서만 연결을 시작할 수 있고, CIDR이 겹쳐도 돼요. 여러 서비스가 서로 불러야 하거나 양방향 통신이 많으면 Peering이 단순하고 시간 요금도 없어요.
- 꼬리 질문: PrivateLink에서 제공자가 보는 클라이언트 IP는요? (NLB의 사설 IP예요. 원래 주소가 필요하면 Proxy Protocol v2를 켜요.)

## 19. 참고 자료

2026-12-25에 확인했어요. S3가 보는 주소, 끊기는 연결, 이름의 답, 닫힌 보안 그룹, 대역이 같은 두 VPC의 PrivateLink는 작은 AWS에서 직접 봤어요. 그 안의 S3와 Secrets Manager는 주소만 답하는 흉내라 **정책과 권한은 시험하지 못했어요.** 요금과 한도는 문서로만 확인했고, **진짜 계정에서는 실행하지 않았어요.** 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [AWS PrivateLink: Gateway endpoints](https://docs.aws.amazon.com/vpc/latest/privatelink/gateway-endpoints.html): 무료, 접두사 목록, NACL에는 못 적음, 다른 리전
- [AWS PrivateLink: Gateway endpoints for Amazon S3](https://docs.aws.amazon.com/vpc/latest/privatelink/vpc-endpoints-s3.html): 열린 연결이 끊김, 출발지 주소, 피어링 너머에서는 못 씀, `aws:sourceVpce`
- [AWS PrivateLink: Create an interface endpoint](https://docs.aws.amazon.com/vpc/latest/privatelink/create-interface-endpoint.html): 기본 보안 그룹, 사설 DNS, `ping`에 답하지 않음
- [AWS PrivateLink: Access AWS services](https://docs.aws.amazon.com/vpc/latest/privatelink/privatelink-access-aws-services.html): 리전 이름과 AZ 이름
- [AWS PrivateLink: Create an endpoint service](https://docs.aws.amazon.com/vpc/latest/privatelink/create-endpoint-service.html): NLB의 주소가 보임, 받아들임
- [AWS PrivateLink: Endpoint policies](https://docs.aws.amazon.com/vpc/latest/privatelink/vpc-endpoints-access.html): 기본 정책, IAM과의 관계
- [AWS PrivateLink: Quotas](https://docs.aws.amazon.com/vpc/latest/privatelink/vpc-limits-endpoints.html): 대역폭, 8,500바이트, 50개
- [AWS PrivateLink pricing](https://aws.amazon.com/privatelink/pricing/): 시간당 0.01달러 예시, GB마다 0.01달러
- [Amazon S3: AWS PrivateLink for Amazon S3](https://docs.aws.amazon.com/AmazonS3/latest/userguide/privatelink-interface-endpoints.html): 두 방식의 비교표
- [Amazon ECR: Interface VPC endpoints](https://docs.aws.amazon.com/AmazonECR/latest/userguide/vpc-endpoints.html): 필요한 엔드포인트 셋, 층이 있는 S3 버킷
- [AWS whitepaper: Multi-VPC, AWS PrivateLink](https://docs.aws.amazon.com/whitepapers/latest/building-scalable-secure-multi-vpc-network-infrastructure/aws-privatelink.html): 겹친 대역, 한 방향
- [Amazon VPC FAQs](https://aws.amazon.com/vpc/faqs/): 공인 주소를 써도 AWS의 망에 머무름
