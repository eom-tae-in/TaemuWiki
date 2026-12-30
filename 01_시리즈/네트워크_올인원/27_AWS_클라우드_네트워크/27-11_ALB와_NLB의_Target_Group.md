---
id: "27-11"
title: "ALB와 NLB의 Target Group"
part: "27 AWS 클라우드 네트워크"
status: 초안
verified: 2026-12-25
lab: "작은 AWS(moto 5.2.7, AWS CLI 1.46), Ubuntu 24.04의 네트워크 공간"
tags: [network]
aliases: [Target Group, 대상 그룹, 타깃 그룹, IP target, instance target, AWS Load Balancer Controller, TargetGroupBinding]
---

# 27-11. ALB와 NLB의 Target Group

**새 버전을 배포할 때마다 왜 몇 초 동안 502가 나올까요?**

> **한 문장 답**: 로드밸런서는 **명단에 적힌 서버**에게 보내요. 앱이 먼저 꺼지고 명단이 나중에 바뀌면, 그 사이의 요청이 실패해요.

![[네트워크_27-11_대표.svg]]

**기억할 세 줄**

1. 대상 그룹은 **보낼 곳의 명단**이에요. 건강한지도 거기에 적혀요.
2. 명단에 **서버(노드)를 적을지 Pod를 적을지**에 따라 지나는 길이 달라요.
3. 끌 때는 **명단에서 먼저 빼고**, 하던 일을 마친 다음에 꺼요.

## 0. 학습 정보

- **목표**
  - IP Target과 Instance Target이 지나는 길을 그려요.
  - 상태 확인의 이유 코드를 보고 고장 난 자리를 짚어요.
  - 요청을 잃지 않고 서버를 빼는 순서를 설명해요.
- **선행 지식**: [[20-05_Health_Check와_Failover|20-05 Health Check와 Failover]], [[20-11_AWS_ALB와_NLB|20-11 AWS ALB와 NLB]], [[26-08_Ingress와_Gateway_API|26-08 Ingress와 Gateway API]], [[27-06_Security_Group과_Network_ACL|27-06 Security Group과 Network ACL]]
- **난이도**: 보통
- **관련 장**: [[20-06_Sticky_Session과_Connection_Draining|20-06 Sticky Session과 Connection Draining]], [[26-10_트래픽_정책과_클라이언트_IP|26-10 트래픽 정책과 클라이언트 IP]], [[26-11_Probe와_롤링_업데이트의_연결_처리|26-11 Probe와 롤링 업데이트의 연결 처리]], [[27-13_EC2와_ECS와_EKS의_네트워크|27-13 EC2와 ECS와 EKS의 네트워크]], [[27-16_Multi-AZ와_고가용성|27-16 Multi-AZ와 고가용성]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| IP Target과 Instance Target | 3 | 4 | 5 | 5 | 4 |
| 상태 확인의 이유 코드 | 2 | 4 | 5 | 3 | 5 |
| 등록 해제와 무중단 배포 | 3 | 5 | 5 | 5 | 5 |
| AWS Load Balancer Controller | 2 | 3 | 5 | 4 | 4 |

ALB와 NLB의 차이, 교차 분산, 유휴 시간은 [[20-11_AWS_ALB와_NLB|20-11 AWS ALB와 NLB]]에서 다뤘어요. 여기서는 그 **뒤쪽의 명단**을 봐요.

## 1. 한 문장 정의

- **대상 그룹(Target Group)은** 로드밸런서가 요청을 보낼 주소와 포트, 그리고 그 상태를 적어 둔 명단이에요.
- **AWS Load Balancer Controller는** 쿠버네티스의 `Ingress`와 `Service`를 보고 로드밸런서를 만들고, Pod가 바뀔 때마다 명단을 고치는 프로그램이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 콜센터의 근무표
> 전화가 오면 교환원은 **근무표**를 보고 자리에 있는 상담원에게 돌려요. 교환원은 가끔 "자리에 계세요?" 하고 확인해서 근무표를 고쳐요. 상담원이 말없이 퇴근하면, 다음 확인 때까지 온 전화는 빈자리에서 울려요.

**비유와 다른 점**: 근무표가 빈칸이거나 모두 "자리에 없음"일 때가 달라요. 교환원은 전화를 안 돌리겠지만, 로드밸런서는 모두 비정상이면 **모두에게** 보내요.

## 3. 등장 배경

서버의 주소를 로드밸런서 설정에 직접 적으면, 서버가 늘고 줄 때마다 로드밸런서를 고쳐야 해요. 컨테이너는 배포할 때마다 주소가 바뀌니 더 어려워요.

그래서 **받는 쪽 규칙**(어떤 요청인가)과 **보내는 쪽 명단**(어디로 갈까)을 나눴어요. 규칙은 그대로 두고 명단만 고치면 돼요. 명단이 둘이면 새 버전으로 조금씩 옮길 수도 있어요.

## 4. 핵심 개념

### 4.1 명단에 노드를 적으면 한 번 더 넘겨요

![[네트워크_27-11_두_방식.svg]]

대상 그룹을 만들 때 **유형**을 골라요. 만든 뒤에는 못 바꿔요.

- **instance**: EC2의 아이디를 적어요. 쿠버네티스에서는 노드의 NodePort로 가고, 노드가 Pod를 골라 다시 넘겨요. 고른 Pod가 **다른 AZ**에 있을 수 있어요.
- **ip**: 주소를 적어요. Pod의 주소를 적으면 로드밸런서가 Pod에 바로 보내요.

EKS의 문서는 **ip**를 권해요. 그런데 컨트롤러의 기본값은 **instance**라서 직접 적어야 해요. ip로 쓰려면 Pod가 VPC의 진짜 주소를 가져야 해요([[27-13_EC2와_ECS와_EKS의_네트워크|27-13 EC2와 ECS와 EKS의 네트워크]]).

> [!note]- 더 깊이: ip에 적을 수 있는 주소
> VPC의 서브넷 말고도 `10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`, `100.64.0.0/10`을 적을 수 있어요. 그래서 전용선이나 VPN 너머 **회사 서버**도 ALB의 대상이 돼요. 공인 주소는 못 적어요.

### 4.2 이유 코드가 고장 난 자리를 말해요

`unhealthy`만 보면 막막하지만, 옆의 이유가 어디를 볼지 알려 줘요.

| 이유 | 실제로 일어난 일 | 볼 곳 |
|---|---|---|
| `Target.Timeout` | 대답이 없어요 | 보안 그룹, 네트워크 ACL, 너무 바쁜 앱 |
| `Target.FailedHealthChecks` | 연결이 거절되거나 끊겼어요 | 앱이 꺼짐, 포트가 다름 |
| `Target.ResponseCodeMismatch` | 답은 왔는데 200이 아니에요 | 확인할 경로, 로그인 요구 |
| `Elb.InitialHealthChecking` | 아직 첫 확인 중이에요 | 기다려요 |
| `Target.NotInUse` | 이 명단을 쓰는 리스너가 없어요 | 리스너와 규칙 |

실습에서 앱을 끄고, 404를 주게 하고, 보안 그룹을 막아 앞의 세 이유를 모두 봤어요.

**모두 비정상이면 모두에게 보내요**(fail open). 그래서 상태 확인의 경로만 틀렸을 때는 서비스가 **되면서** 경보만 울려요.

### 4.3 끄기 전에 명단에서 먼저 빼요

![[네트워크_27-11_빼기.svg]]

앱을 그냥 끄면 로드밸런서는 **확인에 두 번 실패할 때까지** 계속 보내요. 실습은 5초마다 확인해서 5.7초였어요. ALB의 기본값은 30초마다라서 길면 1분이에요.

먼저 빼면(등록 해제) 그 대상은 `draining`이 돼요. 새 요청은 안 가고, 하던 요청은 기다려 줘요. 기다리는 시간이 **등록 해제 지연**(deregistration delay)이고 기본은 300초예요.

**앱도 그동안 살아 있어야 해요.** 3초 걸리는 요청을 처리할 때 명단에서 빼고 1초 뒤에 앱을 껐더니 손님은 502를 받았어요. 4초 뒤에 껐더니 200을 받았어요.

> [!note]- 더 깊이: 쿠버네티스에서 이 순서를 만드는 법
> Pod를 지우면 **명단에서 빼기**와 **앱에 끝내라고 알리기**가 동시에 시작돼요. 앱이 먼저 끝나면 502예요. `preStop`에서 잠깐 쉬면 명단이 먼저 바뀌어요([[26-11_Probe와_롤링_업데이트의_연결_처리|26-11 Probe와 롤링 업데이트의 연결 처리]]).
> `terminationGracePeriodSeconds`는 쉬는 시간과 가장 긴 요청을 더한 것보다 길어야 해요. 기본값은 30초예요.

### 4.4 새 Pod는 명단에서 건강해질 때까지 기다려요

반대로 **켤 때**도 틈이 있어요. 쿠버네티스는 새 Pod의 readiness가 통과하면 옛 Pod를 지워요. 그때 ALB는 새 Pod를 아직 확인 중일 수 있어요. 배포가 빠르면 명단에 건강한 대상이 하나도 없는 순간이 와요.

**readiness gate**는 "ALB의 명단에서도 `healthy`일 것"을 준비 조건에 더해요. 네임스페이스에 이름표 하나를 붙이면 컨트롤러가 넣어 줘요. **ip 대상에서만** 돼요. instance 대상에서는 ALB가 Pod를 모르기 때문이에요.

### 4.5 명단이 둘이면 조금씩 옮길 수 있어요

리스너의 규칙은 대상 그룹 여러 개에 **무게**(0에서 999)를 붙여 나눠 보낼 수 있어요. 옛 버전에 90, 새 버전에 10을 주고 300번 물었더니 새 버전이 28번 답했어요.

**빈 명단을 대신해 주지는 않아요.** 새 버전의 명단을 비운 채 다시 300번 물었더니 36번이 503이었어요. 되돌릴 때는 대상을 빼지 말고 **무게를 0으로** 바꿔요.

### 4.6 NLB에서는 앱이 보는 상대가 달라져요

ALB는 새 연결을 맺으니 앱은 늘 ALB의 주소를 봐요. NLB는 **손님의 주소를 그대로 둘 수도** 있어요.

| 대상 그룹 | 손님 주소 보존의 기본값 | 앱이 보는 상대 |
|---|---|---|
| NLB, ip, TCP나 TLS | 꺼짐 | NLB의 사설 주소 |
| NLB, ip, UDP | 켜짐 | 손님 |
| NLB, instance | 켜짐 | 손님 |
| ALB | 없는 기능 | ALB의 사설 주소 |

**보존을 켜면 앱의 보안 그룹도 손님의 주소를 봐요.** NLB에 보안 그룹이 없고 앱이 NLB의 대역만 허락했다면, 상태 확인은 통과하는데 손님만 막혀요. 확인하는 쪽은 NLB이기 때문이에요. NLB에 보안 그룹을 붙이고 앱이 **그 그룹을 허락**하면 둘 다 풀려요.

## 5. 내부 구조

| 부품 | 적힌 것 | 예 |
|---|---|---|
| 리스너 | 받을 포트와 프로토콜 | HTTPS 443 |
| 규칙 | 조건과 갈 곳 | `/bikes/*`는 `shop-tg` |
| 대상 그룹 | 유형, 포트, 상태 확인 방법 | ip, 8080, `GET /health` |
| 대상 | 주소와 포트, 상태 | `10.0.10.87:8080`, `healthy` |

대상 그룹 하나는 로드밸런서 **하나**에만 붙어요. 한 그룹에는 대상을 1,000개까지 적어요(늘려 달라고 할 수 있어요).

컨트롤러는 쿠버네티스의 말을 이 부품으로 옮겨요.

| 쿠버네티스 | AWS |
|---|---|
| `Ingress` | ALB(그룹으로 묶으면 여럿이 하나를 함께 써요) |
| `Ingress`의 경로 | 규칙 |
| 규칙이 가리키는 `Service` | 대상 그룹 |
| Pod의 주소, 또는 노드 | 대상 |
| `type: LoadBalancer`인 `Service` | NLB |

> [!note]- 더 깊이: 보안 그룹도 컨트롤러가 고쳐요
> 컨트롤러는 보안 그룹을 두 종류로 나눠요. 손님을 막는 **앞쪽** 그룹과, 대상에게 "이 그룹에서 온 것은 허락해"라고 적는 **뒤쪽** 그룹이에요.
> 앞쪽 그룹을 직접 지정하면 뒤쪽 규칙을 **자동으로 넣지 않아요.** `manage-backend-security-group-rules: "true"`를 함께 적거나 규칙을 직접 넣어야 해요. 빠뜨리면 모든 대상이 `Target.Timeout`이에요.

## 6. 내부 동작 원리

**대상 하나의 일생**

1. **등록**하면 `initial`이에요. 로드밸런서가 첫 확인을 보내요.
2. 새 대상은 **한 번만 통과하면** `healthy`가 되고 요청을 받아요.
3. 연달아 두 번 실패하면 `unhealthy`가 되고 요청을 못 받아요.
4. 다시 `healthy`가 되려면 연달아 다섯 번 통과해야 해요(ALB의 기본값).
5. **등록을 해제**하면 `draining`이에요. 하던 요청이 끝나거나 지연 시간이 지나면 명단에서 사라져요.

지연 시간이 지났는데도 끝나지 않은 요청은 ALB가 끊고 손님에게 502를 줘요. 오래 걸리는 내려받기가 있으면 지연을 그보다 길게 둬요.

**컨트롤러의 기본값은 달라요.** `Ingress`로 만들면 15초마다 확인하고, 두 번 통과하면 건강, 두 번 실패하면 비정상이에요.

## 7. 시각화

쿠버네티스에서 Pod 하나가 새것으로 바뀌는 순서예요. readiness gate와 `preStop`을 모두 쓴 경우예요.

```mermaid
sequenceDiagram
    participant N as 새 Pod
    participant C as 컨트롤러
    participant A as ALB와 대상 그룹
    participant O as 옛 Pod
    C->>A: 새 Pod의 주소를 등록
    A->>N: GET /health
    N-->>A: 200
    A-->>C: healthy
    Note over N: 이제 준비 끝(Ready)
    Note over O: 삭제 시작, preStop으로 쉼
    C->>A: 옛 Pod의 등록 해제
    A->>N: 새 요청은 이쪽으로
    O-->>A: 하던 요청의 답
    Note over O: 신호를 받고 종료
```

## 8. 실제 데이터 예시

**앱이 `/health`에 404를 줄 때의 명단이에요.** `Description`에 받은 번호가 적혀요.

```json
{
  "Target": { "Id": "10.0.10.87", "Port": 8080 },
  "HealthCheckPort": "traffic-port",
  "TargetHealth": {
    "State": "unhealthy",
    "Reason": "Target.ResponseCodeMismatch",
    "Description": "Health checks failed with these codes: [404]"
  }
}
```

**ALB의 접근 기록은 누가 답했는지 남겨요.** 앞부분만 옮겼어요. 실습 상자가 진짜와 같은 차례로 적은 것이에요.

```text
손님의 주소          대상              걸린 시간(초)       ALB  앱
203.0.113.10:35098  10.0.10.21:30080  0.000 0.001 0.000  200  200
203.0.113.10:56418  10.0.10.87:8080   -1 -1 -1           502  -
```

- 대상이 `10.0.10.21:30080`이면 **노드**까지만 알 수 있어요. 진짜로 답한 Pod는 기록에 없어요. ip 대상이면 Pod의 주소가 남아요.
- 앱의 번호가 `-`이면 앱이 답을 못 준 거예요. 502를 **ALB가** 만들었어요. 앱의 로그에는 이 요청이 없을 수 있어요.

**계산(그냥 껐을 때 몇 개를 잃나)**: 초당 200개가 오고 서버가 4대면 한 대의 몫은 `200 ÷ 4 = 50개`예요. 30초마다 확인해서 두 번 실패해야 빠지면 최대 `30초 × 2 = 60초`예요. 잃는 요청은 최대 `50 × 60 = 3,000개`예요.

## 9. 실제 코드 및 설정 예시

**설정: Pod를 바로 명단에 올리고, 상태 확인과 지연을 정해요.** `Ingress`의 주석이에요. 실행하지 않은 예시예요.

```yaml
metadata:
  annotations:
    alb.ingress.kubernetes.io/scheme: internet-facing   # 기본은 internal
    alb.ingress.kubernetes.io/target-type: ip           # 기본은 instance
    alb.ingress.kubernetes.io/healthcheck-path: /health # 로그인 없는 경로
    alb.ingress.kubernetes.io/target-group-attributes: >-
      deregistration_delay.timeout_seconds=30
```

바꿀 값은 확인할 경로와 지연 시간이에요. 지연은 **가장 오래 걸리는 요청보다** 길게 둬요.

**설정: 켤 때와 끌 때의 틈을 막아요.** 실행하지 않은 예시예요.

```yaml
apiVersion: v1
kind: Namespace
metadata:
  name: shop
  labels:
    elbv2.k8s.aws/pod-readiness-gate-inject: enabled
---
# Deployment의 Pod 부분
spec:
  terminationGracePeriodSeconds: 50     # 15 + 가장 긴 요청 30 + 여유
  containers:
    - name: app
      lifecycle:
        preStop: { sleep: { seconds: 15 } }
```

이름표는 **새로 만드는 Pod**부터 들어요. 이미 있는 Pod는 다시 배포해요.

**설정: ALB는 테라폼으로 만들고, 명단만 쿠버네티스가 고치게 해요.** `TargetGroupBinding`이 이미 있는 대상 그룹에 `Service`의 Pod를 적어요. 실행하지 않은 예시예요.

```yaml
apiVersion: elbv2.k8s.aws/v1beta1
kind: TargetGroupBinding
metadata: { name: shop }
spec:
  serviceRef: { name: shop, port: 80 }
  targetGroupARN: arn:aws:elasticloadbalancing:…   # 만들어 둔 대상 그룹
```

클러스터를 새로 만들어도 ALB와 그 주소가 그대로 남아요.

## 10. 장점과 단점

**ip 대상**

- 좋은 점: 노드를 거치지 않아요. 고른 Pod가 바로 받고, 접근 기록에 Pod가 남아요. readiness gate를 쓸 수 있어요.
- 나쁜 점: Pod마다 VPC의 주소가 필요해요. Pod가 바뀔 때마다 명단도 바뀌니 배포의 순서를 맞춰야 해요.

**instance 대상**

- 좋은 점: Pod가 바뀌어도 명단은 그대로예요. Pod의 주소가 VPC 밖의 것(Overlay)이어도 돼요.
- 나쁜 점: 한 번 더 넘겨요. AZ를 넘어가면 전송 요금도 늘어요([[27-17_네트워크_비용|27-17 네트워크 비용]]). ALB의 "고르게"가 Pod에게는 고르지 않을 수 있어요.

## 11. 관련 기술과 비교

| 유형 | 명단에 적는 것 | 쓰는 로드밸런서 | 고를 때 |
|---|---|---|---|
| instance | EC2의 아이디 | ALB, NLB | EC2에 바로 띄운 앱 |
| ip | 사설 주소 | ALB, NLB | Pod, ECS의 태스크, 회사 서버 |
| lambda | 함수 하나 | ALB | HTTP로 부르는 함수 |
| alb | ALB 하나 | NLB | 고정 주소와 HTTP 규칙이 다 필요할 때 |

쿠버네티스의 `Service`도 같은 일을 하는 명단이에요. 차이는 **누가 확인하나**예요. `Service`는 kubelet의 readiness를 믿고, 대상 그룹은 로드밸런서가 직접 물어봐요([[26-05_Service의_종류|26-05 Service의 종류]]).

## 12. 실제 서비스 적용 사례

- **EKS의 웹 API**: `Ingress` 하나에 ip 대상을 써요. EKS의 모범 사례가 권하는 구성이에요.
- **전용선으로 이어진 이전 기간**: 클라우드의 Pod와 회사의 서버를 각각의 대상 그룹에 적고, 무게를 90 대 10에서 0 대 100으로 옮겨요.
- **블루/그린 배포**: 새 버전을 다른 대상 그룹에 띄워 확인한 뒤 무게를 한 번에 바꿔요. 문제가 있으면 무게만 되돌려요.

## 13. 장애 상황과 해결 방법

### 13.1 배포할 때마다 502가 수십 개 나와요

**상황**: 낮에 배포하면 1분쯤 502가 나오다 멈춰요. 앱의 로그에는 오류가 없어요.

**원인**: 옛 Pod가 신호를 받자마자 꺼졌어요. 대상 그룹은 아직 그 주소를 건강하다고 알고 있어요.

**확인**: 접근 기록에서 502인 줄의 대상 주소를 봐요. 그 주소가 방금 지워진 Pod이고 앱의 번호가 `-`면 이 경우예요.

**임시 해결**: 손님이 적을 때 배포해요. **근본 해결**: `preStop`으로 쉬게 하고 종료 유예를 늘려요. **재발 방지**: 배포하는 동안 계속 요청을 보내는 시험을 배포 과정에 넣어요.

### 13.2 대상은 모두 `healthy`인데 손님만 시간 초과예요

**상황**: NLB의 대상 그룹에서 손님 주소 보존을 켰더니 접속이 안 돼요. 상태 확인은 초록색이에요.

**원인**: 앱의 보안 그룹이 NLB의 대역만 허락해요. 보존을 켠 뒤로 앱에 닿는 패킷의 출발지는 손님의 주소예요.

**확인**: VPC Flow Logs에서 앱의 ENI로 온 `REJECT`를 찾아요. 출발지가 공인 주소면 이 경우예요.

**임시 해결**: 보존을 꺼요. **근본 해결**: NLB에 보안 그룹을 붙이고 앱은 그 그룹을 허락해요. NLB를 만들 때 붙이지 않았다면 새로 만들어야 해요. **재발 방지**: 상태 확인 말고 밖에서 접속하는 감시를 하나 더 둬요.

### 13.3 로그인을 붙인 뒤 대상이 모두 `unhealthy`예요

**상황**: 서비스는 되는데 경보가 계속 울려요. 이유는 `Target.ResponseCodeMismatch`, 번호는 `[302]`예요.

**원인**: 상태 확인이 `/`를 부르는데, 이제 `/`가 로그인 화면으로 보내요. 모두 비정상이라 로드밸런서가 모두에게 보내고 있어요. **진짜로 죽은 서버도 못 거르는** 상태예요.

**확인**: 로드밸런서와 같은 서브넷에서 `curl -i 10.0.10.87:8080/`을 쳐요.

**임시 해결**: 성공 번호에 302를 더해요. **근본 해결**: 로그인이 필요 없는 `/health`를 만들고 그 경로로 확인해요. **재발 방지**: 상태 확인 경로가 200을 주는지 앱의 시험에 넣어요.

## 14. 자주 하는 오해

- **"`unhealthy`면 요청이 안 가요."** 하나라도 건강한 것이 있을 때만이에요. 모두 비정상이면 모두에게 가요.
- **"등록 해제 지연이 300초면 배포가 안전해요."** 로드밸런서가 기다려 주는 시간일 뿐이에요. 앱이 먼저 꺼지면 소용없어요.
- **"ip 대상은 고정 IP라는 뜻이에요."** 명단에 주소로 적는다는 뜻이에요. Pod가 바뀌면 새 주소로 다시 적어요.
- **"무게를 나누면 한쪽이 죽어도 다른 쪽이 받아요."** 규칙이 한 번 고른 명단은 바뀌지 않아요. 빈 명단이면 503이에요.

## 15. 실습

**환경**: [[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]]의 작은 AWS예요. 상태 확인을 5초마다로 줄여서 빨리 보여요. `load`는 새 연결로 여러 번 묻고 누가 답했는지 세요.

**준비: VPC와 앱 두 대를 만들고, 자주 쓸 이름을 정해요.**

```bash
. _examples/27-01/lib.sh; . _examples/27-11/more.sh
up; shop
fast() { echo --health-check-path /health --healthy-threshold-count 2 \
  --health-check-interval-seconds 5 --health-check-timeout-seconds 2; }
```

**명단 만들기: 대상 둘을 적고 리스너에 이으면, 20번을 10번씩 나눠 답해요.**

```bash
aws elbv2 create-load-balancer --name shop-alb \
  --subnets $(of pub-a) $(of pub-c) --security-groups $(of lb-sg) \
  --query 'LoadBalancers[].Type'
aws elbv2 create-target-group --name shop-tg --target-type ip \
  --protocol HTTP --port 8080 --vpc-id $(of shop) $(fast) \
  --query 'TargetGroups[].TargetType'
TG=$(arn group shop-tg)
aws elbv2 register-targets --target-group-arn $TG \
  --targets Id=10.0.10.87 Id=10.0.11.87
health $TG
aws elbv2 create-listener --load-balancer-arn $(arn lb shop-alb) \
  --protocol HTTP --port 80 --query 'Listeners[].Port' \
  --default-actions Type=forward,TargetGroupArn=$TG
sleep 1; health $TG
ALB=$(dns shop-alb); load $ALB 20 0
```

처음에는 `Target.NotInUse`였다가, 리스너를 이은 뒤 `healthy`가 돼요.

**이유 코드: 404를 주는 앱과 꺼진 앱은 이유가 달라요.**

```bash
sick app-a 404; app app-c down; sleep 11; health $TG
sick app-a 200; app app-c up; sleep 11; health $TG
```

**보안 그룹이 막으면: 이유는 `Target.Timeout`이고, 손님은 10초 뒤 504를 받아요.**

```bash
rule() { echo --group-id $(of app-sg) --protocol tcp --port 8080 \
  --source-group $(of lb-sg) --query Return; }
aws ec2 revoke-security-group-ingress $(rule); sleep 14; health $TG
on guest curl -s -o /dev/null -w '%{http_code} %{time_total}\n' $ALB
aws ec2 authorize-security-group-ingress $(rule); sleep 11; health $TG
```

**그냥 끄기: 2초 뒤 앱을 끄면 몇 초 동안 502가 나와요.** 0.1초마다 150번 물어요. 확인하는 때에 따라 5초에서 10초 사이예요.

```bash
(sleep 2; app app-a down) & load $ALB 150 0.1; wait
app app-a up; sleep 11
```

**먼저 빼기: 명단에서 빼고 3초 뒤에 끄면 하나도 잃지 않아요.**

```bash
off() { aws elbv2 deregister-targets --target-group-arn $TG --targets Id=$1; }
add() { aws elbv2 register-targets --target-group-arn $TG --targets Id=$1; }
(sleep 2; off 10.0.10.87; sleep 3; app app-a down) & load $ALB 150 0.1; wait
app app-a up; add 10.0.10.87; sleep 2
```

**하던 요청: 3초 걸리는 일은 앱을 1초 뒤에 끄면 502, 4초 뒤에 끄면 200이에요.**

```bash
off 10.0.11.87
for later in 1 4; do
  on guest curl -s -o /dev/null -w '%{http_code}\n' $ALB/sleep/3 &
  sleep 0.5; off 10.0.10.87; sleep $later; app app-a down; wait
  app app-a up; add 10.0.10.87; sleep 2
done
```

**두 버전: 90 대 10으로 나누고, 새 버전의 명단을 비우면 10%가 503이에요.**

```bash
aws elbv2 create-target-group --name shop-new --target-type ip \
  --protocol HTTP --port 8080 --vpc-id $(of shop) $(fast) \
  --query 'TargetGroups[].TargetType'
NEW=$(arn group shop-new)
aws elbv2 register-targets --target-group-arn $NEW --targets Id=10.0.11.87
A="{TargetGroupArn=$TG,Weight=90}"; B="{TargetGroupArn=$NEW,Weight=10}"
aws elbv2 modify-listener --listener-arn $(arn listener shop-alb) \
  --default-actions "Type=forward,ForwardConfig={TargetGroups=[$A,$B]}" \
  --query 'Listeners[].Port'
sleep 1; load $ALB 300 0
aws elbv2 deregister-targets --target-group-arn $NEW --targets Id=10.0.11.87
sleep 1; load $ALB 300 0
```

**노드를 적으면: ALB는 `node-a`로만 보내는데, 절반은 다른 AZ의 `app-c`가 답해요.** 앱이 보는 상대도 노드의 주소예요.

```bash
VM=$(node node-a app-a 10.0.10.21 30080 10.0.10.87:8080 10.0.11.87:8080)
SG=$(of app-sg)
aws ec2 authorize-security-group-ingress --group-id $SG --query Return \
  --protocol tcp --port 30080 --source-group $(of lb-sg)
aws ec2 authorize-security-group-ingress --group-id $SG --query Return \
  --protocol tcp --port 8080 --source-group $SG
aws elbv2 create-target-group --name node-tg --target-type instance \
  --protocol HTTP --port 30080 --vpc-id $(of shop) $(fast) \
  --query 'TargetGroups[].TargetType'
NODE=$(arn group node-tg)
aws elbv2 register-targets --target-group-arn $NODE --targets Id=$VM
aws elbv2 modify-listener --listener-arn $(arn listener shop-alb) \
  --default-actions Type=forward,TargetGroupArn=$NODE \
  --query 'Listeners[].Port'
sleep 1; on guest curl -s $ALB; load $ALB 20 0
alb_log shop-alb | tail -1 | cut -d' ' -f4,5
```

**손님 주소 보존: 켜면 상태는 `healthy`인데 손님만 막혀요.** 보안 그룹 없는 NLB와, NLB의 대역만 허락한 앱이에요.

```bash
aws ec2 authorize-security-group-ingress --group-id $SG --query Return \
  --protocol tcp --port 8080 --cidr 10.0.0.0/23
aws elbv2 create-load-balancer --name shop-nlb --type network \
  --subnets $(of pub-a) $(of pub-c) --query 'LoadBalancers[].Type'
aws elbv2 create-target-group --name nlb-tg --target-type ip \
  --protocol TCP --port 8080 --vpc-id $(of shop) \
  --query 'TargetGroups[].TargetType'
T4=$(arn group nlb-tg)
aws elbv2 register-targets --target-group-arn $T4 --targets Id=10.0.10.87
aws elbv2 create-listener --load-balancer-arn $(arn lb shop-nlb) \
  --protocol TCP --port 80 --query 'Listeners[].Port' \
  --default-actions Type=forward,TargetGroupArn=$T4
sleep 1; NLB=$(dns shop-nlb); on guest curl -s -m 2 $NLB
aws elbv2 modify-target-group-attributes --target-group-arn $T4 \
  --attributes Key=preserve_client_ip.enabled,Value=true \
  --query 'Attributes[0].Value'
sleep 1; clear_logs; on guest curl -s -m 2 $NLB; why; health $T4
```

**정리**: `down`

작은 AWS의 로드밸런서는 흉내예요. 진짜는 명단이 바뀐 것이 퍼지는 데 시간이 더 걸려서, 빼고 바로 끄면 안 돼요.

## 16. 핵심 요약

- 대상 그룹은 보낼 곳과 그 상태를 적은 명단이고, 유형은 만든 뒤 못 바꿔요.
- instance는 노드까지, ip는 Pod까지 바로 가요. 컨트롤러의 기본은 instance예요.
- `Target.Timeout`은 막힘, `FailedHealthChecks`는 꺼짐, `ResponseCodeMismatch`는 경로예요.
- 끌 때는 명단에서 빼기, 하던 일 마치기, 끄기 순서예요.
- 켤 때는 readiness gate로 명단에서 건강해질 때까지 기다려요.
- 무게를 준 명단이 비면 503이에요. 다른 명단이 대신 받지 않아요.

**실무에서 특히**: 배포하는 동안 요청을 계속 보내 보고, 502가 0인지 확인해요.
**면접에서 특히**: ip와 instance의 길, 무중단으로 빼는 순서를 그려서 말해요.
**장애 분석에서 특히**: 이유 코드와 접근 기록의 대상 주소부터 봐요.

## 17. 이해도 검증

1. **(객관식)** 대상 그룹의 유형이 instance일 때 쿠버네티스에서 요청이 지나는 길은? ① ALB에서 Pod로 바로 ② ALB, 노드의 NodePort, Pod ③ ALB, CoreDNS, Pod ④ ALB, 컨트롤러, Pod
2. **(단답형)** 상태의 이유가 `Target.Timeout`일 때 가장 먼저 볼 것 두 가지는요?
3. **(단답형)** 등록을 해제한 대상이 하던 요청을 마치는 동안의 상태 이름은요?
4. **(계산)** 초당 120개가 서버 3대에 고르게 와요. 15초마다 확인해서 두 번 실패하면 빠져요. 한 대를 그냥 끄면 최대 몇 개를 잃나요?
5. **(계산)** `preStop`이 15초이고 가장 긴 요청이 20초예요. 종료 유예는 최소 몇 초보다 길어야 하나요?
6. **(서술형)** 대상이 모두 `unhealthy`인데 서비스가 되는 까닭과, 그래도 고쳐야 하는 까닭을 설명해 보세요.
7. **(동작 원리)** readiness gate가 instance 대상에서는 왜 안 되나요?
8. **(장애 분석)** NLB의 대상은 `healthy`인데 밖에서만 시간 초과예요. 어떤 설정들을 어떤 순서로 보나요?
9. **(설계)** 새 버전을 5%, 50%, 100%로 옮기려고 해요. 대상 그룹과 규칙을 어떻게 두고, 문제가 생기면 무엇을 바꾸나요?

> [!success]- 정답과 해설
> 1. **instance의 길**: ALB, 노드의 NodePort, Pod의 차례예요. 노드가 받은 뒤 Pod를 골라 다시 넘겨요.
> 2. **대답이 없을 때**: 대상의 보안 그룹과 서브넷의 네트워크 ACL이에요. 둘 다 열려 있으면 앱이 너무 바쁜지 봐요.
> 3. **빼는 중인 상태**: `draining`이에요.
> 4. **잃는 요청**: 한 대의 몫은 `120 ÷ 3 = 40개`, 시간은 최대 `15 × 2 = 30초`예요. 그래서 최대 1,200개예요.
> 5. **종료 유예**: `15 + 20 = 35초`보다 길게 둬요. 기본값 30초면 마지막 요청이 잘려요.
> 6. **모두 비정상일 때**: 로드밸런서가 모두에게 보내기 때문에 앱이 멀쩡하면 돼요. 하지만 진짜로 죽은 서버도 함께 요청을 받아요. 거르는 기능이 꺼진 것과 같아요.
> 7. **Pod를 모르는 명단**: 명단에 적힌 것이 노드라서, 어느 Pod가 건강한지 ALB가 말해 줄 수 없어요.
> 8. **손님만 막힐 때**: 손님 주소 보존이 켜져 있는지, NLB에 보안 그룹이 있는지, 앱의 보안 그룹이 누구를 허락하는지 봐요. 보존이 켜졌고 NLB의 보안 그룹이 없으면 손님의 주소가 허락돼야 해요.
> 9. **조금씩 옮기기**: 버전마다 대상 그룹을 하나씩 두고, 한 규칙에서 무게를 95 대 5, 50 대 50, 0 대 100으로 바꿔요. 문제가 생기면 대상을 빼지 말고 무게를 되돌려요. 로그인한 손님이 두 버전을 오가면 곤란하면 대상 그룹 고정(stickiness)을 켜요.

## 18. 예상 기술 면접 질문

**Q1. EKS에서 ALB의 대상 유형으로 ip와 instance 중 무엇을 고르나요?**

- 답변: 보통 ip예요. ALB가 Pod에 바로 보내서 노드를 한 번 더 거치지 않고, 다른 AZ로 넘어가는 일도 줄어요. ALB가 Pod마다 상태를 알기 때문에 readiness gate로 배포를 안전하게 할 수 있어요. 대신 Pod가 VPC의 주소를 써야 해서 서브넷의 주소를 넉넉히 잡아야 해요. Overlay 망을 쓰는 클러스터라면 instance를 써요.
- 꼬리 질문: 컨트롤러의 기본값은 무엇인가요? (instance예요. 주석으로 ip를 적어야 해요.)

**Q2. 배포할 때 502가 나요. 원인과 해결을 말해 보세요.**

- 답변: 옛 서버가 꺼진 것을 로드밸런서가 늦게 알기 때문이에요. 접근 기록에서 502의 대상이 방금 지운 Pod인지 확인해요. 해결은 순서예요. 명단에서 먼저 빼고, 그 소식이 퍼질 만큼 `preStop`으로 쉬고, 하던 요청을 마친 뒤 끝내요. 종료 유예는 그 둘을 더한 것보다 길게 둬요. 새 Pod 쪽은 readiness gate로 명단에서 건강해진 다음에 옛 Pod를 지우게 해요.
- 꼬리 질문: 등록 해제 지연을 늘리면 되지 않나요? (그건 로드밸런서가 기다리는 시간이에요. 앱이 먼저 꺼지면 도움이 안 돼요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 이유 코드 셋, 502와 503과 504, 무게, 노드를 거치는 길, 손님 주소 보존은 작은 AWS에서 직접 봤어요. 컨트롤러와 readiness gate, 기본값들은 문서로 확인했어요. **진짜 계정에서는 실행하지 않았어요.** 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [AWS: ALB의 대상 그룹](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/load-balancer-target-groups.html): 유형, 적을 수 있는 주소, 등록 해제 지연
- [AWS: ALB의 상태 확인](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/target-group-health-checks.html): 기본값, 상태와 이유 코드, 모두 비정상일 때
- [AWS: ALB 문제 해결](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/load-balancer-troubleshooting.html): 502, 503, 504의 원인
- [AWS: 규칙의 동작](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/rule-action-types.html): 무게와 빈 대상 그룹
- [AWS: ALB의 접근 기록](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/load-balancer-access-logs.html): 각 칸의 뜻
- [AWS: ALB의 한도](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/load-balancer-limits.html): 대상 수, 대상 그룹마다 로드밸런서 하나
- [AWS: NLB 대상 그룹의 속성](https://docs.aws.amazon.com/elasticloadbalancing/latest/network/edit-target-group-attributes.html): 손님 주소 보존의 기본값
- [AWS: NLB의 대상 등록](https://docs.aws.amazon.com/elasticloadbalancing/latest/network/target-group-register-targets.html): 대상의 보안 그룹에 넣을 규칙
- [Amazon EKS 모범 사례: 로드 밸런싱](https://docs.aws.amazon.com/eks/latest/best-practices/load-balancing.html): ip 권장, 무중단 배포
- [AWS Load Balancer Controller: 동작 방식](https://kubernetes-sigs.github.io/aws-load-balancer-controller/latest/how-it-works/): 만들어지는 것과 두 방식
- [AWS Load Balancer Controller: Ingress 주석](https://kubernetes-sigs.github.io/aws-load-balancer-controller/latest/guide/ingress/annotations/): 기본값
- [AWS Load Balancer Controller: Pod readiness gate](https://kubernetes-sigs.github.io/aws-load-balancer-controller/latest/deploy/pod_readiness_gate/): 이름표와 ip 조건
- [AWS Load Balancer Controller: 보안 그룹](https://kubernetes-sigs.github.io/aws-load-balancer-controller/latest/deploy/security_groups/): 앞쪽과 뒤쪽 그룹
- [AWS Load Balancer Controller: TargetGroupBinding](https://kubernetes-sigs.github.io/aws-load-balancer-controller/latest/guide/targetgroupbinding/targetgroupbinding/): 이미 있는 대상 그룹에 잇기
