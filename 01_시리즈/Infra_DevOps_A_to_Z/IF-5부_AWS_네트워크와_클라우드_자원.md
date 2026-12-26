---
tags: [infra, java, spring]
---
# 5부. AWS 네트워크와 클라우드 자원 ^part-05

이전: [[IF-4부_Docker와_실행_환경|4부]] · [[IF_학습_로드맵|학습 로드맵]] · 다음: [[IF-6부_클라우드_자원을_코드로_관리한다|6부]]

> [!abstract] 5부에서 할 수 있게 되는 일
> 컴퓨터를 어디서 몇 대 빌릴지 **고장과 요금으로** 정해요. 인터넷에서 앱까지, 앱에서 인터넷까지의 길을 각각 그리고 막힌 자리를 찾아요. 서버를 끌 때 놓치는 요청을 0으로 만들어요. 그리고 무엇이 사라지면 데이터까지 사라지는지 갈라요.

![[if-p5_이번_부에서_다룰_곳.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[IF-5부_AWS_네트워크와_클라우드_자원#^if-16\|16장]] | 리전과 가용 영역을 어떻게 고를까? | 영역 하나를 잃어도 버틸 수를 셈해요 |
| [[IF-5부_AWS_네트워크와_클라우드_자원#^if-17\|17장]] | 인터넷에서 들어오고 나가는 경로는 어떻게 다를까? | 막힌 자리를 경로표, 주소, 문으로 좁혀요 |
| [[IF-5부_AWS_네트워크와_클라우드_자원#^if-18\|18장]] | 외부 주소가 어떻게 애플리케이션에 연결될까? | 놓치는 요청 없이 서버를 빼요 |
| [[IF-5부_AWS_네트워크와_클라우드_자원#^if-19\|19장]] | EC2가 사라지면 데이터도 없어질까? | 저장소마다 수명과 되돌리는 방법을 말해요 |

> [!note] 이번 부의 실험
> **진짜 AWS 계정은 쓰지 않았어요.** 자원은 AWS의 API를 흉내 내는 `moto 5.2.7`에 Terraform으로 만들었어요. 모양과 관계는 확인되지만 진짜 서버도 트래픽도 없어요. 네트워크의 동작은 리눅스와 HAProxy로, DB 복제는 진짜 PostgreSQL로 따로 돌렸어요. 요금은 AWS가 공개한 서울 리전 가격표로 셈했어요.

---

## 16장. 리전과 가용 영역을 어떻게 고를까? ^if-16

**먼저 알면 좋은 것**: [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-01|01장]]의 함께 꺼지는 것 · 이전 [[IF-4부_Docker와_실행_환경#^if-15|15장]] · 다음 [[IF-5부_AWS_네트워크와_클라우드_자원#^if-17|17장]]

### 먼저 답부터

**리전은 이용자와 법과 요금으로 고르고, 가용 영역은 하나가 통째로 꺼져도 버티도록 둘 이상 골라요. 여러 곳에 놓기만 해서는 부족하고, 남은 곳이 모든 요청을 받을 만큼 넉넉해야 해요.**

![[if-16-1_영역_둘에_걸친_세_겹.svg]]

- 앞문은 공개 서브넷, 앱은 사설 서브넷, DB는 바깥 길이 없는 서브넷에 둬요.
- 앱을 두 영역에 3개씩 두면 하나를 잃을 때 **절반**만 남아요.
- 앱을 늘리면 DB 연결도 늘어요. 둘을 함께 셈해요.

### 먼저 예상해 보세요

> 가장 바쁠 때 앱 6개가 필요해요. 두 영역에 3개씩 뒀어요. 한 영역이 꺼졌어요. 몇 개를 더 켜야 하고, 그동안 이용자는 무엇을 볼까요?

### 리전은 도시, 가용 영역은 전기가 따로인 건물이에요

AWS는 컴퓨터를 빌려주는 회사예요. **리전**은 서울(`ap-northeast-2`)처럼 멀리 떨어진 한 지역이에요. 그 안의 **가용 영역**(AZ)은 전기와 네트워크를 따로 쓰는 데이터 센터의 묶음이에요. 한 리전 안의 영역끼리는 가깝고 빨라요.

| 고르는 것 | 무엇을 보나 | 돌멩이 서비스의 답 |
|---|---|---|
| **리전** | 이용자까지의 거리, 데이터를 둘 수 있는 나라, 필요한 서비스가 있나, 요금 | 서울 |
| **가용 영역** | 하나가 꺼져도 남는 수, 영역 사이 요금 | 둘에서 시작 |
| **여러 리전** | 리전이 통째로 멈춰도 되나, 데이터를 맞추는 어려움 | 아직 안 해요. [[IF-14부_보안과_데이터_복구#^if-54\|54장]]에서 백업만 다른 리전에 |

**정확히 말하면** 영역의 이름 `ap-northeast-2a`는 내 계정에서 부르는 이름이에요. 오래된 계정은 일부 리전에서 같은 이름이 다른 건물을 가리켜요. 다른 회사와 같은 건물인지 맞춰 봐야 하면 `apne2-az1`처럼 생긴 **영역 ID**로 비교해요.

### 네트워크를 세 겹으로 나눠요

내 자원만 있는 가상 네트워크를 **VPC**라고 해요. VPC의 주소를 잘라 영역 하나에 놓은 조각이 **서브넷**이에요. 서브넷은 영역 둘에 걸칠 수 없어요. 그래서 겹마다 영역 수만큼 만들어요.

```hcl src=infra/aws/network.tf#plan
locals {
  zones = { a = 0, c = 1 } # 이름표와 순서
  vpc   = "10.20.0.0/16"
  # 공개는 /24, 사설은 넉넉하게 /20, 데이터는 /24
  public  = { for z, i in local.zones : z => cidrsubnet(local.vpc, 8, i) }
  private = { for z, i in local.zones : z => cidrsubnet(local.vpc, 4, i + 1) }
  data    = { for z, i in local.zones : z => cidrsubnet(local.vpc, 8, i + 240) }
}
```

가짜 AWS에 만들어 본 결과예요. 자원 41개가 생겼어요.

```text out=scripts/16-aws
terraform validate: Success! The configuration is valid.
Plan: 41 to add, 0 to change, 0 to destroy.
Apply complete! Resources: 41 added, 0 changed, 0 destroyed.

서브넷     영역             범위            쓸 수 있는 주소  바깥으로 가는 길
public-a   ap-northeast-2a  10.20.0.0/24    251              IGW
public-c   ap-northeast-2c  10.20.1.0/24    251              IGW
private-a  ap-northeast-2a  10.20.16.0/20   4,091            NAT a
private-c  ap-northeast-2c  10.20.32.0/20   4,091            NAT c
data-a     ap-northeast-2a  10.20.240.0/24  251              없음
data-c     ap-northeast-2c  10.20.241.0/24  251              없음
```

쓸 수 있는 주소가 256이 아니라 251이에요. AWS가 서브넷마다 **다섯 개를 가져가요.** 앱이 들어갈 사설 서브넷만 크게 잡은 까닭은 쿠버네티스 때문이에요. EKS의 기본 방식은 Pod마다 이 주소를 하나씩 써요. 작게 잡으면 컴퓨터는 남는데 **주소가 모자라** Pod가 안 떠요([[IF-9부_용량_오토스케일링과_EKS#^if-34|34장]]).

```mermaid
flowchart LR
    U["이용자"] --> A["공개 서브넷<br>앞문 (ALB)"]
    A --> B["사설 서브넷<br>앱"]
    B --> C["데이터 서브넷<br>DB"]
    B -.->|"나가는 길만"| N["공개 서브넷<br>NAT"]
    N -.-> I["인터넷"]
```

### 하나를 잃어도 버티려면 남는 몫이 필요해요

예상 문제로 돌아가요. 3개가 남아요. 필요한 것의 절반이에요. 새 서버를 켜는 몇 분 동안 요청은 밀리고, 같은 순간 다른 회사들도 남은 영역에서 서버를 찾아요. 그래서 **미리** 켜 둬요.

```python src=models/aws_zones.py#zones
def plan(zones):
    left_zones = max(1, zones - 1)            # 하나를 잃고 남은 곳이 모두 맡으려면
    each = math.ceil(NEED / left_zones)
    total = each * zones; left = total - each
    return each, total, left
```

```text out=models/aws_zones
[가장 바쁠 때 앱 6개가 필요해요]
영역 수  영역마다  모두  하나를 잃으면   평소에 노는 몫  DB 연결 예산 144개
1곳      6개       6개   0개 남음, 멈춤  0%              96개 들어가요
2곳      6개       12개  6개 남음        50%             168개 넘쳐요
3곳      3개       9개   6개 남음        33%             132개 들어가요
4곳      2개       8개   6개 남음        25%             120개 들어가요

[2곳에 3개씩만 두면] 한 곳을 잃을 때 3개가 남아요. 필요한 것의 50%예요
```

![[if-16-2_하나를_잃어도_버티는_수.svg]]

영역이 많을수록 노는 몫이 줄어요. 그런데 오른쪽 칸을 보세요. 두 영역에 6개씩 두면 배포하는 순간의 DB 연결이 168개가 돼 **예산 144개를 넘어요.** 앱만 보고 늘리면 다음에는 DB가 막혀요. 이 예산은 [[IF-9부_용량_오토스케일링과_EKS#^if-33|33장]]에서 자세히 다뤄요.

### 관리를 맡겨도 내 몫은 남아요

![[if-16-3_누가_무엇을_책임지나.svg]]

AWS는 건물, 장비, 관리형 서비스의 운영체제를 맡아요. **내 데이터, 권한, 네트워크의 문, 백업을 켜는 일**은 언제나 내 몫이에요. 이 나눔을 **공동 책임 모델**이라고 해요. RDS가 백업 기능을 줘도 보관 기간을 0으로 두면 백업은 없어요.

### 일부러 깨 봐요: 두 영역에 놓았는데 함께 멈춰요

두 영역에 앱을 나눠 놓고 요금을 아끼려고 NAT는 `a`에 하나만 뒀어요. `a`가 꺼지면 어떻게 될까요?

`c`의 앱은 살아 있어요. 하지만 밖으로 나가는 길이 `a`의 NAT뿐이에요. 결제사도 알림 서비스도 못 불러요. 준비 검사가 그 서비스를 확인한다면 `c`의 앱까지 목록에서 빠져요. **나눠 놓은 것은 앱이고, 길은 하나였어요.**

**고친 뒤**: 영역마다 NAT를 두고, 사설 경로표가 **같은 영역의** NAT를 가리키게 해요. 위 결과의 `NAT a`, `NAT c`가 그것이에요. 2025년 11월에 나온 **리전 NAT 게이트웨이**는 영역을 알아서 넓혀요. 다만 새 영역으로 넓히는 데 60분까지 걸릴 수 있다고 문서가 말해요.

**그래도 남는 위험**: 하나뿐인 것은 NAT 말고도 숨어 있어요. DB 원본, 한 대짜리 캐시, 사내망 연결을 하나씩 짚어 "이것이 `a`와 함께 꺼지면?"을 물어봐요.

### 무엇을 고를까요

| 놓는 방법 | 버티는 고장 | 대가 | 이럴 때 |
|---|---|---|---|
| 영역 하나 | 서버 한 대 | 가장 싸요. 영역이 꺼지면 멈춰요 | 개발, 멈춰도 되는 내부 도구 |
| **영역 둘이나 셋** | 영역 하나 | 노는 서버, 영역 사이 요금 | 이용자가 있는 거의 모든 서비스 |
| 여러 리전 | 리전 하나 | 데이터 맞추기, 두 배가 넘는 요금과 운영 | 법이나 계약이 요구할 때 |

> [!example] 실무에서 만나면
> 새 회사의 네트워크를 처음 볼 때 치는 명령이에요. 읽기만 해요.
> ```bash
> aws ec2 describe-availability-zones --output table \
>   --query 'AvailabilityZones[].[ZoneName,ZoneId,State]'
> aws ec2 describe-subnets --output table \
>   --query 'Subnets[].[SubnetId,AvailabilityZone,CidrBlock,AvailableIpAddressCount]'
> aws ec2 describe-nat-gateways --output table \
>   --query 'NatGateways[].[NatGatewayId,SubnetId,State]'
> ```
> 영역마다 서브넷이 고르게 있나, 남은 주소가 넉넉한가, NAT가 한 영역에만 있나를 봐요. 진짜 계정에서는 돌려 보지 못했어요.

### 일곱 질문으로 정리하면

| 질문 | 리전과 가용 영역 |
|---|---|
| **왜 필요한가** | 건물 하나의 전기나 네트워크도 꺼지니까 |
| **푸는 문제** | 데이터 센터 하나의 고장이 서비스 전체를 멈추는 것 |
| **안에서 하는 일** | 영역마다 전기와 네트워크를 나누고 빠른 선으로 이어요 |
| **없으면 생기는 일** | 한 건물의 정전에 앱과 DB와 백업이 함께 사라져요 |
| **쓸 때와 안 쓸 때** | 멈추면 안 되는 서비스는 둘 이상. 시험 환경은 하나로 아껴요 |
| **대안과 대가** | 여러 리전. 더 큰 고장을 버티지만 데이터가 어긋나는 문제를 떠안아요 |
| **고장 나면** | 영역별로 나눠 오류율을 봐요. 한쪽만 나쁘면 그쪽으로 보내는 것을 멈춰요 |

### 스스로 확인하기

**핵심 세 문장**

1. 리전은 이용자와 법과 요금으로, 영역은 고장을 나누려고 골라요.
2. 하나를 잃고 남은 수가 필요한 수보다 많아야 버텨요.
3. 앱만 나누지 말고 NAT, DB, 캐시처럼 하나뿐인 것을 찾아요.

**직접 풀어 보기**: 앱을 세 영역에 2개씩 뒀어요. 가장 바쁠 때 5개가 필요해요. 한 영역을 잃으면 버틸까요? 몇 개씩 둬야 하고, 하나에 DB 연결 12개일 때 예산 144개 안에 들까요? 이어서 [[IF_연습문제#^ex-16|연습문제 16]]. 해설은 [[IF_연습문제_해설#^sol-16|해설 16]].

**면접 질문**: "서비스를 여러 가용 영역에 배포하면 고가용성이 보장됩니까?" [[IF_면접_질문#^iv-16|면접 질문 16]]

- 꼬리 질문: 가용 영역 두 곳과 세 곳 가운데 무엇을 고르겠습니까?

**다음 장으로**: 사설 서브넷의 앱은 공인 주소가 없는데도 결제사를 불러요. 그런데 결제사는 우리 앱을 먼저 부를 수 없어요. 같은 선인데 왜 한쪽으로만 통할까요?

### 출처

- 리전과 영역: [AWS Regions and Availability Zones](https://docs.aws.amazon.com/global-infrastructure/latest/regions/aws-regions-availability-zones.html), 영역 ID: [AZ IDs](https://docs.aws.amazon.com/global-infrastructure/latest/regions/az-ids.html)
- 서브넷에서 못 쓰는 다섯 주소: [Subnet CIDR blocks](https://docs.aws.amazon.com/vpc/latest/userguide/subnet-sizing.html), NAT와 영역: [NAT gateway basics](https://docs.aws.amazon.com/vpc/latest/userguide/nat-gateway-basics.html), [Regional NAT gateways](https://docs.aws.amazon.com/vpc/latest/userguide/nat-gateways-regional.html)
- 책임 나누기: [Shared Responsibility Model](https://aws.amazon.com/compliance/shared-responsibility-model/)
- 실행한 것: `scripts/16-aws`, `models/aws_zones`. **증거의 수준**: 자원은 가짜 AWS에 만들었어요. 영역이 꺼지는 일은 셈으로만 봤고 진짜로 겪지 않았어요. 확인한 날 2026-12-25.

---

## 17장. 인터넷에서 들어오고 나가는 경로는 어떻게 다를까? ^if-17

**먼저 알면 좋은 것**: [[IF-2부_요청이_사용자에게_돌아오는_길#^if-04|04장]]의 경로표와 주소 변환, [[IF-5부_AWS_네트워크와_클라우드_자원#^if-16|16장]]의 서브넷 배치 · 이전 [[IF-5부_AWS_네트워크와_클라우드_자원#^if-16|16장]] · 다음 [[IF-5부_AWS_네트워크와_클라우드_자원#^if-18|18장]]

### 먼저 답부터

**들어오는 길에는 공인 주소, 인터넷 게이트웨이로 가는 경로, 열린 문이 모두 필요해요. 나가는 길은 NAT 하나면 돼요. NAT는 내가 먼저 건 연결의 답만 들여보내고, 밖에서 먼저 건 연결은 받지 않아요.**

![[if-17-1_들어오는_길과_나가는_길.svg]]

- 공개 서브넷은 이름이 아니라 **경로표의 한 줄**이 정해요.
- 보안 그룹은 내가 건 연결을 기억해요. NACL은 기억하지 못해요.
- S3로 가는 길을 따로 내면 NAT 요금이 안 들어요.

### 먼저 예상해 보세요

> 서브넷 이름을 `public-a`라고 짓고 서버에 공인 주소도 붙였어요. 보안 그룹도 443을 열었어요. 그런데 인터넷에서 접속이 안 돼요. 무엇을 빠뜨렸을까요?

### 공개와 사설을 가르는 것은 경로표예요

서브넷마다 **경로표**가 하나 붙어요. "이 주소로 가려면 저기로"를 적은 표예요. VPC 안의 주소는 `local`이라는 줄이 처음부터 있어서 서로 다 통해요. 바깥으로 가는 `0.0.0.0/0` 줄이 어디를 가리키느냐가 서브넷의 성격을 정해요.

```hcl src=infra/aws/network.tf#routes lines=8-25
resource "aws_route_table" "public" {
  vpc_id = aws_vpc.main.id
  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.main.id # 공개로 만드는 한 줄
  }
  tags = { Name = "public" }
}

resource "aws_route_table" "private" {
  for_each = local.zones
  vpc_id   = aws_vpc.main.id
  route {
    cidr_block     = "0.0.0.0/0"
    nat_gateway_id = aws_nat_gateway.main[each.key].id # 같은 영역의 NAT로
  }
  tags = { Name = "private-${each.key}" }
}
```

| `0.0.0.0/0`이 가리키는 곳 | 부르는 이름 | 밖에서 들어오기 | 밖으로 나가기 |
|---|---|---|---|
| 인터넷 게이트웨이(IGW) | 공개 서브넷 | 공인 주소가 있으면 돼요 | 공인 주소가 있으면 돼요 |
| NAT 게이트웨이 | 사설 서브넷 | 안 돼요 | 돼요 |
| 줄이 없음 | 격리된 서브넷 | 안 돼요 | 안 돼요 |

예상 문제의 답은 **경로표**예요. 이름을 `public`이라고 지어도 IGW로 가는 줄이 없으면 공개가 아니에요.

만든 네트워크의 상태를 읽어 "여기서 저기까지 가나"를 판정하는 작은 프로그램을 만들었어요. AWS의 Reachability Analyzer가 하는 일을 흉내 낸 거예요.

```text out=models/aws_reach lines=1-9
[만든 그대로]
어디서 어디로     되나  까닭
인터넷 → ALB:443  됨    IGW, 보안 그룹 통과
인터넷 → 앱:8080  막힘  공인 주소가 없어요. NAT는 들어오는 문이 아니에요
ALB → 앱:8080     됨    경로표의 local, 보안 그룹 통과
앱 → DB:5432      됨    경로표의 local, 보안 그룹 통과
ALB → DB:5432     막힘  보안 그룹 db가 alb 무리를 모르거나 5432번이 없어요
앱 → 인터넷       됨    NAT a, 그다음 IGW
DB → 인터넷       막힘  경로표에 바깥으로 가는 줄이 없어요
```

### NAT는 답만 들여보내요

리눅스에 같은 모양의 네트워크를 만들었어요. 사설 주소의 앱, NAT, 바깥 서버가 있어요.

```bash src=inside/17-paths.sh#nat
# 사설 경로표: 모르는 주소는 NAT로
n vpc ip route add default via 10.20.1.10
# NAT: 보낸 사람을 내 공인 주소로 바꿔 적기
n nat iptables -t nat -A POSTROUTING -o nat-out -j MASQUERADE
```

```text out=scripts/17-paths lines=1-6
[NAT]
한 일                              결과  상대가 본 손님
앱 → 인터넷. 경로표에 줄이 없음    막힘  Network is unreachable
앱 → 인터넷. NAT로 가는 줄을 더함  됨    손님은 198.51.100.7
인터넷 → NAT의 공인 주소:8080      막힘  Connection refused
인터넷 → 앱의 사설 주소:8080       막힘  Network is unreachable
```

- 바깥 서버가 본 손님은 앱의 사설 주소가 아니라 **NAT의 주소**예요. 결제사에 "이 주소만 허용해 주세요"라고 알려 줄 주소가 이것이에요.
- 밖에서 NAT의 주소로 먼저 걸면 받는 이가 없어요. NAT는 자기가 바꿔 적은 연결의 답만 돌려줘요.

![[if-17-2_나가는_것은_되고_먼저_들어오는_것은_안_돼요.svg]]

### 보안 그룹은 기억하고 NACL은 기억하지 못해요

문이 두 겹이에요. **보안 그룹**은 서버에 붙고, **NACL**은 서브넷의 입구에 붙어요.

| | 보안 그룹 | NACL |
|---|---|---|
| 붙는 곳 | 서버의 네트워크 카드 | 서브넷 |
| 적는 것 | 허용만 | 허용과 거부 |
| 답장 | 기억해서 저절로 통과 | **따로 열어야** 통과 |
| 읽는 순서 | 모두 읽고 하나라도 맞으면 통과 | 번호가 작은 줄부터, 맞으면 끝 |

앱 쪽의 보안 그룹은 이렇게 적었어요. 주소 대신 **무리**를 적으니 ALB의 주소가 바뀌어도 고칠 것이 없어요.

```hcl src=infra/aws/security.tf#rules lines=1-7
resource "aws_vpc_security_group_ingress_rule" "app_from_alb" {
  security_group_id            = aws_security_group.app.id
  referenced_security_group_id = aws_security_group.alb.id # 주소가 아니라 무리로
  ip_protocol                  = "tcp"
  from_port                    = 8080
  to_port                      = 8080
}
```

### S3로 가는 길은 따로 내요

경로표에서는 **더 좁게 적은 줄이 이겨요.** S3의 주소 범위를 VPC 엔드포인트로 보내면 그 요청만 NAT를 안 거쳐요.

```text out=scripts/17-paths lines=17-20
[S3로 가는 두 길]
경로표                         결과  S3가 본 손님
0.0.0.0/0 → NAT뿐              됨    손님은 198.51.100.7
S3의 범위 → 엔드포인트를 더함  됨    손님은 10.20.16.10
```

S3가 본 손님이 NAT의 주소에서 앱의 사설 주소로 바뀌었어요. 인터넷으로 안 나갔다는 뜻이에요. S3와 DynamoDB의 **게이트웨이 엔드포인트**는 요금이 없어요. NAT는 켜 둔 시간과 지나간 양에 요금이 붙어요. 사진 500GB를 읽는 서비스로 셈하면 이래요.

```text out=models/aws_cost lines=1-11
[한 달 요금, 달러. 사진 500GB를 S3에서 읽고 500GB가 인터넷으로 나갈 때]
항목                      이 책의 설계  S3도 NAT로  NAT 하나, S3도 NAT로  영역 하나, 대기 DB 없음
앱 서버 (t3.medium)       151.84        151.84      151.84                75.92
DB (db.m7g.large, 100GB)  368.42        368.42      368.42                184.21
NAT 켜 둔 값              86.14         86.14       43.07                 43.07
NAT를 지나간 값           0.00          29.50       29.50                 0.00
영역을 건넌 값            0.00          0.00        5.00                  0.00
ALB                       22.27         22.27       22.27                 22.27
공인 주소                 14.60         14.60       10.95                 10.95
인터넷으로 나간 값        50.40         50.40       50.40                 50.40
모두                      693.67        723.17      681.45                386.82
```

![[if-17-3_한_달_요금은_어디서_나오나.svg]]

NAT는 DB와 앱 서버 다음으로 큰 항목이에요. **아무 요청이 없어도** 켜 둔 값이 나가요. 로그를 많이 보내거나 이미지를 자주 받으면 지나간 값이 더 커져요.

### 일부러 깨 봐요: NACL을 조였더니 답이 안 와요

보안을 높이려고 NACL에 "들어오는 8080, 나가는 443만" 허용했어요. 보안 그룹에서는 이렇게 적어도 잘 됐어요.

```bash src=inside/17-paths.sh#nacl
n vpc iptables -A FORWARD -o vpc-app -p tcp --dport 8080 -j ACCEPT   # 들어오는 것
n vpc iptables -A FORWARD -i vpc-app -p tcp --dport 443 -j ACCEPT    # 나가는 것
n vpc iptables -A FORWARD -j DROP                                    # 나머지는 버림
```

```text out=scripts/17-paths lines=8-15
[보안 그룹과 NACL]
규칙                                             앱 → 인터넷  ALB → 앱
보안 그룹처럼: 들어오는 8080만 허용              됨           됨
NACL처럼: 들어오는 8080, 나가는 443만 허용       막힘         막힘
    버린 것: 7개. 그중 하나를 잡아 보면
    10.20.16.10.44434 > 198.51.100.99.443: [S] 가는 것
    198.51.100.99.443 > 10.20.16.10.44434: [S.] 답: 앱의 임시 포트로 옴. 여기서 버려요
NACL에 임시 포트 1024~65535를 두 방향 모두 더함  됨           됨
```

앱이 보낸 첫 편지(`[S]`)는 나갔고 상대는 **답을 보냈어요**(`[S.]`). 그런데 답은 443이 아니라 앱이 잠깐 빌린 **임시 포트**로 와요. NACL은 그것이 내가 건 연결의 답인지 몰라요. 문 앞에서 버려요.

앱에는 "시간 초과"로만 보여요. 거절이 아니에요. ALB와 앱 사이에서 이렇게 되면 이용자는 504를 받아요. AWS의 문제 해결 문서도 504의 까닭으로 이것을 적어 뒀어요.

**고친 뒤**: 임시 포트 `1024-65535`를 두 방향 모두 열었더니 됐어요. 대부분의 팀은 NACL을 기본값(모두 허용)으로 두고 **보안 그룹으로** 조여요.

**그래도 남는 위험**: NACL을 그대로 두면 서브넷 전체를 한 번에 막을 방법을 잊어요. 특정 주소가 공격할 때 NACL의 거부 한 줄이 빨라요. 보안 그룹에는 거부가 없어요.

### 무엇을 고를까요

| 밖으로 나가는 방법 | 좋은 점 | 대가 | 이럴 때 |
|---|---|---|---|
| **영역마다 NAT** | 영역 하나를 잃어도 나가요 | 영역 수만큼 켜 둔 값 | 운영 |
| NAT 하나 | 싸요 | 그 영역이 꺼지면 모두 못 나가요. 영역을 건너는 값 | 개발 환경 |
| **게이트웨이 엔드포인트** | 무료, S3와 DynamoDB | 그 둘만 | 언제나 함께 |
| 인터페이스 엔드포인트 | 다른 AWS 서비스도 안에서 | 시간과 양에 요금 | 밖으로 못 나가게 할 때, 양이 많을 때 |
| 서버마다 공인 주소 | NAT가 필요 없어요 | 서버마다 주소 요금, 문을 하나씩 지켜야 해요 | 되도록 안 써요 |

> [!example] 실무에서 만나면
> "앱이 밖을 못 불러요"는 앱에서 가까운 것부터 봐요.
> ```bash
> curl -sv --max-time 5 https://checkip.amazonaws.com  # 나가는 주소는?
> aws ec2 describe-route-tables --filters Name=association.subnet-id,Values=서브넷ID \
>   --query 'RouteTables[].Routes[].[DestinationCidrBlock,
>      NatGatewayId,GatewayId,State]'
> aws ec2 describe-nat-gateways --nat-gateway-ids NAT_ID --query 'NatGateways[].State'
> ```
> `State`가 `blackhole`이면 지워진 NAT를 가리키는 줄이에요. 350초 넘게 조용한 연결은 NAT가 끊어요. "한참 뒤 첫 요청만 실패"라면 이것을 의심해요. AWS 명령은 진짜 계정에서 돌려 보지 못했어요.

### 일곱 질문으로 정리하면

| 질문 | VPC의 길과 문 |
|---|---|
| **왜 필요한가** | DB와 앱을 인터넷에 그대로 내놓지 않으려고 |
| **푸는 문제** | 부를 수 있는 사람을 좁히면서, 필요한 곳은 부르기 |
| **안에서 하는 일** | 경로표가 다음 곳을 정하고, NAT가 주소를 바꿔 적고, 문이 거르고 버려요 |
| **없으면 생기는 일** | DB의 5432를 온 세상이 두드려요 |
| **쓸 때와 안 쓸 때** | 서버가 하나라도 있으면 써요. 서버가 없는 S3와 Lambda만 쓰면 안 만들어도 돼요 |
| **대안과 대가** | 공개 서브넷에 모두 두기. NAT 요금이 없지만 문 하나를 실수하면 그대로 열려요 |
| **고장 나면** | 경로표, 공인 주소, 보안 그룹, NACL의 순서로 봐요. 시간 초과면 버려진 것이에요 |

### 스스로 확인하기

**핵심 세 문장**

1. 공개 서브넷은 IGW로 가는 줄이 만들고, NAT는 나가는 길만 줘요.
2. 보안 그룹은 답장을 기억해서 들이고 NACL은 따로 열어야 해요.
3. 경로표에서는 더 좁은 줄이 이겨요.

**직접 풀어 보기**: 사설 서브넷의 앱이 결제사를 못 불러요. 경로표에는 `0.0.0.0/0 → nat-1`이 있고 NAT의 상태도 정상이에요. NAT가 놓인 서브넷의 경로표에는 `local` 한 줄뿐이에요. 까닭은 무엇일까요? 이어서 [[IF_연습문제#^ex-17|연습문제 17]]. 해설은 [[IF_연습문제_해설#^sol-17|해설 17]].

**면접 질문**: "사설 서브넷의 서버가 외부 API를 호출하는 과정을 설명해 주십시오." [[IF_면접_질문#^iv-17|면접 질문 17]]

- 꼬리 질문: 보안 그룹과 네트워크 ACL은 어떻게 다릅니까?

**다음 장으로**: 이용자는 `api.pebble.example`이라는 이름만 알아요. 이 이름이 영역 두 곳의 앱 여섯 개에 어떻게 이어질까요? 그 가운데 하나를 끄면 누가 먼저 알아챌까요?

### 출처

- 경로표: [Configure route tables](https://docs.aws.amazon.com/vpc/latest/userguide/VPC_Route_Tables.html), 보안 그룹과 NACL 견주기: [Infrastructure security in Amazon VPC](https://docs.aws.amazon.com/vpc/latest/userguide/infrastructure-security.html)
- NAT의 350초와 문제 해결: [Troubleshoot NAT gateways](https://docs.aws.amazon.com/vpc/latest/userguide/nat-gateway-troubleshooting.html), 게이트웨이 엔드포인트: [Gateway endpoints](https://docs.aws.amazon.com/vpc/latest/privatelink/gateway-endpoints.html)
- 임시 포트와 504: [Troubleshoot your Application Load Balancers](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/load-balancer-troubleshooting.html)
- 요금: AWS Price List Bulk API의 서울 리전, 2026-12에 나온 표. 할인과 무료 사용량과 세금은 뺐고 앱과 DB가 영역을 건너는 값도 뺐어요
- 실행한 것: `scripts/17-paths`, `models/aws_reach`, `models/aws_cost`. **증거의 수준**: 길과 문의 동작은 리눅스의 iptables로 흉내 냈어요. AWS가 안에서 같은 프로그램을 쓰는 것은 아니에요. 확인한 날 2026-12-25.

---

## 18장. 외부 주소가 어떻게 애플리케이션에 연결될까? ^if-18

**먼저 알면 좋은 것**: [[IF-2부_요청이_사용자에게_돌아오는_길#^if-05|05장]]의 이름과 인증서, [[IF-2부_요청이_사용자에게_돌아오는_길#^if-06|06장]]의 앞문, [[IF-5부_AWS_네트워크와_클라우드_자원#^if-17|17장]]의 들어오는 길 · 이전 [[IF-5부_AWS_네트워크와_클라우드_자원#^if-17|17장]] · 다음 [[IF-5부_AWS_네트워크와_클라우드_자원#^if-19|19장]]

### 먼저 답부터

**이름은 로드 밸런서를 가리키고, 로드 밸런서는 대상 그룹의 명단에서 건강한 앱을 골라 보내요. 명단은 몇 초마다 물어보고 고치니, 앱이 사라진 순간과 명단에서 빠지는 순간 사이의 요청은 실패해요. 끄기 전에 명단에서 먼저 빼면 0이 돼요.**

![[if-18-1_이름에서_앱까지.svg]]

- 이름, 인증서, 규칙, 명단, 앱을 **차례로** 지나요. 하나씩 따로 틀릴 수 있어요.
- 갑자기 사라지면 알아챌 때까지 요청의 **절반쯤**을 놓쳐요.
- ALB가 암호를 풀면 앱은 이용자가 https로 왔는지 **직접은 몰라요.**

### 먼저 예상해 보세요

> 앱 둘 가운데 하나를 `docker stop`으로 얌전히 껐어요. 앱은 하던 요청을 다 끝내고 나갔어요. 로드 밸런서는 2초마다 상태를 물어요. 이용자의 요청은 몇 개나 실패할까요?

### 이름에서 앱까지 다섯 곳을 지나요

| 지나는 곳 | 하는 일 | 틀리면 보이는 것 |
|---|---|---|
| **Route 53** | 이름을 ALB의 주소로. ALB의 IP는 바뀌니 별칭(alias) 기록을 써요 | 이름을 못 찾음 |
| **리스너** | 포트를 열고 인증서로 암호를 풀어요 | 인증서 경고, 연결 거절 |
| **규칙** | `/api`는 여기, 나머지는 저기 | ALB가 만든 404 |
| **대상 그룹** | 앱의 명단과 상태 검사 | 명단이 비면 503 |
| **앱** | 답을 해요 | 502, 504 |

코드로 적으면 이래요. 앱의 준비 검사 주소를 10초마다 물어요.

```hcl src=infra/aws/entry.tf#target lines=1-16
resource "aws_lb_target_group" "api" {
  name                 = "pebble-api"
  vpc_id               = aws_vpc.main.id
  port                 = 8080
  protocol             = "HTTP"
  target_type          = "ip"
  deregistration_delay = 30 # 기본값은 300초
  health_check {
    path                = "/readyz"
    interval            = 10
    timeout             = 3
    healthy_threshold   = 2
    unhealthy_threshold = 2
    matcher             = "200"
  }
}
```

대상의 상태는 `initial`(처음 확인 중), `healthy`, `unhealthy`, `draining`(빼는 중)을 오가요. 대상이 **EC2의 앱**이면 서버와 포트를 명단에 넣고, **EKS의 Pod**면 Pod의 IP를 넣어요. EKS에서는 사람이 넣지 않고 컨트롤러가 넣고 빼요([[IF-8부_트래픽_설정_데이터와_상태_검사#^if-29|29장]]).

### 사라진 앱을 알아채는 데 시간이 걸려요

HAProxy를 ALB처럼 세우고 앱 둘을 명단에 넣었어요. 2초마다 묻고, 두 번 틀리면 빼요. 1초에 20번씩 부르는 동안 하나를 네 가지 방법으로 껐어요.

```haproxy src=infra/haproxy/lb.conf#group
frontend web
  bind :8080
  default_backend api
backend api
  option httpchk GET /readyz
  default-server check inter 2s fall 2 rise 2     # 2초마다 묻고, 두 번 틀리면 빼요
  server a a:8080
  server b b:8080
```

```bash src=18-target.sh#ways
# 서버가 갑자기 꺼짐
killed()  { docker kill $1-a > /dev/null; }
# 앱만 얌전히 끔. 문지기에게는 안 알림
stopped() { docker stop -t 10 $1-a > /dev/null; }
# 명단에서 먼저 빼고 끔
drained() { lb set server api/a state drain > /dev/null; sleep 1; stopped $1; }
# 앱의 준비 검사를 내리고, 문지기가 알아챌 시간을 준 뒤 끔
unready() { docker exec $1-a curl -s -X POST "localhost:8080/ready?up=false"
            sleep 5; stopped $1; } > /dev/null
```

```text out=scripts/18-target lines=1-5
끄는 방법                     놓친 요청  마지막 실패까지  이용자가 받은 코드
갑자기 꺼짐                   82 / 280   7.9초            502 3번, 503 79번
앱만 얌전히 끔                43 / 280   4.3초            503 43번
목록에서 뺀 뒤 끔             0 / 280    -                -
준비 검사를 내리고 5초 뒤 끔  0 / 280    -                -
```

![[if-18-2_빼고_끄면_0이에요.svg]]

- **얌전히 꺼도** 놓쳐요. 앱은 문을 닫았는데 명단은 아직 몰라요. 예상 문제의 답이에요.
- 2초 × 2번이면 4초일 것 같은데 갑자기 꺼졌을 때는 더 걸렸어요. 사라진 주소는 거절도 안 해요. 검사 한 번이 **시간 제한까지** 기다려요.
- 먼저 뺀 두 방법은 0번이에요.
- 세 번 돌리니 갑자기 꺼짐은 68번에서 82번, 얌전히 끔은 42번에서 64번이었어요. 검사가 도는 순간에 따라 달라요. **0번은 세 번 모두 0번**이었어요.

1초에 100번 오고 둘 가운데 하나가 꺼졌다면 검사 설정마다 이만큼 놓쳐요.

```text out=scripts/18-target lines=7-10
상태 검사 설정                        알아채는 시간  놓치는 요청
30초마다, 2번 틀리면 (기본값)         60초           3000번
10초마다, 2번 틀리면 (이 책의 설정)   20초           1000번
5초마다, 2번 틀리면 (가장 짧은 간격)  10초           500번
```

ALB의 기본값이면 60초예요. 간격을 줄이면 빨리 알아채요. 대신 앱이 잠깐 느릴 때도 빠져요.

**정확히 말하면** ALB와 이 실험은 두 가지가 달라요. 앱에 못 붙을 때 HAProxy는 503을, ALB는 502를 줘요. 그리고 **모두** 건강하지 않을 때 HAProxy는 503을 주지만 ALB는 **모두에게 그냥 보내요.** 검사 주소를 잘못 적으면 모든 앱이 `unhealthy`인데 서비스는 되는 이상한 화면을 봐요.

### 빼는 시간을 앱의 가장 긴 요청에 맞춰요

명단에서 빼면 새 요청은 안 가고, 하던 요청은 끝날 때까지 기다려요. 이 시간이 **등록 해제 지연**이에요. 기본값은 300초예요. 배포할 때마다 앱 하나에 5분씩 걸리는 까닭이 대개 이것이에요. 가장 긴 요청보다 조금 길게 잡아요. 이 책은 30초예요.

```mermaid
sequenceDiagram
    participant L as 로드 밸런서
    participant A as 앱
    L->>A: 요청 1 (하는 중)
    Note over L: 명단에서 뺌 (draining)
    A-->>L: 요청 1의 답
    Note over L,A: 새 요청은 다른 앱으로
    Note over A: 이제 꺼도 돼요
```

### 어디서 암호를 푸나에 따라 보이는 것이 달라요

ALB는 HTTP를 읽어서 주소로 나눌 수 있어요. 대신 연결을 끊고 **새로 이어요.** NLB는 TCP를 그대로 넘겨요. 내용은 못 보지만 암호를 앱까지 가져갈 수 있어요.

```text out=scripts/18-tls lines=1-4
앞에서       앱이                       이용자가 본 것
암호를 풂    앞이 알려 준 것을 안 믿음  Maximum (5) redirects followed
암호를 풂    앞이 알려 준 것을 믿음     https, 이어 온 곳 172.21.0.5, 적힌 손님 172.21.0.1
그대로 넘김  스스로 암호를 풂           https, 이어 온 곳 172.21.0.5, 적힌 손님 없음
```

답이 온 두 줄 모두 앱이 본 연결의 상대는 이용자가 아니라 앞문이에요. ALB는 진짜 손님을 `X-Forwarded-For`에 적어 줘요. TCP로 넘기면 적어 줄 자리가 없어요. NLB는 원래 주소를 그대로 보여 주는 기능이 따로 있어요. 대상을 **서버로** 넣으면 켜져 있고, **IP로** 넣은 TCP면 꺼져 있어요.

### 일부러 깨 봐요: https로 끝없이 돌려보내요

앱에 "http로 오면 https로 돌려보내라"는 규칙이 있어요. 내 컴퓨터에서는 잘 됐어요. ALB 뒤에 놓았더니 위 표의 첫 결과가 나왔어요. `Maximum (5) redirects followed`.

```python src=18-tls.sh#app
def do_GET(self):
    proto = 'https' if TLS else 'http'                 # 내가 받은 연결은 무엇이었나
    if TRUST:                                          # 앞에서 알려 준 것을 믿나
        proto = self.headers.get('X-Forwarded-Proto', proto)
    if proto != 'https':                               # http면 https로 돌려보내요
        self.send_response(301)
        self.send_header('Location', f'https://{self.headers["Host"]}{self.path}')
        self.send_header('Content-Length', '0'); self.end_headers(); return
```

이용자는 https로 왔어요. ALB가 암호를 풀고 앱에게는 http로 줘요. 앱은 "http네" 하고 돌려보내요. 이용자는 다시 https로 와요. 영원히 돌아요.

**고친 뒤**: ALB가 붙여 주는 `X-Forwarded-Proto`를 앱이 믿게 해요. 스프링 부트는 이 한 줄이에요.

```properties
server.forward-headers-strategy=native
```

**그래도 남는 위험**: 이 머리글은 **누구나 적어 보낼 수 있어요.** 앱에 바로 닿는 길이 있으면 이용자가 자기 주소를 속여요([[IF-2부_요청이_사용자에게_돌아오는_길#^if-06|06장]]). 앱의 보안 그룹이 ALB에서 오는 것만 받아야 믿을 수 있어요.

### 무엇을 고를까요

| | ALB | NLB | CloudFront |
|---|---|---|---|
| 보는 것 | HTTP의 주소와 머리글 | TCP와 UDP의 포트 | HTTP, 이용자와 가까운 곳에서 |
| 잘하는 것 | 주소로 나누기, 인증서, 돌려보내기 | 아주 많은 연결, 고정 IP, HTTP가 아닌 것 | 그림과 파일을 가까이 두기, 공격 막기 |
| 못하는 것 | HTTP가 아닌 것 | 주소로 나누기 | 앱을 대신 돌리기 |
| 이럴 때 | **보통의 웹 API** | 게임, 메시지, 상대가 IP를 고정해 달라고 할 때 | 앞에 하나 더 |

EC2 한 대에 공인 주소를 붙이고 이름을 이으면 ALB 없이도 돼요. 배우기에는 좋아요. 하지만 그 서버를 바꿀 때 **이름과 인증서와 이용자**가 모두 흔들려요. ALB는 바뀌지 않는 앞자리를 줘요.

> [!example] 실무에서 만나면
> "ALB 뒤에서 502나 503이 나요"는 명단부터 봐요.
> ```bash
> aws elbv2 describe-target-health --target-group-arn TG_ARN --output table \
>   --query 'TargetHealthDescriptions[].[Target.Id,
>      TargetHealth.State,TargetHealth.Reason]'
> dig +short api.pebble.example  # 이름이 ALB를 가리키나
> curl -sv https://api.pebble.example/readyz 2>&1 | grep -E 'subject|expire|< HTTP'
> ```
> `Reason`이 `Target.Timeout`이면 보안 그룹을, `Target.ResponseCodeMismatch`면 검사 주소를 봐요. ALB의 접근 기록에서 `elb_status_code`와 `target_status_code`가 다르면 **ALB가 만든 오류**예요. AWS 명령은 진짜 계정에서 돌려 보지 못했어요.

### 일곱 질문으로 정리하면

| 질문 | 로드 밸런서와 대상 그룹 |
|---|---|
| **왜 필요한가** | 앱은 늘 바뀌는데 이용자의 주소는 그대로여야 하니까 |
| **푸는 문제** | 여럿에게 나누기, 고장 난 것 빼기, 인증서를 한곳에서 관리하기 |
| **안에서 하는 일** | 건강한 대상의 명단을 유지하고 요청마다 하나를 골라요 |
| **없으면 생기는 일** | 서버를 바꿀 때마다 이름을 고치고 그동안 멈춰요 |
| **쓸 때와 안 쓸 때** | 앱이 둘 이상이면 써요. 안에서만 부르는 것은 쿠버네티스의 Service로도 돼요 |
| **대안과 대가** | 직접 Nginx를 세우기. 싸고 자유롭지만 그것도 둘 이상 돌리고 고쳐야 해요 |
| **고장 나면** | 이름, 인증서, 명단, 앱의 순서로 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. 이름, 리스너, 규칙, 명단, 앱을 차례로 지나고 하나씩 따로 틀려요.
2. 알아채는 시간은 검사 간격과 횟수에 기다린 시간을 더한 것이에요.
3. 명단에서 먼저 빼고, 하던 요청을 기다리고, 그다음에 꺼요.

**직접 풀어 보기**: 새 대상 그룹의 모든 앱이 `unhealthy`인데 이용자는 잘 쓰고 있어요. 동료가 "검사가 틀렸으니 무시하자"고 해요. 왜 서비스가 될까요? 무시하면 무엇이 위험할까요? 이어서 [[IF_연습문제#^ex-18|연습문제 18]]. 해설은 [[IF_연습문제_해설#^sol-18|해설 18]].

**면접 질문**: "배포할 때마다 502가 조금씩 발생합니다. 어떻게 없애시겠습니까?" [[IF_면접_질문#^iv-18|면접 질문 18]]

- 꼬리 질문: ALB와 NLB는 어떻게 고르십니까?

**다음 장으로**: 앱은 명단에서 빼고 새로 켜면 돼요. DB는 그렇게 못 해요. 서버가 사라질 때 데이터는 어디에 남을까요?

### 출처

- 상태 검사의 값과 대상의 상태: [Health checks for ALB target groups](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/target-group-health-checks.html), 등록 해제 지연: [Edit target group attributes](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/edit-target-group-attributes.html)
- 502와 503과 504의 까닭: [Troubleshoot your Application Load Balancers](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/load-balancer-troubleshooting.html), NLB와 손님의 주소: [Edit target group attributes for your NLB](https://docs.aws.amazon.com/elasticloadbalancing/latest/network/edit-target-group-attributes.html)
- 앞문의 머리글을 믿기: [Spring Boot, Running Behind a Front-end Proxy Server](https://docs.spring.io/spring-boot/4.1/how-to/webserver.html#howto.webserver.use-behind-a-proxy-server)
- 실행한 것: `scripts/18-target`, `scripts/18-tls`. **증거의 수준**: 문지기는 HAProxy 3.2로 대신했어요. ALB의 코드와 기본값은 문서로 확인했어요. 확인한 날 2026-12-25.

---

## 19장. EC2가 사라지면 데이터도 없어질까? ^if-19

**먼저 알면 좋은 것**: [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-01|01장]]의 남는 것과 사라지는 것 · 이전 [[IF-5부_AWS_네트워크와_클라우드_자원#^if-18|18장]] · 다음 [[IF-6부_클라우드_자원을_코드로_관리한다#^if-20|20장]]

### 먼저 답부터

**어디에 썼느냐에 달렸어요. 서버 안의 디스크는 함께 사라지고, 따로 붙인 디스크와 S3와 RDS는 남아요. 그런데 남아 있는 것과 되돌릴 수 있는 것은 달라요. 복제본은 고장을 막아 주지만 실수로 지운 것은 함께 지워요.**

![[if-19-1_사라지는_것과_되돌리는_것.svg]]

- **수명**: 서버와 함께 사라지나, 따로 사나.
- **장애 전환**: 한쪽이 죽으면 다른 쪽이 이어받나.
- **복구**: 지우기 **전으로** 돌아갈 수 있나. 앞의 둘로는 안 돼요.

### 먼저 예상해 보세요

> DB를 다른 영역에 실시간으로 복제해 뒀어요. 누가 실수로 대여 기록 100줄을 지웠어요. 1초 뒤 복제본에는 몇 줄이 남아 있을까요?

### 저장소마다 사는 곳과 수명이 달라요

**EC2**는 빌린 가상 컴퓨터예요. 여기에 붙는 저장소는 크게 다섯이에요.

| 저장소 | 어디에 있나 | 서버를 멈추면 | 서버를 지우면 | 영역이 꺼지면 | 여기에 둘 것 |
|---|---|---|---|---|---|
| **인스턴스 스토어** | 그 서버가 도는 기계 안 | **사라져요** | 사라져요 | 사라져요 | 캐시, 임시 계산 |
| **EBS** | 같은 영역의 네트워크 디스크 | 남아요 | 설정에 따라 | 못 써요 | 서버 한 대가 쓰는 자료 |
| **EFS** | 리전. 여러 서버가 함께 | 남아요 | 남아요 | 남아요 | 여럿이 함께 쓰는 파일 |
| **S3** | 리전. HTTP로 넣고 꺼내요 | 남아요 | 남아요 | 남아요 | 사진, 백업, 로그 |
| **RDS** | AWS가 관리하는 DB | 해당 없음 | 남아요 | 대기를 두면 이어져요 | 대여, 포인트 |

EFS에는 영역 하나에만 두는 싼 종류도 있어요. 그것은 영역이 꺼지면 못 써요.

**정확히 말하면** EBS가 서버를 지울 때 함께 지워지는지는 `DeleteOnTermination`이 정해요. 켤 때 함께 만든 **루트 디스크는 지워지는 것**이 기본이에요. 더 붙인 데이터 디스크는 콘솔로 만들면 남고 CLI로 만들면 지워져요. **만든 방법에 따라 달라요.** 그러니 외우지 말고 적어요.

### 복제본은 실수까지 복제해요

진짜 PostgreSQL 둘을 원본과 대기로 이었어요. 예상 문제의 답부터 봐요.

```bash src=19-replica.sh#standby
docker run -d --name $n-s --network $n --user postgres \
           --entrypoint sh postgres:17 -c '
  chmod 700 $PGDATA
  pg_basebackup -h p -U postgres -D $PGDATA -R -d "application_name=standby" &&
  exec postgres' > /dev/null
```

```text out=scripts/19-replica lines=1-3
한 일                                    비동기 복제  동기 복제
대기 DB의 줄 수                          1000         1000
원본에서 100줄을 실수로 지운 뒤 대기 DB  900          900
```

대기 DB에도 900줄이에요. 복제본은 원본이 한 일을 **그대로** 따라 해요. 지우는 일도요.

![[if-19-2_복제는_지우는_것까지_따라_해요.svg]]

이럴 때 필요한 것은 **시점 복구**예요. 백업과 변경 기록으로 "14시 02분의 DB"를 **새로** 만들어요. RDS는 보관 기간을 정하면 자동으로 해 줘요. 0으로 두면 꺼져요. 진짜로 되돌리는 일은 [[IF-14부_보안과_데이터_복구#^if-55|55장]]에서 해요.

```hcl src=infra/aws/data.tf#db lines=9-19
  db_name                     = "pebble"
  username                    = "pebble"
  manage_master_user_password = true # 비밀번호를 코드에 안 적어요
  multi_az                    = true # 다른 영역에 대기 하나
  backup_retention_period     = 7    # 0이면 되돌릴 지점이 없어요
  deletion_protection         = true
  skip_final_snapshot         = false
  final_snapshot_identifier   = "pebble-final"
  db_subnet_group_name        = aws_db_subnet_group.main.name
  vpc_security_group_ids      = [aws_security_group.db.id]
}
```

### 넘어갈 때 잃는 것은 복제 방식이 정해요

원본과 대기 사이의 선을 끊고, 그동안 20건을 저장하게 한 다음, 원본을 죽이고 대기를 올렸어요.

```bash src=19-replica.sh#cut
docker network disconnect $n $n-s                 # 둘 사이가 끊겨요
ok=0; for i in $(seq 2001 2020); do               # 이용자는 계속 저장해요
  docker exec $n-p timeout 1 psql -U postgres -qc "insert into rides values ($i)" \
    > /dev/null 2>&1 && ok=$((ok + 1)); done
docker kill $n-p > /dev/null                      # 원본이 죽어요
q s 'select pg_promote()' > /dev/null             # 대기를 원본으로 올려요
```

```text out=scripts/19-replica
한 일                                    비동기 복제  동기 복제
대기 DB의 줄 수                          1000         1000
원본에서 100줄을 실수로 지운 뒤 대기 DB  900          900
끊긴 사이 "저장됐다"고 답한 수           20 / 20      0 / 20
그 가운데 새 원본에 있는 수              0            0
```

- **비동기**: 이용자 스무 명에게 "저장됐다"고 답했는데 새 원본에는 **하나도 없어요.**
- **동기**: 대기가 못 받으니 저장이 끝나지 않아요. 답을 안 했으니 거짓말도 안 했어요. 대신 그동안 **멈췄어요.**

RDS의 Multi-AZ는 동기 방식이에요. 읽기 복제본은 비동기예요. 이름이 비슷해서 자주 헷갈려요.

| | Multi-AZ 대기 | 읽기 복제본 |
|---|---|---|
| 하는 일 | 원본이 죽으면 이어받아요 | 읽기를 나눠 맡아요 |
| 평소에 읽을 수 있나 | 아니요 (대기가 하나인 방식) | 네. 조금 옛 값일 수 있어요 |
| 넘어갈 때 | 저절로. 보통 60~120초 | 사람이 올려요 |

넘어가면 DB의 **이름은 그대로**이고 이름이 가리키는 주소가 바뀌어요. 이미 이어져 있던 연결은 끊겨요. 앱은 다시 이어야 하고, 자바가 옛 주소를 오래 기억하면 안 돼요([[IF-2부_요청이_사용자에게_돌아오는_길#^if-05|05장]]).

```mermaid
flowchart LR
    A["앱"] -->|"pebble.….rds<br>이름은 그대로"| N["DNS"]
    N -->|"전"| P["a의 원본"]
    N ==>|"60~120초 뒤"| S["c의 대기가<br>새 원본"]
    P -->|"동기 복제"| S
```

### 파일은 S3에, 옛 버전을 남겨요

S3에 버전 관리를 끈 통과 켠 통을 만들고 같은 실수를 했어요.

```bash src=19-versions.sh#ways lines=2-6
for b in $O $N; do
  echo "처음 사진" > /tmp/f;          s put-object --bucket $b $K --body /tmp/f
  echo "잘못 덮어쓴 사진" > /tmp/f;   s put-object --bucket $b $K --body /tmp/f
  s delete-object --bucket $b $K
done > /dev/null
```

```text out=scripts/19-versions
한 일                       버전 관리 끔  버전 관리 켬
덮어쓰고 지운 뒤 그냥 읽기  (NoSuchKey)   (NoSuchKey)
남아 있는 옛 버전           0개           2개
첫 버전을 골라 읽기         없음          처음 사진
```

그냥 읽으면 둘 다 없다고 해요. 켠 쪽은 **지웠다는 표시**가 맨 위에 놓였을 뿐이고, 옛 버전을 골라 읽을 수 있어요. 대신 옛 버전도 자리를 차지해요. 며칠 뒤 지우라는 규칙을 함께 둬요.

캐시(ElastiCache)와 메시지(MSK, SQS)도 AWS가 관리해 줘요. **캐시는 사라져도 다시 채울 수 있는 것만** 넣어요. 메시지는 보관 기간이 지나면 사라지니 원본이 아니에요. 진짜 값은 언제나 DB에 둬요.

### 일부러 깨 봐요: DB를 지웠더니 백업도 사라졌어요

시험용 DB를 정리하다가 `pebble`를 지웠어요. "자동 백업이 7일치 있으니 괜찮다"고 생각했어요. API로 지울 때 RDS의 자동 백업은 **함께 지우는 것**이 기본이에요. 남기겠다고 골라야 남고, 그것도 보관 기간이 지나면 사라져요.

**고친 뒤**: 세 가지를 함께 둬요. 지우기를 막는 `deletion_protection`, 지울 때 마지막 사진을 남기는 `final_snapshot_identifier`, 그리고 **다른 계정이나 다른 리전에 복사한 백업**이에요. 셋째가 있어야 계정이 털려도 남아요.

**그래도 남는 위험**: 되돌려 본 적 없는 백업은 백업이라고 부를 수 없어요. 복구에 몇 분이 걸리는지, 되돌린 DB로 앱이 켜지는지를 정해 두고 연습해요.

### 무엇을 고를까요

| DB를 두는 방법 | AWS가 맡는 것 | 내가 맡는 것 | 이럴 때 |
|---|---|---|---|
| EC2에 직접 설치 | 기계 | 설치, 패치, 복제, 백업, 장애 전환 | RDS가 못 하는 설정이 꼭 필요할 때 |
| **RDS** | 운영체제, 패치, 백업, 장애 전환 | 데이터, 권한, 쿼리, 보관 기간, 복구 연습 | 대부분 |
| 쿠버네티스 안에 | 없음 | 거의 모두 | 시험 환경, DB 운영 전담 팀이 있을 때 |

> [!example] 실무에서 만나면
> 맡은 첫 주에 이 표를 채워 보세요. 칸이 비면 그것이 첫 일감이에요.
> ```bash
> aws rds describe-db-instances --output table --query \
>   'DBInstances[].[DBInstanceIdentifier,MultiAZ,BackupRetentionPeriod,
>      DeletionProtection,LatestRestorableTime]'
> # 주인 없는 디스크. 요금은 나가요
> aws ec2 describe-volumes --filters Name=status,Values=available \
>   --query 'Volumes[].[VolumeId,Size,CreateTime]' --output table
> ```
> `LatestRestorableTime`이 **지금 되돌릴 수 있는 가장 가까운 때**예요. AWS 명령은 진짜 계정에서 돌려 보지 못했어요.

### 일곱 질문으로 정리하면

| 질문 | 저장소와 관리형 DB |
|---|---|
| **왜 필요한가** | 서버는 언제든 바뀌는데 데이터는 남아야 하니까 |
| **푸는 문제** | 기계와 데이터의 수명을 떼어 놓기 |
| **안에서 하는 일** | 네트워크 너머에 저장하고, 다른 영역에 복제하고, 변경 기록을 모아요 |
| **없으면 생기는 일** | 서버 한 대의 고장이 회사의 기록을 지워요 |
| **쓸 때와 안 쓸 때** | 잃으면 안 되는 것은 언제나. 다시 만들 수 있는 것은 서버 안에 둬도 돼요 |
| **대안과 대가** | 직접 운영하기. 싸 보이지만 새벽에 일어날 사람이 필요해요 |
| **고장 나면** | 먼저 쓰기를 멈춰요. 그다음 넘어갈지 되돌릴지를 골라요. 둘은 다른 일이에요 |

### 스스로 확인하기

**핵심 세 문장**

1. 저장소의 수명을 서버의 수명과 떼어 놓아요.
2. 복제는 기계의 고장을, 백업은 사람의 실수를 막아요.
3. 비동기 복제는 마지막 몇 건을 잃을 수 있고, 동기 복제는 멈출 수 있어요.

**직접 풀어 보기**: 사진 검사 서버가 결과를 `/data`에 쓰고 하루 한 번 S3로 옮겨요. 요금을 아끼려고 저녁마다 서버를 멈췄다 켜요. 어느 날 `/data`가 비었어요. 무엇을 확인하고 어떻게 고칠까요? 이어서 [[IF_연습문제#^ex-19|연습문제 19]]. 해설은 [[IF_연습문제_해설#^sol-19|해설 19]].

**면접 질문**: "RDS Multi-AZ를 켜 두면 백업은 필요 없습니까?" [[IF_면접_질문#^iv-19|면접 질문 19]]

- 꼬리 질문: 장애 전환 직후 애플리케이션에 오류가 계속됩니다. 무엇을 확인합니까?

**다음 장으로**: 이번 부에서 자원 41개를 만들었어요. 콘솔에서 손으로 만들었다면 똑같이 하나 더 만들 수 있을까요? 누가 언제 무엇을 바꿨는지는 어디에 남을까요?

### 출처

- 인스턴스 스토어의 수명: [Data persistence for instance store](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/instance-store-lifetime.html), 서버를 지울 때의 EBS: [Preserve data when an instance is terminated](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/preserving-volumes-on-termination.html)
- Multi-AZ와 걸리는 시간: [Multi-AZ DB instance deployments](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/Concepts.MultiAZSingleStandby.html), [Failing over a Multi-AZ DB instance](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/Concepts.MultiAZ.Failover.html), DB를 지울 때의 백업: [Deleting a DB instance](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_DeleteInstance.html), [DeleteDBInstance](https://docs.aws.amazon.com/AmazonRDS/latest/APIReference/API_DeleteDBInstance.html)
- S3의 버전: [How S3 Versioning works](https://docs.aws.amazon.com/AmazonS3/latest/userguide/versioning-workflows.html), PostgreSQL의 동기 복제: [Log-Shipping Standby Servers](https://www.postgresql.org/docs/17/warm-standby.html#SYNCHRONOUS-REPLICATION)
- 실행한 것: `scripts/19-replica`, `scripts/19-versions`. **증거의 수준**: 복제와 넘어가기는 진짜 PostgreSQL 17로 손으로 했어요. RDS의 자동 전환은 문서로만 확인했어요. S3는 가짜예요. 확인한 날 2026-12-25.

---
