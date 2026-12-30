---
id: "27-16"
title: "Multi-AZ와 고가용성"
part: "27 AWS 클라우드 네트워크"
status: 초안
verified: 2026-12-25
lab: "작은 AWS(moto 5.2.7, AWS CLI 1.46), Ubuntu 24.04의 네트워크 공간"
tags: [network]
aliases: [Multi-AZ, 고가용성, high availability, 정적 안정성, static stability, 존 이동, zonal shift, zonal autoshift, 회색 장애, gray failure, AZ 장애, topologySpreadConstraints, SLA]
---

# 27-16. Multi-AZ와 고가용성

**서버를 두 AZ에 나눠 뒀어요. AZ 하나가 멈췄는데 왜 전부 멈췄을까요?**

> **한 문장 답**: 남은 서버가 **두 배의 손님**을 받지 못했기 때문이에요. 나눠 두는 것만으로는 모자라고, 하나가 빠져도 될 만큼 **미리 켜 둬야** 해요.

![[네트워크_27-16_대표.svg]]

**기억할 세 줄**

1. AZ 하나를 빼고도 평소의 손님을 다 받을 수 있게 **미리** 켜 둬요. 멈춘 뒤에 늘리면 늦어요.
2. 앱만 나누지 말고 DB, 캐시, NAT Gateway까지 **어느 AZ에 기대는지** 봐요.
3. 죽은 AZ보다 **느린 AZ**가 찾기 어려워요. 원인을 찾기 전에 먼저 빼요.

## 0. 학습 정보

- **목표**
  - AZ 하나를 잃어도 버틸 서버 수를 계산해요.
  - 한 AZ에만 있는 숨은 의존을 찾아요.
  - 느려진 AZ에서 트래픽을 옮기는 순서를 설명해요.
- **선행 지식**: [[20-05_Health_Check와_Failover|20-05 Health Check와 Failover]], [[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]], [[27-04_NAT_Gateway|27-04 NAT Gateway]], [[27-11_ALB와_NLB의_Target_Group|27-11 ALB와 NLB의 Target Group]], [[27-14_RDS와_ElastiCache와_MSK의_네트워크|27-14 RDS와 ElastiCache와 MSK의 네트워크]]
- **난이도**: 어려움
- **관련 장**: [[15-09_분산_환경의_세션_관리|15-09 분산 환경의 세션 관리]], [[22-07_재시도와_Retry_Storm|22-07 재시도와 Retry Storm]], [[26-10_트래픽_정책과_클라이언트_IP|26-10 트래픽 정책과 클라이언트 IP]], [[27-10_Route_53과_CloudFront와_Global_Accelerator|27-10 Route 53과 CloudFront와 Global Accelerator]], [[27-15_VPC_Flow_Logs와_CloudWatch|27-15 VPC Flow Logs와 CloudWatch]], [[27-17_네트워크_비용|27-17 네트워크 비용]], [[27-18_AWS_서비스_아키텍처_설계|27-18 AWS 서비스 아키텍처 설계]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 여유 용량 계산 | 4 | 4 | 5 | 5 | 5 |
| 정적 안정성 | 3 | 4 | 5 | 5 | 5 |
| 숨은 단일 AZ 의존 | 2 | 4 | 5 | 4 | 5 |
| 느려진 AZ와 존 이동 | 2 | 3 | 5 | 3 | 5 |
| 가용성 계산과 SLA | 3 | 3 | 4 | 4 | 3 |

AZ가 무엇이고 어떤 자원이 AZ에 묶이는지는 [[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]]에서 봤어요. 여기서는 **하나가 멈췄을 때** 무슨 일이 생기는지 봐요.

## 1. 한 문장 정의

- **고가용성**(high availability)은 부품 하나가 멈춰도 서비스가 계속되게 만드는 성질이에요.
- **Multi-AZ**는 같은 것을 둘 이상의 AZ에 두어 그 성질을 얻는 방법이에요.
- **정적 안정성**(static stability)은 고장이 났을 때 **새로 무엇을 하지 않아도** 버티는 성질이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 계산대 두 개
> 마트에 계산대가 둘이고 저마다 70%쯤 바빠요. 하나가 고장 나면 남은 하나에 140%가 몰려요. 줄은 1분마다 길어지고, 기다리다 지친 손님은 물건을 두고 나가요. 계산대가 넷이고 저마다 35%였다면 둘이 멈춰도 70%예요.

**비유와 다른 점**: 나간 손님의 물건을 계산대는 **계속 찍어요.** 앱은 손님이 떠난 것을 모르고 이미 필요 없는 일을 끝까지 해요. 그래서 줄이 밀리면 받을 수 있던 손님까지 놓쳐요.

## 3. 등장 배경

서버를 한 건물에 모으면 그 건물의 전원과 함께 멈춰요. 그래서 AZ를 나눴어요. 그런데 나눈 뒤에도 전부 멈추는 일이 생겼어요.

- 남은 곳에 자리가 없었어요.
- 앱은 나눴는데 DB나 NAT Gateway는 한 곳에만 있었어요.
- 되살리는 순서에 "서버를 새로 켠다"가 있었는데, 모두가 한꺼번에 켜려고 해서 못 켰어요.

셋 다 **평소에는 안 보여요.** AZ가 멈춘 날에야 드러나요.

## 4. 핵심 개념

### 4.1 남은 곳이 다 받을 수 있어야 해요

서버 한 대가 1초에 50번까지 받고, 손님은 70번이 와요.

| | 평소 | AZ 하나가 멈춘 뒤 |
|---|--:|--:|
| AZ마다 1대(2대) | 70 / 100 = 70% | 70 / 50 = **140%** |
| AZ마다 2대(4대) | 70 / 200 = 35% | 70 / 100 = 70% |

평소에는 둘 다 멀쩡해요. **평소의 사용률이 아니라 하나를 뺀 뒤의 사용률**을 봐야 해요.

![[네트워크_27-16_여유.svg]]

켜 둘 수는 `필요한 수 × AZ의 수 / (AZ의 수 - 1)`이에요. AZ가 많을수록 노는 서버가 적어요. AWS의 문서도 30대가 필요하면 세 AZ에 15대씩 45대를 두라고 해요.

### 4.2 멈추고 나서 늘리는 계획은 믿지 않아요

자동 확장이 있으니 괜찮다고 생각하기 쉬워요. 하지만 그 AZ를 쓰던 **모든 회사가 같은 때에** 새 서버를 켜요. 새로 켜는 일은 제어 평면이라 큰 장애 때 먼저 막혀요([[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]]).

- **미리 켜 둔 서버**로 버텨요. 이것이 정적 안정성이에요.
- 자동 확장은 **그다음에** 여유를 다시 채우는 데 써요.

평소와 장애 때의 움직임이 다르면, 장애 때의 길은 연습이 안 된 길이에요. 평소에도 그 수로 돌리면 늘 연습하는 셈이에요.

### 4.3 줄을 짧게 하면 일부라도 살아요

![[네트워크_27-16_줄.svg]]

한 대는 1초에 50번을 받을 수 있는데 왜 0%일까요?

줄이 1초에 20개씩 길어져요. 손님은 2초만 기다려요. 5초쯤 지나면 앱이 꺼내는 일은 **모두 이미 떠난 손님의 것**이에요. 앱은 쉬지 않고 일하는데 제때 끝나는 답이 없어요.

줄을 10명에서 자르고 나머지는 바로 503으로 돌려보내니 **71%가 제때 답을 받았어요.** `50 / 70 = 71%`, 한 대가 할 수 있는 만큼이에요.

**정확히 말하면** 상태 확인도 같은 줄에 서요. 줄이 길면 상태 확인까지 시간 초과가 나서 **멀쩡한 서버가 아픈 것으로** 보여요. 실습에서도 살아 있던 서버가 `unhealthy`가 됐어요. 손님이 새로 고침으로 다시 오면 더 심해져요([[22-07_재시도와_Retry_Storm|22-07 재시도와 Retry Storm]]).

### 4.4 앱이 살아도 기대던 것이 멈춰요

![[네트워크_27-16_의존.svg]]

앱 서버는 AZ c에 살아 있었지만 DB와 Redis가 AZ a에만 있었어요. AZ에 묶이는 것을 하나씩 봐요.

| 자원 | 나누는 방법 |
|---|---|
| EC2, 태스크, Pod | 두 AZ 이상의 서브넷에 고르게 |
| NAT Gateway | AZ마다 하나, 길도 AZ마다 |
| RDS | Multi-AZ. 이름과 제한 시간까지([[27-14_RDS와_ElastiCache와_MSK의_네트워크\|27-14 RDS와 ElastiCache와 MSK의 네트워크]]) |
| ElastiCache | 다른 AZ에 복제본, 자동 장애 조치 |
| 인터페이스 엔드포인트 | 쓰는 AZ마다 카드 |
| EBS 디스크 | 보통 볼륨은 **같은 AZ에서만** 붙어요. 스냅샷으로 옮기거나, 만들 때 Multi-AZ 볼륨으로 |
| 서버의 메모리에 둔 로그인 | Redis 같은 바깥 저장소로([[15-09_분산_환경의_세션_관리\|15-09 분산 환경의 세션 관리]]) |

### 4.5 느려진 AZ는 상태 확인을 통과해요

![[네트워크_27-16_느림.svg]]

AZ a의 서버만 1.5초씩 걸리게 했어요. 상태 확인은 2초까지 기다리니 **둘 다 `healthy`** 였고, ALB는 계속 보냈어요. 이렇게 반쯤 고장 난 것을 **회색 장애**(gray failure)라고 불러요.

이럴 때는 원인을 찾기 전에 트래픽을 옮겨요. **존 이동**(zonal shift)이 그 명령이에요.

- 로드밸런서의 이름에서 그 AZ의 주소를 빼요.
- 다른 AZ의 로드밸런서도 그 AZ의 서버에 안 보내요.
- 서버를 끄거나 설정을 바꾸지 않으니 **되돌리기 쉬워요.** 정한 시간이 지나면 저절로 풀려요.

ALB에서는 **평소에 속성을 켜 둬야** 쓸 수 있어요. 기본은 꺼져 있어요.

> [!note]- 더 깊이: AWS가 대신 옮겨 주는 것
> **자동 존 이동**(zonal autoshift)을 켜면 AWS가 자기 관측으로 AZ의 이상을 알아챘을 때 대신 옮겨요. 우리 앱 하나만 느린 것은 AWS가 몰라요.
>
> 켜려면 **매주 30분쯤의 연습**이 함께 돌아요. 연습에서 견디지 못하면 실제로도 못 견뎌요. 남은 AZ에 자리가 있을 때만 켜요.

### 4.6 옮겨도 실패가 바로 멎지는 않아요

실습에서 서버 4대는 **15초쯤** 뒤에야 100%로 돌아왔어요. 그동안 요청의 70%가 실패했어요. 세 가지가 이어지기 때문이에요.

- **상태 확인**: 5초마다 두 번이면 10초쯤이에요. 기본값은 30초마다 두 번이에요.
- **DNS**: 로드밸런서의 이름은 60초 동안 저장돼요. 옛 주소를 외운 손님은 그동안 멈춘 곳으로 가요. 실습에서는 10초로 줄였어요.
- **맺어 둔 연결**: 이름이 바뀌어도 옛 연결은 그대로예요. 끊고 다시 맺어야 옮겨 가요.

## 5. 내부 구조

**요청 하나가 AZ를 고르는 자리는 셋이에요**

1. **손님의 DNS**: 로드밸런서의 AZ마다 주소가 하나씩 있어요. 여기서 AZ가 처음 정해져요.
2. **로드밸런서**: ALB는 기본으로 **모든 AZ의 서버**에 나눠요. 그래서 한 AZ의 서버가 느리면 모든 손님의 일부가 느려져요.
3. **앱**: DB와 캐시의 주소, 다른 서비스를 부르는 자리예요.

AZ마다 하나의 섬처럼 만들고 섬 사이를 되도록 안 부르게 하는 설계도 있어요(Availability Zone Independence). 한 AZ의 고장이 다른 곳으로 안 번져요. 대신 AZ마다 서버 수가 같아야 하고, 쓰기 DB처럼 하나뿐인 것은 예외로 남아요.

## 6. 내부 동작 원리

**AZ a가 멈춘 순간부터**

1. AZ a의 로드밸런서와 서버가 답하지 않아요. 그쪽으로 간 요청은 손님의 제한 시간까지 기다려요.
2. AZ c의 로드밸런서도 아직 AZ a의 서버에 절반을 보내요.
3. 상태 확인이 두 번 실패하면 AZ a의 서버를 명단에서 빼요.
4. AZ a의 주소가 DNS에서 빠져요. 손님의 저장이 끝나면 새 요청은 AZ c로만 가요.
5. 모든 요청이 AZ c로 모여요. **여기서 자리가 있으면 회복하고, 없으면 무너져요.**
6. RDS는 따로 대기 서버를 올리고 이름을 바꿔요. 앱이 새로 연결해야 끝나요.

## 7. 시각화

AZ 하나가 이상할 때 하는 일의 차례예요.

```mermaid
flowchart TB
    A["AZ마다 나눈 지표에서<br>한 곳만 나빠요"] --> B{"남은 AZ가<br>다 받을 수 있나요?"}
    B -->|"네"| C["존 이동으로 그 AZ를 빼요"]
    B -->|"아니요"| D["덜 중요한 기능을 끄고<br>줄을 짧게 해요"]
    D --> C
    C --> E["DB의 주 서버가 그 AZ면<br>장애 조치를 일으켜요"]
    E --> F["회복을 확인한 뒤<br>원인을 찾아요"]
    F --> G["되돌리기 전에<br>그 AZ가 건강한지 봐요"]
```

## 8. 실제 데이터 예시

**서버 2대일 때 마지막의 상태예요.** AZ c의 `10.0.11.87`은 켜져 있는데도 아픈 것으로 보여요.

```text
10.0.10.87   unhealthy   Target.Timeout
10.0.11.87   unhealthy   Target.Timeout
```

**존 이동을 켜지 않은 ALB에 명령하면 거절당해요.** 장애 때 처음 알면 늦어요.

```text
An error occurred (ValidationException) when calling the StartZonalShift
operation: The resource is not enabled for zonal shift.
```

**계산(이어진 부품의 가용성)**: 요청 하나가 ALB, EC2, RDS를 모두 지나요. AWS가 약속하는 값은 차례로 99.99%, 99.99%, 99.95%예요.

```text
0.9999 × 0.9999 × 0.9995 = 0.9993      99.93%
30일 = 43,200분, 43,200 × 0.0007       = 30분쯤
```

이어 붙일수록 낮아져요. 이 값은 "안 멈춘다"는 보장이 아니라 **못 지키면 요금을 돌려주는 기준**이에요.

**계산(나란히 두면)**: EC2 한 대의 약속은 99.5%예요. 둘이 **서로 상관없이** 멈춘다면 함께 멈출 확률은 `0.005 × 0.005 = 0.000025`예요. 하지만 같은 배포 실수로 함께 멈추면 이 계산은 맞지 않아요.

## 9. 실제 코드 및 설정 예시

**명령: 존 이동을 미리 켜 두고, 이상할 때 옮겨요.** 옮길 AZ는 이름이 아니라 **AZ ID**로 적어요.

```bash
aws elbv2 modify-load-balancer-attributes \
  --load-balancer-arn ALB의-ARN \
  --attributes Key=zonal_shift.config.enabled,Value=true
aws arc-zonal-shift start-zonal-shift \
  --resource-identifier ALB의-ARN --away-from apne2-az1 \
  --expires-in 30m --comment "AZ a의 응답이 느림"
```

`--expires-in`은 처음에 3일까지 줄 수 있고 더 늘릴 수 있어요. 다 나으면 `cancel-zonal-shift`로 되돌려요.

**설정: Pod를 AZ마다 고르게 띄워요.** 실행하지 않은 예시예요. `Deployment`의 Pod 틀 안에 적어요.

```yaml
topologySpreadConstraints:
  - maxSkew: 1                               # AZ 사이의 차이는 1개까지
    topologyKey: topology.kubernetes.io/zone
    whenUnsatisfiable: DoNotSchedule
    labelSelector: { matchLabels: { app: shop } }
```

`DoNotSchedule`은 고르게 못 하면 **띄우지 않아요.** AZ 하나가 멈췄을 때 새 Pod가 못 뜰 수 있어요. 그래서 여유를 미리 띄워 두거나 `ScheduleAnyway`를 골라요.

**명령: 서버가 어느 AZ에 몇 대 있는지 세요.** 배포할 때마다 봐요.

```bash
aws ec2 describe-instances --output text \
  --filters Name=instance-state-name,Values=running \
  --query 'Reservations[].Instances[].Placement.AvailabilityZone' \
  | tr '\t' '\n' | sort | uniq -c
```

## 10. 장점과 단점

**Multi-AZ**

- 좋은 점: 건물 하나의 전원, 냉각, 망의 고장을 견뎌요. 서버를 한 AZ씩 고칠 수 있어요.
- 나쁜 점: 노는 서버의 값이 들고, AZ를 넘는 전송에 요금이 붙어요([[27-17_네트워크_비용|27-17 네트워크 비용]]). 배포 실수와 데이터 삭제는 **못 막아요.**

**존 이동**

- 좋은 점: 원인을 몰라도 손님부터 살려요. 되돌리기 쉬워요.
- 나쁜 점: 남은 AZ가 좁으면 오히려 전부 무너뜨려요.

## 11. 관련 기술과 비교

| 기준 | 두 AZ, 둘 다 일함 | 두 AZ, 하나는 대기 | 두 Region |
|---|---|---|---|
| 견디는 것 | AZ 하나 | AZ 하나 | Region 하나 |
| 전환 | 명단에서 빼기 | 대기를 올리기 | DNS를 바꾸고 데이터를 확인 |
| 데이터 | 상태가 없는 앱에 맞음 | 동기 복제라 안 잃음 | 비동기라 조금 잃을 수 있음 |
| 예 | 앱 서버, ALB | RDS Multi-AZ | Route 53의 장애 조치 |
| 드는 값 | 노는 여유만큼 | 대기 서버만큼 | 거의 두 배 |

대부분의 서비스는 **한 Region의 여러 AZ**로 시작해요. Region을 둘로 늘리는 것은 데이터를 맞추는 일이 어려워서, 그만큼의 까닭이 있을 때 해요.

## 12. 실제 서비스 적용 사례

- **쇼핑몰의 주문 API**: 세 AZ에 저마다 필요한 수의 절반씩 둬요. 하나를 빼도 100%예요.
- **작은 사내 도구**: 두 AZ에 한 대씩 두고, 하나가 멈추면 느려지는 것을 받아들여요. 대신 줄을 짧게 해서 무너지지는 않게 해요.
- **파일을 디스크에 쌓는 서버**: 보통 EBS 볼륨은 다른 AZ에서 못 붙여요. 파일을 S3로 옮기거나 스냅샷으로 다른 AZ에 되살리는 순서를 연습해요.

> [!note]- 더 깊이: 두 AZ에 걸친 EBS 볼륨
> **EBS Multi-AZ 볼륨**은 쓰는 것마다 두 번째 AZ에도 똑같이 적어 둬요. gp3와 io2로 만들 수 있어요.
>
> - **저절로 바뀌지 않아요.** AZ가 멈추면 우리가 전환 명령을 내려야 대기 쪽을 쓸 수 있어요.
> - 처음 만들 때만 정해요. 있던 볼륨은 스냅샷을 떠서 새로 만들어요.
> - 두 곳에 적느라 쓰기가 더 오래 걸려요.
> - 안 되는 Region과 함께 못 쓰는 기능(Auto Scaling 그룹, Spot 등)이 있으니 문서의 목록을 먼저 봐요.

## 13. 장애 상황과 해결 방법

### 13.1 AZ 하나가 멈춘 뒤 멀쩡한 서버까지 차례로 빠졌어요

**상황**: 세 AZ에 서버가 있는데 하나가 멈추고 3분 만에 전부 `unhealthy`가 됐어요.

**원인**: 평소에 80%로 돌고 있었어요. 하나가 빠지니 120%가 되어 줄이 밀리고, 상태 확인까지 그 줄에서 늦었어요.

**확인**: 남은 서버의 CPU와 요청 수, 상태 확인의 까닭이 `Target.Timeout`인지 봐요.

**임시 해결**: 덜 중요한 요청을 로드밸런서에서 막아 줄을 비워요. **근본 해결**: 하나를 뺀 사용률이 70% 아래가 되게 늘리고, 앱의 줄을 짧게 해요. **재발 방지**: 석 달에 한 번 존 이동으로 AZ 하나를 빼 봐요.

### 13.2 AZ c의 앱은 살아 있는데 결제만 안 돼요

**상황**: AZ a가 멈췄고 상품 화면은 나오는데 결제가 모두 시간 초과예요.

**원인**: 비용을 아끼려고 NAT Gateway를 AZ a에만 뒀어요. AZ c의 앱도 그곳을 지나 결제사로 가요.

**확인**: AZ c의 앱 서브넷이 쓰는 라우팅 테이블에서 `0.0.0.0/0`이 어느 NAT Gateway로 가는지 봐요.

**임시 해결**: AZ c에 NAT Gateway를 만들고 길을 바꿔요. 결제사가 허락한 주소도 바꿔야 해요. **근본 해결**: 평소에 AZ마다 하나씩 두고 주소를 모두 등록해 둬요. **재발 방지**: 라우팅 테이블이 다른 AZ의 NAT Gateway를 가리키면 알리는 검사를 둬요.

### 13.3 응답의 3분의 1만 느린데 어디에도 빨간불이 없어요

**상황**: 손님 일부가 느리다고 해요. 모든 대상은 `healthy`이고 전체 평균도 조금 올랐을 뿐이에요.

**원인**: 한 AZ의 저장 장치가 느려져 그 AZ의 서버만 오래 걸려요. 상태 확인의 경로는 DB를 안 써서 빨라요.

**확인**: `TargetResponseTime`의 p99를 **AZ마다 나눠서** 봐요. 한 곳만 높으면 이 경우예요.

**임시 해결**: 존 이동으로 그 AZ를 빼요. **근본 해결**: AZ마다의 지표와 경보를 만들어요. **재발 방지**: 존 이동을 모든 로드밸런서에 켜 두고, 누구든 할 수 있게 명령을 적어 둬요.

## 14. 자주 하는 오해

- **"AZ를 나눴으니 고가용성이에요."** 하나를 뺀 뒤에도 감당할 때만 그래요.
- **"자동 확장이 있으니 여유는 필요 없어요."** 필요한 때에 새 서버를 못 받을 수 있어요.
- **"상태 확인이 초록이면 괜찮아요."** 느린 것과 일부만 실패하는 것은 통과해요.
- **"99.99%를 약속하니 그만큼은 보장돼요."** 못 지켰을 때 요금을 깎아 주는 기준이에요.
- **"상태 확인에서 DB까지 확인하면 더 안전해요."** DB가 잠깐 느리면 **모든 서버가 한꺼번에** 명단에서 빠져요.

## 15. 실습

**환경**: [[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]]의 작은 AWS예요. `seat`는 한 번에 받을 수 있는 수가 정해진 앱을, `crowd`는 1초에 정해진 수만큼 오는 손님을 만들어요. 손님은 2초만 기다려요. AZ를 멈추는 `az a down`은 진짜 AWS에는 없는 명령이에요.

**준비: 짧은 이름을 불러와요.** `trial`은 AZ a를 10초에 멈추고 40초 동안 봐요.

```bash
. _examples/27-01/lib.sh; . _examples/27-11/more.sh
. _examples/27-14/more.sh; . _examples/27-16/more.sh
trial() { (sleep 10; az a down) & crowd 70 40; wait
  health $(arn group shop-tg); }
```

**서버 2대: AZ a가 멈추면 살아 있는 서버까지 무너져요.** 한 대는 일꾼 10명, 한 번에 0.2초라 1초에 50번까지예요.

```bash
up; shop
seat app-a 10 0.2; seat app-c 10 0.2
alb 10.0.10.87 10.0.11.87
trial
```

**줄을 10명으로: 같은 2대인데 71%가 살아요.**

```bash
up; shop
seat app-a 10 0.2 10; seat app-c 10 0.2 10
alb 10.0.10.87 10.0.11.87
trial
```

**서버 4대: 15초쯤 뒤 100%로 돌아와요.**

```bash
up; shop
more_app app-a2 app-a 10.0.10.88; more_app app-c2 app-c 10.0.11.88
for s in app-a app-a2 app-c app-c2; do seat $s 10 0.2; done
alb 10.0.10.87 10.0.10.88 10.0.11.87 10.0.11.88
trial
```

**숨은 의존: AZ a가 멈춘 채로 app-c에서 하나씩 불러 봐요.** 이름이 db-2로 바뀌면 DB가 돼요.

```bash
try() { on app-c curl -s -m 1 -o /dev/null $1 \
  && echo "$1 됨" || echo "$1 안 됨"; }
primary db; try $DB:3306; try redis:6379; try pay.example.net
primary db-2; try $DB:3306
```

**느려진 AZ: 상태 확인은 통과하는데 느려요.** 존 이동은 먼저 켜 둬야 받아들여져요.

```bash
up; shop
seat app-a 10 1.5; seat app-c 20 0.2
alb 10.0.10.87 10.0.11.87
health $(arn group shop-tg); crowd 10 10
away() { aws arc-zonal-shift start-zonal-shift --output text \
  --resource-identifier $(arn lb shop-alb) --expires-in 30m \
  --away-from $(zone_id app-a) --comment slow \
  --query '[awayFrom,status]'; }
away
aws elbv2 modify-load-balancer-attributes \
  --load-balancer-arn $(arn lb shop-alb) --query 'Attributes[0].Value' \
  --attributes Key=zonal_shift.config.enabled,Value=true
away; crowd 10 10
```

**정리**: `down`

## 16. 핵심 요약

- 켜 둘 수는 `필요한 수 × AZ의 수 / (AZ의 수 - 1)`이에요.
- 미리 켜 둔 것으로 버티고, 늘리는 일은 그다음이에요.
- 자리가 모자라면 줄을 짧게 해서 일부라도 살려요.
- DB, 캐시, NAT Gateway, 디스크가 어느 AZ에 있는지 함께 봐요.
- 느려진 AZ는 존 이동으로 먼저 빼고 나서 원인을 찾아요.

**실무에서 특히**: 존 이동을 켜 두고 정기적으로 AZ 하나를 빼 봐요.
**면접에서 특히**: AZ 하나를 뺀 뒤의 사용률을 숫자로 계산해 보여요.
**장애 분석에서 특히**: 지표를 AZ마다 나눠서 한 곳만 나쁜지 봐요.

## 17. 이해도 검증

1. **(객관식)** 정적 안정성에 맞는 설계는? ① 멈추면 다른 AZ에 서버를 켜요 ② 멈추기 전에 남은 AZ가 감당할 만큼 켜 둬요 ③ 멈추면 DNS를 손으로 바꿔요 ④ 한 AZ에 큰 서버를 둬요
2. **(단답형)** 상태 확인은 통과하지만 느리거나 일부만 실패하는 고장을 무엇이라고 하나요?
3. **(단답형)** ALB에서 존 이동을 쓰려면 미리 켜 둬야 하는 속성은요?
4. **(계산)** 평소에 24대가 필요해요. 세 AZ에 고르게 두고 AZ 하나를 잃어도 버티려면 모두 몇 대인가요?
5. **(계산)** 두 AZ에 서버가 5대씩이고 저마다 1초에 200번을 받아요. 손님이 1초에 1,300번이면 AZ 하나를 잃은 뒤의 사용률은요?
6. **(서술형)** 줄을 끝없이 받는 앱이 왜 자기 능력만큼도 답하지 못하게 되나요?
7. **(동작 원리)** AZ가 멈춘 뒤 로드밸런서의 이름이 바뀌어도 일부 손님이 계속 실패하는 까닭은요?
8. **(장애 분석)** 두 AZ의 앱이 모두 살아 있는데 AZ a가 멈춘 뒤 로그인만 풀려요. 무엇을 의심하나요?
9. **(설계)** 세 AZ를 쓰는 서비스에서 AZ 하나를 빼는 연습을 하려고 해요. 순서를 적어 보세요.

> [!success]- 정답과 해설
> 1. **정적 안정성**: 멈추기 전에 남은 AZ가 감당할 만큼 켜 두는 것이에요. 고장 난 뒤에 새로 하는 일이 없어요.
> 2. **반쯤 고장 난 것**: 회색 장애예요.
> 3. **존 이동의 속성**: `zonal_shift.config.enabled`예요.
> 4. **켜 둘 수**: `24 × 3 / 2 = 36대`예요. AZ마다 12대예요.
> 5. **하나를 잃은 뒤**: 남은 5대는 `5 × 200 = 1,000번`이에요. `1,300 / 1,000 = 130%`라 못 버텨요.
> 6. **끝없는 줄**: 줄이 손님의 제한 시간보다 길어지면 꺼내는 일이 모두 이미 떠난 손님의 것이에요. 일은 하는데 제때 끝나는 답이 없어요.
> 7. **계속 실패하는 손님**: 옛 주소를 60초까지 외우고 있거나, 멈춘 곳과 맺어 둔 연결을 계속 쓰고 있어요.
> 8. **로그인만 풀림**: 로그인을 서버의 메모리나 AZ a에만 있는 Redis에 뒀어요. 다른 AZ에 복제본을 두고 자동 장애 조치를 켜요.
> 9. **빼 보는 연습**: 남은 두 AZ가 감당할 수 있는지 숫자로 보고, 한가한 때를 골라 알려요. 존 이동을 30분으로 걸고 오류와 p99, 남은 AZ의 사용률을 봐요. 나빠지면 바로 취소해요. 끝나면 되돌리고, 걸린 시간과 찾은 의존을 적어요.

## 18. 예상 기술 면접 질문

**Q1. 서버를 두 AZ에 뒀는데 AZ 장애 때 서비스 전체가 멈췄어요. 왜 그럴 수 있나요?**

- 답변: 세 가지를 봐요. 첫째는 용량이에요. 평소 사용률이 50%를 넘으면 두 AZ 중 하나를 잃을 때 100%를 넘고, 줄이 밀리면서 상태 확인까지 실패해 남은 서버도 빠져요. 둘째는 숨은 의존이에요. NAT Gateway, Redis, 쓰기 DB가 멈춘 AZ에만 있으면 앱이 살아도 소용없어요. 셋째는 회복의 순서예요. 자동 확장으로 메우려 했다면 큰 장애에서는 새 인스턴스를 못 받을 수 있어요.
- 꼬리 질문: 비용 때문에 두 배를 못 두면요? (AZ를 셋으로 늘리면 1.5배로 돼요. 그래도 안 되면 덜 중요한 요청을 먼저 버리게 만들어요.)

**Q2. 한 AZ만 느려졌는데 원인을 모르겠어요. 무엇부터 하나요?**

- 답변: 원인보다 손님을 먼저 봐요. AZ마다 나눈 지표로 한 곳만 나쁜 것을 확인하고, 남은 AZ가 감당할 수 있으면 존 이동으로 그 AZ를 빼요. 서버를 끄거나 고치지 않으니 되돌리기 쉽고, 증거도 남아요. 회복을 확인한 뒤 원인을 찾아요.
- 꼬리 질문: 존 이동 뒤에도 느린 요청이 남으면요? (맺어 둔 연결과 DNS 저장 때문이거나, 다른 AZ의 앱이 그 AZ의 DB나 캐시를 부르고 있어요.)

## 19. 참고 자료

2026-12-25에 확인했어요. AZ를 멈춘 때의 성공률, 줄의 길이, 숨은 의존은 작은 AWS에서 직접 봤어요. **로드밸런서와 존 이동은 문서에 적힌 대로 움직이는 작은 프로그램이고, DNS가 바뀌는 시간은 10초로 정한 것이에요.** 약속한 가용성, 정적 안정성, 자동 존 이동은 문서로 확인했어요. **진짜 계정에서는 실행하지 않았어요.** 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [AWS Builders' Library: AZ로 만드는 정적 안정성](https://builder.aws.com/content/3K9SiqiJ369TGkkGzqPM95BuYWI/static-stability-using-availability-zones): 세 AZ의 50% 여유, 존 단위 NAT gateway
- [AWS Well-Architected: 정적 안정성으로 두 얼굴의 움직임 막기](https://docs.aws.amazon.com/wellarchitected/latest/reliability-pillar/rel_withstand_component_failures_static_stability.html): 멈추기 전에 켜 두기
- [Amazon ARC: 존 이동의 모범 사례](https://docs.aws.amazon.com/r53recovery/latest/dg/route53-arc-best-practices.html): 여유, 연결 시간 줄이기, 미리 연습하기
- [Amazon ARC: 자동 존 이동](https://docs.aws.amazon.com/r53recovery/latest/dg/arc-zonal-autoshift.html): 매주의 연습과 30분
- [Amazon ARC: 자동 존 이동의 모범 사례](https://docs.aws.amazon.com/r53recovery/latest/dg/arc-zonal-autoshift.considerations.html): 30대에 45대
- [Amazon ARC: ALB의 존 이동](https://docs.aws.amazon.com/r53recovery/latest/dg/arc-zonal-shift.resource-types.app-load-balancers.html): 켜는 속성
- [Elastic Load Balancing: ALB의 존 이동](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/zonal-shift.html): 기본은 꺼짐, 대상과 DNS에서 빼기
- [Elastic Load Balancing: 대상 그룹의 건강](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/load-balancer-target-groups.html): AZ의 주소를 DNS에서 빼기, 60초
- [AWS: AZ를 섬처럼 쓰기](https://docs.aws.amazon.com/whitepapers/latest/advanced-multi-az-resilience-patterns/availability-zone-independence.html): AZ 사이를 안 부르는 설계
- [Amazon EBS: 볼륨 만들기](https://docs.aws.amazon.com/ebs/latest/userguide/ebs-creating-volume.html): 같은 AZ의 인스턴스에만 붙음
- [Amazon EBS: Multi-AZ 볼륨](https://docs.aws.amazon.com/ebs/latest/userguide/ebs-multi-az-volumes.html): 두 AZ의 동기 복제, 직접 전환, 못 쓰는 경우
- [Amazon Compute의 SLA](https://aws.amazon.com/compute/sla/): 여러 AZ 99.99%, 한 대 99.5%
- [Elastic Load Balancing의 SLA](https://aws.amazon.com/elasticloadbalancing/sla/): 99.99%
- [Amazon RDS의 SLA](https://aws.amazon.com/rds/sla/): Multi-AZ 99.95%
