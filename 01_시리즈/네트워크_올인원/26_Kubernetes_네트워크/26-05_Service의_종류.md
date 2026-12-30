---
id: "26-05"
title: "Service의 종류"
part: "26 Kubernetes 네트워크"
status: 초안
verified: 2026-12-25
lab: "k3s v1.37.4(Kubernetes 1.37), Flannel, kube-proxy iptables 모드, 커널 6.18"
tags: [network]
aliases: [Service, ClusterIP, NodePort, LoadBalancer, ExternalName, Headless, EndpointSlice, targetPort, selector]
---

# 26-05. Service의 종류

**배포할 때마다 Pod의 주소가 모두 바뀌어요. 그런데 부르는 쪽은 왜 아무것도 안 고쳐도 될까요?**

> **한 문장 답**: Pod 앞에 **안 바뀌는 이름과 주소**를 하나 두고, 거기로 온 연결을 지금 살아 있는 Pod에게 넘겨요.

![[네트워크_26-05_대표.svg]]

**기억할 세 줄**

1. Service는 프로그램이 아니라 **노드마다 적힌 규칙**이에요. 그 주소를 가진 기계는 없어요.
2. 나누는 단위는 **요청이 아니라 연결**이에요. 연결 하나를 계속 쓰면 Pod 하나만 일해요.
3. `Connection refused`가 나오면 `kubectl get endpointslices`부터 봐요. 비어 있으면 이름표가 틀린 것이에요.

## 0. 학습 정보

- **목표**
  - 종류마다 누가 부를 수 있고 DNS가 무엇을 답하는지 구분해요.
  - 연결을 다시 쓸 때 한 Pod에 몰리는 것을 직접 봐요.
  - 이름표, 포트가 틀렸을 때를 구분해서 고쳐요.
- **선행 지식**: [[07-02_NAPT와_NAT_테이블|07-02 NAPT와 NAT 테이블]], [[20-03_L4와_L7_로드밸런서|20-03 L4와 L7 로드밸런서]], [[26-01_Kubernetes_네트워크_모델|26-01 Kubernetes 네트워크 모델]]
- **난이도**: 보통
- **관련 장**: [[12-09_HTTP_연결_관리|12-09 HTTP 연결 관리]], [[18-08_HTTP_커넥션_풀|18-08 HTTP 커넥션 풀]], [[26-06_kube-proxy의_동작_방식|26-06 kube-proxy의 동작 방식]], [[26-07_CoreDNS와_서비스_탐색|26-07 CoreDNS와 서비스 탐색]], [[26-10_트래픽_정책과_클라이언트_IP|26-10 트래픽 정책과 클라이언트 IP]], [[27-11_ALB와_NLB의_Target_Group|27-11 ALB와 NLB의 Target Group]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| ClusterIP와 이름 | 3 | 5 | 5 | 5 | 5 |
| NodePort와 LoadBalancer | 2 | 4 | 5 | 5 | 4 |
| Headless와 ExternalName | 3 | 4 | 4 | 4 | 4 |
| 연결 단위로 나누는 것 | 4 | 5 | 4 | 4 | 5 |
| EndpointSlice | 2 | 4 | 5 | 3 | 5 |

## 1. 한 문장 정의

- **Service**는 같은 이름표를 단 Pod들을 이름 하나, 주소 하나로 부르게 해 주는 것이에요.
- **EndpointSlice**는 그 서비스가 지금 넘길 수 있는 Pod의 주소와 포트를 적은 목록이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 회사의 대표 번호
> 상담원이 바뀌어도 대표 번호는 그대로예요. 걸면 지금 자리에 있는 상담원에게 이어져요. 통화 중에는 같은 상담원과 이야기해요.

**비유와 다른 점**: 대표 번호에는 교환기가 있지만, Service에는 가운데 기계가 없어요. **부르는 쪽의 노드가** 스스로 받는 사람을 골라 주소를 바꿔 써요.

## 3. 등장 배경

Pod은 자주 사라지고 새로 생겨요. 주소를 설정 파일에 적어 두면 배포할 때마다 고쳐야 해요.

로드밸런서를 서비스마다 하나씩 두는 방법도 있어요. 하지만 서비스가 수십 개면 비용과 관리가 커요. 그래서 모든 노드가 **나눠서 로드밸런서 노릇을** 하게 했어요.

## 4. 핵심 개념

### 4.1 ClusterIP는 어디에도 없는 주소예요

대여 서비스의 주소 `10.43.103.21`을 노드의 카드에서 찾아봤더니 **0줄**이었어요. `ping`에도 답이 없어요. 그런데 80번 포트로 부르면 답이 와요.

노드에는 "이 주소의 80번으로 가는 연결은 이 Pod들 가운데 하나로 바꿔요"라는 규칙만 있어요. 적힌 포트가 아니면 아무도 안 받아요. 규칙이 어떻게 생겼는지는 [[26-06_kube-proxy의_동작_방식|26-06 kube-proxy의 동작 방식]]에서 봐요.

**언제 헷갈리나**: "`ping`이 안 되니 서비스가 죽었어요"는 틀린 진단이에요. 포트로 불러 봐요.

### 4.2 나누는 단위는 연결이에요

정산에서 대여를 서른 번 불렀어요. 색마다 다른 Pod이에요.

![[네트워크_26-05_연결.svg]]

Pod은 **연결을 맺는 순간** 한 번 골라요. 그 뒤로는 같은 연결의 모든 패킷이 그 Pod으로 가요.

HTTP 클라이언트의 연결 풀, gRPC, DB 연결처럼 **오래 쓰는 연결**에서는 이런 일이 생겨요.

- Pod을 셋에서 여섯으로 늘려도 새 Pod은 한가해요. 이미 맺은 연결이 옮겨 가지 않아요.
- 부르는 쪽이 적으면 한쪽으로 몰려요.

고치는 방법은 연결의 **수명을 정하는 것**(예: 5분)이나, 요청마다 나누는 L7 프록시([[20-03_L4와_L7_로드밸런서|20-03 L4와 L7 로드밸런서]])예요.

새 연결도 순서대로가 아니라 **무작위**로 골라요. 그래서 10, 15, 5처럼 고르지 않아요. 많이 부르면 비슷해져요.

### 4.3 넓은 종류는 좁은 종류를 품어요

![[네트워크_26-05_포함.svg]]

| 종류 | 부르는 주소 | 쓰는 때 |
|---|---|---|
| ClusterIP (기본값) | `bikes` 또는 `10.43.x.x` | 클러스터 안의 서비스끼리 |
| NodePort | 아무 노드의 `30000`부터 `32767` | 시험, 회사의 로드밸런서를 앞에 둘 때 |
| LoadBalancer | 클라우드가 준 주소 | 인터넷이나 VPC에 내놓을 때 |

NodePort는 **모든 노드**가 열어요. 대여 Pod이 없는 노드로 불러도 다른 노드의 Pod으로 넘겨줘요.

LoadBalancer는 "로드밸런서를 하나 만들어 줘요"라는 **부탁**이에요. 들어줄 클라우드가 없는 이 실습에서는 계속 기다리고 있어요. 그 안의 NodePort는 이미 돼요.

```text
NAME       TYPE           CLUSTER-IP     EXTERNAL-IP   PORT(S)
bikes-lb   LoadBalancer   10.43.105.47   <pending>     80:30145/TCP
```

### 4.4 종류에 따라 DNS의 답이 달라요

![[네트워크_26-05_DNS_답.svg]]

**Headless**(`clusterIP: None`)는 서비스의 주소를 안 만들고 Pod의 주소를 모두 알려 줘요. 고르는 일은 **부르는 쪽의 몫**이에요. Kafka나 Redis Cluster처럼 상대를 콕 집어 불러야 하는 것에 써요.

**ExternalName**은 바깥 이름의 별명(CNAME)이에요. 패킷에는 아무 일도 안 해요.

두 가지에서 자주 틀려요.

- Headless에는 **포트를 바꿔 주는 것이 없어요.** `port: 80`, `targetPort: 8080`이라고 적어도 Pod의 8080으로 직접 불러야 해요. 80으로 부르면 `Connection refused`예요.
- ExternalName으로 HTTPS를 부르면 부른 이름은 `partner`인데 인증서에는 `api.partner.example`이라고 적혀 있어서 **인증서 오류**가 나요.

### 4.5 뒤의 목록은 EndpointSlice에 있어요

서비스는 이름표(`selector`)로 Pod을 찾아요. 찾은 결과가 EndpointSlice예요.

```text
$ kubectl get endpointslices -l kubernetes.io/service-name=bikes
NAME          PORTS   ENDPOINTS
bikes-mdwpk   8080    10.42.0.4,10.42.1.3,10.42.1.2
```

준비되지 않은 Pod은 목록에 `ready: false`로 남고 새 연결을 안 받아요([[26-11_Probe와_롤링_업데이트의_연결_처리|26-11 Probe와 롤링 업데이트의 연결 처리]]).

**목록을 손으로 적을 수도 있어요.** 이름표가 없는 서비스를 만들고 회사 서버의 주소를 적었더니, `http://office/`가 클러스터 밖의 서버에 닿았어요. DB를 옮기는 동안 앱의 설정을 안 바꾸고 싶을 때 써요.

### 4.6 같은 거절이어도 자리가 달라요

![[네트워크_26-05_두_거절.svg]]

앱의 오류로는 구분할 수 없어요. 목록을 보면 바로 갈려요.

| 서비스 | 틀린 것 | EndpointSlice |
|---|---|---|
| `typo` | `selector: app: bike` | 비어 있어요 |
| `wrongport` | `targetPort: 8081` | Pod 셋이 있는데 포트가 8081 |

> [!note]- 더 깊이: 노드가 거절하는 방법과, 안 거절하는 클러스터
> 목록이 빈 서비스에는 kube-proxy가 "거절해요"라는 규칙을 넣어요. 노드가 ICMP로 `port unreachable`을 보내고, 앱은 그것을 `Connection refused`로 받아요.
>
> 그런데 그 규칙보다 **먼저 통과시키는 규칙**이 있으면 거절을 못 해요. k3s가 덤으로 넣는 NetworkPolicy 담당을 켰더니 그랬어요. 패킷이 클러스터 밖의 기본 길로 나가 버려서, 거절이 아니라 엉뚱한 답이나 시간 초과가 됐어요. 그래서 이 실습은 그 담당을 껐어요.
>
> 증상이 시간 초과여도 목록부터 보는 까닭이에요.

## 5. 내부 구조

서비스 하나가 켜지면 여러 곳이 함께 움직여요.

| 누가 | 무엇을 |
|---|---|
| API 서버 | 서비스 전용 대역(`10.43.0.0/16`)에서 주소를 하나 골라 줘요 |
| 컨트롤 플레인 | 이름표가 맞는 Pod을 찾아 EndpointSlice를 적어요. 하나에 100개까지 넣고 넘치면 더 만들어요 |
| CoreDNS | 이름을 물으면 서비스의 주소를 답해요 |
| 노드마다의 kube-proxy | 목록이 바뀔 때마다 노드의 규칙을 고쳐요 |

옛 API인 `Endpoints`는 1.33부터 쓰지 말라고 해요. 1,000개까지만 담기고, `kubectl get endpoints`에 경고가 나와요.

## 6. 내부 동작 원리

정산이 `http://bikes/`를 부를 때예요.

1. CoreDNS가 `10.43.103.21`을 알려 줘요.
2. 정산이 그 주소의 80번으로 SYN을 보내요.
3. 정산이 있는 **노드의 규칙**이 Pod 하나를 고르고, 받는 주소를 `10.42.1.2:8080`으로 바꿔요.
4. 연결 추적([[07-03_연결_추적|07-03 연결 추적]])이 이 짝을 기억해요.
5. 답이 돌아오면 보낸 주소를 다시 `10.43.103.21:80`으로 되돌려요. 정산은 Pod의 주소를 끝까지 몰라요.

대여 앱에는 정산 Pod의 진짜 주소가 보여요. 받는 주소만 바꾸기 때문이에요. NodePort에서는 달라져요([[26-10_트래픽_정책과_클라이언트_IP|26-10 트래픽 정책과 클라이언트 IP]]).

## 7. 시각화

어떤 것을 쓸지 고르는 순서예요.

```mermaid
flowchart TB
    A{"부르는 대상이<br>클러스터 밖에 있나요?"} -->|"네"| B{"이름이 있나요?"}
    B -->|"네"| B1["ExternalName<br>HTTPS면 진짜 이름으로"]
    B -->|"주소만 있어요"| B2["이름표 없는 서비스<br>EndpointSlice를 손으로"]
    A -->|"아니요"| C{"Pod을 하나씩<br>골라 불러야 하나요?"}
    C -->|"네"| C1["Headless"]
    C -->|"아니요"| D{"클러스터 밖에서<br>부르나요?"}
    D -->|"아니요"| D1["ClusterIP"]
    D -->|"네, HTTP"| D2["Ingress나 Gateway<br>뒤에 ClusterIP"]
    D -->|"네, 그 밖의 TCP"| D3["LoadBalancer"]
```

## 8. 실제 데이터 예시

이름표가 틀린 서비스를 부를 때 노드 1에서 뜬 것이에요. 거절한 것은 **노드**(`10.42.0.1`)예요.

```text
10.42.0.4.45602 > 10.43.49.178.80: Flags [S]
10.42.0.1 > 10.42.0.4: ICMP 10.43.49.178 tcp port 80 unreachable
```

포트가 틀린 서비스예요. 스위치에서 볼 때는 이미 **Pod의 주소와 8081로 바뀌어** 있고, RST로 돌아와요.

```text
10.42.0.4.59766 > 10.42.1.3.8081: Flags [S]
10.43.92.96.80 > 10.42.0.4.59766: Flags [R.]
```

## 9. 실제 코드 및 설정 예시

**설정: 가장 흔한 서비스예요.** `selector`는 Pod의 이름표와 글자까지 같아야 하고, `targetPort`는 앱이 여는 포트예요.

```yaml
apiVersion: v1
kind: Service
metadata: { name: bikes }
spec:
  selector: { app: bikes }
  ports:
    - port: 80            # 부르는 쪽이 쓰는 포트
      targetPort: 8080    # 앱이 여는 포트
```

**설정: 클러스터 밖의 서버를 안의 이름으로 불러요.** `addresses`를 진짜 주소로 바꿔요. 서비스 쪽에는 `selector`를 적지 않아요.

```yaml
apiVersion: discovery.k8s.io/v1
kind: EndpointSlice
metadata: { name: office-1, labels: { kubernetes.io/service-name: office } }
addressType: IPv4
ports: [{ port: 8000 }]
endpoints: [{ addresses: ["172.28.89.100"] }]
```

**명령: 서비스가 안 될 때 차례로 봐요.** 이름을 바꿔요.

```bash
kubectl get endpointslices -l kubernetes.io/service-name=bikes   # 비었나요
kubectl get pods -l app=bikes -o wide         # 이름표가 맞는지, READY인지
kubectl get svc bikes -o wide                 # 포트와 selector
```

**설정: Java에서 연결의 수명을 정해요.** 오래된 연결을 버리고 새로 맺어야 늘어난 Pod에도 나뉘어요. JDK의 `HttpClient`는 쉬는 연결을 닫는 시간만 정할 수 있어서, 수명이 필요하면 Apache HttpClient 5를 써요.

```java
var pool = PoolingHttpClientConnectionManagerBuilder.create()
    .setDefaultConnectionConfig(ConnectionConfig.custom()
        .setTimeToLive(TimeValue.ofMinutes(5)).build())
    .build();
```

## 10. 장점과 단점

| 좋은 점 | 나쁜 점 |
|---|---|
| 배포해도 부르는 쪽은 그대로예요 | 요청이 아니라 연결로 나눠서 몰릴 수 있어요 |
| 가운데 기계가 없어서 고장 날 것이 적어요 | 누가 어디로 갔는지 기록이 안 남아요 |
| 준비 안 된 Pod을 빼 줘요 | 느린 Pod은 안 빼 줘요. 다시 시도도 안 해요 |

## 11. 관련 기술과 비교

| | Service | Nginx 같은 프록시 | 서비스 메시 |
|---|---|---|---|
| 나누는 단위 | 연결 | 요청 | 요청 |
| 고르는 방법 | 무작위 | 순서, 적은 연결, 가중치 | 여러 가지 |
| 연결을 끊고 다시 맺나 | 아니요 | 네 | 네 |
| 다시 시도, 타임아웃 | 없어요 | 있어요 | 있어요 |
| 보는 것 | 주소와 포트 | HTTP까지 | HTTP와 신원까지 |

## 12. 실제 서비스 적용 사례

- **EKS에서 밖에 내놓기**: AWS Load Balancer Controller를 쓰면 `LoadBalancer`가 NLB를 만들어요. Pod의 주소로 바로 보내게(IP 대상) 하면 NodePort를 안 거쳐요([[27-11_ALB와_NLB의_Target_Group|27-11 ALB와 NLB의 Target Group]]). HTTP라면 서비스마다 NLB를 만들지 않고 Ingress 하나로 모아요([[26-08_Ingress와_Gateway_API|26-08 Ingress와 Gateway API]]).
- **StatefulSet의 이름**: Headless와 함께 쓰면 `kafka-0.kafka`처럼 Pod마다 이름이 생겨요.
- **같은 가용 영역 먼저**: `trafficDistribution: PreferSameZone`을 적으면 같은 영역의 Pod을 먼저 골라요. 영역 사이의 요금([[27-17_네트워크_비용|27-17 네트워크 비용]])이 줄어요.

## 13. 장애 상황과 해결 방법

### 13.1 새로 만든 서비스가 Connection refused예요

**상황**: Pod은 `Running`이고 Pod의 주소로 부르면 돼요. 서비스 이름으로만 안 돼요.

**원인**: 배포 파일의 이름표는 `app: bikes`인데 서비스에는 `app: bike`라고 적었어요.

**확인**: `kubectl get endpointslices`가 비어 있어요. 차 있다면 `targetPort`와 앱이 연 포트를 견줘요.

**임시 해결**: `selector`를 고쳐요. 1, 2초 안에 돼요. **근본 해결**: 이름표를 한 곳에서 정해 두 파일이 함께 쓰게 해요(Helm, Kustomize). **재발 방지**: 배포한 뒤 EndpointSlice가 비어 있지 않은지 자동으로 봐요.

### 13.2 Pod을 두 배로 늘렸는데 옛 Pod만 바빠요

**상황**: 대여를 3개에서 6개로 늘렸어요. 새 셋은 CPU가 2%예요.

**원인**: 부르는 쪽이 HTTP 연결 풀을 써요. 연결은 이미 옛 Pod들과 맺어져 있어요.

**확인**: 새 Pod에서 `ss -tn`을 보면 연결이 거의 없어요. 부르는 쪽을 다시 켜면 고르게 나뉘어요.

**임시 해결**: 부르는 쪽을 차례로 다시 켜요. **근본 해결**: 연결의 수명을 5분쯤으로 정해요. gRPC라면 요청마다 나누는 프록시를 두거나 Headless와 클라이언트의 나누기를 써요. **재발 방지**: 부하 시험에 "도중에 Pod 늘리기"를 넣어요.

### 13.3 앱이 켜지다 "tcp://10.43…"을 숫자로 못 바꿔서 죽어요

**상황**: 어제까지 되던 앱이 다시 켜지면서 `REDIS_PORT` 값을 숫자로 못 바꾼다고 해요. 설정은 안 바꿨어요.

**원인**: 누가 `redis`라는 서비스를 만들었어요. 쿠버네티스는 같은 네임스페이스의 서비스마다 환경 변수를 넣어 줘요. `REDIS_PORT`에 `tcp://10.43.0.9:6379`가 들어가 앱의 기본값을 덮었어요.

**확인**: `kubectl exec web -- env | grep REDIS`예요. 이 실습에서도 `BIKES_PORT=tcp://10.43.116.40:80`이 들어 있어요.

**임시 해결**: 앱의 배포 파일에 `REDIS_PORT`를 직접 적어요. **근본 해결**: Pod에 `enableServiceLinks: false`를 적어요. **재발 방지**: 앱의 환경 변수에 `SHOP_REDIS_PORT`처럼 앞말을 붙여요.

## 14. 자주 하는 오해

- **"Service는 요청을 고르게 나눠요."** 연결을 무작위로 나눠요.
- **"Service는 Pod으로 떠 있어요."** 규칙일 뿐이에요. `kubectl get pods`에 없어요.
- **"LoadBalancer를 쓰면 NodePort가 필요 없어요."** 기본으로 함께 만들어져요. 로드밸런서가 Pod으로 바로 보내면 `allocateLoadBalancerNodePorts: false`로 끌 수 있어요.
- **"`sessionAffinity`를 켜면 로그인이 유지돼요."** 부르는 쪽의 IP로 묶어요. 앞에 프록시가 있으면 모두 한 IP로 보여서 한 Pod에 몰려요. 켜고 서른 번 불렀더니 한 Pod이 서른 번 답했어요.
- **"서비스가 죽은 Pod을 바로 알아채요."** 상태 검사(readiness)가 실패로 바뀌고 규칙이 고쳐질 때까지는 계속 보내요.

## 15. 실습

**환경**: [[26-01_Kubernetes_네트워크_모델|26-01 Kubernetes 네트워크 모델]]의 클러스터예요. `ask`는 정산에서 여러 번 불러 답한 Pod을 세고, `look`은 DNS의 답을, `slice`는 뒤의 목록을 봐요.

**준비: 종류마다 서비스를 하나씩 올려요.** `bikes-lb`는 `<pending>`이에요.

```bash
cd _examples/26-05 && . ./more.sh
up /ex/26-01/bikes.yaml /ex/26-05/services.yaml; k get svc
```

**연결마다 나누기: 새 연결이면 셋이, 연결 하나면 한 Pod이 서른 번 답해요.**

```bash
ask bikes 30 new; ask bikes 30 keep
```

**DNS의 답 견주기: 주소 하나, 주소 셋, 별명이에요.**

```bash
for s in bikes bikes-each partner; do look $s; done
call pay http://bikes-each:8080/; call pay http://bikes-each/
```

**클러스터 밖에서 부르기: 두 노드의 30080은 되고 ClusterIP는 안 돼요.**

```bash
for n in 11 12; do guest curl -s http://172.28.89.$n:30080/; done
guest curl -sS -m 2 http://$(k get svc bikes -o jsonpath='{.spec.clusterIP}')/
```

**밖의 서버를 안의 이름으로: 회사 서버의 글이 와요.**

```bash
office; sleep 1; slice office; call pay http://office/
```

**틀린 서비스 둘: 거절은 같고 목록이 달라요.**

```bash
k apply -f /ex/26-05/broken.yaml; sleep 2
for s in typo wrongport; do call pay http://$s/; slice $s; done
```

**배포해도 그대로: 뒤의 주소만 바뀌어요.**

```bash
k get svc bikes; slice bikes
k rollout restart deploy bikes; k rollout status deploy bikes; sleep 3
k get svc bikes; slice bikes; k exec pay -- env | grep ^BIKES_PORT=
```

**정리**: `down`

## 16. 핵심 요약

- Service는 안 바뀌는 이름과 주소이고, 실제 일은 노드마다의 규칙이 해요.
- ClusterIP는 안에서, NodePort는 노드로, LoadBalancer는 클라우드의 로드밸런서로 불러요.
- Headless는 Pod의 주소를 모두 알려 주고 포트도 안 바꿔요. ExternalName은 별명이에요.
- 실무에서 특히: 오래 쓰는 연결에는 수명을 정해요.
- 면접에서 특히: 연결 단위의 L4 나누기라는 점과 그 결과를 함께 설명해요.
- 장애 분석에서 특히: EndpointSlice가 비었는지부터 봐요.

## 17. 이해도 검증

1. **(객관식)** 클러스터 안의 이름을 바깥 도메인의 별명으로만 만들어 주는 종류는?
   ① ClusterIP ② NodePort ③ Headless ④ ExternalName
2. **(단답형)** 서비스 뒤의 Pod 주소를 적은 목록의 이름은?
3. **(단답형)** NodePort의 기본 포트 범위는?
4. **(계산)** 부르는 앱 2개가 연결을 5개씩 맺어 놓았어요. 대여 Pod을 2개에서 10개로 늘리고 연결을 새로 안 맺으면, 새 Pod 8개는 요청의 몇 %를 받나요?
5. **(계산)** Pod이 250개인 서비스에는 EndpointSlice가 적어도 몇 개 생기나요?
6. **(서술형)** ClusterIP로 `ping`은 안 되는데 HTTP는 되는 까닭은요?
7. **(동작 원리)** 답이 Pod에서 왔는데 부른 쪽에는 서비스의 주소에서 온 것으로 보이는 까닭은요?
8. **(장애 분석)** 서비스로 부르면 세 번에 한 번 `Connection refused`예요. EndpointSlice에는 Pod이 셋 있어요. 무엇을 의심하나요?
9. **(설계)** 대여 서비스를 앱에서 HTTPS로 부르고, 정산 서비스는 안에서만, Redis Cluster는 안에서 노드를 골라 불러야 해요. 저마다 무엇으로 내놓겠어요?

> [!success]- 정답과 해설
> 1. **별명만 만드는 것**: ExternalName이에요. DNS의 CNAME이에요.
> 2. **목록의 이름**: EndpointSlice예요.
> 3. **NodePort의 범위**: 30000부터 32767이에요.
> 4. **늘어난 Pod의 몫**: 0%예요. 연결 10개가 모두 옛 Pod 2개에 있어요.
> 5. **목록의 수**: 하나에 100개까지라 250 ÷ 100 = 2.5, 올려서 3개예요.
> 6. **포트만 있는 주소**: 규칙이 "이 주소의 80번 TCP"만 바꿔요. `ping`은 ICMP라 바꿀 규칙이 없고, 그 주소를 가진 기계도 없어요.
> 7. **되돌리는 주소**: 노드가 받는 주소를 바꿀 때 그 짝을 연결 추적에 적어 두고, 돌아오는 답의 보낸 주소를 되돌려요.
> 8. **셋 가운데 하나**: Pod 하나만 그 포트를 안 열었어요. 앱이 아직 켜지는 중인데 상태 검사가 없어서 목록에 들어왔거나, 옛 버전이 다른 포트를 써요. Pod마다 주소로 불러서 찾아요.
> 9. **세 서비스**: 대여는 Ingress나 Gateway 뒤에 ClusterIP로 둬요. 정산은 ClusterIP예요. Redis Cluster는 노드의 주소를 직접 알아야 해서 Headless예요.

## 18. 예상 기술 면접 질문

**Q1. ClusterIP, NodePort, LoadBalancer의 차이를 설명해 주세요.**

- 답변: ClusterIP는 클러스터 내부에서만 접근 가능한 가상 IP예요. NodePort는 여기에 모든 노드의 특정 포트를 더해 외부에서 노드 IP로 접근하게 해요. LoadBalancer는 다시 클라우드 로드밸런서를 프로비저닝해 외부 주소를 제공해요. HTTP 서비스가 여러 개라면 LoadBalancer를 각각 만들기보다 Ingress나 Gateway로 모으는 편이 일반적이에요.
- 꼬리 질문: 온프레미스에서 LoadBalancer를 만들면요? (구현체가 없으면 pending으로 남아요. MetalLB 같은 구현이 필요해요.)

**Q2. HTTP keep-alive나 gRPC를 쓰는 서비스에서 Pod 간 부하가 불균형해지는 이유는 무엇인가요?**

- 답변: Service는 L4에서 연결 단위로 백엔드를 선택하기 때문이에요. 연결이 맺어질 때 한 번 선택되고 이후 요청은 같은 Pod으로 가요. 연결을 오래 재사용하면 스케일 아웃된 Pod에 트래픽이 가지 않아요. 연결 수명을 제한하거나 L7 프록시, 클라이언트 측 로드밸런싱으로 해결해요.
- 꼬리 질문: Headless Service가 어떻게 도움이 되나요? (DNS가 모든 Pod IP를 돌려주므로 클라이언트가 직접 여러 연결을 맺고 분산할 수 있어요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 연결마다 나뉜 수, DNS의 답, 노드의 포트, 두 가지 거절의 패킷, 배포 전후의 주소, 환경 변수는 상자에서 직접 봤어요. 클라우드의 LoadBalancer, `trafficDistribution`, StatefulSet의 이름은 문서로만 봤고, Java 설정은 실행하지 않았어요. 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Kubernetes: Service](https://kubernetes.io/docs/concepts/services-networking/service/): 종류, 포트의 범위, Headless, ExternalName의 주의, 환경 변수
- [Kubernetes: EndpointSlices](https://kubernetes.io/docs/concepts/services-networking/endpoint-slices/): 100개 단위, `ready`, `serving`, `terminating`
- [Kubernetes: Virtual IPs and Service Proxies](https://kubernetes.io/docs/reference/networking/virtual-ips/): 고르는 방법, `sessionAffinity`
- [Kubernetes: Debug Services](https://kubernetes.io/docs/tasks/debug/debug-application/debug-service/): 이름표, 목록, 포트의 차례로 보는 법
- [Amazon EKS: Route TCP and UDP traffic with Network Load Balancers](https://docs.aws.amazon.com/eks/latest/userguide/network-load-balancing.html): Load Balancer Controller와 대상의 종류
- [Apache HttpClient 5: ConnectionConfig](https://github.com/apache/httpcomponents-client/blob/master/httpclient5/src/main/java/org/apache/hc/client5/http/config/ConnectionConfig.java): `timeToLive`
