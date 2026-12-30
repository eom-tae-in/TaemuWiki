---
id: "26-14"
title: "Kubernetes 네트워크 장애 분석"
part: "26 Kubernetes 네트워크"
status: 초안
verified: 2026-12-25
lab: "k3s v1.37.4(Kubernetes 1.37), Flannel, Traefik 3.8.1"
tags: [network]
aliases: [kubectl debug, 임시 컨테이너, Ephemeral Container, ContainerCreating, FailedCreatePodSandBox, CrashLoopBackOff, 쿠버네티스 장애]
---

# 26-14. Kubernetes 네트워크 장애 분석

**앱은 멀쩡히 켜져 있는데 손님에게는 오류만 나와요. 볼 곳이 열 군데인데 어디부터 봐야 할까요?**

> **한 문장 답**: 앱의 **가장 안쪽에서 시작해 한 칸씩 바깥에서** 불러 봐요. 처음으로 안 되는 자리에서 새로 지나는 것이 범인이에요.

![[네트워크_26-14_대표.svg]]

**기억할 세 줄**

1. 고장마다 **안 되기 시작하는 자리와 모습**이 달라요.
2. 서비스가 안 되면 규칙보다 **Pod의 목록**을 먼저 봐요.
3. "가끔" 안 되면 서비스 말고 **Pod을 하나씩** 불러요.

## 0. 학습 정보

- **목표**
  - 여섯 자리에서 불러 보고 고장 난 층을 한 번에 좁혀요.
  - 목록이 비었을 때와 목록은 있는데 안 될 때를 갈라요.
  - 도구가 없는 앱의 안을 들여다보는 방법을 알아요.
- **선행 지식**: [[24-13_종합_진단_실습|24-13 종합 진단 실습]], [[25-09_컨테이너_네트워크_장애_분석|25-09 컨테이너 네트워크 장애 분석]], [[26-07_CoreDNS와_서비스_탐색|26-07 CoreDNS와 서비스 탐색]], [[26-13_외부_요청이_Pod에_도달하기까지|26-13 외부 요청이 Pod에 도달하기까지]]
- **난이도**: 보통
- **관련 장**: [[26-09_NetworkPolicy와_Egress|26-09 NetworkPolicy와 Egress]], [[26-11_Probe와_롤링_업데이트의_연결_처리|26-11 Probe와 롤링 업데이트의 연결 처리]], [[26-12_HPA와_연결_수|26-12 HPA와 연결 수]], [[20-05_Health_Check와_Failover|20-05 Health Check와 Failover]], [[30-01_네트워크_장애_분석_절차|30-01 네트워크 장애 분석 절차]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 자리를 넓혀 가며 부르기 | 3 | 5 | 5 | 5 | 5 |
| 서비스의 Pod 목록 | 2 | 5 | 5 | 5 | 5 |
| "가끔"의 진단 | 3 | 5 | 5 | 4 | 5 |
| 임시 컨테이너 | 2 | 4 | 5 | 4 | 4 |

## 1. 한 문장 정의

**쿠버네티스 네트워크 장애 분석**은 같은 요청을 앱 안에서부터 클러스터 밖까지 자리를 옮겨 가며 보내, 어느 층에서 끊기는지 찾는 일이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 불이 안 들어오는 방
> 전구부터 바꿔 끼워 봐요. 켜지면 전구 탓이에요. 안 켜지면 스위치, 두꺼비집, 건물의 전기 순서로 넓혀 가요. 건물 밖의 변전소부터 전화하지 않아요.

**비유와 다른 점**: 전기는 한 줄로 오지만, 쿠버네티스의 요청은 **길이 여럿**이에요. 앱이 셋이면 멀쩡한 둘이 고장 난 하나를 가려요.

## 3. 등장 배경

서버 한 대에서는 앱과 방화벽만 보면 됐어요. 쿠버네티스에서는 그 사이에 Pod의 목록, 서비스의 규칙, 노드 사이의 봉투, DNS, 프록시의 규칙이 끼어들어요. 모두 **적은 대로 조용히** 움직여서, 틀리게 적어도 오류가 안 나는 곳이 많아요.

## 4. 핵심 개념

### 4.1 자리마다 새로 지나는 것이 하나씩이에요

| 부르는 자리 | 부르는 주소 | 여기서 처음 안 되면 볼 것 |
|---|---|---|
| 앱 안 | `127.0.0.1:8080` | 앱의 기록, 여는 포트 |
| 같은 노드의 Pod | Pod의 주소`:8080` | 앱이 `127.0.0.1`만 열었는지 |
| 다른 노드의 Pod | Pod의 주소`:8080` | CNI, 노드 사이의 봉투 포트 |
| 서비스의 주소 | ClusterIP`:80` | 이름표, `targetPort`, 준비 상태 |
| 서비스의 이름 | `bikes` | CoreDNS, 이름 공간 |
| 클러스터 밖 | `api.example.com` | 프록시의 규칙, 로드밸런서 |

**왜 안에서 밖인가요**: 안쪽이 되면 그 안은 모두 지워져요. 밖에서 시작하면 여섯 가지가 한꺼번에 의심스러워요.

### 4.2 고장마다 무늬가 달라요

하나씩 일부러 고장 내고 여섯 자리에서 불렀어요.

![[네트워크_26-14_무늬.svg]]

- **거절**은 서비스까지 갔는데 넘길 Pod이 없거나 포트가 닫힌 것이에요.
- **침묵**은 가는 길에서 사라진 것이에요. 이 여섯 가지에서는 봉투가 막힌 것뿐이에요.
- **DNS가 멈춘 것**은 밖에서 안 보여요. 프록시는 서비스의 이름이 아니라 Pod의 주소로 부르니까요.

**밖에서 본 404를 조심해요.** Traefik은 규칙이 틀려도, 규칙은 맞는데 뒤에 Pod이 하나도 없어도 404를 냈어요. `allowEmptyServices`를 켜면 뒤가 빈 것은 503으로 갈려요.

> [!note]- 더 깊이: NetworkPolicy가 막으면 무늬가 섞여요
> 대여 앱으로 들어오는 것을 모두 막는 규칙을 넣어 봤어요.
>
> | 자리 | 본 것 |
> |---|---|
> | 다른 Pod, 서비스, 이름 | 거절 (k3s의 경우) |
> | 밖 | **됨** |
>
> 밖에서만 된 까닭은 프록시가 규칙을 넣기 전에 맺은 연결을 계속 쓰고 있어서예요. 그 연결이 닫히면 밖도 안 돼요.
>
> Calico와 Cilium은 거절 대신 침묵이에요([[26-09_NetworkPolicy와_Egress|26-09 NetworkPolicy와 Egress]]). 이 무늬가 보이면 `kubectl get networkpolicy -A`를 먼저 봐요.

### 4.3 서비스가 안 되면 Pod의 목록부터 봐요

서비스는 이름표로 Pod을 찾아 **EndpointSlice**에 적어 둬요. 한 줄로 까닭이 갈려요.

```bash
kubectl get endpointslices -l kubernetes.io/service-name=bikes
```

| 본 것 (PORTS, ENDPOINTS) | Pod의 상태 | 까닭 |
|---|---|---|
| `<unset>  <unset>` | `1/1` | 서비스의 `selector`와 Pod의 이름표가 달라요 |
| `80  10.42.1.7` | `1/1` | `targetPort`가 앱의 포트(8080)와 달라요 |
| `8080  10.42.1.4` | **`0/1`** | 적혀 있지만 준비가 안 돼서 **안 써요** |
| `8080  10.42.1.9` | `1/1` | 목록은 멀쩡해요. 노드 사이나 정책을 봐요 |

**준비되지 않은 Pod을 놓치기 쉬워요.** 이 명령은 그런 Pod의 주소도 똑같이 보여 줘요. 목록만 보고 "있네"라고 하지 말고 Pod의 `READY`를 함께 봐요.

### 4.4 "가끔"이면 Pod을 하나씩 불러요

앱 셋 가운데 하나를 멈춰 세웠어요. 프로그램은 살아 있는데 답을 안 하는 상태예요.

![[네트워크_26-14_가끔.svg]]

포트가 열렸는지만 보는 확인(`tcpSocket`)은 **통과했어요.** 연결은 앱 대신 커널이 받아 주거든요([[09-13_Backlog와_SYN_Cookies|09-13 Backlog와 SYN Cookies]]). 서비스는 멈춘 앱에도 계속 보냈어요.

목록의 Pod을 주소로 하나씩 부르자 바로 나왔어요.

```text
bikes-7c45d8d869-fs2k4=됨
bikes-7c45d8d869-kcnt5=됨
bikes-7c45d8d869-2xv7v=침묵
```

모두 된다면 앱이 아니라 **길**을 의심해요. 같은 일을 노드마다 해서 어느 노드에서만 안 되는지 봐요.

### 4.5 Pod이 안 켜지는 것도 네트워크 고장일 수 있어요

노드에서 CNI가 쓰는 파일 하나를 치우고 앱을 3개로 늘렸어요.

```text
bikes-6b66ccf75b-m6c4r   1/1   Running             0     23s
bikes-6b66ccf75b-vxh4g   0/1   ContainerCreating   0     6s
bikes-6b66ccf75b-xt5nj   0/1   ContainerCreating   0     6s
```

먼저 켜진 앱은 **멀쩡해요.** 새로 켜는 것만 주소를 못 받아 멈춰요. 그래서 배포하거나 늘릴 때 처음 드러나요. 까닭은 이벤트에 있어요.

```text
Failed to create pod sandbox: … plugin type="flannel" failed (add):
open /run/flannel/subnet.env: no such file or directory
```

| Pod의 상태 | 네트워크로 의심할 것 |
|---|---|
| `ContainerCreating`에 머묾 | CNI, 남은 주소가 없음 |
| `ImagePullBackOff` | 이미지 저장소로 나가는 길, DNS, 프록시 |
| `CrashLoopBackOff` | 앱이 켤 때 DB나 설정 서버에 못 닿음 |
| `Running`인데 `0/1` | 상태 확인이 보는 포트와 경로 |

### 4.6 앱에 도구가 없으면 곁에 붙여요

요즘 앱의 이미지에는 `curl`도 셸도 없는 것이 많아요. **임시 컨테이너**를 붙이면 앱을 다시 켜지 않고 같은 네트워크 안을 볼 수 있어요.

```bash
kubectl debug -it bikes-7c45d8d869-lt8ds --image=alpine:3.23 \
  --profile=netadmin -- sh
```

붙인 상자에서 보면 앱의 주소와 열린 포트가 그대로 보여요.

```text
eth0    inet 10.42.1.4/24
tcp     0.0.0.0:8080      LISTEN
```

`127.0.0.1:8080`으로 적혀 있었다면 "앱이 안에만 열림"이에요.

**언제 조심하나**: 붙인 상자는 Pod이 사라질 때까지 목록에 남고, 뺄 수 없어요. 화면에 나온 것이 기록에 남으니 비밀번호를 찍지 않아요.

## 5. 내부 구조

층마다 "지금 어떤 상태인지"가 적혀 있는 곳이에요.

| 층 | 적힌 곳 | 명령 |
|---|---|---|
| Pod | 이벤트, 앱의 기록 | `kubectl describe pod`, `kubectl logs --previous` |
| 서비스 | EndpointSlice | `kubectl get endpointslices` |
| 이름 | CoreDNS의 기록 | `kubectl -n kube-system logs deploy/coredns` |
| 프록시 | 규칙의 상태, 접근 기록 | `kubectl describe ingress`, `describe httproute` |
| 노드 | CNI의 Pod, 노드의 상태 | `kubectl get pods -n kube-system -o wide` |

이벤트는 기본값으로 **1시간 뒤에 사라져요.** 장애가 나면 먼저 저장해 둬요.

## 6. 내부 동작 원리

장애를 받은 뒤의 순서예요.

1. **언제부터, 누구에게**: 모두인지 일부인지, 바로 실패인지 기다리다 실패인지 물어요.
2. **무엇이 바뀌었나**: 배포, 노드 교체, 규칙 변경을 시각과 견줘요. 이벤트를 저장해요.
3. **되돌릴 수 있으면 먼저 되돌려요.** 원인은 그 뒤에 찾아도 돼요.
4. **Pod의 상태**: `READY`, 다시 켜진 수, 어느 노드인지 봐요.
5. **목록**: 서비스의 EndpointSlice를 봐요.
6. **여섯 자리**: 안쪽에서 바깥으로 불러 처음 안 되는 자리를 찾아요.
7. **두 곳에서 뜨기**: 침묵이면 보낸 쪽과 받는 쪽에서 첫 패킷을 함께 봐요([[26-13_외부_요청이_Pod에_도달하기까지|26-13 외부 요청이 Pod에 도달하기까지]]).

## 7. 시각화

```mermaid
flowchart TB
    A["서비스가 안 돼요"] --> B{"Pod이 모두<br>1/1인가요?"}
    B -->|"아니요"| C["describe와 logs를 봐요<br>앱이나 상태 확인"]
    B -->|"네"| D{"EndpointSlice에<br>주소가 있나요?"}
    D -->|"비었어요"| E["selector와<br>이름표를 견줘요"]
    D -->|"있어요"| F{"Pod의 주소로<br>부르면요?"}
    F -->|"거절"| G["포트와<br>여는 주소를 봐요"]
    F -->|"침묵"| H["노드 사이의 봉투,<br>NetworkPolicy"]
    F -->|"일부만 돼요"| I["안 되는 Pod이나<br>노드를 골라내요"]
    F -->|"모두 돼요"| J["targetPort, DNS,<br>프록시의 규칙"]
```

## 8. 실제 데이터 예시

실습의 `rungs`가 적어 주는 한 줄이에요. 노드 사이의 봉투를 막았을 때예요.

```text
앱 안에서=됨 | 같은 노드의 Pod에서=됨 | 다른 노드의 Pod에서=침묵
서비스의 주소로=침묵 | 서비스의 이름으로=침묵 | 밖에서=침묵
```

같은 때 클러스터가 알려 주는 상태는 이래요.

```text
bikes-7c45d8d869-fl2m5   1/1   Running   0     19s
bikes-n48hv              IPv4  8080      10.42.1.9
```

모두 초록색이에요. 노드 2의 kubelet이 **같은 노드에서** 상태를 확인하니 노드 사이가 막힌 것을 몰라요. 불러 봐야만 드러나는 고장이에요.

## 9. 실제 코드 및 설정 예시

**명령: 켜져 있지 않은 이유와 바뀐 때를 봐요.**

```bash
kubectl get pods -o wide
kubectl get events --sort-by=.lastTimestamp | tail -20
kubectl logs 앱의_Pod --previous        # 꺼지기 직전의 기록
```

**명령: 서비스의 `selector`로 Pod이 찾아지는지 봐요.** `app=bikes`를 서비스에 적힌 것으로 바꿔요. 아무것도 안 나오면 이름표가 달라요.

```bash
kubectl get svc bikes -o jsonpath='{.spec.selector}{"\n"}'
kubectl get pods -l app=bikes
```

**명령: 다른 자리에서 불러 볼 잠깐짜리 Pod을 켜요.** 끝나면 저절로 지워져요. 노드를 정하려면 `--overrides`로 `nodeName`을 더해요.

```bash
kubectl run try --rm -it --restart=Never --image=alpine:3.23 -- \
  wget -qO- -T 3 http://bikes/
```

**명령: 노드의 네트워크를 봐요.** 노드에 들어갈 권한이 없어도 노드의 카드가 그대로 보여요. 끝나면 `node-debugger-…` Pod을 지워요.

```bash
kubectl debug node/node2 -it --image=alpine:3.23 --profile=netadmin -- sh
```

**설정: 진짜로 답하는지 보는 확인이에요.** `tcpSocket`은 HTTP가 아닌 앱에만 써요.

```yaml
readinessProbe:
  httpGet: { path: /health/ready, port: 8080 }
  periodSeconds: 5
  timeoutSeconds: 2
```

## 10. 장점과 단점

| 자리를 넓히는 방법의 좋은 점 | 나쁜 점 |
|---|---|
| CNI와 제품을 몰라도 층이 나와요 | "가끔"은 여러 번 불러야 보여요 |
| 고칠 팀이 바로 정해져요 | 운영 클러스터에 Pod을 띄울 권한이 필요해요 |
| 같은 순서라 누구나 할 수 있어요 | 느린 것은 시간까지 재야 갈려요 |

## 11. 관련 기술과 비교

앱의 안을 보는 방법이에요.

| | 앱에 셸이 없어도 | 앱을 다시 켜나요 | 쓰는 때 |
|---|---|---|---|
| `kubectl exec` | 안 돼요 | 아니요 | 도구가 있는 이미지 |
| `kubectl debug` (임시 컨테이너) | 돼요 | 아니요 | 지금 고장 난 그 Pod을 볼 때 |
| `kubectl debug --copy-to` | 돼요 | **복사본**을 켜요 | 바로 꺼지는 앱을 볼 때 |
| `kubectl debug node/…` | 돼요 | 아니요 | 노드의 카드와 길을 볼 때 |

`kubectl port-forward`로 되는 것은 증거가 약해요. API 서버와 kubelet을 거쳐 Pod **안의** `localhost`로 들어가서, 서비스와 노드 사이를 하나도 안 지나요.

## 12. 실제 서비스 적용 사례

- **배포 뒤 자동 확인**: 배포가 끝나면 다른 노드의 Pod과 클러스터 밖에서 한 번씩 불러 보고, 안 되면 되돌려요.
- **늘 도는 확인 Pod**: 노드마다 하나씩 두고 서로 부르게 하면, 노드 사이가 막힌 것을 손님보다 먼저 알아요.
- **장애 문서**: 여섯 자리의 명령을 복사해서 쓸 수 있게 적고, 임시 컨테이너를 붙일 권한을 미리 받아 둬요.

## 13. 장애 상황과 해결 방법

### 13.1 배포했더니 404가 나와요

**상황**: 새 버전을 배포하자 `api.example.com/bikes`가 404예요. 앱의 기록에는 요청이 없어요.

**원인**: 안 쓰는 줄 알고 Pod의 이름표 `tier: web`을 지웠어요. 서비스의 `selector`는 그 이름표도 보고 있었어요.

**확인**: `kubectl get endpointslices`가 `<unset>`이에요. Pod은 모두 `1/1`이라 배포는 성공으로 보여요.

**임시 해결**: `kubectl rollout undo deploy/bikes`로 되돌려요. **근본 해결**: 이름표와 `selector`를 한 곳의 값으로 만들어요. **재발 방지**: 준비된 주소가 0개인 서비스에 경보를 걸어요.

### 13.2 새로 켜는 Pod만 한 노드에서 멈춰요

**상황**: 늘리는 중인 앱 가운데 노드 7에 놓인 것만 `ContainerCreating`이에요. 그 노드의 옛 앱은 잘돼요.

**원인**: 노드가 나눠 줄 주소를 다 썼어요. 노드의 몫은 `/24`의 253개인데, 최대 Pod 수를 250으로 올려 둔 뒤 배포가 겹쳐 옛것과 새것이 함께 찼어요.

**확인**: 이벤트에 `failed to allocate for range … no IP addresses available`이 있어요.

**임시 해결**: 그 노드에 새 Pod을 안 놓게 하고(`kubectl cordon`) 다른 노드에서 켜요. **근본 해결**: 노드의 최대 Pod 수를 주소의 수보다 작게 두거나 대역을 키워요. **재발 방지**: 노드마다 쓴 주소의 수를 그래프로 둬요.

### 13.3 셋 가운데 하나꼴로 10초씩 걸려요

**상황**: Pod은 모두 `1/1`이에요. 앱의 평균 응답 시간도 정상인데 부르는 쪽에는 시간 초과가 쌓여요.

**원인**: Pod 하나의 스레드가 모두 잠겨 있어요. 상태 확인이 `tcpSocket`이라 통과했고, 답을 못 하니 그 앱의 기록에는 **아무것도 안 남았어요.**

**확인**: Pod의 주소로 하나씩 불러요. 하나만 침묵이에요. 그 Pod에서 스레드 덤프를 떠요.

**임시 해결**: 덤프를 저장한 뒤 그 Pod을 지워요. **근본 해결**: 잠긴 까닭을 고치고 확인을 `httpGet`으로 바꿔요. **재발 방지**: 부르는 쪽에서 Pod마다 실패를 세고, 앱마다 **받은 요청의 수**가 0이면 알려요.

## 14. 자주 하는 오해

- **"Pod이 모두 초록색이니 네트워크는 괜찮아요."** kubelet은 같은 노드에서 확인해요. 노드 사이가 막혀도 초록색이에요.
- **"EndpointSlice에 주소가 있으니 서비스는 멀쩡해요."** 준비되지 않은 주소도 보여요. 포트도 견줘요.
- **"`port-forward`로 되니 서비스도 돼요."** 서비스를 지나지 않아요.
- **"404니까 앱에 그 경로가 없어요."** 프록시가 낸 404일 수 있어요. 앱의 기록에 요청이 있는지 봐요.
- **"가끔 안 되면 네트워크가 불안한 거예요."** 여럿 가운데 하나가 **늘** 안 되는 경우가 더 많아요.

## 15. 실습

**환경**: [[26-01_Kubernetes_네트워크_모델|26-01 Kubernetes 네트워크 모델]]의 클러스터에 대여 앱 하나(노드 2)와 프록시를 켜요. `rungs`는 여섯 자리에서 불러 한 줄로 적고, `break_it 이름`은 하나를 고장 내고, `fix_it`은 되돌려요.

**준비: 켜고 멀쩡한 모습을 봐요.** 여섯 자리가 모두 `됨`이에요.

```bash
cd _examples/26-14
. ./more.sh && shop_up
rungs
```

**고장 여섯 가지: 이름을 가리고 무늬만 보고 맞혀 봐요.** 하나에 20초쯤 걸려요.

```bash
for b in 안에서만 이름표 포트 봉투 DNS 규칙; do
  break_it $b; echo "$b: $(rungs)"
  k get endpointslices -l kubernetes.io/service-name=bikes --no-headers
  fix_it
done
```

**멈춘 앱: 준비됨으로 보이는데 요청의 일부가 침묵해요.** 하나씩 부르면 누군지 나와요.

```bash
k scale deploy bikes --replicas 3; k rollout status deploy bikes
p=$(one); freeze $p; sleep 4
k get pods -l app=bikes; tally 30; each
thaw $p
```

**CNI 고장: 켜져 있던 앱은 멀쩡하고 새 앱만 멈춰요.** 되돌리면 저절로 켜져요.

```bash
k scale deploy bikes --replicas 1; sleep 3; no_cni 2
k scale deploy bikes --replicas 3; sleep 6
k get pods -l app=bikes; k get events | grep -m1 'subnet.env'
cni_back 2
```

**곁에 붙이기: 앱에 도구가 없어도 열린 포트가 보여요.** 이 실습의 이미지에 든 `netstat`을 써요.

```bash
k debug $(one) -c box --image=alpine:3.23 \
  --image-pull-policy=IfNotPresent --profile=netadmin -- netstat -tln
sleep 3; k logs $(one) -c box
```

**정리**: `down`

## 16. 핵심 요약

- 안쪽에서 바깥으로 한 칸씩 불러 처음 안 되는 자리를 찾아요.
- 거절은 넘길 곳이 없는 것, 침묵은 길에서 사라진 것이에요.
- 초록색 Pod과 채워진 목록은 "부를 수 있다"는 뜻이 아니에요.
- 실무에서 특히: 원인을 찾기 전에 되돌릴 수 있으면 되돌려요.
- 면접에서 특히: 명령을 늘어놓기보다 **왜 그 순서인지**를 말해요.
- 장애 분석에서 특히: 이벤트는 1시간 뒤에 사라지니 먼저 저장해요.

## 17. 이해도 검증

1. **(객관식)** Pod은 `1/1`인데 EndpointSlice가 `<unset>`이에요. 가장 먼저 볼 것은?
   ① CoreDNS ② 서비스의 `selector` ③ 노드 사이의 봉투 ④ 앱의 스레드
2. **(단답형)** 앱을 다시 켜지 않고 도구가 든 상자를 Pod에 붙이는 명령은?
3. **(단답형)** `ContainerCreating`에 머무는 까닭은 어디에 적혀 있나요?
4. **(계산)** Pod 4개 가운데 하나가 멈췄고 서비스가 고르게 나눠요. 한 화면이 이 서비스를 5번 불러요. 화면이 한 번이라도 막힐 확률은?
5. **(계산)** 여섯 자리를 하나씩 불러요. 처음 안 되는 자리가 네 번째이고, 되는 것은 0.1초, 안 되는 것은 3초를 기다려요. 거기까지 몇 초가 걸리나요?
6. **(서술형)** 노드 사이가 막혔는데 Pod이 모두 준비됨으로 보이는 까닭을 설명해 보세요.
7. **(동작 원리)** 멈춘 앱이 `tcpSocket` 확인을 통과하는 까닭은요?
8. **(장애 분석)** 다른 Pod에서 서비스의 이름으로는 안 되고 주소로는 돼요. 밖에서는 잘돼요. 무엇을 확인하나요?
9. **(설계)** 새벽에 혼자 장애를 받는 사람을 위한 확인 순서를 다섯 줄로 만들어 보세요.

> [!success]- 정답과 해설
> 1. **빈 목록**: 서비스의 `selector`예요. Pod은 멀쩡한데 서비스가 못 찾은 것이니 이름표를 견줘요.
> 2. **상자 붙이기**: `kubectl debug`예요. 붙는 것을 임시 컨테이너라고 해요.
> 3. **안 켜지는 까닭**: Pod의 이벤트예요. `kubectl describe pod`의 맨 아래에 있어요.
> 4. **화면이 막힐 확률**: 1 − (3/4)⁵ = 1 − 0.237 = 76%쯤이에요. 넷 중 하나만 고장이어도 손님에게는 대부분 고장으로 보여요.
> 5. **걸리는 시간**: 0.1 × 3 + 3 = 3.3초예요. 서비스가 거절이라면 기다리지 않아서 더 짧아요.
> 6. **초록색의 뜻**: 준비 확인은 그 노드의 kubelet이 같은 노드 안에서 해요. 노드 사이의 길을 안 지나니 막힌 것을 몰라요.
> 7. **커널이 받는 연결**: 앱이 포트를 열어 두면 TCP의 악수는 커널이 끝내고 줄에 세워 둬요. 앱이 꺼내 가지 않아도 연결은 성공해요.
> 8. **이름만 안 될 때**: CoreDNS의 Pod이 도는지, 부르는 Pod의 이름 공간이 다른데 짧은 이름을 썼는지, 53번을 막는 NetworkPolicy가 있는지예요. 밖에서 되는 것은 프록시가 Pod의 주소로 부르기 때문이라 DNS의 고장과 어긋나지 않아요.
> 9. **새벽의 순서**: 이벤트를 저장해요. 한 시간 안에 바뀐 것을 찾아요. 배포였다면 되돌려요. 안 풀리면 `READY`와 EndpointSlice를 봐요. 여섯 자리에서 부르고, 처음 안 되는 자리와 함께 맡은 팀에 넘겨요.

## 18. 예상 기술 면접 질문

**Q1. 쿠버네티스에서 서비스에 접속이 안 될 때 어떤 순서로 확인하나요?**

- 답변: 먼저 최근 변경과 영향 범위를 확인하고, 배포가 원인으로 보이면 롤백부터 해요. 다음으로 Pod이 Ready인지, EndpointSlice에 준비된 주소가 있는지 봐요. 비어 있으면 selector와 레이블, readiness를 확인해요. 주소가 있으면 Pod IP로 직접 호출해서 앱의 문제인지 서비스의 문제인지 나누고, 같은 노드와 다른 노드를 비교해 CNI 문제를 가려요. 그다음 ClusterIP, 서비스 이름, Ingress 순으로 넓혀 처음 실패하는 지점을 찾아요. 거절이면 포트와 엔드포인트, 타임아웃이면 NetworkPolicy, 보안 그룹, 오버레이 포트를 의심해요.
- 꼬리 질문: 간헐적으로만 실패하면요? (Pod IP별, 노드별로 나눠 호출해서 항상 실패하는 하나를 찾아요.)

**Q2. Pod이 ContainerCreating 상태에 머물러 있다면 무엇을 의심하나요?**

- 답변: describe의 이벤트를 먼저 봐요. FailedCreatePodSandBox면 CNI 문제로, CNI 데몬이 그 노드에서 도는지, 설정 파일이 있는지, Pod IP가 고갈됐는지 확인해요. EKS의 VPC CNI라면 ENI와 서브넷의 남은 IP도 봐요. FailedMount라면 네트워크가 아니라 볼륨이나 시크릿 문제예요.
- 꼬리 질문: 왜 기존 Pod은 영향이 없나요? (CNI 플러그인은 Pod을 만들고 지울 때만 실행돼요. 이미 만들어진 인터페이스와 경로는 그대로 동작해요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 고장 여섯 가지의 무늬, NetworkPolicy의 무늬, 멈춘 앱, CNI 파일이 없을 때의 모습, `kubectl debug`는 k3s 노드 두 대에서 직접 봤어요. 주소가 모자랄 때의 모습은 [[26-02_Pod_네트워크와_CNI|26-02 Pod 네트워크와 CNI]]에서 봤고, `--copy-to`는 **문서로만** 봤어요. 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Kubernetes: Debug Services](https://kubernetes.io/docs/tasks/debug/debug-application/debug-service/): 이름, 주소, 목록, Pod, kube-proxy의 순서로 보는 방법
- [Kubernetes: Debug Running Pods](https://kubernetes.io/docs/tasks/debug/debug-application/debug-running-pod/): 임시 컨테이너, 복사본, 노드의 셸, 프로필
- [Kubernetes: Configure Liveness, Readiness and Startup Probes](https://kubernetes.io/docs/tasks/configure-pod-container/configure-liveness-readiness-startup-probes/): `tcpSocket`과 `httpGet`의 차이
- [Traefik: Kubernetes Ingress Provider](https://doc.traefik.io/traefik/reference/install-configuration/providers/kubernetes/kubernetes-ingress/): `allowEmptyServices`와 503
