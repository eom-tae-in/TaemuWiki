---
id: "26-08"
title: "Ingress와 Gateway API"
part: "26 Kubernetes 네트워크"
status: 초안
verified: 2026-12-25
lab: "k3s v1.37.4(Kubernetes 1.37), Gateway API 1.7 표준 채널, Traefik 3.8.1"
tags: [network]
aliases: [Ingress, Gateway API, Ingress Controller, GatewayClass, HTTPRoute, ingress-nginx 은퇴, ingress2gateway, 카나리 배포]
---

# 26-08. Ingress와 Gateway API

**`api.example.com/bikes`는 대여로, `/pay`는 정산으로 보내고 싶어요. 규칙을 적기만 하면 될까요?**

> **한 문장 답**: 규칙은 부탁일 뿐이에요. 그 규칙을 **지켜보다가 그대로 움직이는 프록시**가 클러스터에 있어야 해요.

![[네트워크_26-08_대표.svg]]

**기억할 세 줄**

1. 규칙(Ingress, HTTPRoute)과 **움직이는 프록시**(컨트롤러)는 따로예요. 프록시가 없으면 오류도 없이 아무 일도 안 일어나요.
2. 새로 만든다면 **Gateway API**예요. Ingress는 새 기능이 안 들어가고, 널리 쓰던 ingress-nginx는 은퇴했어요.
3. 안 될 때는 `kubectl get httproute -o yaml`의 **`status`부터** 봐요. 까닭이 적혀 있어요.

## 0. 학습 정보

- **목표**
  - 요청의 이름과 경로로 서비스를 나눠 보내요.
  - Gateway와 HTTPRoute를 누가 적는지 나누고, 새 버전으로 10%만 보내요.
  - 404, 500, 503이 각각 무엇을 뜻하는지 상태와 견줘요.
- **선행 지식**: [[20-03_L4와_L7_로드밸런서|20-03 L4와 L7 로드밸런서]], [[26-05_Service의_종류|26-05 Service의 종류]], [[26-06_kube-proxy의_동작_방식|26-06 kube-proxy의 동작 방식]]
- **난이도**: 보통
- **관련 장**: [[13-11_TLS_종료_위치|13-11 TLS 종료 위치]], [[20-08_TCP_연결이_끝나고_다시_시작되는_지점|20-08 TCP 연결이 끝나고 다시 시작되는 지점]], [[20-10_API_Gateway_제품_비교|20-10 API Gateway 제품 비교]], [[22-12_서비스_메시|22-12 서비스 메시]], [[26-10_트래픽_정책과_클라이언트_IP|26-10 트래픽 정책과 클라이언트 IP]], [[27-11_ALB와_NLB의_Target_Group|27-11 ALB와 NLB의 Target Group]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| Ingress와 컨트롤러 | 2 | 5 | 5 | 5 | 5 |
| Gateway API | 3 | 4 | 5 | 4 | 4 |
| 비율로 나눠 보내기 | 2 | 4 | 5 | 4 | 3 |
| 상태로 까닭 찾기 | 2 | 4 | 5 | 2 | 5 |

## 1. 한 문장 정의

**Ingress**와 **Gateway API**는 "이 이름과 경로로 온 HTTP 요청은 이 서비스로 보내요"를 쿠버네티스에 적는 두 가지 양식이에요. 읽고 움직이는 프로그램을 **컨트롤러**라고 불러요.

## 2. 쉽게 이해하기

> [!tip] 비유: 건물 입구의 안내원과 안내표
> 입구에 안내원이 서 있고, 벽에는 안내표가 붙어 있어요. "대여는 2층, 정산은 3층." 안내표를 고쳐 붙이면 안내원이 바로 새 표대로 보내요.

**비유와 다른 점**: 안내원이 없어도 안내표는 붙일 수 있어요. 쿠버네티스도 똑같아서, 컨트롤러가 없는데 규칙이 멀쩡히 만들어져요.

## 3. 등장 배경

`type: LoadBalancer` 서비스는 하나마다 로드밸런서가 하나씩 생겨요. 서비스 스무 개면 스무 개의 요금과 스무 개의 주소예요. 게다가 L4라서 경로를 못 봐요.

Ingress는 입구 하나에 여러 서비스를 붙이려고 나왔어요. 그런데 양식이 너무 단순해서 제품마다 **주석**(annotation)으로 기능을 더했고, 제품을 바꾸면 설정을 다시 써야 했어요. Gateway API는 그 기능들을 양식 안에 넣은 다음 세대예요.

## 4. 핵심 개념

### 4.1 규칙만 적어서는 아무 일도 안 일어나요

아무 프록시도 맡지 않은 이름(`nginx`)을 적은 Ingress를 만들었어요.

```text
NAME   CLASS   HOSTS             ADDRESS   PORTS   AGE
shop   nginx   api.example.com             80      2s
```

오류도 경고도 없어요. **`ADDRESS`가 빈 것**이 유일한 표시예요. `ingressClassName`을 `traefik`으로 고치자 주소가 채워지고 요청이 통했어요.

컨트롤러는 특별한 것이 아니라 **클러스터에서 도는 보통 Pod**이에요. 서비스, EndpointSlice, 규칙을 지켜볼 권한을 받아서 자기 설정을 계속 고쳐요.

### 4.2 프록시는 서비스를 거치지 않고 Pod으로 바로 가요

프록시(`10.42.0.6`)가 맺은 연결이에요. 받는 쪽이 서비스의 주소가 아니라 Pod의 주소예요.

```text
ESTABLISHED src=10.42.0.6 dst=10.42.0.5 dport=8080
ESTABLISHED src=10.42.0.6 dst=10.42.1.2 dport=8080
ESTABLISHED src=10.42.0.6 dst=10.42.1.3 dport=8080
```

규칙에 적은 서비스는 **Pod의 목록을 얻는 이름표**로만 써요. 그래서 요청마다 Pod을 다시 고를 수 있어요.

![[네트워크_26-08_한_연결.svg]]

서비스만 쓸 때의 치우침([[26-05_Service의_종류|26-05 Service의 종류]])이 프록시 뒤에서는 없어져요. 대신 연결이 [[20-08_TCP_연결이_끝나고_다시_시작되는_지점|20-08 TCP 연결이 끝나고 다시 시작되는 지점]]처럼 둘로 나뉘어서, 앱에는 손님이 아니라 **프록시의 주소**가 보여요. 진짜 주소는 [[26-10_트래픽_정책과_클라이언트_IP|26-10 트래픽 정책과 클라이언트 IP]]에서 찾아요.

### 4.3 Gateway API는 일을 나눠 맡겨요

![[네트워크_26-08_나눠_맡기.svg]]

| 종류 | 적는 사람 | 적는 것 |
|---|---|---|
| GatewayClass | 플랫폼 팀이나 클라우드 | 어떤 제품이 맡는지 |
| Gateway | 플랫폼 팀 | 여는 포트, 받을 이름, 인증서, 붙을 수 있는 이름 공간 |
| HTTPRoute | 앱 팀 | 경로와 헤더에 따라 보낼 서비스 |

**왜 나누나**: Ingress에서는 한 양식에 인증서와 경로가 함께 있어요. 앱 팀이 경로를 고치려면 인증서도 만질 수 있어야 했어요. Gateway API에서는 인증서의 열쇠가 `front`에만 있고, 앱 팀은 볼 일이 없어요.

붙는 것은 **양쪽이 모두 허락해야** 해요. HTTPRoute가 `parentRefs`로 Gateway를 가리키고, Gateway는 `allowedRoutes`로 그 이름 공간을 받아 줘야 해요.

### 4.4 비율과 헤더로 새 버전에 조금만 보내요

새 버전(`bikes-v2`)으로 10%만 보내게 적고 100번 불렀더니 정확히 90번과 10번으로 나뉘었어요.

```yaml
rules:
  - matches:                                # 시험하는 사람은 늘 새 버전
      - path: { type: PathPrefix, value: /bikes }
        headers: [{ name: x-try, value: new }]
    backendRefs: [{ name: bikes-v2, port: 80 }]
  - matches: [{ path: { type: PathPrefix, value: /bikes } }]
    backendRefs:
      - { name: bikes, port: 80, weight: 90 }
      - { name: bikes-v2, port: 80, weight: 10 }
```

**적은 순서대로 고르지 않아요.** 처음에는 헤더 규칙에 `path`를 안 적었어요. 헤더를 붙여 10번 불렀는데 새 버전은 한 번뿐이었어요. 표준은 정확한 경로, **더 긴 경로**, 메서드, 헤더의 개수 순서로 견주거든요. `path`가 없으면 `/`로 봐서, `/bikes`를 적은 규칙이 이겨요.

### 4.5 안 되는 까닭은 `status`에 적혀요

일부러 틀리게 적고 본 것이에요.

| 잘못 | HTTPRoute의 상태 | 손님이 받은 것 |
|---|---|---|
| 서비스 이름이 틀림 | `ResolvedRefs=False BackendNotFound` | 500 |
| 서비스 뒤에 Pod이 없음 | 모두 `True` | 503 `no available server` |
| Gateway가 받지 않는 이름 | `Accepted=False NoMatchingListenerHostname` | 404 |
| 이름 공간이 허락되지 않음 | `Accepted=False NotAllowedByListeners` | 404 |
| 맞는 경로가 없음 | 모두 `True` | 404 |
| 프록시가 꺼짐 | **옛 상태 그대로** | 연결 실패 |

**404는 프록시가 답한 것**일 수 있어요. 앱의 로그에 요청이 없다면 앱까지 가지도 못한 거예요. 상태 코드의 글자나 헤더를 앱의 것과 견줘 봐요.

### 4.6 Ingress는 얼었고 ingress-nginx는 은퇴했어요

- **Ingress**: 없어지지 않지만 새 기능은 안 들어가요. 공식 문서도 Gateway API를 권해요.
- **ingress-nginx**: 가장 널리 쓰던 컨트롤러예요. 2026년 3월에 관리가 끝나 **보안 구멍이 나와도 고치지 않아요.** 돌고 있는 것은 계속 돌아가서 모르고 지나치기 쉬워요. F5의 NGINX Ingress Controller는 이름이 비슷한 다른 제품이에요.
- **ingress2gateway**: Ingress를 Gateway API로 옮겨 적어 주는 공식 도구예요. 못 옮긴 것은 알려 줘요.

옮길 때 가장 위험한 것은 **적혀 있지 않은 버릇**이에요. ingress-nginx는 정규식 경로를 대소문자를 안 가리고 앞부분만 맞으면 통과시켰어요. 제품마다 이런 차이가 있어요.

| 부른 경로 | Ingress의 `/bikes` (Prefix) | HTTPRoute의 `/bikes` (PathPrefix) |
|---|---|---|
| `/bikes/123` | 200 | 200 |
| `/bikesabc` | **200** | 404 |

같은 Traefik에서 본 결과예요. Ingress의 문서도 `/bikesabc`는 안 맞아야 한다고 적었는데 Traefik의 기본값은 달랐어요. **같은 글자라도 옮긴 뒤에 불러 봐야** 알 수 있어요.

> [!note]- 더 깊이: HTTPS 문을 하나 더 열기
> Gateway에 `websecure` 문을 적고 인증서(`example-com`)를 아직 안 만들었을 때, 그 문만 `Programmed=False`와 `InvalidCertificateRef`였어요. HTTP 문은 멀쩡했어요. 인증서를 넣자 몇 초 안에 열렸고, 손님은 TLS 1.3과 HTTP/2로 연결했어요.
>
> HTTPRoute는 **한 글자도 안 고쳤어요.** 앱 팀은 문이 HTTP인지 HTTPS인지 몰라도 돼요. TLS가 프록시에서 끝나니 Pod까지는 HTTP예요([[13-11_TLS_종료_위치|13-11 TLS 종료 위치]]).
>
> 이 실습의 프록시는 클러스터의 모든 Secret을 읽을 수 있어요. Ingress는 어느 이름 공간의 인증서든 쓸 수 있어야 해서 흔한 설정이에요. 그래서 입구의 프록시가 뚫리면 피해가 커요. 빨리 고칠 수 있는 제품이어야 하는 까닭이에요.

## 5. 내부 구조

- **규칙을 지켜보는 쪽**(control plane): API 서버에서 Gateway, HTTPRoute, EndpointSlice의 변화를 받아 프록시의 설정을 만들어요.
- **요청을 나르는 쪽**(data plane): 진짜 요청을 받는 프록시예요. Traefik은 한 프로그램이 둘 다 해요. Envoy Gateway처럼 둘을 나눈 제품도 있어요.
- **입구의 서비스**: 프록시도 Pod이라 밖에서 들어올 문이 필요해요. 클라우드에서는 `type: LoadBalancer`, 이 실습에서는 NodePort 30080이에요.
- **CRD**: Gateway API의 종류들은 쿠버네티스에 처음부터 들어 있지 않아요. 따로 넣는 양식이고 버전도 따로예요.

클라우드의 컨트롤러는 다르게 움직이기도 해요. AWS Load Balancer Controller는 클러스터 안에 프록시를 띄우지 않고, 규칙대로 **ALB를 만들어요.**

## 6. 내부 동작 원리

손님이 `http://shop.example.com/bikes`를 불렀을 때예요.

1. 손님의 연결이 노드의 30080으로 들어와 프록시 Pod으로 가요.
2. 프록시가 요청의 `Host`를 보고 그 이름을 받는 문(listener)을 찾아요.
3. 붙어 있는 HTTPRoute들에서 가장 자세히 맞는 규칙을 골라요.
4. `weight`대로 서비스 하나를 고르고, 그 서비스의 Pod 가운데 하나를 골라요.
5. 그 Pod과 맺어 둔 연결로 요청을 보내요. 없으면 새로 맺어요.
6. 답을 손님에게 돌려줘요.

규칙을 고치면 프록시가 설정을 갈아 끼워요. 이미 맺은 손님의 연결은 그대로예요.

## 7. 시각화

```mermaid
flowchart TB
    A["요청이 와요"] --> B{"이 이름을 받는<br>문이 있나요?"}
    B -->|"아니요"| X["404"]
    B -->|"네"| C{"맞는 규칙이<br>있나요?"}
    C -->|"아니요"| X
    C -->|"네, 가장 자세한 것"| D{"그 서비스가<br>있나요?"}
    D -->|"아니요"| Y["500"]
    D -->|"네"| E{"준비된 Pod이<br>있나요?"}
    E -->|"아니요"| Z["503"]
    E -->|"네"| F["비율대로 골라<br>Pod으로 보내요"]
```

## 8. 실제 데이터 예시

서비스 이름이 틀렸을 때와 이름은 맞지만 Pod이 없을 때, 프록시가 남긴 기록이에요. 규칙의 긴 이름은 줄였어요.

```text
"GET / HTTP/1.1" 500 0   "httproute-default-typo-gw-front-shop"  "-" 0ms
"GET / HTTP/1.1" 503 20  "httproute-default-empty-gw-front-shop" "-" 0ms
"GET / HTTP/1.1" 404 19  "-"                                     "-" 0ms
```

| 보이는 것 | 뜻 |
|---|---|
| 규칙의 이름 | 어느 HTTPRoute가 맡았는지예요. `-`면 맞는 규칙이 없었어요 |
| 이름 뒤의 `-` | 보낸 Pod의 주소가 들어갈 자리예요. 아무 데도 안 보냈어요 |
| `0ms` | 앱을 기다린 시간이 없어요. 프록시가 스스로 답했어요 |

## 9. 실제 코드 및 설정 예시

**설정: 플랫폼 팀의 Gateway예요.** `shop: "yes"` 이름표가 있는 이름 공간만 붙을 수 있어요. 이름과 도메인을 내 것으로 바꿔요.

```yaml
apiVersion: gateway.networking.k8s.io/v1
kind: Gateway
metadata: { name: shop, namespace: front }
spec:
  gatewayClassName: traefik         # kubectl get gatewayclass에 나와요
  listeners:
    - name: websecure
      protocol: HTTPS
      port: 443
      hostname: "*.example.com"
      tls: { certificateRefs: [{ name: example-com }] }
      allowedRoutes:
        namespaces:
          from: Selector
          selector: { matchLabels: { shop: "yes" } }
```

**설정: 앱 팀의 HTTPRoute에 시간 제한을 더해요.** 앱의 제한보다 조금 길게 줘요. 제품이 이 기능을 지원하는지 먼저 확인해요.

```yaml
rules:
  - matches: [{ path: { type: PathPrefix, value: /bikes } }]
    timeouts: { request: 10s, backendRequest: 5s }  # 전체 10초, 한 번 부를 때 5초
    backendRefs: [{ name: bikes, port: 80 }]
```

**명령: 붙었는지 한눈에 봐요.** `shop`을 내 HTTPRoute로 바꿔요.

```bash
kubectl get gateway -A                    # PROGRAMMED가 True인지
kubectl describe httproute shop           # 맨 아래 Conditions의 Reason
```

**명령: 은퇴한 ingress-nginx를 쓰고 있는지 봐요.** 공식 글에 나온 방법이에요.

```bash
kubectl get pods -A -l app.kubernetes.io/name=ingress-nginx
```

## 10. 장점과 단점

| 입구에 L7 프록시를 두는 것의 좋은 점 | 나쁜 점 |
|---|---|
| 주소와 인증서를 한곳에서 다뤄요 | 입구가 멈추면 모든 서비스가 안 열려요 |
| 경로, 헤더, 비율로 나눠요 | 연결이 한 번 더 끊겨 시간이 더 걸려요 |
| 요청마다 Pod을 골라 고르게 나뉘어요 | 앱에 손님의 주소가 바로 안 보여요 |
| 로드밸런서 하나로 여러 서비스를 열어요 | 한 팀의 많은 요청이 다른 팀을 느리게 해요 |

## 11. 관련 기술과 비교

| | LoadBalancer 서비스 | Ingress | Gateway API |
|---|---|---|---|
| 보는 것 | 주소와 포트(L4) | 이름과 경로 | 이름, 경로, 헤더, 메서드, 비율 |
| HTTP가 아닌 것 | 돼요 | 양식에 없어요 | TCPRoute, UDPRoute, TLSRoute, GRPCRoute |
| 팀을 나누기 | 서비스마다 | 한 양식에 모두 | 문과 길을 나눠요 |
| 제품을 바꿀 때 | 클라우드의 주석을 고쳐요 | 주석을 다시 써요 | 표준에 든 기능은 그대로예요 |
| 앞으로 | 그대로 | 새 기능 없음 | 여기에 더해져요 |

**API Gateway 제품과의 차이**: Gateway API는 양식의 이름이고, API Gateway는 인증과 사용량 제한까지 하는 제품이에요([[20-10_API_Gateway_제품_비교|20-10 API Gateway 제품 비교]]). 이름만 비슷해요.

## 12. 실제 서비스 적용 사례

- **EKS**: AWS Load Balancer Controller가 2026년 3월부터 Gateway API를 정식으로 지원해요. HTTPRoute는 ALB로, TCPRoute와 TLSRoute는 NLB로 만들어요. 둘을 한 Gateway에 섞지는 못해요.
- **새 버전 내보내기**: `weight`를 1, 10, 50, 100으로 올리며 오류율을 봐요. 문제가 있으면 0으로 돌리는 데 몇 초면 돼요.
- **ingress-nginx에서 옮기기**: 새 Gateway를 옆에 하나 더 세우고, 같은 요청을 양쪽에 보내 상태 코드를 견줘요. 같아진 뒤에 DNS를 조금씩 옮겨요.

## 13. 장애 상황과 해결 방법

### 13.1 새 서비스를 배포했는데 404만 나와요

**상황**: `reviews` 팀이 HTTPRoute를 만들었어요. Pod은 멀쩡한데 밖에서는 404예요. 앱의 로그에는 요청이 없어요.

**원인**: 새 이름 공간에 `shop: "yes"` 이름표가 없어서 Gateway가 받아 주지 않았어요.

**확인**: `kubectl describe httproute`에 `NotAllowedByListeners`가 있어요.

**임시 해결과 근본 해결**: 플랫폼 팀이 이름 공간에 이름표를 붙여요. **재발 방지**: 이름 공간을 만드는 틀에 이름표를 넣고, 배포 과정에서 `Accepted`가 `True`가 될 때까지 기다리게 해요.

### 13.2 컨트롤러를 바꾼 날 일부 주소만 404예요

**상황**: ingress-nginx에서 다른 제품으로 옮겼어요. 대부분 괜찮은데 오래된 모바일 앱이 부르는 `/API/bikes`만 404예요.

**원인**: 규칙은 정규식 `/api/.*`였어요. 옛 제품은 대소문자를 안 가렸고 새 제품은 가려요.

**확인**: 옛 프록시의 기록에서 실제로 불린 경로를 모아 새 프록시에 그대로 불러 봐요.

**임시 해결**: 대문자 경로의 규칙을 더해요. **근본 해결**: 옛 버릇에 기대던 경로를 목록으로 만들어 규칙에 적어요. **재발 방지**: 옮기기 전에 며칠 치 기록을 양쪽에 불러 견주는 시험을 만들어요.

### 13.3 한 서비스의 긴 요청 때문에 모든 서비스가 느려졌어요

**상황**: 파일을 올리는 이벤트를 한 날, 상관없는 대여 API의 응답까지 느려졌어요. 앱의 CPU는 낮아요.

**원인**: 입구의 프록시 두 개를 모든 서비스가 나눠 써요. 큰 요청이 프록시의 CPU와 연결을 다 썼어요.

**확인**: 프록시 Pod의 CPU와 열린 연결의 수가 그때 치솟았어요.

**임시 해결**: 프록시의 수를 늘려요. **근본 해결**: 파일은 S3로 바로 올리게 하거나 Gateway를 하나 더 만들어 나눠요. **재발 방지**: 프록시도 앱처럼 자동으로 늘게 하고, CPU와 연결 수에 알림을 걸어요.

## 14. 자주 하는 오해

- **"Ingress를 만들면 쿠버네티스가 알아서 해요."** 컨트롤러가 없으면 아무 일도 안 일어나요.
- **"규칙은 위에서부터 맞춰요."** 가장 자세한 규칙이 이겨요. 순서는 마지막에만 봐요.
- **"Ingress는 곧 없어져요."** 없앨 계획은 없어요. 은퇴한 것은 ingress-nginx라는 **제품**이에요.
- **"404면 앱에 그 주소가 없는 거예요."** 프록시가 답한 404일 수 있어요.
- **"프록시도 서비스의 주소로 보내요."** 보통 Pod으로 바로 가요.

## 15. 실습

**환경**: [[26-01_Kubernetes_네트워크_모델|26-01 Kubernetes 네트워크 모델]]의 클러스터예요. `controller.yaml`이 프록시 Traefik을 `front` 이름 공간에 띄워요. `web`은 클러스터 밖의 컴퓨터가 그 이름으로 부르는 명령이에요.

**준비: 프록시와 앱을 띄워요. 규칙이 없으니 404예요.**

```bash
cd _examples/26-08 && . ./more.sh && front; web api.example.com/bikes
```

**맡을 프록시가 없는 Ingress: `ADDRESS`가 비고 여전히 404예요.**

```bash
sed 's/ingressClassName: traefik/ingressClassName: nginx/' ingress.yaml \
  | k apply -f -; sleep 2; k get ingress shop; web api.example.com/bikes
```

**이름 고치기: `/bikes`와 `/pay`가 나뉘어요.** `/bikesabc`도 통하는 것을 봐요.

```bash
k apply -f - < ingress.yaml; sleep 2
for p in /bikes /pay /bikesabc /none; do web api.example.com$p; done
```

**Gateway API로 나눠 보내기: 100번 중 10번이 새 버전이에요.** 헤더를 붙이면 모두 새 버전이에요.

```bash
k apply -f $W/gateway.yaml -f $W/route.yaml; sleep 3; k get gateway -A
count 100 shop.example.com/bikes; count 10 shop.example.com/bikes -H x-try:new
```

**연결 하나로 30번: 그래도 고르게 나뉘어요.**

```bash
once 30 shop.example.com/bikes
```

**일부러 틀리기: 500, 503, 404가 차례로 나와요.** `why`는 상태에 적힌 까닭이에요.

```bash
k apply -f $W/wrong.yaml; sleep 3
for r in typo empty other; do echo $r; why $r; done
web typo.example.com/; web empty.example.com/; web shop.example.org/
```

**인증서 넣기: HTTPS 문이 열려요.** 연습용 인증서라 `-k`로 검증을 건너뛰어요. 실제 서비스에서는 쓰지 않아요.

```bash
cert; sleep 3
guest curl -sk --connect-to ::172.28.89.11:30443 https://shop.example.com/bikes
```

**정리**: `down`

**더 해 보기**: `route.yaml`의 헤더 규칙에서 `path`를 지우고 다시 넣어요. 헤더를 붙여도 열에 하나만 새 버전으로 가요.

## 16. 핵심 요약

- 규칙은 부탁이고, 컨트롤러가 지켜보다가 프록시를 움직여요.
- 프록시는 Pod으로 바로 연결하고 요청마다 Pod을 골라요.
- Gateway API는 문(Gateway)과 길(HTTPRoute)을 나눠 맡겨요.
- 실무에서 특히: 새로 시작하면 Gateway API로 하고, ingress-nginx가 남아 있는지 확인해요.
- 면접에서 특히: 양식(Ingress)과 구현(컨트롤러)의 차이를 먼저 말해요.
- 장애 분석에서 특히: 앱의 로그에 요청이 없으면 규칙의 `status`와 프록시의 기록을 봐요.

## 17. 이해도 검증

1. **(객관식)** Ingress를 만들었는데 `ADDRESS`가 계속 비어 있어요. 가장 먼저 의심할 것은?
   ① Pod의 메모리 ② 그 이름의 클래스를 맡은 컨트롤러가 없음 ③ CoreDNS ④ 인증서의 만료
2. **(단답형)** Gateway API에서 앱 팀이 경로를 적는 종류의 이름은?
3. **(단답형)** HTTPRoute가 다른 이름 공간의 Gateway에 붙으려면 Gateway의 어느 설정이 허락해야 하나요?
4. **(계산)** `weight`가 `bikes` 95, `bikes-v2` 5이고 초당 400개가 와요. 새 버전은 초당 몇 개를 받나요?
5. **(계산)** 앱 Pod이 4개, 프록시 Pod이 3개예요. 프록시마다 앱 Pod 하나에 연결을 최대 20개 맺으면, 앱 Pod 하나가 받는 연결은 최대 몇 개인가요?
6. **(서술형)** 프록시를 두면 연결 하나로 온 요청들이 고르게 나뉘는 까닭은요?
7. **(동작 원리)** 헤더만 적은 규칙이 경로를 적은 규칙에 지는 까닭은요?
8. **(장애 분석)** 밖에서는 503인데 Pod은 모두 `Running`이에요. 무엇을 차례로 보겠어요?
9. **(설계)** 팀 다섯이 한 클러스터를 써요. 도메인과 인증서는 플랫폼 팀이 맡고 각 팀은 자기 경로만 고치게 하려면 어떻게 나누겠어요?

> [!success]- 정답과 해설
> 1. **빈 `ADDRESS`**: 그 이름의 클래스를 맡은 컨트롤러가 없는 거예요.
> 2. **앱 팀의 종류**: HTTPRoute예요.
> 3. **허락하는 설정**: `allowedRoutes`예요. 기본값은 Gateway와 같은 이름 공간만이에요.
> 4. **새 버전의 몫**: 400 × 5 ÷ 100 = 20개예요.
> 5. **앱 Pod 하나의 연결**: 3 × 20 = 60개예요. 프록시가 늘면 함께 늘어요.
> 6. **고르게 나뉘는 까닭**: 프록시가 손님의 연결을 끝내고 요청을 하나씩 읽어요. Pod마다 따로 맺어 둔 연결 가운데 골라 보낼 수 있어요.
> 7. **헤더 규칙이 지는 까닭**: 경로가 더 긴 규칙이 먼저예요. 경로를 안 적으면 `/`로 보고, 헤더는 경로가 같을 때만 견줘요.
> 8. **503의 차례**: 503의 글이 프록시의 것인지 앱의 것인지 봐요. 프록시의 것이면 EndpointSlice에 준비된 주소가 있는지 봐요. 비었으면 readiness 검사와 서비스의 이름표를 확인해요. `Running`은 준비됐다는 뜻이 아니에요.
> 9. **다섯 팀 나누기**: 플랫폼 팀의 이름 공간에 Gateway와 인증서를 두고, 이름표가 있는 이름 공간만 붙게 해요. 팀마다 이름 공간을 주고 그 안의 HTTPRoute만 고칠 권한을 줘요. 같은 경로를 두 팀이 적으면 먼저 만든 쪽이 이기니, 도메인이나 앞 경로를 팀마다 정해 둬요.

## 18. 예상 기술 면접 질문

**Q1. Ingress와 Ingress Controller의 차이는 무엇이고, 요청은 어떻게 Pod까지 가나요?**

- 답변: Ingress는 호스트와 경로별 라우팅을 선언한 API 객체이고, Ingress Controller는 이를 감시해 실제 프록시를 설정하는 구현체예요. 외부 요청은 LoadBalancer나 NodePort로 컨트롤러 Pod에 도달하고, 컨트롤러가 L7 정보로 대상을 정해 EndpointSlice에서 얻은 Pod IP로 직접 연결해요. 그래서 kube-proxy의 연결 단위 분산이 아니라 요청 단위 분산이 돼요.
- 꼬리 질문: 컨트롤러가 여러 개면요? (`ingressClassName`이나 `gatewayClassName`으로 담당을 정해요.)

**Q2. Gateway API가 Ingress보다 나은 점은 무엇인가요?**

- 답변: 역할을 GatewayClass, Gateway, Route로 나눠 인프라와 애플리케이션의 권한을 분리해요. 가중치 분할, 헤더 매칭, 타임아웃 등을 주석이 아닌 표준 필드로 표현해 이식성이 높고, HTTP 외에 gRPC, TLS, TCP, UDP 라우트도 있어요. 상태 조건으로 거절 이유를 알 수 있는 것도 장점이에요. Ingress API는 동결되어 새 기능은 Gateway API에만 추가돼요.
- 꼬리 질문: 다른 네임스페이스의 Service로 보내려면요? (대상 네임스페이스에 ReferenceGrant가 있어야 해요.)

## 19. 참고 자료

2026-12-25에 확인했어요. Ingress와 HTTPRoute의 경로, 비율과 헤더, 상태와 상태 코드, 프록시의 연결, HTTPS 문은 상자에서 직접 봤어요. 시간 제한 설정, AWS의 컨트롤러, ingress-nginx와 ingress2gateway는 **문서로만** 봤어요. 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Kubernetes: Ingress](https://kubernetes.io/docs/concepts/services-networking/ingress/): 경로 맞추기의 표, 새 기능이 안 들어간다는 안내
- [Kubernetes: Gateway API](https://kubernetes.io/docs/concepts/services-networking/gateway/): 역할을 나눈 까닭과 종류
- [Gateway API: HTTPRoute 정의](https://github.com/kubernetes-sigs/gateway-api/blob/main/apis/v1/httproute_types.go): 규칙이 겹칠 때 견주는 순서
- [Gateway API: v1.7 변경 기록](https://github.com/kubernetes-sigs/gateway-api/blob/main/CHANGELOG/1.7-CHANGELOG.md): 지금의 버전
- [Kubernetes blog: Gateway API v1.6](https://kubernetes.io/blog/2026/08/03/gateway-api-v1-6-release/): TCPRoute와 UDPRoute가 표준에 든 것
- [Kubernetes blog: Ingress NGINX Retirement](https://kubernetes.io/blog/2025/11/11/ingress-nginx-retirement/): 관리가 끝난 때, 쓰고 있는지 확인하는 명령
- [Kubernetes blog: Before You Migrate](https://kubernetes.io/blog/2026/02/27/ingress-nginx-before-you-migrate/): 정규식과 빗금(`/`)의 버릇, F5 제품과의 구분
- [Kubernetes blog: Ingress2Gateway 1.0](https://kubernetes.io/blog/2026/03/20/ingress2gateway-1-0-release/): 옮겨 적는 도구
- [AWS Load Balancer Controller: Gateway API](https://github.com/kubernetes-sigs/aws-load-balancer-controller/blob/main/docs/guide/gateway/gateway.md): HTTPRoute와 TCPRoute가 무엇이 되는지, 섞지 못하는 것
- [AWS blog: AWS Load Balancer Controller adds general availability support for Kubernetes Gateway API](https://aws.amazon.com/blogs/networking-and-content-delivery/aws-load-balancer-controller-adds-general-availability-support-for-kubernetes-gateway-api): 정식 지원 (제목과 날짜만 검색 결과로 봤어요)
