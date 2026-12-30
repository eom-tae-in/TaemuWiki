---
id: "27-13"
title: "EC2와 ECS와 EKS의 네트워크"
part: "27 AWS 클라우드 네트워크"
status: 초안
verified: 2026-12-25
lab: "작은 AWS(moto 5.2.7, AWS CLI 1.46), Ubuntu 24.04의 네트워크 공간"
tags: [network]
aliases: [ECS 네트워크, awsvpc, ENI 트렁킹, awsvpcTrunking, Fargate 네트워크, EKS Pod IP, Security groups for Pods, SecurityGroupPolicy, EXTERNALSNAT]
---

# 27-13. EC2와 ECS와 EKS의 네트워크

**같은 앱을 EC2, ECS, EKS에 하나씩 올렸어요. DB에 접속한 손님의 주소는 왜 어떤 것만 다를까요?**

> **한 문장 답**: 앱이 VPC의 주소를 **직접 받으면** 그 주소가 보이고, 노드 안의 주소를 쓰면 **노드의 주소를 빌려서** 나가기 때문이에요.

![[네트워크_27-13_대표.svg]]

**기억할 세 줄**

1. ECS의 awsvpc 모드와 Fargate는 태스크마다 **네트워크 카드 하나**를 줘요.
2. EKS는 노드의 카드에 **주소를 더 붙여** Pod마다 하나씩 나눠 줘요.
3. 카드가 다르면 보안 그룹도 따로예요. **EKS의 Pod는 기본으로 노드의 보안 그룹을 함께 써요.**

## 0. 학습 정보

- **목표**
  - 세 서비스에서 앱의 주소를 누가 주는지 설명해요.
  - 상대의 기록에 남은 주소를 보고 어느 앱인지 찾아요.
  - 노드의 자리와 서브넷의 주소가 충분한지 계산해요.
- **선행 지식**: [[25-03_포트_매핑과_Docker_NAT|25-03 포트 매핑과 Docker NAT]], [[26-02_Pod_네트워크와_CNI|26-02 Pod 네트워크와 CNI]], [[26-04_CNI_구현체_비교|26-04 CNI 구현체 비교]], [[27-05_ENI와_Elastic_IP와_EC2_네트워크|27-05 ENI와 Elastic IP와 EC2 네트워크]], [[27-06_Security_Group과_Network_ACL|27-06 Security Group과 Network ACL]]
- **난이도**: 어려움
- **관련 장**: [[25-02_Docker_네트워크_드라이버|25-02 Docker 네트워크 드라이버]], [[26-09_NetworkPolicy와_Egress|26-09 NetworkPolicy와 Egress]], [[27-02_VPC와_서브넷_설계|27-02 VPC와 서브넷 설계]], [[27-11_ALB와_NLB의_Target_Group|27-11 ALB와 NLB의 Target Group]], [[27-14_RDS와_ElastiCache와_MSK의_네트워크|27-14 RDS와 ElastiCache와 MSK의 네트워크]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| ECS의 네트워크 모드 | 3 | 4 | 5 | 4 | 4 |
| EKS의 Pod IP 할당 | 4 | 4 | 5 | 5 | 5 |
| 보안 그룹의 범위 | 2 | 4 | 5 | 4 | 5 |
| 밖으로 나갈 때의 주소 | 4 | 3 | 5 | 3 | 4 |

EKS의 주소 자리와 미리 받아 두는 주소는 [[26-04_CNI_구현체_비교|26-04 CNI 구현체 비교]]에서 자세히 다뤘어요. 여기서는 **세 서비스를 나란히** 봐요.

## 1. 한 문장 정의

- **EC2는** 가상 서버예요. 앱은 서버의 주소를 그대로 써요.
- **ECS는** AWS의 컨테이너 실행 서비스예요. 함께 띄우는 컨테이너의 묶음을 **태스크**라고 해요.
- **EKS는** AWS가 관리해 주는 쿠버네티스예요. 묶음을 **Pod**라고 해요.

## 2. 쉽게 이해하기

> [!tip] 비유: 회사에 새로 온 사람의 전화번호
> **awsvpc 모드**는 사람마다 전화기와 번호를 새로 놓아 주는 거예요. **EKS**는 부서의 전화기 한 대에 번호를 여럿 등록해, 사람마다 하나씩 쓰게 해요. **bridge 모드**는 내선 번호만 주는 거예요. 밖에 걸면 상대에게는 부서의 대표 번호가 떠요.

**비유와 다른 점**: 전화기는 얼마든지 더 살 수 있지만, EC2 한 대에 꽂을 카드와 카드에 적을 주소의 수는 **인스턴스 유형마다 정해져 있어요.**

## 3. 등장 배경

컨테이너가 처음 나왔을 때는 노드 안에만 있는 주소를 쓰고 노드의 포트를 빌렸어요([[25-03_포트_매핑과_Docker_NAT|25-03 포트 매핑과 Docker NAT]]). 그러면 AWS의 도구들이 컨테이너를 못 알아봐요. 보안 그룹도, 흐름 로그도, 로드밸런서도 **노드까지만** 봐요.

그래서 컨테이너에 **VPC의 진짜 주소**를 주는 방법이 나왔어요. ECS는 카드를 통째로 주고, EKS는 카드의 주소를 나눠 줘요. 이 차이가 자리의 수, 보안 그룹, 밖으로 나갈 때의 주소를 모두 갈라요.

## 4. 핵심 개념

### 4.1 카드를 주는지, 주소를 나눠 주는지

| | 앱이 받는 것 | 앱마다 다른 보안 그룹 |
|---|---|---|
| EC2 | 서버의 카드 | 서버마다 |
| ECS bridge | 노드 안의 주소와 빌린 포트 | 안 돼요 |
| ECS awsvpc, Fargate | 태스크마다 카드 하나 | 태스크마다 |
| EKS | 노드 카드의 보조 주소 | 기본은 안 돼요 |

ECS의 문서는 **awsvpc**를 권해요. 그런데 Linux에서 모드를 적지 않으면 **bridge**예요. Fargate는 awsvpc만 돼요.

awsvpc의 태스크와 EKS의 Pod는 로드밸런서의 대상 그룹에 **ip**로 등록해요. awsvpc 태스크는 instance로는 못 해요([[27-11_ALB와_NLB의_Target_Group|27-11 ALB와 NLB의 Target Group]]).

> [!note]- 더 깊이: ECS의 host 모드
> 앱이 노드의 네트워크를 그대로 써요. 변환이 없어 빠르지만, 같은 포트를 쓰는 태스크를 한 노드에 둘 못 띄워요. 노드마다 하나씩 있는 수집기 같은 것에 써요.

### 4.2 EKS의 보안 그룹은 노드째로 감싸요

![[네트워크_27-13_보안_그룹.svg]]

DB의 보안 그룹에 "노드의 그룹을 허락"이라고 적으면, 그 노드에 뜬 **모든 Pod**가 DB에 닿아요. 실습에서 DB와 상관없는 `batch-1`도 접속됐어요.

나누는 방법은 두 가지예요.

- **Pod를 위한 보안 그룹**(Security groups for Pods): 고른 Pod에 따로 카드를 붙여 그룹을 달아요. RDS처럼 **AWS의 자원**을 지킬 때 써요. 자리가 줄어요. m5.large에서는 이런 Pod가 9개까지예요.
- **NetworkPolicy**: Pod끼리의 문을 여닫아요([[26-09_NetworkPolicy와_Egress|26-09 NetworkPolicy와 Egress]]). Pod와 Pod 사이라면 이쪽이 맞아요.

### 4.3 VPC 밖으로 나갈 때는 노드의 주소가 돼요

![[네트워크_27-13_밖으로.svg]]

VPC CNI는 상대가 **우리 VPC의 대역이 아니면** 출발지를 노드의 첫 주소로 바꿔요. 그래서 이웃 VPC, 회사 망, 인터넷은 Pod를 못 봐요.

- 이웃 VPC의 보안 그룹에 Pod의 대역만 적으면 막혀요. **노드의 대역**도 적어야 해요.
- 상대의 기록에서 Pod를 구분할 수 없어요.

`AWS_VPC_K8S_CNI_EXTERNALSNAT=true`로 끄면 Pod의 주소가 그대로 나가요. 대신 인터넷으로 나갈 때 주소를 바꿔 줄 **NAT Gateway가 꼭 있어야** 해요. 공개 서브넷의 노드에서 끄면 Pod는 인터넷에 못 나가요.

### 4.4 노드의 자리가 서비스마다 달라요

![[네트워크_27-13_자리.svg]]

c5.large는 카드 3개에 주소를 10개씩 적을 수 있어요.

- **ECS awsvpc**: 태스크마다 카드가 하나예요. 노드가 하나를 쓰니 `3 - 1 = 2개`예요.
- **ECS에서 트렁킹을 켜면**: 카드 하나를 여러 개처럼 나눠 써서 10개까지예요. 계정 설정 `awsvpcTrunking`을 켠 **뒤에 만든 노드**부터 돼요.
- **EKS**: `3 × (10 - 1) + 2 = 29개`예요.

CPU와 메모리가 남는데 태스크가 `PENDING`에 멈춰 있으면 자리를 의심해요. **Fargate는 노드가 없어서** 이 계산이 필요 없어요. 대신 서브넷의 주소는 똑같이 써요.

### 4.5 배포하는 동안 주소가 더 필요해요

새것이 건강해질 때까지 옛것도 살아 있어요. 태스크 100개를 한꺼번에 바꾸면 잠깐 주소 200개를 써요. EKS는 여기에 **미리 받아 둔 주소**와, 지운 Pod의 주소를 **30초 동안 쉬게 하는 몫**이 더 들어요.

서브넷이 모자라면 새것이 못 떠서 배포가 멈춰요. 대역을 정하는 방법은 [[27-02_VPC와_서브넷_설계|27-02 VPC와 서브넷 설계]]에 있어요.

## 5. 내부 구조

**EKS의 노드와 Pod 사이**

- Pod의 네트워크 공간과 노드를 veth 한 쌍이 이어요([[24-09_Network_Namespace와_veth와_Bridge|24-09 Network Namespace와 veth와 Bridge]]).
- Pod의 주소는 `/32`예요. 같은 서브넷의 상대도 바로 부르지 않고 **모두 노드에 넘겨요.**
- 노드에는 Pod마다 "이 주소는 이 veth로"라는 줄이 하나씩 있어요.
- 봉투(Overlay)가 없어요. VPC가 Pod의 주소를 이미 알아서 노드까지 가져다줘요.

**ECS awsvpc의 태스크**

- 카드가 태스크의 네트워크 공간 안에 들어 있어요. 노드의 라우팅을 거치지 않아요.
- 한 태스크의 컨테이너들은 공간을 함께 써서 `localhost`로 서로 불러요. 포트는 겹치면 안 돼요. Pod와 같아요.

## 6. 내부 동작 원리

**EKS에서 Pod가 주소를 받을 때**

1. kubelet이 CNI 프로그램을 불러요.
2. CNI가 노드의 주소 담당 `ipamd`에게 빈 주소를 물어요.
3. `ipamd`가 **미리 받아 둔 것** 가운데 하나를 줘요. 모자라면 EC2에 보조 주소나 카드를 더 달라고 해요.
4. CNI가 veth를 만들고 주소와 길을 적어요.

**ECS awsvpc에서 태스크가 주소를 받을 때**

1. ECS가 고른 서브넷에 카드를 만들고 보안 그룹을 달아요.
2. 그 카드를 노드에 붙여요. Fargate면 AWS가 가진 서버에 붙여요.
3. 카드를 태스크의 공간에 넣고 컨테이너를 켜요.

EKS가 더 빨리 뜨는 까닭이 여기에 있어요. 주소를 **미리** 받아 두기 때문이에요. 대신 안 쓰는 주소를 쥐고 있어요.

## 7. 시각화

상대의 기록에서 모르는 주소를 봤을 때 누구인지 찾는 순서예요.

```mermaid
flowchart TB
    A{"그 주소가<br>누구의 카드에 있나요?"}
    A -->|"태스크의 카드"| T["ECS awsvpc나 Fargate의<br>그 태스크"]
    A -->|"노드의 보조 주소"| P["EKS의 그 Pod"]
    A -->|"노드의 첫 주소"| N{"상대가 우리<br>VPC 안인가요?"}
    N -->|"네"| B["노드에서 돈 앱이나<br>ECS bridge의 태스크"]
    N -->|"아니요"| S["Pod일 수도 있어요<br>노드의 기록을 봐요"]
```

## 8. 실제 데이터 예시

**DB의 기록에 남은 상대예요.** 실습에서 다섯 앱이 DB를 부른 결과예요. `task-a`는 보안 그룹을 허락한 뒤의 것이에요.

```text
app-a   (EC2)          10.0.10.87
task-b  (ECS bridge)   10.0.10.22    노드 node-b의 주소
task-a  (ECS awsvpc)   10.0.10.60
shop-1  (EKS Pod)      10.0.10.101
batch-1 (EKS Pod)      10.0.10.102
```

**노드의 카드에는 주소가 셋이에요.** `True`가 노드의 첫 주소, 나머지가 Pod에게 준 보조 주소예요.

```text
10.0.10.21    True
10.0.10.101   False
10.0.10.102   False
```

**Pod와 노드가 보는 길이에요.** Pod는 아무것도 모르고 모두 넘기고, 노드가 veth를 골라요.

```text
Pod   default via 169.254.1.1 dev eth0
노드  10.0.10.101 dev shop-1 scope link
```

**계산(Fargate의 서브넷)**: 태스크 100개, 배포할 때 200%까지 늘려요. 필요한 주소는 `100 × 2 = 200개`예요. `/25`는 `128 - 5 = 123개`라 모자라고, `/24`는 `256 - 5 = 251개`라 돼요. AWS가 서브넷마다 5개를 먼저 써요.

## 9. 실제 코드 및 설정 예시

**설정: ECS 태스크를 awsvpc로 띄워요.** 실행하지 않은 예시예요. 서비스를 만들 때 서브넷과 보안 그룹을 줘요. 세 아이디를 바꿔요.

```bash
aws ecs create-service --cluster shop --service-name shop \
  --task-definition shop:1 --desired-count 2 --launch-type FARGATE \
  --network-configuration "awsvpcConfiguration={
    subnets=[subnet-앱a,subnet-앱c],
    securityGroups=[sg-태스크],assignPublicIp=DISABLED}"
```

`assignPublicIp=DISABLED`면 이미지를 받으러 갈 길이 필요해요. NAT Gateway나 ECR의 엔드포인트예요([[27-08_VPC_Endpoint와_PrivateLink|27-08 VPC Endpoint와 PrivateLink]]).

**설정: EKS에서 결제 Pod에만 보안 그룹을 달아요.** 실행하지 않은 예시예요. VPC CNI에서 이 기능을 먼저 켜야 해요.

```yaml
apiVersion: vpcresources.k8s.aws/v1beta1
kind: SecurityGroupPolicy
metadata: { name: pay, namespace: shop }
spec:
  podSelector: { matchLabels: { app: pay } }
  securityGroups: { groupIds: [sg-결제] }
```

이 그룹은 노드의 kubelet이 보내는 상태 확인과 CoreDNS(53번)도 허락해야 해요. 빠뜨리면 Pod가 준비되지 않거나 이름을 못 찾아요.

**명령: 인스턴스 유형의 카드와 주소의 수를 봐요.**

```bash
aws ec2 describe-instance-types --instance-types c5.large m5.xlarge \
  --output text --query 'InstanceTypes[].[InstanceType,
    NetworkInfo.MaximumNetworkInterfaces,
    NetworkInfo.Ipv4AddressesPerInterface]'
```

유형, 꽂을 수 있는 카드의 수, 카드마다 적을 수 있는 주소의 수예요.

```text
c5.large    3   10
m5.xlarge   4   15
```

## 10. 장점과 단점

**ECS awsvpc, Fargate**

- 좋은 점: 태스크가 EC2와 똑같이 보여요. 보안 그룹과 흐름 로그가 태스크마다 있어요.
- 나쁜 점: EC2 위에서는 자리가 적어요. 카드를 붙이는 동안 기다려요.

**EKS의 VPC CNI**

- 좋은 점: 한 노드에 많이 띄우고 빨리 떠요. RDS가 Pod의 주소를 봐요.
- 나쁜 점: 보안 그룹이 거칠고, 안 쓰는 주소를 쥐고 있어요.

**ECS bridge**

- 좋은 점: VPC의 주소를 안 써요. 자리의 한도도 없어요.
- 나쁜 점: 포트가 띄울 때마다 바뀌고, 보안 그룹에서 넓은 포트 범위를 열어야 해요.

## 11. 관련 기술과 비교

| 기준 | EC2 | ECS awsvpc | EKS |
|---|---|---|---|
| 주소를 주는 쪽 | EC2 | ECS | VPC CNI의 `ipamd` |
| c5.large 한 대의 수 | 1 | 2, 트렁킹 10 | 29 |
| 서로 찾는 방법 | DNS, ALB | Cloud Map, Service Connect | `Service`와 CoreDNS |
| 대상 그룹의 유형 | instance | ip | ip 권장 |
| 다른 VPC가 보는 주소 | 서버 | 태스크 | 기본은 노드 |

## 12. 실제 서비스 적용 사례

- **작은 팀의 웹 API**: Fargate로 시작해요. 노드의 자리를 셈할 일이 없어요.
- **결제 DB를 지켜야 하는 EKS**: 결제 Pod에만 보안 그룹을 달고, RDS는 그 그룹만 허락해요.
- **주소가 모자란 회사**: VPC에 `100.64.0.0/16`을 덧붙여 Pod에게만 주고, 노드의 변환은 켜 둬요. 회사 망은 노드의 주소만 봐요.

## 13. 장애 상황과 해결 방법

### 13.1 CPU가 남는데 태스크가 뜨지 않아요

**상황**: ECS의 EC2 노드에 여유가 많은데 새 태스크가 자리를 못 찾아요. 이벤트에 `RESOURCE:ENI`가 보여요.

**원인**: awsvpc 모드에서 노드의 카드 자리를 다 썼어요. c5.large면 태스크 둘이 끝이에요.

**확인**: 노드의 유형으로 카드 수를 보고, 떠 있는 태스크 수에 1을 더해 견줘요.

**임시 해결**: 노드를 늘려요. **근본 해결**: `awsvpcTrunking`을 켜고 노드를 새로 만들어요. **재발 방지**: 자동 확장이 태스크의 수도 보게 해요.

### 13.2 다른 팀의 VPC에서만 접속이 막혀요

**상황**: EKS의 앱이 같은 VPC의 DB는 되는데, 이어진 다른 팀의 VPC는 시간 초과예요. 그 팀은 Pod의 대역을 허락했다고 해요.

**원인**: VPC 밖으로 나갈 때 출발지가 노드의 주소로 바뀌어요. 노드와 Pod의 서브넷이 다르면 허락한 대역에 없어요.

**확인**: 상대의 흐름 로그에서 `REJECT`의 출발지를 봐요. 노드의 주소면 이 경우예요.

**임시 해결**: 상대가 노드의 대역도 허락해요. **근본 해결**: 노드가 사설 서브넷에 있고 NAT Gateway가 있으면 노드의 변환을 꺼요. **재발 방지**: 이어진 VPC에 알려 줄 대역을 문서로 남겨요.

### 13.3 상관없는 배치가 결제 DB를 읽었어요

**상황**: 보안 점검에서 배치 Pod가 결제 DB에 접속할 수 있다는 것이 나왔어요.

**원인**: DB의 보안 그룹이 노드의 그룹을 허락해요. 같은 노드의 모든 Pod가 그 그룹이에요.

**확인**: 배치 Pod 안에서 DB의 포트로 연결해 봐요. 바로 이어지면 이 경우예요.

**임시 해결**: NetworkPolicy로 배치에서 DB로 나가는 것을 막아요. **근본 해결**: 결제 Pod에 전용 보안 그룹을 달고 DB는 그것만 허락해요. **재발 방지**: 망으로 막는 것에 더해 DB의 계정도 앱마다 나눠요.

## 14. 자주 하는 오해

- **"EKS의 Pod는 VPC 밖에서도 자기 주소로 보여요."** 기본은 노드의 주소예요.
- **"Fargate는 주소를 안 써요."** 태스크마다 우리 서브넷의 주소를 하나씩 써요.
- **"보안 그룹은 컨테이너마다 달려요."** 카드에 달려요. 카드를 함께 쓰면 그룹도 함께 써요.
- **"인스턴스를 키우면 태스크도 그만큼 늘어요."** CPU는 두 배가 돼도 카드는 하나만 늘 수 있어요.

## 15. 실습

**환경**: [[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]]의 작은 AWS예요. ECS와 EKS는 띄우지 않아요. **진짜 aws 명령으로 카드와 주소를 만들고**, 그것을 앱에 이어 주는 일(ECS와 VPC CNI가 하는 일)을 `more.sh`의 `task`, `pod`, `bridge`가 대신해요.

**준비: 노드 두 대를 만들어요.**

```bash
. _examples/27-01/lib.sh; . _examples/27-13/more.sh
up; shop
vm node-a 10.0.10.21; vm node-b 10.0.10.22
```

**EKS의 Pod: 노드의 카드에 보조 주소를 붙여 Pod 둘에 나눠 줘요.** 답은 카드에 적힌 주소예요.

```bash
pod shop-1 node-a 10.0.10.101
pod batch-1 node-a 10.0.10.102
snat node-a 10.0.0.0/16
aws ec2 describe-network-interfaces --network-interface-ids $(of node-a) \
  --output text --query 'NetworkInterfaces[].PrivateIpAddresses[].
    [PrivateIpAddress,Primary]'
on shop-1 ip route; on node-a ip route
```

**ECS의 두 모드: bridge는 노드의 포트를 빌리고, awsvpc는 카드를 따로 받아요.**

```bash
bridge task-b node-b 172.17.0.2 32768
sg() { aws ec2 create-security-group --group-name $1 --description $1 \
  --vpc-id $(of shop) $(tagged security-group $1) \
  --query GroupId --output text; }
task task-a 10.0.10.60 $(sg task-sg)
task task-c 10.0.10.61 $(sg batch-sg)
sleep 1
```

**보안 그룹의 범위: awsvpc 태스크는 자기 그룹이 허락돼야 DB에 닿아요.** `task-a`만 허락하니 `task-c`는 막혀요.

```bash
clear_logs; on task-a curl -s -m 1 db:3306; why
aws ec2 authorize-security-group-ingress --group-id $(of data-sg) \
  --protocol tcp --port 3306 --source-group $(of task-sg) --query Return
```

**DB가 본 주소: bridge만 노드의 주소예요.** 상관없는 `batch-1`도 접속돼요.

```bash
for app in app-a task-b task-a task-c shop-1 batch-1; do
  echo "$app $(on $app curl -s -m 1 db:3306)"
done
```

**이웃 VPC가 본 주소: 기본은 노드의 주소, 변환을 끄면 Pod의 주소예요.**

```bash
team stats 10.1.0.0/16
P=$(aws ec2 create-vpc-peering-connection --vpc-id $(of shop) \
  --peer-vpc-id $(of stats) --output text \
  --query VpcPeeringConnection.VpcPeeringConnectionId)
aws ec2 accept-vpc-peering-connection --vpc-peering-connection-id $P \
  --query VpcPeeringConnection.Status.Code
way() { aws ec2 create-route --route-table-id $(of $1) --query Return \
  --destination-cidr-block $2 --vpc-peering-connection-id $P; }
way app-a-rt 10.1.0.0/16; way stats-rt 10.0.0.0/16
on shop-1 curl -s -m 2 10.1.0.4
snat node-a off; on shop-1 curl -s -m 2 10.1.0.4
```

**자리의 수: 유형마다 카드와 주소의 수가 달라요.**

```bash
aws ec2 describe-instance-types --instance-types c5.large m5.xlarge \
  --output text --query 'InstanceTypes[].[InstanceType,
    NetworkInfo.MaximumNetworkInterfaces,
    NetworkInfo.Ipv4AddressesPerInterface]'
```

**정리**: `down`

## 16. 핵심 요약

- awsvpc는 태스크마다 카드, EKS는 카드의 보조 주소, bridge는 노드의 포트예요.
- DB가 보는 주소는 앱이 VPC의 주소를 가졌는지에 달려 있어요.
- EKS의 Pod는 기본으로 노드의 보안 그룹을 함께 써요.
- Pod가 VPC 밖으로 나가면 노드의 주소로 바뀌어요. 끌 수 있지만 NAT Gateway가 있어야 해요.
- 노드의 자리와 서브넷의 주소를 따로 셈해요. 배포하는 동안의 몫을 더해요.

**실무에서 특히**: 서브넷을 정할 때 배포 중의 최대 수로 셈해요.
**면접에서 특히**: ECS와 EKS가 앱에 주소를 주는 방법의 차이를 말해요.
**장애 분석에서 특히**: 상대의 기록에 남은 주소가 누구의 카드에 있는지 찾아요.

## 17. 이해도 검증

1. **(객관식)** EC2 위의 ECS에서 태스크마다 보안 그룹을 따로 달 수 있는 모드는? ① bridge ② host ③ awsvpc ④ none
2. **(단답형)** EKS의 VPC CNI에서 노드의 주소를 미리 받아 두고 나눠 주는 프로그램의 이름은요?
3. **(단답형)** 태스크 정의에 네트워크 모드를 적지 않으면 Linux에서는 무엇인가요?
4. **(계산)** 카드 4개, 카드마다 주소 15개인 m5.xlarge에서 EKS의 Pod는 몇 개까지인가요?
5. **(계산)** Fargate 태스크 60개를 두 서브넷에 고르게 띄우고 배포할 때 200%까지 늘려요. 서브넷 하나에 주소가 몇 개 필요하고, `/26`이면 되나요?
6. **(서술형)** RDS의 보안 그룹에서 노드의 그룹을 허락하면 무엇이 위험한지, 어떻게 나눌지 설명해 보세요.
7. **(동작 원리)** EKS의 Pod는 같은 서브넷의 상대를 부를 때도 왜 노드를 거치나요?
8. **(장애 분석)** 거래처의 기록에 우리 앱이 모두 같은 주소로 남아요. EKS이고 노드는 여러 대예요. 어떤 변환들이 있었나요?
9. **(설계)** 결제, 상품, 배치 앱을 한 EKS에 둬요. 결제 DB는 결제 앱만 닿아야 해요. 망을 어떻게 나누나요?

> [!success]- 정답과 해설
> 1. **태스크마다의 그룹**: awsvpc예요. 카드가 따로라서 그룹도 따로 달려요.
> 2. **주소 담당**: `ipamd`예요.
> 3. **적지 않았을 때**: bridge예요. 문서는 awsvpc를 권해요.
> 4. **Pod의 수**: `4 × (15 - 1) + 2 = 58개`예요.
> 5. **서브넷의 주소**: 하나에 30개씩, 배포 중에는 `30 × 2 = 60개`예요. `/26`은 `64 - 5 = 59개`라 하나가 모자라요. `/25`로 잡아요.
> 6. **노드의 그룹을 허락하면**: 그 노드에 뜬 모든 Pod가 DB에 닿아요. 필요한 Pod에만 Pod를 위한 보안 그룹을 달고, DB는 그 그룹만 허락해요. DB의 계정도 앱마다 나눠요.
> 7. **`/32` 주소**: Pod의 주소에는 이웃이라는 대역이 없어요. 모든 상대가 "다른 곳"이라 기본 길인 노드로 가고, 노드가 VPC에 넘겨요.
> 8. **두 번의 변환**: 노드가 Pod의 주소를 자기 주소로 바꾸고, NAT Gateway가 다시 공인 주소로 바꿨어요. 거래처는 NAT Gateway의 주소만 봐요.
> 9. **결제만 닿게**: 결제 Pod에 전용 보안 그룹을 달고 결제 DB는 그것만 허락해요. Pod끼리는 NetworkPolicy로 막아요. 결제 앱만 결제 DB의 계정을 가져요.

## 18. 예상 기술 면접 질문

**Q1. ECS의 awsvpc 모드와 EKS는 컨테이너에 주소를 주는 방법이 어떻게 다른가요?**

- 답변: awsvpc는 태스크마다 ENI를 하나 붙여요. 그래서 보안 그룹과 흐름 로그가 태스크마다 따로 있어요. EKS의 VPC CNI는 노드의 ENI에 보조 주소를 여러 개 받아 두고 Pod마다 하나씩 줘요. 한 노드에 훨씬 많이 띄울 수 있지만 보안 그룹은 기본으로 노드의 것을 함께 써요. 둘 다 VPC의 진짜 주소라서 로드밸런서의 ip 대상으로 바로 등록돼요.
- 꼬리 질문: Fargate는 어느 쪽인가요? (awsvpc예요. 노드의 자리는 걱정하지 않지만 서브넷의 주소는 태스크마다 써요.)

**Q2. EKS의 앱이 다른 VPC의 서비스에 접속하지 못해요. 무엇을 의심하나요?**

- 답변: 길과 보안 그룹을 먼저 봐요. EKS에서 하나 더 볼 것은 출발지예요. VPC CNI는 VPC 밖으로 나가는 패킷의 출발지를 노드의 첫 주소로 바꿔요. 상대가 Pod의 대역만 허락했다면 막혀요. 상대의 흐름 로그에서 실제로 온 주소를 확인하고, 노드의 대역을 허락하거나 변환을 꺼요.
- 꼬리 질문: 변환을 끌 때 조심할 것은요? (인터넷으로 나갈 때 주소를 바꿔 줄 NAT Gateway가 있어야 해요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 상대가 본 주소, 보안 그룹의 범위, 이웃 VPC로 나갈 때의 변환은 작은 AWS에서 카드와 주소를 직접 이어 봤어요. **ECS와 EKS는 띄우지 않았고, 진짜 계정에서도 실행하지 않았어요.** 네트워크 모드, 트렁킹, Pod를 위한 보안 그룹은 문서로 확인했어요. 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Amazon ECS: EC2의 태스크 네트워크](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/task-networking.html): 네트워크 모드, awsvpc 권장, 기본값
- [Amazon ECS: 태스크에 ENI 주기](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/task-networking-awsvpc.html): 태스크마다 카드, ip 대상, c5.large의 예
- [Amazon ECS: ENI 트렁킹](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/container-instance-eni.html): 태스크 2개에서 10개로
- [Amazon ECS: 실패한 까닭의 목록](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/api_failures_messages.html): `RESOURCE:ENI`
- [Amazon ECS: Fargate의 네트워크](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/fargate-task-networking.html): 태스크의 카드와 이미지를 받는 길
- [Amazon EKS 모범 사례: VPC CNI](https://docs.aws.amazon.com/eks/latest/best-practices/vpc-cni.html): `ipamd`, 30초 쉬게 하기, 보안 그룹
- [Amazon EKS 모범 사례: 주소 아끼기](https://docs.aws.amazon.com/eks/latest/best-practices/ip-opt.html): 미리 받아 두는 주소, `100.64.0.0/10`
- [Amazon EKS 모범 사례: Pod를 위한 보안 그룹](https://docs.aws.amazon.com/eks/latest/best-practices/sgpp.html): 기본은 노드의 그룹, m5.large의 9개, 쓸 때
- [Amazon EKS: Pod의 바깥 통신과 SNAT](https://docs.aws.amazon.com/eks/latest/userguide/external-snat.html): 노드의 주소로 바꾸기와 끄기
