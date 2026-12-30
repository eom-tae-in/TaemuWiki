---
id: "26-02"
title: "Pod 네트워크와 CNI"
part: "26 Kubernetes 네트워크"
status: 초안
verified: 2026-12-25
lab: "k3s v1.37.4(Kubernetes 1.37), Flannel, CNI 1.0.0 설정, 커널 6.18"
tags: [network]
aliases: [CNI, CNI 플러그인, pause 컨테이너, cni0, ContainerCreating에서 멈춤, Pod IP 고갈]
---

# 26-02. Pod 네트워크와 CNI

**새 Pod이 켜지면 1초도 안 돼 주소가 생기고 다른 Pod과 통해요. 그사이 누가 무엇을 이었을까요?**

> **한 문장 답**: 노드가 **작은 프로그램을 하나 불러서** 빈 방에 가상 케이블을 꽂고, 남은 주소 하나를 적어 줘요.

![[네트워크_26-02_대표.svg]]

**기억할 세 줄**

1. 케이블을 꽂는 프로그램이 **CNI 플러그인**이에요. 켤 때 한 번, 지울 때 한 번 불려요.
2. 앱이 죽었다 켜져도 Pod의 주소는 그대로예요. Pod을 **새로 만들어야** 바뀌어요.
3. Pod이 `ContainerCreating`에서 안 넘어가면 앱이 아니라 이 단계를 봐요.

## 0. 학습 정보

- **목표**
  - 플러그인을 손으로 불러서 빈 공간에 네트워크를 이어 봐요.
  - 같은 노드와 다른 노드의 길을 구분해요.
  - 주소가 다 떨어졌을 때와 플러그인이 없을 때의 모습을 알아봐요.
- **선행 지식**: [[24-09_Network_Namespace와_veth와_Bridge|24-09 Network Namespace와 veth와 Bridge]], [[25-01_컨테이너_네트워크의_원리|25-01 컨테이너 네트워크의 원리]], [[26-01_Kubernetes_네트워크_모델|26-01 Kubernetes 네트워크 모델]]
- **난이도**: 어려움
- **관련 장**: [[04-05_L2_스위치와_MAC_주소_테이블|04-05 L2 스위치와 MAC 주소 테이블]], [[26-03_Overlay와_Underlay|26-03 Overlay와 Underlay]], [[26-04_CNI_구현체_비교|26-04 CNI 구현체 비교]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 컨테이너들이 함께 쓰는 주소 | 3 | 5 | 5 | 5 | 4 |
| CNI 플러그인이 하는 일 | 2 | 2 | 5 | 4 | 5 |
| 같은 노드와 다른 노드의 길 | 4 | 3 | 5 | 4 | 4 |
| 주소의 재사용과 고갈 | 2 | 2 | 5 | 2 | 5 |

## 1. 한 문장 정의

- **CNI(Container Network Interface)는** "이 공간을 네트워크에 이어 줘"라고 부탁하는 방법을 정한 규격이에요.
- **CNI 플러그인은** 그 부탁을 받아 실제로 케이블을 꽂는 프로그램이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 인터넷 설치 기사
> 새 사무실이 생기면 관리실이 기사를 불러요. 기사는 케이블을 꽂고, 안 쓰는 번호 하나를 장부에 적고 돌아가요. 사무실이 나가면 다시 와서 케이블을 뽑고 번호를 지워요.

**비유와 다른 점**: 설치가 끝난 뒤 통신은 기사가 없어도 돼요. 플러그인은 **계속 떠 있는 프로그램이 아니에요.** 패킷은 커널이 날라요.

## 3. 등장 배경

회사마다 네트워크가 달라요. 어떤 곳은 터널을, 어떤 곳은 클라우드의 주소를, 어떤 곳은 회사 라우터를 써요. 쿠버네티스가 모두 알 수는 없어요.

그래서 "이 공간, 이 이름으로 이어 줘"라는 **부탁의 모양만** 정하고, 하는 방법은 플러그인에 맡겼어요. 플러그인을 바꾸면 앱은 그대로 두고 네트워크만 바뀌어요.

## 4. 핵심 개념

### 4.1 플러그인은 한 번 불리고 끝나요

빈 네트워크 공간을 하나 만들고, kubelet 대신 **손으로** 플러그인을 불러 봤어요.

```text
전   lo   DOWN
후   lo   DOWN
     eth0 UP    10.42.0.6/24     정산(10.42.0.3)을 부르면 답이 와요
```

부탁은 환경 변수와 JSON 한 덩이가 전부예요.

| 넘기는 것 | 이번 값 | 뜻 |
|---|---|---|
| `CNI_COMMAND` | `ADD` | 이어 줘요. 뽑을 때는 `DEL` |
| `CNI_NETNS` | `/proc/1735/ns/net` | 어느 공간에 |
| `CNI_IFNAME` | `eth0` | 안에서 보일 이름 |
| 표준 입력 | 설정 JSON | 어떤 방식으로 |

돌아온 답에는 만든 것이 적혀 있어요. kubelet이 말하는 "Pod의 주소"가 여기서 나와요.

```json
{"interfaces":["cni0","veth9a2e73d9","eth0"],
 "ips":[{"address":"10.42.0.6/24","gateway":"10.42.0.1"}],
 "routes":[{"dst":"10.42.0.0/16"},{"dst":"0.0.0.0/0","gw":"10.42.0.1"}]}
```

Docker가 한 일([[25-01_컨테이너_네트워크의_원리|25-01 컨테이너 네트워크의 원리]])과 같아요. 가상 케이블, 스위치, 주소, 기본 길이에요. **시키는 방법이 표준이 된 것**이 달라요.

### 4.2 자리는 앱이 아니라 pause가 지켜요

![[네트워크_26-02_자리.svg]]

Pod을 켜면 아무 일도 안 하는 **pause 컨테이너**가 먼저 떠요. 네트워크는 여기에 이어지고, 앱 컨테이너들은 그 공간에 들어가요.

```text
pause    net:[4026532575]
python3  net:[4026532575]
```

| 일어난 일 | 다시 켠 수 | 주소 |
|---|:-:|---|
| 앱을 강제로 끔 | 1 | 10.42.0.3 그대로 |
| Pod을 지우고 새로 만듦 | 0 | 10.42.0.5로 바뀜 |

**언제 헷갈리나**: "앱을 다시 켰더니 주소가 바뀌었어요"라면 앱이 죽은 것이 아니라 Pod이 새로 만들어진 것이에요. 배포, 노드 비우기, 노드의 고장이 그래요.

### 4.3 한 공간을 쓰니 포트도 함께 써요

한 Pod의 두 컨테이너가 모두 8080을 열면 나중 것이 실패해요.

```text
clash   1/2   Error   OSError: [Errno 98] Address in use
```

Docker에서 컨테이너마다 8080을 열던 것과 달라요. 같은 Pod에 넣을 때는 포트를 나눠요.

### 4.4 다른 노드로 가면 라우터를 둘 지나요

![[네트워크_26-02_두_길.svg]]

**같은 노드**면 스위치(`cni0`)만 지나요. ARP로 상대의 MAC을 바로 찾아요. **다른 노드**면 기본 게이트웨이인 노드가 받아서 길을 찾아요.

```text
10.42.0.0/24 dev cni0                          내 노드의 Pod
10.42.2.0/24 via 10.42.2.0 dev flannel.1       노드 2의 Pod
```

노드 둘이 라우터 노릇을 해서 TTL이 둘 줄었어요. 노드 사이를 실제로 건너는 방법은 플러그인마다 달라요([[26-03_Overlay와_Underlay|26-03 Overlay와 Underlay]]).

### 4.5 주소 장부가 새면 Pod이 안 켜져요

이 실습의 플러그인은 나눠 준 주소를 **노드의 폴더에 파일로** 적어요. 지울 때 `DEL`이 불려야 파일이 사라져요.

파일을 억지로 채워 남은 주소를 모두 쓴 것처럼 만들었어요. 새 Pod은 `ContainerCreating`에서 멈추고, 까닭은 `Events`에만 있어요.

```text
FailedCreatePodSandBox  … no IP addresses available in range set:
                        10.42.0.1-10.42.0.254
```

앱이 아직 안 켜졌으니 `kubectl logs`는 `waiting to start: ContainerCreating`이라고만 해요. **`kubectl describe pod`을** 봐요.

> [!note]- 더 깊이: 플러그인은 줄지어 불려요
> 설정 파일에는 플러그인이 여럿 적혀 있고 위에서부터 차례로 불려요. 앞의 답이 뒤에 넘어가요. 지울 때는 거꾸로예요.
>
> | 이 실습의 차례 | 하는 일 |
> |---|---|
> | `flannel` | 노드의 대역을 읽어 `bridge`와 `host-local`에 일을 넘겨요 |
> | `portmap` | `hostPort`를 적은 Pod이면 노드의 포트를 이어요 |
> | `bandwidth` | 속도 제한을 적은 Pod이면 걸어요 |
>
> CNI 1.1 규격에는 새는 것을 줄이려고 안 쓰는 것을 치우는 `GC`와 플러그인이 준비됐는지 묻는 `STATUS`가 더해졌어요.

## 5. 내부 구조

노드에서 볼 수 있는 자리예요. 폴더는 k3s의 것이고, 보통의 설치에서는 괄호의 자리예요.

| 무엇 | 자리 |
|---|---|
| 설정 | `/var/lib/rancher/k3s/agent/etc/cni/net.d/` (`/etc/cni/net.d/`) |
| 플러그인 프로그램 | `/var/lib/rancher/k3s/data/cni/` (`/opt/cni/bin/`) |
| 나눠 준 주소 | `/var/lib/cni/networks/cbr0/` |
| 스위치와 케이블 | `cni0`, `veth…` |

부르는 것은 kubelet이 아니라 **컨테이너 실행 프로그램**(containerd)이에요. 쿠버네티스 1.24부터 kubelet은 CNI를 직접 다루지 않아요.

## 6. 내부 동작 원리

Pod 하나가 켜질 때예요.

1. kubelet이 containerd에 "Pod의 자리를 만들어 줘요"라고 해요.
2. containerd가 네트워크 공간을 만들고 pause 컨테이너를 켜요.
3. 설정 파일의 플러그인을 차례로 `ADD`로 불러요.
4. 플러그인이 케이블을 꽂고, 장부에서 빈 주소를 골라 적고, 길을 넣어요.
5. 답의 주소가 Pod의 주소가 돼요.
6. 앱 컨테이너들이 **그 공간에서** 켜져요.

플러그인이 실패하면 앱은 시작도 못 해요. containerd가 자리를 치우고 잠시 뒤 다시 해요.

지울 때는 `DEL`이 케이블을 뽑고 장부에서 지워요. 노드가 갑자기 꺼지면 `DEL`이 안 불려서 장부에 남을 수 있어요.

## 7. 시각화

```mermaid
flowchart TB
    A["kubelet<br>Pod의 자리를 만들어요"] --> B["containerd<br>공간과 pause"]
    B --> C{"CNI 설정이<br>있나요?"}
    C -->|"아니요"| C1["노드가 NotReady<br>cni plugin not initialized"]
    C -->|"네"| D{"빈 주소가<br>있나요?"}
    D -->|"아니요"| D1["ContainerCreating<br>no IP addresses available"]
    D -->|"네"| E["케이블, 주소, 길"]
    E --> F["앱 컨테이너를 켜요"]
```

## 8. 실제 데이터 예시

노드의 스위치에 꽂힌 케이블과, 스위치가 기억하는 MAC이에요. `7a:6a:20:93:a2:ba`가 대여 Pod의 카드예요.

```text
5: veth7a82b05a   mtu 1450   master cni0
7: vethb6cdaf3c   mtu 1450   master cni0
8: veth068d8ea1   mtu 1450   master cni0
7a:6a:20:93:a2:ba dev vethb6cdaf3c
```

정산 Pod의 ARP 표예요. 같은 노드의 대여는 **그 Pod의 MAC**으로, 다른 노드로 갈 때는 게이트웨이의 MAC으로 보내요.

```text
10.42.0.4 lladdr 7a:6a:20:93:a2:ba      같은 노드의 대여
10.42.0.1 lladdr c6:12:d7:38:27:22      노드(cni0)
```

`mtu`가 1500이 아니라 1450이에요. 노드 사이를 건널 때 겉봉투가 붙을 자리를 비운 것이에요([[26-03_Overlay와_Underlay|26-03 Overlay와 Underlay]]).

## 9. 실제 코드 및 설정 예시

**설정: 이 노드의 CNI 설정이에요(일부).** 새 플러그인을 설치하면 이런 파일이 생겨요. 이름이 앞서는 파일 하나를 써요.

```json
{ "name": "cbr0", "cniVersion": "1.0.0",
  "plugins": [
    { "type": "flannel", "delegate": { "isDefaultGateway": true } },
    { "type": "portmap", "capabilities": { "portMappings": true } } ] }
```

**명령: 멈춘 Pod의 까닭을 봐요.** `web`을 바꿔요.

```bash
kubectl describe pod web | sed -n '/^Events/,$p'
kubectl get nodes                      # NotReady면 플러그인부터
```

**명령: 노드에서 그 Pod의 네트워크를 봐요.** 노드에 들어갈 수 있을 때 써요.

```bash
id=$(crictl ps -q --label io.kubernetes.pod.name=web | head -1)
pid=$(crictl inspect -o go-template --template '{{.info.pid}}' $id)
nsenter -n -t $pid ip addr
```

**명령: 노드에 못 들어가면 도구 컨테이너를 Pod에 잠시 더해요.** 앱을 다시 켜지 않아요.

```bash
kubectl debug -it web --image=busybox:1.37 -- sh
```

## 10. 장점과 단점

| 플러그인으로 나눈 것의 좋은 점 | 나쁜 점 |
|---|---|
| 회사망에 맞는 방식을 골라요 | 클러스터마다 안이 달라서 진단도 달라요 |
| 앱의 설정은 그대로예요 | 플러그인이 고장 나면 새 Pod이 하나도 안 켜져요 |
| 켠 뒤에는 커널만 일해서 빨라요 | 돌던 클러스터에서 바꾸기가 어려워요 |

## 11. 관련 기술과 비교

| | Docker의 네트워크 | CNI |
|---|---|---|
| 부르는 것 | Docker | containerd, CRI-O |
| 주소를 받는 단위 | 컨테이너 | Pod |
| 이름 찾기 | Docker가 함께 해요 | 안 해요. CoreDNS가 따로 해요 |
| 포트 게시 | `-p` | 거의 안 써요. 서비스가 해요 |
| 방식 바꾸기 | 드라이버를 골라요 | 플러그인을 갈아 끼워요 |

## 12. 실제 서비스 적용 사례

- **보조 컨테이너로 TLS 맡기**: 앱은 `127.0.0.1:8080`만 열고, 같은 Pod의 프록시가 바깥을 받아요. 다른 Pod은 앱에 바로 못 닿아요.
- **노드 비우기 전**: 다른 노드에 주소와 Pod 자리가 남았는지 봐요. 옮겨 간 Pod이 주소를 못 받으면 서비스가 줄어요.
- **감시**: `ContainerCreating`이 몇 분 넘은 Pod의 수와 `NotReady` 노드를 알리게 해요.

## 13. 장애 상황과 해결 방법

### 13.1 배포가 멈추고 새 Pod이 모두 ContainerCreating이에요

**상황**: 한 노드에 놓인 Pod만 그래요. `kubectl logs`에는 기다리는 중이라는 말뿐이에요.

**원인**: 그 노드의 주소 장부가 꽉 찼어요. 며칠 전 노드가 갑자기 꺼지면서 `DEL`이 안 불린 주소가 쌓였어요.

**확인**: `Events`에 `no IP addresses available`이 있어요. 노드의 장부 폴더에 파일이 253개인데 Pod은 30개예요.

**임시 해결**: 새 Pod이 안 놓이게 `kubectl cordon`을 하고 다른 노드로 보내요. **근본 해결**: 노드를 비운 뒤 새 노드로 갈아요. **재발 방지**: 노드마다 장부의 수와 Pod의 수를 견줘 알리게 해요. 새는 것을 고친 플러그인 버전을 써요.

### 13.2 새로 넣은 노드가 계속 NotReady예요

**상황**: 노드를 늘렸는데 새 노드에 Pod이 하나도 안 놓여요.

**원인**: CNI 플러그인을 설치하는 Pod이 그 노드에서 실패해 설정 파일이 없어요.

**확인**: `kubectl describe node`에 `cni plugin not initialized`가 있어요. 플러그인의 Pod이 이미지를 못 받고 있어요.

**임시 해결**: 이미지를 받을 길(NAT, 이미지 저장소)을 열어요. **근본 해결**: 노드에 이미지를 미리 넣거나 사설 저장소를 써요. **재발 방지**: 노드를 늘리는 시험을 정기적으로 해요.

같은 일을 이미 돌던 노드에서 해 봤어요. 새 Pod은 안 켜졌지만 **있던 Pod은 계속 통신했어요.**

### 13.3 로그 수집기를 더했더니 앱이 계속 꺼져요

**상황**: 같은 Pod에 보조 컨테이너를 넣은 뒤 `1/2 Error`예요.

**원인**: 둘 다 8080을 열어요. 어느 쪽이 실패할지는 켜지는 순서에 달려서 때마다 달라요.

**확인**: 실패한 컨테이너의 기록에 `Address in use`가 있어요. `kubectl logs web -c 이름`으로 컨테이너마다 봐요.

**임시 해결**: 보조 컨테이너를 빼요. **근본 해결**: 보조 컨테이너의 포트를 바꿔요. **재발 방지**: 한 Pod에 넣는 컨테이너의 포트를 한 표에 적어요.

## 14. 자주 하는 오해

- **"CNI가 패킷을 날라요."** 플러그인은 이어 주고 끝나요. 다만 많은 제품이 길을 맞추는 프로그램을 노드마다 함께 띄워요. Flannel의 `flanneld`가 그래요.
- **"컨테이너가 다시 켜지면 주소가 바뀌어요."** Pod이 그대로면 안 바뀌어요.
- **"pause는 쓸모없으니 지워도 돼요."** 그 Pod의 네트워크가 함께 사라져요.
- **"주소가 모자라면 앱에 오류가 남아요."** 앱은 켜지지도 않았어요. `Events`를 봐요.
- **"노드가 NotReady면 앱이 모두 멈춰요."** 있던 앱은 도는 경우가 많아요. 새 소식을 못 받을 뿐이에요.

## 15. 실습

**환경**: [[26-01_Kubernetes_네트워크_모델|26-01 Kubernetes 네트워크 모델]]의 클러스터예요. `empty`는 노드 1에 빈 네트워크 공간을 만들고, `room`은 그 안에서 명령을 돌려요. `plug`가 플러그인을 불러요.

**준비: 클러스터를 켜요.**

```bash
cd _examples/26-02 && . ./more.sh && up; ips
```

**손으로 잇기: 빈 공간이 `ADD` 한 번에 Pod들과 통해요.** `DEL`을 하면 다시 비어요.

```bash
empty; room ip -br addr
plug ADD | jq -c '{interfaces: [.interfaces[].name], ips, routes}'
room ip -br addr; room curl -sS -m 3 http://$(ip_of pay):8080/
plug DEL; room ip -br addr
```

**앱만 죽이기: 다시 켠 수가 1이 되고 주소는 그대로예요.** Pod을 지우고 만들면 주소가 바뀌어요.

```bash
ips pay; crash pay; sleep 4; k get pod pay -o wide --no-headers
k delete pod pay > /dev/null; k apply -f /ex/26-01/bikes.yaml > /dev/null
k wait --for=condition=Ready pod/pay --timeout=60s > /dev/null; ips pay
```

**두 길: 같은 노드는 TTL 64, 다른 노드는 62예요.**

```bash
for n in 1 2; do
  in_net pay ping -c 1 $(ip_of $(pods $n bikes | head -1)) | grep ttl
done
in_net pay ip neigh
```

**주소 다 쓰기: 새 Pod이 멈추고 까닭은 `Events`에만 있어요.** 억지로 채운 파일을 지우면 켜져요.

```bash
fill; k run full --image=shop:1 --overrides="$(on_node 1)"; sleep 4
k get pod full; why full; k logs full; unfill
k wait --for=condition=Ready pod/full --timeout=90s
```

**포트 겹치기: 둘 중 하나가 `Address in use`로 실패해요.**

```bash
k apply -f /ex/26-02/clash.yaml; sleep 5; k get pod clash
for c in app helper; do k logs clash -c $c --tail 1; done
```

**정리**: `down`

## 16. 핵심 요약

- containerd가 CNI 플러그인을 불러 케이블, 주소, 길을 만들어요.
- pause 컨테이너가 공간을 지켜서, 앱이 다시 켜져도 주소가 그대로예요.
- 같은 노드는 스위치만, 다른 노드는 노드 둘의 길 찾기를 지나요.
- 실무에서 특히: 한 Pod에 넣는 컨테이너들의 포트를 나눠요.
- 면접에서 특히: 컨테이너끼리 `localhost`로 통하는 까닭을 네트워크 공간으로 설명해요.
- 장애 분석에서 특히: `ContainerCreating`이면 로그가 아니라 `Events`예요.

## 17. 이해도 검증

1. **(객관식)** Pod의 주소가 바뀌는 때는?
   ① 앱 프로세스가 죽었다 켜질 때 ② 보조 컨테이너가 다시 켜질 때 ③ Pod을 지우고 새로 만들 때 ④ 상태 검사가 실패할 때
2. **(단답형)** Pod의 네트워크 공간을 지키며 아무 일도 안 하는 컨테이너의 이름은?
3. **(단답형)** 플러그인에게 "뽑아 줘요"라고 할 때의 `CNI_COMMAND`는?
4. **(계산)** 노드의 Pod 대역이 `/25`예요. 스위치가 쓰는 하나를 빼면 Pod에 줄 주소는 몇 개인가요?
5. **(계산)** 하루에 Pod을 40번 새로 만드는 노드에서 100번에 한 번 주소가 샌다면, 남은 주소 144개가 다 떨어지는 데 며칠 걸리나요?
6. **(서술형)** 다른 노드의 Pod에 `ping`을 하면 TTL이 62로 보이는 까닭은요?
7. **(동작 원리)** 앱 컨테이너가 다시 켜져도 주소가 안 바뀌는 까닭은요?
8. **(장애 분석)** 새 Pod은 안 켜지는데 있던 Pod은 멀쩡해요. 노드는 `NotReady`예요. 무엇을 의심하고 어디를 보나요?
9. **(설계)** 앱 앞에 TLS를 맡는 프록시를 둬요. 같은 Pod과 다른 Pod 가운데 무엇을 고르고, 포트와 여는 주소를 어떻게 정하겠어요?

> [!success]- 정답과 해설
> 1. **주소가 바뀌는 때**: Pod을 지우고 새로 만들 때예요. 나머지는 자리가 그대로예요.
> 2. **자리를 지키는 것**: pause 컨테이너예요.
> 3. **뽑는 명령**: `DEL`이에요.
> 4. **`/25`의 주소**: 128 - 2 - 1 = 125개예요. 첫 주소와 끝 주소는 못 쓰고, 스위치가 하나를 써요.
> 5. **떨어지는 날**: 하루에 40 ÷ 100 = 0.4개씩 새요. 144 ÷ 0.4 = 360일이에요. 거의 1년 뒤라 원인을 떠올리기 어려워요.
> 6. **줄어든 TTL**: 64에서 시작해 노드 1과 노드 2가 라우터로 하나씩 줄여요. 스위치는 안 줄여요.
> 7. **자리와 앱이 따로**: 네트워크 공간은 pause 컨테이너가 붙잡고 있어요. 앱은 그 공간에 들어갔다 나올 뿐이에요.
> 8. **플러그인**: `kubectl describe node`에서 `cni plugin not initialized`를 찾아요. 설정 파일이 있는지, 플러그인을 설치하는 Pod이 그 노드에서 도는지 봐요. 있던 Pod의 케이블과 길은 커널에 남아 있어요.
> 9. **프록시 두기**: 앱마다 인증서가 필요하고 앱에 바로 닿는 것을 막고 싶으면 같은 Pod에 둬요. 프록시는 8443을 모두에게, 앱은 8080을 `127.0.0.1`에만 열어요. 앱 여럿이 한 프록시를 함께 쓰고 따로 늘리고 싶으면 다른 Pod이 나아요. 그때는 앱을 `0.0.0.0`으로 열고 다른 Pod을 막는 규칙을 더해요.

## 18. 예상 기술 면접 질문

**Q1. 같은 Pod의 컨테이너들이 localhost로 통신할 수 있는 이유는 무엇인가요?**

- 답변: 같은 네트워크 네임스페이스를 공유하기 때문이에요. Pod이 생성되면 pause 컨테이너가 네임스페이스를 만들고 유지하고, 나머지 컨테이너가 거기에 합류해요. IP와 포트 공간, 루프백을 함께 쓰므로 localhost로 통신하고, 같은 포트를 두 컨테이너가 동시에 열 수 없어요.
- 꼬리 질문: 앱 컨테이너가 재시작되면 IP가 바뀌나요? (바뀌지 않아요. pause 컨테이너가 네임스페이스를 유지해요.)

**Q2. CNI 플러그인의 역할과, Pod이 ContainerCreating에서 멈췄을 때의 점검 방법을 설명해 주세요.**

- 답변: 컨테이너 런타임이 Pod의 네임스페이스를 만든 뒤 플러그인을 ADD로 호출하면, 플러그인이 인터페이스와 IP, 라우트를 설정하고 결과를 돌려줘요. 멈췄다면 앱이 시작되지 않았으므로 로그 대신 describe의 Events를 확인해요. IP 고갈이나 플러그인 미초기화 메시지를 찾고, 노드 상태와 플러그인 DaemonSet을 점검해요.
- 꼬리 질문: 한 노드에서만 IP가 고갈되면요? (노드마다 대역을 나눠 받는 방식에서는 다른 노드의 여유분을 못 써요. 회수되지 않은 할당이 있는지 확인해요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 손으로 플러그인을 부른 것, 앱만 죽였을 때와 새로 만들었을 때의 주소, TTL, 주소를 억지로 채웠을 때와 설정 파일을 치웠을 때의 오류, 포트 겹침은 상자에서 직접 봤어요. `kubectl debug`와 CNI 1.1의 `GC`, `STATUS`는 문서로만 봤어요. 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [CNI Specification](https://github.com/containernetworking/cni/blob/main/SPEC.md): 부탁의 모양, `ADD`, `DEL`, `GC`, `STATUS`, 차례로 부르기
- [CNI: Plugins](https://github.com/containernetworking/plugins): `bridge`, `host-local`, `portmap`, `bandwidth`
- [Kubernetes: Network Plugins](https://kubernetes.io/docs/concepts/extend-kubernetes/compute-storage-net/network-plugins/): 1.24부터 컨테이너 실행 프로그램이 맡는 것
- [Kubernetes: Services, Load Balancing, and Networking](https://kubernetes.io/docs/concepts/services-networking/): Pod의 네트워크 공간과 CNI의 자리
